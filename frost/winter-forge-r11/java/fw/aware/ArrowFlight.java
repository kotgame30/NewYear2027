package fw.aware;

import fw.aware.mixin.BowAccess;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static northatlas.ArcherySkills.*;

/** No synthetic damage source. Vanilla computes the arrow's kinetic damage,
 * enchantment and critical roll, then the skill modifies this one impact. */
@EventBusSubscriber(modid="frosteye")
public final class ArrowFlight {
    static final String VOLATILE="frosteye:bow_flight";
    static final Map<AbstractArrow,Flight> flying=new IdentityHashMap<>();
    static final class Shot {
        final ServerPlayer p;
        final int ranks,mode;
        ArrowRain.Volley rain;
        final Vec3 origin;
        final boolean full;
        boolean amber,lens,horn,lit;
        boolean stars,north,radiant,gained;
        final long time;
        final Set<UUID> touched=new HashSet<>();
        Shot(ServerPlayer p,int ranks,int mode,Vec3 at,boolean full){
            this.p=p;this.ranks=ranks;this.mode=mode;origin=at;this.full=full;time=Melee.now(p);
        }
    }
    static final class Flight {
        final Shot shot;
        LivingEntity target;
        Vec3 contact,velocity;
        int n;
        boolean head,landed,shield;
        BlockHitResult wall;
        Flight(Shot s){shot=s;}
    }
    static BowAccess access(AbstractArrow a){return (BowAccess)a;}
    static void attach(ServerPlayer p,Shot shot,AbstractArrow arrow,int lane){
        if(shot.mode==PIERCE||shot.mode==RAIN)arrow.getPersistentData().putInt(VOLATILE,shot.mode);
        if(shot.mode==PIERCE)access(arrow).frosteye$pierce((byte)2);
        flying.put(arrow,new Flight(shot));
        if(shot.mode!=0||shot.full&&decode(shot.ranks,ARC)>0)
            BowSignal.fx(p.serverLevel(),BowSignal.NOTCH,arrow.getId(),shot.mode,lane,arrow.position(),arrow.getDeltaMovement());
    }
    // A chunk can be saved before the dimension/owner cleanup runs.
    // Never let a restored skill arrow inherit vanilla shield bypass,
    // or restore an expired shower without its warning. Crossbows are untouched.
    @SubscribeEvent(priority=EventPriority.HIGH) public static void resume(EntityJoinLevelEvent e){
        if(!e.loadedFromDisk()||e.getLevel().isClientSide||!(e.getEntity() instanceof AbstractArrow a))return;
        var tag=a.getPersistentData();int technique=tag.getInt(VOLATILE);
        if(technique==0)return;
        tag.remove(VOLATILE);
        if(technique==RAIN)e.setCanceled(true);
        if(technique==PIERCE)access(a).frosteye$pierce((byte)0);
    }
    static void forget(ServerPlayer p){
        flying.entrySet().removeIf(entry->{
            if(entry.getValue().shot.p!=p)return false;
            end(entry.getKey(),entry.getValue());return true;
        });
    }
    static void end(AbstractArrow a,Flight f){
        if(f.shot.mode==PIERCE&&a.getPierceLevel()>0)access(a).frosteye$pierce((byte)0);
        if((f.shot.mode==RAIN||a.getPersistentData().getBoolean("wf.ray"))&&!a.isRemoved())a.discard();
    }
    static boolean protectedTarget(ServerPlayer p,LivingEntity x){
        if(p==x||Aim.allied(p,x)||x.isSpectator())return true;
        if(x instanceof Eidolon e)return e.kind()!=Chapters.COPY||!e.canBeAttackedBy(p);
        if(x instanceof OwnableEntity pet&&pet.getOwner()!=null&&Aim.friend(p,pet.getOwner()))return true;
        return x instanceof Player v&&(v.isCreative()||!p.canHarmPlayer(v)||!p.getServer().isPvpAllowed());
    }
    // Vanilla's entity hit can carry the victim's origin instead of a surface
    // point. Reconstruct the entry point along this tick's swept segment.
    static Vec3 contact(AbstractArrow a,Entity x){
        Vec3 from=a.position(),to=from.add(a.getDeltaMovement());
        AABB body=x.getBoundingBox();
        if(body.contains(from))return from;
        return body.clip(from,to).orElseGet(()->body.inflate(.3).clip(from,to).orElse(from));
    }
    static boolean head(LivingEntity x,Vec3 pt){
        if(DefenseTargets.boss(x)||x.isSwimming()||x.isFallFlying()||x.isSleeping()||x.getTags().contains("fw_no_head"))return false;
        // A projected eye region is credible only on upright mobs.
        if(!(x instanceof Player||x instanceof Zombie||x instanceof AbstractSkeleton
            ||x instanceof AbstractIllager||x instanceof Witch||x instanceof Creeper
            ||x instanceof net.minecraft.world.entity.monster.piglin.AbstractPiglin
            ||x instanceof net.minecraft.world.entity.monster.breeze.Breeze||x.getTags().contains("fw_headshot")))return false;
        double h=x.getBbHeight(),r=x.getBbWidth()*.55;
        return pt.y>=Math.max(x.getY()+h*.68,x.getEyeY()-h*.151)&&pt.y<=x.getY()+h+.07
                &&Math.abs(pt.x-x.getX())<=r+.08&&Math.abs(pt.z-x.getZ())<=r+.08;
    }
    static void finishWire(Shot s,AbstractArrow a,BlockHitResult b){
        var state=Archery.active.get(s.p);
        if(state==null||state.mode!=WIRE||state.wireShot!=a.getId())return;
        state.wireShot=0;
        if(b==null){Cloak.msg(s.p,"Растяжка · нужна стена");state.clear(s.p);}
        else Hunt.wall(s.p,state,a,b);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void impact(ProjectileImpactEvent e){
        if(!(e.getProjectile() instanceof AbstractArrow a)||a.level().isClientSide)return;
        Flight f=flying.get(a);if(f==null)return;
        Shot s=f.shot;ServerPlayer p=s.p;
        if(!Defense.valid(p)||p.level()!=a.level()||a.getOwner()!=p){
            end(a,f);flying.remove(a);return;
        }
        var result=e.getRayTraceResult();
        if(result instanceof BlockHitResult block){
            Vec3 at=block.getLocation();f.wall=null;
            if(s.mode!=RAIN)NightBow.lodge(s,a,block);
            if(s.mode==WIRE)finishWire(s,a,block);
            if(s.mode==LURE)Hunt.whistle(p,at,decode(s.ranks,LURE));
            if(s.mode!=0&&s.mode!=WIRE&&s.mode!=LURE)
                BowSignal.fx(p.serverLevel(),BowSignal.MISSED,a.getId(),s.mode,block.getDirection().get3DDataValue(),at,
                        s.mode==RAIN?a.getDeltaMovement():Vec3.atLowerCornerOf(block.getDirection().getNormal()));
            if(s.mode==PIERCE)a.getPersistentData().remove(VOLATILE);
            if(s.mode==RAIN){
                e.setCanceled(true);a.discard();
                if((a.getId()&3)==0)a.level().playSound(null,block.getBlockPos(),net.minecraft.sounds.SoundEvents.ARROW_HIT,
                    net.minecraft.sounds.SoundSource.PLAYERS,.55f,.81f+(a.getId()%9)*.055f);
            }
            flying.remove(a);return;
        }
        if(!(result instanceof EntityHitResult hit))return;
        if(s.mode==WIRE)finishWire(s,a,null);
        if(!(hit.getEntity() instanceof LivingEntity x)){
            if(s.mode==PIERCE)access(a).frosteye$pierce((byte)0);
            if(s.mode==RAIN){e.setCanceled(true);a.discard();}
            flying.remove(a);return;
        }
        if(protectedTarget(p,x)||s.mode==RAIN&&(!Aim.enemy(p,x)||x instanceof Mob m&&DefenseTargets.ambient(m)||ArrowRain.sheltered(x))){
            if(s.mode!=0){e.setCanceled(true);a.discard();}
            flying.remove(a);return;
        }
        if(!s.touched.add(x.getUUID())){
            // The fan is one attack even if the victim is wide enough to take every lane.
            e.setCanceled(true);a.discard();flying.remove(a);return;
        }
        f.n++;f.target=x;f.contact=contact(a,x);f.velocity=a.getDeltaMovement();f.landed=false;
        f.head=s.mode!=RAIN&&decode(s.ranks,MARK)>0&&head(x,f.contact);
        if(s.mode==PIERCE){
            // Vanilla piercing explicitly bypasses shields. Evaluate the original
            // facing rule without that flag and restore piercing only on a pass.
            access(a).frosteye$pierce((byte)0);
            f.shield=x.isDamageSourceBlocked(a.damageSources().arrow(a,p));
            if(!f.shield&&f.n<3){
                access(a).frosteye$pierce((byte)2);
                // Vanilla clears its block result when it finds an entity in the
                // same segment. Preserve that stop so a thin wall cannot be skipped.
                var wall=a.level().clip(new ClipContext(a.position(),a.position().add(f.velocity),
                        ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a));
                f.wall=wall.getType()==HitResult.Type.BLOCK?wall:null;
            }else f.wall=null;
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGH) public static void pre(LivingIncomingDamageEvent e){
        if(!(e.getSource().getDirectEntity() instanceof AbstractArrow a))return;
        Flight f=flying.get(a);
        if(f==null||f.target!=e.getEntity()||f.shield||f.landed)return;
        float factor=switch(f.shot.mode){
            case RAPID->.8f;case PIERCE->f.n==1?1f:f.n==2?.75f:.5f;default->1f;
        };
        if(f.head)factor*=decode(f.shot.ranks,MARK)>=2?1.25f:1.15f;
        // The extra point belongs only to the owner's fully drawn ordinary arrow.
        // Skill volleys, rain and the five spectral lanes never multiply that bonus.
        boolean mainStar=f.shot.stars&&f.shot.full&&f.shot.mode==0&&!a.getPersistentData().getBoolean("wf.ray");
        if(e.getAmount()>0&&(factor!=1||mainStar))e.setAmount(e.getAmount()*factor+(mainStar?1:0));
    }
    @SubscribeEvent public static void post(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0||!(e.getSource().getDirectEntity() instanceof AbstractArrow a))return;
        Flight f=flying.get(a);LivingEntity x=e.getEntity();
        if(f==null||f.target!=x||f.landed||f.shield)return;
        f.landed=true;var s=f.shot;ServerPlayer p=s.p;
        if(s.mode==RAIN){
            NorthernBow.cold(p,s.rain,x);
            BowSignal.fx(p.serverLevel(),BowSignal.IMPACT,a.getId(),RAIN,0,f.contact,f.velocity);return;
        }
        boolean enemy=Aim.enemy(p,x)&&!(x instanceof Mob m&&DefenseTargets.ambient(m));
        if(!enemy&&s.stars&&!x.isAlive()&&!(x instanceof Mob killed&&DefenseTargets.ambient(killed)))SteelShot.starHit(s,x,f.contact);
        if(f.head||s.mode!=0){
            BowSignal.fx(p.serverLevel(),f.head?BowSignal.HEAD:BowSignal.IMPACT,a.getId(),s.mode,f.n,f.contact,f.velocity);
            if(f.head)p.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,net.minecraft.sounds.SoundSource.PLAYERS,.53f,1.66f);
        }
        if(enemy){SteelShot.starHit(s,x,f.contact);NightBow.strike(s,x,f.contact);Hunt.wound(s,x,f.velocity,f.contact);}
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        for(var it=flying.entrySet().iterator();it.hasNext();){
            var pair=it.next();var a=pair.getKey();var f=pair.getValue();var s=f.shot;
            if(a.isRemoved()||access(a).frosteye$lodged()||a.getOwner()!=s.p||!s.p.isAlive()
                ||a.level()!=s.p.level()||Melee.now(s.p)-s.time>(s.mode==RAIN?60:240)){
                if(s.mode==WIRE)finishWire(s,a,null);
                end(a,f);it.remove();continue;
            }
            if(f.target==null)continue;
            if(f.shield||!f.landed||f.velocity.dot(a.getDeltaMovement())<=0){
                end(a,f);it.remove();continue;
            }
            if(f.wall!=null){
                Vec3 stop=f.wall.getLocation();
                a.setPos(stop.subtract(f.velocity.normalize().scale(.08)));
                NightBow.lodge(s,a,f.wall);
                access(a).frosteye$block(f.wall);
                a.setPos(stop.subtract(f.velocity.normalize().scale(.05)));
                a.hurtMarked=true;it.remove();continue;
            }
            f.target=null;
        }
    }
}
