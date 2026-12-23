package frostbases;

import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

/** Only shape, shell and the physical interaction. All authority lives on the server. */
final class Equipment extends Block implements EntityBlock {
    static final EnumProperty<EquipmentSeries> SERIES = EnumProperty.create("series", EquipmentSeries.class);
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    static final BooleanProperty FAULT = BooleanProperty.create("fault");
    final boolean core;

    Equipment(boolean core) {
        super(Properties.of().strength(5f, 3600000f).sound(SoundType.METAL)
            .noLootTable().noOcclusion().pushReaction(PushReaction.BLOCK));
        this.core = core;
        registerDefaultState(defaultBlockState().setValue(SERIES, EquipmentSeries.STANDARD)
            .setValue(FACING, Direction.NORTH).setValue(FAULT, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SERIES, FACING, FAULT);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite())
            .setValue(SERIES, Kit.series(ctx.getItemInHand()));
    }
    @Override protected java.util.List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder loot) {
        var be = loot.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY);
        if (!(be instanceof Node n) || n.getLevel() == null || RaidPolicy.held(n.getLevel(), n.getBlockPos()))
            return java.util.List.of();
        return java.util.List.of((core ? FrostBases.CORE_KIT : FrostBases.VAULT_KIT).get().stack(state.getValue(SERIES)));
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Node(pos, state); }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity who, ItemStack stack) {
        if (who instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof Node n) {
            n.place(p.getUUID());
            ShelterService.hint(p, core ? "ПКМ по ядру — выбрать границы убежища" : "ПКМ по сейфу — закрепить его в убежище");
        }
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player who, BlockHitResult hit) {
        if (who instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof Node n) {
            ShelterService s = ShelterService.forLevel(level);
            if (s != null) s.interact(p, n);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static final class Kit extends BlockItem {
        Kit(Equipment equipment) { super(equipment, new Item.Properties().stacksTo(1)); }
        static EquipmentSeries series(ItemStack stack) {
            var value = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).properties().get("series");
            for (var series : EquipmentSeries.values()) if (series.getSerializedName().equals(value)) return series;
            return EquipmentSeries.STANDARD;
        }
        ItemStack stack(EquipmentSeries series) {
            ItemStack stack = new ItemStack(this);
            stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(SERIES, series));
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(series.ordinal() + 1));
            return stack;
        }
        @Override public Component getName(ItemStack stack) {
            return Component.translatable(getBlock().getDescriptionId() + "." + series(stack).getSerializedName());
        }
        @Override public InteractionResult place(BlockPlaceContext ctx) {
            if (!ctx.getLevel().isClientSide) {
                ShelterService s = ShelterService.forLevel(ctx.getLevel());
                if (s == null || !(ctx.getPlayer() instanceof ServerPlayer p)
                        || !s.mayPlace(p, ctx.getClickedPos(), ((Equipment) getBlock()).core))
                    return InteractionResult.FAIL;
            }
            return super.place(ctx);
        }
    }
}
