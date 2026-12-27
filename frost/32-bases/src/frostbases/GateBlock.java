package frostbases;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

public class GateBlock extends PowerBlock {
    /** Client-side fitting only. No permission, owner or block-entity lookup.
     * Only the cells the player is about to occupy and their supports matter. */
    public record Fitting(BlockPos pos,Direction face,PowerType type,boolean supported,boolean room) {}
    public static Fitting fitting(net.minecraft.world.item.context.BlockPlaceContext ctx) {
        if (!(ctx.getItemInHand().getItem() instanceof PowerKit kit) || !kit.type.door() ||
                !(kit.getBlock() instanceof GateBlock gate) || !ctx.canPlace()) return null;
        var level=ctx.getLevel();
        var pos=ctx.getClickedPos().immutable();
        var state=gate.getStateForPlacement(ctx);
        if (state==null || !level.hasChunkAt(pos)) return null;
        boolean supported=kit.supported(ctx,pos) &&
            (!kit.type.wide() || kit.supported(ctx,PowerFoot.other(state,pos,1)));
        boolean room=true;
        for (int i=0;i<kit.type.cells();i++) {
            var cell=i==0?pos:PowerFoot.other(state,pos,i);
            if (!level.hasChunkAt(cell) || level.isOutsideBuildHeight(cell) ||
                    !level.getWorldBorder().isWithinBounds(cell) || !level.getFluidState(cell).isEmpty() ||
                    i>0 && !level.getBlockState(cell).canBeReplaced()) {
                room=false;break;
            }
        }
        return new Fitting(pos,state.getValue(Equipment.FACING),kit.type,supported,room);
    }
    public static boolean open(BlockState s) { return s.getValue(OPEN); }
    static final BooleanProperty OPEN=BlockStateProperties.OPEN;
    static final IntegerProperty SKIN=IntegerProperty.create("facade",0,5);
    private static final VoxelShape[] CLOSED={box(0,0,5,16,16,11),box(5,0,0,11,16,16)};
    private static final VoxelShape[] FRAME={box(0,0,5,1.4,16,11),box(14.6,0,5,16,16,11),
        box(5,0,0,11,16,1.4),box(5,0,14.6,11,16,16)};

    // The lower electric frame spans the cable opening. Its tread is shallow enough for
    // normal walking with two blocks of headroom, even when the feeder is removed.
    private static final VoxelShape[] GRIP={
        Shapes.or(box(0,0,0,3.2,16,16),box(12.8,0,0,16,16,16)),
        Shapes.or(box(0,0,0,16,16,3.2),box(0,0,12.8,16,16,16))};
    static final VoxelShape SILL=box(0,0,0,16,.43,16);
    private static final VoxelShape[] POWERED={Shapes.or(SILL,CLOSED[0]),Shapes.or(SILL,CLOSED[1]),
        Shapes.or(SILL,FRAME[0]),Shapes.or(SILL,FRAME[1]),Shapes.or(SILL,FRAME[2]),Shapes.or(SILL,FRAME[3])};

    GateBlock(PowerType type) {
        super(type);
        registerDefaultState(defaultBlockState().setValue(OPEN,false).setValue(SKIN,0).setValue(Fort.SCAR,0));
    }
    public static int duration(PowerType type) {
        return switch(type) { case SHUTTER -> 14; case SECRET -> 13; case HATCH -> 6; default -> 8; };
    }
    static float hardness(PowerType t) {
        return switch(t) {
            case SHUTTER -> 135;
            case LOCK -> 54;
            case SECRET -> 21;
            default -> 34;
        };
    }
    static int drill(PowerType t) {
        return switch(t) {
            case SHUTTER -> 360;
            case LOCK -> 165;
            case SECRET -> 62;
            default -> 100;
        };
    }

    static PowerNode root(Level w,BlockPos pos) {
        if (!w.hasChunkAt(pos)) return null;
        var state=w.getBlockState(pos);
        if (state.getBlock() instanceof GateLeaf) {
            int i=state.getValue(GateLeaf.SECTION);
            var p=i>1?pos.below():pos;
            var at=i==2?p:p.relative(state.getValue(Equipment.FACING).getClockWise());
            if (!w.hasChunkAt(at) || !(w.getBlockEntity(at) instanceof PowerNode n) || !n.type().door() ||
                    !PowerFoot.other(n.getBlockState(),at,n.type().wide()?i:1).equals(pos) || GateLeaf.part(n.getBlockState(),i)!=state) return null;
            return n;
        }
        return state.getBlock() instanceof GateBlock && w.getBlockEntity(pos) instanceof PowerNode n?n:null;
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(OPEN,SKIN,Fort.SCAR);
    }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
    @Override protected int getLightBlock(BlockState s,BlockGetter w,BlockPos pos) {
        return type==PowerType.SECRET && !open(s)?15:0;
    }
    public static int skin(BlockState s) { return s.getValue(SKIN); }
    public static int damage(BlockState s) { return s.getValue(Fort.SCAR); }
    static VoxelShape shape(BlockState s,boolean secret,boolean right) {
        Direction front=s.getValue(Equipment.FACING);
        boolean z=front.getAxis()==Direction.Axis.Z;
        boolean bottom=s.getBlock() instanceof GateBlock g?g.type.electric():s.getValue(GateLeaf.SECTION)==1;
        if (!s.getValue(OPEN)) return secret?Shapes.block():bottom?POWERED[z?0:1]:CLOSED[z?0:1];
        boolean positive=front.getClockWise().getAxisDirection()==Direction.AxisDirection.POSITIVE;
        int i=(z?0:2)+(positive!=right?1:0);
        return secret?GRIP[z?0:1]:bottom?POWERED[i+2]:FRAME[i];
    }
    @Override public SoundType getSoundType(BlockState s,LevelReader w,BlockPos pos,net.minecraft.world.entity.Entity actor) {
        return type==PowerType.SECRET ? WallCover.appearance(s,w,pos).getSoundType() : s.getSoundType();
    }
    @Override public MapColor getMapColor(BlockState s,BlockGetter w,BlockPos pos,MapColor fallback) {
        return type==PowerType.SECRET && !GateBlock.open(s) ? WallCover.appearance(s,w,pos).getMapColor(w,pos) : fallback;
    }
    @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx) {
        return shape(s,type==PowerType.SECRET,false);
    }
    @Override protected VoxelShape getCollisionShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx) {
        return s.getValue(OPEN)?(type.electric()?SILL:Shapes.empty()):getShape(s,w,p,ctx);
    }
    @Override protected float getDestroyProgress(BlockState s,Player p,BlockGetter w,BlockPos pos) {
        return Math.min(1f/Fort.ticks(s,drill(type)*2),super.getDestroyProgress(s,p,w,pos)*100/(100-30*Fort.scar(s)));
    }
}

/** Upper and secondary cells always resolve back to one controller. Never drop a second kit. */
final class GateLeaf extends Block {
    static final IntegerProperty SECTION=IntegerProperty.create("section",1,3);
    static final EnumProperty<PowerGate> KIND=EnumProperty.create("kind",PowerGate.class);
    enum PowerGate implements net.minecraft.util.StringRepresentable {
        HATCH, LOCK, SHUTTER, SECRET;
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    GateLeaf() {
        super(Properties.of().strength(34,1200).sound(SoundType.METAL).noOcclusion()
            .noLootTable().pushReaction(PushReaction.BLOCK).isSuffocating((s,l,b)->false));
        registerDefaultState(defaultBlockState().setValue(GateBlock.OPEN,false).setValue(GateBlock.SKIN,0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
        b.add(Equipment.FACING,GateBlock.OPEN,SECTION,KIND,GateBlock.SKIN);
    }
    static BlockState part(BlockState s,int index) {
        PowerType t=((PowerBlock)s.getBlock()).type;
        return FrostBases.LEAF.get().defaultBlockState().setValue(Equipment.FACING,s.getValue(Equipment.FACING))
            .setValue(GateBlock.OPEN,s.getValue(GateBlock.OPEN)).setValue(KIND,PowerGate.valueOf(t.name()))
            .setValue(SECTION,t.wide()?index:2).setValue(GateBlock.SKIN,s.getValue(GateBlock.SKIN));
    }
    @Override protected RenderShape getRenderShape(BlockState s) { return s.getValue(KIND)==PowerGate.SECRET?RenderShape.MODEL:RenderShape.INVISIBLE; }
    @Override protected int getLightBlock(BlockState s,BlockGetter w,BlockPos pos) {
        return s.getValue(KIND)==PowerGate.SECRET && !GateBlock.open(s)?15:0;
    }
    @Override public SoundType getSoundType(BlockState s,LevelReader w,BlockPos pos,net.minecraft.world.entity.Entity actor) {
        return s.getValue(KIND)==PowerGate.SECRET ? WallCover.appearance(s,w,pos).getSoundType() : s.getSoundType();
    }
    @Override public MapColor getMapColor(BlockState s,BlockGetter w,BlockPos pos,MapColor fallback) {
        return s.getValue(KIND)==PowerGate.SECRET && !GateBlock.open(s) ? WallCover.appearance(s,w,pos).getMapColor(w,pos) : fallback;
    }
    @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx) {
        return GateBlock.shape(s,s.getValue(KIND)==PowerGate.SECRET,s.getValue(SECTION)!=2);
    }
    @Override protected VoxelShape getCollisionShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx) {
        return s.getValue(GateBlock.OPEN)?(s.getValue(SECTION)==1?GateBlock.SILL:Shapes.empty()):getShape(s,w,p,ctx);
    }
    @Override protected float getDestroyProgress(BlockState s,Player p,BlockGetter w,BlockPos pos) {
        if (w instanceof Level level && GateBlock.root(level,pos) instanceof PowerNode n)
            return n.getBlockState().getDestroyProgress(p,w,n.getBlockPos());
        return super.getDestroyProgress(s,p,w,pos);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack item,BlockState s,Level w,BlockPos pos,Player p,
            InteractionHand hand,BlockHitResult hit) {
        if (item.getItem() instanceof FieldTools) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (p instanceof ServerPlayer sp && GateBlock.root(w,pos) instanceof PowerNode n) {
            if (!p.isShiftKeyDown() && WallCover.accepts(n.type()==PowerType.SECRET,item)) n.access.paint(sp,item,pos);
            else n.access.interact(sp,hand,true);
        }
        return ItemInteractionResult.sidedSuccess(w.isClientSide);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level w,BlockPos pos,Player p,BlockHitResult hit) {
        if (p instanceof ServerPlayer sp && GateBlock.root(w,pos) instanceof PowerNode n)
            n.access.interact(sp,InteractionHand.MAIN_HAND,true);
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
    @Override public ItemStack getCloneItemStack(BlockState s, HitResult hit, LevelReader view, BlockPos pos, Player player) {
        return view instanceof Level w && GateBlock.root(w,pos) instanceof PowerNode n?n.kit(false):ItemStack.EMPTY;
    }
    @Override public boolean onDestroyedByPlayer(BlockState state,Level w,BlockPos pos,Player p,boolean harvest,FluidState fluid) {
        if (w.isClientSide || RaidPolicy.held(w,pos)) return false;
        int idx=state.getValue(SECTION);
        BlockPos at=idx>1?pos.below():pos;
        if (idx!=2) at=at.relative(state.getValue(Equipment.FACING).getClockWise());
        if (!w.hasChunkAt(at) || RaidPolicy.held(w,at)) return false;
        var n=GateBlock.root(w,pos);
        if (n==null) return super.onDestroyedByPlayer(state,w,pos,p,false,fluid);
        return n.editableFootprint() && w.destroyBlock(n.getBlockPos(),!p.isCreative() && harvest,p);
    }
}
