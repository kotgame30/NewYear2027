package frostbases;

import frostbases.ShotVisual.End;
import frostbases.ShotVisual.Form;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import static frostbases.CombatRay.*;
import static frostbases.EquipmentSeries.Signal.*;
import static frostbases.PowerType.*;

/** A bounded, straight, server-side flight. The endpoint never follows the
 * player. Collision is resolved over a complete segment each tick. */
final class TurretShot {
    private static final ResourceKey<DamageType> ROUND=ResourceKey.create(Registries.DAMAGE_TYPE,FrostBases.key("turret"));
    private final Combat c;
    private final Station f;
    private final Vec3 start,axis;
    private final double extent,speed;
    private final int lane;
    private final Form form;
    private double distance;
    private boolean inert;
    boolean contacted;
    private final CombatSafety.Operation op;

    TurretShot(Combat c,Vec3 axis,boolean second,CombatSafety.Operation op){
        this.c=c;f=c.f;
        this.axis=axis;
        this.op=op;
        start=muzzle(f,axis,second);
        extent=c.range()-(f.type==LANCER?.5:7/16.);
        speed=f.type==RAILGUN?extent:speed(f.type);
        form=f.type==RAILGUN?Form.RAIL:f.type==RATCHET?Form.PAIR:Form.DART;
        lane=form==Form.RAIL?2:form==Form.PAIR?(second?1:-1):0;
        ShotVisual.flash(f,Form.MUZZLE,start,axis,lane);
    }
    static double speed(PowerType type){return type==LANCER?1.52:1.13;}
    static void sound(Station f,Vec3 at,EquipmentSeries.Signal cue,float volume,float pitch){
        // The sound packet truncates each coordinate toward zero in eighths.
        // Keep a valve or a muzzle report in the block which produced it,
        // including east-facing barrels and installations west of x = 0.
        // Ricochets and impacts belong at the actual collision.
        if(cue!=IMPACT && cue!=SHIELD && cue!=FREEZE_HIT){
            var centre=f.at.getCenter();
            var d=at.subtract(centre);
            at=centre.add(Math.clamp(d.x,-.375,.375),Math.clamp(d.y,-.375,.375),Math.clamp(d.z,-.375,.375));
        }
        var sound=BuiltInRegistries.SOUND_EVENT.get(FrostBases.key(f.n.series().soundPath(cue)));
        f.level().playSound(null,at.x,at.y,at.z,sound,SoundSource.BLOCKS,volume,pitch);
    }
    private End apply(LivingEntity victim,Base home,Vec3 point){
        // Passing the actual muzzle as a position preserves vanilla shield
        // direction and wear, armour, cooldown, absorption and death rules.
        // No surrogate shooter or personal PvP/XP credit for the owner.
        var kind=f.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(ROUND);
        var source=new DamageSource(kind,start);
        boolean shield=victim.isDamageSourceBlocked(source);
        if(CombatSafety.decide(c,home,victim,true,true)==CombatSafety.Verdict.DENY || !op.who.equals(victim.getUUID()))return End.FADE;
        contacted=true;
        float hp=victim.getHealth();
        float before=hp+victim.getAbsorptionAmount();
        float damage=switch(f.type){
            case LANCER -> Rules.LANCER_HIT.get();
            case RAILGUN -> Rules.RAIL_HIT.get();
            default -> Rules.RATCHET_HIT.get();
        };
        boolean hit=RaidSeal.sentry(victim,home.owner(),source,damage);
        boolean applied=hit && (victim.getHealth()+victim.getAbsorptionAmount()<before || !victim.isAlive());
        if(applied){
            c.landed(victim,hp);
            op.finish(true);
            if(f.type==RAILGUN && victim instanceof ServerPlayer p && p.isAlive())
                f.hint(p,"Попадание рельсотрона · укройся, пока он остывает");
        }
        if(shield && !applied){
            c.trace(Combat.BLOCKED,null);
            SignalLine.report(f,"Отбой от щита");
        }
        boolean parried=shield && !applied;
        sound(f,point,parried?SHIELD:IMPACT,.87f,parried?1.04f:applied?1.12f:1f);
        return parried?End.GUARD:End.CONTACT;
    }

    /** Losing the sight picture may leave a visible inert strike in the
     * masonry. A later sighting can never re-authorise this flight. */
    boolean step(LivingEntity victim,Base home,boolean observable){
        inert|=!observable;
        var a=start.add(axis.scale(distance));
        distance=Math.min(extent,distance+speed);
        var b=start.add(axis.scale(distance));
        var hit=scan(f,home,a,b,true,true);
        Vec3 end=hit.at();
        End tip=End.AIR;
        if(hit.kind()==Kind.WALL){
            sound(f,end,IMPACT,.87f,.92f);
            c.trace(Combat.MISS,end.subtract(axis.scale(.045)));
            SignalLine.report(f,"Удар в преграду");
            tip=End.STOP;
        }else if(hit.kind()==Kind.BODY){
            tip=!inert && victim==hit.entity()?apply(victim,home,end):End.FADE;
        }else if(hit.kind()==Kind.LIMIT || hit.kind()==Kind.VEIL || distance>=extent)tip=End.FADE;
        ShotVisual.sweep(f,form,a,end,tip,lane);
        return tip!=End.AIR;
    }
}
