package fw.ll;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraft.sounds.SoundEvents;
import static java.lang.Math.*;
import static fw.ll.Combat.*;
import static fw.ll.Actor.*;
import static fw.ll.Nocturne.*;

final class Hunt {
    static final double RAY=2.12;
    static final double SPREAD=0.178;


    static final float RAM_RATE=1.96f, BREACH_RATE=1.5f;
    // The clips share the impact pose. Retiming the entire lunge at the slower
    // release speed would pull the hand back through the pane and replay the hit.
    // Keep the first exposed sample at 42 (tick 28) and all later samples intact.
    static float afterShatter(float age,int contact){
        final float release=42f/BREACH_RATE;
        float hit=contact*RAM_RATE;
        if(contact<=0||hit>=42||age>=release)return age*BREACH_RATE;
        if(age<=contact)return age*RAM_RATE;
        return hit+(42f-hit)*((age-contact)/(release-contact));
    }
    static float frame(Actor a,float partial){
        int start=a.getEntityData().get(START),elapsed=max(0,a.now()-start);
        if(a.kind==5&&a.clip().equals("breach"))
            return afterShatter(elapsed+partial,a.getEntityData().get(HIT)-start);
        float speed=rate(a);
        return elapsed*speed+partial*speed;
    }

    // Model samples per tick. Clients and server use the same clock, including partial ticks.
    static float rate(Actor a) {
        if(a.kind!=5)return Glasshouse.pace(a);
        return switch(a.clip()) {
            case "awaken" -> 2.85f;
            case "phase","hunt" -> 2.7f;
            case "walk" -> 2.16f;
            case "reflect" -> 1.65f;
            case "delay" -> 2.05f;
            case "stab" -> dash(a)>0?1.38f:1.55f;
            case "turn_L","turn_R" -> 3.35f;
            case "hurt" -> 3.0f;
            case "breach","stagger","death","idle" -> BREACH_RATE;
            case "smash","ram" -> RAM_RATE;
            case "clamp","reverse" -> 1.51f;
            case "duet","sweep" -> 1.76f;
            default -> 2.14f;
        };
    }
    static float dash(Actor a){return a.getEntityData().get(DASH);}
    static void chase(Actor a,ServerPlayer p,double d,boolean sight){
        if(d<=2.1&&sight){
            Glasshouse.halt(a);
            a.getNavigation().stop();a.face(p.position());a.idle("idle");return;
        }
        // Aim a few steps ahead of a running target, but never path into the tree or past the arena.
        Vec3 drift=a.drift;
        Vec3 goal=p.position().add(drift.scale(min(d*.55,5)));
        if(!inside(goal)||drift.length()>.5||!p.level().noCollision(p,p.getBoundingBox().move(goal.subtract(p.position()))))goal=p.position();
        double pace=(d>7?1.38:d>4?1.16:.91)+.06*(a.phase-1);
        if(a.tickCount>=a.nextPath || a.getNavigation().isDone()&&a.tickCount>=a.nextPath-2){
            if(!a.getNavigation().moveTo(goal.x,goal.y,goal.z,pace))
                a.getNavigation().moveTo(p,pace);
            a.nextPath=a.tickCount+4;
        }
        Vec3 vel=a.getDeltaMovement();
        a.face(sight&&d<5||vel.horizontalDistance()<.03?p.position():a.position().add(vel));
        a.idle(vel.horizontalDistance()<.012?"idle":d>4?"hunt":"walk");
    }

    static boolean lunge(Actor a,ServerLevel w,ServerPlayer p){
        // Commit at wind-up. A change of direction after the tell beats this prediction.
        Vec3 aim=p.position().add(a.drift.scale(8));
        Vec3 delta=aim.subtract(a.position()).multiply(1,0,1);
        double travel=min(10.3,delta.length()-2.25);
        if(travel<1.6||abs(p.getY()-a.getY())>.6)return false;
        Vec3 v=delta.normalize();
        for(int i=1;i<=ceil(travel*2);i++){
            Vec3 step=v.scale(min(i*.5,travel));
            AABB b=a.getBoundingBox().move(step);
            if(!inside(a.position().add(step))||!w.noCollision(a,b)
                ||!w.getBlockCollisions(a,b.move(0,-.22,0)).iterator().hasNext())return false;
        }
        a.face(aim);a.begin("stab");a.getEntityData().set(DASH,(float)travel);
        a.sound(SoundEvents.TRIDENT_THROW.value(),.68f);
        a.nextRush=a.tickCount+59;a.closeStrikes=0;a.last="pierce";a.cycle++;
        if(QA)System.out.println("HUNT LUNGE "+travel+" t="+a.now());
        return true;
    }
    static double glide(double f){return ease((f-10)/13);}
    static void glide(Actor a,float f){
        double step=dash(a)*(glide(f)-glide(a.oldFrame));
        if(step>0)a.move(MoverType.SELF,a.heading.scale(step));
        if(past(a,f,10))a.sound(SoundEvents.PLAYER_ATTACK_SWEEP,.7f);
    }

    static Vec3 waveCenter(Actor a,Vec3 v){
        Vec3 root=a.point(ORIGIN),q=tip("smash",36,1,root,v);
        return new Vec3(q.x,root.y+.16,q.z);
    }
    static void wave(Actor a,ServerLevel w,float f){
        boolean echo=a.getEntityData().get(ECHO);
        if(f<Resonance.IMPACT||a.oldFrame>=Resonance.limit(echo))return;
        if(echo&&past(a,f,Resonance.RIM))a.sound(SoundEvents.AMETHYST_BLOCK_CHIME,1.52f);
        Vec3 c=waveCenter(a,a.heading);
        if(!visible(a,a.position().add(0,1.3,0),c))return;
        for(var p:w.players())if(member(p)&&!a.touched.contains(p.getUUID())){
            Vec3 diff=p.position().subtract(c);double r=diff.horizontalDistance();
            if(!Resonance.crosses(echo,a.oldFrame,f,r)||diff.y>.24||diff.y<-.7)continue;
            if(visible(a,c,p.position().add(0,.23,0))&&hit(a,p,echo&&f>Resonance.RETURN?11:13)){
                if(QA)System.out.println("HUNT WAVE "+r+" echo="+echo+" frame="+f);
            }
        }
    }

    // The inclined model sits inside stair-stepped barrier blocks. Walk out only
    // through this mirror's own thickness before testing the world ray.
    static double exitDistance(Actor a, Vec3 m, Vec3 end){
        int index=a.getEntityData().get(MIRROR);
        return index<0?0:thickness(a,index,m,end);
    }
    static double thickness(Actor a,int index,Vec3 m,Vec3 end){
        // A grazing line can enter a second pane voxel after a hairline air gap.
        // Clip from outside, then check the WHOLE skipped stretch for other solids.
        Vec3 axis=end.subtract(m);
        double length=axis.length();
        if(length<.01)return 0;
        Vec3 outer=m.add(axis.scale(min(3.2,length)/length));
        var level=a.level();
        var hit=level.clip(new ClipContext(outer,m,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a));
        if(hit.getType()==HitResult.Type.MISS||!panes.get(index).contains(hit.getBlockPos())
                ||!level.getBlockState(hit.getBlockPos()).is(Blocks.BARRIER))return 0;
        var check=new ClipContext(outer,m,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a){
            @Override public VoxelShape getBlockShape(BlockState state,BlockGetter world,BlockPos pos){
                if(state.is(Blocks.BARRIER)&&panes.get(index).contains(pos))return Shapes.empty();
                return super.getBlockShape(state,world,pos);
            }
        };
        if(level.clip(check).getType()!=HitResult.Type.MISS)return 0;
        return min(length,m.distanceTo(hit.getLocation())+.005);
    }
    // Two facets above the centre of the diamond stay clear of its lower brass rim.
    static Vec3 crown(Actor a,Vec3 m){
        int i=a.getEntityData().get(MIRROR);
        Vec3 raised=m.add(0,.24,0).subtract(across(i).scale(.24*tan(toRadians(12))));
        return inGlass(i,raised)?raised:m;
    }
    static Vec3 shard(Actor a,Vec3 m,Vec3 end,int branch){
        Vec3 delta=end.subtract(m).yRot((float)(branch*SPREAD));
        Vec3 dest=m.add(delta);
        Vec3 start=m.add(delta.normalize().scale(exitDistance(a,m,dest)));
        return a.level().clip(new ClipContext(start,dest,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getLocation();
    }
    static void ray(Actor a,ServerLevel w,Vec3 x,Vec3 y,double prev,double next,float damage){
        double len=x.distanceTo(y);
        if(next<=0||prev>=len||len<.001)return;
        Vec3 m=a.point(BOUNCE);
        double lo=max(0,prev),hi=min(len,next);
        if(x.distanceToSqr(m)<.09)lo=max(lo,exitDistance(a,x,y));
        if(y.distanceToSqr(m)<.001)hi=min(hi,len-exitDistance(a,m,x));
        if(hi<=lo)return;
        Vec3 first=x.lerp(y,lo/len),last=x.lerp(y,hi/len);
        for(var p:w.players())if(member(p)&&p.position().distanceTo(a.point(BOUNCE))>.86)
            cut(a,p,first,last,.34,damage);
    }
}
