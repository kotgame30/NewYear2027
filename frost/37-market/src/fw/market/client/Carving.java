package fw.market.client;

import net.minecraft.util.Mth;
import static java.lang.Math.*;
import static fw.market.client.Workshop.*;

/** Original workshop sculptures. Distances are in sixteenths of a block.
 * Rounded edges are stepped and all hinges are modelled in local space. */
abstract class Carving {
    static final int INK=0x1b171b,BRASS=0xb87834,LIGHT=0xefd18a,COPPER=0x8c4a25,STEEL=0x546776,
        EDGE=0xa9bbc0,IRON=0x303c49,BLACK=0x17232b,PAPER=0xeed6aa,PEARL=0xffefcf,RED=0xa3332d;
    final Mesh m;
    final WorkPose p;
    boolean close,mid;
    final WorkRenderer paint;
    Carving(WorkRenderer renderer){paint=renderer;m=renderer.mesh;p=renderer.pose;}
    static final int PLAIN=0,TWILL=1,FUR=2,HIDE=3,METAL=4,WOOL=5,WOOD=6,LINEN=7;
    void finish(int material){paint.tile=material;}
    abstract void draw();
    final void sculpt(){
        mid=p.portrait||m.near(24);close=p.portrait||m.near(9);
        m.push();m.scale(.0625,.0625,.0625);
        finish(PLAIN);draw();finish(PLAIN);
        m.pop();
    }
    void b(double x,double y,double z,double w,double h,double d,int c){
        if(w>.001&&h>.001&&d>.001)m.box(x,y,z,w,h,d,c);
    }
    void pin(double x,double y,double z,double r,double d,int c){
        m.cyl(x,y,z,r,d,close?8:6,c);
    }
    void plate(double x,double y,double z,double w,double h,double d,double edge,int c){
        if(!mid||w<=2*edge||h<=2*edge){b(x,y,z,w,h,d,c);return;}
        b(x,y,z,w,h-2*edge,d,c);
        b(x,y+h*.5-edge*.5,z,w-2*edge,edge,d-.006,c);
        b(x,y-h*.5+edge*.5,z,w-2*edge,edge,d-.006,c);
    }
    void pivot(double x,double y,double z,double rx,double ry,double rz){
        m.push();m.move(x,y,z);
        if(ry!=0)m.ry(ry);if(rx!=0)m.rx(rx);if(rz!=0)m.rz(rz);
    }
    void end(){m.pop();}
    /** Local Y lies along the directed segment. The caller may add cuffs to the distal end. */
    double along(double x,double y,double z,double X,double Y,double Z){
        double u=X-x,v=Y-y,w=Z-z;
        double horizontal=sqrt(u*u+w*w);
        pivot(x,y,z,toDegrees(atan2(horizontal,v)),toDegrees(atan2(u,w)),0);
        return sqrt(horizontal*horizontal+v*v);
    }
    void bar(double x,double y,double z,double X,double Y,double Z,double w,double d,int color){
        double len=along(x,y,z,X,Y,Z);b(0,len*.5,0,w,len,d,color);end();
    }
    void stud(double x,double y,double z,double size){
        if(close){
            m.cyl(x,y,z,size,.23,6,BRASS);
            b(x,y,z+.12,size*1.04,.12,.08,COPPER);
        }else b(x,y,z,size*1.6,size*1.6,.24,BRASS);
    }
    void cog(double x,double y,double z,double rad,double turn,int material,int shine,int teeth){
        pivot(x,y,z,0,0,turn);
        m.cyl(0,0,0,rad*.86,rad*.28,12,material);
        if(mid)for(int i=0;i<teeth;i++){
            b(0,rad*.87,0,rad*2.7/teeth,rad*.28,rad*.26,material);m.rz(360./teeth);
        }
        m.cyl(0,0,rad*.146,rad*.609,.07,10,IRON);
        if(mid)for(int i=0;i<4;i++){b(0,.39*rad,.185*rad,.16*rad,.615*rad,.106*rad,material);m.rz(90);}
        pin(0,0,.2*rad,.285*rad,.26*rad,shine);
        end();
    }
    void seam(double x,double y,double z,double dx,double dy,int n,int color){
        if(close)for(int i=0;i<n;i++)b(x+dx*i,y+dy*i,z,max(.12,abs(dx)*.54),max(.12,abs(dy)*.54),.075,color);
    }
    static double blend(double a,double b,double v){return a+(b-a)*v;}
    static double wave(double t,double offset,double period){
        return sin((t+offset)*2*PI/period);
    }
    static final class WorkPose {
        int phase;
        boolean portrait,cropped;
        double now,age,wordAge,beat,idle,air,gaze,talk,blink,say,nod,protest,inspect,hello,approve,success;
        double deskX,deskY,deskZ,deskYaw,actorYaw;
        double sit,stand,pace,cycle,foot,walk,breath,work,travel;
        String signal;
        double ratchet,showLever,followCart;
        void sample(Act a,double partial,boolean icon){
            now=a.actor.level().getGameTime()+partial;portrait=icon;cropped=icon;
            deskX=deskY=deskZ=0;deskYaw=actorYaw=0;
            if(!icon&&a.actor instanceof groundwork.SableTailor){
                // The helmet rests on the same table even while its owner is walking.
                var room=SiteView.shop();
                var home=room==null?new net.minecraft.world.phys.Vec3(1702.5,80,-1548.45):room.map(1702.5,80,-1548.45);
                var delta=home.subtract(a.actor.getPosition((float)partial));
                actorYaw=Mth.rotLerp((float)partial,a.actor.yRotO,a.actor.getYRot());
                deskX=delta.x*16;deskY=delta.y*16;deskZ=delta.z*16;
                deskYaw=room==null?180:180+room.degrees();
            }
            phase=a.phase;age=now-a.changedAt;wordAge=now-a.started;signal=a.word;
            beat=(now+a.offset)%a.period;
            idle=Mth.lerp(partial,a.prevWeight,a.weight);
            talk=a.mouth(now);say=pulse(wordAge,0,4,19,32);
            double t=now+a.offset;
            double bl=(t+17)%113,again=(t+43)%177;
            blink=max(pulse(bl,0,1.3,1.87,3.8),pulse(again,0,1,1.45,3.41));
            air=wave(t,0,87)+.27*wave(t,6,49);breath=air*.127;
            hello=signal.startsWith("hello")?pulse(wordAge,0,6,18,30):0;
            approve=signal.startsWith("yes")?pulse(wordAge,0,6,17,28):0;
            success=signal.startsWith("done")?pulse(wordAge,1,7,23,37):0;
            inspect=signal.startsWith("think")?pulse(wordAge,1,9,24,39):0;
            protest=signal.startsWith("no")?pulse(wordAge,1,4,22,32)*wave(wordAge,0,14):0;
            nod=(approve+success)*(.6-.52*wave(wordAge,1,13))+.57*hello*wave(wordAge,-5,18);
            gaze=icon?0:a.glance*18*pulse(wordAge,0,7,34,60);
            if(!icon)gaze=Mth.lerp(a.directed(now),gaze,a.turn);
            sit=step(Mth.lerp(partial,a.lastSeated,a.seated));stand=1-sit;
            cycle=Mth.lerp(partial,a.priorCycle,a.cycle);pace=Mth.lerp(partial,a.priorPace,a.pace);
            foot=sin(cycle)*pace;walk=cos(cycle)*pace;
            travel=pace*abs(sin(cycle));
            work=idle*pulse(beat,56,71,118,144);
            ratchet=-1;showLever=followCart=0;
            if(!icon&&phase==0&&a.winch!=null&&a.winch.isAlive()){
                if(a.winch.turning()){
                    ratchet=a.winch.age((float)partial);
                    followCart=step((ratchet-24)/15);
                }else if(a.winch.delivered())followCart=1-step((a.winch.age((float)partial)-10)/22);
                else showLever=pulse(now-a.glanceAt,0,9,38,53);
            }
        }
    }
}
