package frostbases.client;

import frostbases.EquipmentSeries;
import frostbases.PowerNode;
import frostbases.client.CrewRenderer.Pose;
import frostbases.client.CrewRenderer.Role;
import frostbases.client.WorkshopTheatre.Stage;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static frostbases.EquipmentSeries.DESPICABLE;
import static frostbases.client.WorkshopTheatre.pulse;

/** A worker on each moving fork. A reaction to a hit requires both the
 * actual local impact sound and a matching visible burst, never an entity
 * lookup or a packet reporting the result of a shot. */
final class TurretCrew {
    private static final Map<PowerNode,Operator> SEATS=new WeakHashMap<>();
    private static final String STRIKE=DESPICABLE.soundPath(EquipmentSeries.Signal.IMPACT);

    static void charged(PowerNode n) {
        if (inSight(n)) ActionVoices.act(n.getBlockPos(),"charged");
    }

    static void fireWatch(PowerNode n,Stage s,boolean live,double pitch,double stroke,double shot,double heat) {
        var eye=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (!n.getBlockPos().closerToCenterThan(eye,14))return;
        int seed=n.getBlockPos().hashCode()*0x45d9f3b;
        var w=new Pose(s,Role.RESCUE,seed,live);
        w.hideTool=true;
        if(live){
            double h=pulse(shot,0,.61,3,7);
            double shield=Math.max(h,heat);
            w.nod+=pitch*.25+8*shield-7*stroke;
            w.armsL=42+36*stroke-17*h;
            w.armsR=41+41*stroke+73*shield;
            w.lean=10*shield-5*stroke;
            w.gaze=shield>.2?18:stroke>.05?4:w.gaze;
            w.shut|=h>.5;
            w.panic=shield>.66;
            w.smile=heat>.15 && !w.panic;
        }
        w.at(14.03,11.8,8.06,.544);
    }

    static void breaker(PowerNode n,Stage s,boolean live,boolean lock,double sinceLock,
                        double shot,int scale,double pitch) {
        var eye=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (!n.getBlockPos().closerToCenterThan(eye,14)) return;
        int seed=n.getBlockPos().hashCode()*0x45d9f3b;
        var w=new Pose(s,Role.ARC,(seed&~3)|1,live);
        w.hideTool=true;
        if (live) {
            double throwLever=lock?pulse(sinceLock,0,1.8,4,6):0;
            double brace=pulse(shot,0,.7,1.6,6.6);
            double check=pulse(shot,5,9,13,22);
            // His right hand closes the breaker, then the other glove comes
            // up to his lens. After recoil he leans over the empty bank.
            w.ready=scale==7 || brace>.24;
            w.sightX=.93*throwLever-.62*check;
            w.sightY=-.91*check+.65*brace;
            w.armsR=54+scale*4-44*throwLever+42*brace;
            w.armsL=58+19*throwLever+87*brace-24*check;
            w.nod+=pitch*.29-19*throwLever+11*brace-21*check;
            w.gaze=scale>0?12:w.gaze+34*check;
            w.lean=10*brace-5*throwLever-8*check;
            w.shut|=brace>.48;
            w.panic=brace>.21;
            w.smile=lock && scale==7;
            w.frown=check>.4;
        }
        w.at(13.79,11.48,7.96,.545);
    }

    private static final class Operator {
        double last=-1, shot=-100, heat=-100, hit=-100;
        int before,aim;
    }

    static void belt(PowerNode n,Pose w,double t,int bits) {
        Operator op=SEATS.computeIfAbsent(n,k->new Operator());
        boolean cool=(bits&1<<26)!=0, second=(bits&1024)!=0;
        int phase=bits>>>7&7;
        if (op.last<0 || t<op.last || t-op.last>7 || (bits&3)!=3) {
            op.shot=op.hit=op.heat=t-100;
        } else {
            if (phase==3 && (op.before>>>7&7)!=3) {
                op.shot=t;
                op.aim=bits;
            }
            if (cool && (op.before&1<<26)==0) op.heat=t;
            if (t-op.shot<8 && op.hit<op.shot && match(n,op.aim,t-op.shot)) {
                op.hit=t;
                // Visual only. Never count hits aloud or confirm a concealed target.
            }
        }
        op.last=t;
        op.before=bits;
        if ((bits&3)!=3) return;
        double feed=pulse(t-op.shot,0,.89,2.1,4.28);
        double duck=pulse(t-op.heat,3,6,10,14);
        double wipe=pulse(t-op.heat,13,18,26,34);
        double fist=pulse(t-op.hit,0,2.3,6,9.3);
        // Trace the engaged side of the tray with one glove. The unoccupied
        // hand can punch the air only after a locally witnessed hit.
        if (second) w.armsL+=32*feed;
        else w.armsR+=32*feed;
        w.gaze+=(second?-1:1)*feed*14+25*wipe-14*fist;
        w.sightX+=(second?1:-1)*.86*feed;
        w.sightY+=.72*fist-.81*feed;
        w.lean+=11*duck+5*fist-7*wipe;
        w.nod+=7*fist-23*duck-9*wipe;
        w.jump+=.19*fist;
        w.armsL=Math.min(154,w.armsL+89*fist+41*duck);
        w.armsR=Math.min(154,w.armsR+78*wipe+35*duck);
        w.shut|=duck>.51 || wipe>.69;
        w.panic|=duck>.23;
        if (fist>.21) { w.smile=true;w.panic=false;w.frown=false; }
        else w.frown|=wipe>.24;
    }

    // PlaySoundEvent precedes sound resolution. Pitch is read on the next
    // rendered pose, only after the sound manager has resolved its variant.
    private record Impact(SoundInstance sound,Vec3 at,long tick) {}
    private static final Map<ClientLevel,Impact> STRIKES=new WeakHashMap<>();

    static void impact(SoundInstance sound) {
        if (!STRIKE.equals(sound.getLocation().getPath())) return;
        var mc=Minecraft.getInstance();
        if (!mc.isSameThread() || mc.level==null || mc.player==null) return;
        Vec3 at=new Vec3(sound.getX(),sound.getY(),sound.getZ());
        if (visible(mc,at,null)) STRIKES.put(mc.level,new Impact(sound,at,mc.level.getGameTime()));
    }

    private static boolean match(PowerNode n,int bits,double age) {
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.level!=n.getLevel()) return false;
        Impact mark=STRIKES.get(mc.level);
        if (mark==null) return false;
        long elapsed=mc.level.getGameTime()-mark.tick;
        if (elapsed<0 || elapsed>2 || mark.sound.getSound()==null ||
                Math.abs(mark.sound.getPitch()-1.12f)>.005f) {
            STRIKES.remove(mc.level);
            return false;
        }
        // Recreate only the public, rounded firing axis of the active barrel.
        // Tolerance covers the eighth-block sound packet and half-degree dial.
        var f=Vec3.atLowerCornerOf(n.front().getNormal());
        double h=Math.toRadians((bits>>>11&255)-128), v=Math.toRadians((bits>>>19&127)-64);
        Vec3 axis=f.scale(Math.cos(h)*Math.cos(v))
            .add(new Vec3(-f.z,0,f.x).scale(Math.sin(h)*Math.cos(v))).add(0,Math.sin(v),0);
        Vec3 start=Vec3.atBottomCenterOf(n.getBlockPos()).add(0,10/16.,0).add(axis.scale(7/16.))
            .add(new Vec3(-axis.z,0,axis.x).normalize().scale(((bits&1024)!=0?2.5:-2.5)/16));
        Vec3 path=mark.at.subtract(start);
        double d=path.dot(axis);
        if (d<0 || d>6.8 || Math.abs(d/1.13-(age-elapsed))>2.65 ||
                path.subtract(axis.scale(d)).lengthSqr()>.28*.28) return false;
        if (!inSight(n) || !visible(mc,mark.at,null)) return false;
        STRIKES.remove(mc.level);
        return true;
    }

    private static boolean inSight(PowerNode n) {
        var mc=Minecraft.getInstance();
        var pos=n.getBlockPos();
        return mc.level==n.getLevel() && visible(mc,pos.getCenter().add(0,.29,0),pos);
    }

    private static boolean visible(Minecraft mc,Vec3 at,BlockPos source) {
        if (mc.level==null || mc.player==null || mc.player.isScoping()) return false;
        var camera=mc.gameRenderer.getMainCamera();
        var eye=camera.getPosition();
        Vec3 ray=at.subtract(eye);
        if (ray.lengthSqr()>(source==null?14*14:9*9)) return false;
        var look=camera.getLookVector();
        var up=camera.getUpVector();
        var left=camera.getLeftVector();
        double forward=look.dot((float)ray.x,(float)ray.y,(float)ray.z);
        double height=forward*Math.tan(Math.toRadians(mc.options.fov().get()*.5));
        double width=height*mc.getWindow().getWidth()/Math.max(1,mc.getWindow().getHeight());
        if (forward<=0 || Math.abs(up.dot((float)ray.x,(float)ray.y,(float)ray.z))>height ||
                Math.abs(left.dot((float)ray.x,(float)ray.y,(float)ray.z))>width) return false;
        var stop=mc.level.clip(new ClipContext(eye,at,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,mc.player));
        return stop.getType()==HitResult.Type.MISS || source!=null && source.equals(stop.getBlockPos());
    }

    private TurretCrew() {}
}
