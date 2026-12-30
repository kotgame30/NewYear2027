package frostbases;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.registries.*;

/** Static block states only. A damaged wall has no owner, ticker, energy or inventory. */
public final class Fort {
    static final IntegerProperty SCAR = IntegerProperty.create("fracture",0,2);
    enum Material {
        TIMBER(1, 16, 5, 65, 50, SoundType.WOOD),
        MASONRY(2, 32, 12, 125, 85, SoundType.DEEPSLATE_BRICKS),
        CONCRETE(3, 54, 25, 230, 145, SoundType.TUFF),
        STEEL(4, 87, 42, 380, 215, SoundType.METAL),
        COMPOSITE(5, 128, 68, 550, 310, SoundType.NETHERITE_BLOCK),
        ARMOUR_GLASS(2, 27, 16, 110, 67, SoundType.GLASS),
        BLAST_PANEL(3, 46, 1200, 170, 88, SoundType.METAL),
        BAFFLE(1, 14, 4, 50, 37, SoundType.WOOL),
        CLADDING(2, 26, 10, 98, 68, SoundType.WOOD);

        final int tier, manual, drill;
        final float strength, resistance;
        final SoundType sound;
        Material(int tier, float strength, float resistance, int manual, int drill, SoundType sound) {
            this.tier=tier;
            this.manual=manual;
            this.drill=drill;
            this.strength=strength;
            this.resistance=resistance;
            this.sound=sound;
        }
        String id() { return name().toLowerCase(Locale.ROOT); }
        BlockBehaviour.Properties properties() {
            return BlockBehaviour.Properties.of().strength(strength,resistance).sound(sound)
                .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK);
        }
    }

    interface Armour { Material material(); }
    private static final List<DeferredHolder<Item,BlockItem>> PIECES = new ArrayList<>();
    static void register(DeferredRegister<Block> blocks, DeferredRegister<Item> items) {
        for (Material m : Material.values()) {
            if (m.ordinal()<5) {
                var full=add(blocks,items,m,"",()->new Cube(m));
                add(blocks,items,m,"_stairs",()->new Steps(m,full.get().defaultBlockState()));
                add(blocks,items,m,"_slab",()->new Slab(m));
                add(blocks,items,m,"_panel",()->new Plate(m));
            } else if (m==Material.ARMOUR_GLASS) add(blocks,items,m,"",Window::new);
            else add(blocks,items,m,"",()->new Plate(m));
        }
    }
    private static DeferredHolder<Block,Block> add(DeferredRegister<Block> blocks,DeferredRegister<Item> items,
            Material m,String suffix,java.util.function.Supplier<Block> make) {
        var id=m.id()+suffix;
        var block=blocks.register(id,make);
        PIECES.add(items.register(id,()->new BlockItem(block.get(),new Item.Properties()) {
            @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> lines, TooltipFlag flag) {
                lines.add(Component.translatable("fort.frostbases."+m.id()).withStyle(ChatFormatting.GOLD));
                if (getBlock() instanceof Plate) lines.add(Component.translatable("fort.frostbases.mount").withStyle(ChatFormatting.GRAY));
                else if (getBlock() instanceof Slab) lines.add(Component.literal("Две плиты образуют целый блок.").withStyle(ChatFormatting.GRAY));
                else if (getBlock() instanceof Steps) lines.add(Component.literal("Повтори форму ступеней в прочной стене.").withStyle(ChatFormatting.GRAY));
                if(BenchNotes.expanded.getAsBoolean()) {
                    lines.add(Component.literal("Трещины ускоряют пролом.").withStyle(ChatFormatting.GOLD));
                    lines.add(Component.literal("ПКМ с ремкомплектом по трещине.").withStyle(ChatFormatting.AQUA));
                }else lines.add(Component.literal("Shift · ремонт").withStyle(ChatFormatting.GOLD));
            }
        }));
        return block;
    }
    static void tab(net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent tab) {
        for (var piece : PIECES) tab.accept(piece.get());
    }
    public static boolean acoustic(BlockState s) {
        return s.getBlock() instanceof Plate p && p.kind==Material.BAFFLE;
    }
    static int scar(BlockState s) { return s.hasProperty(SCAR) ? s.getValue(SCAR) : 0; }
    static int fraction(BlockState s) {
        if (s.getBlock() instanceof Slab && s.getValue(SlabBlock.TYPE)!=SlabType.DOUBLE) return 70;
        if (s.getBlock() instanceof Plate p && p.kind.ordinal()<5) return 60;
        if (s.getBlock() instanceof Steps) return 85;
        return 100;
    }
    static int ticks(BlockState s,int length) {
        return Math.max(12,(int)((long)length*fraction(s)*(100-30*scar(s))/10000));
    }
    static float pace(BlockState s, float vanilla) {
        var m=((Armour)s.getBlock()).material();
        return Math.min(1f/ticks(s,m.manual), vanilla*10000f/(fraction(s)*(100-30*scar(s))));
    }
    private static final class Cube extends Block implements Armour {
        final Material kind;
        Cube(Material m) { super(m.properties()); kind=m; }
        public Material material() { return kind; }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(SCAR); }
        @Override protected float getDestroyProgress(BlockState s, Player p, BlockGetter w, BlockPos pos) {
            return pace(s,super.getDestroyProgress(s,p,w,pos));
        }
    }
    private static final class Steps extends StairBlock implements Armour {
        final Material kind;
        Steps(Material m,BlockState full) { super(full,m.properties()); kind=m; }
        public Material material() { return kind; }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(SCAR);
        }
        @Override protected float getDestroyProgress(BlockState s, Player p, BlockGetter w, BlockPos pos) {
            return pace(s,super.getDestroyProgress(s,p,w,pos));
        }
    }
    private static final class Slab extends SlabBlock implements Armour {
        final Material kind;
        Slab(Material m) { super(m.properties()); kind=m; }
        public Material material() { return kind; }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(SCAR);
        }
        @Override protected float getDestroyProgress(BlockState s, Player p, BlockGetter w, BlockPos pos) {
            return pace(s,super.getDestroyProgress(s,p,w,pos));
        }
    }
    private static final class Window extends TransparentBlock implements Armour {
        Window() {
            super(Material.ARMOUR_GLASS.properties().noOcclusion().isViewBlocking((s,w,p)->false)
                .isSuffocating((s,w,p)->false));
        }
        public Material material() { return Material.ARMOUR_GLASS; }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(SCAR); }
        @Override protected float getDestroyProgress(BlockState s, Player p, BlockGetter w, BlockPos pos) {
            return pace(s,super.getDestroyProgress(s,p,w,pos));
        }
    }
    private static final class Plate extends Block implements Armour {
        private static final VoxelShape[] EDGE={box(0,0,0,16,5,16),box(0,11,0,16,16,16),
            box(0,0,0,16,16,5),box(0,0,11,16,16,16),box(0,0,0,5,16,16),box(11,0,0,16,16,16)};
        final Material kind;
        Plate(Material m) { super(m.properties().noOcclusion()); kind=m; }
        public Material material() { return kind; }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
            b.add(SCAR, BlockStateProperties.FACING);
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
            var direction=c.getClickedFace();
            if (c.isSecondaryUseActive()) direction=c.getHorizontalDirection().getOpposite();
            return defaultBlockState().setValue(BlockStateProperties.FACING,direction);
        }
        @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx) {
            return EDGE[s.getValue(BlockStateProperties.FACING).getOpposite().ordinal()];
        }
        @Override protected float getDestroyProgress(BlockState s, Player p, BlockGetter w, BlockPos pos) {
            return pace(s,super.getDestroyProgress(s,p,w,pos));
        }
    }

    private Fort() {}
}
