package fw.aware;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.living.*;
import northatlas.AtlasPoints;
import northatlas.DefenseSkills;
import static fw.aware.Mastery.*;
import static fw.aware.Chapters.*;
import java.util.*;

@EventBusSubscriber(modid="frosteye")
final class Oaths {
    static final class State {
        Vec3 foot;
        int still,sparks,watch;
        float reserve,glass;
        long elbow,keep,aegis,block=-1,last,glow,vow,silence,scan;
        LivingEntity foe,friend;
        boolean awarded;
        ItemStack held;
    }
    static final Map<ServerPlayer,State> records=new IdentityHashMap<>();
    static State of(ServerPlayer p){return records.computeIfAbsent(p,k->new State());}
    static final class Area {
        final ServerPlayer owner;
        final Vec3 at;
        final int id,charge;
        final long until;
        boolean banner;
        Area(ServerPlayer p,int id,int n){
            owner=p;this.id=id;at=p.position();charge=n;until=now(p)+120;banner=n==3&&has(p,BANNER);
        }
        boolean inside(LivingEntity x){return x.isAlive()&&x.level()==owner.level()&&now(owner)<until&&
            Math.abs(at.y-x.getY())<=2&&at.multiply(1,0,1).distanceToSqr(x.position().multiply(1,0,1))<=16&&
            Melee.clear(owner,at.add(0,.8,0),x.getBoundingBox().getCenter());}
    }
    record Shield(ServerPlayer owner,long until,float hp){}
    static final List<Area> areas=new ArrayList<>();
    static final Map<LivingEntity,Shield> shields=new IdentityHashMap<>();
    static void forget(ServerPlayer p){
        records.remove(p);areas.removeIf(a->a.owner==p);
        shields.entrySet().removeIf(e->e.getKey()==p||e.getValue().owner==p);
    }
    static boolean slowed(ServerPlayer p){
        var s=records.get(p);return s!=null&&(s.keep>now(p)||s.aegis>now(p))&&Guard.active(p);
    }
    static boolean raised(ServerPlayer p){
        return p.getMainHandItem().canPerformAction(net.neoforged.neoforge.common.ItemAbilities.SHIELD_BLOCK)||
            p.getOffhandItem().canPerformAction(net.neoforged.neoforge.common.ItemAbilities.SHIELD_BLOCK);
    }
    static void spark(ServerPlayer p,State s){
        s.sparks=Math.min(3,s.sparks+1);s.glow=now(p)+200;
        ChapterFX.local(p,RETURN,ChapterFX.GAUGE,200,s.sparks);Mastery.sound(p,VOW);
    }
    static int spend(ServerPlayer p,State s){
        int n=s.glow>now(p)?s.sparks:0;s.sparks=0;s.glow=0;
        ChapterFX.local(p,RETURN,ChapterFX.GAUGE,1,0);return n;
    }
    static boolean cast(ServerPlayer p,int id){
        long t=now(p);var s=of(p);
        if(id==FIELD||id==CONSECRATE){
            if(!p.onGround()||p.isPassenger())return reject(p,"Встаньте на землю");
            int charge=id==CONSECRATE?spend(p,s):0;
            var a=new Area(p,id,charge);areas.add(a);
            ChapterFX.at(p,id,ChapterFX.CIRCLE,a.at,120,charge);
            if(a.banner)ChapterFX.at(p,BANNER,ChapterFX.PLACE,a.at,120,1);return true;
        }
        if(id==VOW){
            if(!raised(p))return reject(p,"Возьмите щит");
            var target=look(p,6,true);
            if(target==null||target==p||p.distanceToSqr(target)>36)return reject(p,"Наведитесь на союзника в шести блоках");
            if(Magic.starOn(target)!=null||records.entrySet().stream().anyMatch(e->e.getValue().friend==target&&e.getValue().vow>t))return reject(p,"Союзник уже под защитой");
            s.friend=target;s.vow=t+160;
            ChapterFX.send(p,id,ChapterFX.LINK,target,160,1,Omen.middle(p),Omen.middle(target));return true;
        }
        if(!Guard.active(p))return reject(p,"Сначала поднимите щит");
        if(s.aegis>t||s.keep>t)return reject(p,"Уже действует защитная стойка");
        s.held=p.getUseItem();
        if(id==KEEP){s.keep=t+80;s.reserve=8;}
        else if(id==AEGIS){s.aegis=t+60;s.glass=rankOf(p,id)==2?12:8;s.awarded=false;}
        else return false;
        int duration=id==KEEP?80:60;
        ChapterFX.at(p,id,ChapterFX.STANCE,p.position(),duration,(int)(id==KEEP?s.reserve:s.glass));
        p.setSprinting(false);return true;
    }
    static void finish(ServerPlayer p,State s,int id){
        if(id==VOW){s.friend=null;s.vow=0;}
        else if(id==KEEP){s.keep=0;s.reserve=0;}
        else{s.aegis=0;s.glass=0;}
        ChapterFX.at(p,id,ChapterFX.END,p.position(),10,0);
    }
    static boolean direct(int k){return k==DefenseSkills.SKIN||k==DefenseSkills.SHOT||k==DefenseSkills.SPELL;}
    static Area blessed(LivingEntity x){
        Area best=null;
        for(var a:areas)if(a.id==CONSECRATE&&ally(a.owner,x)&&a.inside(x)&&(best==null||a.charge>best.charge))best=a;
        return best;
    }
    static boolean suppressed(LivingEntity x){for(var a:areas)if(a.id==FIELD&&a.inside(x))return true;return false;}
    static double healing(LivingEntity x,double v){return suppressed(x)?v*.65:v;}
    static boolean frontal(ServerPlayer p,Vec3 v){return Steel.face(p).dot(v)>.25;}
    static boolean inLine(ServerPlayer p,LivingEntity x,DamageSource src){
        if(!(src.getEntity() instanceof LivingEntity foe)||!p.hasLineOfSight(foe)||!DefenseDamage.hostile(p,foe))return false;
        Vec3 dir=foe.position().subtract(x.position()).multiply(1,0,1);double distance=dir.length();
        if(distance<.5)return false;
        dir=dir.normalize();var rel=p.position().subtract(x.position()).multiply(1,0,1);double proj=rel.dot(dir);
        return proj>0&&proj<distance&&rel.subtract(dir.scale(proj)).lengthSqr()<1.45&&frontal(p,dir)&&Math.abs(p.getY()-x.getY())<2.1;
    }
    static boolean valid(ServerPlayer p,State s){
        return s.vow>now(p)&&raised(p)&&ally(p,s.friend)&&p.distanceToSqr(s.friend)<=36&&p.hasLineOfSight(s.friend)&&
            !FieldCare.down(p)&&Magic.starOn(s.friend)==null&&AtlasPoints.canUse(p);
    }
    static float mitigate(LivingEntity x,DamageSource src,float hp){
        if(hp<=0)return hp;
        int kind=DefenseDamage.kind(src);
        if(kind==DefenseSkills.SPELL&&suppressed(x))hp*=.65f;
        if(!direct(kind))return hp;
        if(blessed(x)!=null)hp*=.88f;
        var guard=shields.get(x);
        if(guard!=null&&guard.until>x.level().getGameTime()){
            float absorbed=Math.min(guard.hp,hp);hp-=absorbed;
            if(guard.hp-absorbed<=0)shields.remove(x);else shields.put(x,new Shield(guard.owner,guard.until,guard.hp-absorbed));
            ChapterFX.hit(guard.owner,BANNER,x);
        }
        if(hp<=0||Magic.starOn(x)!=null)return hp;
        for(var entry:records.entrySet()){
            var p=entry.getKey();var s=entry.getValue();
            if(s.friend!=x||!valid(p,s)||!inLine(p,x,src))continue;
            float amount=Math.min(hp*.25f,p.getHealth()-1);
            if(amount>0){
                p.setHealth(p.getHealth()-amount);Magic.of(p).combat();Camp.breakRest(p);FieldCare.interrupt(p);
                hp-=amount;spark(p,s);ChapterFX.send(p,VOW,ChapterFX.HIT,x,13,1,Omen.middle(x),Omen.middle(p));
            }
            break;
        }
        return hp;
    }
    static void intercept(ServerPlayer p,DamageSource source){
        int r=rankOf(p,CATCH);
        if(r>0&&left(p,CATCH)<=0){Melee.energy(p,Melee.energy(p)+(r==1?10:16));start(p,CATCH);ChapterFX.hit(p,CATCH,p);}
        Trials11.intercept(p,source);
    }
    static boolean silenced(ServerPlayer p){var s=records.get(p);return s!=null&&s.silence>now(p);}
    static void scout(ServerPlayer p,State s,long t){
        if(t<s.scan||!has(p,INSIGHT))return;s.scan=t+2;
        // Vanilla spellcasters also telegraph real, interruptible wind-up windows.
        LivingEntity x=look(p,16,false);
        var m=x instanceof ServerPlayer q?Magic.active.get(q):null;
        int id=m!=null&&m.cast!=null&&m.release>t?m.cast.id:0;
        if(id==0&&x!=null)id=Trials11.winding(p,x);
        int vanilla=x instanceof Trials11.Voice v?v.frosteye$windup(false):0;
        if(vanilla>0&&!x.isInvisible()){
            s.watch=x.getId();
            ChapterFX.mark(p,INSIGHT,ChapterFX.SIGHT,x,4,(6<<16)|(Math.min(255,Math.max(20,vanilla))<<8)|Math.min(255,vanilla),p.getEyePosition(),x.getEyePosition());
        }else if(id!=0&&Arcana.magic(id)&&!x.isInvisible()&&(m==null||Arcana.at(id).prep()>0)){
            int span=m==null?35:Arcana.at(id).prep(),left=m==null?Trials11.remaining(p):Math.max(1,(int)(m.release-t));
            s.watch=x.getId();
            ChapterFX.mark(p,INSIGHT,ChapterFX.SIGHT,x,4,(Arcana.at(id).school()<<16)|(Math.min(255,span)<<8)|Math.min(255,left),p.getEyePosition(),x.getEyePosition());
        }else if(s.watch>0){s.watch=0;ChapterFX.local(p,INSIGHT,ChapterFX.END,1,0);}
    }
    static float melee(ServerPlayer p,LivingEntity x,float hp,int skill){
        if(hp<=0||!has(p,skill)||!afford(p,skill)||!Melee.sword(p.getMainHandItem()))return hp;
        if(skill==SEVER){
            if(Crush.fixed(x))return hp;
            if(x instanceof ServerPlayer caster){
                var m=Magic.active.get(caster);if(m==null||m.cast==null||m.release<=now(p))return hp;
                m.breakCast();of(caster).silence=now(p)+30;
                Codex.data(caster).putLong("global",Math.max(Codex.data(caster).getLong("global"),now(p)+30));
            }else if(!Trials11.sever(p,x))return hp;
        }else if(skill==RETURN){
            var s=of(p);if(s.glow<=now(p)||s.sparks<=0)return hp;
            hp+=spend(p,s);
        }else return hp;
        pay(p,skill);sound(p,skill);ChapterFX.hit(p,skill,x);return hp;
    }
    static void struck(ServerPlayer p,LivingEntity foe){
        if(!p.isShiftKeyDown()||!has(p,ELBOW)||!DefenseDamage.hostile(p,foe))return;
        var s=of(p);s.foe=foe;s.elbow=now(p)+24;
        if(Loadout.get(p,3)==ELBOW&&left(p,ELBOW)<=0)ChapterFX.mark(p,ELBOW,ChapterFX.HINT,foe,24,0,p.position(),foe.position());
    }
    @SubscribeEvent public static void impact(LivingDamageEvent.Post e){
        if(e.getNewDamage()>0&&e.getEntity() instanceof ServerPlayer p&&e.getSource().getEntity() instanceof LivingEntity x&&AtlasPoints.canUse(p))struck(p,x);
    }
    @SubscribeEvent(priority=EventPriority.HIGH) public static void elbow(AttackEntityEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!(e.getTarget() instanceof LivingEntity x)||Loadout.get(p,3)!=ELBOW||!has(p,ELBOW)||!free(p))return;
        var s=of(p);
        if(s.foe!=x||s.elbow<=now(p)||!afford(p,ELBOW)||!Melee.valid(p,x)||p.distanceToSqr(x)>9||Melee.state(p).special)return;
        s.elbow=0;s.foe=null;e.setCanceled(true);
        if(Crush.fixed(x)||x.isDamageSourceBlocked(p.damageSources().playerAttack(p)))return;
        var v=x.position().subtract(p.position()).multiply(1,0,1).normalize();
        x.setSprinting(false);x.knockback(.88,-v.x,-v.z);x.hurtMarked=true;
        pay(p,ELBOW);p.resetAttackStrengthTicker();ChapterFX.hit(p,ELBOW,x);sound(p,ELBOW);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void block(LivingShieldBlockEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!e.getBlocked()||!e.getOriginalBlock()||e.getBlockedDamage()<=0||
            !AtlasPoints.canUse(p)||!Guard.active(p))return;
        var s=of(p);long t=now(p);s.block=t;
        if(e.getDamageSource().getEntity() instanceof LivingEntity x)struck(p,x);
        if(s.keep>t&&s.reserve>0&&s.held==p.getUseItem()&&frontal(p,DefenseDamage.incoming(p,e.getDamageSource()))){
            float absorbed=Math.min(s.reserve,e.getBlockedDamage());s.reserve-=absorbed;
            e.setShieldDamage(Math.max(0,e.shieldDamage()-absorbed));
            ChapterFX.at(p,KEEP,ChapterFX.GUARD,p.position(),13,(int)Math.ceil(s.reserve));
            if(s.reserve<=0)finish(p,s,KEEP);
        }
        Trials11.block(p,e);
    }
    static int splint(ServerPlayer p,ItemStack s,int loss){
        if(!s.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.SHIELD_BLOCK)||p.getUseItem()!=s||!p.isBlocking()||
           s.getMaxDamage()-s.getDamageValue()>loss||left(p,SPLINT)>0||!has(p,SPLINT))return loss;
        var record=records.get(p);if(record==null||record.block!=now(p))return loss;
        start(p,SPLINT);ChapterFX.hit(p,SPLINT,p);Cloak.msg(p,"Щит держится на последней заклёпке");
        return Math.max(0,s.getMaxDamage()-s.getDamageValue()-1);
    }
    static float footing(ServerPlayer p,LivingKnockBackEvent e){
        var s=records.get(p);if(s==null||s.still<10||!p.onGround()||!p.isShiftKeyDown()||!AtlasPoints.canUse(p))return 0;
        int r=rankOf(p,GROUND);if(r==0||!frontal(p,new Vec3(e.getRatioX(),0,e.getRatioZ()).normalize()))return 0;
        ChapterFX.at(p,GROUND,ChapterFX.GUARD,p.position(),10,r);return r==1?.25f:.40f;
    }
    static void tick(ServerPlayer p,long t){
        var s=of(p);scout(p,s,t);
        if(s.glow<=t)s.sparks=0;
        if(s.keep!=0&&(s.keep<=t||!Guard.active(p)||s.held!=p.getUseItem()))finish(p,s,KEEP);
        if(s.aegis!=0&&(s.aegis<=t||!Guard.active(p)||s.held!=p.getUseItem()))finish(p,s,AEGIS);
        if(slowed(p)){p.setSprinting(false);Vec3 v=p.getDeltaMovement();if(v.horizontalDistanceSqr()>.0289){
            var q=v.multiply(1,0,1).normalize().scale(.17);p.setDeltaMovement(q.x,v.y,q.z);
        }}
        if(s.friend!=null&&!valid(p,s))finish(p,s,VOW);
        if(p.onGround()&&p.isShiftKeyDown()&&!p.isInWater()&&has(p,GROUND)&&!p.level().getBlockState(p.getOnPos()).is(BlockTags.ICE)){
            if(s.foot!=null&&s.foot.distanceToSqr(p.position())<.005)s.still=Math.min(10,s.still+1);
            else{s.still=0;s.foot=p.position();}
        }else{s.foot=null;s.still=0;}
        if(!shields.isEmpty())shields.entrySet().removeIf(e->e.getValue().owner==p&&(t>=e.getValue().until||!e.getKey().isAlive()));
        for(Iterator<Area> iter=areas.iterator();iter.hasNext();){
            var a=iter.next();if(a.owner!=p)continue;
            if(a.until<=t){iter.remove();continue;}
            if(a.id!=CONSECRATE||a.charge==0||(a.until-t)%2!=0)continue;
            for(var x:p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(a.at,a.at).inflate(4,2,4))){
                if(blessed(x)!=a)continue;
                if(a.banner&&x!=p&&x.getHealth()<x.getMaxHealth()*.3f&&!shields.containsKey(x)){
                    shields.put(x,new Shield(p,t+60,4));a.banner=false;
                    ChapterFX.at(p,BANNER,ChapterFX.END,a.at,9,0);
                    ChapterFX.send(p,BANNER,ChapterFX.GUARD,x,60,4,a.at,Omen.middle(x));
                }
                if((a.until-t)%20==2)x.heal((float)healing(x,a.charge/6f));
            }
        }
    }
    record Panel(ServerPlayer p,Vec3 at){}
    static Panel plane(Level level,Entity owner,Vec3 from,Vec3 to){
        Panel best=null;double near=Double.MAX_VALUE;
        for(var e:records.entrySet()){
            var p=e.getKey();var s=e.getValue();
            if(s.aegis==0||p.level()!=level||s.aegis<=now(p)||s.glass<=0||!Guard.active(p)||p==owner||owner!=null&&p.isAlliedTo(owner))continue;
            Vec3 n=Steel.face(p),c=p.position().add(0,1.08,0).add(n.scale(.86));
            double a=from.subtract(c).dot(n),b=to.subtract(c).dot(n);if(a<0||b>0||a-b<.0001)continue;
            Vec3 hit=from.lerp(to,a/(a-b));if(hit.subtract(c).multiply(1,0,1).lengthSqr()>2.25||Math.abs(hit.y-c.y)>1.07)continue;
            if(a/(a-b)<near){near=a/(a-b);best=new Panel(p,hit);}
        }
        return best;
    }
    static float eat(Panel panel,float damage){
        var p=panel.p;var s=of(p);float n=Math.min(damage,s.glass);
        if(n<=0)return 0;
        s.glass-=n;if(!s.awarded){s.awarded=true;spark(p,s);}
        ChapterFX.at(p,AEGIS,ChapterFX.GUARD,panel.at,10,(int)Math.ceil(s.glass));
        Defense.sound(p,SoundEvents.AMETHYST_BLOCK_HIT,.52f,1.14f);
        if(s.glass<=0)finish(p,s,AEGIS);return n;
    }
    static boolean projectile(Projectile shot,Vec3 a,Vec3 b){
        if(!(shot instanceof AbstractArrow||shot instanceof com.tacz.guns.entity.EntityKineticBullet||shot instanceof AbstractHurtingProjectile))return false;
        if(shot instanceof ThrownTrident)return false;
        var wall=plane(shot.level(),shot.getOwner(),a,b);if(wall==null||!Melee.clear(wall.p,a,wall.at))return false;
        for(var x:shot.level().getEntitiesOfClass(LivingEntity.class,new AABB(a,wall.at).inflate(.2),x->x!=shot.getOwner()&&!x.isSpectator()&&x.isPickable()))
            if(x.getBoundingBox().clip(a,wall.at).isPresent())return false;
        float power=shot instanceof AbstractArrow ar?(float)Math.ceil(ar.getBaseDamage()*ar.getDeltaMovement().length()):
            shot instanceof com.tacz.guns.entity.EntityKineticBullet bullet?bullet.getDamage(wall.at):6f;
        if(power<=0)return false;
        float used=eat(wall,power);
        if(used<power){shot.getPersistentData().putFloat("fwAegis",used);return false;}
        if(shot instanceof AbstractArrow ar)Trials11.protectedArrow(wall.p,ar);
        shot.discard();return true;
    }
    @SubscribeEvent(priority=EventPriority.HIGH) public static void partial(LivingIncomingDamageEvent e){
        if(!(e.getSource().getDirectEntity() instanceof Projectile q)||q.level().isClientSide()||!q.getPersistentData().contains("fwAegis"))return;
        float n=q.getPersistentData().getFloat("fwAegis");
        if(e.getAmount()<=n){q.getPersistentData().putFloat("fwAegis",n-e.getAmount());e.setCanceled(true);}
        else{q.getPersistentData().remove("fwAegis");e.setAmount(e.getAmount()-n);}
    }
}
