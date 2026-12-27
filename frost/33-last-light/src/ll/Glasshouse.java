package fw.ll;

import net.minecraft.server.level.*;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.*;
import net.minecraft.sounds.SoundEvents;
import static java.lang.Math.*;
import static fw.ll.Combat.*;

final class Glasshouse {
    static final double[] SPEED={.267,.211,.342,.26,.218};
    static final int[] REST={8,10,9,8,14};
    static final double LENS_X=1.94,LENS_Z=2.44,LENS_MID=2.42;
    static final int PRISM_LOCK=17;
    static final double CELL=LENS_X/5;
    // The keeper leaves two whole, dark columns of the rose as a refuge. The safe
    // side reverses with each cast. Use precisely the same boundaries on the floor.
    static boolean slit(boolean right,double x){
        double u=right?x:-x;
        return u>=CELL&&u<=3*CELL;
    }
    static boolean lit(boolean split,boolean right,double x,double z){
        double u=x/LENS_X,v=(z-LENS_MID)/LENS_Z;
        return u*u+v*v<=1&&(!split||!slit(right,x));
    }
    static float pace(Actor a){
        String k=a.clip();
        // Keep the decision pose and the miss on the same playback clock.
        return switch(k){
            case "death","idle","hide","perch","hover","stagger","sever" -> 1.5f;
            case "hurt" -> 2.25f;
            case "listen","sense","scan" -> 1.8f;
            case "wake","feint","turn_L","turn_R" -> 2.7f;
            case "bite" -> 1.5f;
            case "miss" -> switch(a.kind){case 0->1.5f;case 1->2.0625f;case 2->1.9f;default->1.65f;};
            case "snare" -> 2.0625f;
            case "brace" -> 3.05f;
            case "slam" -> 1.68f;
            case "fly" -> 2.55f;
            case "takeoff","accelerate","brake" -> 2.88f;
            case "bank_L","bank_R","land" -> 2.5f;
            case "dive" -> 1.9f;
            case "strike" -> 1.65f;
            case "slip","mend","return" -> 2.54f;
            case "strafe_L","strafe_R" -> 2.65f;
            case "charge" -> 2.12f;
            case "flash" -> 2f;
            case "recover" -> 2.28f;
            case "run","rush" -> a.kind==1?2.38f:2.72f;
            default -> 2f;
        };
    }

    // On flat, open floor, close the last gap precisely. Route around obstacles via Minecraft.
    static boolean clear(Actor a,Vec3 step){
        var level=a.level();
        if(!level.noCollision(a,a.getBoundingBox().expandTowards(step)))return false;
        Vec3 dest=a.position().add(step);
        AABB foot=new AABB(dest.x-.15,dest.y-.26,dest.z-.15,dest.x+.15,dest.y+.01,dest.z+.15);
        return level.getBlockCollisions(a,foot).iterator().hasNext();
    }
    static void halt(Actor a){
        a.getNavigation().stop();
        a.setDeltaMovement(a.getDeltaMovement().multiply(0,1,0));
    }
    static void pursue(Actor a,ServerPlayer p, double d,boolean sight,double stop,String gait){
        Vec3 lead=p.position().add(a.drift.scale(min(3,max(0,d-2))));
        Vec3 dir=lead.subtract(a.position()).multiply(1,0,1).normalize();
        double pace=SPEED[a.kind]*(d<3?.82:1);
        double step=min(pace,max(.03,d-stop+.04));
        if(sight && a.onGround() && abs(a.getY()-p.getY())<.35 && clear(a,dir.scale(step))
            && (d<2.35||clear(a,dir.scale(min(d-.85,1.42))))){
            halt(a);a.face(lead);a.idle(gait);
            a.move(MoverType.SELF,dir.scale(step));
            a.nextPath=a.tickCount;return;
        }
        a.pursue(p.position(),gait,a.kind==1?1.12:a.kind==0?1.45:1.26);
    }
    // Reserve only actions against this guest. A second hunter moves across
    // the flank during a bright flash or a root pull instead of piling onto it.
    static boolean queue(Actor a,ServerLevel w,ServerPlayer p,int delay,boolean root){
        long now=w.getGameTime(),impact=now+delay;
        for(var b:w.getEntitiesOfClass(Actor.class,p.getBoundingBox().inflate(9),
             b->b!=a&&b.kind!=5&&b.isAlive()&&p.getUUID().equals(b.plannedGuest))){
            int space=CastSpacing.gap(a.kind,b.kind);
            // Do not lay a second rose over the first while it is still fading.
            if(a.kind==4&&b.kind==4)space=38;
            if(Math.abs(b.contactAt-impact)<space || Math.abs(b.followAt-impact)<space
                    || root && Math.abs(b.contactAt-impact-28)<space){
                a.sidestepUntil=a.tickCount+5;
                return false;
            }
        }
        a.plannedGuest=p.getUUID();
        a.contactAt=impact;
        a.followAt=root?impact+28:-1000;
        return true;
    }

    static void sidestep(Actor a,ServerPlayer p){
        halt(a);a.face(p.position());
        Vec3 step=new Vec3(a.heading.z,0,-a.heading.x).scale((a.getId()%2==0?1:-1)*.085);
        boolean air=a.kind==2&&a.flying;
        if(air?a.level().noCollision(a,a.getBoundingBox().expandTowards(step)):a.onGround()&&clear(a,step)){
            a.move(MoverType.SELF,step);
            a.idle(air?"hover":a.kind==3?"crawl":"walk");
        }else a.idle(a.rest());
    }
    static void dive(Actor a,ServerPlayer p){
        Vec3 end=p.position(),lead=a.drift.scale(9);
        if(lead.length()>2.55)lead=lead.normalize().scale(2.55);
        Vec3 guess=end.add(lead);
        if(visible(a,a.getEyePosition(),guess.add(0,.35,0)) &&
            a.level().getBlockCollisions(a,new AABB(guess.x-.15,guess.y-.3,guess.z-.15,guess.x+.15,guess.y,guess.z+.15)).iterator().hasNext())end=guess;
        a.face(end);a.goal=end;a.begin("dive");
        a.sound(SoundEvents.AMETHYST_BLOCK_CHIME,1.65f);
    }
    static void bird(Actor a, ServerLevel w, ServerPlayer p,double d,boolean sight){
        if(!a.flying){
            if(w.noCollision(a,a.getBoundingBox().expandTowards(0,2.52,0))){
                halt(a);a.face(p.position());a.setNoGravity(true);a.begin("takeoff");
            }else a.pursue(p.position(),"perch",1.14);
            return;
        }
        a.face(p.position());a.setDeltaMovement(Vec3.ZERO);
        if(!sight||abs(a.getY()-p.getY()-2)>1.7){a.begin("land");return;}
        if(d<=6.5&&a.tickCount>=a.ready){
            if(!queue(a,w,p,d<3.7?19:28,false)){sidestep(a,p);return;}
            if(d<3.7)dive(a,p);else a.begin("brake");
            return;
        }
        a.idle(d>2?"fly":"hover");
        if(d>2){
            Vec3 step=a.heading.scale(SPEED[2]);
            if(!w.noCollision(a,a.getBoundingBox().expandTowards(step))){a.begin("land");return;}
            a.move(MoverType.SELF,step);
        }
    }

    static void decide(Actor a,ServerLevel w,ServerPlayer p,double d,boolean sight){
        int i=a.kind;
        if(a.tickCount<a.sidestepUntil&&sight){sidestep(a,p);return;}
        if(i==2){bird(a,w,p,d,sight);return;}
        if(i==0&&a.clip().equals("hide")){a.face(p.position());a.cycle++;a.begin("wake");return;}
        if((i==3||i==4)&&d<3.2&&a.tickCount>=a.turnReady){
            double angle=net.minecraft.util.Mth.wrapDegrees(toDegrees(atan2(a.getX()-p.getX(),p.getZ()-a.getZ()))-a.angle());
            if(abs(angle)>120){a.begin(angle>0?"turn_L":"turn_R");a.turnReady=a.tickCount+40;return;}
        }
        boolean ready=a.tickCount>=a.ready;
        double range=switch(i){case 0->2.04;case 1->1.9;case 3->3.22;default->4.24;};
        if(sight&&abs(p.getY()-a.getY())<1.17&&ready&&d<=range){
            boolean root=i==1&&d>=1.33;
            int delay=switch(i){case 0->12;case 1->root?31:14;case 3->13;default->27;};
            boolean feint=i==0&&(a.cycle+1)%4==0&&d<=1.24;
            if(!feint&&!queue(a,w,p,delay,root)){sidestep(a,p);return;}
            halt(a);a.face(p.position());a.cycle++;
            String k=switch(i){
                case 0->feint?"feint":"bite";
                case 1->d<1.33?"slam":"brace";
                case 3->"strike";
                default->"charge";
            };
            a.begin(k);
            if(k.equals("bite")||k.equals("strike")){
                // Read the first steps, then commit. Never home after the tell.
                Vec3 lead=a.drift.scale(i==0?6:5);
                if(lead.length()>1.1)lead=lead.normalize().scale(1.1);
                Vec3 mark=p.position().add(lead);
                if(d>1.3&&visible(a,a.getEyePosition(),mark.add(0,.35,0)))a.face(mark);
                double extra=max(0,lead.dot(a.heading));
                float thrust=(float)max(0,min(i==0?2.25:2.4,d+extra-(i==0?.86:1.84)));
                if(thrust>0 && clear(a,a.heading.scale(thrust)))a.getEntityData().set(Actor.DASH,thrust);
            }
            if(k.equals("charge")&&a.keeper())a.sound(SoundEvents.AMETHYST_BLOCK_CHIME,.88f);
            return;
        }
        if(!ready&&sight&&d<(i==4?3.9:i==1?1.25:1.55)){
            halt(a);a.face(p.position());
            if(i==4){
                a.begin(a.cycle%2==0?"strafe_L":"strafe_R");return;
            }
            a.idle(a.rest());return;
        }
        String k=switch(i){case 1->d>3?"rush":"walk";case 3->"rush";default->d>3?"run":"walk";};
        pursue(a,p,d,sight,ready?range:i==1?1.18:1.3,k);
    }

    static void advance(Actor a,ServerPlayer p,String k,float f){
        double thrust=Hunt.dash(a);
        if(thrust>0){
            int span=a.kind==0?10:12;
            double offset=thrust*(ease((f-5)/span)-ease((a.oldFrame-5)/span));
            Vec3 step=a.heading.scale(offset);
            if(offset>0&&clear(a,step))a.move(MoverType.SELF,step);
        }
        if(k.equals("charge")&&past(a,f,PRISM_LOCK)){
            a.put(Actor.END,a.position());
            if(a.keeper())Chimes.cue((ServerLevel)a.level(),a.position(),"rack",.56f,.92f);
        }
        // Turning ends before the root rises or the coloured glass fully lights up.
        if(!a.target(p)||!a.hasLineOfSight(p))return;
        if(k.startsWith("strafe_")){
            // Move once along an arc. This is the end of recovery, not another attack.
            a.face(p.position());
            Vec3 step=new Vec3(a.heading.z,0,-a.heading.x).scale((k.endsWith("L")?1:-1)*.102*sin(PI*min(f,38)/38));
            if(clear(a,step))a.move(MoverType.SELF,step);
            return;
        }
        boolean brace=k.equals("brace");
        if(brace||k.equals("charge")&&f<PRISM_LOCK||k.equals("slam")&&f<7){
            Vec3 delta=p.position().subtract(a.position());
            double angle=net.minecraft.util.Mth.wrapDegrees(toDegrees(atan2(-delta.x,delta.z))-a.angle());
            double turn=max(-8,min(8,angle));
            a.face(a.position().add(dir((float)(a.angle()+turn))));
            if(k.equals("charge")&&delta.horizontalDistance()>3.26&&abs(angle)<28){
                Vec3 step=a.heading.scale(min(.112,delta.horizontalDistance()-3.25));
                if(clear(a,step))a.move(MoverType.SELF,step);
            }
            if(brace&&f<32&&delta.horizontalDistance()>1.81&&abs(angle)<30){
                Vec3 step=a.heading.scale(min(.102,delta.horizontalDistance()-1.79));
                if(clear(a,step))a.move(MoverType.SELF,step);
            }
        }
    }
}
