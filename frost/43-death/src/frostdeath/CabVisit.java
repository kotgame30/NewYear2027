package frostdeath;

import net.minecraft.world.phys.Vec3;
import static frostdeath.Blocking.*;
import static java.lang.Math.*;

/** Rigid points of the door and steering column. The same time base drives
 * both the actor rig and sound, even if a viewer turns their back on the car. */
final class CabVisit {
    private CabVisit(){}
    static final int KEY=79,START=85,IDLE=119,GAS=157,STOP=246;
    static final Vec3 MOTOR=car(0,.964,1.51);
    // A continuous foot well between the seat and the dashboard leaves room
    // for the hand in front of the key. Shared by the car, pose and sound.
    static final double DASH=.211;
    static final Vec3 BRAKE=car(.679,.620,.141);
    static final Vec3 SWITCH=car(.710,.739,.073+DASH);
    static Vec3 choke(double amount){return car(.736,.827,.095+DASH-.023*amount);}
    // In this frame +Z is forward and +X is the driver's left.
    static int side(Scene task){return passenger(task)?-1:1;}
    static final double SWING=67;
    static boolean power(Scene scene){return scene==Scene.CRANK||scene==Scene.BLIP||scene==Scene.REV;}
    static boolean escape(Scene scene){return scene==Scene.OUT||scene==Scene.OUT_R||scene==Scene.OUT_KEY||scene==Scene.OUT_PULL;}
    static boolean ignition(Scene scene){return power(scene)||scene==Scene.OUT_KEY||scene==Scene.OUT_PULL;}
    static double holdCable(Scene scene,double t){
        if(power(scene))return hold(120,138,209,231,t);
        return scene==Scene.OUT_PULL?1-ease(0,6,t):0;
    }
    static boolean passenger(Scene scene){return scene==Scene.GLOVE||scene==Scene.OUT_R;}
    static boolean door(Scene scene){return power(scene)||escape(scene)||scene==Scene.OPEN||scene==Scene.GLOVE;}
    static final double RELEASE_SPEED=86./Scene.OUT.duration;
    static double phase(Scene scene,double t){
        if(!door(scene))return 0;
        if(escape(scene))return clamp(RELEASE_SPEED*(scene.duration-t),0.,86.);
        return clamp(min(t,scene.duration-t),0.,86.);
    }
    static double amount(Scene scene,double t){return ease(12,40,phase(scene,t));}
    static double leanIn(double phase){return ease(42,65,phase);}
    static double reach(double phase){return ease(55,78,phase);}
    static double throttle(Scene scene,double age){
        if(scene==Scene.BLIP)return hold(GAS,GAS+6,GAS+9,GAS+20,age);
        if(scene==Scene.REV)return max(hold(GAS,GAS+11,GAS+21,GAS+34,age),
                                       hold(GAS+21,GAS+34,GAS+40,GAS+59,age));
        return 0;
    }
    static double torque(Scene scene,double age){
        if(!power(scene))return 0;
        return (.16*hold(START+2,START+9,START+22,START+27,age)+
            .63*hold(START+21,START+24,START+25,START+32,age)+
            (.34+.64*throttle(scene,age))*hold(START+21,IDLE,STOP,STOP+16,age));
    }
    static Vec3 handle(int side,double amount){
        double rad=toRadians(SWING*amount);
        return car(side*(.914+.085*cos(rad)+1.154*sin(rad)),.718,.676+.085*sin(rad)-1.154*cos(rad));
    }
    static Vec3 grip(int side,double amount,double phase){
        // Release the latch, then guide the trailing edge around the body.
        double rad=toRadians(SWING*amount);
        double slide=ease(18,34,phase);
        double x=.133-.078*ease(34,40,phase), z=1.154+.241*slide;
        return car(side*(.914+x*cos(rad)+z*sin(rad)),.738+.038*slide,.676+x*sin(rad)-z*cos(rad));
    }
    static double straighten(double phase){return hold(14,22,25,34,phase);}
    static double drawer(Scene scene,double phase){
        return passenger(scene)?ease(76,85,phase):0;
    }
    static Vec3 glove(double drawer){
        double rad=toRadians(72*drawer);
        return car(-.563,.734+.077*cos(rad)-.094*sin(rad),.139+DASH-.077*sin(rad)-.095*cos(rad)-.029*sin(rad));
    }
    /** The sole stays fixed in car space until the next transfer of weight.
     * On exit we follow exactly the same prints in reverse order. */
    record Foot(Vec3 pos,double yaw){}
    static Foot shoe(Scene scene,double phase,int side){
        int h=side(scene);
        boolean outer=side==h;
        double a=outer?ease(10,25,phase):ease(24,40,phase);
        double b=outer?ease(43,57,phase):ease(52,71,phase);
        double c=outer?ease(63,77,phase):0;
        var start=car(h*1.491,0,-.909).add(rot(new Vec3(.147*side,0,.049*side),CAR_YAW-47*h));
        Vec3 ankle=start.lerp(car(h*(outer?2.014:1.524),0,outer?-.98:-.711),a)
            .lerp(car(h*(outer?1.792:1.419),0,outer?-.662:-.815),b)
            .lerp(car(h*1.439,0,-.511),c);
        double yaw=turn(CAR_YAW-47*h+8*side,CAR_YAW-h*(outer?8:4),a);
        yaw=turn(yaw,CAR_YAW-h*(outer?17:37),b);
        yaw=turn(yaw,CAR_YAW-42*h,c);
        return new Foot(ankle.add(0,.104*(sin(PI*a)+sin(PI*b)+sin(PI*c)),0),yaw);
    }
    static Pose body(Scene task,double age){
        double v=phase(task,age),open=amount(task,age);
        int h=side(task);
        double step=ease(27,42,v),kneel=ease(44,59,v),toward=ease(60,77,v);
        // Pull the rear edge from behind, then lean through the clear opening.
        double x=1.491+.252*ease(15,35,v)-.122*kneel-.200*toward;
        double z=-.909-.054*straighten(v)+.062*step+.049*kneel+.510*toward;
        double turnIn=passenger(task)?64:65;
        double yaw=CAR_YAW-h*(47+9*hold(4,11,15,24,v)-55*open+16*kneel+turnIn*toward);
        return new Pose(car(h*x,0,z),yaw,PI*(2*open+2*toward),.48*(sin(open*PI)+sin(toward*PI)),age);
    }
    static double approachPhase(Scene task,double age){return hold(2,12,37,52,phase(task,age));}
    static double contactHeight(double phase){
        return .168*hold(1,11,39,50,phase)+.389*ease(39,59,phase)-.051*straighten(phase);
    }
    // Taking an order while leaning inside must not lift the actor through the roof.
    // Rewind the same curve from the matching age, at a brisk but reachable pace.
    static Path retake(Path current,long now){
        Scene old=current.task();
        if(!door(old)||escape(old))return null;
        double ph=phase(old,now-current.time()-current.travel());
        if(ph<3)return null;
        var end=passenger(old)?Scene.OUT_R:Scene.OUT;
        if(power(old)&&ph>=75)end=holdCable(old,now-current.time()-current.travel())>.5?
            Scene.OUT_PULL:Scene.OUT_KEY;
        return new Path(end,now-end.duration+round(ph/RELEASE_SPEED),end.at,(float)end.yaw);
    }
}
