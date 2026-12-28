package frostbases;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import frostbases.api.ShelterEvents.Hazard;
import static frostbases.Still.*;

/** The test exception is personal and local. Passing the old friend=true flag
 * for a group would also have disabled PvP and ally checks for bystanders. */
final class AirContact {
    private AirContact(){}
    private static final java.util.Map<LivingEntity,Long> inhaled=new java.util.WeakHashMap<>();
    static void freshRun(ServerPlayer p){inhaled.remove(p);}
    private static boolean breathing(int kind){return kind==FRAIL || kind==WHITE;}
    private static boolean recovery(Station f,LivingEntity entity,int kind){
        return breathing(kind)?inhaled.getOrDefault(entity,0L)>f.clock():Guard.resting(f,entity);
    }
    static boolean allowed(Station f,LivingEntity entity,boolean test){
        return eligible(f,entity,test,false);
    }
    private static boolean eligible(Station f,LivingEntity entity,boolean test,boolean released){
        if(!(entity instanceof ServerPlayer || entity instanceof Enemy) || f.n.owner()==null)return false;
        boolean trial=false;
        if(entity instanceof ServerPlayer player){
            boolean self=player.getUUID().equals(f.n.owner());
            trial=self && (test && f.practice(player) || YardPractice.raiding(player));
            if(self && !trial || !trial && Combat.passage(f,player))return false;
        }
        var s=f.service();
        return s!=null && (released?Guard.mistBoundary(f,s.store.at(f.at),entity,trial):Guard.boundary(f,s.store.at(f.at),entity,trial));
    }
    static boolean apply(Station f,LivingEntity entity,int kind,boolean test,java.util.function.BooleanSupplier contact){
        if(!eligible(f,entity,test,true) || recovery(f,entity,kind) || !contact.getAsBoolean())return false;
        var hazard=switch(kind){
            case WHITE->Hazard.GLIMMER;
            case FRAIL->Hazard.FRAILTY;
            case AMBER->Hazard.FATIGUE;
            default->Hazard.MIST;
        };
        var op=UUID.randomUUID();
        if(!Guard.allowed(f,entity,hazard,op,false) || !eligible(f,entity,test,true) ||
            recovery(f,entity,kind) || !contact.getAsBoolean())return false;
        if(breathing(kind) && entity instanceof ServerPlayer player &&
            Respirator.breathe(player,f.clock()))return false;
        if(kind==WHITE){
            if(!(entity instanceof ServerPlayer p))return false;
            p.causeFoodExhaustion(.45f);
            f.hint(p,"Густой дым · присядь или надень респиратор");
        }else{
            var effect=kind==AMBER?MobEffects.DIG_SLOWDOWN:kind==FRAIL?MobEffects.WEAKNESS:MobEffects.MOVEMENT_SLOWDOWN;
            if(!entity.addEffect(new MobEffectInstance(effect,Rules.MIST_TIME.get(),kind==SNOW?2:kind==AMBER?1:0,false,true)))return false;
            if(kind==AMBER)entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,Rules.RESIN_GRIP.get(),1,false,true));
            if(entity instanceof ServerPlayer p)f.hint(p,Still.name(kind)+" · эффект получен");
        }
        if(breathing(kind))inhaled.put(entity,f.service().store.until(Rules.GAP.get()));
        else Guard.protect(f,entity);
        Guard.allowed(f,entity,hazard,op,true);
        return true;
    }
}
