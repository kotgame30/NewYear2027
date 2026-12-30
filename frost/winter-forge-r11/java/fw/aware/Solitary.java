package fw.aware;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.entity.living.*;
import static fw.aware.NightSignal.*;
import static fw.aware.NightRelics.note;

/** Personal light school. Health loss here is final, post-armour loss. Timed fields are not attached to targets. */
@EventBusSubscriber(modid="frosteye")
public final class Solitary {
    long rayEnd,wings,dawn;
    float markHealth,wound,toxin;
    Vec3 well;
    final Set<UUID> touched=new HashSet<>();
    final Map<UUID,Long> horns=new HashMap<>();
    boolean critical;
    int feathers;
    static void chime(ServerPlayer p,SoundEvent s,float pitch){p.level().playSound(null,p.blockPosition(),s,SoundSource.PLAYERS,.55f,pitch);}
    static boolean removable(ServerPlayer p,int rank){
        var slow=p.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        return p.hasEffect(MobEffects.POISON)||rank>=2&&slow!=null&&!slow.isInfiniteDuration()&&!Runes.scripted(p);
    }
    boolean apply(Magic m,int id,int rank){
        var p=m.p;var t=m.now();
        switch(id){
            case 70 -> {
                rayEnd=t+60;markHealth=p.getHealth();wound=toxin=0;
                if(m.pair(68,id)&&m.veilUntil>t&&!Runes.shielded(p)){
                    Runes.shield(m,p,id,100,2,1);m.link(15,p,Omen.middle(p));
                }else if(m.pair(43,id)&&m.wall!=null&&m.wall.end>t){
                    m.wall.patient=p;m.wall.sign(m,true);m.link(5,p,m.wall.at);Omen.pulse(p,43,5,m.wall.at);
                }
                show(p,70,0,60,p.position());chime(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.3f);
            }
            case 71 -> {
                well=p.position();m.spring=p;m.springNext=t+20;m.springUntil=t+(rank==1?120:160);
                show(p,71,0,(int)(m.springUntil-t),well);
                chime(p,SoundEvents.BUCKET_EMPTY,1.48f);
            }
            case 73 -> {
                if(!removable(p,rank))return false;
                p.removeEffect(MobEffects.POISON);
                if(rank>=2&&removable(p,rank))p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                if(m.pair(58,id)&&m.previous!=null&&m.embers(m.previous)>0&&Aim.sees(p,m.previous,11)){
                    Weave.heal(m,p,Math.min(3,Weave.extinguish(m,m.previous)));m.link(14,p,Omen.middle(m.previous));
                }
                NightField.make(p,73,p.position(),60);
                chime(p,SoundEvents.FIRE_EXTINGUISH,1.75f);
            }
            case 74 -> {
                wings=t+40;
                show(p,74,rank,40,p.position());chime(p,SoundEvents.PHANTOM_FLAP,1.67f);
            }
            case 75 -> {
                critical=p.getHealth()<p.getMaxHealth()*.5f;
                dawn=t+80;touched.clear();
                show(p,75,critical?1:0,80,p.position());chime(p,SoundEvents.BEACON_POWER_SELECT,1.65f);
            }
            default -> {return false;}
        }
        return true;
    }
    void mark(Magic m,LivingEntity x){
        m.star=x;m.starUntil=m.now()+120;feathers=0;
        fx(m.p,x,158,0,120,m.p.position(),x.position());
        chime(m.p,SoundEvents.TRIDENT_RETURN,1.77f);
    }
    int flags(Magic m){return (m.star!=null&&m.starUntil>m.now()&&feathers!=0?8:0)|(rayEnd>m.now()?16:0);}
    boolean recast(Magic m,int id){
        var p=m.p;long t=m.now();
        if(id==70&&rayEnd>t){
            float extra=p.hasEffect(MobEffects.POISON)&&m.r(72)>0?Math.min(2,toxin):0;
            float amount=Math.min(Math.max(0,markHealth-p.getHealth()),Math.min(wound+toxin,4+m.r(70)+extra));
            if(amount<=0){note(p,"Нет свежих ран от врага");return true;}
            rayEnd=0;stop(p,70);
            HighMagic.ray(m,amount);show(p,170,1,18,p.position());
            chime(p,SoundEvents.AMETHYST_CLUSTER_BREAK,1.7f);
            if(extra>0)Omen.passive(p,72);
            return true;
        }
        if(id==158&&m.star!=null&&m.starUntil>t){
            int count=Integer.bitCount(feathers);
            if(count==0){note(p,"Зажгите перо попаданием по метке");return true;}
            boolean dome=NightGear.has(p,19)&&p.isShiftKeyDown();
            if(dome&&count<2){note(p,"Куполу нужны два пера");return true;}
            stop(p,158);HighMagic.collect(m,count,dome);
            if(dome){
                NightField.make(p,19,p.position(),count==3?90:60);
                chime(p,SoundEvents.BEACON_ACTIVATE,1.6f);
            }else{
                Weave.heal(m,p,count*2);show(p,170,count,22,p.position());
                chime(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.75f);
            }
            m.star=null;feathers=0;return true;
        }
        return false;
    }
    void tick(Magic m){
        var p=m.p;long t=m.now();
        if(m.spring!=null&&t>=m.springNext){
            m.springNext+=20;
            if(well!=null&&well.distanceToSqr(p.position())<=4.001&&Melee.clear(p,well.add(0,.35,0),Omen.middle(p))){
                Weave.heal(m,p,1);show(p,171,1,14,p.position());
            }
            if(t>=m.springUntil){well=null;m.spring=null;}
        }
        if(m.star!=null&&t>=m.starUntil){m.star=null;feathers=0;stop(p,158);}
        if(!horns.isEmpty())horns.values().removeIf(until->until<=t);
        if(t>=dawn&&!touched.isEmpty())touched.clear();
        if(t>=rayEnd)wound=toxin=0;
    }
    void clear(Magic m){
        if(!m.p.isRemoved()&&m.p.level()==m.level){
            if(wings>m.now())stop(m.p,74);
            if(rayEnd>m.now())stop(m.p,70);
            if(m.star!=null)stop(m.p,158);
            if(well!=null)stop(m.p,71);
            if(dawn>m.now())stop(m.p,75);
        }
    }
    static void horn(ServerPlayer p,LivingEntity x,int ticks){
        Magic.of(p).light.horns.put(x.getUUID(),Melee.now(p)+ticks);
        fx(p,x,1160,x.getId(),ticks,x.position(),p.position());
    }
    static boolean blockedByHorn(ServerPlayer p,Entity x){
        var m=Magic.active.get(p);if(m==null||x==null)return false;
        Long t=m.light.horns.remove(x.getUUID());
        if(t==null||t<=m.now())return false;
        fx(p,x,1161,x.getId(),11,Omen.middle(x),Omen.middle(p));
        chime(p,SoundEvents.SHIELD_BLOCK,1.54f);return true;
    }
    static boolean arrow(Entity x){return x instanceof AbstractArrow&&!(x instanceof ThrownTrident);}
    static boolean bullet(DamageSource s){
        return s.getDirectEntity() instanceof Firearms.Flight||s.typeHolder().unwrapKey().map(k->k.location().getNamespace().equals("tacz")&&k.location().getPath().startsWith("bullet")).orElse(false);
    }
    static boolean rear(ServerPlayer p,Vec3 from){
        return from.horizontalDistanceSqr()>.0001&&Steel.face(p).dot(from.multiply(1,0,1).normalize())<-.01;
    }
    void fold(ServerPlayer p,boolean arrow,Entity projectile){
        wings=0;stop(p,74);
        show(p,174,arrow?1:2,18,p.position());
        chime(p,SoundEvents.GLASS_BREAK,1.68f);
    }
    @SubscribeEvent(priority=EventPriority.HIGH) public static void arrowHit(ProjectileImpactEvent e){
        if(!arrow(e.getProjectile())||!(e.getRayTraceResult() instanceof EntityHitResult hit)||!(hit.getEntity() instanceof ServerPlayer p))return;
        var m=Magic.active.get(p);if(m==null||m.light.wings<=m.now()||e.getProjectile().getOwner()==p)return;
        if(!rear(p,e.getProjectile().getDeltaMovement().scale(-1)))return;
        m.light.fold(p,true,e.getProjectile());e.setCanceled(true);e.getProjectile().discard();
    }
    static float defend(ServerPlayer p,DamageSource source,float hp){
        var m=Magic.active.get(p);
        if(m!=null&&m.light.wings>m.now()&&rear(p,DefenseDamage.incoming(p,source))){
            if(arrow(source.getDirectEntity())){m.light.fold(p,true,source.getDirectEntity());return 0;}
            if(m.r(74)>=2&&bullet(source)){m.light.fold(p,false,source.getDirectEntity());return Math.max(0,hp-6);}
        }
        return hp;
    }
    static int attack(ServerPlayer p,DamageSource s){
        if(s instanceof Runes.SpellHit h)return !h.residue&&DefenseDamage.kind(s)==northatlas.DefenseSkills.SPELL?4:0;
        if(s.is(DamageTypes.PLAYER_ATTACK)&&Melee.sword(Infusion.weapon(p,s)))return 1;
        if(arrow(s.getDirectEntity())||bullet(s))return 2;
        return 0;
    }
    void direct(Magic m,LivingEntity target,int bit){
        if(bit==0||target==m.p||!Melee.opponent(target)||target instanceof ServerPlayer other&&(!m.p.canHarmPlayer(other)||other.isCreative()))return;
        long t=m.now();var p=m.p;
        if(dawn>t&&touched.size()<3&&touched.add(target.getUUID())){
            Weave.heal(m,p,critical&&touched.size()==1?4:2);
            fx(p,target,175,touched.size(),16,Omen.middle(target),Omen.middle(p));
            chime(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.05f+.22f*touched.size());
            if(touched.size()==3){dawn=0;stop(p,75);}
        }
        if(m.star==target&&m.starUntil>t&&(feathers&bit)==0){
            feathers|=bit;HighMagic.wing(m,false);stop(p,158);fx(p,target,158,feathers,(int)(m.starUntil-t),p.position(),target.position());
            chime(p,SoundEvents.AMETHYST_BLOCK_CHIME,.94f+.25f*Integer.bitCount(feathers));
            note(p,"Архонт света   "+Integer.bitCount(feathers)+" / 3");
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void hurt(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0||e.getEntity().level().isClientSide)return;
        var s=e.getSource();
        if(e.getEntity() instanceof ServerPlayer p){
            boolean poison=s.is(NeoForgeMod.POISON_DAMAGE);
            boolean enemy=DefenseDamage.hostile(p,s.getEntity());
            if(poison)enemy=Tincture.damage(p);
            if(enemy){
                NightGear.combat(p,200);
                var m=Magic.active.get(p);
                if(m!=null&&m.light.rayEnd>m.now()){
                    if(poison)m.light.toxin+=e.getNewDamage();else m.light.wound+=e.getNewDamage();
                }
                Tincture.interrupt(p);
            }
        }
        if(s.getEntity() instanceof ServerPlayer p&&e.getEntity()!=p){
            var m=Magic.active.get(p);int bit=attack(p,s);
            if(m!=null)m.light.direct(m,e.getEntity(),bit);
            if(bit==1)Tincture.strike(p,e.getEntity(),Infusion.weapon(p,s));
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void heal(LivingHealEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var m=Magic.active.get(p);if(m==null||m.light.rayEnd<=m.now())return;
        var a=m.light;float paid=Math.min(e.getAmount(),Math.max(0,p.getMaxHealth()-p.getHealth()));
        if(paid<=0)return;
        float old=a.wound;a.wound=Math.max(0,old-paid);
        a.toxin=Math.max(0,a.toxin-Math.max(0,paid-old));
    }
}
