package fw.lynx;

import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The single authoritative inventory is in the chunk, never in the bag or the owner's character. */
public final class Stash {
    private static final String MOD = "frostlynx", ID = "lynx_stash";
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MOD);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MOD);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MOD);
    private static final DeferredHolder<Block, Cover> COVER = BLOCKS.register(ID, Cover::new);
    private static final DeferredHolder<Item, Bag> BAG = ITEMS.register(ID, Bag::new);
    private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Cache>> CACHE = ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Cache::new, COVER.get()).build(null));
    static final DeferredHolder<MenuType<?>, MenuType<StashMenu>> MENU = MENUS.register(ID,
        () -> IMenuTypeExtension.create((id, inv, data) -> new StashMenu(id, inv, null)));

    public static void register(IEventBus mod) {
        BLOCKS.register(mod);
        ITEMS.register(mod);
        ENTITIES.register(mod);
        MENUS.register(mod);
    }

    public static ItemStack reward() { return new ItemStack(BAG.get()); }

    private static boolean allowed(Player player, Level level, BlockPos pos) {
        return player != null && player.isAlive() && !player.isSpectator() && player.mayBuild()
            && player.level() == level && level.dimension() == Level.OVERWORLD
            && level.getWorldBorder().isWithinBounds(pos) && player.canInteractWithBlock(pos, .25)
            && (level.isClientSide || (player instanceof net.minecraft.server.level.ServerPlayer guest && groundwork.Integrated.questAvailable(guest) && level.mayInteract(player, pos) && !Watch.reserved(pos)));
    }

    private static final class Bag extends BlockItem {
        Bag() { super(COVER.get(), new Item.Properties().stacksTo(1).rarity(Rarity.RARE)); }

        @Override public InteractionResult useOn(UseOnContext use) {
            BlockState clicked = use.getLevel().getBlockState(use.getClickedPos());
            if (use.getClickedFace() != Direction.UP || (!clicked.is(Blocks.SNOW) && !clicked.is(Blocks.SNOW_BLOCK))) {
                if (use.getPlayer() instanceof ServerPlayer p)
                    p.displayClientMessage(Component.literal("Нужен снег. Нажми ПКМ сверху по снежному слою или блоку снега."), true);
                return InteractionResult.FAIL;
            }
            // Replace the exact snow layer, including deep drifts, retaining its thickness.
            // Full snow blocks stay intact. The cover occupies the cell above them.
            BlockPlaceContext ctx = new BlockPlaceContext(use) {
                { if (clicked.is(Blocks.SNOW)) replaceClicked = true; }
            };
            return place(ctx);
        }

        @Override protected BlockState getPlacementState(BlockPlaceContext ctx) {
            Level level = ctx.getLevel();
            BlockPos pos = ctx.getClickedPos();
            if (ctx.getClickedFace() != Direction.UP || !allowed(ctx.getPlayer(), level, pos)) return null;
            BlockState old = level.getBlockState(pos);
            if (!old.is(Blocks.SNOW) && !(old.isAir() && level.getBlockState(pos.below()).is(Blocks.SNOW_BLOCK))) return null;
            int layers = old.is(Blocks.SNOW) ? old.getValue(BlockStateProperties.LAYERS) : 1;
            BlockState result = COVER.get().defaultBlockState().setValue(BlockStateProperties.LAYERS, layers);
            return canPlace(ctx, result) ? result : null;
        }

        @Override public void appendHoverText(ItemStack bag, Item.TooltipContext context, List<Component> text, TooltipFlag flag) {
            text.add(Component.literal("ПКМ сверху по снегу • 3 слота").withStyle(ChatFormatting.AQUA));
            text.add(Component.literal("Закопанное останется после смерти.").withStyle(ChatFormatting.GRAY));
            text.add(Component.literal("Открой рукой. Другие могут раскопать.").withStyle(ChatFormatting.GOLD));
        }
    }

    private static final class Cover extends Block implements EntityBlock {
        Cover() {
            super(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).sound(SoundType.SNOW)
                .strength(.65F).noOcclusion().pushReaction(PushReaction.BLOCK));
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LAYERS, 1));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BlockStateProperties.LAYERS);
        }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return Block.box(0, 0, 0, 16, 2 * state.getValue(BlockStateProperties.LAYERS), 16);
        }
        @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            int height = 2 * (state.getValue(BlockStateProperties.LAYERS) - 1);
            return height == 0 ? net.minecraft.world.phys.shapes.Shapes.empty() : Block.box(0, 0, 0, 16, height, 16);
        }
        @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return Blocks.SNOW.defaultBlockState().canSurvive(level, pos);
        }
        @Override protected BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos, BlockPos neighbour) {
            if (side == Direction.DOWN && !state.canSurvive(level, pos)) return Blocks.AIR.defaultBlockState();
            return super.updateShape(state, side, other, level, pos, neighbour);
        }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Cache(pos, state); }

        @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
            if (placer instanceof Player player && level.getBlockEntity(pos) instanceof Cache cache) {
                cache.owner = player.getUUID();
                cache.setChanged();
            }
        }

        @Override protected ItemInteractionResult useItemOn(ItemStack handItem, BlockState state, Level level, BlockPos pos,
                Player player, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.FAIL;
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (!(player instanceof ServerPlayer sp) || !(level.getBlockEntity(pos) instanceof Cache cache)
                    || !cache.valid(player)) return ItemInteractionResult.FAIL;
            if (!player.getUUID().equals(cache.owner) && !handItem.is(ItemTags.SHOVELS)) {
                player.displayClientMessage(Component.literal("Примятый снег. Нажми ПКМ с лопатой, чтобы раскопать."), true);
                return ItemInteractionResult.CONSUME;
            }
            if (sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new StashMenu(id, inv, cache), getName())).isPresent())
                level.playSound(null, pos, SoundEvents.SNOW_BREAK, SoundSource.BLOCKS, .55f, .8f);
            return ItemInteractionResult.CONSUME;
        }

        @Override protected void onRemove(BlockState old, Level level, BlockPos pos, BlockState next, boolean moving) {
            if (!next.is(this) && !level.isClientSide && !level.restoringBlockSnapshots
                    && level.getBlockEntity(pos) instanceof Cache cache) {
                // The normal loot table drops only the EMPTY bag. Drain this live inventory once.
                cache.released = true;
                Containers.dropContents(level, pos, cache.slots);
            }
            super.onRemove(old, level, pos, next, moving);
        }
    }

    static final class Cache extends BlockEntity {
        private UUID owner;
        private boolean released;
        // Do not expose a Container or an item capability to hoppers underneath the snow.
        final SimpleContainer slots = new SimpleContainer(3);
        Cache(BlockPos pos, BlockState state) {
            super(CACHE.get(), pos, state);
            slots.addListener(ignored -> setChanged());
        }
        boolean valid(Player player) {
            return !released && !isRemoved() && level != null && allowed(player, level, worldPosition)
                && Container.stillValidBlockEntity(this, player);
        }
        @Override public boolean onlyOpCanSetNbt() { return true; }
        @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
            super.saveAdditional(tag, provider);
            if (owner != null) tag.putUUID("Owner", owner);
            ContainerHelper.saveAllItems(tag, slots.getItems(), provider);
        }
        @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
            super.loadAdditional(tag, provider);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            slots.getItems().clear();
            ContainerHelper.loadAllItems(tag, slots.getItems(), provider);
        }
    }
}
