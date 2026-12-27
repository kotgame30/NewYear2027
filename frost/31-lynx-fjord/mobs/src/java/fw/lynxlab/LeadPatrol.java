package fw.lynxlab;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.*;

/** Two existing posts, no new mobs or rewards. The one-shot response is saved on the body. */
final class LeadPatrol {
    static final String ROLE="dlOfficer",USED="dlAnswered";
    static void assign(Patrol m){
        var n=m.getPersistentData();
        if(n.getBoolean(ROLE))return;
        if(!"guard14".equals(n.getString("spot"))||m.guard==null){
            if(!"guard27".equals(n.getString("spot"))||m.sluice==null)return;
        }
        n.putBoolean(ROLE,true);m.getEntityData().set(Patrol.LEAD,true);
        m.setCustomName(Component.literal(m.guard!=null?"Старший фонарщик":"Смотритель водосброса"));
        double before=m.getMaxHealth();
        double hp=m.guard!=null?29.5:26.5;
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
        m.setHealth((float)(m.getHealth()/before*hp));
    }
    private final Patrol mob;
    private final boolean guard;
    private final Set<UUID> struck=new HashSet<>();
    private int age;
    private boolean interrupted;
    private float yaw;
    private Vec3 anchor;
    LeadPatrol(Patrol m){mob=m;guard=m.guard!=null;}
    boolean guarding(){return guard&&age>0&&age<20;}
    boolean exposed(){return age>=(guard?24:40);}
    static boolean ahead(double dx,double dz,double fx,double fz){
        double r=Math.hypot(dx,dz);return r<.07||(fx*dx+fz*dz)>.30*r;
    }
    private long knockUntil;
    boolean parry(ServerPlayer p){
        if(!guarding())return false;
        var d=p.position().subtract(anchor);var facing=Patrol.dir(yaw);
        if(!ahead(d.x,d.z,facing.x,facing.z)){
            age=25;interrupted=true;trace.PassAudio.tell(mob,"release",.7f);return false;
        }
        long now=mob.level().getGameTime();
        if(now>=knockUntil){trace.PassAudio.tell(mob,"shield",.47f);knockUntil=now+5;}
        return true;
    }
    private void cue(ServerPlayer p,String hint){
        p.displayClientMessage(Component.literal("§6"+mob.getName().getString()+" §7· §f"+hint),true);
    }
    boolean tick(ServerLevel w,ServerPlayer target,Vec3 delta,double r){

        if(age==0){
            if(target==null||r>(guard?3.4:5)||!mob.hasLineOfSight(target)||!mob.onGround()||
                    mob.getHealth()>mob.getMaxHealth()*.64||mob.getPersistentData().getBoolean(USED))return false;
            if(!WatchOrder.book(target,guard?21:30))return false;
            mob.getPersistentData().putBoolean(USED,true);
            yaw=Patrol.heading(delta.x,delta.z);anchor=mob.position();
            if(guard)mob.guard=new WatchmanCombat();else mob.sluice.reset();
            mob.getEntityData().set(Patrol.MASK,0);
            trace.PassAudio.tell(mob,guard?"brace":"gong",.88f);
            if(Boolean.getBoolean("trace.capture"))System.out.println("LYS lead tell "+mob.getPersistentData().getString("spot")+" t="+w.getGameTime());
            for(var p:w.players())if(LynxLab.player(p,mob,7)&&mob.hasLineOfSight(p))
                cue(p,guard?"щит поднят · обойди сбоку":"волна по полу · приготовься прыгнуть");
        }
        ++age;
        mob.getNavigation().stop();mob.pathAt=0;mob.face(yaw);
        Vec3 v=mob.getDeltaMovement();mob.setDeltaMovement(0,v.y,0);
        if(mob.position().distanceToSqr(anchor)>1.45){age=0;return false;}
        if(guard&&interrupted){
            mob.pose(age<=36?"hurt":"idle",age<=36?(age-25)*2:-1);
            if(age>=45){age=0;return false;}
            return true;
        }
        if(guard){
            double frame=age<=21?53.*age/21:53+51*Math.min(1,(age-21)/16.);
            mob.pose(age<37?"ward":"idle",age<37?frame:-1);
        }else{
            double frame=age<=24?37.*age/24:37+39*Math.min(1,(age-24)/19.);
            mob.pose(age<43?"swipe":"idle",age<43?frame:-1);
        }
        Vec3 facing=Patrol.dir(yaw);
        double radius=guard?3.08:Math.clamp((age-23)*.38,.36,5.6);
        if(age%3==1&&age<=(guard?21:39)){
            int points=guard?11:22;
            for(int i=0;i<points;i++){
                double a=guard?Math.toRadians(yaw)-1.26+i*.252:i*Math.PI*2/points;
                var point=anchor.add(-radius*Math.sin(a),.12,radius*Math.cos(a));
                if(mob.ray(anchor.add(0,.35,0),point).getType()==HitResult.Type.MISS)
                    w.sendParticles(guard?ParticleTypes.WAX_ON:ParticleTypes.SNOWFLAKE,point.x,point.y,point.z,1,0,0,0,.005);
            }
        }
        if(age==(guard?21:24))trace.PassAudio.tell(mob,guard?"shield":"surge",.64f);
        if(guard?age==21:age>=24&&age<=39){
            for(var p:w.players()){
                if(!LynxLab.player(p,mob,8)||struck.contains(p.getUUID()))continue;
                var d=p.position().subtract(anchor);
                double gap=d.horizontalDistance();
                if(gap>radius+.08||!guard&&gap<radius-.55)continue;
                if(guard&&!ahead(d.x,d.z,facing.x,facing.z))continue;
                struck.add(p.getUUID());
                if(d.y<-.65||d.y>(guard?1.36:.52)||!mob.hasLineOfSight(p))continue;
                mob.strike(p,guard?7:5,p.getBoundingBox().getCenter());
            }
        }
        if(age==(guard?25:40))trace.PassAudio.tell(mob,"release",.57f);
        if(age>=(guard?45:59)){age=0;return false;}
        return true;
    }
}
