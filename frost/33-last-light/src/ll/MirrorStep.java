package fw.ll;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static fw.ll.Nocturne.*;
import static java.lang.Math.*;

/** Break a chain of point-blank attacks by running to a usable reflection.
 * No extra damage on the run. The ordinary wind-up, interrupt and ray rules
 * apply at the new location. Players can cut the route or move behind cover. */
final class MirrorStep {
    private final int duration;
    private final Vec3 start,change,bend;
    private final String attack;
    private int tick;

    MirrorStep(Vec3 start,Vec3 direction,int hand,String attack,int duration){
        this.duration=duration;
        this.start=start;
        this.change=direction.scale(duration*6.25/16);
        this.bend=new Vec3(direction.z,0,-direction.x).scale(hand*1.10);
        this.attack=attack;
    }
    Vec3 point(int step){
        double t=Math.clamp(step/(double)duration,0,1);
        // Keep some speed at each end. The shoulders turn with the tangent.
        double u=.52*t+.48*t*t*(3-2*t);
        return start.add(change.scale(u)).add(bend.scale(4*u*(1-u)));
    }
    private static boolean clear(Actor a,ServerLevel w,ServerPlayer p,Vec3 from,Vec3 to){
        AABB box=a.getBoundingBox().move(from.subtract(a.position())).expandTowards(to.subtract(from));
        if(!inside(to)||box.intersects(p.getBoundingBox())||!w.noCollision(a,box))return false;
        AABB foot=new AABB(to.x-.23,to.y-.25,to.z-.23,to.x+.23,to.y+.01,to.z+.23);
        return w.getBlockCollisions(a,foot).iterator().hasNext();
    }
    static boolean start(Actor a,ServerLevel w,ServerPlayer p){
        Vec3 out=a.position().subtract(p.position()).multiply(1,0,1).normalize();
        if(out.lengthSqr()<.9)return false;
        String ray=a.phase>=2?"delay":"reflect";
        int dir=(a.cycle&1)==0?1:-1;
        MirrorStep sidestep=null;
        // A wider route reaches the inner part of the ring when pinned at a wall.
        // Prefer reaching a different sight line to shooting the last pane again from melee.
        // If a wall rules out a long stride, shorten it. Check the entire swept body even
        // on the fallback. The speed profile is the same at each length.
        for(int steps:new int[]{30,24,17})for(int angle:new int[]{32,-32,58,-58,18,-18,82,-82,111,-111}){
            if(steps>24&&abs(angle)>82)continue;
            int hand=angle*dir<0?-1:1;
            var arc=new MirrorStep(a.position(),out.yRot((float)toRadians(angle*dir)), -hand,ray,steps);
            Vec3 end=arc.point(steps);
            if(!inside(end)||end.distanceToSqr(p.position())<5*5)continue;
            boolean shot=Combat.aimFrom(a,w,p,ray,end,false);
            if(!shot&&(sidestep!=null||Math.abs(angle)!=32||!Combat.visible(a,end.add(0,2.1,0),p.getEyePosition())))continue;
            boolean valid=true;
            for(int j=1;j<=steps;j++)if(!clear(a,w,p,arc.point(j-1),arc.point(j))){
                valid=false;break;
            }
            if(!valid)continue;
            if(shot)return arc.launch(a,w,p,true);
            sidestep=arc;
        }
        // If a player hugs an opaque frame, change the angle for a normal lunge.
        // Never allow a fallback ray through cover, or retreat with no glass left.
        if(sidestep!=null)for(int j=0;j<3;j++)
            if(get(w,"llglass","silver"+j)==0)return sidestep.launch(a,w,p,false);
        return false;
    }
    private boolean launch(Actor a,ServerLevel w,ServerPlayer p,boolean shot){
        a.closeStrikes=0;
        a.nextArc=a.tickCount+126;
        a.pathToGlass=this;
        a.sound(shot?SoundEvents.AMETHYST_BLOCK_CHIME:SoundEvents.GLASS_HIT,1.34f);
        Chimes.cue(w,a.position(),"edge",.56f,.81f);
        if(QA)System.out.println("HUNT ARC "+a.position()+" to "+point(duration)+" line="+shot);
        return advance(a,w,p);
    }
    boolean advance(Actor a,ServerLevel w,ServerPlayer p){
        if(tick<duration){
            Vec3 to=point(++tick);
            if(to.distanceToSqr(a.position())>.55*.55||!clear(a,w,p,a.position(),to))return false;
            Glasshouse.halt(a);
            a.face(to);a.idle("hunt");
            a.move(MoverType.SELF,to.subtract(a.position()));
            return true;
        }
        // Re-evaluate the reflection at the actual endpoint. Never reuse
        // a projected path when a player or the mirror state has changed.
        a.getEntityData().set(Actor.MIRROR,-1);
        if(!Combat.aim(a,w,p,attack))return false;
        a.restUntil=a.tickCount+(a.phase==1?70:55);
        a.cycle++;a.last=attack;a.begin(attack);
        a.sound(SoundEvents.AMETHYST_BLOCK_CHIME,attack.equals("delay")?.57f:1.10f);
        return true;
    }
}
