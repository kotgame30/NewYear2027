package fw.aware;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import northatlas.AtlasPoints;
import static fw.aware.Chapters.*;
import static fw.aware.Mastery.now;

@EventBusSubscriber(modid="frosteye")
final class Blades11 {
    static final class Meter {
        long lastCharge=Long.MIN_VALUE,decay,wild,chain,dance,guard,stumble,answer,started;
        int rage,touches,action;
        ItemStack weapon,off,anger;
        LivingEntity foe,attacker,focus;
        boolean left,follow,landed;
        Vec3 step,origin,end,face;
        long movement;
        double power;
        final Set<Integer> struck=new HashSet<>();
    }
    static final Map<ServerPlayer,Meter> map=new IdentityHashMap<>();
    static Meter meter(ServerPlayer p){return map.computeIfAbsent(p,l->new Meter());}
    static boolean busy(ServerPlayer p){
        var m=map.get(p);return m!=null&&(m.action!=0||m.stumble>now(p)||m.guard>now(p));
    }
    static boolean wild(ServerPlayer p){
        var m=map.get(p);return m!=null&&m.wild>now(p)&&m.anger==p.getMainHandItem()&&Shadow.blade(p);
    }
    static void speed(ServerPlayer p,boolean up){
        Melee.modifier(p,Attributes.ATTACK_SPEED,"berserker",up?.15:0,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
    static void forget(ServerPlayer p){if(map.remove(p)!=null)speed(p,false);}
    static void rage(ServerPlayer p,Meter m,int delta){
        int n=Math.clamp(m.rage+delta,0,100);
        if(n==m.rage)return;
        m.rage=n;
        ChapterFX.local(p,RAGE,ChapterFX.GAUGE,n==0?0:340,n);
        if(n==100)p.playNotifySound(SoundEvents.RAVAGER_ROAR,SoundSource.PLAYERS,.21f,1.52f);
    }
    static boolean assault(ServerPlayer p,DamageSource source){
        return source.getEntity() instanceof LivingEntity a&&a!=p&&Melee.opponent(a)&&!p.isAlliedTo(a)
            &&!(a instanceof ServerPlayer v&&!v.canHarmPlayer(p))&&!source.is(DamageTypes.FELL_OUT_OF_WORLD)
            &&!source.is(DamageTypes.GENERIC_KILL)&&!source.is(DamageTypeTags.IS_FALL)&&!source.is(DamageTypes.ON_FIRE);
    }
    @SubscribeEvent public static void charge(LivingDamageEvent.Post event){
        if(event.getNewDamage()<=0)return;
        var source=event.getSource();
        if(source.getDirectEntity() instanceof ServerPlayer p&&source.is(DamageTypes.PLAYER_ATTACK)
            &&Shadow.blade(p)&&Melee.opponent(event.getEntity())&&!p.isAlliedTo(event.getEntity())
            &&AtlasPoints.canUse(p)&&has(p,RAGE)&&!wild(p)){
            Meter m=meter(p);
            if(m.action!=REDSPIN&&m.lastCharge!=now(p)){
                int r=rankOf(p,FURY);
                m.lastCharge=now(p);m.decay=now(p)+100;
                rage(p,m,p.getHealth()<p.getMaxHealth()*.5&&r>0?r==2?15:13:10);
            }
        }
        if(event.getEntity() instanceof ServerPlayer p&&assault(p,source)&&p.getHealth()>0&&AtlasPoints.canUse(p)&&has(p,RAGE)&&!wild(p)){
            Meter m=meter(p);m.decay=now(p)+100;rage(p,m,6);
        }
    }
    static boolean last(ServerPlayer p,DamageSource source){
        var m=map.get(p);
        if(m==null||m.rage!=100||!assault(p,source)||!Mastery.canFall(p)||!has(p,LAST)||Mastery.left(p,LAST)>0)return false;
        rage(p,m,-100);Mastery.start(p,LAST);p.setHealth(1);
        ChapterFX.at(p,LAST,ChapterFX.BREAK,p.position(),22,1);Mastery.sound(p,WILD);return true;
    }
    static void count(ServerPlayer p,Meter m,int n){
        if(n!=m.touches)ChapterFX.local(p,CADENCE,ChapterFX.GAUGE,n==0?0:41,n);
        m.touches=n;if(n==0){m.foe=null;m.dance=0;m.step=null;}
    }
    static void reset(ServerPlayer p){
        var m=map.get(p);if(m!=null&&m.action==0)count(p,m,0);
    }
    static void contact(ServerPlayer p,LivingEntity x,boolean off){
        Trials11.alternate(p,x,off);
        if(!AtlasPoints.canUse(p)||!has(p,CADENCE))return;
        Meter m=meter(p);long t=now(p);
        if(m.action!=0||m.guard>t)return;
        int n=m.foe==x&&m.left!=off&&m.weapon==p.getMainHandItem()&&m.off==p.getOffhandItem()&&m.chain>=t?
            Math.min(6,m.touches+1):1;
        if(n==1){m.step=null;m.dance=0;}
        m.weapon=p.getMainHandItem();m.off=p.getOffhandItem();m.foe=x;m.left=off;m.chain=t+40;
        count(p,m,n);
        if(n>=4)ChapterFX.hit(p,CADENCE,x);
    }
    static boolean cast(ServerPlayer p,int id,int side){
        Meter m=meter(p);long t=now(p);
        if(p.isUsingItem()||!Shadow.blade(p))return Mastery.reject(p,"Возьмите меч");
        if(id==WILD||id==REDSPIN){
            if(wild(p))return Mastery.reject(p,"Неистовство уже действует");
            int need=id==WILD?40:60;
            if(m.rage<need)return Mastery.reject(p,"Ярость · "+m.rage+" / "+need);
            if(id==WILD){
                rage(p,m,-40);m.wild=t+100;m.anger=p.getMainHandItem();speed(p,true);
                ChapterFX.at(p,id,ChapterFX.AURA,p.position(),100,1);
            }else{
                var h=net.bettercombat.logic.PlayerAttackHelper.getCurrentAttack(p,0);
                if(!Heavy.blade(h)&&!p.getMainHandItem().is(Pierce.CLAYMORE.get()))return Mastery.reject(p,"Нужен тяжёлый меч");
                m.power=Melee.base(p)*(.4+.01*m.rage);rage(p,m,-100);
                start(p,m,id,null);Whirl.signal(p,2);
                ChapterFX.at(p,id,ChapterFX.CIRCLE,p.position(),19,30);
            }
            return true;
        }
        if(!Cross.armed(p))return Mastery.reject(p,"Нужны два клинка");
        if(id==CROSS){
            m.guard=t+8;m.weapon=p.getMainHandItem();m.off=p.getOffhandItem();m.answer=0;
            ChapterFX.at(p,CROSS,ChapterFX.GUARD,p.position(),8,0);return true;
        }
        int need=id==DANCE?4:6;
        if(m.touches<need||m.chain<t||m.foe==null||!Melee.valid(p,m.foe)||m.weapon!=p.getMainHandItem()||m.off!=p.getOffhandItem())
            return Mastery.reject(p,"Касания · "+m.touches+" / "+need);
        if(id==DANCE){
            if(side==0)return Mastery.reject(p,"Удерживайте направление шага");
            m.step=Vec3.directionFromRotation(0,p.getYRot()-90*side).scale(rankOf(p,DANCE)==1?1:1.5);
            m.dance=t+40;return true;
        }
        if(id==SPIRAL){
            var v=m.foe;
            if(!inArc(p,v))return Mastery.reject(p,"Подойдите к цели серии");
            count(p,m,0);Rhythm.reset(p,Melee.state(p));start(p,m,id,v);return true;
        }
        return false;
    }
    static boolean inArc(ServerPlayer p,LivingEntity x){
        if(x==null||!Melee.valid(p,x)||!x.isPickable()||x.getBoundingBox().distanceToSqr(p.getEyePosition())>9)return false;
        Vec3 v=x.getBoundingBox().getCenter().subtract(p.getEyePosition());
        return v.normalize().dot(p.getLookAngle())>.45&&Melee.clear(p,p.getEyePosition().add(0,-.26,0),x.getBoundingBox().getCenter());
    }
    static void step(ServerPlayer p){
        Meter m=map.get(p);
        if(m==null||m.dance<now(p)||m.step==null||m.touches<4)return;
        Vec3 shift=m.step;m.step=null;m.dance=0;
        var to=Aim.floor(p,p.position().add(shift),.5,.5);
        if(to==null||!Aim.corridor(p,to)||!Cross.armed(p)||p.getPersistentData().getLong("fwSharedDashUntil")>now(p))return;
        count(p,m,m.touches-1);m.origin=p.position();m.end=to;m.movement=now(p);
        p.getPersistentData().putLong("fwSharedDashUntil",now(p)+10);
        ChapterFX.send(p,DANCE,ChapterFX.STEP,p,7,0,m.origin,to);
    }
    static boolean second(ServerPlayer p){
        var m=map.get(p);if(m==null||m.action!=SPIRAL)return false;
        long age=now(p)-m.started;
        if(age>=7&&age<14&&!m.follow){
            m.follow=true;
            ChapterFX.send(p,SPIRAL,ChapterFX.SWING,m.focus,(int)(19-age),-1,p.position(),p.position().add(m.face));
        }
        return true;
    }
    static void start(ServerPlayer p,Meter m,int id,LivingEntity x){
        m.action=id;m.focus=x;m.started=now(p);m.landed=m.follow=false;m.struck.clear();
        m.weapon=p.getMainHandItem();m.off=p.getOffhandItem();m.face=Steel.face(p);
        p.resetAttackStrengthTicker();
        ChapterFX.send(p,id,ChapterFX.SWING,x,id==REDSPIN?20:id==SPIRAL?11:8,id==RIPOSTE?-1:1,p.position(),p.position().add(m.face));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void parry(LivingIncomingDamageEvent event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        var m=map.get(p);var src=event.getSource();
        if(m==null||m.guard<=now(p)||event.getAmount()<=0||!Cross.armed(p)||!has(p,CROSS)||!AtlasPoints.canUse(p)
             ||!assault(p,src)||src.getDirectEntity()!=src.getEntity()||
            !(src.is(DamageTypes.PLAYER_ATTACK)||src.is(DamageTypes.MOB_ATTACK)||src.is(DamageTypes.MOB_ATTACK_NO_AGGRO))
             ||!(src.getEntity() instanceof LivingEntity x)||m.weapon!=p.getMainHandItem()||m.off!=p.getOffhandItem())return;
        var dir=x.position().subtract(p.position()).multiply(1,0,1).normalize();
        if(dir.dot(Steel.face(p))<.46||x.distanceToSqr(p)>20||!p.hasLineOfSight(x))return;
        event.setCanceled(true);m.guard=0;m.attacker=x;m.answer=now(p)+20;
        m.chain=now(p)+40;Melee.state(p).chain=m.chain;
        ChapterFX.hit(p,CROSS,x);p.level().playSound(null,p.blockPosition(),SoundEvents.SHIELD_BLOCK,SoundSource.PLAYERS,.7f,1.67f);
    }
    @SubscribeEvent(priority=EventPriority.HIGH) public static void counter(AttackEntityEvent event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        var m=map.get(p);if(m==null)return;
        if(busy(p)){event.setCanceled(true);return;}
        if(m.answer<=now(p)||Loadout.get(p,3)!=RIPOSTE||!Mastery.free(p)||!Mastery.afford(p,RIPOSTE)
            ||!Cross.armed(p)||!inArc(p,m.attacker)||event.getTarget()!=m.attacker)return;
        event.setCanceled(true);m.answer=0;Mastery.pay(p,RIPOSTE);start(p,m,RIPOSTE,m.attacker);
    }
    static boolean cut(ServerPlayer p,Meter m,LivingEntity x,boolean off,double raw){
        boolean pair=off&&m.landed&&m.focus==x&&x.getLastHurtByMob()==p;
        int old=x.invulnerableTime;
        var s=Melee.state(p);boolean before=s.special;
        s.special=true;
        try{
            if(pair)x.invulnerableTime=0;
            ItemStack item=off?m.off:m.weapon;
            if(!Infusion.damage(p,x,item,(float)raw))return false;
            item.hurtAndBreak(1,p,off?EquipmentSlot.OFFHAND:EquipmentSlot.MAINHAND);
            ChapterFX.hit(p,m.action,x);m.landed=true;return true;
        }finally{if(pair)x.invulnerableTime=Math.max(old,x.invulnerableTime);s.special=before;}
    }
    static void tick(ServerPlayer p,long t){
        Meter m=map.get(p);if(m==null)return;
        if(m.wild!=0&&(!wild(p)||!has(p,WILD))){
            m.wild=0;speed(p,false);ChapterFX.at(p,WILD,ChapterFX.END,p.position(),1,0);
        }
        if(m.rage>0&&t>=m.decay){rage(p,m,-10);m.decay=t+20;}
        if(m.guard>0&&(m.guard<=t||!Cross.armed(p)||p.getMainHandItem()!=m.weapon||p.getOffhandItem()!=m.off)){
            m.guard=0;m.stumble=t+14;count(p,m,0);Rhythm.reset(p,Melee.state(p));
            ChapterFX.at(p,CROSS,ChapterFX.BREAK,p.position(),14,0);
        }
        if(m.touches>0&&(m.chain<t||!Cross.armed(p)||m.foe==null||!m.foe.isAlive()||m.foe.distanceToSqr(p)>36||
            m.weapon!=p.getMainHandItem()||m.off!=p.getOffhandItem()||!p.hasLineOfSight(m.foe)))count(p,m,0);
        if(m.end!=null){
            double f=Math.clamp((t-m.movement+1)/4.,0,1);
            Vec3 spot=m.origin.lerp(m.end,f*f*(3-2*f));
            if(p.position().distanceToSqr(spot)<1&&Aim.corridor(p,spot))
                p.connection.teleport(spot.x,spot.y,spot.z,p.getYRot(),p.getXRot());
            else m.end=null;
            if(f>=1)m.end=null;
        }
        if(m.action==0)return;
        int age=(int)(t-m.started);
        if(!has(p,m.action)||m.weapon!=p.getMainHandItem()||p.isUsingItem()||p.isPassenger()||
            (m.action!=REDSPIN&&(m.off!=p.getOffhandItem()||!Cross.armed(p)))){
            if(m.action==REDSPIN)Whirl.signal(p,0);m.action=0;return;
        }
        if(m.action==REDSPIN){
            if(age==10)Mastery.sound(p,DANCE);
            if(age>=11&&age<=16)for(var x:p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(3,1,3))){
                if(x==p||m.struck.contains(x.getId())||Math.abs(x.getY(.55)-p.getY(.55))>1.54||
                    !Melee.valid(p,x)||!x.isPickable()||Melee.floorGap(p.position(),x)>9)continue;
                Vec3 dir=x.position().subtract(p.position()).multiply(1,0,1).normalize();
                double arc=(Math.atan2(m.face.cross(dir).y*(p.getMainArm()==HumanoidArm.RIGHT?-1:1),m.face.dot(dir))+1.24+2*Math.PI)%(2*Math.PI)/(2*Math.PI);
                if(arc>Whirl.phase(age))continue;
                m.struck.add(x.getId());if(m.weapon.isEmpty())break;
                cut(p,m,x,false,m.power);
            }
            if(age>=20)m.action=0;
        }else if(m.action==SPIRAL){
            if(age==6||age==14&&m.follow){
                boolean left=age==14;
                if(inArc(p,m.focus))cut(p,m,m.focus,left,.85*(left?Melee.other(p):Melee.base(p)));
                Mastery.sound(p,DANCE);
            }
            if(age==7){ChapterFX.local(p,SPIRAL,ChapterFX.HINT,7,1);p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.6f,1.9f);}
            if(age>=19||age>=14&&!m.follow)m.action=0;
        }else if(m.action==RIPOSTE){
            if(age==4&&inArc(p,m.focus)&&cut(p,m,m.focus,true,1.1*Melee.other(p))){
                count(p,m,m.foe==m.focus?Math.min(6,m.touches+1):1);m.foe=m.focus;m.left=true;m.chain=t+40;
            }
            if(age>=8)m.action=0;
        }
    }
}
