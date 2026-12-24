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
final class PowerKit extends BlockItem {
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
        out.add(Component.translatable("power.frostbases.brand." + finish.getSerializedName()).withStyle(switch (finish) {
            case STANDARD -> ChatFormatting.GOLD;
            case DESPICABLE -> ChatFormatting.YELLOW;
            case PHINEAS -> ChatFormatting.LIGHT_PURPLE;
        }));
        if (finish == EquipmentSeries.PHINEAS)
            out.add(Component.translatable("item.frostbases.phineas.studio").withStyle(ChatFormatting.AQUA));
        out.add(Component.translatable("power.frostbases.use." + type.id()).withStyle(ChatFormatting.GRAY));
        out.add(Component.translatable("power.frostbases.port." + type.id()).withStyle(ChatFormatting.DARK_AQUA));
        if (type.station()) out.add(Component.translatable("power.frostbases.action.station").withStyle(ChatFormatting.DARK_GRAY));
        else if (type.door() || !type.access() && type!=PowerType.CALL && type!=PowerType.CABLE)
            out.add(Component.translatable("power.frostbases.action." + (type.door() ? "manage" : "inspect"))
                .withStyle(ChatFormatting.DARK_GRAY));
        if (LineProbe.supports(type))
            out.add(Component.translatable("power.frostbases.action.trace").withStyle(ChatFormatting.AQUA));
        if (type==PowerType.LOCK)
            out.add(Component.translatable("power.frostbases.action.clock_stop").withStyle(ChatFormatting.GOLD));
        if (type==PowerType.SECRET)
            out.add(Component.translatable("door.frostbases.feather_tip").withStyle(ChatFormatting.GOLD));
        if (!type.station() && finish==EquipmentSeries.PHINEAS && type!=PowerType.CABLE && type!=PowerType.CALL && type!=PowerType.SECRET)
            out.add(Component.translatable("power.frostbases.action.red_key").withStyle(ChatFormatting.RED));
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
        return here == s.store.at(ctx.getClickedPos()) && (here == null || here.owner().equals(player.getUUID()));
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
