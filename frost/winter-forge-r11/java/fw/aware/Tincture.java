package fw.aware;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static fw.aware.NightRelics.note;
import static fw.aware.NightSignal.*;
import static fw.aware.Alchemy.*;

/** A poison sample requires a known hostile source AND an actual poison damage tick.
 * No recording for a spider eye, a friendly summon, or an expired potion. */
@EventBusSubscriber(modid="frosteye")
public final class Tincture {
    // The R11 root and Wrap II replace the two separate R10 purchases.
    // Previously paid ranks keep working if an old character is imported.
    static int doctor(ServerPlayer p){
        int saved=Math.clamp(northatlas.AtlasPoints.arcane(p,Arcana.at(140).key()),0,2);
        int level=!Chapters.has(p,Chapters.CHECK)?0:Chapters.rankOf(p,Chapters.WRAP)>1?2:1;
        return Math.max(saved,level);
    }
    static final class Care {
        long wrapStart,firstAid,bud,extract;
        UUID poison,attacker;
        int kind;
        boolean damaged;
        long diagnosis;
        int lastKind;
        ItemStack bottle;
    }
    static int clientRank;
    static final Map<ServerPlayer,Care> states=new IdentityHashMap<>();
    static Care care(ServerPlayer p){return states.computeIfAbsent(p,k->new Care());}
    static void poison(LivingEntity source,LivingEntity x,int ticks,int kind){
        if(ticks>0&&x.addEffect(new MobEffectInstance(MobEffects.POISON,ticks,0),source)&&x instanceof ServerPlayer p){
            var v=care(p);if(source.getUUID().equals(v.poison))v.kind=kind;
        }
    }
    @SubscribeEvent public static void added(MobEffectEvent.Added e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!e.getEffectInstance().is(MobEffects.POISON))return;
        var s=e.getEffectSource();
        if(s instanceof Projectile shot)s=shot.getOwner();
        var v=care(p);
        boolean real=DefenseDamage.hostile(p,s);
        if(!real||!s.getUUID().equals(v.poison))v.damaged=false;
        v.poison=real?s.getUUID():null;
        v.kind=!real?0:s instanceof ServerPlayer?4:3;
    }
    static void read(ServerPlayer p){
        var effect=p.getEffect(MobEffects.POISON);if(effect==null)return;
        var v=care(p);
        int ticks=effect.isInfiniteDuration()?1200:Math.clamp(effect.getDuration(),1,65000);
        long end=Melee.now(p)+ticks;
        if(v.lastKind==v.kind&&Math.abs(v.diagnosis-end)<=2)return;
        v.diagnosis=end;v.lastKind=v.kind;self(p,72,v.kind,ticks);
    }
    static boolean damage(ServerPlayer p){
        var v=states.get(p);
        if(v==null||v.poison==null||!p.hasEffect(MobEffects.POISON))return false;
        v.damaged=true;return true;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void remove(MobEffectEvent.Remove e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!e.getEffect().is(MobEffects.POISON))return;
        var v=states.get(p);if(v==null)return;
        UUID poison=v.poison;boolean hurt=v.damaged;
        v.poison=null;v.damaged=false;v.kind=0;v.diagnosis=0;self(p,72,0,0);
        if(poison==null||!hurt||!p.isAlive())return;
        long t=Melee.now(p);
        if(NightGear.ready(p,10)){
            v.bud=t+120;v.attacker=poison;
            NightGear.delay(p,10,440);show(p,10,0,120,p.position());
        }
        if(doctor(p)>0){
            v.extract=t+600;self(p,140,1,600);
            if(NorthArms.wield(p)==1){oil(p,p.getMainHandItem());note(p,"Последний шов · яд перешёл в лезвие");return;}
            p.playNotifySound(SoundEvents.BOTTLE_FILL,SoundSource.PLAYERS,.53f,1.61f);
            note(p,doctor(p)>1?"Вытяжка · нанесите масло или используйте бальзам":"Вытяжка · нанесите масло на клинок");
        }
    }
    @SubscribeEvent public static void expired(MobEffectEvent.Expired e){
        if(e.getEntity() instanceof ServerPlayer p&&e.getEffectInstance()!=null&&e.getEffectInstance().is(MobEffects.POISON)){
            var v=states.get(p);if(v!=null){v.poison=null;v.damaged=false;v.kind=0;v.diagnosis=0;}
            self(p,72,0,0);
        }
    }
    static void oil(ServerPlayer p,ItemStack blade){
        var v=states.get(p);boolean charge=v!=null&&v.extract>Melee.now(p)&&doctor(p)>0;
        CustomData.update(DataComponents.CUSTOM_DATA,blade,data->{
            if(charge)data.putUUID("fwDistillate",p.getUUID());else data.remove("fwDistillate");
        });
        if(charge){v.extract=0;self(p,140,0,0);show(p,141,1,24,p.position());}
    }
    static void protect(ServerPlayer p){
        var v=states.get(p);long t=Melee.now(p);
        if(v!=null&&v.extract>t&&doctor(p)>1){
            v.extract=0;self(p,140,0,0);
            state(p).putLong("clean",Math.max(state(p).getLong("clean"),t+100));show(p,141,2,100,p.position());
            Solitary.chime(p,SoundEvents.AMETHYST_BLOCK_RESONATE,1.55f);
        }
    }
    static void strike(ServerPlayer p,LivingEntity x,ItemStack blade){
        if(!Reactions.hostile(p,x))return;
        var v=states.get(p);
        if(v!=null&&v.bud>Melee.now(p)&&x.getUUID().equals(v.attacker)&&NightGear.has(p,10)){
            v.bud=0;v.attacker=null;p.heal(4);stop(p,10);
            fx(p,x,110,1,20,Omen.middle(x),Omen.middle(p));
            Solitary.chime(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.8f);
        }
        var tag=data(blade);
        if(tag.hasUUID("fwDistillate")&&tag.getUUID("fwDistillate").equals(p.getUUID())){
            CustomData.update(DataComponents.CUSTOM_DATA,blade,d->d.remove("fwDistillate"));
            poison(p,x,60,5);fx(p,x,141,3,18,Omen.middle(p),Omen.middle(x));
        }
    }
    static boolean bleeding(ServerPlayer p){return p.getPersistentData().getLong("fwBleed")>Melee.now(p);}
    static void stopBlood(ServerPlayer p){
        p.getPersistentData().remove("fwBleed");p.getPersistentData().remove("fwBleedAt");
    }
    static int duration(LivingEntity user){
        int rank=user instanceof ServerPlayer p?r(p,6):clientRank;
        return rank==0?24:rank==1?40:25;
    }
    static boolean wrap(ServerPlayer p,ItemStack s){
        if(p.isSprinting()||p.isSleeping()||!p.isAlive()||p.isSpectator()){note(p,"Для перевязки сбавьте шаг");return false;}
        if(!bleeding(p)&&p.getHealth()>=p.getMaxHealth()&&!(care(p).extract>Melee.now(p)&&doctor(p)>1)){
            note(p,"Ран нет · бальзам сохранён");return false;
        }
        var v=care(p);v.bottle=s;v.wrapStart=Melee.now(p);
        show(p,96,0,duration(p),p.position());Solitary.chime(p,SoundEvents.WOOL_PLACE,1.2f);
        return true;
    }
    static void bandaged(ServerPlayer p,ItemStack s){
        var v=care(p);
        if(v.bottle!=s||p.isSprinting()||Melee.now(p)-v.wrapStart<duration(p)-1)return;
        v.bottle=null;stop(p,96);
        boolean blood=bleeding(p);
        if(!blood&&p.getHealth()>=p.getMaxHealth()&&!(v.extract>Melee.now(p)&&doctor(p)>1))return;
        stopBlood(p);p.heal(r(p,6)==1?4:5);protect(p);
        int load=Transmute.loadFor(s);Elixir.consume(p,s,true);Elixir.addLoad(p,load);
        show(p,196,1,17,p.position());Reactions.flash(p,3,false);
        Solitary.chime(p,SoundEvents.WOOL_HIT,.9f);
    }
    static void aid(ServerPlayer p){
        var st=state(p);long t=Melee.now(p);
        if(!p.isAlive()||p.isSpectator()||p.isSleeping()||r(p,9)==0||p.containerMenu!=p.inventoryMenu)return;
        if(st.getLong("aid")>t){note(p,"Помощь через "+((st.getLong("aid")-t+19)/20)+" с");return;}
        int slot=find(p,s->id(s)==3&&data(s).getInt("second")==0);
        if(slot<0){note(p,"Нужен чистый бальзам");return;}
        if(!bleeding(p)&&p.getHealth()>=p.getMaxHealth()){note(p,"Ран нет");return;}
        if(p.isUsingItem())p.stopUsingItem();
        care(p).bottle=null;stop(p,96);
        var s=p.getInventory().getItem(slot);
        stopBlood(p);protect(p);
        Elixir.consume(p,s,true);st.putLong("aid",t+900);care(p).firstAid=t+40;
        Melee.state(p).clockChanged=true;show(p,99,0,40,p.position());
        Solitary.chime(p,SoundEvents.GLASS_BREAK,1.39f);
    }
    static void interrupt(ServerPlayer p){
        var v=states.get(p);if(v==null)return;
        if(v.bottle!=null){v.bottle=null;p.stopUsingItem();stop(p,96);note(p,"Перевязка прервана · бальзам сохранён");}
        if(v.firstAid>0){v.firstAid=0;stop(p,99);note(p,"Удар сорвал лечение");}
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var v=states.get(p);if(v==null)return;
        long t=Melee.now(p);
        if(v.bottle!=null&&(!p.isUsingItem()||p.isSprinting()||v.bottle!=p.getUseItem())){
            if(p.isUsingItem()&&p.getUseItem()==v.bottle)p.stopUsingItem();
            v.bottle=null;stop(p,96);
        }
        if(v.firstAid>0&&v.firstAid<=t){
            v.firstAid=0;if(!p.isAlive())return;
            p.heal(6);show(p,196,2,20,p.position());Reactions.flash(p,3,false);
            Solitary.chime(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.85f);
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){states.remove(e.getEntity());}
    @SubscribeEvent public static void move(PlayerEvent.PlayerChangedDimensionEvent e){states.remove(e.getEntity());}
    @SubscribeEvent public static void death(LivingDeathEvent e){if(e.getEntity() instanceof ServerPlayer p)states.remove(p);}
    @SubscribeEvent public static void end(ServerStoppedEvent e){states.clear();}
}
