package frostbases;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Vector3f;
import static frostbases.Still.*;

/** Local nozzle coordinates. The same cross-section drives the survey, visible
 * particles, mist contact and optical occlusion. There is no stored world field. */
final class Plume {
    private static final ParticleOptions GOLD=new DustParticleOptions(new Vector3f(1,.58f,.10f),1.28f);
    private static final ParticleOptions IRIS=new DustParticleOptions(new Vector3f(.71f,.32f,.96f),1.62f);
    private final Station f;
    private final Vec3 start,front,side;
    private final double extent;
    private final int kind;
    private int age;
    Plume(Station f,int kind){
        this.f=f;this.kind=kind;
        start=Sensors.origin(f);front=Sensors.front(f);side=new Vec3(-front.z,0,front.x);
        extent=Rules.MIST_RADIUS.get();
    }
    void advance(int ticks){age=ticks;}
    static String character(int id){
        return switch(id){
            case SNOW -> "Иней стелется по земле и замедляет. Поднимись на уступ или перепрыгни край.";
            case AMBER -> "Янтарная штора мешает ломать стену рядом. Работай с другой стороны.";
            case FRAIL -> "Узкая струя ослабляет удар. Шагни в сторону, пока видны искры.";
            case WHITE -> "Пелена закроет обзор камер и глазков с обеих сторон. Концевик всё равно сработает.";
            default -> "Налей мёд, зелье слабости, замедления или ночного зрения. Медь покажет зону.";
        };
    }
    private double reach(){
        if(age<0)return extent;
        return extent*Math.min(1,(age+4)/(kind==SNOW?26.:kind==WHITE?22.:kind==FRAIL?14.:12.));
    }
    private Vec3 point(double forward,double across,double y){
        return start.add(front.scale(forward)).add(side.scale(across)).add(0,y,0);
    }
    // Trace only within loaded, ticking chunks. Both the nozzle and the point
    // have to be dry. A door closed mid-release or a stream cuts off that ray.
    private boolean open(Vec3 to){
        var pos=BlockPos.containing(to);
        if(!f.here(pos) || f.service().store.at(pos)!=f.service().store.at(f.at) || f.service().reserved(pos) ||
            RaidPolicy.held(f.level(),pos))return false;
        return Sensors.open(f,start,to,ClipContext.Fluid.ANY);
    }
    private double floor(Vec3 cross){
        var cell=BlockPos.containing(cross);
        if(!f.here(cell) || !f.here(cell.below(2)))return Double.NaN;
        var hit=f.level().clip(new ClipContext(cross,cross.subtract(0,1.81,0),
            ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,CollisionContext.empty()));
        return hit.getType()==HitResult.Type.MISS?Double.NaN:hit.getLocation().y;
    }
    String blockage(){
        Vec3 mouth=point(.29,0,0);
        if(!open(mouth))return "Освободи сухой выход колбы";
        if(kind==SNOW && Double.isNaN(floor(mouth)))return "Опусти колбу к полу";
        return "";
    }
    private double width(double depth){
        return switch(kind){
            case FRAIL->.41+depth*.095;
            case SNOW->.65+depth*.68;
            case AMBER->extent*.68;
            default->.85+depth*.74;
        };
    }
    boolean covers(Vec3 to){
        var v=to.subtract(start);
        double z=v.dot(front),x=v.dot(side),y=v.y;
        if(z<0 || Math.abs(x)>width(z) || z*z+x*x>reach()*reach())return false;
        boolean inside=switch(kind){
            case AMBER -> z>=.36 && z<=Math.min(2.16,extent*.6) && y>=-1.42 && y<=.96;
            case FRAIL -> Math.abs(y)<.53;
            case WHITE -> Math.abs(y)<1.64;
            case SNOW -> y<=.08 && y>=-1.8;
            default -> false;
        };
        return inside && open(to);
    }
    boolean touches(LivingEntity e){
        AABB box=e.getBoundingBox();
        Vec3 p=box.getCenter();
        if(kind==SNOW){
            var foot=new Vec3(p.x,start.y,p.z);
            double y=floor(foot);
            if(!Double.isFinite(y) || box.minY>y+.42 || box.maxY<y+.16)return false;
            p=new Vec3(p.x,y+.17,p.z);
        }else if(kind==FRAIL){
            if(box.maxY<start.y-.18 || box.minY>start.y+.18)return false;
            p=new Vec3(p.x,Math.clamp(start.y,box.minY,box.maxY),p.z);
        }
        return covers(p);
    }
    private Vec3 sample(double along,double across,double vertical){
        double z=kind==AMBER?.42+along*(Math.min(2.12,extent*.60)-.42):.12+along*(extent-.20);
        double x=across*Math.min(width(z),Math.sqrt(Math.max(0,extent*extent-z*z)));
        double y=switch(kind){
            case AMBER->-.26+vertical*1.12;
            case FRAIL->vertical*.29;
            case WHITE->vertical*1.47;
            default->0;
        };
        Vec3 at=point(z,x,y);
        if(kind==SNOW){
            double h=floor(at);
            if(!Double.isFinite(h))return null;
            at=new Vec3(at.x,h+.22+.116*vertical,at.z);
        }
        return covers(at)?at:null;
    }
    void survey(ServerPlayer p){
        age=-1;
        for(int i=0;i<5;i++)for(int j=-2;j<=2;j++){
            Vec3 v=sample(i*.25,j*.49,0);
            if(v!=null)Sensors.mark(f,p,v);
            if((kind==AMBER || kind==WHITE) && (i==0 || i==4) && j%2==0){
                for(int s:new int[]{-1,1}){
                    v=sample(i*.25,j*.49,s);
                    if(v!=null)Sensors.mark(f,p,v);
                }
            }
        }
    }
    void show(){
        var w=f.level();var rng=w.random;
        ParticleOptions powder=switch(kind){
            case SNOW->ParticleTypes.SNOWFLAKE;
            case AMBER->GOLD;
            case FRAIL->IRIS;
            default->ParticleTypes.CLOUD;
        };
        int count=(kind==WHITE?11:7)+Rules.PARTICLES.get()*3;
        for(int k=0;k<count;k++){
            double along=(k+rng.nextDouble())/count;
            double lateral=rng.nextDouble()*2-1;
            double y=rng.nextDouble()*2-1;
            if(kind==FRAIL){
                double theta=along*9.4-age*.22;
                lateral=.57*Math.cos(theta);y=Math.sin(theta);
            } else if(kind==AMBER){
                lateral=along*2-1;along=.62+.14*Math.sin(k*3.1+age*.18);
                y=1-2*((age/31.+k*.416)%1);
            }
            Vec3 v=sample(along,lateral,y);
            if(v==null)continue;
            double dx=kind==WHITE?.21:kind==AMBER?.11:.055;
            w.sendParticles(powder,v.x,v.y,v.z,kind==WHITE?5:3,dx,kind==SNOW?.04:dx,dx,.016);
            if(kind==AMBER && (k&3)==0)w.sendParticles(ParticleTypes.FALLING_HONEY,v.x,v.y,v.z,1,.05,.11,.08,.005);
            if(kind==SNOW && (k&2)==0)w.sendParticles(ParticleTypes.ITEM_SNOWBALL,v.x,v.y,v.z,1,.14,.02,.12,.004);
        }
    }
}
