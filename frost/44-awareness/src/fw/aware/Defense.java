package fw.aware;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import northatlas.AtlasPoints;
import northatlas.DefenseSkills;
import static northatlas.DefenseSkills.*;

/** The four actions consume only the shared stamina pool. Input is a slot number;
 * eligibility, rank, contacts, phase timings and cooldowns are server decisions. */
@EventBusSubscriber(modid="frosteye")
public final class Defense {
    static final int[] ACTIVE={NULLIFY,SPINES,REPULSE,HORN};
    static boolean active(int i){return i==NULLIFY||i==SPINES||i==REPULSE||i==HORN;}
    static int cost(int id){return switch(id){case NULLIFY->24;case SPINES->30;case REPULSE->18;case HORN->25;default->0;};}
    static int cooldown(int id){
        return 20*switch(id){case NULLIFY->26;case SPINES->28;case REPULSE->14;case HORN->24;
            case REAR->12;case BOOK->60;default->0;};
    }
    static int duration(int id,int rank){
        return switch(id){case NULLIFY->rank==1?40:60;case SPINES->80;case HORN->rank==1?60:100;default->0;};
    }
    static CompoundTag data(ServerPlayer p){
        var state=Alchemy.state(p);
        if(!state.contains("defense"))state.put("defense",new CompoundTag());
        return state.getCompound("defense");
    }
    static long until(ServerPlayer p,int id){return data(p).getLong(DefenseSkills.key(id));}
    static void spend(ServerPlayer p,int id){
        data(p).putLong(DefenseSkills.key(id),Melee.now(p)+cooldown(id));
        if(active(id))Melee.state(p).clockChanged=true;
    }
    record Window(int rank,long end){}
    record Wind(int skill,int rank,long when){}
    static final Map<ServerPlayer,Window> wards=new IdentityHashMap<>(),spikes=new IdentityHashMap<>();
    static final Map<ServerPlayer,Wind> winds=new IdentityHashMap<>();
    static boolean raised(Map<ServerPlayer,Window> active,ServerPlayer p){
        Window w=active.get(p);return w!=null&&w.end()>Melee.now(p);
    }
    static boolean acting(ServerPlayer p){return winds.containsKey(p);}
    static boolean assigned(ServerPlayer p,int id){
        for(int i=0;i<3;i++)if(Loadout.get(p,i)==id)return true;return false;
    }
    static void sound(ServerPlayer p,SoundEvent e,float volume,float pitch){
        p.level().playSound(null,p.getX(),p.getY()+.8,p.getZ(),e,SoundSource.PLAYERS,volume,pitch);
    }
    static boolean valid(ServerPlayer p){
        return !p.isRemoved()&&p.connection!=null&&p.isAlive()&&!p.isSpectator()&&AtlasPoints.canUse(p);
    }
    static boolean cast(ServerPlayer p,int id){
        if(!active(id)||!p.getServer().isSameThread()||!valid(p)||p.containerMenu!=p.inventoryMenu||!assigned(p,id))return false;
        int rank=DefenseSkills.owned(p,id);
        if(rank<1)return false;
        long now=Melee.now(p);
        var s=Melee.state(p);
        int energy=Melee.energy(p);
        long left=until(p,id)-now;
        if(left>0){Cloak.msg(p,"До готовности "+String.format(Locale.ROOT,"%.1f",left/20.)+" с");return false;}
        if(energy<cost(id)){Cloak.msg(p,"Выносливость "+energy+" / "+cost(id));return false;}
        if(acting(p)||p.isSleeping()||p.isPassenger()||p.isUsingItem()&&!p.isBlocking()||s.busy()||
            s.stepEnd>now||p.getPersistentData().getLong("fwMeleeLock")>now||Magic.busy(p)||Stealth.occupied(p)){
            Cloak.msg(p,"Завершите текущий приём");return false;
        }
        if(id==HORN&&DefenseTargets.candidates(p,true).isEmpty()){
            Cloak.msg(p,"Рядом нет сражающихся мобов");return false;
        }
        if(id==REPULSE&&DefenseTargets.candidates(p,false).isEmpty()){
            Cloak.msg(p,"Нет противников в трёх блоках");return false;
        }
        Cloak.stop(p);
        int wind=id==HORN?6:id==REPULSE?3:0;
        p.getPersistentData().putLong("fwMeleeLock",now+switch(id){case HORN->14;case REPULSE->9;default->6;});
        Steel.show(p,id,rank,p.position(),Steel.face(p));
        if(wind>0){
            winds.put(p,new Wind(id,rank,now+wind));
            sound(p,id==HORN?SoundEvents.ARMOR_EQUIP_LEATHER.value():SoundEvents.PLAYER_ATTACK_SWEEP,.4f,id==HORN?.84f:.67f);
        }else{
            Melee.energy(p,energy-cost(id));spend(p,id);
            (id==NULLIFY?wards:spikes).put(p,new Window(rank,now+duration(id,rank)));
            if(id==NULLIFY){
                sound(p,SoundEvents.AMETHYST_BLOCK_CHIME,.5f,1.22f);
                sound(p,SoundEvents.TRIDENT_RETURN,.38f,1.5f);
            }else{
                sound(p,SoundEvents.ARMOR_EQUIP_NETHERITE.value(),.72f,.87f);
                sound(p,SoundEvents.CHAIN_PLACE,.37f,1.2f);
            }
        }
        return true;
    }
    // A target can die, hide or leave the encounter during the anticipation.
    // Re-evaluate the live contacts before charging, never redirect a stale victim.
    static void release(ServerPlayer p,Wind wind){
        int id=wind.skill;
        if(!valid(p)||!assigned(p,id)||p.isSleeping()||p.isPassenger()||Melee.energy(p)<cost(id)){
            cancel(p,id);return;
        }
        boolean horn=id==HORN;
        var candidates=DefenseTargets.candidates(p,horn);
        if(candidates.isEmpty()){cancel(p,id);Cloak.msg(p,"Цель ушла");return;}
        int count=0,threats=0;
        for(var x:candidates){
            if(horn){
                if(!DefenseTargets.claim(p,(Mob)x,duration(HORN,wind.rank)))continue;
            }else{
                boolean engaged=x instanceof Mob mob&&DefenseTargets.focus(mob)==p;
                if(!DefenseTargets.push(p,x))continue;
                if(engaged)threats++;
            }
            if(!horn&&count<6)Steel.impact(p,x,id,-2);
            if(++count>=3&&horn)break;
        }
        if(count==0){cancel(p,id);return;}
        Melee.energy(p,Melee.energy(p)-cost(id));spend(p,id);
        Steel.show(p,id,-1,p.position(),Steel.face(p));
        if(horn){
            sound(p,SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(1).value(),.68f,1.13f);
        }else{
            Pilgrimage.pushed(p,threats);
            sound(p,SoundEvents.SHIELD_BLOCK,.62f,.72f);
            sound(p,SoundEvents.PLAYER_ATTACK_SWEEP,.68f,.83f);
        }
    }
    static void cancel(ServerPlayer p,int id){if(p.connection!=null&&!p.isRemoved())Steel.show(p,id,0,p.position(),Steel.face(p));}
    static void clean(ServerPlayer p){
        Wind w=winds.remove(p);if(w!=null)cancel(p,w.skill());
        if(wards.remove(p)!=null)cancel(p,NULLIFY);
        if(spikes.remove(p)!=null)cancel(p,SPINES);
        DefenseTargets.clean(p);DefenseDamage.clean(p);
    }
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)clean(p);}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)clean(p);}
    @SubscribeEvent public static void die(LivingDeathEvent e){if(e.getEntity() instanceof ServerPlayer p)clean(p);}
    @SubscribeEvent public static void stop(ServerStoppedEvent e){
        winds.clear();wards.clear();spikes.clear();DefenseTargets.reset();DefenseDamage.reset();
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        if(!winds.isEmpty())for(var p:new ArrayList<>(winds.keySet())){
            if(!valid(p)){clean(p);continue;}
            if(winds.get(p).when<=Melee.now(p))release(p,winds.remove(p));
        }
        wards.entrySet().removeIf(x->expired(x,NULLIFY));
        spikes.entrySet().removeIf(x->expired(x,SPINES));
        DefenseTargets.tick();
    }
    static boolean expired(Map.Entry<ServerPlayer,Window> entry,int id){
        ServerPlayer p=entry.getKey();
        if(Melee.now(p)>=entry.getValue().end)return true;
        if(valid(p))return false;
        cancel(p,id);return true;
    }
}
