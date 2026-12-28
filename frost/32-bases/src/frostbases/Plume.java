package frostbases;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;
import static frostbases.Still.*;

/** Local nozzle coordinates. The same cross-section drives the survey, visible
 * particles, mist contact and optical occlusion. There is no stored world field. */
final class Plume {
    private final Station f;
    private final Vec3 start,front,side,rise;
    final AirRoute.Port outlet;
    private final Set<BlockPos> cleared=new HashSet<>();
    private final double extent;
    private final int kind;
    private int age;
    Plume(Station f,int kind){this(f,kind,new AirRoute.Port(f.at,f.n.front(),false));}
    Plume(Station f,int kind,AirRoute.Port port){
        this.f=f;this.kind=kind;outlet=port;
        start=port.centre();front=Vec3.atLowerCornerOf(port.side().getNormal());
        side=port.side().getAxis()==Direction.Axis.Y?new Vec3(1,0,0):new Vec3(-front.z,0,front.x);
        rise=side.cross(front);
        extent=Rules.MIST_RADIUS.get();
    }
    void advance(int ticks){age=ticks;}
    static String character(int id){
        return switch(id){
            case SNOW -> "Иней стелется по земле и замедляет. Поднимись на уступ или перепрыгни край.";
            case AMBER -> "Смола вязнет на обуви и мешает добыче. Запри дверь или обойди струю.";
            case FRAIL -> "Фиолетовый широкий конус ослабляет удар. Укройся за стеной.";
            case WHITE -> "Дым скроет дальний край зала и ослепит камеры. Иди вдоль стены. Концевик всё равно сработает.";
            default -> "В «Заправке» выбери состав. Малый кран открывает впуск из трубы, правое колесо управляет выпуском.";
        };
    }
    private double reach(){
        if(age<0)return extent;
        return extent*Math.min(1,(age+4)/(kind==SNOW?20.:kind==WHITE?22.:kind==FRAIL?12.:8.));
    }
    private Vec3 point(double forward,double across,double y){
        return start.add(front.scale(forward)).add(side.scale(across)).add(rise.scale(y));
    }
    // Trace only within loaded, ticking chunks. Both the nozzle and the point
    // have to be dry. A door closed mid-release or a stream cuts off that ray.
    private boolean open(Vec3 to){
        var pos=BlockPos.containing(to);
        if(!AirRoute.same(f,pos) || !Sensors.open(f,start,to,ClipContext.Fluid.ANY))return false;
        return AirRoute.clear(f,start,to);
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
        if(!AirRoute.same(f,outlet.mouth()) || !AirRoute.permeable(f.level(),outlet.mouth()) || !open(mouth))return "Освободи сухой выход колбы";
        if(kind==SNOW && Double.isNaN(floor(mouth)))return "Опусти колбу к полу";
        return "";
    }
    private double width(double depth){
        return switch(kind){
            case FRAIL->.85+depth*.23;
            case SNOW->.9+depth*.8;
            case AMBER->1.05+depth*.75;
            default->1.12+depth*.88;
        };
    }
    boolean covers(Vec3 to){
        if(!cleared.isEmpty() && (cleared.size()>=Rules.AIR_DOSE.get() || cleared.contains(BlockPos.containing(to))))return false;
        var v=to.subtract(start);
        double z=v.dot(front),x=v.dot(side),y=v.dot(rise);
        if(z<0 || Math.abs(x)>width(z) || z*z+x*x>reach()*reach())return false;
        boolean inside=switch(kind){
            case AMBER -> z>=.12 && z<=extent*.85 && y>=-1.5 && y<=1.46;
            case FRAIL -> Math.abs(y)<.88;
            case WHITE -> y>=-1.75 && y<=2.10;
            case SNOW -> y<=.08 && y>=-1.8;
            default -> false;
        };
        return inside && open(to);
    }
    boolean draw(BlockPos pos,boolean checkOnly){
        if(cleared.contains(pos) || !outlet.mouth().closerThan(pos,extent+3))return false;
        Vec3 centre=pos.getCenter();
        if(!covers(centre) && !covers(centre.add(0,-.32,0)) && !covers(centre.add(0,.32,0)))return false;
        return checkOnly || cleared.add(pos.immutable());
    }
    boolean spent(){return cleared.size()>=Rules.AIR_DOSE.get();}
    boolean touches(LivingEntity e){
        AABB box=e.getBoundingBox();
        Vec3 p=box.getCenter();
        if(kind==AMBER){
            if(!e.onGround())return false;
            p=new Vec3(p.x,box.minY+.12,p.z);
        }else if(kind==SNOW){
            var foot=new Vec3(p.x,start.y,p.z);
            double y=floor(foot);
            if(!Double.isFinite(y) || box.minY>y+.42 || box.maxY<y+.16)return false;
            p=new Vec3(p.x,y+.17,p.z);
        }else if(kind==FRAIL){
            if(outlet.side().getAxis()==Direction.Axis.Y)return covers(e.getEyePosition());
            if(box.maxY<start.y-.65 || box.minY>start.y+.65)return false;
            p=new Vec3(p.x,Math.clamp(start.y,box.minY,box.maxY),p.z);
        }
        if(covers(p))return true;
        // A runner grazing a visible volume can make contact with the edge of
        // their body. Each sampled point is still clipped against the room.
        double x=(box.maxX-box.minX)*.4,z=(box.maxZ-box.minZ)*.4;
        return covers(p.add(x,0,0)) || covers(p.add(-x,0,0)) ||
            covers(p.add(0,0,z)) || covers(p.add(0,0,-z));
    }
    private Vec3 sample(double along,double across,double vertical){
        double z=kind==AMBER?.18+along*(extent*.85-.26):.12+along*(extent-.20);
        double x=across*Math.min(width(z),Math.sqrt(Math.max(0,extent*extent-z*z)));
        double y=switch(kind){
            case AMBER->-.06+vertical*1.34;
            case FRAIL->vertical*.8;
            case WHITE->.16+vertical*1.84;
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
    void show(Set<UUID> eyes){
        var rng=f.level().random;
        var samples=new ArrayList<Vec3>();
        int count=switch(kind){
            case WHITE -> 32+Rules.PARTICLES.get()*8;
            case FRAIL -> 20+Rules.PARTICLES.get()*6;
            case AMBER -> 32+Rules.PARTICLES.get()*8;
            default -> 24+Rules.PARTICLES.get()*6;
        };
        // Stratified sampling covers the near and far edges on every sweep.
        // Clip each drop to the same volume as contact and optical occlusion.
        for(int k=0;k<count;k++){
            double along=(k+rng.nextDouble())/count;
            double lateral=rng.nextDouble()*2-1;
            double y=rng.nextDouble()*2-1;
            if(kind==WHITE && k%4==0){
                // Maintain a rolling core in a narrow hallway. Random edge
                // samples alone are mostly clipped by the side walls.
                lateral=.15*Math.sin(k*1.17-age*.087)+.09*lateral;
                y=.24*Math.cos(k*.79+age*.092)+.13*y;
            }else if(kind==FRAIL){
                double theta=along*9.4-age*.22;
                if(k%3==0){lateral=.5*Math.cos(theta);y=Math.sin(theta);}
            } else if(kind==AMBER && k%4==0){
                // Rolling near core in addition to independent volumetric
                // samples. Do not correlate width and depth into a single line.
                lateral=.4*Math.sin(k*.93+age*.24)+.2*lateral;
                y=.55*Math.cos(k*1.7-age*.19)+.2*y;
            }
            Vec3 v=sample(along,lateral,y);
            if(v!=null)samples.add(v);
        }
        MistPuffs.emit(f,kind,samples,eyes);
    }
}
