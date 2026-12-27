package fw.witchvisual;

import java.util.*;
import java.lang.ref.WeakReference;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.*;

/** Collision-shape surface, used by server ground-hit tests and client mesh projection.
 * Never edits blocks. Refuses unsupported gaps, logs/leaves, water and >1.3 block discontinuities. */
public final class WitchTerrain {
    public static double floor(Level level,double x,double z,double hint,double down,double up){
        if(!Double.isFinite(hint)||!level.hasChunkAt(BlockPos.containing(x,hint,z)))return Double.NaN;
        int ix=(int)Math.floor(x),iz=(int)Math.floor(z);double fx=x-ix,fz=z-iz,best=Double.NaN,score=Double.POSITIVE_INFINITY;
        int lower=Math.max(level.getMinBuildHeight(),(int)Math.floor(hint-down)-2),upper=Math.min(level.getMaxBuildHeight()-1,(int)Math.floor(hint+up));
        for(int y=lower;y<=upper;y++){
            BlockPos pos=new BlockPos(ix,y,iz);var state=level.getBlockState(pos);
            if(state.isAir()||state.is(BlockTags.LOGS)||state.is(BlockTags.LEAVES))continue;
            var shape=state.getCollisionShape(level,pos);
            if(shape.isEmpty())continue;
            for(AABB b:shape.toAabbs()){
                if(fx<b.minX-1e-6||fx>b.maxX+1e-6||fz<b.minZ-1e-6||fz>b.maxZ+1e-6)continue;
                double surface=y+b.maxY;if(surface<hint-down-.001||surface>hint+up+.001)continue;
                double d=Math.abs(surface-hint);if(d>=score)continue;
                if(!level.getFluidState(BlockPos.containing(x,surface+.025,z)).isEmpty())continue;
                AABB open=new AABB(x-.012,surface+.015,z-.012,x+.012,surface+.64,z+.012);
                if(level.getBlockCollisions(null,open).iterator().hasNext())continue;
                best=surface;score=d;
            }
        }
        return best;
    }
    public static double visualFloor(Level level,double x,double z,double surface){if(!Double.isFinite(surface))return surface;BlockPos at=BlockPos.containing(x,surface+.01,z);var state=level.getBlockState(at);if(state.is(net.minecraft.world.level.block.Blocks.SNOW)){double top=at.getY()+state.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS)/8.0;if(top>=surface&&top-surface<=.2)return top;}return surface;}
    public static Vec3 groundAnchor(Level level,Vec3 point){
        double y=floor(level,point.x,point.z,point.y,3,.18);
        return Double.isFinite(y)?new Vec3(point.x,y,point.z):point;
    }
    public static double connected(Level level,Vec3 anchor,double x,double z){
        double y=floor(level,anchor.x,anchor.z,anchor.y,.18,.18);
        if(!Double.isFinite(y))return Double.NaN;
        double dx=x-anchor.x,dz=z-anchor.z,d=Math.hypot(dx,dz);
        if(d>22)return Double.NaN;
        int n=Math.max(1,(int)Math.ceil(d/.42));
        for(int i=1;i<=n;i++){
            y=floor(level,anchor.x+dx*i/n,anchor.z+dz*i/n,y,1.3,1.3);
            if(!Double.isFinite(y))return Double.NaN;
        }
        return y;
    }
    /** Both ends must belong to the same walkable surface, including when a bridge changes
     * during the wind-up. The target is a ground marker, not a player's current eye height. */
    public static boolean linked(Level level,Vec3 anchor,Vec3 target){
        double y=connected(level,anchor,target.x,target.z);
        return Double.isFinite(y)&&Math.abs(y-target.y)<=.18;
    }
    public enum Mode { NONE, ORIGIN, TARGET, PATH, DASH_END }
    public static Mode mode(int clip,String n){
        if(clip==10&&n.contains("slash_ground_trace"))return Mode.ORIGIN;
        if(clip==11&&n.contains("needle_ground_frost"))return Mode.ORIGIN;
        if(clip==12&&n.contains(".roots_")){
            if(n.contains("roots_staff")||n.contains("roots_plant")||n.contains("roots_palm"))return Mode.ORIGIN;
            if(n.contains("roots_track")||n.contains("path_comet"))return Mode.PATH;
            return Mode.TARGET;
        }
        if(clip==13){
            if(n.contains("slash_ground_trace")||n.contains("arrive_floor")||n.contains("arrive_snow")||n.contains("arrive_spiral"))return Mode.DASH_END;
            if(n.contains("depart_floor")||n.contains("depart_snow")||n.contains("windup_mark")||n.contains("ground_trace")||n.contains("track_frost"))return Mode.ORIGIN;
        }
        if(clip==15&&n.contains(".abyss_")&&!n.contains("body_charge")&&!n.contains("charge_coil")&&!n.contains("charge_snow")&&!n.contains("staff_downstroke")&&!n.contains("converging"))return Mode.ORIGIN;
        if(clip==16&&n.contains(".silence_")&&!n.contains("casting")&&!n.contains("palm")&&!n.contains("staff")&&!n.contains("charge_shard")&&!n.contains("spell_stream"))return Mode.TARGET;
        return Mode.NONE;
    }
    /** Cache terrain columns for a short interval. Every rendered vertex keeps its authored height above its reference plane. */
    public static final class Projector {
        // A value in a WeakHashMap<WitchMob,...> must not keep its own key alive
        // indirectly via Level's entity list when a client disconnects mid-spell.
        private final WeakReference<Level> world;
        private final WitchAttackLayout layout;
        private final Vec3 origin,target,dash;
        private final Map<Long,Double> fromOrigin=new HashMap<>(),fromTarget=new HashMap<>(),fromDash=new HashMap<>();
        public Projector(Level level,WitchAttackLayout layout){world=new WeakReference<>(level);this.layout=layout;origin=layout.origin;target=layout.world(layout.aim);dash=layout.world(new Vec3(0,0,WitchSpellGeometry.DASH_DISTANCE));}
        private final Map<Long,Boolean> lineOfSight = new HashMap<>();
        private long checkedTick = Long.MIN_VALUE;
        private boolean path;
        boolean linked() {
            Level level=world.get();
            if (level==null) return false;
            long tick=level.getGameTime();
            if (tick != checkedTick) {
                path=WitchTerrain.linked(level,origin,target);
                checkedTick=tick;
            }
            return path;
        }
        boolean exposed(Mode mode,double lx,double lz) {
            Level level=world.get();
            if (level==null) return false;
            long ix=(long)Math.floor(lx*4), iz=(long)Math.floor(lz*4);
            long key=(ix<<32)^(iz&0xffffffffL);
            Boolean prior=lineOfSight.get(key);
            if (prior!=null) return prior;
            Vec3 start=mode==Mode.DASH_END?dash:origin;
            Vec3 end=layout.world(new Vec3(lx,1.15,lz));
            boolean open=level.clip(new ClipContext(start.add(0,1.5,0),end,ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,CollisionContext.empty())).getType()==HitResult.Type.MISS;
            lineOfSight.put(key,open);
            return open;
        }
        private double sample(Vec3 anchor,Map<Long,Double> cache,double x,double z){
            Level level=world.get();
            if (level==null) return Double.NaN;
            int ix=(int)Math.floor(x*2),iz=(int)Math.floor(z*2);long key=((long)ix<<32)^(iz&0xffffffffL);
            Double prior=cache.get(key);
            if (prior!=null) return prior;
            double sx=(ix+.5)/2,sz=(iz+.5)/2;
            double y=visualFloor(level,sx,sz,connected(level,anchor,sx,sz));
            cache.put(key,y);
            return y;
        }
        /** Same connected surface for procedural telegraphs and authored meshes. */
        double localY(Mode mode, double lx, double lz) {
            Vec3 v = layout.world(new Vec3(lx,0,lz));
            double y = switch (mode) {
                case TARGET -> sample(target,fromTarget,v.x,v.z);
                case DASH_END -> sample(dash,fromDash,v.x,v.z);
                default -> sample(origin,fromOrigin,v.x,v.z);
            };
            return y - origin.y;
        }
        public void apply(String name,float[] positions){
            Mode mode=mode(layout.clip,name);if(mode==Mode.NONE)return;
            for(int i=0;i<positions.length;i+=3){
                double lx=positions[i],lz=positions[i+2];Vec3 v=layout.world(new Vec3(lx,0,lz));double surface,baseline;
                if(mode==Mode.TARGET){surface=sample(target,fromTarget,v.x,v.z);baseline=target.y;}
                else if(mode==Mode.DASH_END){surface=sample(dash,fromDash,v.x,v.z);baseline=dash.y;}
                else {surface=sample(origin,fromOrigin,v.x,v.z);baseline=origin.y;
                    if(mode==Mode.PATH)baseline+=layout.aim.y*WitchAttackLayout.clamp(lz/Math.max(.5,layout.aim.z),0,1);
                }
                positions[i+1]=Double.isFinite(surface)?(float)(positions[i+1]+surface-baseline):Float.NaN;
            }
        }
    }
}
