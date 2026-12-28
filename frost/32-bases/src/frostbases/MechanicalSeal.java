package frostbases;

import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.VanillaGameEvent;

/** A physical, passive witness. It grants no claim, access, signal, or energy.
 * Only the installer and the type of the sealed entrance persist. No visitor IDs. */
final class MechanicalSeal extends Block implements EntityBlock {
    static final DirectionProperty FACE=BlockStateProperties.FACING;
    static final BooleanProperty BROKEN=BooleanProperty.create("broken");
    // Retraction is visible on the public latch. Authority and identity stay in Witness.
    private static final BooleanProperty RETRACTED=BooleanProperty.create("retracted");
    private static final VoxelShape[] JAMBS=new VoxelShape[6];
    static {
        for(Direction face:Direction.values()){
            JAMBS[face.ordinal()]=switch(face){
                case NORTH->Shapes.or(box(0,4,0,4.5,11,3),box(12,4,0,16,11,3));
                case SOUTH->Shapes.or(box(0,4,13,4,11,16),box(11.5,4,13,16,11,16));
                case WEST->Shapes.or(box(0,4,0,3,11,4),box(0,4,11.5,3,11,16));
                case EAST->Shapes.or(box(13,4,0,16,11,4.5),box(13,4,12,16,11,16));
                case UP->Shapes.or(box(0,13,4,4.5,16,11),box(12,13,4,16,16,11));
                case DOWN->Shapes.or(box(0,0,5,4.5,3,12),box(12,0,5,16,3,12));
            };
        }
    }
    MechanicalSeal(){
        super(Properties.of().strength(.6f,1f).sound(SoundType.WOOD).noOcclusion().noCollission()
            .noLootTable().pushReaction(PushReaction.BLOCK).isSuffocating((s,l,p)->false));
        registerDefaultState(defaultBlockState().setValue(FACE,Direction.NORTH).setValue(BROKEN,false).setValue(RETRACTED,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACE,BROKEN,RETRACTED);}
    @Override protected RenderShape getRenderShape(BlockState state){return RenderShape.MODEL;}
    @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
        if(s.getValue(RETRACTED))return JAMBS[s.getValue(FACE).ordinal()];
        return switch(s.getValue(FACE)){
            case NORTH->box(4,4,0,12,12,3);
            case SOUTH->box(4,4,13,12,12,16);
            case WEST->box(0,4,4,3,12,12);
            case EAST->box(13,4,4,16,12,12);
            case UP->box(4,13,4,12,16,12);
            case DOWN->box(4,0,4,12,3,12);
        };
    }
    @Override protected BlockState updateShape(BlockState s,Direction face,BlockState neighbour,LevelAccessor level,BlockPos pos,BlockPos from){
        return face==s.getValue(FACE)?s.setValue(RETRACTED,!closed(neighbour)):s;
    }
    static boolean entrance(BlockState s){
        return s.hasProperty(BlockStateProperties.OPEN) &&
            (s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock ||
             s.getBlock() instanceof FenceGateBlock || s.getBlock() instanceof GateBlock || s.getBlock() instanceof GateLeaf);
    }
    private static boolean closed(BlockState s){return entrance(s) && !s.getValue(BlockStateProperties.OPEN);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
        var at=ctx.getClickedPos();Direction side=ctx.getClickedFace().getOpposite();
        var w=ctx.getLevel();var door=at.relative(side);
        if(!w.hasChunkAt(door) || !closed(w.getBlockState(door)))return null;
        return defaultBlockState().setValue(FACE,side);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState s){return new Witness(pos,s);}
    @Override public void setPlacedBy(Level w,BlockPos pos,BlockState state,LivingEntity who,ItemStack held){
        if(w instanceof ServerLevel level && who instanceof ServerPlayer p && w.getBlockEntity(pos) instanceof Witness seal){
            seal.bind(p.getUUID(),level.getBlockState(pos.relative(state.getValue(FACE))));
            level.scheduleTick(pos,this,2);
        }
    }
    @Override protected void neighborChanged(BlockState s,Level level,BlockPos pos,Block neighbor,BlockPos from,boolean moving){
        if(level instanceof ServerLevel w && !s.getValue(BROKEN) && from.equals(pos.relative(s.getValue(FACE)))){
            // The neighboring block has already changed. Detect physical
            // removal now; opening is attributed by the actual transition hook.
            if(canObserve(w,pos) && w.hasChunkAt(from) && !RaidPolicy.held(w,from) &&
                w.getBlockEntity(pos) instanceof Witness seal && !seal.matches(w.getBlockState(from)))seal.mark(w);
            else w.scheduleTick(pos,this,1);
        }
    }
    private static boolean canObserve(ServerLevel w,BlockPos at){
        var service=ShelterService.forLevel(w);
        return service!=null && !service.paused() && !service.reserved(at) && !RaidPolicy.held(w,at);
    }
    @Override protected void tick(BlockState state,ServerLevel w,BlockPos at,RandomSource random){
        var door=at.relative(state.getValue(FACE));
        if(w.hasChunkAt(door) && state.getValue(RETRACTED)==closed(w.getBlockState(door)))
            w.setBlock(at,state.cycle(RETRACTED),Block.UPDATE_CLIENTS);
        if(!state.getValue(BROKEN) && w.getBlockEntity(at) instanceof Witness seal && seal.owner!=null){
            if(canObserve(w,at) && w.hasChunkAt(door) && !RaidPolicy.held(w,door)){
                var actual=w.getBlockState(door);
                if(!seal.matches(actual))seal.mark(w);
                else if(actual.getValue(BlockStateProperties.OPEN)){
                    // FrostBases gate writes are attributed by DoorControl.
                    var gate=GateBlock.root(w,door);
                    if(gate!=null && gate.access.contactTick+4>=w.getGameTime())
                        seal.opened(w,gate.access.contactActor);
                    else if(!seal.ownerOpened)seal.mark(w);
                }else if(seal.ownerOpened){seal.ownerOpened=false;seal.setChanged();}
            }
            if(w.getBlockState(at).getBlock() instanceof MechanicalSeal && !w.getBlockState(at).getValue(BROKEN))
                w.scheduleTick(at,this,40+Math.floorMod(at.hashCode(),21));
        }
    }
    // A real vanilla event covers even a foreign opening closed within the next two ticks.
    // No map of doors or visitors and no persistent source identity.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void event(VanillaGameEvent e){
        boolean opened=e.getVanillaEvent()==GameEvent.BLOCK_OPEN,closing=e.getVanillaEvent()==GameEvent.BLOCK_CLOSE,
            removed=e.getVanillaEvent()==GameEvent.BLOCK_DESTROY;
        if(!opened && !closing && !removed || !(e.getLevel() instanceof ServerLevel w) || ShelterService.forLevel(w)==null)return;
        var at=BlockPos.containing(e.getEventPosition());
        if(!w.hasChunkAt(at))return;
        var s=w.getBlockState(at);
        if(removed){
            for(Direction side:Direction.values()){
                var pos=at.relative(side);
                if(!w.hasChunkAt(pos))continue;
                var state=w.getBlockState(pos);
                if(state.getBlock() instanceof MechanicalSeal && !state.getValue(BROKEN) &&
                    state.getValue(FACE)==side.getOpposite() && canObserve(w,pos) && !RaidPolicy.held(w,at) &&
                    w.getBlockEntity(pos) instanceof Witness seal && !seal.matches(s))seal.mark(w);
            }
            return;
        }
        if(!entrance(s))return;
        UUID actor=YardPractice.actor(e.getCause());
        notifyAround(w,at,opened,actor);
        if(s.getBlock() instanceof DoorBlock){
            var other=s.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER?at.below():at.above();
            if(w.hasChunkAt(other) && w.getBlockState(other).is(s.getBlock()))notifyAround(w,other,opened,actor);
        }
    }
    static void gateChanged(ServerLevel w,BlockPos door,boolean opening,UUID actor){
        notifyAround(w,door,opening,actor);
    }
    private static void notifyAround(ServerLevel w,BlockPos door,boolean opening,UUID actor){
        for(Direction side:Direction.values()){
            BlockPos pos=door.relative(side);
            if(!w.hasChunkAt(pos))continue;
            var state=w.getBlockState(pos);
            if(!(state.getBlock() instanceof MechanicalSeal) || state.getValue(BROKEN) ||
                state.getValue(FACE)!=side.getOpposite() || !canObserve(w,pos) || RaidPolicy.held(w,door))continue;
            if(w.getBlockEntity(pos) instanceof Witness seal && seal.matches(w.getBlockState(door))){
                if(opening)seal.opened(w,actor);
                else if(seal.ownerOpened){seal.ownerOpened=false;seal.setChanged();}
            }
        }
    }
    private static boolean accessible(ServerPlayer p,BlockPos pos){
        var s=ShelterService.forLevel(p.serverLevel());
        return s!=null && s.mayWire(p,pos) && p.mayBuild() && p.canInteractWithBlock(pos,0) &&
            p.containerMenu.getCarried().isEmpty();
    }
    private static void read(ServerPlayer p,Witness seal){
        if(!YardPractice.owns(p,seal.owner)){ShelterService.hint(p,"Чужая пломба.");return;}
        ShelterService.hint(p,seal.getBlockState().getValue(BROKEN)?"Пломба нарушена.":"Пломба цела.");
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level w,BlockPos pos,Player who,BlockHitResult hit){
        if(who instanceof ServerPlayer p && w.getBlockEntity(pos) instanceof Witness seal && accessible(p,pos)){
            if(p.isShiftKeyDown() && YardPractice.owns(p,seal.owner))seal.mark(p.serverLevel());
            read(p,seal);
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack held,BlockState state,Level w,BlockPos pos,Player who,
        InteractionHand hand,BlockHitResult hit){
        if(held.is(FrostBases.MECHANICAL_SEAL_KIT.get())){
            if(who instanceof ServerPlayer p && w instanceof ServerLevel level && level.getBlockEntity(pos) instanceof Witness seal){
                if(!accessible(p,pos) || !YardPractice.owns(p,seal.owner)){ShelterService.hint(p,"Чужая пломба.");return ItemInteractionResult.SUCCESS;}
                var door=pos.relative(state.getValue(FACE));
                if(state.getValue(BROKEN) && permittedDoor(p, pos,door) && closed(level.getBlockState(door))){
                    if(level.setBlock(pos,state.setValue(BROKEN,false).setValue(RETRACTED,false),Block.UPDATE_CLIENTS)){
                        seal.bind(p.getUUID(),level.getBlockState(door));
                        level.scheduleTick(pos,this,2);
                        if(!p.isCreative())held.shrink(1);
                        ShelterService.hint(p,"Новая пломба поставлена.");
                    }
                }else ShelterService.hint(p,state.getValue(BROKEN)?"Закрой свой вход перед заменой.":"Пломба цела.");
            }
            return ItemInteractionResult.sidedSuccess(w.isClientSide);
        }
        return held.isEmpty()?ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION:ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }
    private static boolean permittedDoor(ServerPlayer p,BlockPos at,BlockPos door){
        if(YardPractice.raiding(p))return false;
        var w=p.serverLevel();var service=ShelterService.forLevel(w);
        if(service==null || !service.mayWire(p,at) || !w.hasChunkAt(door) || !service.mayWire(p,door) || !p.mayBuild())return false;
        var here=service.store.at(at);var target=service.store.at(door);
        if(here!=target || target!=null && !target.owner().equals(p.getUUID()))return false;
        var n=GateBlock.root(w,door);
        if(n!=null)return p.getUUID().equals(n.owner());
        UUID builder=BuildLedger.builder(w,door);
        if(builder==null && w.getBlockState(door).getBlock() instanceof DoorBlock)
            builder=BuildLedger.builder(w,w.getBlockState(door).getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER?door.below():door.above());
        return builder==null || builder.equals(p.getUUID());
    }
    static final class Kit extends BlockItem{
        Kit(Block b){super(b,new Item.Properties().stacksTo(64));}
        @Override public InteractionResult place(BlockPlaceContext ctx){
            var stack=ctx.getItemInHand();
            if(stack.has(DataComponents.BLOCK_ENTITY_DATA) || !stack.getOrDefault(DataComponents.BLOCK_STATE,net.minecraft.world.item.component.BlockItemStateProperties.EMPTY).properties().isEmpty())return InteractionResult.FAIL;
            if(!ctx.getLevel().isClientSide){
                var at=ctx.getClickedPos();var door=at.relative(ctx.getClickedFace().getOpposite());
                if(!(ctx.getPlayer() instanceof ServerPlayer p) || !permittedDoor(p,at,door) ||
                    !closed(ctx.getLevel().getBlockState(door))){
                    if(ctx.getPlayer() instanceof ServerPlayer p)ShelterService.hint(p,"Пломба ставится рядом с закрытым своим входом.");
                    return InteractionResult.FAIL;
                }
            }
            return super.place(ctx);
        }
        @Override public void appendHoverText(ItemStack s,TooltipContext c,java.util.List<Component> list,TooltipFlag f){
            list.add(Component.translatable("seal.frostbases.use").withStyle(net.minecraft.ChatFormatting.GRAY));
            list.add(Component.translatable("seal.frostbases.replace").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }
    static final class Witness extends BlockEntity {
        private UUID owner;
        private ResourceLocation target;
        private boolean ownerOpened;
        Witness(BlockPos pos,BlockState s){super(FrostBases.MECHANICAL_WITNESS.get(),pos,s);}
        void bind(UUID who,BlockState entrance){
            owner=who;target=BuiltInRegistries.BLOCK.getKey(entrance.getBlock());ownerOpened=false;setChanged();
        }
        boolean matches(BlockState s){return owner!=null && target!=null && entrance(s) && target.equals(BuiltInRegistries.BLOCK.getKey(s.getBlock()));}
        void opened(ServerLevel w,UUID actor){
            if(owner!=null && owner.equals(actor)){if(!ownerOpened){ownerOpened=true;setChanged();}}
            else mark(w);
        }
        void mark(ServerLevel w){
            var at=worldPosition;var s=w.getBlockState(at);
            if(s.getBlock() instanceof MechanicalSeal && !s.getValue(BROKEN) && canObserve(w,at)){
                w.setBlock(at,s.setValue(BROKEN,true),Block.UPDATE_CLIENTS);
                ownerOpened=false;setChanged();
            }
        }
        @Override protected void saveAdditional(CompoundTag t,HolderLookup.Provider lookup){
            super.saveAdditional(t,lookup);
            if(owner!=null && target!=null){t.putUUID("installer",owner);t.putString("entrance",target.toString());}
            if(ownerOpened)t.putBoolean("own_open",true);
        }
        @Override protected void loadAdditional(CompoundTag t,HolderLookup.Provider lookup){
            super.loadAdditional(t,lookup);
            owner=t.hasUUID("installer")?t.getUUID("installer"):null;
            target=ResourceLocation.tryParse(t.getString("entrance"));
            ownerOpened=t.getBoolean("own_open");
        }
        @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup){return new CompoundTag();}
        @Override public void onLoad(){
            super.onLoad();
            if(level instanceof ServerLevel w)w.scheduleTick(worldPosition,getBlockState().getBlock(),2);
        }
    }
}
