package frostbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import frostbases.AirControls;
import frostbases.EquipmentSeries;
import frostbases.PowerNode;
import frostbases.PowerType;
import frostbases.client.PowerRenderer.Draw;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static frostbases.PowerType.*;

/** The shell, including corners, liners, rails and flanges, is baked. Only
 * actual indicators, linkages and shutters move in the block entity renderer. */
final class AirRenderer {
    private AirRenderer(){}
    private static final String[] MIX={"mix1","mix2","mix3","mix4"};
    private static final Direction[] SIDES=Direction.values();
    private static final Map<PowerNode,Motion> MOTION=new WeakHashMap<>();
    private static final int BRIGHT=LightTexture.FULL_BRIGHT;

    static void keys(PowerType type,EquipmentSeries series,List<String> keys){
        IronRenderer.keys(type,series,keys);
        if(type==DAMPER)keys.addAll(List.of("telltale","dog","cylinder"));
        if(type==GRILLE)keys.add("bank");
        if(type==BLOWER)keys.addAll(List.of("meniscus","electrode"));
        keys.add(switch(type){
            case DUCT->"arrow";
            case GRILLE->"slat";
            case DAMPER->"rod";
            case BLOWER->"witness";
            default->throw new IllegalArgumentException(type.id());
        });
    }
    private static void shift(PoseStack pose,double x,double y,double z){
        pose.translate(x/16,y/16,z/16);
    }
    private static void turn(PoseStack pose,Axis axis,double x,double y,double z,double degrees){
        shift(pose,x,y,z);
        pose.mulPose(axis.rotationDegrees((float)degrees));
        shift(pose,-x,-y,-z);
    }
    private static void face(PoseStack p,Direction side){
        if(side.getAxis().isVertical())turn(p,Axis.XP,8,8,8,side==Direction.UP?90:-90);
        else turn(p,Axis.YP,8,8,8,180-side.toYRot());
    }
    private static double ease(double u){
        return u<=0?0:u>=1?1:u*u*(3-2*u);
    }
    private static int direction(int bits){return (bits&4)==0?0:(bits&1<<11)!=0?1:-1;}

    private static final class Motion {
        double last=-1,from,until,lift,pull,rpm,wheel,knob,level;
        boolean raised;
        void sample(PowerNode n,int bits,double t){
            double dt=t-last;
            boolean first=last<0 || dt<0 || dt>8;
            last=t;
            double f=first?1:1-Math.exp(-.59*dt);
            int sign=direction(bits);
            pull+=(sign-pull)*f;
            if(Math.abs(pull)<.003)pull=0;
            if(n.type()!=BLOWER){
                boolean now=n.getBlockState().getValue(BlockStateProperties.OPEN);
                if(first){raised=now;lift=from=now?1:0;until=t;}
                else if(now!=raised){raised=now;from=lift;until=t+AirControls.SWING;}
                lift=from+((raised?1:0)-from)*ease(1-(until-t)/AirControls.SWING);
                return;
            }
            boolean coupled=(bits&1<<19)!=0;
            // A temporary bypass can swap the air path without reversing the
            // actual Create shaft. Keep the two directions independent.
            int speed=coupled?(bits>>>4&127)*2:90;
            int shaft=coupled && sign!=0?((bits&1<<18)!=0?1:-1):sign;
            double goal=shaft*speed;
            if(coupled || first)rpm=goal;
            else{
                double d=dt*(sign==0?16:12);
                rpm+=Math.clamp(goal-rpm,-d,d);
            }
            if(!first)wheel=(wheel+rpm*.3*dt)%360;
            knob+=(((bits&1)!=0?1:0)-knob)*f;
            level+=(((bits>>>29)&7)/7.-level)*f;
        }
    }

    static void draw(Draw r,double t){
        int bits=r.n().dial();
        if(r.n().type()==DUCT){
            if((bits&((1<<18)|4))!=0)duct(r,bits,t);
            return;
        }
        var state=MOTION.computeIfAbsent(r.n(),k->new Motion());
        state.sample(r.n(),bits,t);
        var eye=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        var pos=r.n().getBlockPos();
        double dx=eye.x-pos.getX()-.5,dy=eye.y-pos.getY()-.5,dz=eye.z-pos.getZ()-.5;
        double distance=dx*dx+dy*dy+dz*dz;
        if(r.n().type()==BLOWER){
            var facing=r.n().front();
            double axial=dx*facing.getStepX()+dz*facing.getStepZ();
            blower(r,state,bits,distance,axial,dy);
        }else gate(r,state,bits,t,distance<22*22);
    }

    private static void duct(Draw r,int bits,double t){
        var pose=r.pose();
        int side=(bits>>>20&7)-1,sign=direction(bits);
        if(side>=0 && side<6){
            boolean tear=(bits&1<<18)!=0;
            pose.pushPose();
            face(pose,SIDES[side]);
            boolean rim=!tear || AirControls.branch(r.n(),SIDES[side]);
            if(tear){
                pose.pushPose();
                if(rim){
                    shift(pose,8,14.7,.04);
                    pose.scale(.77f,.18f,.54f);
                    shift(pose,-8,-8,0);
                }
                r.model("rip");
                pose.popPose();
            }
            if(sign!=0){
                shift(pose,0,rim?6.63:0,rim?0:.49);
                if(!rim && sign<0)turn(pose,Axis.ZP,8,8.12,.09,18*Math.sin(t*.91));
                double angle=!rim && sign<0?5:sign*55;
                turn(pose,Axis.XP,8,8.12,.09,angle+(sign<0 && !rim?3:12)*Math.sin(t*1.04));
                r.model("tail");
            }
            pose.popPose();
        }
        // Clip the small travelling vane at distance. No per-section motion
        // cache, network clock, loose smoke or light source on the pipe run.
        int feed=(bits>>>4&7)-1,branch=(bits>>>7&7)-1;
        if(sign==0 || (bits&1<<18)!=0 || feed<0 || feed>=6 || branch<0 || branch>=6)return;
        var camera=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        var delta=camera.subtract(r.n().getBlockPos().getCenter());
        if(delta.lengthSqr()>24*24)return;
        // A shut branch does not enlarge the inspection disc of its T.
        // Choose the saddle from the metalwork and the arrows from pressure.
        int ports=0;
        for(var d:SIDES)if(AirControls.branch(r.n(),d))ports|=1<<d.ordinal();
        int outlets=bits>>>23&63;
        if(outlets==0)outlets=1<<branch;
        int other=1<<SIDES[feed].getOpposite().ordinal();
        boolean straight=ports==(other | 1<<feed);
        boolean elbow=!straight && Integer.bitCount(ports)==2;
        int arms=(straight?outlets:outlets | 1<<feed)&ports;
        double phase=t*.54+(r.n().getBlockPos().asLong()&15)*.37;
        for(var normal:SIDES){
            if((ports&1<<normal.ordinal())!=0 || side==normal.ordinal() ||
                elbow && (ports&1<<normal.getOpposite().ordinal())!=0 ||
                normal.getStepX()*delta.x+normal.getStepY()*delta.y+normal.getStepZ()*delta.z<.415)continue;
            var up=normal==Direction.UP?Direction.SOUTH:normal==Direction.DOWN?Direction.NORTH:Direction.UP;
            var right=normal.getAxis().isVertical()?Direction.EAST:normal.getClockWise();
            for(var arm:SIDES){
                if((arms&1<<arm.ordinal())==0 || normal.getAxis()==arm.getAxis())continue;
                boolean outbound=(sign>0)!=(arm.ordinal()==feed);
                Direction travel=outbound?arm:arm.getOpposite();
                pose.pushPose();
                face(pose,normal);
                turn(pose,Axis.ZP,8,8,8,travel==up?0:travel==up.getOpposite()?180:travel==right?-90:90);
                if(!straight){
                    shift(pose,8,8+(outbound?1.27:-1.27),.21);
                    pose.scale(.52f,.52f,1);
                    shift(pose,-8,-8,0);
                }
                shift(pose,0,.36*Math.sin(phase),0);
                r.model("arrow");
                pose.popPose();
            }
        }
    }

    private static void gate(Draw r,Motion m,int bits,double t,boolean close){
        var pose=r.pose();
        boolean vent=r.n().type()==GRILLE;
        // A short throw of the safety dog takes up the slack before the
        // door lifts. The last movement still lands exactly on SWING.
        double lift=vent?m.lift:Math.max(0,(m.lift-.115)/.885);
        double arc=Math.sin(Math.PI*lift);
        pose.pushPose();
        turn(pose,Axis.XP,8,AirControls.HINGE_Y,AirControls.HINGE_Z,-90*lift);
        r.model("leaf");
        if(vent){
            if(!close || Math.abs(m.pull)*(1-lift)<.003)r.model("bank");
            else{
                int count=switch(r.n().series()){
                    case STANDARD->5;
                    case DESPICABLE->4;
                    case PHINEAS->6;
                };
                for(int i=0;i<count;i++){
                    pose.pushPose();
                    shift(pose,0,(i-(count-1)*.5)*(9.27/count)-.39,0);
                    turn(pose,Axis.XP,8,8,1.2,m.pull*39*(1-lift));
                    r.model("slat");
                    pose.popPose();
                }
            }
        }else{
            turn(pose,Axis.ZP,8,7.53,1,ease(m.lift/.31)*switch(r.n().series()){
                case STANDARD->-90;
                case DESPICABLE->45;
                case PHINEAS->-122;
            });
            r.model("dog");
        }
        pose.popPose();
        pose.pushPose();
        shift(pose,0,.14*lift,.24*arc+.13*lift);
        turn(pose,Axis.XP,8,14.94,1,-17*lift-22*arc);
        r.model("handle");
        pose.popPose();
        if(vent){
            double phase=t*.92+(r.n().getBlockPos().asLong()&31);
            pose.pushPose();
            turn(pose,Axis.XP,3.08,12.17,.5,m.pull*(64+6*Math.sin(phase)));
            r.model("tape");
            turn(pose,Axis.XP,3.08,8.92,.5,m.pull*(10+14*Math.sin(phase-1.11)));
            r.model("tip");
            pose.popPose();
            return;
        }
        double play=switch(r.n().series()){
            case STANDARD->0;
            case DESPICABLE->-10*arc;
            case PHINEAS->19*arc*Math.sin(4.6*lift);
        };
        double angle=58-116*lift+play;
        pose.pushPose();
        turn(pose,Axis.XP,8,8,8,angle);
        r.model("lever_x");
        pose.popPose();
        pose.pushPose();
        turn(pose,Axis.YP,8,8,8,-angle);
        r.model("lever_y");
        pose.popPose();
        // Guided pushrod between the actual lever pin and the upper trunnion.
        double a=Math.toRadians(angle),y=8+2.55*Math.cos(a),z=8+2.55*Math.sin(a);
        double dy=AirControls.HINGE_Y-y,dz=AirControls.HINGE_Z-z;
        pose.pushPose();
        shift(pose,8,y,z);
        pose.mulPose(Axis.XP.rotationDegrees((float)Math.toDegrees(Math.atan2(dz,dy))));
        double span=Math.hypot(dy,dz);
        shift(pose,-8,0,-8);
        if(close){
            pose.pushPose();
            shift(pose,0,span-3.37,0);
            r.model("cylinder");
            pose.popPose();
        }
        pose.scale(1,(float)(span/8),1);
        r.model("rod");
        pose.popPose();
        if((bits&1<<12)!=0)r.model("bypass");
        int wake=(bits>>>(direction(bits)>0?7:4)&7)-1;
        if(lift>.92 && direction(bits)!=0 && wake>=0 && wake<6){
            pose.pushPose();
            if(SIDES[wake]!=r.n().front())turn(pose,Axis.YP,8,8,8,180);
            shift(pose,0,0,.4*Math.sin(.53*t));
            r.model("telltale");
            pose.popPose();
        }
    }

    private static void blower(Draw r,Motion m,int bits,double distance,double axial,double up){
        var pose=r.pose();
        boolean rotating=(bits&4)!=0;
        boolean coupled=(bits&1<<19)!=0;
        boolean close=distance<9*9;
        // A long run of ducts often shows only the drive or only the face.
        // Leave the grazing angles intact. Never walk the world from a BER.
        boolean skim=close || axial*axial<.28*distance;
        boolean front=skim || axial>0,back=skim || axial<0;
        boolean side=close || distance>axial*axial+up*up+.9;
        if(front){
            r.model((bits&1)==0?"sign_off":(bits&2)==0?"sign_dark":(bits&8)!=0?"sign_low":"sign_live",
                (bits&3)==3?BRIGHT:r.light());
            pose.pushPose();
            turn(pose,Axis.ZP,8,8,8,m.wheel);
            r.model("rotor");
            pose.popPose();
            for(int i=-1;i<=1;i+=2){
                pose.pushPose();
                shift(pose,0,1.94*i,0);
                turn(pose,Axis.XP,8,8,.75,m.pull*66);
                r.model("louver");
                pose.popPose();
            }
            if((bits&1<<12)!=0)r.model("bypass");
            if(distance<24*24){
                pose.pushPose();
                turn(pose,Axis.ZP,11.72,12.17,0,-68+136*Math.abs(m.rpm)/256.);
                r.model("rpm");
                pose.popPose();
                if(r.n().series()==EquipmentSeries.DESPICABLE){
                    pose.pushPose();
                    turn(pose,Axis.ZP,4.28,12.17,0,-68+136*m.level);
                    r.model("quantity");
                    pose.popPose();
                }
            }
        }
        if(back){
            if(coupled){
                r.model("coupling");
                pose.pushPose();
                turn(pose,Axis.ZP,8,8,8,m.wheel);
                r.model("shaft");
                pose.popPose();
            }else r.model("electrode");
            if((bits&1<<13)!=0)r.model("filter");
        }
        double lag=Math.sin(Math.PI*m.knob);
        double play=switch(r.n().series()){
            case STANDARD->0;
            case DESPICABLE->18*lag*(1-m.knob);
            case PHINEAS->-23*lag*Math.sin(6*m.knob);
        };
        double angle=52-87*m.knob-19*m.pull+play;
        if(close || up>-.25){
            pose.pushPose();
            turn(pose,Axis.YP,8,8,8,-angle);
            r.model("knob_top");
            pose.popPose();
        }
        if(!side)return;
        pose.pushPose();
        turn(pose,Axis.XP,8,8,8,angle);
        r.model("lever");
        pose.popPose();
        pose.pushPose();
        turn(pose,Axis.XP,8,5.66,3.22,-m.wheel);
        r.model("witness");
        pose.popPose();
        if(rotating)r.model((bits&1<<11)!=0?"intake":"exhaust",BRIGHT);
        int kind=bits>>>14&7;
        if(kind>=1 && kind<=4 && m.level>.001){
            pose.pushPose();
            shift(pose,0,4.09,0);
            pose.scale(1,(float)m.level,1);
            shift(pose,0,-4.09,0);
            r.model(MIX[kind-1],(bits&1<<17)!=0?BRIGHT:r.light());
            pose.popPose();
            if(distance<24*24)r.lift("meniscus",7.58*m.level);
        }
    }
}
