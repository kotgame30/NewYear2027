package frostbases;

import java.util.ArrayList;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import static frostbases.PowerType.*;

/** The same sixteenths are used by IronRenderer. Positive yaw is clockwise
 * from the bearing of the foot. The fixed pedestal stays inside the block. */
final class CombatRay {
    static final int LOW=-22,HIGH=26;
    private static final double EPS=1e-8;
    private CombatRay(){}

    private static VoxelShape box(Direction face,double x,double y,double z,double X,double Y,double Z){
        return switch(face){
            case EAST -> Block.box(16-Z,y,x,16-z,Y,X);
            case SOUTH -> Block.box(16-X,y,16-Z,16-x,Y,16-z);
            case WEST -> Block.box(z,y,16-X,Z,Y,16-x);
            default -> Block.box(x,y,z,X,Y,Z);
        };
    }
    static VoxelShape shape(PowerType type,Direction face){
        return Cases.TABLE[type.ordinal()][face.ordinal()];
    }
    private static final class Cases {
        static final VoxelShape[][] TABLE=new VoxelShape[PowerType.values().length][Direction.values().length];
        static {
            for(PowerType type:PowerType.values())if(type.turret())
                for(Direction d:Direction.values())TABLE[type.ordinal()][d.ordinal()]=build(type,d);
        }
    }
    private static VoxelShape build(PowerType type,Direction face){
        if(type==TORCHJET || type==RAILGUN){
            // Common load-bearing envelope. The socket and sight are real
            // projections, but there is room on both sides of the short muzzle.
            return Shapes.or(Block.box(.5,0,.5,15.5,4,15.5),
                box(face,2,4,3,14,14,13),box(face,5,7,1,11,12,3),
                box(face,5.5,14,6,10.5,15,10),box(face,3,4,13,13,7.6,14.2),
                box(face,6.6,4,13,9.4,9.4,16));
        }
        var foot=Block.box(1,0,1,15,4,15);
        var pin=box(face,3,4,3,13,8,14);
        var head=switch(type){
            case RATCHET -> box(face,2,7,2,14,13,13);
            case SQUALL -> box(face,2,5,2,14,15,12);
            default -> box(face,4,8,2,12,13,13);
        };
        var socket=box(face,6.61,4.2,14,9.39,9.39,16);
        return Shapes.or(foot,pin,head,socket);
    }
    static Vec3 pivot(Station f){return Vec3.atBottomCenterOf(f.at).add(0,10/16.,0);}
    static Vec3 right(Vec3 axis){return new Vec3(-axis.z,0,axis.x);}
    static Vec3 unit(Station f,double yaw,double pitch){
        var d=Sensors.front(f);
        double h=Math.toRadians(yaw),v=Math.toRadians(pitch);
        return d.scale(Math.cos(h)*Math.cos(v)).add(right(d).scale(Math.sin(h)*Math.cos(v))).add(0,Math.sin(v),0);
    }
    static Vec3 muzzle(Station f,Vec3 axis,boolean second){
        Vec3 out=pivot(f).add(axis.scale((f.type==LANCER || f.type==DUMMY)?8/16.:7/16.));
        if(f.type==RATCHET)out=out.add(right(axis).normalize().scale((second?2.5:-2.5)/16));
        return out;
    }
    static double yaw(Station f,Vec3 v){
        Vec3 d=Sensors.front(f);
        return Math.toDegrees(Math.atan2(v.dot(right(d)),v.dot(d)));
    }
    static double pitch(Vec3 v){
        return Math.toDegrees(Math.atan2(v.y,v.horizontalDistance()));
    }

    enum Kind { CLEAR, WALL, BODY, VEIL, LIMIT, WATER }
    record Hit(Kind kind,Vec3 at,Entity entity){
        boolean clear(){return kind==Kind.CLEAR;}
        boolean sees(Entity target){return kind==Kind.BODY && target==entity;}
    }
    static boolean safeCell(Station f,Base home,BlockPos pos){
        return f.here(pos) && !f.level().isOutsideBuildHeight(pos) && f.level().getWorldBorder().isWithinBounds(pos) &&
            (home==null?f.service().store.at(pos)==null:home.contains(pos)) && !f.service().reserved(pos) &&
            !RaidPolicy.frozen(f.level(),pos);
    }
    private static double face(int cell,double start,double axis){
        return axis>EPS?(cell+1-start)/axis:axis< -EPS?(cell-start)/axis:Double.POSITIVE_INFINITY;
    }
    private static Vec3 collision(Station f,BlockPos pos,Vec3 a,Vec3 b,boolean below){
        // A fence or wall can stick up into the ray's voxel from underneath.
        // Only this installation's own guide may contain the muzzle at rest.
        if(pos.equals(f.at))return null;
        var state=f.level().getBlockState(pos);
        if(state.isAir())return null;
        var shape=state.getCollisionShape(f.level(),pos,CollisionContext.empty());
        if(shape.isEmpty() || below && shape.max(Direction.Axis.Y)<=1)return null;
        var hit=shape.clip(a,b,pos);
        return hit==null?null:hit.getLocation();
    }
    static boolean wet(Station f,BlockPos at){
        var state=f.level().getBlockState(at);
        return state.getBlock() instanceof FloodWater || state.getFluidState().is(FluidTags.WATER);
    }
    /** Supercover traversal. At a simultaneous X/Z/Y crossing, visit the
     * touching cells too. Never fetch the state of an unproved voxel. */
    private static Hit walls(Station f,Base home,Vec3 a,Vec3 b,boolean optical,boolean steam){
        Vec3 v=b.subtract(a);
        boolean veil=optical && f.n.grid!=null && (!f.n.grid.clouds.isEmpty() || f.n.grid.air.haze());
        BlockPos at=BlockPos.containing(a);
        int sx=v.x>0?1:-1,sy=v.y>0?1:-1,sz=v.z>0?1:-1;
        double start=0;
        for(int visited=0;visited<52;visited++){
            if(!safeCell(f,home,at))return new Hit(Kind.LIMIT,a.lerp(b,Math.max(0,start-EPS)),null);
            if(steam && wet(f,at))return new Hit(Kind.WATER,a.lerp(b,start),null);
            if(veil && f.n.grid.veil(at))return new Hit(Kind.VEIL,a.lerp(b,start),null);
            double x=face(at.getX(),a.x,v.x),y=face(at.getY(),a.y,v.y),z=face(at.getZ(),a.z,v.z);
            double next=Math.min(x,Math.min(y,z));
            Vec3 hit=collision(f,at,a,b,false);
            var low=at.below();
            if(!f.level().isOutsideBuildHeight(low)){
                Vec3 other=collision(f,low,a,b,true);
                if(other!=null && (hit==null || a.distanceToSqr(other)<a.distanceToSqr(hit)))hit=other;
            }
            if(hit!=null)return new Hit(Kind.WALL,hit,null);
            if(next>1+EPS || at.equals(BlockPos.containing(b)))return new Hit(Kind.CLEAR,b,null);
            int crossed=(x<=next+EPS?1:0)|(y<=next+EPS?2:0)|(z<=next+EPS?4:0);
            start=Math.clamp(next,0.,1.);
            if(Integer.bitCount(crossed)>1){
                for(int d=(crossed-1)&crossed;d!=0;d=(d-1)&crossed){
                    var side=at.offset((d&1)==0?0:sx,(d&2)==0?0:sy,(d&4)==0?0:sz);
                    if(!safeCell(f,home,side))return new Hit(Kind.LIMIT,a.lerp(b,Math.max(0,start-EPS)),null);
                    if(steam && wet(f,side))return new Hit(Kind.WATER,a.lerp(b,start),null);
                    if(collision(f,side,a,b,false)!=null)return new Hit(Kind.WALL,a.lerp(b,start),null);
                    if(veil && f.n.grid.veil(side))return new Hit(Kind.VEIL,a.lerp(b,start),null);
                }
            }
            at=at.offset((crossed&1)==0?0:sx,(crossed&2)==0?0:sy,(crossed&4)==0?0:sz);
        }
        return new Hit(Kind.LIMIT,a,null);
    }

    static Hit scan(Station f,Base home,Vec3 start,Vec3 end,boolean optical,boolean bodies){
        return scan(f,home,start,end,optical,bodies,null);
    }
    static Hit scan(Station f,Base home,Vec3 start,Vec3 end,boolean optical,boolean bodies,Entity skip){
        return scan(f,home,start,end,optical,bodies,skip,false,null);
    }
    static Hit spray(Station f,Base home,Vec3 start,Vec3 end,boolean bodies){
        return scan(f,home,start,end,true,bodies,null,true,null);
    }
    static Hit spray(Station f,Base home,Vec3 start,Vec3 end,Set<LivingEntity> exposed){
        return scan(f,home,start,end,true,true,null,true,exposed);
    }
    private static Hit scan(Station f,Base home,Vec3 start,Vec3 end,boolean optical,boolean bodies,
                            Entity skip,boolean steam,Set<LivingEntity> exposed){
        Hit wall=walls(f,home,start,end,optical,steam);
        if(!bodies || wall.at.distanceToSqr(start)<EPS)return wall;
        Hit nearest=wall;
        double limit=start.distanceToSqr(wall.at);
        var around=new AABB(start,wall.at).inflate(.02);
        var entities=new ArrayList<Entity>(6);
        f.level().getEntities(EntityTypeTest.forClass(Entity.class),around,
            e->e!=skip && !e.isSpectator() && e.isAlive() && !e.isRemoved() && (e instanceof LivingEntity || e.isPickable()) &&
                (exposed==null || !exposed.contains(e)),entities,32);
        // Full query means we cannot prove which body was in front.
        if(entities.size()==32)return new Hit(Kind.LIMIT,start,null);
        for(var e:entities){
            AABB shape=e.getBoundingBox();
            Vec3 p=shape.contains(start)?start:shape.clip(start,end).orElse(null);
            if(p==null)continue;
            double d=start.distanceToSqr(p);
            if(d+EPS<limit){
                nearest=new Hit(Kind.BODY,p,e);
                limit=d;
            }else if(Math.abs(d-limit)<EPS && nearest.kind==Kind.BODY && e!=nearest.entity){
                // Two physically superposed hitboxes have no unique first body.
                nearest=new Hit(Kind.LIMIT,p,null);
            }
        }
        return nearest;
    }
}
