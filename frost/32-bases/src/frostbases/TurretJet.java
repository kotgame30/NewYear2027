package frostbases;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static frostbases.CombatRay.*;
import static frostbases.EquipmentSeries.Signal.*;
import static frostbases.CombatSafety.Verdict.DENY;

/** A single paid valve cycle. Exposures and the visible stream use the same
 * elliptical cone and water-aware rays. There is no fire block, dropped
 * burning projectile, delayed attack or ignition of an entity's inventory. */
final class TurretJet {
    private static final int PULSE=11, LIMIT=12;
    private final Combat c;
    private final Station f;
    private final Vec3 start,axis,side,up;
    private final double extent,xSlope,ySlope;
    private final AABB bounds;
    private final DamageSource source;
    private final Map<LivingEntity,CombatSafety.Operation> contacts=new HashMap<>();
    private final Set<LivingEntity> denied=new HashSet<>();
    private boolean closed,deflected;
    final int duration;

    TurretJet(Combat c,Vec3 axis,LivingEntity main,CombatSafety.Operation op){
        this.c=c;f=c.f;
        this.axis=axis;
        start=muzzle(f,axis,false);
        side=right(axis).normalize();up=side.cross(axis).normalize();
        extent=c.range()-7./16;
        xSlope=Math.tan(Math.toRadians(Rules.JET_SPREAD.get()));
        ySlope=xSlope*.76;
        double radius=extent*xSlope+.12;
        bounds=new AABB(start,start.add(axis.scale(extent))).inflate(radius);
        duration=Rules.JET_RUN.get();
        var type=f.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.IN_FIRE);
        source=new DamageSource(type,start);
        contacts.put(main,op);
    }

    private boolean cone(Vec3 point){
        var delta=point.subtract(start);
        double along=delta.dot(axis);
        if(along<=0 || delta.lengthSqr()>extent*extent)return false;
        double x=delta.dot(side)/(along*xSlope);
        double y=delta.dot(up)/(along*ySlope);
        return x*x+y*y<=1;
    }
    private boolean allowed(Base home,LivingEntity e){
        if(closed || denied.contains(e) || e.fireImmune() || e.isInWater() ||
            !cone(e.getBoundingBox().getCenter()))return false;
        return CombatSafety.decide(c,home,e,contacts.containsKey(e),false)!=DENY && !wet(f,e.blockPosition());
    }
    private boolean clear(Base home,LivingEntity e,Set<LivingEntity> exposed){
        var centre=e.getBoundingBox().getCenter();
        if(e.isBlocking() && !spray(f,home,start,centre,false).clear())return false;
        var hit=spray(f,home,start,centre,exposed);
        return hit.clear() || hit.sees(e);
    }
    private void pulse(Base home){
        var nearby=new ArrayList<LivingEntity>(LIMIT);
        f.level().getEntities(EntityTypeTest.forClass(LivingEntity.class),bounds,
            e->allowed(home,e),nearby,LIMIT);
        if(nearby.isEmpty())return;
        if(nearby.size()>1)nearby.sort(Comparator.comparingDouble(e->e.distanceToSqr(start)));
        // A second authorised attacker can be reached through the same jet.
        // A neutral body, a shield, a guest, water or solid cover still stops it.
        Set<LivingEntity> exposed=new HashSet<>();
        for(var e:nearby)if(!e.isBlocking())exposed.add(e);
        for(var e:nearby){
            if(closed)return;
            if(!allowed(home,e) || !clear(home,e,exposed)){
                exposed.remove(e);
                continue;
            }
            var contact=contacts.get(e);
            if(contact==null){
                if(contacts.size()+denied.size()>=LIMIT)continue;
                contact=new CombatSafety.Operation(f,home,e);
                if(!contact.start() || !allowed(home,e) || !clear(home,e,exposed)){
                    denied.add(e);
                    exposed.remove(e);
                    contact.finish(false);
                    continue;
                }
                contacts.put(e,contact);
                CombatSafety.control(f,e);
            }
            if(!contact.who.equals(e.getUUID()))continue;
            float hp=e.getHealth(),before=hp+e.getAbsorptionAmount();
            boolean shield=e.isDamageSourceBlocked(source);
            boolean hit=RaidSeal.sentry(e,home.owner(),source,Rules.JET_HIT.get());
            if(hit && (hp>e.getHealth() || before>e.getHealth()+e.getAbsorptionAmount() || !e.isAlive())){
                c.landed(e,hp);
                contact.finish(true);
            }else if(shield && !deflected){
                deflected=true;
                c.trace(Combat.BLOCKED,null);
                TurretShot.sound(f,e.getBoundingBox().getCenter(),SHIELD,.85f,1.04f);
            }
        }
    }

    private boolean inSector(Vec3 dir){
        var projected=start.add(dir.scale(extent)).subtract(pivot(f));
        double vertical=pitch(projected);
        return Math.abs(yaw(f,projected))<=c.arc()+1e-6 && vertical>=CombatRay.LOW-1e-6 && vertical<=HIGH+1e-6;
    }
    private void streak(Base home,double x,double y,int age){
        var dir=axis.add(side.scale(x*xSlope)).add(up.scale(y*ySlope)).normalize();
        if(!inSector(dir)){
            // Draw the edge against a narrow service stop instead of
            // dropping one side of the visible stream at the limit.
            double low=0,high=1;
            for(int i=0;i<6;i++){
                double mid=(low+high)*.5;
                if(inSector(axis.lerp(dir,mid).normalize()))low=mid;
                else high=mid;
            }
            if(low<=.04)return;
            dir=axis.lerp(dir,low).normalize();
        }
        Vec3 end=start.add(dir.scale(extent));
        var hit=spray(f,home,start,end,false);
        var touch=hit.kind()==Kind.WATER?ShotVisual.End.STEAM:
            hit.kind()==Kind.WALL?ShotVisual.End.STOP:ShotVisual.End.AIR;
        ShotVisual.sweep(f,ShotVisual.Form.FLAME,start,hit.at(),touch,(int)(x+2*y));
    }
    void step(Base home,int age){
        if(closed || age<0 || age>=duration)return;
        if(age%5==0)TurretShot.sound(f,start,JET_BURST,.92f,1f);
        if(age%3==0){
            streak(home,0,0,age);
            streak(home,-1,0,age);
            streak(home,1,0,age);
            streak(home,0,age%6==0?1:-1,age);
        }
        if(age%PULSE==0)pulse(home);
    }
    void finish(){
        if(closed)return;
        closed=true;
        for(var contact:contacts.values())contact.finish(false);
        contacts.clear();
        denied.clear();
    }
}
