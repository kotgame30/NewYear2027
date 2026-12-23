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
    static final BooleanProperty TALL = BooleanProperty.create("assembled");
    final boolean core;

    Equipment(boolean core) {
        super(Properties.of().strength(5f, 3600000f).sound(SoundType.METAL)
            .noLootTable().noOcclusion().pushReaction(PushReaction.BLOCK));
        this.core = core;
        registerDefaultState(defaultBlockState().setValue(SERIES, EquipmentSeries.STANDARD)
            .setValue(FACING, Direction.NORTH).setValue(FAULT, false).setValue(TALL, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SERIES, FACING, FAULT, TALL);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(TALL, true).setValue(FACING, ctx.getHorizontalDirection().getOpposite())
            .setValue(SERIES, Kit.series(ctx.getItemInHand()));
    }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this)) Assembly.removeParts(level, pos, state);
        super.onRemove(state, level, pos, next, moving);
    }
    @Override public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
            boolean harvest, net.minecraft.world.level.material.FluidState fluid) {
        ShelterService s = ShelterService.forLevel(level);
        if (s != null && RaidPolicy.held(level, pos)) {
            if (!(player instanceof ServerPlayer p) || !(level.getBlockEntity(pos) instanceof Node n)
                    || !s.dismantle(p, n, pos)) return false;
        }
        return super.onDestroyedByPlayer(state, level, pos, player, harvest, fluid);
    }
    @Override public ItemStack getCloneItemStack(BlockState state, net.minecraft.world.phys.HitResult hit,
            net.minecraft.world.level.LevelReader level, BlockPos pos, Player player) {
        return (core ? FrostBases.CORE_KIT : FrostBases.VAULT_KIT).get().stack(state.getValue(SERIES));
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
            ShelterService.signal(n, EquipmentSeries.Signal.INSTALL);
            ShelterService.hint(p, core ? "ПКМ по ядру — выбрать границы убежища" : "ПКМ по сейфу — закрепить его в убежище");
        }
    }
    @Override protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int value) {
        return InatorButton.event(level.getBlockEntity(pos),id) || super.triggerEvent(state,level,pos,id,value);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player who, BlockHitResult hit) {
        if (who instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof Node n) {
            ShelterService s = ShelterService.forLevel(level);
            if (s != null && !InatorButton.press(n,p,hit)) s.interact(p, n);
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
        @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                java.util.List<Component> tooltip, TooltipFlag flag) {
            EquipmentSeries series = series(stack);
            var brand = switch (series) {
                case STANDARD -> net.minecraft.ChatFormatting.GOLD;
                case DESPICABLE -> net.minecraft.ChatFormatting.YELLOW;
                case PHINEAS -> net.minecraft.ChatFormatting.LIGHT_PURPLE;
            };
            tooltip.add(Component.translatable("item.frostbases.series."+series.getSerializedName()).withStyle(brand));
            if (series == EquipmentSeries.PHINEAS)
                tooltip.add(Component.translatable("item.frostbases.phineas.studio").withStyle(net.minecraft.ChatFormatting.AQUA));
            tooltip.add(Component.translatable(((Equipment)getBlock()).core ?
                "item.frostbases.footprint.core" : "item.frostbases.footprint.vault").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        @Override protected boolean placeBlock(BlockPlaceContext ctx, BlockState state) {
            if (!Assembly.fits(ctx, state)) {
                if (ctx.getPlayer() instanceof ServerPlayer p) ShelterService.hint(p, ((Equipment)getBlock()).core ?
                    "Ядру нужны два свободных блока в высоту." : "Освободите место справа и сверху. Весь сейф должен быть внутри базы.");
                return false;
            }
            return super.placeBlock(ctx, state) && Assembly.setParts(ctx.getLevel(), ctx.getClickedPos(), state);
        }
        @Override public InteractionResult place(BlockPlaceContext ctx) {
            var stack = ctx.getItemInHand();
            if (stack.has(DataComponents.BLOCK_ENTITY_DATA) ||
                stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                    .properties().keySet().stream().anyMatch(k -> !k.equals("series"))) return InteractionResult.FAIL;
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
