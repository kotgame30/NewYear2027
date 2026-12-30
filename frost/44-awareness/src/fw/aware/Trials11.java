package fw.aware;

import fw.tracks.Tracks;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static fw.aware.Pilgrimage.*;
import static fw.aware.Mastery.now;
import static fw.aware.Chapters.*;

@EventBusSubscriber(modid="frosteye")
public final class Trials11 {
    static final class Run {
        final Set<UUID> treated=new HashSet<>(),cured=new HashSet<>(),threats=new HashSet<>(),checked=new HashSet<>();
        final Set<String> biomes=new HashSet<>();
        final List<Vec3> way=new ArrayList<>();
        final Set<Integer> schools=new HashSet<>(),checkedSteps=new HashSet<>();
        final UUID right=UUID.randomUUID(),wrong=UUID.randomUUID();
        int slot,spell,combo,school;
        String gear,biome;boolean smith,hand,off,poked,meal;
        long expires,recover,started,lock,dodge,night=-1,first=-1,when;
        LivingEntity caster,duel;
        ItemStack weapon;
        Firearms.Shot round;
        Vec3 post,side,origin;
        BlockPos fire,door;
        Projectile arrow;
        final List<AbstractArrow> quiver=new ArrayList<>();
        final Map<Eidolon,Awareness.Watch> patrol=new IdentityHashMap<>();
    }
    static Trial active(ServerPlayer p,int id){
        var q=trials.get(p);return q!=null&&q.id==id&&q.progress<99&&q.until>=now(p)?q:null;
    }
    static int goal(int id){return switch(id){case 9,12,17,18->3;case 15->4;default->2;};}
    static boolean fail(ServerPlayer p,String text){say(p,"§e"+text);return false;}
    static boolean begin(ServerPlayer p,Trial q){
        var m=Magic.of(p);Vec3 front=Steel.face(p),side=front.cross(NorthIce.Y);
        var r=q.run;
        switch(q.id){
            case 9 -> {
                for(int sign:new int[]{1,-1}){
                    var at=Aim.floor(p,p.position().add(front.scale(1.7)).add(side.scale(sign*1.25)),1,2);
                    if(!Pilgrimage.guide(q,m,at))return fail(p,"Найти место для путников не удалось. Освободите три блока впереди.");
                    var ally=q.guides.getLast();ally.setHealth(3);
                    ally.addEffect(new MobEffectInstance(MobEffects.POISON,4000,0,false,true));
                }
            }
            case 10 -> {if(!hasBook(p))return false;}
            case 11 -> {
                var at=Aim.floor(p,p.position().add(front.scale(3.55)),1,2);
                if(!Pilgrimage.guide(q,m,at))return fail(p,"Освободите место для мага перед собой");
                r.recover=m.now()+30;
            }
            case 13 -> {if(!Routes11.snow(p,q))return false;}
            case 14 -> q.until=now(p)+4*24000;
            case 15,16 -> {
                if(q.id==15){
                    var at=Aim.floor(p,p.position().subtract(front.scale(1.65)),1,2);
                    if(!Pilgrimage.guide(q,m,at))return fail(p,"Освободите место позади для раненого");
                    q.guides.getFirst().setHealth(3);
                }
                var where=Aim.floor(p,p.position().add(front.scale(7)),1,2);
                if(where==null||!Melee.clear(p,p.getEyePosition(),where.add(0,1.25,0))||!Pilgrimage.guide(q,m,where))return fail(p,"Для стрелка нужны семь свободных блоков впереди");
                r.recover=m.now()+60;
            }
            case 18 -> {if(!Routes11.patrol(p,q))return false;}
            case 19 -> q.until=now(p)+1200;
        }
        return true;
    }
    static void stop(ServerPlayer p,Trial q){
        for(var arrow:q.run.quiver)if(!arrow.isRemoved())arrow.discard();
        for(var ent:q.run.patrol.entrySet())Awareness.send(ent.getKey(),ent.getValue(),-1);
        if(q.id==13){Tracks.clearTrail(p.serverLevel(),q.run.right);Tracks.clearTrail(p.serverLevel(),q.run.wrong);Tracks.syncSkills(p);}
    }
    static boolean hasBook(ServerPlayer p){
        var inv=p.getInventory();for(int i=0;i<inv.getContainerSize();i++)if(plain(inv.getItem(i)))return true;
        return false;
    }
    static void guide(Eidolon e,Trial q){
        var p=e.m.p;
        if(q.id==18)return;
        if(q.id==15&&e==q.guides.getFirst()&&q.progress>=3){e.pursue(p,1.45);return;}
        e.face(p.position());
    }
    static void tick(ServerPlayer p,Trial q,long t){
        var r=q.run;
        switch(q.id){
            case 10 -> {
                if(!hasBook(p)){say(p,"В инвентаре должна оставаться обычная книга");Pilgrimage.stop(p);return;}
                if(r.hand||t%3!=0)return;
                var gun=p.getMainHandItem();
                if(Firearms.model(gun)==null||!station(p)){r.gear=null;return;}
                String model=Gear11.fittings(gun);
                if(r.gear!=null&&r.slot==p.getInventory().selected&&r.gear.split("\\|",2)[0].equals(model.split("\\|",2)[0])&&!r.gear.equals(model)){
                    r.hand=true;step(p,q,2);
                }
                r.gear=model;r.slot=p.getInventory().selected;
            }
            case 11 -> training(p,q,t);
            case 12 -> {if(q.progress!=0&&t>r.expires){q.progress=0;r.threats.clear();}}
            case 13,14,18 -> Routes11.tick(p,q,t);
            case 15,16 -> range(p,q,t);
            case 17 -> {if(r.combo>0&&t>r.expires)miss(p);}
            case 19 -> {if(r.round!=null&&t-r.round.tick>40){r.round=null;q.progress=0;Cloak.msg(p,"Промах · начните с дальнего попадания");}}
        }
    }
    static boolean station(ServerPlayer p){
        var a=p.blockPosition();
        for(var pos:BlockPos.betweenClosed(a.offset(-3,-2,-3),a.offset(3,2,3)))
            if(Workshop.station(p.level().getBlockState(pos).getBlock())&&p.distanceToSqr(pos.getCenter())<13&&
                Melee.clear(p,p.getEyePosition(),pos.getCenter().add(0,.52,0)))return true;
        return false;
    }
    static void anvil(ServerPlayer p,Trial q,AnvilRepairEvent e){
        if(!q.run.smith&&hasBook(p)&&Melee.sword(e.getLeft())&&e.getOutput().is(e.getLeft().getItem())
            &&e.getOutput().getDamageValue()<e.getLeft().getDamageValue()){
            q.run.smith=true;step(p,q,2);
        }
    }
    static void medic(ServerPlayer p,LivingEntity x,int kind){
        var q=active(p,9);if(q==null||x==p||!Mastery.ally(p,x))return;
        var r=q.run;
        if(kind==3)r.treated.add(x.getUUID());else if(kind==7)r.cured.add(x.getUUID());
        q.progress=Math.min(2,r.treated.size())+(Collections.disjoint(r.cured,r.treated)?0:1);
        if(q.progress==3)reward(p,q);else Cloak.msg(p,"Помощь путникам · "+q.progress+" / 3");
    }
    static void training(ServerPlayer p,Trial q,long t){
        var r=q.run;var x=q.guides.getFirst();
        if(t<r.recover||!p.hasLineOfSight(x)||x.distanceToSqr(p)>144)return;
        if(r.spell==0){
            r.spell=r.schools.contains(Arcana.at(41).school())?58:41;r.when=t+35;
            x.motion(35);ChapterFX.send(p,INSIGHT,ChapterFX.BUILD,x,35,r.spell,x.getEyePosition(),p.getEyePosition());return;
        }
        if(t<r.when)return;
        int id=r.spell;
        ChapterFX.send(p,INSIGHT,ChapterFX.CUT,x,10,id,x.getEyePosition(),p.getEyePosition());
        p.hurt(p.damageSources().indirectMagic(x,x),1.5f);
        r.spell=0;r.recover=t+Math.max(90,Defense.until(p,northatlas.DefenseSkills.NULLIFY)-t+15);
    }
    static int winding(ServerPlayer p,LivingEntity x){
        var q=active(p,11);return q!=null&&q.guides.contains(x)?q.run.spell:0;
    }
    static int remaining(ServerPlayer p){
        var q=active(p,11);return q==null?0:(int)Math.max(0,q.run.when-now(p));
    }
    // Protected enum, public setter. Keep the narrowed access in one uninstantiated bridge.
    public abstract static class Chants extends net.minecraft.world.entity.monster.SpellcasterIllager {
        private Chants(EntityType<? extends net.minecraft.world.entity.monster.SpellcasterIllager> type,net.minecraft.world.level.Level l){super(type,l);}
        public static void reset(net.minecraft.world.entity.monster.SpellcasterIllager caster){caster.setIsCastingSpell(IllagerSpell.NONE);}
    }
    public interface Voice {
        int frosteye$windup(boolean interrupt);
    }
    public interface SpellDelay { int frosteye$countdown(); }
    static boolean sever(ServerPlayer p,LivingEntity x){
        return x instanceof Voice v&&v.frosteye$windup(true)>0;
    }
    static void intercept(ServerPlayer p,DamageSource source){
        var q=active(p,11);
        if(q==null||!(source.getEntity() instanceof LivingEntity x))return;
        int id=source instanceof Runes.SpellHit magic?magic.spell:winding(p,x);
        if(!Arcana.magic(id))return;
        var r=q.run;r.school=Arcana.at(id).school();if(r.schools.contains(r.school))return;
        r.caster=x;r.expires=now(p)+100;Cloak.msg(p,"Чары перехвачены · ответьте мечом");
        ChapterFX.hit(p,CATCH,x);
    }
    static boolean instructor(ServerPlayer p,LivingEntity x){
        var q=active(p,11);return q!=null&&q.guides.contains(x);
    }
    static void strike(ServerPlayer p,LivingEntity x){
        var q=active(p,11);if(q==null||x!=q.run.caster||q.run.expires<now(p)||!Melee.sword(p.getMainHandItem())||
            !Melee.clear(p,p.getEyePosition(),x.getEyePosition())||x.getBoundingBox().distanceToSqr(p.getEyePosition())>16)return;
        q.run.caster=null;if(q.run.schools.add(q.run.school))step(p,q,2);
    }
    static void heavy(ServerPlayer p,LivingEntity a,LivingEntity b){
        var q=active(p,12);if(q==null||q.progress>=1||a==b||p.getHealth()*2<=p.getMaxHealth())return;
        var r=q.run;r.threats.clear();r.threats.add(a.getUUID());r.threats.add(b.getUUID());r.expires=now(p)+400;
        step(p,q,3);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void damage(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0)return;
        var source=e.getSource();
        if(source.getEntity() instanceof ServerPlayer p){
            if(active(p,18)!=null){say(p,"Нанесён урон · испытание остановлено");Pilgrimage.stop(p);return;}
            if(source.is(DamageTypes.PLAYER_ATTACK))strike(p,e.getEntity());
        }
        if(e.getEntity() instanceof ServerPlayer p){
            var q=active(p,12);
            if(q!=null&&q.progress==1&&p.getHealth()>0&&p.getHealth()*2<p.getMaxHealth()&&source.getEntity() instanceof LivingEntity x&&q.run.threats.contains(x.getUUID()))step(p,q,3);
            q=active(p,14);if(q!=null&&source.is(DamageTypes.FREEZE))Routes11.chilled(p,q);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void killed(LivingDeathEvent e){
        if(!(e.getSource().getEntity() instanceof ServerPlayer p)||!p.isAlive())return;
        var q=active(p,12);if(q!=null&&q.progress==2&&q.run.threats.contains(e.getEntity().getUUID())&&q.run.expires>=now(p))reward(p,q);
    }
    static void alternate(ServerPlayer p,LivingEntity x,boolean off){
        var q=active(p,17);if(q==null||q.progress>1)return;
        var r=q.run;
        if(r.duel==x&&r.off!=off&&r.expires>=now(p))r.combo++;else{r.combo=1;q.progress=0;}
        r.duel=x;r.off=off;r.expires=now(p)+40;
        if(r.combo>=3&&q.progress==0){r.expires=now(p)+60;step(p,q,3);}
    }
    static void miss(ServerPlayer p){
        var q=active(p,17);if(q==null)return;
        q.run.combo=0;q.progress=0;q.run.duel=null;
    }
    static void cross(ServerPlayer p,LivingEntity x){
        var q=active(p,17);if(q==null||q.progress!=1)return;
        if(x==q.run.duel&&now(p)<=q.run.expires){q.run.expires=now(p)+100;step(p,q,3);}
    }
    static void parry(ServerPlayer p,LivingEntity x){
        var q=active(p,17);if(q!=null&&q.progress==2&&q.run.duel==x&&q.run.expires>=now(p))reward(p,q);
    }
    static boolean read(ServerPlayer p,Tracks.Print f){var q=active(p,13);return q!=null&&Routes11.read(p,q,f);}
    static void range(ServerPlayer p,Trial q,long t){
        var r=q.run;
        if(q.id==15&&q.progress>=2){
            var patient=q.guides.getFirst();
            if(q.progress==3&&patient.distanceToSqr(p)<20&&Routes11.fire(p,patient.position(),3)!=null)reward(p,q);
            return;
        }
        if(q.id==16){
            if(r.dodge>0&&r.dodge<=t){
                r.dodge=0;
                if(r.arrow!=null&&!r.arrow.isRemoved()&&p.position().distanceToSqr(r.post)>.64&&
                   p.position().subtract(r.post).dot(r.side)>.55&&Melee.clear(p,r.post.add(0,1,0),p.getEyePosition())){
                    r.expires=t+160;r.checked.clear();q.progress=0;
                    Cloak.msg(p,"Манёвр удался · две цели за 8 с");
                }
            }
            if(r.expires>t)return;
        }
        if(t<r.recover)return;
        var archer=q.guides.getLast();
        var victim=q.id==15?q.guides.getFirst():p;
        if(archer.distanceToSqr(victim)>196||archer.distanceToSqr(victim)<9||!archer.hasLineOfSight(victim))return;
        Vec3 from=archer.getEyePosition();Vec3 to=victim.getBoundingBox().getCenter().add(0,.27,0);
        if(r.when==0){
            r.when=t+26;archer.motion(26);ChapterFX.send(p,RAIN,ChapterFX.BUILD,archer,26,1,from,to);return;
        }
        if(t<r.when)return;
        var a=new Arrow(p.serverLevel(),from.x,from.y,from.z,new ItemStack(Items.ARROW),null);
        a.setOwner(archer);a.pickup=AbstractArrow.Pickup.DISALLOWED;a.setBaseDamage(1);
        Vec3 dir=to.subtract(from);double n=dir.length()/.86;
        a.shoot(dir.x,dir.y+.025*n*(n-1),dir.z,.86f,0);a.getPersistentData().putBoolean("fwTrialShot",true);
        if(p.serverLevel().addFreshEntity(a)){r.quiver.add(a);p.level().playSound(null,archer.blockPosition(),SoundEvents.ARROW_SHOOT,SoundSource.HOSTILE,.6f,1.25f);}
        r.quiver.removeIf(Entity::isRemoved);r.recover=t+54;r.when=0;
    }
    static void protectedArrow(ServerPlayer p,AbstractArrow arrow){
        var q=active(p,15);
        if(q!=null&&q.progress<2&&q.run.quiver.remove(arrow)&&q.run.checked.add(arrow.getUUID()))step(p,q,4);
    }
    static void block(ServerPlayer p,LivingShieldBlockEvent e){
        if(e.getDamageSource().getDirectEntity() instanceof AbstractArrow ar)protectedArrow(p,ar);
    }
    static void light(Magic m,LivingEntity x){
        var q=active(m.p,15);if(q!=null&&q.progress==2&&q.guides.getFirst()==x)step(m.p,q,4);
    }
    static void dodge(ServerPlayer p,Vec3 dir,double distance,int ticks){
        var q=active(p,16);if(q==null||distance<.85)return;
        for(var a:p.level().getEntitiesOfClass(Projectile.class,p.getBoundingBox().inflate(9),v->v.getOwner()!=p&&!v.isRemoved())){
            if(!(a.getOwner() instanceof LivingEntity x)||!(a instanceof AbstractArrow||a instanceof Firearms.Flight)||!DefenseDamage.hostile(p,x))continue;
            var speed=a.getDeltaMovement();var at=a.position();
            if(speed.lengthSqr()<.01||p.getBoundingBox().inflate(.13).clip(at,at.add(speed.scale(ticks+2))).isEmpty()||!Melee.clear(p,at,p.getBoundingBox().getCenter()))continue;
            q.run.dodge=now(p)+Math.min(ticks,4);q.run.arrow=a;q.run.post=p.position();q.run.side=dir;return;
        }
    }
    static void trigger(ServerPlayer p,Firearms.Shot shot){
        var q=active(p,19);if(q==null)return;
        if(!GunMaster.rifle(shot.gun)||q.run.round!=null){q.progress=0;q.run.origin=null;}
        q.run.round=GunMaster.rifle(shot.gun)?shot:null;
    }
    static void impact(ServerPlayer p,Firearms.Shot shot,LivingEntity victim){
        if(victim==p||!Melee.opponent(victim)||Aim.allied(p,victim))return;
        long t=now(p);
        var assault=active(p,16);
        if(assault!=null&&assault.run.expires>=t&&shot.tick>=assault.run.expires-160&&GunMaster.shortGun(shot.gun)&&
            victim.getBoundingBox().distanceToSqr(shot.origin)<=36&&assault.run.checked.add(victim.getUUID()))step(p,assault,2);
        var q=active(p,19);if(q==null||shot!=q.run.round)return;
        q.run.round=null;
        if(victim.getBoundingBox().getCenter().distanceToSqr(shot.origin)<576){q.progress=0;return;}
        if(q.progress==1&&q.run.origin!=null&&q.run.origin.subtract(shot.origin).horizontalDistanceSqr()>=64)reward(p,q);
        else{q.run.origin=shot.origin;q.progress=1;Cloak.msg(p,"Дальний рубеж · переместитесь на 8 блоков");}
    }
}
