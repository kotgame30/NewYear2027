package bench;

import fw.ll.Actor;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.MoverType;

/** Timed in the ordinary server tick loop. Stage a living opponent at the pane.
 * Combat selects the attack. No manual frame advancement or writes to pane state.
 */
final class Hinge {
    int window,first,last,hit,start,retreat;
    double peak,back,prior,delta;
    Vec3 origin,axis,side;
    static void set(Object obj,String key,Object value)throws Exception{
        var field=obj.getClass().getDeclaredField(key);field.setAccessible(true);field.set(obj,value);
    }
    void tick(GlassBench b)throws Exception{
        final boolean old=b.mode.equals("hingeOld");
        int segment=(b.tick-188)/90;
        int time=(b.tick-188)%90;
        var a=(Actor)b.w.getEntity(GlassBench.boss);
        var p=b.players.getFirst();
        if(segment>=3){
            for(int i=0;i<3;i++)b.check(b.value("llglass","silver"+i)==1,"actual pane broken "+i);
            b.check(a!=null&&a.getHealth()==320,"no synthetic damage to glazier");
            b.stores();b.end();return;
        }
        if(time==0){
            axis=(Vec3)Drills.method(Drills.combat(),"across",int.class).invoke(null,segment);
            side=new Vec3(axis.z,0,-axis.x);
            var base=((Vec3)Drills.method(Drills.combat(),"plane",int.class).invoke(null,segment)).add(0,-.35,0);
            origin=base.add(axis.scale(5.5));
            Vec3 stand=base.add(axis.scale(1.71));
            a.moveTo(origin.x,65,origin.z,0,0);
            a.setDeltaMovement(Vec3.ZERO);
            p.moveTo(stand.x,65,stand.z,0,0);
            p.setDeltaMovement(Vec3.ZERO);p.setOnGround(true);
            b.check(b.w.noCollision(a)&&b.w.noCollision(p),"contestants clear of geometry "+segment);
            b.check(p.getTags().contains("aurora_arena"),"registered competitor");
            // Start the decision at an attack-ready idle. The game must pick ram.
            Drills.method(Actor.class,"face",Vec3.class).invoke(a,base);
            Drills.action(a,"idle");
            set(a,"victim",p);set(a,"last","");set(a,"cycle",1);set(a,"ready",0);
            set(a,"closeStrikes",0);set(a,"pathToGlass",null);
            start=first=hit=-1;last=window=retreat=0;
            peak=back=prior=delta=0;
            return;
        }
        String k=Drills.clip(a);
        float f=(float)Drills.method(Actor.class,"frame").invoke(a);
        if(time==1){
            b.check(k.equals("ram"),"game chose a ram "+segment+" current "+k);
            start=b.tick;
        }
        int elapsed=b.tick-start;
        if(elapsed>=9&&elapsed<=17){
            p.move(MoverType.SELF,side.scale(.239));
            retreat++;
        }
        if(k.equals("ram")||k.equals("breach")){
            double distance=origin.subtract(a.position()).dot(axis);
            if(elapsed<=28){peak=Math.max(peak,distance);back=Math.max(back,peak-distance);}
            delta=Math.max(delta,prior-f);prior=f;
            if(k.equals("breach")&&hit<0)hit=elapsed;
            boolean exposed=(boolean)Drills.method(Actor.class,"exposed").invoke(a);
            if(exposed){window++;if(first<0)first=elapsed;last=elapsed;}
            if(elapsed>=12&&elapsed<=29)
                System.out.printf(Locale.US,"BENCH TRACK mirror=%d tick=%d clip=%s frame=%.4f forward=%.5f core=%b%n",
                        segment,elapsed,k,f,distance,exposed);
        }
        if(elapsed==68){
            System.out.printf(Locale.US,"BENCH HINGE mirror=%d hit=%d backward=%.5f keys=%.4f open=%d..%d vulnerable=%d%n",
                segment,hit,back,delta,first,last,window);
            b.check(hit>=14&&hit<=21&&b.value("llglass","silver"+segment)==1,"natural blade contact "+segment);
            b.check(retreat==9&&Math.abs(p.position().subtract(origin).dot(side))>1.3,"defender stepped clear");
            b.check(window==40&&first==28&&last==67,"original time for the counterattack");
            b.check(old?back>.9&&delta>4:back<.001&&delta<.001,"no lunge replay expected="+!old);
        }
    }
}
