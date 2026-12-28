package frostbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import frostbases.ControlFace;
import frostbases.EquipmentSeries;
import frostbases.PowerNode;
import frostbases.PowerType;
import frostbases.client.PowerRenderer.Draw;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;

import static frostbases.EquipmentSeries.*;
import static frostbases.PowerType.*;

/** Client-only hydraulics. The collector, motor, valve guides and metalwork
 * are baked into the chunk. The station dial remains the only source of motion. */
final class WetBench {
    private WetBench(){}
    private static final Map<PowerNode,Motion> MOTION=new WeakHashMap<>();

    static void keys(PowerType type,EquipmentSeries series,List<String> keys){
        keys.addAll(List.of("act","sign_live","sign_dark","sign_low","sign_off"));
        if(type==BOOSTER){
            keys.addAll(List.of("ram","rod","coupling","pinion"));
            if(series==PHINEAS)keys.add("bellows");
        }else{
            keys.addAll(List.of("count1","tap","buoy"));
            if(type==SLUICE)keys.addAll(List.of("pressure","count2","count3","gate","outfall","spindrift"));
        }
    }

    private static void shift(PoseStack pose,double x,double y,double z){
        pose.translate(x/16,y/16,z/16);
    }
    private static void turn(Draw r,String part,Axis axis,double x,double y,double z,double angle){
        var pose=r.pose();
        pose.pushPose();
        shift(pose,x,y,z);
        pose.mulPose(axis.rotationDegrees((float)angle));
        shift(pose,-x,-y,-z);
        r.model(part);
        pose.popPose();
    }
    private static void column(Draw r,String part,double y,double fraction){
        var p=r.pose();
        p.pushPose();
        shift(p,0,y,0);
        p.scale(1,(float)fraction,1);
        shift(p,0,-y,0);
        r.model(part);
        p.popPose();
    }
    private static double approach(double old,double goal,double factor){
        double v=old+(goal-old)*factor;
        return Math.abs(v-goal)<.0008?goal:v;
    }

    private static final class Motion {
        double last=-1,fill,tap,feed,back,speed,angle,velocity,pressure;
        int direction;
        void sample(PowerNode n,int bits,double t){
            double dt=t-last;
            boolean first=last<0 || dt<0 || dt>18;
            last=t;
            if(n.type()==BOOSTER){
                // Only an allocated, working pump drives the eccentric. The
                // last fraction of a turn is the inertia of the flywheel.
                boolean driving=(bits&15)==7;
                double target=driving?1:0;
                double limit=n.series()==STANDARD?14:n.series()==DESPICABLE?17:11;
                double old=speed;
                speed=first?target:approach(speed,target,1-Math.exp(-dt*(driving?.39:.31)));
                if(!driving && speed<.022)speed=0;
                if(!first)angle=(angle+(old+speed)*.5*limit*dt)%360;
                return;
            }
            double f=first?1:1-Math.exp(-.4*dt);
            double volume=(bits>>>14&31)/31.;
            // No waves in a vessel at rest. The float settles only after
            // an actual change in the replicated volume.
            velocity=first?0:approach(velocity,volume-fill,f);
            fill=approach(fill,volume,f);
            tap=approach(tap,(bits&(4<<19))!=0?1:0,f);
            if(n.type()!=SLUICE)return;
            int phase=bits>>>11&7;
            boolean flowing=(bits&PowerNode.FLOWING)!=0;
            // Phase 3 includes a brief counterflow holding a damaged room.
            // A gravity return (4) remains possible with a dead main cable.
            direction=!flowing?0:phase==4?-1:phase==2 || phase==3?1:0;
            feed=approach(feed,direction>0?1:0,f);
            back=approach(back,direction<0?1:0,f);
            pressure=approach(pressure,Math.abs(direction),first?1:1-Math.exp(-.28*dt));
        }
    }

    static void draw(Draw r,double t){
        var n=r.n();
        var m=MOTION.computeIfAbsent(n,k->new Motion());
        int bits=n.dial();
        m.sample(n,bits,t);
        var eye=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        var pos=n.getBlockPos();
        double dx=eye.x-pos.getX()-.5,dy=eye.y-pos.getY()-.5,dz=eye.z-pos.getZ()-.5;
        double distance=dx*dx+dy*dy+dz*dz;
        double axial=dx*n.front().getStepX()+dz*n.front().getStepZ();
        // Keep the entire mechanism in a close pass or a grazing view.
        boolean close=distance<24*24;
        boolean front=distance<7*7 || axial>0 || axial*axial<.28*distance;
        boolean back=distance<7*7 || axial<0 || axial*axial<.28*distance;
        if(front){
            String lens=(bits&1)==0?"sign_off":(bits&8)!=0?"sign_low":(bits&2)==0?"sign_dark":"sign_live";
            r.model(lens,n.type()!=CISTERN && (bits&3)==3?LightTexture.FULL_BRIGHT:r.light());
        }
        if(n.type()==BOOSTER){
            if(close)turn(r,"coupling",Axis.ZP,8,8,0,m.angle);
            if(front)pump(r,m);
            return;
        }
        boolean tank=n.type()==CISTERN;
        if(dy>-.5 || close)turn(r,"tap",Axis.YP,12.43,0,8,90*m.tap);
        var series=n.series();
        if(m.fill>.0007 && (!tank || front)){
            double floor=tank?series==STANDARD?2.49:series==DESPICABLE?7.98:3.49:3;
            double height=tank?series==STANDARD?10.04:series==DESPICABLE?4.58:7.32:9.13;
            column(r,"count1",floor,m.fill);
            double ripple=Math.clamp(m.velocity*1.6,-.12,.12);
            r.lift("buoy",Math.clamp((height-.43)*m.fill+ripple,0,height-.41));
        }
        if(tank){
            if(front){
                double x=series==STANDARD?3.68:series==DESPICABLE?4.38:3.57;
                double y=series==STANDARD?10.55:series==DESPICABLE?10.27:11.83;
                turn(r,"act",Axis.ZP,x,y,0,-68+136*m.fill);
            }
            return;
        }
        double pulse=m.direction==0?0:Math.sin(.86*t+Math.floorMod(pos.hashCode(),19));
        if(front){
            double x=series==STANDARD?6.07:series==DESPICABLE?6.77:6.68;
            double y=series==STANDARD?12.22:series==DESPICABLE?12.31:12.62;
            turn(r,"pressure",Axis.ZP,x,y,0,-68+131*m.pressure+3*pulse);
            // The sliding plate and stem follow the valve. Never expose a
            // stream during surveying, priming, a blocked line or a pause.
            double open=Math.max(m.feed,m.back);
            r.lift("gate",2.16*open);
            if(m.direction!=0 && open>.03){
                r.lift("outfall",.075*pulse*m.direction);
                if(close){
                    // The return draws the foam up through the bars. At
                    // each end the fixed grate masks the next short pass.
                    double wave=t*.087+Math.floorMod(pos.hashCode(),11)/11.;
                    wave-=Math.floor(wave);
                    r.lift("spindrift",2.69*(m.direction<0?wave:1-wave));
                }
            }
            turn(r,"act",Axis.ZP,16-ControlFace.WHEEL_X,ControlFace.WHEEL_Y,0,
                216*m.feed+(m.direction>0?1.12*pulse:0));
        }
        if(back){
            turn(r,"count2",Axis.ZP,ControlFace.REAR_X,ControlFace.REAR_Y,0,
                -202*m.back+(m.direction<0?1.21*pulse:0));
            if(m.direction!=0){
                var p=r.pose();
                p.pushPose();
                shift(p,0,.59*(m.feed-m.back),0);
                turn(r,"count3",Axis.ZP,13.035,7.68,0,m.direction>0?90:-90);
                p.popPose();
            }
        }
    }

    private static void pump(Draw r,Motion m){
        turn(r,"act",Axis.ZP,8,8,0,m.angle);
        follower(r,-2*m.angle,r.n().series()==PHINEAS);
        if(r.n().series()==DESPICABLE){
            var p=r.pose();
            p.pushPose();
            shift(p,-11.52,0,0);
            follower(r,180-2*m.angle,false);
            p.popPose();
        }
    }

    private static void follower(Draw r,double angle,boolean bellows){
        // The small wheel has half the pitch radius of the driver. Its
        // pin starts at bottom dead centre. A rigid 4.1-unit link connects
        // the pin to the vertical slide; only the fabric below the cap folds.
        double phase=Math.toRadians(angle);
        double x=1.03*Math.sin(phase),y=-1.03*Math.cos(phase);
        double rise=Math.sqrt(4.1*4.1-x*x);
        double travel=y+rise-4.1;
        turn(r,"pinion",Axis.ZP,13.76,8,0,angle);
        var pose=r.pose();
        pose.pushPose();
        shift(pose,x,y,0);
        turn(r,"rod",Axis.ZP,13.76,8,0,Math.toDegrees(Math.atan2(x,rise)));
        pose.popPose();
        r.lift("ram",travel);
        if(bellows)column(r,"bellows",14.55,(2.05-travel)/2.05);
    }
}
