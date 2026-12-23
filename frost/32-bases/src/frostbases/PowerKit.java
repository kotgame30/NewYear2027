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
        super(block, new Item.Properties().stacksTo(block.type.paired() ? 1 : 64));
        type = block.type;
    }

    ItemStack stack(EquipmentSeries series, int stored) {
        ItemStack kit = new ItemStack(this);
        kit.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(Equipment.SERIES, series));
        kit.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(series.ordinal()+1));
        if ((type.paired() || type == PowerType.CABLE) && stored > 0) CustomData.update(DataComponents.CUSTOM_DATA, kit, t -> t.putInt("remaining_fe", stored));
        return kit;
    }
    static int carried(ItemStack stack, PowerType type) {
        if (!type.paired() && type != PowerType.CABLE) return 0;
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
        return w.isClientSide || s != null && player instanceof ServerPlayer sp && s.mayWire(sp, p);
    }
    @Override protected boolean placeBlock(BlockPlaceContext ctx, BlockState state) {
        var w = ctx.getLevel();
        var root = ctx.getClickedPos();
        if (!free(ctx, root)) {
            if (ctx.getPlayer() instanceof ServerPlayer p) ShelterService.hint(p, "Здесь нельзя ставить оборудование. Выберите сухое место за пределами общей площадки.");
            return false;
        }
        if (!type.paired()) return super.placeBlock(ctx, state);
        var other = PowerFoot.other(state, root);
        var part = PowerFoot.part(state);
        if (!free(ctx, other) || !w.getBlockState(other).canBeReplaced() ||
                !w.isUnobstructed(part, other, CollisionContext.of(ctx.getPlayer()))) {
            if (ctx.getPlayer() instanceof ServerPlayer p)
                ShelterService.hint(p, type == PowerType.GENERATOR ? "Оставьте свободный блок справа от двигателя." : "Освободите место сверху для батареи.");
            return false;
        }
        if (!super.placeBlock(ctx, state)) return false;
        if (w.getBlockState(other).canBeReplaced() && w.setBlock(other, part, Block.UPDATE_CLIENTS)) return true;
        w.removeBlock(root, false);
        return false;
    }
}
