package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static frostbases.PowerType.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

/** Walkable, one-block service ducts. The block state is the skin, never a permission
 * or a flow graph. AirRoute checks live ends separately, including on chunk edges. */
final class AirBlock extends PowerBlock {
    private static final BooleanProperty[] PORT={DOWN,UP,NORTH,SOUTH,WEST,EAST};
    private static final VoxelShape[] PIPE=new VoxelShape[64];
    private static final VoxelShape[] SHUT=new VoxelShape[6],OPEN_END=new VoxelShape[6];
    private static final Map<Player,Boolean> CRAWLING=Collections.synchronizedMap(new WeakHashMap<>());

    static {
        VoxelShape[] wall={box(0,0,0,16,1,16),box(0,15,0,16,16,16),
            box(0,0,0,16,16,1),box(0,0,15,16,16,16),box(0,0,0,1,16,16),box(15,0,0,16,16,16)};
        // Corner posts keep even an all-way junction selectable with an empty hand.
        var frame=Shapes.empty();
        for(int x:new int[]{0,15}) for(int y:new int[]{0,15}) for(int z:new int[]{0,15})
            frame=Shapes.or(frame,box(x,y,z,x+1,y+1,z+1));
        for(int mask=0;mask<64;mask++){
            var shape=frame;
            for(int i=0;i<6;i++)if((mask&(1<<i))==0)shape=Shapes.or(shape,wall[i]);
            PIPE[mask]=shape.optimize();
        }
        for(var d:Direction.values()){
            int k=d.ordinal(),axis=(1<<k)|(1<<d.getOpposite().ordinal());
            OPEN_END[k]=PIPE[axis];
            SHUT[k]=Shapes.or(PIPE[axis],wall[k]);
        }
    }

    AirBlock(PowerType type){
        super(type);
        registerDefaultState(defaultBlockState().setValue(OPEN,type==DAMPER));
    }
    @Override DirectionProperty facingKey(){return FACING;}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
        b.add(Equipment.SERIES,FACING,OPEN);
    }
    @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
        var dir=s.getValue(FACING);
        return (s.getValue(OPEN)?OPEN_END:SHUT)[dir.ordinal()];
    }

    static boolean accepts(BlockState s,Direction face){
        if(!(s.getBlock() instanceof PowerBlock b))return false;
        return switch(b.type){
            case DUCT -> true;
            case DAMPER -> face.getAxis()==s.getValue(FACING).getAxis();
            case GRILLE -> face==s.getValue(FACING).getOpposite();
            case BLOWER,DIFFUSER -> face==s.getValue(Equipment.FACING);
            default -> false;
        };
    }

    static final class Pipe extends PowerBlock {
        Pipe(){
            super(DUCT);
            var s=defaultBlockState();
            for(var key:PORT)s=s.setValue(key,false);
            registerDefaultState(s);
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            b.add(Equipment.SERIES).add(PORT);
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
            var s=defaultBlockState().setValue(Equipment.SERIES,Equipment.Kit.series(ctx.getItemInHand()));
            var w=ctx.getLevel();
            for(var d:PowerGrid.SIDES){
                var pos=ctx.getClickedPos().relative(d);
                if(w.hasChunkAt(pos))s=s.setValue(PORT[d.ordinal()],accepts(w.getBlockState(pos),d.getOpposite()));
            }
            return s;
        }
        @Override protected BlockState updateShape(BlockState s,Direction d,BlockState other,LevelAccessor w,BlockPos at,BlockPos pos){
            return s.setValue(PORT[d.ordinal()],accepts(other,d.getOpposite()));
        }
        @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
            int mask=0;
            for(int i=0;i<6;i++)if(s.getValue(PORT[i]))mask|=1<<i;
            return PIPE[mask];
        }
    }

    /** Crouch at an open hatch. No teleports and no artificial speed. Give up the
     * pose immediately outside the passage and never release another mod's pose. */
    @SubscribeEvent public static void crawl(PlayerTickEvent.Pre event){
        var p=event.getEntity();
        if(p.level().isClientSide && !p.isLocalPlayer())return;
        boolean ours=CRAWLING.containsKey(p);
        if(!ours && (!p.isShiftKeyDown() || p.getForcedPose()!=null))return;
        boolean passage=false;
        if(!p.isPassenger() && !p.isSpectator() && !p.isFallFlying() && !p.getAbilities().flying &&
            !p.isInWater() && !p.isSleeping() && p.isAlive()){
            var feet=p.getBoundingBox();
            var reach=new AABB(feet.minX-.16,feet.minY-.13,feet.minZ-.16,feet.maxX+.16,feet.minY+.62,feet.maxZ+.16);
            for(var pos:BlockPos.betweenClosed(reach)){
                if(!p.level().hasChunkAt(pos))continue;
                var state=p.level().getBlockState(pos);
                if(!(state.getBlock() instanceof PowerBlock b))continue;
                if(b.type==DUCT && ours && feet.intersects(new AABB(pos)) ||
                    (b.type==GRILLE || b.type==DAMPER && ours) && state.getValue(OPEN) &&
                    (feet.intersects(new AABB(pos)) || state.getValue(FACING).getAxis().isHorizontal() &&
                        state.getValue(FACING)==p.getDirection().getOpposite() && pos.getY()==p.getBlockY())){
                    passage=true;break;
                }
            }
        }
        if(passage && !ours){
            CRAWLING.put(p,true);
            p.setForcedPose(Pose.SWIMMING);
        }else if(ours && (!passage || p.getForcedPose()!=Pose.SWIMMING)){
            CRAWLING.remove(p);
            if(p.getForcedPose()==Pose.SWIMMING)p.setForcedPose(null);
        }
    }
}
