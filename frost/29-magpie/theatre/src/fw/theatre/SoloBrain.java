package fw.theatre;

import java.util.ArrayList;
import java.util.List;

/** Only the two independent sentries, never Fight's marionettes. Actor-local X/Z coordinates.
 * A strike reserves a real landing place and telegraph in advance. No last-tick retargeting. */
final class SoloBrain {
    record Profile(int hp, float damage, int windup, int first, int period, int release,
                   double speed, double trigger, double reach, double radius) {}
    static Profile profile(int part){
        return switch(part){
            case 0 -> new Profile(58,12,12,28,36,35,.239,4.75,.80,2.175);
            case 1 -> new Profile(64,14,15,34,34,31,.194,2.75,1.05,3.15);
            default -> throw new IllegalArgumentException("Invalid solo role");
        };
    }
    private final int index;
    private final Profile profile;
    private final boolean jump;
    private int clock=-1,ready,age,target=-1,swings,routeAt;
    private double x,z,zx,zz,startX,startZ,landingX,landingZ,nx,nz;
    private float yaw;
    private String clip="idle";
    private Duel.Cell detour;
    private final List<Duel.Target> valid=new ArrayList<>(4);
    private final List<Duel.Hit> hits=new ArrayList<>(4);

    SoloBrain(int role,double x,double z,float facing){
        index=role;profile=profile(role);jump=index==0;
        this.x=x;this.z=z;zx=x;zz=z;yaw=facing;
        ready=profile.first;
    }
    double x(){return x;}
    double z(){return z;}
    float yaw(){return yaw;}
    String clip(){return clip;}
    int age(){return age;}
    int targetId(){return target;}
    double zoneX(){return zx;}
    double zoneZ(){return zz;}
    double radius(){return profile.radius;}
    int impactTick(){return profile.windup;}
    boolean attacking(){return "attack".equals(clip);}
    boolean warning(){return attacking() && age<profile.windup;}

    void pause(){
        clip="idle";age=0;target=-1;detour=null;
        ready=Math.max(ready,clock+6);
        valid.clear();hits.clear();
    }
    private void start(String name){
        if(!name.equals(clip)){age=0;clip=name;}
    }
    List<Duel.Hit> tick(List<Duel.Target> players,Duel.Board board){
        clock++;age++;
        valid.clear();hits.clear();
        Duel.Target focus=null;
        boolean present=false;
        double best=Double.POSITIVE_INFINITY;
        each:for(var p:players){
            if(p.id()<0||!Double.isFinite(p.x())||!Double.isFinite(p.z())||
                !Double.isFinite(p.vx())||!Double.isFinite(p.vz()))continue;
            for(var seen:valid)if(seen.id()==p.id())continue each;
            valid.add(p);
            if(p.id()==target)present=true;
            double distance=Math.hypot(p.x()-x,p.z()-z);
            double cost=distance+(p.id()==target?0:1.6)+(Duel.ray(board::visible,x,z,p.x(),p.z())?0:12);
            if(cost<best){best=cost;focus=p;}
        }
        if(focus==null){pause();return hits;}
        if(attacking()){
            if(!present && age<=profile.windup){pause();return hits;}
            if(age<profile.release){
                strike(board);
                return hits;
            }
            start("idle");
        }
        if(focus.id()!=target){detour=null;routeAt=clock;}
        target=focus.id();
        double dx=focus.x()-x,dz=focus.z()-z,r=Math.hypot(dx,dz);
        if(r>.001)yaw=Duel.face(dx,dz);
        if(r<=profile.trigger && clock>=ready && Duel.ray(board::visible,x,z,focus.x(),focus.z())){
            nx=-Math.sin(Math.toRadians(yaw));nz=Math.cos(Math.toRadians(yaw));
            // Include a small physical step even when crowded, without extending the marked area.
            double advance=jump?Math.max(.26,r-.78):Math.clamp(r-.75,.20,1.06);
            if(Duel.ray(board,x,z,x+nx*advance,z+nz*advance)){
                start("attack");
                detour=null;
                startX=x;startZ=z;
                landingX=x+nx*advance;landingZ=z+nz*advance;
                double reach=Math.min(r,advance+profile.reach);
                zx=x+nx*reach;zz=z+nz*reach;
                int variation=switch(swings++%3){case 0->6;case 1->0;default->12;};
                ready=clock+profile.period+variation;
                return hits;
            }
        }
        if(clock<ready && r<=(swings==0?profile.trigger:jump?2.45:1.64) && Duel.ray(board::visible,x,z,focus.x(),focus.z())){
            // At the opener give the room a short, legible gesture rather than a full duet intro.
            start(clock<profile.first-5?"tug":"idle");
            return hits;
        }
        double lead=jump?0:Math.min(7,r*1.35);
        double tx=focus.x()+Math.clamp(lead*focus.vx(),-1.6,1.6);
        double tz=focus.z()+Math.clamp(lead*focus.vz(),-1.6,1.6);
        if(!board.clear(tx,tz)){tx=focus.x();tz=focus.z();}
        start("walk");
        walk(board,tx,tz);
        return hits;
    }

    private void strike(Duel.Board board){
        int impact=profile.windup;
        if(age<=impact){
            // The authored leap rises at 14/19, then plants its feet at contact.
            // The heavier puppet starts its step early and braces before bringing both hands down.
            double t=jump?Math.clamp((age*19.0/impact-14)/5.0,0,1):Math.clamp((age-2)/11.0,0,1);
            if(!jump)t=t*t*(3-2*t);
            double px=startX+(landingX-startX)*t,pz=startZ+(landingZ-startZ)*t;
            if(!Duel.ray(board,x,z,px,pz)){start("idle");return;}
            x=px;z=pz;
            if(age==impact)Duel.impact(valid,board,hits,index,profile.damage,x,z,zx,zz,profile.radius);
            return;
        }
        // Counter window: a skid/weight transfer to one side. This is actual motion, not a second contact.
        int elapsed=age-impact;
        if(elapsed>2 && elapsed<=(jump?12:11)){
            double lateral=(swings%2==0?1:-1)*(jump?.083:.057);
            double forward=jump?-.112:.065;
            for(int sign:new int[]{1,-1,0}){
                double px=x+nx*forward-nz*lateral*sign,pz=z+nz*forward+nx*lateral*sign;
                if(Duel.ray(board,x,z,px,pz)){x=px;z=pz;break;}
            }
        }
    }

    private void walk(Duel.Board board,double tx,double tz){
        if(detour!=null && (clock>=routeAt || Math.hypot(detour.x()-x,detour.z()-z)<.1))detour=null;
        for(int i=0;i<2;i++){
            double dx=(detour==null?tx:detour.x())-x,dz=(detour==null?tz:detour.z())-z;
            double r=Math.hypot(dx,dz);
            if(r<.001)return;
            double step=Math.min(1,profile.speed/r);
            double px=x+dx*step,pz=z+dz*step;
            if(Duel.ray(board,x,z,px,pz)){
                x=px;z=pz;yaw=Duel.face(dx,dz);return;
            }
            if(i!=0||clock<routeAt)return;
            detour=Duel.route(board,x,z,tx,tz);
            routeAt=clock+(detour==null?12:28);
            if(detour==null)return;
        }
    }
}
