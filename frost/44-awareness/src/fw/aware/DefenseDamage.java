package fw.aware;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import northatlas.AtlasPoints;
import northatlas.DefenseSkills;
import static northatlas.DefenseSkills.*;

/** A hit belongs to one primary family. Facing and the horn are situational
 * multipliers. Armor, blocking and magic shields were processed before reduce(). */
@EventBusSubscriber(modid="frosteye")
public final class DefenseDamage {
    /** Some encounter controllers use vanilla mobAttack even for a shockwave. */
    public interface Splash { boolean frosteye$area(); }
    static final int AREA=-2, RETURN=-3, OTHER=-1;
    // Keep the original damage type, killer, shield tests and death messages of the
    // older scripted encounters which use mobAttack for both missiles and claws.
    private static final class Contact extends DamageSource {
        final int kind;
        Contact(DamageSource s,int kind){super(s.typeHolder(),s.getDirectEntity(),s.getEntity());this.kind=kind;}
    }
    public static DamageSource bolt(DamageSource source){return new Contact(source,SHOT);}
    public static DamageSource spell(DamageSource source){return new Contact(source,SPELL);}
    public static DamageSource area(DamageSource source){return new Contact(source,AREA);}
    static DamageSource bleed(LivingEntity x){return new Contact(x.damageSources().magic(),BLOOD);}
    static int kind(DamageSource src){
        if(src instanceof Contact marked)return marked.kind;
        if(src instanceof Runes.SpellHit magic){
            if(magic.residue)return magic.spell==58?HEAT:AREA;
            return switch(magic.spell){
                case 41,45,47,57,58,59,64,65,69->SPELL;
                default->AREA;
            };
        }
        if(src.is(DamageTypes.THORNS))return RETURN;
        if(src.is(DamageTypeTags.IS_EXPLOSION)||src.is(DamageTypes.FIREWORKS))return BLAST;
        if(src.is(DamageTypes.WITHER)||src.is(net.neoforged.neoforge.common.NeoForgeMod.POISON_DAMAGE))return BLOOD;
        var k=src.typeHolder().unwrapKey().orElse(null);
        if(k!=null){
            var name=k.location();
            if(name.getNamespace().equals("tacz")&&name.getPath().startsWith("bullet"))return SHOT;
            if(name.getNamespace().equals("frostwitchvisual"))return switch(name.getPath()){
                case "ice_projectile"->SPELL;case "ice_melee"->SKIN;default->AREA;
            };
        }
        if(src.is(DamageTypes.MOB_ATTACK)&&src.getEntity() instanceof Splash hazard&&hazard.frosteye$area())return AREA;
        if(src.is(DamageTypes.PLAYER_ATTACK)||src.is(DamageTypes.MOB_ATTACK)||src.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
            ||src.is(DamageTypes.STING))return SKIN;
        Entity direct=src.getDirectEntity();
        if(direct instanceof EvokerFangs)return AREA;
        if(src.is(DamageTypes.MAGIC)||src.is(DamageTypes.INDIRECT_MAGIC)){
            if(direct instanceof AreaEffectCloud||direct instanceof ThrownPotion)return AREA;
            return src.getEntity() instanceof LivingEntity?SPELL:OTHER;
        }
        if(src.is(DamageTypes.WITHER_SKULL)||direct instanceof ShulkerBullet||direct instanceof SmallFireball
            ||direct instanceof LargeFireball)return SPELL;
        if(src.is(DamageTypes.MOB_PROJECTILE)&&direct!=null&&
            BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType()).getNamespace().equals("rimewild"))return SPELL;
        if(src.is(DamageTypeTags.IS_FIRE)||src.is(DamageTypes.CAMPFIRE))return HEAT;
        if(src.is(DamageTypeTags.IS_PROJECTILE)||direct instanceof AbstractArrow)return SHOT;
        return OTHER;
    }
    static boolean hostile(ServerPlayer p,Entity origin){
        if(!(origin instanceof LivingEntity x)||x==p||x.level()!=p.level()||Aim.allied(p,x)||x.isSpectator())return false;
        if(x instanceof OwnableEntity pet&&pet.getOwner()!=null&&Aim.friend(p,pet.getOwner()))return false;
        if(x instanceof ServerPlayer player)return player.canHarmPlayer(p)&&p.getServer().isPvpAllowed();
        return x instanceof Mob||x instanceof Eidolon;
    }
    static Vec3 incoming(ServerPlayer p,DamageSource src){
        Vec3 dir=null;
        if(src.getDirectEntity() instanceof Projectile shot&&shot.getDeltaMovement().horizontalDistanceSqr()>.0004)
            dir=shot.getDeltaMovement().scale(-1);
        if(dir==null&&src.getEntity()!=null)dir=src.getEntity().position().subtract(p.position());
        if(dir==null&&src.getSourcePosition()!=null)dir=src.getSourcePosition().subtract(p.position());
        if(dir==null||dir.horizontalDistanceSqr()<.0001)return Vec3.ZERO;
        return dir.multiply(1,0,1).normalize();
    }
    static Vec3 at(ServerPlayer p,Vec3 v){
        return p.getBoundingBox().getCenter().add(0,.22,0).add(v.scale(.49));
    }
    static int pct(int id,int level){
        if(level<1)return 0;
        return switch(id){
            case SKIN->level==3?10:level==2?7:4;
            case SHOT->level*5;
            case HEAT->level*10;
            case SPELL->level==1?8:15;
            case BLOOD->level==1?15:25;
            case BLAST->level*12;
            case REAR->level==1?20:35;
            case SPINES->level==1?25:40;
            default->0;
        };
    }
    // Incoming cancellation precedes all follow-up marks/slow/burn checks. A
    // cancelled projectile is spent; the status already on the victim is untouched.
    @SubscribeEvent(priority=EventPriority.NORMAL)
    public static void intercept(LivingIncomingDamageEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||e.getAmount()<=0||!Defense.raised(Defense.wards,p))return;
        DamageSource src=e.getSource();
        if(kind(src)!=SPELL||!hostile(p,src.getEntity())||!Defense.valid(p)||p.isDamageSourceBlocked(src)||p.isInvulnerableTo(src))return;
        Defense.wards.remove(p);
        Oaths.intercept(p,src);
        e.setCanceled(true);
        var dir=incoming(p,src);
        Steel.show(p,NULLIFY,-1,at(p,dir),dir);
        Defense.sound(p,SoundEvents.AMETHYST_BLOCK_BREAK,.68f,.9f);
        Defense.sound(p,SoundEvents.BEACON_DEACTIVATE,.37f,1.66f);
        if(src.getEntity() instanceof ServerPlayer caster){
            Cloak.msg(caster,"Заклинание перехвачено");
            if(src instanceof Runes.SpellHit&&Magic.active.get(caster)!=null)Magic.active.get(caster).intercepted=Melee.now(caster);
        }
    }

    // TaCZ delivers the normal and armor-piercing portions of ONE bullet in two
    // callbacks. Carry rear protection across this exact entity/tick, never a burst.
    record Shot(int entity,long tick){}
    record Return(DamageSource src,LivingEntity attacker,float hp){}
    static final Map<ServerPlayer,Shot> rearShot=new IdentityHashMap<>();
    static final Map<ServerPlayer,Return> pending=new IdentityHashMap<>();
    static final Map<ServerPlayer,Long> shimmer=new IdentityHashMap<>();

    static float reduce(ServerPlayer p,DamageSource source,float hp){
        if(!(hp>0)||!Float.isFinite(hp)||!AtlasPoints.canUse(p))return hp;
        int kind=kind(source);if(kind==RETURN)return hp;
        Entity origin=source.getEntity();
        boolean danger=hostile(p,origin);
        if(danger&&DefenseTargets.covers(p,origin))hp*=.8f;
        int level=kind>=SKIN?DefenseSkills.owned(p,kind):0;
        int resist=pct(kind,level);
        long now=Melee.now(p);
        Vec3 dir=null;
        if(resist>0)hp*=1-resist*.01f;
        boolean rear=false;
        if((kind==SKIN||kind==SHOT)&&(danger||kind==SHOT&&origin==null)){
            int r=DefenseSkills.owned(p,REAR);
            var shot=kind==SHOT&&source.getDirectEntity() instanceof Projectile q?q:null;
            Shot part=rearShot.get(p);
            boolean second=part!=null&&part.tick==now&&shot!=null&&part.entity==shot.getId();
            if(r>0&&(second||Defense.until(p,REAR)<=now)){
                dir=incoming(p,source);
                if(second||Steel.face(p).dot(dir)<-.5){
                    hp*=1-pct(REAR,r)*.01f;
                    if(!second){
                        rear=true;Defense.spend(p,REAR);
                        if(shot!=null)rearShot.put(p,new Shot(shot.getId(),now));
                        Steel.show(p,REAR,r,at(p,dir),dir);
                        p.playNotifySound(SoundEvents.SHIELD_BLOCK,net.minecraft.sounds.SoundSource.PLAYERS,.43f,1.44f);
                    }
                }
            }
        }
        if(kind==SKIN&&danger&&origin instanceof LivingEntity foe&&foe.isAlive()&&Defense.raised(Defense.spikes,p)){
            float back=Math.min(4,hp*.01f*pct(SPINES,Defense.spikes.get(p).rank()));
            if(back>0){
                hp-=back;pending.put(p,new Return(source,foe,back));
            }
        }
        if(resist>0&&!rear&&shimmer.getOrDefault(p,-1L)<=now){
            shimmer.put(p,now+(kind==BLOOD||kind==HEAT?12:5));
            if(dir==null)dir=incoming(p,source);
            Steel.show(p,kind,level,at(p,dir),dir);
        }
        return hp;
    }
    static void after(ServerPlayer p,DamageSource source,float lost){
        Return r=pending.remove(p);
        if(r!=null&&source==r.src&&Aim.live(p,r.attacker)&&hostile(p,r.attacker)){
            Steel.impact(p,r.attacker,SPINES,-1);
            // Use vanilla retaliation so damage protection and attribution still work.
            r.attacker.hurt(p.damageSources().thorns(p),r.hp);
            Defense.sound(p,SoundEvents.TRIDENT_HIT,.49f,1.3f);
        }
        float threshold=.3f*p.getMaxHealth();
        if(lost<=0||p.getHealth()<=0||p.getHealth()>=threshold||p.getHealth()+lost+.0001f<threshold||
            !hostile(p,source.getEntity())||kind(source)==RETURN||!Defense.valid(p))return;
        int level=DefenseSkills.owned(p,BOOK);
        if(level<1||Defense.until(p,BOOK)>Melee.now(p))return;
        Defense.spend(p,BOOK);
        // A second transition requires healing back above the threshold first.
        int gain=level==1?10:15;
        Melee.energy(p,Melee.energy(p)+gain);
        Steel.show(p,BOOK,level,p.position(),Steel.face(p));
        Defense.sound(p,SoundEvents.BEACON_POWER_SELECT,.42f,1.3f);
        Defense.sound(p,SoundEvents.ARMOR_EQUIP_IRON.value(),.58f,.78f);
    }
    static void clean(ServerPlayer p){rearShot.remove(p);pending.remove(p);shimmer.remove(p);}
    static void reset(){rearShot.clear();pending.clear();shimmer.clear();}
}
