package frostbases;

import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.*;

/** A pair of public material swatches only. Never copy a block entity, inventory,
 * custom item data, redstone, actual hardness or any of the neighbour's logic. */
public record WallCover(BlockState lower, BlockState upper) {
    public static final int CUSTOM = 5;
    public static final ModelProperty<WallCover> SWATCH = new ModelProperty<>();
    private static final BlockState WOOD = Blocks.SPRUCE_PLANKS.defaultBlockState();
    private static final Block[] STOCK = {Blocks.SPRUCE_PLANKS,Blocks.STONE_BRICKS,
        Blocks.DEEPSLATE_BRICKS,Blocks.BOOKSHELF,Blocks.SNOW_BLOCK};
    static final WallCover FALLBACK = new WallCover(WOOD,WOOD);

    public static BlockState stock(int skin) { return STOCK[Math.clamp(skin,0,STOCK.length-1)].defaultBlockState(); }
    public static boolean dynamic(BlockState s) {
        if (s==null || !s.hasProperty(GateBlock.SKIN) || GateBlock.open(s) || GateBlock.skin(s)!=CUSTOM) return false;
        return s.getBlock() instanceof GateBlock g ? g.type == PowerType.SECRET :
            s.getBlock() instanceof GateLeaf && s.getValue(GateLeaf.KIND)==GateLeaf.PowerGate.SECRET;
    }
    public static boolean upperBlock(BlockState s) { return s.getBlock() instanceof GateLeaf; }

    private static BlockState sample(Block block) {
        if (block==null || block instanceof PowerBlock || block instanceof PowerFoot || block instanceof GateLeaf ||
            !(block.asItem() instanceof BlockItem item) || item.getBlock()!=block) return null;
        var s=block.defaultBlockState();
        if (s.isAir() || s.hasBlockEntity() || !s.canOcclude() || s.getRenderShape()!=RenderShape.MODEL ||
            !s.getFluidState().isEmpty() || s.getLightEmission()!=0 || s.isSignalSource() ||
            !s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,BlockPos.ZERO) ||
            !Block.isShapeFullBlock(s.getShape(EmptyBlockGetter.INSTANCE,BlockPos.ZERO))) return null;
        return s;
    }
    static BlockState material(ItemStack item) {
        return item.getItem() instanceof BlockItem block ? sample(block.getBlock()) : null;
    }
    /** Sample complete courses beside the aperture, never load a chunk to look for one. */
    static WallCover nearby(PowerNode node) {
        var w=node.getLevel();
        var pos=node.getBlockPos();
        var left=pos.relative(node.front().getClockWise());
        var right=pos.relative(node.front().getCounterClockWise());
        BlockState a=course(w,left,right), b=course(w,left.above(),right.above());
        return a==null && b==null ? null : new WallCover(a==null?b:a,b==null?a:b);
    }
    private static BlockState course(Level w,BlockPos left,BlockPos right) {
        var a=w.hasChunkAt(left)?sample(w.getBlockState(left).getBlock()):null;
        var b=w.hasChunkAt(right)?sample(w.getBlockState(right).getBlock()):null;
        return a!=null ? a : b;
    }
    static boolean accepts(boolean secret,ItemStack item) {
        return item.is(Items.BRUSH) || secret && item.getItem() instanceof BlockItem &&
            !(item.getItem() instanceof PowerKit);
    }

    private static String key(BlockState state) { return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(); }
    private static BlockState resolve(String key) {
        var id=ResourceLocation.tryParse(key);
        BlockState state=id==null?null:sample(BuiltInRegistries.BLOCK.getOptional(id).orElse(null));
        return state==null?WOOD:state;
    }
    void write(CompoundTag tag) {
        tag.putString("lower",key(lower));
        tag.putString("upper",key(upper));
    }
    static WallCover read(CompoundTag tag) {
        return tag.contains("lower") ? new WallCover(resolve(tag.getString("lower")),resolve(tag.getString("upper"))) : FALLBACK;
    }
}
