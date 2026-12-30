package fw.aware;

import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static fw.aware.NightGear.*;
import static fw.aware.NightSignal.*;
import static northatlas.ArcherySkills.*;
import java.util.*;

@EventBusSubscriber(modid="frosteye")
public final class NightBow {
    static final long MASK=(31L<<25)|(1L<<39);
    static boolean equipped(ServerPlayer p){return (pair(p).mask&MASK)!=0;}
    static NightBow of(ServerPlayer p){return pair(p).bow;}
    ArrowFlight.Shot hanging;
    ServerPlayer defender;
    long bell,blink,lift,hover;
    double height,up;
    boolean rising,standing;
    NightField camera;
    Vec3 root;
    ServerLevel level;
    static boolean watching(ServerPlayer p){var pair=pairs.get(p);return pair!=null&&pair.bow.camera!=null&&pair.bow.camera.live();}
    static void launch(ServerPlayer p,ArrowFlight.Shot s,Archery.Release release){
        if(!equipped(p))return;
        if(has(p,25)&&release.ammo().is(Items.ARROW)){
            var old=NightField.find(p,25);if(old!=null)old.close();
            s.amber=true;of(p).blink=s.time;
        }
        s.lens=ready(p,27);
        s.horn=ready(p,29)&&s.full;
    }
    static void lodge(ArrowFlight.Shot s,AbstractArrow arrow,BlockHitResult block){
        var p=s.p;if(!equipped(p)||s.mode==RAIN)return;
        var q=of(p);
        Vec3 n=Vec3.atLowerCornerOf(block.getDirection().getNormal()),v=block.getLocation().add(n.scale(.17));
        if(s.amber&&has(p,25)&&s.time==q.blink&&!s.lit){
            s.lit=true;var a=new NightField(p,25,v,200);
            a.projectile=arrow;a.block=block.getBlockPos().immutable();a.face=n;a.to=v.add(n);a.start();
            Solitary.chime(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.64f);
        }
        if(!s.lens||!ready(p,27)||!p.isShiftKeyDown()||NightMoves.busy(p)||!NightMoves.grounded(p)||p.isPassenger()||
            p.getEyePosition().distanceToSqr(v)>576||!Melee.clear(p,p.getEyePosition(),v)||!Aim.permitted(p,BlockPos.containing(v)))return;
        Vec3 tip=block.getLocation().add(n.scale(.26));
        if(!p.level().noCollision(new AABB(tip,tip).inflate(.09))||!Melee.clear(p,v,tip))return;
        var a=new NightField(p,27,tip,60);a.projectile=arrow;a.block=block.getBlockPos().immutable();
        a.style=block.getDirection().get3DDataValue();a.to=tip.add(p.getEyePosition().subtract(tip).normalize());
        q.root=p.position();q.camera=a;s.lens=false;a.start();delay(p,27,360);
        Hunt.lock(p);p.stopUsingItem();Solitary.chime(p,SoundEvents.SPYGLASS_USE,1.28f);
    }
    static void strike(ArrowFlight.Shot s,LivingEntity x,Vec3 at){
        var p=s.p;if(!equipped(p))return;
        if(s.amber&&!s.lit&&has(p,25)&&of(p).blink==s.time){
            var a=new NightField(p,25,at,60);a.style=1;a.target=x;a.start();s.lit=true;
        }
        if(s.horn&&ready(p,29)&&s.origin.distanceToSqr(Omen.middle(x))<=18*18){
            s.horn=false;boar(p,x);
        }
    }
    static void boar(ServerPlayer p,LivingEntity enemy){
        var from=Aim.floor(p,p.position(),.6,2.4);var dest=Aim.floor(p,enemy.position(),.8,2.2);
        if(from==null||dest==null)return;
        var dir=dest.subtract(from).multiply(1,0,1).normalize();
        if(dir.lengthSqr()<.54)return;
        double distance=Math.min(18,dest.subtract(from).horizontalDistance());
        Vec3 last=from;
        for(double r=.25;r<distance+.249;r+=.25){
            var spot=from.add(dir.scale(Math.min(distance,r))).with(Direction.Axis.Y,last.y);
            var ground=Aim.floor(p,spot,.69,.78);
            if(ground==null||!Aim.dry(p,ground,.72,.98)||!Aim.permitted(p,BlockPos.containing(ground))||
               !Melee.clear(p,last.add(0,.63,0),ground.add(0,.63,0)))break;
            last=ground;
        }
        double length=last.subtract(from).horizontalDistance();
        if(length<.1)return;
        var a=new NightField(p,29,from,21+(int)Math.ceil(length/.72));
        a.to=last;a.face=dir;a.radius=length;a.step=from;a.start();
        delay(p,29,720);Solitary.chime(p,SoundEvents.RAVAGER_ROAR,1.58f);
    }
    static void charge(NightField a,int age){
        if(age<20)return;
        var p=a.p;
        Vec3 next=a.at.add(a.face.scale(Math.min(a.radius,(age-19)*.72))).with(Direction.Axis.Y,a.step.y);
        var point=Aim.floor(p,next,.72,.83);
        if(point==null||!Aim.dry(p,point,.72,.98)||!Aim.permitted(p,BlockPos.containing(point))||
            !Melee.clear(p,a.step.add(0,.62,0),point.add(0,.62,0))){a.close();a.burst(a.step);return;}
        a.step=point;
        if(age%4==0)a.level.playSound(null,BlockPos.containing(point),SoundEvents.HORSE_STEP,SoundSource.PLAYERS,.57f,.73f);
        for(var foe:Aim.around(p,point,.82,8,null)){
            if(Math.abs(foe.getY()-point.y)>1.21||!a.touched.add(foe.getUUID()))continue;
            Runes.damage(Magic.of(p),foe,0,3,true);
            if(!Crush.fixed(foe)&&!DefenseTargets.boss(foe)&&foe.isAlive()){
                var v=foe.getDeltaMovement();foe.setDeltaMovement(v.x+.13*a.face.x,Math.max(.43,v.y),v.z+.13*a.face.z);foe.hurtMarked=true;
            }
            fx(p,foe,329,a.touched.size(),12,point,Omen.middle(foe));
            if(a.touched.size()>=2){a.close();return;}
        }
    }
    static boolean still(NightField a){
        return a.projectile!=null&&!a.projectile.isRemoved()&&a.projectile.level()==a.level&&a.level.hasChunkAt(a.block)
            &&(a.level.getGameTime()==a.born||ArrowFlight.access(a.projectile).frosteye$lodged())&&a.projectile.distanceToSqr(a.at)<.99;
    }
    static void light(NightField a){
        if(a.target!=null){
            if(!Aim.live(a.p,a.target))a.close();
        }else if(!still(a))a.close();
    }
    void shut(ServerPlayer p){
        if(camera!=null){camera.close();camera=null;root=null;p.playNotifySound(SoundEvents.SPYGLASS_STOP_USING,SoundSource.PLAYERS,.72f,.96f);}
        if(hover!=0){hover=0;stop(p,28);}
    }
    void watch(ServerPlayer p){
        var a=camera;
        if(!a.live()||!has(p,27)||!p.isShiftKeyDown()||!still(a)||p.isSleeping()||p.isPassenger()||p.containerMenu!=p.inventoryMenu||
            !Aim.permitted(p,BlockPos.containing(a.at))||!Melee.clear(p,p.getEyePosition(),a.at)||p.getEyePosition().distanceToSqr(a.at)>576){
            shut(p);return;
        }
        if(root.distanceToSqr(p.position())>.004){
            if(root.distanceToSqr(p.position())>.56||!Aim.dry(p,root,p.getBbWidth(),p.getBbHeight())){shut(p);return;}
            p.connection.teleport(root.x,root.y,root.z,p.getYRot(),p.getXRot());
        }
        Hunt.lock(p);
    }
    static void chime(ServerPlayer p,ServerPlayer x,ArrowFlight.Shot shot){
        if(!ready(p,26)||!Aim.enemy(p,x)||shot.mode==RAIN)return;
        var q=of(p);long t=Melee.now(p);
        if(q.hanging==shot)return;
        if(q.bell>t&&x==q.defender){
            stop(p,26);q.bell=0;q.defender=null;q.hanging=null;
            ItemStack shield=x.getUseItem();
            if(NorthArms.isShield(shield)){
                NightTricks.shard(x,shield);
                x.getCooldowns().addCooldown(shield.getItem(),30);x.stopUsingItem();
                delay(p,26,360);fx(p,x,326,0,17,Omen.middle(x),x.getEyePosition());
                x.level().playSound(null,x.blockPosition(),SoundEvents.BELL_BLOCK,SoundSource.PLAYERS,.87f,1.9f);
            }
        }else{
            q.hanging=shot;q.bell=t+80;q.defender=x;fx(p,x,26,0,80,Omen.middle(x),x.getEyePosition());
            x.level().playSound(null,x.blockPosition(),SoundEvents.AMETHYST_CLUSTER_HIT,SoundSource.PLAYERS,.88f,1.63f);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void shield(LivingShieldBlockEvent e){
        if(!(e.getEntity() instanceof ServerPlayer x)||!e.getBlocked()||!e.getOriginalBlock()||e.getBlockedDamage()<=0||
            !(e.getDamageSource().getDirectEntity() instanceof AbstractArrow arrow)||!NorthArms.isShield(x.getUseItem()))return;
        var f=ArrowFlight.flying.get(arrow);if(f!=null)chime(f.shot.p,x,f.shot);
    }
    @SubscribeEvent public static void wound(LivingDamageEvent.Post e){
        if(e.getNewDamage()>0&&e.getEntity() instanceof ServerPlayer p&&pairs.containsKey(p))of(p).shut(p);
    }
    static boolean drawn(ServerPlayer p){
        return p.isUsingItem()&&Archery.bow(p.getUseItem())&&p.getTicksUsingItem()>=20&&p.getProjectile(p.getUseItem()).getItem() instanceof ArrowItem;
    }
    void move(ServerPlayer p,long time){
        boolean ground=NightMoves.grounded(p);
        double speed=p.getY()-height;height=p.getY();
        if(hover!=0&&(ground||!has(p,28)||time>=hover||!drawn(p)||p.isInWaterOrBubble()||p.isFallFlying()||p.isPassenger()))shut(p);
        if(ground){rising=false;standing=true;up=p.getY();return;}
        // A movement update can be split across ticks or batched with the
        // next one. A missing packet on the way up is not the jump apex.
        if(standing&&Math.abs(height-up)>.04){
            rising=height>up+.12&&height-up<1.38;
            standing=false;lift=time;
        }
        if(rising&&speed<-.002){
            rising=false;
            if(ready(p,28)&&time-lift<=15&&height>up+.32&&drawn(p)&&!p.getAbilities().flying&&!p.isPassenger()&&!p.isFallFlying()){
                hover=time+30;delay(p,28,240);show(p,28,0,30,p.position());Solitary.chime(p,SoundEvents.BREEZE_SLIDE,1.62f);
            }
        }
        // Neither the server fall accumulator nor the client gravity flag is reset.
        if(hover>time){
            var v=p.getDeltaMovement();
            if(v.y<-.035)p.setDeltaMovement(v.x,-.035,v.z);
            if(speed<-.145&&speed>-.8)p.hurtMarked=true;
        }
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!pairs.containsKey(p))return;
        var b=of(p);
        if(!equipped(p)&&b.camera==null&&b.hover==0&&b.defender==null)return;
        long t=Melee.now(p);
        if(b.level!=p.level()||!p.isAlive()||p.isSpectator()){
            b.level=p.serverLevel();b.standing=false;b.height=p.getY();b.shut(p);b.bell=0;b.hanging=null;b.defender=null;
            if(!p.isAlive()||p.isSpectator())return;
        }
        if(b.defender!=null&&(t>=b.bell||!Aim.live(p,b.defender))){b.defender=null;b.hanging=null;}
        if(b.camera!=null)b.watch(p);
        if(has(p,28)||b.hover!=0)b.move(p,t);
    }
}
