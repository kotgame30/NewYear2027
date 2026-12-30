package fw.aware;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import northatlas.AtlasPoints;
import static fw.aware.Chapters.*;
import java.util.*;

@EventBusSubscriber(modid="frosteye")
final class Mastery {
    static long now(ServerPlayer p){return p.level().getGameTime();}
    static final class State {
        long next,keysUntil;
        int keys,listen=-1;
    }
    static final Map<ServerPlayer,State> records=new IdentityHashMap<>();
    static State state(ServerPlayer p){return records.computeIfAbsent(p,k->new State());}
    static void refresh(ServerPlayer p){state(p).listen=-1;}
    static void input(ServerPlayer p,int mask){
        State s=records.get(p);if(s==null||s.listen<=0)return;
        s.keys=mask&s.listen;s.keysUntil=now(p)+7;
    }
    static boolean held(ServerPlayer p,int mask){
        var s=state(p);return s.keysUntil>now(p)&&(s.keys&mask)!=0;
    }
    static boolean busy(ServerPlayer p){
        return FieldCare.down(p)||FieldCare.helping(p)||Workshop.busy(p)||Camp.busy(p)||Blades11.busy(p)||Shade.moving(p)||GunMaster.rushing(p);
    }
    static boolean free(ServerPlayer p){
        return AtlasPoints.canUse(p)&&!p.isRemoved()&&!p.isSleeping()&&p.containerMenu==p.inventoryMenu&&!busy(p);
    }
    static long left(ServerPlayer p,int id){return Alchemy.state(p).getLong("cd."+key(id))-now(p);}
    static int cooldown(int id){
        return 20*switch(id){
            case RESCUE,LAST->180;case CATCH,CROSS->10;case SEVER->14;case FIELD->36;
            case BUFFER->30;case STONE,DAWN->45;case SPLINT->90;case ELBOW,RETURN->8;
            case KEEP,VANISH->32;case WILD,AEGIS,PRESSURE,PRECISION->18;
            case REDSPIN,CROSSING->20;case THREAD,MIRROR,MASTERWORK,BREATH->12;
            case VOW,COPY->22;case CONSECRATE->28;case BREACH,SPLINTER->15;
            case ADVANCE->35;case DANCE,GRIP->5;case SPIRAL->16;case CITADEL->30;default->0;
        };
    }
    static int stamina(int id){return switch(id){
        case SEVER,PRESSURE,VANISH,BREATH->18;case FIELD->30;case ELBOW,DANCE->12;
        case KEEP,CROSSING->25;case THREAD,RIPOSTE->8;case RETURN,PRECISION->10;
        case BREACH->22;case ADVANCE->32;case CROSS->16;case SPIRAL->26;
        case GRIP->14;case COPY->20;default->0;};}
    static int mana(int id){return switch(id){
        case VOW->18;case AEGIS->22;case CONSECRATE->28;case SPLINTER->12;case CITADEL->24;case DAWN->16;default->0;};}
    static int timer(ServerPlayer p,int id,long t){
        int total=cooldown(id);long left=left(p,id);
        if(total>2047)return SteelTimers.pack(id,total/2,(left+1)/2);
        return SteelTimers.pack(id,total,left);
    }
    static void start(ServerPlayer p,int id){
        int ticks=cooldown(id);
        if(ticks>0)Alchemy.state(p).putLong("cd."+key(id),now(p)+ticks);
        Melee.state(p).clockChanged=true;
    }
    static boolean afford(ServerPlayer p,int id){
        return left(p,id)<=0&&Melee.energy(p)>=stamina(id)&&Vitals.mana(p)>=mana(id);
    }
    static void pay(ServerPlayer p,int id){
        if(stamina(id)!=0)Melee.energy(p,Melee.energy(p)-stamina(id));
        if(mana(id)!=0)Vitals.setMana(p,Vitals.mana(p)-mana(id));
        start(p,id);state(p).next=now(p)+3;
    }
    static boolean reject(ServerPlayer p,String s){Cloak.msg(p,s);return false;}
    static boolean assigned(ServerPlayer p,int id){
        for(int i=0;i<3;i++)if(Loadout.get(p,i)==id)return true;
        return false;
    }
    static void cast(ServerPlayer p,int id,int side){
        if(!active(id)||attack(id)||!AtlasPoints.canUse(p)||!assigned(p,id))return;
        if(id==SPIRAL&&Blades11.second(p)||id==THREAD&&Tracker11.release(p))return;
        if(!free(p)||now(p)<state(p).next)return;
        long remaining=left(p,id);
        if(remaining>0){Cloak.msg(p,"До готовности · "+(remaining+19)/20+" с");return;}
        if(!afford(p,id)){Cloak.msg(p,mana(id)>0?"Нужно маны · "+mana(id):"Нужно выносливости · "+stamina(id));return;}
        if(Magic.busy(p)||Stealth.occupied(p)||Melee.state(p).busy()||Archery.preparing(p)){
            Cloak.msg(p,"Завершите текущий приём");return;
        }
        if(p.isUsingItem()&&!p.isBlocking()&&id!=BREATH&&id!=PRESSURE&&id!=ADVANCE){Cloak.msg(p,"Руки заняты");return;}
        boolean ok=switch(id){
            case RESCUE->FieldCare.rescue(p);
            case FIELD,KEEP,VOW,AEGIS,CONSECRATE->Oaths.cast(p,id);
            case WILD,REDSPIN,DANCE,CROSS,SPIRAL->Blades11.cast(p,id,side);
            case THREAD->Tracker11.select(p);
            case BREACH,PRESSURE,ADVANCE,BREATH->GunMaster.cast(p,id,side);
            case COPY,CROSSING,VANISH->Shade.cast(p,id);
            case SPLINTER,CITADEL,DAWN->HighMagic.cast(p,id);
            default->false;
        };
        if(!ok||id==RESCUE)return;
        pay(p,id);
        if(id!=VANISH)Cloak.stop(p);
        if(id!=THREAD&&id!=BREATH){
            ChapterFX.at(p,id,ChapterFX.CAST,p.position(),13,0);
            sound(p,id);
        }
    }
    static void sound(ServerPlayer p,int id){
        SoundEvent e=switch(id){
            case WILD,REDSPIN->SoundEvents.RAVAGER_STEP;
            case DANCE,SPIRAL->SoundEvents.PLAYER_ATTACK_SWEEP;
            case KEEP,CROSS->SoundEvents.SHIELD_BLOCK;
            case BREACH,ADVANCE,PRESSURE->SoundEvents.ARMOR_EQUIP_CHAIN.value();
            case COPY,VANISH,CROSSING->SoundEvents.ENDERMAN_TELEPORT;
            case CITADEL,SPLINTER->SoundEvents.GLASS_PLACE;
            case FIELD->SoundEvents.BEACON_DEACTIVATE;
            default->SoundEvents.AMETHYST_BLOCK_CHIME;
        };
        p.level().playSound(null,p.getX(),p.getY()+1,p.getZ(),e,SoundSource.PLAYERS,.55f,.81f+id%7*.061f);
    }
    // Called after vanilla's totem check, with the victim already on zero health.
    static boolean canFall(ServerPlayer p){
        return !p.isRemoved()&&!p.isFakePlayer()&&p.connection!=null&&!p.hasDisconnected()&&
            p.level().dimension()==net.minecraft.world.level.Level.OVERWORLD&&p.gameMode.getGameModeForPlayer()==net.minecraft.world.level.GameType.SURVIVAL&&
            p.level().getWorldBorder().isWithinBounds(p.blockPosition())&&!groundwork.SkillBridge.paused(p);
    }
    static boolean ally(ServerPlayer p,LivingEntity x){
        return x!=null&&x.isAlive()&&x.level()==p.level()&&!x.isSpectator()&&(p==x||
            x instanceof ServerPlayer q&&Aim.allied(p,q)||x instanceof Eidolon e&&e.m.p==p&&Pilgrimage.trials.containsKey(p)&&Pilgrimage.trials.get(p).guides.contains(e));
    }
    static LivingEntity look(ServerPlayer p,double range,boolean friendly){
        var a=p.getEyePosition();var end=a.add(p.getLookAngle().scale(range));
        var stop=p.level().clip(new ClipContext(a,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        double best=a.distanceToSqr(stop.getLocation())+.00001;LivingEntity chosen=null;
        for(var x:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(a,end).inflate(1.2))){
            if(x==p||x.isInvisibleTo(p)||!x.isPickable()||!(friendly?ally(p,x):Melee.valid(p,x))||Smoke.blocked(p,x))continue;
            var hit=x.getBoundingBox().inflate(.13).clip(a,end);if(hit.isEmpty())continue;
            double s=a.distanceToSqr(hit.get());if(s<best){best=s;chosen=x;}
        }
        return chosen;
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p)||p.connection==null||p.isFakePlayer())return;
        if(!AtlasPoints.canUse(p)){if(records.containsKey(p))forget(p);return;}
        var s=state(p);
        long now=now(p);
        if(s.listen<0||now%20==0){
            int mask=(has(p,GRIP)?1:0)|(has(p,WRAP)?2:0)|(has(p,IMPULSE)?32:0);
            for(int i=0;i<3;i++)if(Loadout.get(p,i)==RESCUE||HighMagic.listen(p,Loadout.get(p,i))||Loadout.get(p,i)==RAIN&&(has(p,SIGNAL)||has(p,AURORA)))mask|=4<<i;
            if(mask!=s.listen){s.listen=mask;ChapterFX.local(p,0,ChapterFX.INPUT,0,mask);}
        }
        FieldCare.tick(p,now);Workshop.tick(p,now);Camp.tick(p,now);
        Oaths.tick(p,now);Blades11.tick(p,now);Tracker11.tick(p,now);
        GunMaster.tick(p,now);Shade.tick(p,now);HighMagic.tick(p,now);
    }
    static void forget(ServerPlayer p){
        records.remove(p);
        FieldCare.forget(p);Workshop.forget(p);Camp.forget(p);Oaths.forget(p);Blades11.forget(p);
        Tracker11.forget(p);GunMaster.forget(p);Shade.forget(p);HighMagic.forget(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)forget(p);}
    @SubscribeEvent public static void world(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)forget(p);}
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST) public static void died(LivingDeathEvent e){if(e.getEntity() instanceof ServerPlayer p)forget(p);}
    @SubscribeEvent public static void stop(net.neoforged.neoforge.event.server.ServerStoppedEvent e){for(var p:new ArrayList<>(records.keySet()))forget(p);}
}
