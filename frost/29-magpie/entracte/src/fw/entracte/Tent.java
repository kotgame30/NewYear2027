package fw.entracte;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Tent {
    static final org.slf4j.Logger LOG = LogUtils.getLogger();
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, "entracte");
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, "entracte");
    private static final DeferredRegister<BlockEntityType<?>> TYPES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "entracte");
    private static final DeferredHolder<Block, TentBlock.Center> CENTER = BLOCKS.register("tent", TentBlock.Center::new);
    private static final DeferredHolder<Block, TentBlock> PANEL = BLOCKS.register("panel", TentBlock::new);
    private static final DeferredHolder<Item, Case> CASE = ITEMS.register("case", Case::new);
    private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TentState>> TYPE =
        TYPES.register("tent", () -> BlockEntityType.Builder.of(TentState::new, CENTER.get()).build(null));

    public static void register(IEventBus mod) {
        BLOCKS.register(mod);
        ITEMS.register(mod);
        TYPES.register(mod);
    }

    public static Item item() { return CASE.get(); }
    public static BlockEntityType<TentState> type() { return TYPE.get(); }

    // row-major x, z, y, with center index 4 in the lowest layer
    static final int HUB = 4;
    static BlockPos cell(BlockPos center, int index) {
        return center.offset(TentGeometry.dx(index), TentGeometry.dy(index), TentGeometry.dz(index));
    }
    static BlockPos center(BlockPos cell, BlockState state) {
        int i = state.getValue(TentBlock.CELL);
        return cell.offset(-TentGeometry.dx(i), -TentGeometry.dy(i), -TentGeometry.dz(i));
    }

    public static TentState at(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return null;
        return at(level, pos, level.getBlockState(pos));
    }

    static TentState at(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof TentBlock)) return null;
        BlockPos p = center(pos, state);
        if (!level.isLoaded(p) || !level.getBlockState(p).is(CENTER.get())) return null;
        return level.getBlockEntity(p) instanceof TentState tent && !tent.isRemoved() ? tent : null;
    }

    static boolean occupied(Level level, AABB area) {
        return !level.getEntitiesOfClass(LivingEntity.class, area,
            e -> e.isAlive() && !e.isSpectator()).isEmpty();
    }

    static AABB footprint(BlockPos center) {
        return new AABB(-1, 0, -1, 2, 3, 2).move(center);
    }

    // A compact whitelist, never arbitrary replaceable blocks, containers, crops or fluids.
    static int cover(BlockState s) {
        if (s.isAir()) return 0;
        if (s.is(Blocks.SNOW)) {
            int layers = s.getValue(SnowLayerBlock.LAYERS);
            return layers < 8 ? layers : -1;
        }
        if (s.is(Blocks.SHORT_GRASS)) return 9;
        if (s.is(Blocks.FERN)) return 10;
        return -1;
    }

    static void uncover(ServerLevel level, BlockPos center, byte[] cover) {
        for (int i = 0; i < 9; i++) {
            int kind = cover[i];
            if (kind < 1 || kind == 8 || kind > 10) continue;
            BlockPos p = cell(center,i);
            BlockState ground = switch (kind) {
                case 9 -> Blocks.SHORT_GRASS.defaultBlockState();
                case 10 -> Blocks.FERN.defaultBlockState();
                default -> Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS,kind);
            };
            if (level.isLoaded(p) && level.getBlockState(p).isAir() && ground.canSurvive(level,p))
                level.setBlock(p,ground,Block.UPDATE_ALL);
        }
    }

    private static String pitch(ServerLevel level, BlockPos center, Direction facing, Player player) {
        var ledger = CaseLedger.of(level);
        var id = player.getUUID();
        if (!ledger.earned(id)) return "Сначала победи Сороку в театре";
        if (ledger.pitched(id)) return "У тебя уже стоит палатка · адрес в /tent";
        if (ledger.waiting(id)) return "Сначала забери свой чехол";
        if (!player.mayBuild()) return "Здесь нельзя строить";
        byte[] floor = new byte[9];
        BlockPos[] cells = new BlockPos[27];
        for (int i = 0; i < cells.length; i++) {
            BlockPos p = cells[i] = cell(center,i);
            if (level.isOutsideBuildHeight(p) || !level.isLoaded(p) || !level.getWorldBorder().isWithinBounds(p)
                || !level.mayInteract(player,p)) return "Палатка выходит за границу доступной зоны";
            var state = level.getBlockState(p);
            int kind = cover(state);
            if (kind < 0 || (i >= 9 && kind != 0) || state.hasBlockEntity() || !state.getFluidState().isEmpty())
                return "Нужно свободное место 3×3 высотой 3 блока";
            if (i < 9) {
                var base = level.getBlockState(p.below());
                if (base.hasBlockEntity() || !base.getFluidState().isEmpty()
                    || !base.isFaceSturdy(level,p.below(),Direction.UP))
                    return "Нужна ровная твёрдая площадка 3×3";
                floor[i] = (byte)kind;
            }
        }
        if (occupied(level,footprint(center))) return "Отойди на пару шагов и освободи площадку 3×3";
        // Some workshop guards inspect only the first position of a multi-place.
        // Query each empty/covered cell before touching anything. The usual transaction still runs.
        for (BlockPos p : cells) {
            if (EventHooks.onBlockPlace(player,BlockSnapshot.create(level.dimension(),level,p),Direction.UP))
                return "Здесь нельзя строить · выбери место за границей охраняемой зоны";
        }
        for (int i = 0; i < cells.length; i++) {
            BlockPos p = cells[i];
            BlockState state = (i == HUB ? CENTER.get() : PANEL.get()).defaultBlockState().setValue(TentBlock.CELL,i);
            if (cover(level.getBlockState(p)) != (i < 9 ? floor[i] : 0)
                    || !level.setBlock(p,state,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) {
                remove(level,center);
                uncover(level,center,floor);
                return "Не удалось разложить чехол здесь";
            }
        }
        TentState tent = at(level,center);
        if (tent == null) {
            remove(level,center);
            uncover(level,center,floor);
            return "Не удалось разложить чехол";
        }
        tent.deploy(facing,player,floor);
        player.getInventory().setChanged();
        return null;
    }

    // Only remove this exact tent's cells. An ordinary block, even one replacing
    // part of the footprint, must never be replaced by /tent reset or rollback.
    public static boolean remove(ServerLevel level, BlockPos center) {
        if (!EntrActe.active(level) || !level.hasChunksAt(center.offset(-1,0,-1),center.offset(1,2,1)))
            return false;
        boolean removed = clearCell(level, center, HUB);
        if (!removed) removed = clearPanels(level, center);
        if (removed) LOG.info("ENTRACTE REMOVE center={}", center.toShortString());
        return removed;
    }

    static boolean clearPanels(ServerLevel level, BlockPos center) {
        boolean any = false;
        for (int i = 0; i < 27; i++) if (i != HUB) any |= clearCell(level, center, i);
        return any;
    }

    private static boolean clearCell(ServerLevel level, BlockPos center, int i) {
        BlockPos p = cell(center, i);
        if (!level.isLoaded(p)) return false;
        BlockState s = level.getBlockState(p);
        if (!s.is(i == HUB ? CENTER.get() : PANEL.get()) || s.getValue(TentBlock.CELL) != i) return false;
        return level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static final class Case extends Item {
        Case() { super(new Item.Properties().stacksTo(1)); }

        @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                java.util.List<Component> lines, TooltipFlag flag) {
            lines.add(Component.literal("§eПКМ §7по центру ровного места 3×3 · можно на снегу"));
            lines.add(Component.literal("§eПКМ §7по пологу · открыть или закрыть"));
            lines.add(Component.literal("§eShift + ПКМ §7снаружи · собрать в чехол"));
        }

        @Override public InteractionResult useOn(UseOnContext ctx) {
            Player player = ctx.getPlayer();
            if (player == null || player.isSpectator() || ctx.getHand() != InteractionHand.MAIN_HAND)
                return InteractionResult.PASS;
            // Holding the fold gesture must not immediately pitch the returned case again.
            if (player.isShiftKeyDown()) return InteractionResult.FAIL;
            if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            if (!EntrActe.active(level) || !player.getMainHandItem().is(this) || !player.isAlive())
                return InteractionResult.FAIL;
            BlockPos clicked = ctx.getClickedPos();
            boolean lowCover = cover(level.getBlockState(clicked)) > 0;
            BlockPos center = lowCover ? clicked : clicked.above();
            String reason = !lowCover && ctx.getClickedFace() != Direction.UP
                ? "Нажми ПКМ сверху по земле или снегу"
                : pitch(level,center,ctx.getHorizontalDirection().getOpposite(),player);
            if (reason != null) {
                player.displayClientMessage(Component.literal(reason), true);
                LOG.info("ENTRACTE PLACE rejected actor={} reason={}", player.getId(), reason);
            }
            return InteractionResult.CONSUME;
        }
    }

    private Tent() {}
}
