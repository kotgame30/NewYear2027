package frostbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import frostbases.EquipmentSeries;
import frostbases.PowerNode;
import frostbases.PowerType;
import frostbases.client.PowerRenderer.Draw;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static frostbases.EquipmentSeries.*;
import static frostbases.PowerType.*;

/** Animated inserts for the pressed air and defence machines. The chunk mesh owns
 * the shell. A frame reads just the public instrument word and the local hatch.
 * Neither target data nor a second client simulation of the shot is required. */
final class IronRenderer {
    private static final Map<PowerNode, Motion> MOTION = new WeakHashMap<>();
    private static final int BRIGHT = LightTexture.FULL_BRIGHT;
    private static final String[] STOCK = {"stock1","stock2","stock3","stock4","stock5","stock6"};
    private static final String[] MIX = {"mix1","mix2","mix3","mix4"};

    static boolean handles(PowerType type) { return type.air() || type.turret(); }

    static void keys(PowerType type, EquipmentSeries series, List<String> keys) {
        if (TurretRenderer.handles(type)) { TurretRenderer.keys(type,keys); return; }
        if (type == DUCT) keys.addAll(List.of("rip","tail"));
        if (type == DAMPER) keys.addAll(List.of("leaf","handle","lever_x","lever_y","bypass"));
        if (type == GRILLE) keys.addAll(List.of("leaf","handle","tape","tip"));
        if (type == BLOWER) keys.addAll(List.of("sign_live","sign_dark","sign_low","sign_off",
                "rotor","louver","lever","knob_top","filter","coupling","bypass","intake","exhaust",
                "mix1","mix2","mix3","mix4","shaft","rpm"));
        if (type==BLOWER && series==DESPICABLE) keys.add("quantity");
        if (type.turret()) {
            keys.addAll(List.of("sign_live","sign_dark","sign_low","sign_off","yaw","head","sight","lock","switch"));
            if (type!=DUMMY) keys.addAll(List.of("flag","nick","scuff"));
        }
        if (type == LANCER || type == RATCHET) {
            keys.addAll(List.of("lid","finger","stock1","stock2","stock3","stock4","spent"));
            if (series == DESPICABLE) keys.add("card");
        }
        if (series==DESPICABLE && type.turret())keys.add("yaw_rod");
            if (type == LANCER) keys.addAll(List.of("carriage","ram","range_tube","range_live"));
            if (type == RATCHET)keys.addAll(List.of("selector","port_star","starboard_star"));
            if (type == SQUALL)keys.add("vane");
        if (type == DUMMY) keys.addAll(List.of("carriage","spring","note","squib","spindle","pennant"));
        if (type == SQUALL || type == RATCHET) {
            keys.addAll(List.of("vent","ears","heat_sink"));
            if (series==DESPICABLE) keys.add("warning");
        }
        if (type == SQUALL) keys.addAll(List.of("rotor","louver","chill"));
        if (type == RATCHET) keys.addAll(List.of("stock5","stock6","left","right","tray"));
    }

    private static double clamp(double t) { return Math.max(0, Math.min(1,t)); }
    private static double ease(double t) {
        double u = clamp(t);
        return u*u*(3-2*u);
    }
    private static void shift(PoseStack pose, double x, double y, double z) {
        pose.translate(x/16,y/16,z/16);
    }
    private static void rotate(PoseStack pose, Axis axis, double x, double y, double z, double degrees) {
        shift(pose,x,y,z);
        pose.mulPose(axis.rotationDegrees((float)degrees));
        shift(pose,-x,-y,-z);
    }

    /** Motion only advances for visible machines. Re-entering view after a pause
     * sets the final position instead of replaying spent rounds or old jokes. */
    private static final class Motion {
        double last = -1, phaseStart, cardStart, yaw, pitch, lid, slot, open, pull;
        double side, heat, speed, wheel, lever, level, popup, cardFrom;
        double release=-1,rest,play;
        int previous;
        void read(PowerNode n, int bits, double t) {
            double elapsed = t-last;
            boolean first = last<0 || elapsed<0 || elapsed>7;
            last=t;
            double smooth = first ? 1 : 1-Math.exp(-.58*elapsed);
            if (n.type().turret()) {
                int phase = bits>>7 & 7;
                if (first) {
                    phaseStart=cardStart=t-100;
                    cardFrom=popup=0;
                }
                else {
                    if ((previous>>7 & 7)!=phase) phaseStart=t;
                    if (((previous^bits)&(1<<30))!=0) {
                        cardStart=t;
                        cardFrom=popup;
                    }
                }
                // Follow the physical server pivot. Never ease past a lock or flash.
                double turn = first || phase==2 || phase==3 ? 1 : 1-Math.exp(-1.6*elapsed);
                yaw += ((bits==0?0:(bits>>>11 & 255)-128)-yaw)*turn;
                pitch += ((bits==0?-12:(bits>>>19 & 127)-64)-pitch)*turn;
                lid += ((bits<0?1:0)-lid)*smooth;
                lever += (((bits&1)==0?1:0)-lever)*smooth;
                slot += ((bits>>>4 & 7)*(n.type()==RATCHET?2:1)-slot)*smooth;
                boolean working=phase>=1 && phase<=4;
                side += ((!working?0:(bits&1024)!=0?1:-1)-side)*smooth;
                heat += ((n.type()!=DUMMY && (bits&(1<<26))!=0?1:0)-heat)*(first?1:1-Math.exp(-.32*elapsed));
                if (n.type()==SQUALL) wheel(working?1:0,first,elapsed);
            } else {
                if (n.type()==GRILLE || n.type()==DAMPER) {
                    boolean up=n.getBlockState().getValue(BlockStateProperties.OPEN);
                    double d=first?1:Math.max(0,elapsed)/6.7;
                    open=up?Math.min(1,open+d):Math.max(0,open-d);
                }
                double direction=(bits&4)==0?0:(bits&(1<<11))!=0?1:-1;
                pull += (direction-pull)*smooth;
                if (n.type()==BLOWER) {
                    boolean mechanical=(bits&(1<<19))!=0;
                    if (mechanical && direction==0) speed=0;
                    // The rear clutch follows the public shaft speed in pairs
                    // of RPM. 90 RPM is 27 degrees per simulation tick.
                    double ratio=mechanical ? ((bits>>>4)&127)/45.0 : 1;
                    double before=speed;
                    wheel(direction*ratio,first,elapsed);
                    // A tiny reverse movement when the unpowered motor
                    // settles. A mechanically connected shaft never slips.
                    if (first || mechanical || direction!=0 || n.series()!=STANDARD) release=-1;
                    else if (release>=0) {
                        double age=t-release;
                        wheel=rest-play*(1.07*ease(age/12)-.07*ease((age-12)/5));
                        if (age>=17)release=-1;
                    } else if (Math.abs(before)>=.035 && Math.abs(speed)<.035) {
                        release=t;
                        rest=wheel;
                        play=Math.copySign(8+9*Math.abs(Math.sin(Math.toRadians(wheel-10))),before);
                        speed=0;
                    }
                    lever+=(((bits&1)!=0?1:0)-lever)*smooth;
                    level+=(((bits>>>29)&7)/7.-level)*smooth;
                }
            }
            previous=bits;
        }
        void wheel(double target,boolean first,double elapsed) {
            double rate=target==0?.23:.12;
            speed+=(target-speed)*(first?1:1-Math.exp(-elapsed*rate));
            if (Math.abs(speed)<.001) speed=0;
            if (!first) wheel=(wheel+elapsed*speed*27)%360;
        }
    }

    static void draw(Draw r, double t) {
        PowerNode n = r.n();
        if (TurretRenderer.handles(n.type())) { TurretRenderer.draw(r,t); return; }
        int bits = n.dial();
        if (n.type()==DUCT) {
            int side=(bits>>>20)&7;
            if (side>0 && side<=6) seam(r,bits,t,Direction.from3DDataValue(side-1));
            return;
        }
        Motion m = MOTION.computeIfAbsent(n,k->new Motion());
        m.read(n,bits,t);
        if (n.type()==GRILLE || n.type()==DAMPER) hatch(r,m,t);
        else if (n.type()==BLOWER) blower(r,m,bits);
        else turret(r,m,t,bits);
    }

    private static void lamp(Draw r, int bits, boolean warning) {
        boolean powered = (bits&2)!=0;
        String key = (bits&1)==0?"sign_off":!powered?"sign_dark":warning?"sign_low":"sign_live";
        r.model(key,powered && (bits&1)!=0 ? BRIGHT:r.light());
    }

    private static void turret(Draw r, Motion m, double t, int bits) {
        var pose = r.pose();
        int phase=bits>>>7&7, trace=bits>>>27&7;
        PowerType type=r.n().type();
        boolean crew = r.n().series()==DESPICABLE, locked=phase==2 || phase==3 || type==DUMMY && phase==6;
        boolean active = (bits&3)==3;
        double age=t-m.phaseStart;
        double kick=phase==3?ease(age/.72)*(1-ease((age-.85)/3.12)):0;
        if(type==DUMMY && phase==6 && (bits&1024)!=0)
            kick=.88-.28*ease((age-4)/2.8);
        else if(type==DUMMY && phase==6 && age>=6)
            kick=.6*(1-ease((age-6)/3));
        lamp(r,bits,(bits&8)!=0 || locked || m.heat>.3);
        pose.pushPose();
        shift(pose,0,-1.43*m.lever,0);
        r.model("switch");
        pose.popPose();
        if (type!=DUMMY) {
            if (trace==1) r.model("nick");
            if (trace==2) r.model("scuff");
            if (trace==3 && type!=SQUALL) r.model("spent");
        }
        if (type!=DUMMY && (trace==4 || trace==5)) {
            pose.pushPose();
            rotate(pose,Axis.ZP,2.88,5.86,15,trace==4?29:-25);
            r.model("flag");
            pose.popPose();
        }
        if (type==DUMMY) spring(r,m,phase,age);
        if (type==LANCER || type==RATCHET) magazine(r,m,t,bits,type==RATCHET?6:4,crew,kick);
        pose.pushPose();
        rotate(pose,Axis.YP,8,10,8,-m.yaw);
        r.model("yaw");
        if (crew)WorkshopTheatre.aim(r,t,m.pitch,kick,m.popup);
        rotate(pose,Axis.XP,8,10,8,m.pitch);
        r.model("head");
        r.model(locked?"lock":"sight",active?BRIGHT:r.light());
        if (type==LANCER) {
            pose.pushPose();
            shift(pose,0,0,(locked?-.74:phase==1?-.53*ease(age/6):0)+kick*.81);
            r.model("range_tube");
            if(active && locked && kick<.3)r.model("range_live",BRIGHT);
            pose.popPose();
        }
        if (type==LANCER || type==DUMMY) {
            pose.pushPose();
            shift(pose,0,0,kick*1.14);
            r.model("carriage");
            if(type==DUMMY && (phase==6 || phase==7)) blank(r,bits,phase,age);
            pose.popPose();
            if (type==LANCER) {
                double stroke = phase==1?ease(age/9):locked?1-kick:phase==5?.66*Math.sin(Math.PI*clamp(age/9)):0;
                shift(pose,0,crew?.33*kick:0,-1.43*stroke);
                r.model("ram");
            }
        } else {
            if (type==RATCHET) twins(r,m,kick,(bits&1024)!=0,phase==3 && age>=0 && age<1.6);
            else {
                pose.pushPose();
                rotate(pose,Axis.XP,8,14.42,2.73,58*m.speed);
                r.model("vane");
                pose.popPose();
                fan(r,m,10);
            }
            cooling(r,m,type==RATCHET?12.75:11.42,crew,t);
        }
        pose.popPose();
    }

    private static void blank(Draw r,int bits,int phase,double age) {
        var pose=r.pose();
        if((bits&1024)!=0){
            pose.pushPose();
            rotate(pose,Axis.ZP,8,10,0,Math.min(72,age*9));
            r.model("squib",BRIGHT);
            pose.popPose();
        }
        double stem=phase==6?ease((age-5)/2.8):1-ease((age-2)/4);
        double cloth=phase==6?ease((age-7)/3):1-ease(age/3);
        if(stem<=0)return;
        pose.pushPose();
        shift(pose,0,0,(1-stem)*3.31);
        r.model("spindle");
        if(cloth>.02){
            double flap=phase==6?Math.sin((age-7)*1.17)*Math.exp(-Math.max(0,age-7)*.19):0;
            rotate(pose,Axis.ZP,8,10,-3,6*flap);
            rotate(pose,Axis.YP,8,10,-3,-9-11*flap);
            shift(pose,8,10,0);
            pose.scale((float)cloth,(float)Math.sqrt(cloth),1);
            shift(pose,-8,-10,0);
            r.model("pennant");
        }
        pose.popPose();
    }

    private static void spring(Draw r, Motion m, int phase, double age) {
        var pose=r.pose();
        double tension=clamp(m.yaw/20);
        double flick=(phase==6 || phase==7)?Math.sin(age*1.33)*Math.exp(-age*.25):0;
        pose.pushPose();
        shift(pose,6.14,0,0);
        pose.scale((float)(1+.62*tension),1,1);
        shift(pose,-6.14,0,0);
        r.model("spring");
        pose.popPose();
        pose.pushPose();
        rotate(pose,Axis.ZP,11.64,6.99,15.46,12*tension+flick*22);
        r.model("note");
        pose.popPose();
    }

    private static void twins(Draw r, Motion m, double kick, boolean second,boolean flash) {
        var pose=r.pose();
        r.model(second?"left":"right");
        pose.pushPose();
        rotate(pose,Axis.ZP,8,14.4,6.8,-m.side*(23+11*kick));
        r.model("selector");
        pose.popPose();
        if (flash)r.model(second?"starboard_star":"port_star",BRIGHT);
        pose.pushPose();
        shift(pose,0,0,1.19*kick);
        r.model(second?"right":"left");
        pose.popPose();
        pose.pushPose();
        rotate(pose,Axis.ZP,8,7.84,4,-m.side*(7+5*kick));
        shift(pose,m.side*.41,.18*kick,0);
        r.model("tray");
        pose.popPose();
    }

    private static void cooling(Draw r, Motion m, double z, boolean crew, double t) {
        var pose=r.pose();
        pose.pushPose();
        double edge=r.n().type()==RATCHET?10:7;
        rotate(pose,Axis.XP,2.93,13.48,edge,-67*m.heat);
        r.model("ears");
        pose.popPose();
        if(m.heat>.42)r.model("heat_sink",BRIGHT);
        pose.pushPose();
        rotate(pose,Axis.XP,8,11.57,z,-71*m.heat);
        r.model("vent");
        pose.popPose();
        if (crew && m.heat>.06) {
            pose.pushPose();
            rotate(pose,Axis.XP,8,11.57,z,86*(1-m.heat)+3*Math.sin(t*.8));
            r.model("warning");
            pose.popPose();
        }
    }

    private static void fan(Draw r, Motion m, int y) {
        var pose=r.pose();
        pose.pushPose();
        rotate(pose,Axis.ZP,8,y,0,m.wheel);
        r.model("rotor");
        pose.popPose();
        int edge=y==10?1:3;
        for (int i=-edge;i<=edge;i+=2) {
            pose.pushPose();
            shift(pose,0,i*(edge==1?2.41:1.27),0);
            rotate(pose,Axis.XP,8,y,edge==1?1.19:.81,(edge==1?m.speed:m.pull)*69);
            r.model("louver");
            if (edge==1 && i==1 && (m.heat>.35 || (m.previous>>>27&7)==3)) r.model("chill");
            pose.popPose();
        }
    }

    private static void blower(Draw r, Motion m, int bits) {
        var pose=r.pose();
        int kind=bits>>>14&7;
        boolean injecting=(bits&(1<<17))!=0;
        lamp(r,bits,(bits&8)!=0);
        fan(r,m,8);
        if ((bits&(1<<12))!=0) r.model("bypass");
        if ((bits&(1<<13))!=0) r.model("filter");
        if ((bits&(1<<19))!=0) {
            r.model("coupling");
            pose.pushPose();
            rotate(pose,Axis.ZP,8,8,8,m.wheel);
            r.model("shaft");
            pose.popPose();
        }
        boolean pair=r.n().series()==DESPICABLE;
        pose.pushPose();
        rotate(pose,Axis.ZP,pair?12.6:11.27,pair?12.68:13.51,0,
                -78+156*clamp(Math.abs(m.speed)*90/256));
        r.model("rpm");
        pose.popPose();
        if (pair) {
            pose.pushPose();
            rotate(pose,Axis.ZP,3.4,12.68,0,-78+156*m.level);
            r.model("quantity");
            pose.popPose();
        }
        if ((bits&4)!=0) r.model((bits&(1<<11))!=0?"intake":"exhaust",BRIGHT);
        if (kind>=1 && kind<=4 && m.level>.001) {
            pose.pushPose();
            shift(pose,0,4.09,0);
            pose.scale(1,(float)m.level,1);
            shift(pose,0,-4.09,0);
            r.model(MIX[kind-1],injecting?BRIGHT:r.light());
            pose.popPose();
        }
        double lag=Math.sin(Math.PI*m.lever);
        double play=switch (r.n().series()) {
            case STANDARD -> 0;
            case DESPICABLE -> 18*lag*(1-m.lever);
            case PHINEAS -> -23*lag*Math.sin(6*m.lever);
        };
        double angle=52-87*m.lever-19*m.pull+play;
        pose.pushPose();
        rotate(pose,Axis.XP,8,8,8,angle);
        r.model("lever");
        pose.popPose();
        pose.pushPose();
        rotate(pose,Axis.YP,8,8,8,-angle);
        r.model("knob_top");
        pose.popPose();
    }

    private static void magazine(Draw r, Motion m, double t, int bits, int capacity, boolean crew, double kick) {
        var pose=r.pose();
        // A Ratchet charge drives a pair. The two shoes share a single debit.
        int count=Math.min(capacity,(bits>>>4&7)*(capacity==6?2:1));
        if (bits<0) count=Math.min(count,(int)Math.round(m.slot));
        if (count>0) r.model(STOCK[count-1]);
        pose.pushPose();
        // The cover runs down in two guide rails, clear of the centre plug
        // and of the cable occupying the neighbouring block behind the gun.
        shift(pose,0,-2.31*m.lid,0);
        r.model("lid");
        pose.popPose();
        double age=t-m.cardStart;
        boolean empty=(bits&(1<<30))!=0;
        double catchOnce=crew && empty ? ease((age-14)/4)-ease((age-22)/6) : 0;
        pose.pushPose();
        shift(pose,0,(crew?.43:.19)*kick+.31*catchOnce,
                Math.max(0,Math.min(capacity-1,m.slot-1))*8.54/capacity+2.84*catchOnce);
        r.model("finger");
        pose.popPose();
        if (!crew) return;
        // A rigid card slides out of the side slot. The pawl catches it only
        // once. Immediate reloading closes it from its actual position.
        m.popup=empty ? m.cardFrom+(1-m.cardFrom)*ease((age-3)/14)
                -.32*(ease((age-18)/3)-ease((age-21)/5)) : m.cardFrom*(1-ease(age/5));
        if (m.popup>.01) {
            pose.pushPose();
            shift(pose,0,-3.65*(1-m.popup),0);
            rotate(pose,Axis.XP,14.7,5.65,8.64,-9*catchOnce);
            r.model("card");
            pose.popPose();
        }
    }

    private static void seam(Draw r, int bits, double t, Direction side) {
        boolean torn=(bits&(1<<18))!=0;
        var pose=r.pose();
        pose.pushPose();
        if (side.getAxis().isVertical()) rotate(pose,Axis.XP,8,8,8,side==Direction.UP?90:-90);
        else rotate(pose,Axis.YP,8,8,8,180-side.toYRot());
        if (torn) r.model("rip");
        else shift(pose,0,6.93,0);
        if ((bits&4)!=0) {
            rotate(pose,Axis.XP,8,8.2,.09,55+19*Math.sin(t*1.3));
            r.model("tail");
        }
        pose.popPose();
    }

    private static void hatch(Draw r, Motion m, double t) {
        var pose=r.pose();
        double lift=ease(m.open);
        pose.pushPose();
        rotate(pose,Axis.XP,8,14.68,.78,-90*lift);
        r.model("leaf");
        pose.popPose();
        pose.pushPose();
        rotate(pose,Axis.XP,8,14.2,1,-29*lift-22*Math.sin(Math.PI*m.open));
        r.model("handle");
        pose.popPose();
        if (r.n().type()==DAMPER) {
            double lag=Math.sin(Math.PI*m.open);
            double design=switch (r.n().series()) {
                case STANDARD -> 0;
                case DESPICABLE -> -14*lag;
                case PHINEAS -> 24*lag*Math.sin(5.3*m.open);
            };
            double angle=58-116*lift+design;
            pose.pushPose();
            rotate(pose,Axis.XP,8,8,8,angle);
            r.model("lever_x");
            pose.popPose();
            pose.pushPose();
            rotate(pose,Axis.YP,8,8,8,-angle);
            r.model("lever_y");
            pose.popPose();
            if ((r.n().dial()&(1<<12))!=0) r.model("bypass");
            return;
        }
        // Connected strips, second one lags. Positive local X swings the free edge
        // out of the sleeve (supply), negative into it (extraction).
        double phase=t*.93+(r.n().getBlockPos().asLong()&31);
        pose.pushPose();
        rotate(pose,Axis.XP,2.9,12.57,.72,m.pull*(66+6*Math.sin(phase)));
        r.model("tape");
        rotate(pose,Axis.XP,2.9,9.76,.72,m.pull*(9+14*Math.sin(phase-1.24)));
        r.model("tip");
        pose.popPose();
    }

    private IronRenderer() {}
}
