package fw.aware;

import static fw.aware.NorthArms.*;
import static fw.aware.Chapters.*;
import static fw.aware.Signatures.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import northatlas.AtlasPoints;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionContents;
import static net.minecraft.world.effect.MobEffects.*;

@EventBusSubscriber(modid="frosteye")
public final class ForgeMelee {
    static void speed(ServerPlayer p,boolean on){
        Melee.modifier(p,Attributes.ATTACK_SPEED,"thaw",on?.13:0,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
    static void prime(ServerPlayer p,int delay,boolean off){
        if(off)return;
        int i=wield(p);
        if(i==0)return;
        var s=state(p);
        if(p.getAttackStrengthScale(.5f)>=.91f)s.full=now(p)+Math.clamp(delay,1,25)+3;
        if(i==12&&Cloak.active.containsKey(p))s.hidden=now(p)+Math.clamp(delay,1,20)+3;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void before(AttackEntityEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&e.getTarget() instanceof LivingEntity)prime(p,1,false);
    }
    static void injury(LivingEntity x,long t,int ticks){
        var d=x.getPersistentData();
        if(d.getLong("fwBleed")<=t)d.putLong("fwBleedAt",t);
        d.putLong("fwBleed",Math.max(d.getLong("fwBleed"),t+ticks));
    }
    static void charge(State s,int i,int max){
        if(s.count[i]>=max)return;
        if(++s.count[i]==max)full(s.p,i,max);
        else mark(s.p,s.p,i,CHARGE,s.count[i]);
    }
    static void dose(ServerPlayer p,int u){
        ItemStack s=wield(p)==4?p.getMainHandItem():Atelier.find(p,4);
        if(s.isEmpty()||!user(p)||!usable(p,s,4))return;
        var q=state(p);long t=now(p);
        int a=q.until[4]>t?q.aux[4]&15:0,b=q.solution2>t?q.aux[4]>>4:0;
        if(empowered(p,s)&&a!=0&&u!=a){b=a;q.solution2=q.until[4];}
        if(!empowered(p,s)||b==u)b=0;
        q.aux[4]=u|(b<<4);q.until[4]=t+400;
        mark(p,p,4,ALTER,u);chime(p,SoundEvents.BOTTLE_FILL,1.51f);
    }
    @SubscribeEvent public static void drink(LivingEntityUseItemEvent.Finish e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!e.getItem().is(Items.POTION))return;
        var content=e.getItem().get(DataComponents.POTION_CONTENTS);if(content==null)return;
        for(var effect:content.getAllEffects()){
            var k=effect.getEffect();
            if(k.is(HEAL)||k.is(REGENERATION))dose(p,1);
            else if(k.is(MOVEMENT_SPEED))dose(p,2);
            else if(k.is(FIRE_RESISTANCE))dose(p,3);
            else if(k.is(DAMAGE_BOOST))dose(p,4);
        }
    }
    static void elixir(ServerPlayer p,int i){
        switch(i){case 0->dose(p,3);case 1->dose(p,2);case 3->dose(p,1);case 5->dose(p,4);}
    }
    static boolean hasDose(State s,int n){
        return s.until[4]>now(s.p)&&(s.aux[4]&15)==n||s.solution2>now(s.p)&&(s.aux[4]>>4)==n;
    }
    static void edge(ServerPlayer p){
        if(wield(p)!=3)return;
        var s=state(p);s.armed=now(p);s.until[3]=s.armed+240;s.count[3]=1;full(p,3,1);
    }
    static void quiet(ServerPlayer p,LivingEntity x){
        if(!Aim.enemy(p,x)||Crush.fixed(x))return;
        if(x instanceof ServerPlayer victim){
            var m=Magic.active.get(victim);
            if(m!=null&&m.cast!=null)m.breakCast();
            var o=Oaths.of(victim);
            o.silence=Math.max(o.silence,now(p)+40);
            Codex.data(victim).putLong("global",Math.max(o.silence,Codex.data(victim).getLong("global")));
            Cloak.msg(victim,"Молчание · 2 с");
        }else{
            if(x instanceof Trials11.Voice v)v.frosteye$windup(true);
            x.addEffect(new MobEffectInstance(WEAKNESS,40,0),p);
            state(p).later(1,()->suppress(p,x,now(p)+39));
        }
        mark(p,x,3,END,0);
    }
    static void suppress(ServerPlayer p,LivingEntity x,long stop){
        if(!Aim.enemy(p,x)||now(p)>=stop||!(x instanceof Trials11.Voice caster))return;
        if(caster.frosteye$windup(false)>0)caster.frosteye$windup(true);
        state(p).later(2,()->suppress(p,x,stop));
    }
    static void rune(ServerPlayer p,int gr){
        if(wield(p)!=13||(gr!=1&&gr!=2))return;
        var s=state(p);if(s.count[13]>=3)return;
        if(gr==1)s.aux[13]|=1<<s.count[13];
        else s.aux[13]&=~(1<<s.count[13]);
        charge(s,13,3);
    }
    static void mirror(State s){
        var p=s.p;
        if(!p.onGround()||p.isPassenger()||!room(p,p.position())||cooldown(p,12)>0)return;
        if(s.doubleBody!=null)s.doubleBody.discard();
        var body=Eidolon.make(Magic.of(p),COPY,p.position(),60,null);
        if(body==null)return;
        body.course=Vec3.ZERO;
        body.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(p.getMainHandItem().getItem()));
        body.setDropChance(EquipmentSlot.MAINHAND,0);
        s.later(3,()->{if(body.isAlive()&&!body.isRemoved())body.swing(InteractionHand.MAIN_HAND,true);});
        for(EquipmentSlot slot:new EquipmentSlot[]{EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET}){
            var it=p.getItemBySlot(slot);if(!(it.getItem() instanceof ArmorItem))continue;
            var worn=new ItemStack(it.getItem());
            if(it.has(DataComponents.TRIM))worn.set(DataComponents.TRIM,it.get(DataComponents.TRIM));
            if(it.has(DataComponents.DYED_COLOR))worn.set(DataComponents.DYED_COLOR,it.get(DataComponents.DYED_COLOR));
            body.setItemSlot(slot,worn);body.setDropChance(slot,0f);
        }
        s.doubleBody=body;s.until[12]=now(p)+60;s.count[12]=1;mark(p,body,12,CHARGE,0);
    }
    static void pair(ServerPlayer p,LivingEntity x,boolean off){
        if(!twins(p)||!user(p)||!Aim.enemy(p,x))return;
        var s=state(p);int raw=id(p.getItemInHand(off?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND));
        long t=now(p);if(s.last[11]==t)return;
        if(s.partner!=x||s.until[11]<t||s.twin==raw){s.count[11]=0;s.aux[11]=0;}
        boolean ruptured=raw==22&&s.aux[11]==1;
        s.last[11]=t;s.partner=x;s.twin=raw;s.until[11]=t+40;
        s.aux[11]=raw==11?1:0;
        int strikes=++s.count[11];mark(p,x,11,IMPACT,raw);
        if(ruptured)harm(p,x,1.25);
        if(strikes<6)return;
        s.count[11]=s.aux[11]=0;s.partner=null;
        if(cooldown(p,11)>0)return;
        mark(p,x,11,CAST,6);harm(p,x,4);delay(p,11,100);
        chime(p,SoundEvents.PLAYER_ATTACK_SWEEP,1.24f);
        if(empowered(p,p.getMainHandItem())){
            Melee.energy(p,Math.min(100,Melee.energy(p)+12));Signatures.speed(p,60);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void guard(LivingShieldBlockEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!e.getBlocked()||!e.getOriginalBlock()||e.getBlockedDamage()<=0||
            !usable(p,p.getUseItem(),5)||!(e.getDamageSource().getEntity() instanceof LivingEntity x)||!Aim.enemy(p,x)||!user(p))return;
        var s=state(p);if(s.lastBlock==now(p))return;s.lastBlock=now(p);
        charge(s,5,3);mark(p,x,5,IMPACT,s.count[5]);
    }
    @SubscribeEvent(priority=EventPriority.HIGH) public static void hit(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0||!(e.getSource().getDirectEntity() instanceof ServerPlayer p)||
            !e.getSource().is(DamageTypes.PLAYER_ATTACK)||!user(p))return;
        int i=wield(p);if(i==0||i==11||plan(i).gun()||i==5||i==7||i==20)return;
        var m=Melee.state(p);if(m.special)return;
        var x=e.getEntity();if(!Melee.opponent(x)||Aim.allied(p,x)||x==p||p.distanceToSqr(x)>42)return;
        State s=state(p);long t=now(p);
        if(s.lastHit==t)return;
        boolean strong=s.full>=t||p.getAttackStrengthScale(.5f)>=.91f;
        s.lastHit=t;s.full=-1;
        mark(p,x,i,IMPACT,strong?1:0);
        boolean plus=empowered(p,p.getMainHandItem());
        switch(i){
            case 1->{
                if(x.getPersistentData().getLong("fwBleed")>t&&s.last[1]+6<=t){s.last[1]=t;charge(s,1,3);}
                if(strong&&x.isAlive())injury(x,t,91);
            }
            case 3->{
                if(strong&&s.count[3]>0&&s.armed<t&&s.until[3]>t){s.count[3]=0;quiet(p,x);}
            }
            case 4->{
                if(s.last[4]+9>t)return;s.last[4]=t;
                if(hasDose(s,1))heal(p,Math.min(1.25f,e.getNewDamage()*.22f));
                if(hasDose(s,3)&&!x.fireImmune())x.igniteForSeconds(3);
                if(hasDose(s,4)){harm(p,x,Math.min(1.6,x.getArmorValue()*.13));stagger(p,x,25);}
            }
            case 6->{
                int rage=Blades11.meter(p).rage;
                if(rage>=75)injury(x,t,92);
                if(rage>=50&&s.last[6]+16<=t){
                    s.last[6]=t;for(var q:Aim.around(p,x.position(),2.42,5,x))
                        if(Aim.sees(p,q,5.25))harm(p,q,Math.min(4,e.getNewDamage()*.38));
                    mark(p,x,6,TRACE,rage);
                }
            }
            case 8->{
                if(strong&&s.count[8]>0&&s.last[8]+14<=t){s.count[8]--;s.last[8]=t;heat(p,1,false);}
            }
            case 12->{if(s.hidden>=t){s.hidden=-1;mirror(s);}}
            case 14->{
                if(s.last[14]+18<=t){
                    s.last[14]=t;var n=info(p.getMainHandItem());jewel(p,x,n.getInt("stone0"),plus);
                    if(has(p,MASTERWORK))jewel(p,x,n.getInt("stone1"),plus);
                }
            }
            case 17->{if(!x.fireImmune()){x.igniteForSeconds(2);ForgeLore.fire(p,x);}}
        }
    }
    @SubscribeEvent(priority=EventPriority.LOW) public static void amethyst(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0||!(e.getEntity() instanceof ServerPlayer p)||wield(p)!=14||!user(p)||
            !(e.getSource().getEntity() instanceof LivingEntity foe)||!Aim.enemy(p,foe)||
            DefenseDamage.kind(e.getSource())!=northatlas.DefenseSkills.SPELL)return;
        var held=p.getMainHandItem();var n=info(held);
        if(n.getInt("stone0")!=3&&(!has(p,MASTERWORK)||n.getInt("stone1")!=3))return;
        var s=state(p);long t=now(p);
        if(s.until[14]>t||foe.distanceToSqr(p)>48*48||!p.hasLineOfSight(foe))return;
        float returned=empowered(p,held)?Math.min(5,e.getNewDamage()*.3f):Math.min(3,e.getNewDamage()*.2f);
        // R11 classifies thorns as RETURN, so two reflective hammers can never bounce indefinitely.
        s.until[14]=t+18;
        if(foe.hurt(p.damageSources().thorns(p),returned)){
            scene(p,foe,14,REPEAT,3,14,Omen.middle(p),Omen.middle(foe));
            chime(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.51f);
        }
    }
    static void jewel(ServerPlayer p,LivingEntity x,int j,boolean plus){
        switch(j){
            case 1->harm(p,x,Math.min(plus?3:2,x.getArmorValue()*(plus?.17:.12)));
            case 2->{
                ItemStack worst=p.getMainHandItem();
                for(var item:p.getArmorSlots())if(item.isDamaged()&&item.getDamageValue()>worst.getDamageValue())worst=item;
                if(worst.isDamaged())worst.setDamageValue(Math.max(0,worst.getDamageValue()-(plus?3:2)));
            }
            case 3->{return;} // Defensive socket, it answers an incoming spell.
            case 4->{if(!x.fireImmune())x.igniteForSeconds(plus?4:2);}
            default->{return;}
        }
        mark(p,x,14,TRACE,j);
    }
    static boolean set(ServerPlayer p,boolean remove){
        ItemStack h=p.getMainHandItem(),off=p.getOffhandItem();var n=info(h);int a=n.getInt("stone0"),b=n.getInt("stone1");
        if(remove){
            int old=b>0?b:a;
            if(old==0)return reject(p,"В оправе нет камней");
            if(p.getInventory().getFreeSlot()<0&&p.getInventory().getSlotWithRemainingSpace(new ItemStack(stone(old)))<0)
                return reject(p,"Освободи место в инвентаре");
            modify(h,k->k.remove(b>0?"stone1":"stone0"));
            Workshop.give(p,new ItemStack(stone(old)));mark(p,p,14,ALTER,0);
        }else{
            int gem=0;for(int k=1;k<=4;k++)if(Alchemy.plain(off,stone(k)))gem=k;
            if(gem==0)return reject(p,"Во вторую руку — алмаз, изумруд, аметист или кузнечный рубин");
            if(a>0&&(b>0||!has(p,MASTERWORK)))return reject(p,"Гнездо занято. Извлеки камень в приседе");
            if(gem==a)return reject(p,"Для второго гнезда выбери другой камень");
            int j=gem;modify(h,k->k.putInt(a==0?"stone0":"stone1",j));off.shrink(1);mark(p,p,14,ALTER,j);
        }
        chime(p,SoundEvents.AMETHYST_BLOCK_RESONATE,1.24f);p.inventoryMenu.broadcastChanges();return true;
    }
    static void heat(ServerPlayer p,int n,boolean ring){
        var at=p.position();var v=face(p);double range=ring?2.54+.77*n:3.34;
        for(var x:Aim.around(p,at,range,10,null)){
            var dir=x.position().subtract(at).normalize();
            if(ring||dir.dot(v)>.51){
                harm(p,x,ring?1.32*n:1.75);shove(p,x,dir,.37+.15*n,.11);
                if(ring&&n==3&&!x.fireImmune())x.igniteForSeconds(2);
            }
        }
        scene(p,null,8,ring?FIELD_FX:CAST,n,17,at,at.add(v.scale(range)));
        chime(p,SoundEvents.FIRECHARGE_USE,1.26f);
    }
    static boolean ram(ServerPlayer p,boolean plus){
        var s=state(p);
        if(!Guard.active(p)||!usable(p,p.getUseItem(),5))return reject(p,"Удерживай «Северные врата» в блоке");
        if(s.count[5]<3)return reject(p,"Заблокируй ещё "+(3-s.count[5])+" удара");
        Vec3 at=p.position(),v=face(p);var to=end(p,3.2);
        if(at.distanceToSqr(to)<.45)return reject(p,"Нет места для тарана");
        boolean keep=Oaths.of(p).keep>now(p);
        var hits=sweep(p,at.add(0,.76,0),to.add(0,.76,0),keep?1.61:.93,6);
        for(var x:hits){
            var box=x.getBoundingBox().move(v.scale(1.05)).deflate(.05);
            boolean wall=!p.level().noCollision(x,box);
            harm(p,x,(wall?5.5:3.5)+(keep?1:0));shove(p,x,v,.83,.15);
            if(wall)mark(p,x,5,END,1);
        }
        s.count[5]=0;delay(p,5,160);
        p.push(v.x*.75,.093,v.z*.75);p.hurtMarked=true;
        if(plus)protection(p,100);
        scene(p,null,5,CAST,keep?1:0,16,at,to);
        chime(p,SoundEvents.IRON_TRAPDOOR_CLOSE,.69f);return true;
    }
    static void split(ServerPlayer p,Vec3 at,Vec3 to,int n){
        if(!room(p,at)||!room(p,to))return;
        var a=at.add(0,.65,0);var b=line(p,a,to.add(0,.65,0));
        for(var x:sweep(p,a,b,1.15,10)){
            harm(p,x,n==0?7:3);
            if(n==0){injury(x,now(p),91);shove(p,x,b.subtract(a),.31,.27);}
        }
        scene(p,null,6,n==0?CAST:REPEAT,n,21,at,to);chime(p,SoundEvents.GENERIC_EXPLODE.value(),n==0?.79f:1.32f);
    }
    static boolean bell(State s,boolean plus){
        var p=s.p;var o=Oaths.of(p);
        if(o.glow<=now(p)||o.sparks<3)return reject(p,"Нужны три искры Обета");
        var at=ground(p,12);if(at==null)return reject(p,"Посмотри на землю или на врага");
        Oaths.spend(p,o);delay(p,9,260);
        for(int k=0;k<(plus?4:3);k++){
            int n=k;
            s.later(1+12*n,()->{
                if(!room(p,at))return;
                if(n==2)protection(p,80);
                else for(var foe:Aim.around(p,at,3.75,10,null)){
                    if(n==0)harm(p,foe,5);
                    if(n==1)slow(p,foe,41);
                    if(n==3){stagger(p,foe,40);harm(p,foe,1.5);}
                }
                p.level().playSound(null,BlockPos.containing(at),SoundEvents.BELL_BLOCK,SoundSource.PLAYERS,.74f,.79f+.176f*n);
                scene(p,null,9,FIELD_FX,n,16,at,at.add(0,3,0));
            });
        }
        return true;
    }
    static boolean release(State s,boolean plus){
        var p=s.p;
        if(s.count[13]<3)return reject(p,"Активируй руны ещё "+(3-s.count[13])+" раз");
        int types=s.aux[13]&7,n=Integer.bitCount(types);
        var origin=p.position();var a=p.getEyePosition();var v=p.getLookAngle();
        var end=line(p,a,a.add(v.scale(n==0?10:7)));
        if(n==3){
            for(var x:Aim.around(p,origin,5,9,null)){
                var d=x.position().subtract(origin);if(d.normalize().dot(face(p))<.29)continue;
                harm(p,x,4.5);shove(p,x,d,.71,.12);slow(p,x,36);
            }
            scene(p,null,13,CAST,3,16,origin,origin.add(face(p).scale(5)));
        }else if(n==0){
            for(var x:sweep(p,a,end,.47,7))harm(p,x,6.1);
            scene(p,null,13,CAST,0,13,a,end);
        }else if(n==2){
            var target=Aim.pick(p,8,false,.4);Vec3 at=target==null?ground(p,8):target.position();
            if(!room(p,at))return reject(p,"Наведи клинок на землю или врага");
            for(var x:Aim.around(p,at,3.17,8,null)){harm(p,x,5.6);shove(p,x,x.position().subtract(at),.3,.14);}
            scene(p,target,13,CAST,2,18,at,at.add(0,3,0));
        }else{
            for(int j=0;j<3;j++){
                int k=j;
                s.later(1+k*4,()->{
                    var tip=line(p,a,end);
                    for(var x:sweep(p,a,tip,.86,6))harm(p,x,2.13);
                    scene(p,null,13,k==0?CAST:REPEAT,10+k,12,a,tip);
                });
            }
        }
        s.count[13]=plus?1:0;s.aux[13]=plus?(types>>2)&1:0;
        delay(p,13,120);chime(p,SoundEvents.AMETHYST_BLOCK_BREAK,1.22f);return true;
    }
    static boolean action(State s,int i,boolean plus,boolean alternate){
        var p=s.p;long t=now(p);
        switch(i){
            case 1->{
                if(s.count[1]<3)return reject(p,"Ударь кровоточащего врага • "+s.count[1]+"/3");
                if(!Tincture.bleeding(p)&&p.getHealth()>=p.getMaxHealth())return reject(p,"Ты здоров. Колба остаётся полной");
                Tincture.stopBlood(p);heal(p,4);s.count[1]=0;delay(p,1,180);
                if(plus)p.addEffect(new MobEffectInstance(REGENERATION,80,0));
                mark(p,p,1,CAST,plus?1:0);chime(p,SoundEvents.BOTTLE_FILL,1.13f);
            }
            case 3->{
                if(!plus)return reject(p,"Дуга открывается после пробуждения. Сейчас нужен сильный удар");
                if(s.count[3]==0||s.until[3]<=t)return reject(p,"Прерви подготовку заклинания");
                var a=p.getEyePosition();var b=line(p,a,a.add(p.getLookAngle().scale(7)));
                for(var foe:sweep(p,a,b,.56,4)){quiet(p,foe);harm(p,foe,3.5);}
                s.count[3]=0;delay(p,3,140);scene(p,null,3,CAST,1,13,a,b);chime(p,SoundEvents.PLAYER_ATTACK_SWEEP,.72f);
            }
            case 4->{
                if(!hasDose(s,2))return reject(p,"Для выпада выпей зелье скорости или эликсир бодрости");
                Vec3 a=p.position(),b=end(p,3.6),v=face(p);
                if(a.distanceToSqr(b)<.84||!Aim.corridor(p,b))return reject(p,"Путь закрыт");
                for(var foe:sweep(p,a.add(0,.88,0),b.add(0,.88,0),.55,3))harm(p,foe,4);
                p.push(v.x*.98,.13,v.z*.98);p.hurtMarked=true;delay(p,4,125);
                scene(p,null,4,CAST,2,13,a,b);chime(p,SoundEvents.PLAYER_ATTACK_SWEEP,1.48f);
            }
            case 5->{return ram(p,plus);}
            case 6->{
                var m=Blades11.meter(p);
                if(m.rage<100)return reject(p,"Ярость • "+m.rage+"/100");
                var a=p.position();var b=end(p,7.2);
                if(!room(p,a)||!p.onGround()||b.distanceToSqr(a)<.89)return reject(p,"Перед тобой нужна открытая земля");
                Blades11.rage(p,m,-100);delay(p,6,200);split(p,a,b,0);
                if(plus)s.later(11,()->split(p,a,b,1));
            }
            case 8->{
                if(!plus)return reject(p,"Ударь с полного замаха, чтобы выпустить волну тепла");
                int n=s.count[8];if(n<1)return reject(p,"Накопи тепло в пути или у своего костра");
                s.count[8]=0;delay(p,8,180);heat(p,n,true);
                Alchemy.state(p).putLong("soupHeat",Math.max(Alchemy.state(p).getLong("soupHeat"),t+200*n));p.setTicksFrozen(0);
            }
            case 9->{return bell(s,plus);}
            case 11->{return reject(p,"Чередуй попадания двумя клинками по одному врагу");}
            case 12->{
                var x=s.doubleBody;
                if(!Aim.live(p,x)||s.until[12]<=t)return reject(p,"Ударь из маскировки, чтобы оставить двойника");
                Vec3 a=p.position(),b=x.position();
                if(a.distanceToSqr(b)>81||!Aim.corridor(p,b)||!Melee.clear(p,p.getEyePosition(),x.getEyePosition()))
                    return reject(p,"Между тобой и двойником нет свободного пути");
                x.teleportTo(a.x,a.y,a.z);
                p.connection.teleport(b.x,b.y,b.z,p.getYRot(),p.getXRot());s.doubleBody=null;s.count[12]=0;
                s.later(10,x::discard);
                if(plus){Signatures.speed(p,60);p.addEffect(new MobEffectInstance(INVISIBILITY,60,0,false,false,true));}
                delay(p,12,240);scene(p,x,12,CAST,0,16,a,b);chime(p,SoundEvents.ILLUSIONER_MIRROR_MOVE,1.3f);
            }
            case 13->{return release(s,plus);}
            case 14->{return set(p,alternate);}
            default->{return false;}
        }
        return true;
    }
    static void step(State s,long t){
        var p=s.p;int i=s.main;
        if(s.until[3]<=t)s.count[3]=0;
        if(s.until[4]<=t)s.aux[4]=0;else if(s.solution2<=t)s.aux[4]&=15;
        if(s.until[11]<t||!twins(p)||!Aim.live(p,s.partner)){s.count[11]=s.aux[11]=0;s.partner=null;}
        if(s.doubleBody!=null&&(!Aim.live(p,s.doubleBody)||s.until[12]<=t)){
            s.doubleBody.discard();s.doubleBody=null;s.count[12]=0;
        }
        boolean active=i==6&&Blades11.meter(p).rage>=25;
        if(s.rageSpeed!=active){speed(p,active);s.rageSpeed=active;}
        if(i==8){
            if(s.travelled!=null&&!p.isPassenger()&&!p.getAbilities().flying){
                double length=s.travelled.subtract(p.position()).horizontalDistance();
                // A motion packet can clear onGround before this tick. Count only real support at the feet.
                if(length>.025&&length<.85&&(p.onGround()||!p.level().noCollision(p,p.getBoundingBox().deflate(.031,.01,.031).move(0,-.076,0))))
                    s.steps+=length;
            }
            s.travelled=p.position();
            if(p.tickCount%20==0&&s.count[8]<3&&p.level().dimension()==Level.OVERWORLD&&Camp.resting(p,t)){
                var site=Camp.book(p).sites.get(p.getUUID());
                if(site!=null&&site.center().distanceToSqr(p.position())<64){
                    var at=Camp.fire(p,site);
                    if(at!=null&&p.distanceToSqr(at.getCenter())<16&&Melee.clear(p,p.getEyePosition(),at.getCenter().add(0,.5,0)))
                        s.steps+=8;
                }
            }
            if(s.steps>=18){s.steps-=18;charge(s,8,3);}
        }else s.travelled=null;
    }
}
