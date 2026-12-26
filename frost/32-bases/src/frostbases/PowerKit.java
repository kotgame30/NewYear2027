package frostbases;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Moving a machine in survival carries its exact remaining FE, never its owner or switches. */
public final class PowerKit extends BlockItem {
    /** Construction geometry only. Do not query ownership or claim boundaries when aiming. */
    public record Fitting(PowerType type,net.minecraft.core.Direction facing,List<BlockPos> cells,boolean clear) {}
    public static Fitting fitting(BlockPlaceContext ctx){
        if(!(ctx.getItemInHand().getItem() instanceof PowerKit kit) || !ctx.canPlace() || kit.type.door())return null;
        var state=kit.getBlock().getStateForPlacement(ctx);
        if(state==null)return null;
        var dir=(kit.type==PowerType.CABLE || kit.type==PowerType.DUCT)?net.minecraft.core.Direction.NORTH:
            state.getValue(((PowerBlock)kit.getBlock()).facingKey());
        var root=ctx.getClickedPos().immutable();
        var cells=new java.util.ArrayList<BlockPos>(4);
        var w=ctx.getLevel();
        boolean clear=true;
        for(int i=0;i<kit.type.cells();i++){
            var at=i==0?root:PowerFoot.other(state,root,i);
            cells.add(at);
            clear&=w.hasChunkAt(at) && !w.isOutsideBuildHeight(at) && w.getWorldBorder().isWithinBounds(at) &&
                w.getFluidState(at).isEmpty() && (i==0 || w.getBlockState(at).canBeReplaced());
        }
        if(kit.type.bracket() && PowerBlock.cameraMount(w,root,dir)==null)clear=false;
        return new Fitting(kit.type,dir,cells,clear);
    }
    final PowerType type;

    PowerKit(PowerBlock block) {
        super(block, new Item.Properties().stacksTo(block.type.paired() || block.type.buffer() && block.type != PowerType.CABLE ? 1 : 64));
        type = block.type;
    }

    ItemStack stack(EquipmentSeries series, int stored) {
        ItemStack kit = new ItemStack(this);
        kit.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(Equipment.SERIES, series));
        kit.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(series.ordinal()+1));
        if (type.buffer() && stored > 0) CustomData.update(DataComponents.CUSTOM_DATA, kit, t -> t.putInt("remaining_fe", stored));
        return kit;
    }
    static int carried(ItemStack stack, PowerType type) {
        if (!type.buffer()) return 0;
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : Math.max(0, data.copyTag().getInt("remaining_fe"));
    }
    @Override public Component getName(ItemStack stack) {
        return Component.translatable(getBlock().getDescriptionId() + "." + Equipment.Kit.series(stack).getSerializedName());
    }
    @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> out, TooltipFlag flag) {
        EquipmentSeries finish = Equipment.Kit.series(stack);
        boolean expanded=BenchNotes.detail(out,type.id(),finish);
        if(expanded)BenchNotes.rating(out,type);
        if(expanded && finish==EquipmentSeries.PHINEAS &&
            !type.station() && !type.plant() && type!=PowerType.CABLE && type!=PowerType.CALL && type!=PowerType.SECRET)
            out.add(Component.literal("Красная кнопка — розыгрыш").withStyle(ChatFormatting.GOLD));
        var data=stack.get(DataComponents.CUSTOM_DATA);
        if(type.air())AirUnit.tooltip(type,data,out);
        if((type==PowerType.SLUICE || type==PowerType.CISTERN) && data!=null && data.copyTag().getInt("tank")>0)
            out.add(Component.literal("В баке · "+data.copyTag().getInt("tank")/1000+" полных вёдер").withStyle(ChatFormatting.AQUA));
        if(data!=null && (type.guard() || type==PowerType.DIFFUSER)){
            var bag=data.copyTag().getCompound("supply");
            if(bag.contains("stock")){
                String title=switch(type){
                    case SNARE->"Нити";
                    case SENTRY->"Снежки";
                    default->Still.name(bag.getInt("brew"));
                };
                out.add(Component.literal(title+" · "+bag.getInt("stock")+(bag.contains("measure")?" + остаток":"")+
                        " · без взвода").withStyle(ChatFormatting.GREEN));
            }
        }
        int left = carried(stack, type);
        if (left > 0) out.add(Component.translatable("power.frostbases.carried", left).withStyle(ChatFormatting.GREEN));
    }
    @Override public InteractionResult place(BlockPlaceContext ctx) {
        var stack = ctx.getItemInHand();
        if (stack.has(DataComponents.BLOCK_ENTITY_DATA) ||
            stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                .properties().keySet().stream().anyMatch(k -> !k.equals("series"))) return InteractionResult.FAIL;
        return super.place(ctx);
    }

    private boolean free(BlockPlaceContext ctx, BlockPos p) {
        var w = ctx.getLevel();
        var player = ctx.getPlayer();
        if (player == null || w.isOutsideBuildHeight(p) || !w.hasChunkAt(p) || !w.getWorldBorder().isWithinBounds(p) ||
            !w.mayInteract(player, p) || !w.getFluidState(p).isEmpty()) return false;
        var s = ShelterService.forLevel(w);
        if (w.isClientSide) return true;
        if (s == null || !(player instanceof ServerPlayer sp) || !s.mayWire(sp,p)) return false;
        // The field coil is mechanically separate. It has no FE socket or path into a foreign bus.
        if (type==PowerType.MOTH || !type.access() && !type.station()) return true;
        Base here = s.store.at(p);
        return here == s.store.at(ctx.getClickedPos()) && (here == null || YardPractice.owns(sp,here.owner()));
    }
    boolean supported(BlockPlaceContext ctx,BlockPos at) {
        var w=ctx.getLevel();
        var floor=at.below();
        if (!w.hasChunkAt(floor)) return false;
        BlockState below=w.getBlockState(floor);
        return below.isFaceSturdy(w,floor,net.minecraft.core.Direction.UP) ||
            type.electric() && below.getBlock() instanceof PowerBlock wire && wire.type==PowerType.CABLE;
    }
    @Override protected boolean placeBlock(BlockPlaceContext ctx, BlockState state) {
        var w = ctx.getLevel();
        var root = ctx.getClickedPos();
        if ((type.access() || type.station()) && !free(ctx,root)) {
            if (ctx.getPlayer() instanceof ServerPlayer p)
                ShelterService.hint(p, "Для монтажа нужен свободный участок или своё убежище.");
            return false;
        }
        if (!free(ctx, root)) {
            if (ctx.getPlayer() instanceof ServerPlayer p) ShelterService.hint(p, "Здесь нельзя ставить оборудование. Выберите сухое место за пределами общей площадки.");
            return false;
        }
        if (type.door() && (!supported(ctx,root) || type.wide() && !supported(ctx,PowerFoot.other(state,root,1)))) {
            if (ctx.getPlayer() instanceof ServerPlayer p) PhysicalPanel.hint(p,"support");
            return false;
        }
        if(type.bracket() && PowerBlock.cameraMount(w,root,state.getValue(((PowerBlock)getBlock()).facingKey()))==null){
            if(ctx.getPlayer() instanceof ServerPlayer p)
                ShelterService.hint(p,"Прибору нужна опора: стена сзади, пол или потолок.");
            return false;
        }
        if (!type.paired()) return super.placeBlock(ctx, state);
        for (int i = 1; i < type.cells(); i++) {
            var other = PowerFoot.other(state, root, i);
            var part = PowerFoot.part(state, i);
            if (!free(ctx, other) || !w.getBlockState(other).canBeReplaced() ||
                    !w.isUnobstructed(part, other, CollisionContext.of(ctx.getPlayer()))) {
                if (ctx.getPlayer() instanceof ServerPlayer p)
                    p.displayClientMessage(Component.translatable("power.frostbases.space." + type.id()), true);
                return false;
            }
        }
        if (!super.placeBlock(ctx, state)) return false;
        for (int i = 1; i < type.cells(); i++) {
            var other = PowerFoot.other(state, root, i);
            if (!w.getBlockState(other).canBeReplaced() ||
                    !w.setBlock(other, PowerFoot.part(state, i), Block.UPDATE_CLIENTS)) {
                w.removeBlock(root, false);
                return false;
            }
        }
        if (type==PowerType.SECRET && !w.isClientSide && w.getBlockEntity(root) instanceof PowerNode node)
            node.access.installCover();
        return true;
    }
}
