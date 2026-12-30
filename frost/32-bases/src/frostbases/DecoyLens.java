package frostbases;

import java.util.List;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

/** A convincing hollow shell, no block entity, no network identity and no FE socket.
 * Body, lens and mounting geometry are the exact fixed-camera pieces. */
final class DecoyLens extends Block {
    enum Mount implements StringRepresentable{
        WALL("wall"), FLOOR("floor"), CEILING("ceiling");
        final String key;Mount(String key){this.key=key;}
        public String getSerializedName(){return key;}
        static Mount of(Direction side){return side==Direction.UP?CEILING:side==Direction.DOWN?FLOOR:WALL;}
    }
    static final EnumProperty<Mount> MOUNT=EnumProperty.create("mount",Mount.class);
    DecoyLens(){
        super(Properties.of().strength(5f,6f).noOcclusion().noLootTable().sound(SoundType.METAL)
            .pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(Equipment.SERIES,EquipmentSeries.STANDARD)
            .setValue(Equipment.FACING,Direction.NORTH).setValue(MOUNT,Mount.WALL));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
        b.add(Equipment.SERIES,Equipment.FACING,MOUNT);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
        Direction face=ctx.getClickedFace().getAxis().isHorizontal()?ctx.getClickedFace():ctx.getHorizontalDirection().getOpposite();
        var mount=PowerBlock.cameraMount(ctx.getLevel(),ctx.getClickedPos(),face);
        return mount==null?null:defaultBlockState().setValue(Equipment.SERIES,Equipment.Kit.series(ctx.getItemInHand()))
            .setValue(Equipment.FACING,face).setValue(MOUNT,Mount.of(mount));
    }
    @Override protected RenderShape getRenderShape(BlockState s){return RenderShape.MODEL;}
    @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos at,CollisionContext ctx){
        var side=switch(s.getValue(MOUNT)){
            case FLOOR->Direction.DOWN;case CEILING->Direction.UP;case WALL->null;
        };
        return MachineOutline.of(PowerType.LENS,s.getValue(Equipment.FACING),side);
    }
    @Override protected void onPlace(BlockState s,Level w,BlockPos pos,BlockState before,boolean moving){
        if(w instanceof ServerLevel level && !before.is(this))level.scheduleTick(pos,this,1);
    }
    @Override protected void neighborChanged(BlockState s,Level w,BlockPos pos,Block neighbor,BlockPos from,boolean moving){
        if(w instanceof ServerLevel level && !from.equals(pos))checkSupport(s,level,pos);
    }
    private boolean checkSupport(BlockState state,ServerLevel w,BlockPos pos){
        var front=state.getValue(Equipment.FACING);var s=ShelterService.forLevel(w);
        if(s!=null && !s.paused() && !s.reserved(pos) && !RaidPolicy.held(w,pos) && PowerBlock.mountAreaLoaded(w,pos,front)){
            var side=PowerBlock.cameraMount(w,pos,front);
            if(side==null){w.destroyBlock(pos,true);return false;}
            if(Mount.of(side)!=state.getValue(MOUNT))w.setBlock(pos,state.setValue(MOUNT,Mount.of(side)),Block.UPDATE_CLIENTS);
        }
        return true;
    }
    @Override protected void tick(BlockState state,ServerLevel w,BlockPos pos,RandomSource random){
        if(!checkSupport(state,w,pos))return;
        // A cheap local support check handles chunk seams; no ticking BE/no tickets.
        w.scheduleTick(pos,this,80+Math.floorMod(pos.hashCode(),31));
    }
    @Override public ItemStack getCloneItemStack(BlockState state,HitResult hit,LevelReader view,BlockPos pos,Player player){
        return FrostBases.DECOY_LENS_KIT.get().stack(state.getValue(Equipment.SERIES));
    }
    @Override protected List<ItemStack> getDrops(BlockState state,LootParams.Builder loot){
        var origin=loot.getOptionalParameter(LootContextParams.ORIGIN);
        return origin!=null && RaidPolicy.held(loot.getLevel(),BlockPos.containing(origin))?List.of():
            List.of(FrostBases.DECOY_LENS_KIT.get().stack(state.getValue(Equipment.SERIES)));
    }
    static final class Kit extends BlockItem{
        Kit(Block b){super(b,new Item.Properties().stacksTo(16));}
        ItemStack stack(EquipmentSeries series){
            var result=new ItemStack(this);
            result.set(DataComponents.BLOCK_STATE,BlockItemStateProperties.EMPTY.with(Equipment.SERIES,series));
            result.set(DataComponents.CUSTOM_MODEL_DATA,new CustomModelData(series.ordinal()+1));
            return result;
        }
        @Override public Component getName(ItemStack stack){
            return Component.translatable("item.frostbases.decoy_lens."+Equipment.Kit.series(stack).getSerializedName());
        }
        @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> out,TooltipFlag f){
            out.add(Component.translatable("decoy.frostbases.use").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        @Override public InteractionResult place(BlockPlaceContext ctx){
            var held=ctx.getItemInHand();
            if(held.has(DataComponents.BLOCK_ENTITY_DATA) || held.getOrDefault(DataComponents.BLOCK_STATE,BlockItemStateProperties.EMPTY)
                .properties().keySet().stream().anyMatch(k->!k.equals("series")))return InteractionResult.FAIL;
            if(!ctx.getLevel().isClientSide){
                var at=ctx.getClickedPos();var service=ShelterService.forLevel(ctx.getLevel());
                if(!(ctx.getPlayer() instanceof ServerPlayer p) || service==null || !service.mayWire(p,at) ||
                    !ctx.getLevel().getFluidState(at).isEmpty())return InteractionResult.FAIL;
                var home=service.store.at(at);
                if(home!=null&&!YardPractice.owns(p,home.owner()))return InteractionResult.FAIL;
            }
            return super.place(ctx);
        }
    }
}
