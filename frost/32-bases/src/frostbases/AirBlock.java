package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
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
    private static final BooleanProperty SLEEVE=BooleanProperty.create("sleeve");

    private static int mask(BlockState s){
        int m=0;
        for(int i=0;i<6;i++)if(s.getValue(PORT[i]))m|=1<<i;
        return m;
    }
    private static Direction through(BlockState s){
        return s.getBlock() instanceof Pipe?AirGeometry.straight(mask(s)):s.getValue(FACING);
    }
    // A clamping plate is fitted where a straight tube goes through a complete
    // masonry surround. A row of loose pipes does not count as a solid wall.
    private static boolean seated(BlockState state,LevelAccessor w,BlockPos at,Direction changed,BlockState other){
        var line=through(state);
        if(line==null)return false;
        for(var d:PowerGrid.SIDES)if(d.getAxis()!=line.getAxis()){
            var p=at.relative(d);
            if(d!=changed && !w.hasChunkAt(p))return state.getValue(SLEEVE);
            var neighbour=d==changed?other:w.getBlockState(p);
            if(neighbour.getBlock() instanceof PowerBlock && !WallCover.lined(neighbour) ||
                !neighbour.isFaceSturdy(w,p,d.getOpposite()))return false;
        }
        return true;
    }
    static boolean outsideGap(Level w,BlockPos pos){
        var s=w.getBlockState(pos);
        return (s.getBlock() instanceof Pipe || s.getBlock() instanceof AirBlock) && !seated(s,w,pos,null,null);
    }
    // Old worlds and assembly fixtures can contain stale synthetic end flags.
    // Reconcile loaded neighbours once on attach, without requesting a chunk.
    static void refresh(Station f){
        var w=f.level();
        if(!f.n.active || f.n.isRemoved() || !w.hasChunkAt(f.at))return;
        for(var d:PowerGrid.SIDES)if(!w.hasChunkAt(f.at.relative(d)))return;
        var state=w.getBlockState(f.at);
        if(!state.hasProperty(SLEEVE) || w.getBlockEntity(f.at)!=f.n)return;
        var next=state.getBlock() instanceof Pipe pipe?pipe.connected(state,w,f.at,null,null):
            state.setValue(SLEEVE,seated(state,w,f.at,null,null));
        if(next!=state)w.setBlock(f.at,next,Block.UPDATE_ALL);
    }

    /** A blower has a real foot, a rear socket, side levers and a recessed
     * rotor. Keep the four corners outside the housing free. */
    static final class Casing extends PowerBlock {
        private static final VoxelShape[] BODY=new VoxelShape[6];
        static {
            var motor=Shapes.or(
                box(1,0,1.4,15,2,14.7),box(1,1.8,1.25,15,14.7,14.6),
                box(.12,4,4,15.88,12,13.7),box(4,14.5,4,12,15.95,14.3),
                box(4.5,4.5,14.3,11.5,11.5,16),
                box(1.05,3,0,2.7,13,1.5),box(13.3,3,0,14.95,13,1.5),
                box(2,1.1,0,14,2.7,1.5),box(2,13.3,0,14,14.9,1.5)
            );
            BODY[Direction.NORTH.ordinal()]=motor;
            for(var side:new Direction[]{Direction.EAST,Direction.SOUTH,Direction.WEST}){
                var turned=new VoxelShape[]{Shapes.empty()};
                motor.forAllBoxes((x,y,z,X,Y,Z)->turned[0]=Shapes.or(turned[0],Shapes.box(1-Z,y,x,1-z,Y,X)));
                BODY[side.ordinal()]=motor=turned[0].optimize();
            }
        }
        Casing(){super(BLOWER);}
        @Override protected boolean propagatesSkylightDown(BlockState s,BlockGetter w,BlockPos p){return false;}
        @Override protected int getLightBlock(BlockState s,BlockGetter w,BlockPos p){return 2;}
        @Override protected BlockState rotate(BlockState s,Rotation r){
            return s.setValue(Equipment.FACING,r.rotate(s.getValue(Equipment.FACING)));
        }
        @Override protected BlockState mirror(BlockState s,Mirror m){
            return s.setValue(Equipment.FACING,m.mirror(s.getValue(Equipment.FACING)));
        }
        @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
            return BODY[s.getValue(Equipment.FACING).ordinal()];
        }
    }

    AirBlock(PowerType type){
        super(type);
        registerDefaultState(defaultBlockState().setValue(OPEN,type==DAMPER).setValue(SLEEVE,false));
    }
    @Override DirectionProperty facingKey(){return FACING;}
    @Override protected boolean propagatesSkylightDown(BlockState s,BlockGetter w,BlockPos p){
        return s.getValue(OPEN) && s.getValue(FACING).getAxis()==Direction.Axis.Y;
    }
    @Override protected int getLightBlock(BlockState s,BlockGetter w,BlockPos p){
        if(type==DAMPER && !s.getValue(OPEN) && s.getValue(SLEEVE))return w.getMaxLightLevel();
        return propagatesSkylightDown(s,w,p)?0:1;
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
        b.add(Equipment.SERIES,FACING,OPEN,SLEEVE);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
        var s=super.getStateForPlacement(ctx);
        return s.setValue(SLEEVE,seated(s,ctx.getLevel(),ctx.getClickedPos(),null,null));
    }
    @Override protected BlockState updateShape(BlockState s,Direction d,BlockState other,LevelAccessor w,BlockPos at,BlockPos pos){
        return s.setValue(SLEEVE,seated(s,w,at,d,other));
    }
    @Override protected BlockState rotate(BlockState s,Rotation r){
        return s.setValue(FACING,r.rotate(s.getValue(FACING)));
    }
    @Override protected BlockState mirror(BlockState s,Mirror m){
        return s.setValue(FACING,m.mirror(s.getValue(FACING)));
    }
    @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
        return AirGeometry.gate(s.getValue(FACING),type==DAMPER,s.getValue(OPEN),s.getValue(SLEEVE));
    }

    @Override protected VoxelShape getCollisionShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
        if(s.getValue(OPEN) && blocked(ctx,w,p))return AirGeometry.pipe(AirGeometry.line(s.getValue(FACING)),s.getValue(SLEEVE),true);
        return getShape(s,w,p,ctx);
    }
    @Override public boolean isLadder(BlockState s,LevelReader w,BlockPos p,LivingEntity entity){
        return s.getValue(OPEN) && s.getValue(FACING).getAxis()==Direction.Axis.Y && climbing(p,entity);
    }
    private static boolean climbing(BlockPos p,LivingEntity entity){
        return entity==null || Math.abs(entity.getX()-p.getX()-.5)<.42 && Math.abs(entity.getZ()-p.getZ()-.5)<.42;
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

    static boolean port(BlockState state,Direction side){return state.getValue(PORT[side.ordinal()]);}
    static final class Pipe extends PowerBlock {
        Pipe(){
            super(DUCT);
            var s=defaultBlockState();
            for(var key:PORT)s=s.setValue(key,false);
            registerDefaultState(s.setValue(SLEEVE,false));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            b.add(Equipment.SERIES,SLEEVE).add(PORT);
        }
        @Override protected boolean propagatesSkylightDown(BlockState s,BlockGetter w,BlockPos p){
            return s.getValue(UP) && s.getValue(DOWN);
        }
        @Override protected BlockState rotate(BlockState s,Rotation r){
            var next=s;
            for(var side:PowerGrid.SIDES)next=next.setValue(PORT[r.rotate(side).ordinal()],port(s,side));
            return next;
        }
        @Override protected BlockState mirror(BlockState s,Mirror m){
            var next=s;
            for(var side:PowerGrid.SIDES)next=next.setValue(PORT[m.mirror(side).ordinal()],port(s,side));
            return next;
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
            var s=defaultBlockState().setValue(Equipment.SERIES,Equipment.Kit.series(ctx.getItemInHand()));
            return connected(s,ctx.getLevel(),ctx.getClickedPos(),null,null);
        }
        @Override public void setPlacedBy(Level w,BlockPos pos,BlockState state,LivingEntity who,net.minecraft.world.item.ItemStack stack){
            super.setPlacedBy(w,pos,state,who,stack);
            if(!w.isClientSide){
                var actual=w.getBlockState(pos);
                if(actual.is(this)){
                    var adjusted=connected(actual,w,pos,null,null);
                    if(adjusted!=actual)w.setBlock(pos,adjusted,Block.UPDATE_ALL);
                }
            }
        }
        private BlockState connected(BlockState state,LevelAccessor w,BlockPos at,Direction changed,BlockState other){
            int mask=0;
            for(var side:PowerGrid.SIDES){
                var pos=at.relative(side);
                if(side!=changed && !w.hasChunkAt(pos)){
                    if(port(state,side))mask|=1<<side.ordinal();
                    continue;
                }
                var neighbor=side==changed?other:w.getBlockState(pos);
                if(accepts(neighbor,side.getOpposite()))mask|=1<<side.ordinal();
            }
            // Derive both ends from live neighbours, never from yesterday's
            // synthetic straight-through connection. A free stub leaks.
            if(Integer.bitCount(mask)==1)mask|=1<<PowerGrid.SIDES[Integer.numberOfTrailingZeros(mask)].getOpposite().ordinal();
            for(var side:PowerGrid.SIDES)state=state.setValue(PORT[side.ordinal()],(mask&(1<<side.ordinal()))!=0);
            return state.setValue(SLEEVE,seated(state,w,at,changed,other));
        }
        @Override protected BlockState updateShape(BlockState s,Direction d,BlockState other,LevelAccessor w,BlockPos at,BlockPos pos){
            return connected(s,w,at,d,other);
        }
        @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
            return AirGeometry.pipe(mask(s),s.getValue(SLEEVE),false);
        }
        @Override protected VoxelShape getCollisionShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
            return AirGeometry.pipe(mask(s),s.getValue(SLEEVE),blocked(ctx,w,p));
        }
        @Override public boolean isLadder(BlockState s,LevelReader w,BlockPos p,LivingEntity entity){
            return (s.getValue(UP) || s.getValue(DOWN)) && climbing(p,entity);
        }
    }

    // Server and local client can share a JVM and entity id. Never share
    // ownership of the forced pose between them. The track is a return path,
    // not a destination: every step is moved by the normal player physics.
    private static final String TRAIL="frostbases_duct_trail",INSTALLER=TRAIL+"_owner",BASE=TRAIL+"_home";
    private static final int TRAIL_LIMIT=512;
    private static final class Passage {
        final LinkedHashSet<Long> visited=new LinkedHashSet<>();
        UUID installer,home;
        long nextNoise;
        int linger;
        boolean bound,retreat;
    }
    private static final Map<Player,Passage> LOCAL=new WeakHashMap<>(),SERVER=new WeakHashMap<>();
    private static Map<Player,Passage> tracks(Player p){return p.level().isClientSide?LOCAL:SERVER;}
    static boolean occupied(Station f){
        for(var e:SERVER.entrySet())if(e.getKey()!=null && e.getKey().level()==f.n.getLevel() && e.getKey().isAlive() &&
            e.getValue().visited.contains(f.at.asLong()))return true;
        return false;
    }
    private static boolean blocked(CollisionContext ctx,BlockGetter w,BlockPos at){
        if(!(ctx instanceof EntityCollisionContext collision) || !(collision.getEntity() instanceof ServerPlayer player) ||
            player.isSpectator())return false;
        var state=w.getBlockState(at);
        if((state.getBlock() instanceof Pipe || state.getBlock() instanceof AirBlock) &&
            player.getBoundingBox().intersects(passage(at,state)))return false;
        var level=player.serverLevel();
        var service=ShelterService.forLevel(level);
        if(service==null)return false;
        if(!level.hasChunkAt(at))return true;
        var track=SERVER.get(player);
        var home=service.store.at(at);
        if(!(w.getBlockEntity(at) instanceof PowerNode node) || node.owner()==null)return true;
        if(home!=null && !home.owner().equals(node.owner()))return true;
        if(track!=null && track.bound){
            if(!Objects.equals(track.installer,node.owner()) || !Objects.equals(track.home,home==null?null:home.id()))return true;
            if(track.visited.contains(at.asLong()))return false;
            if(track.visited.size()>=TRAIL_LIMIT)return true;
        }
        return !service.player(player) || service.reserved(at) || home!=null &&
            (home.detached() || home.anchor(at) || !service.online(home));
    }
    private static void forget(Player p,boolean keepTrail){
        if(tracks(p).remove(p)!=null && p.getForcedPose()==Pose.SWIMMING)p.setForcedPose(null);
        if(!keepTrail && p instanceof ServerPlayer){
            var data=p.getPersistentData();data.remove(TRAIL);data.remove(INSTALLER);data.remove(BASE);
        }
    }
    @SubscribeEvent public static void leave(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e){
        forget(e.getEntity(),true);
    }
    @SubscribeEvent public static void dimension(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e){
        forget(e.getEntity(),false);
    }
    @SubscribeEvent public static void died(net.neoforged.neoforge.event.entity.living.LivingDeathEvent e){
        if(e.getEntity() instanceof Player p)forget(p,false);
    }
    private static void mark(ServerPlayer player,Passage track,BlockPos at,PowerNode node){
        var service=ShelterService.forLevel(player.level());
        if(service==null)return;
        var home=service.store.at(at);
        if(!track.bound){
            track.bound=true;track.installer=node.owner();track.home=home==null?null:home.id();
            var data=player.getPersistentData();
            long[] old=data.getLongArray(TRAIL);
            if(data.hasUUID(INSTALLER) && data.getUUID(INSTALLER).equals(track.installer) &&
                Objects.equals(data.hasUUID(BASE)?data.getUUID(BASE):null,track.home) &&
                old.length<=TRAIL_LIMIT && java.util.Arrays.stream(old).anyMatch(value->value==at.asLong()))
                for(long value:old)track.visited.add(value);
            if(track.installer!=null)data.putUUID(INSTALLER,track.installer);
            if(track.home!=null)data.putUUID(BASE,track.home);else data.remove(BASE);
        }
        // Persist just the occupied path through a disconnect. Never copy a
        // live bypass or coordinates of unknown branches into the player tag.
        if(track.visited.size()<TRAIL_LIMIT && track.visited.add(at.asLong())){
            if(track.visited.size()==TRAIL_LIMIT)ShelterService.hint(player,"Маршрут слишком длинный · вернись к выходу");
            long[] saved=new long[track.visited.size()];int i=0;
            for(var pos:track.visited)saved[i++]=pos;
            player.getPersistentData().putLongArray(TRAIL,saved);
        }
        boolean retreat=home!=null && !service.online(home);
        if(retreat && !track.retreat)ShelterService.hint(player,"Рейд остановлен · возвращайся тем же лазом");
        track.retreat=retreat;
        if(service.paused() || player.tickCount<track.nextNoise || player.position().distanceToSqr(player.xo,player.yo,player.zo)<.00025)return;
        track.nextNoise=player.tickCount+(player.isShiftKeyDown()?22:13);
        node.sound(EquipmentSeries.Signal.AIR_SCRAPE);
    }
    private static boolean section(BlockState state){
        return state.getBlock() instanceof PowerBlock block && (block.type==DUCT && mask(state)!=0 ||
            (block.type==GRILLE || block.type==DAMPER) && state.getValue(OPEN));
    }
    private static boolean through(BlockState s,Direction side){
        return s.getBlock() instanceof Pipe?port(s,side):s.getValue(FACING).getAxis()==side.getAxis();
    }
    // A shut personnel grille still passes air between its slats. A seated
    // damper is a continuous leaf. A single pipe without neighbours is capped.
    static boolean gasPort(BlockState s,Direction face){
        if(s.getBlock() instanceof Pipe)return port(s,face);
        return s.getBlock() instanceof AirBlock gate && (gate.type==GRILLE || s.getValue(OPEN)) && through(s,face);
    }
    private static AABB passage(BlockPos p,BlockState state){
        double t=AirGeometry.BORE/16;
        return new AABB(p.getX()+(through(state,Direction.WEST)?.045:t),
                        p.getY()+(through(state,Direction.DOWN)?.045:t),
                        p.getZ()+(through(state,Direction.NORTH)?.045:t),
                        p.getX()+1-(through(state,Direction.EAST)?.045:t),
                        p.getY()+1-(through(state,Direction.UP)?.045:t),
                        p.getZ()+1-(through(state,Direction.SOUTH)?.045:t));
    }
    private static boolean entrance(Player p,BlockPos at,BlockState state){
        Direction side=p.getDirection().getOpposite();
        double h=p.getBoundingBox().minY-at.getY();
        if(Math.abs(h-1)<.20 && through(state,Direction.UP))
            return Math.abs(p.getX()-at.getX()-.5)<.44 && Math.abs(p.getZ()-at.getZ()-.5)<.44;
        if(Math.abs(h)>.26)return false;
        if(!through(state,side))return false;
        double x=p.getX()-at.getX()-.5,z=p.getZ()-at.getZ()-.5;
        return Math.abs(x*side.getStepZ()-z*side.getStepX())<=.47 && x*side.getStepX()+z*side.getStepZ()>=.27;
    }
    @SubscribeEvent public static void crawl(PlayerTickEvent.Pre e){
        var p=e.getEntity();
        if(p.level().isClientSide && !p.isLocalPlayer())return;
        var active=tracks(p);
        var track=active.get(p);
        if(p.getForcedPose()!=null && (track==null || p.getForcedPose()!=Pose.SWIMMING)){
            if(track!=null)forget(p,false);
            return;
        }
        if(!p.isAlive() || p.isRemoved() || p.isPassenger() || p.isSpectator() || p.isFallFlying() ||
            p.getAbilities().flying || p.isInWater() || p.isSleeping()){
            if(track!=null)forget(p,false);
            return;
        }
        var box=p.getBoundingBox();
        if(track==null && !p.isShiftKeyDown() && p.getPose()!=Pose.SWIMMING && p.tickCount>9){
            if(p instanceof ServerPlayer && p.getPersistentData().contains(TRAIL))forget(p,false);
            return;
        }
        boolean inside=false,near=false;
        var a=BlockPos.containing(box.minX-.24,box.minY-.13,box.minZ-.24);
        var b=BlockPos.containing(box.maxX+.24,box.minY+.62,box.maxZ+.24);
        for(var cursor:BlockPos.betweenClosed(a,b)){
            if(!p.level().hasChunkAt(cursor))continue;
            var state=p.level().getBlockState(cursor);
            if(!section(state))continue;
            var pos=cursor.immutable();
            var passage=passage(pos,state);
            boolean actual=box.intersects(passage) && box.minY+.57>passage.minY && box.minY<passage.maxY;
            if(!actual && (!p.isShiftKeyDown() || !entrance(p,pos,state)))continue;
            if(!actual && p instanceof ServerPlayer && blocked(CollisionContext.of(p),p.level(),pos))continue;
            if(track==null){track=new Passage();active.put(p,track);}
            if(actual){
                inside=true;
                if(p instanceof ServerPlayer sp && p.level().getBlockEntity(pos) instanceof PowerNode node)
                    mark(sp,track,pos,node);
            }else near=true;
        }
        if(track==null)return;
        if(!inside && !near){
            if(track.linger--<=0){forget(p,false);return;}
        }else track.linger=inside?0:3;
        if(p.getForcedPose()==null)p.setForcedPose(Pose.SWIMMING);
    }
}
