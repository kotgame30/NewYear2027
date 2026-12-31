package fw.beast;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Two distinct bolt cycles. Projectiles are owned by the original skeleton,
 * including its weapon stack, so a creeper killed by that shot drops a record. */
final class HuntPatrol {
    private final Hunt h;
    private final ServerLevel l;
    private final AbstractSkeleton mob;
    private final boolean ranger;
    private int next, phase, until, target, scan, reposition, patrolIndex;
    private BlockPos cover;
    private Vec3 sight;
    private boolean fired;
    HuntPatrol(Hunt hunt){
        h=hunt;l=h.level;mob=(AbstractSkeleton)h.mob;
        ranger=h.kind.equals("keeper");
    }
    void start(){
        phase=0;
        next=mob.tickCount+5;
        if(ranger)reposition=mob.tickCount+45;
        patrolIndex=mob.getId();
    }
    private void set(int stage,String name,int ticks){
        phase=stage;until=mob.tickCount+ticks;h.play(name,ticks);
    }
    private boolean canAim(LivingEntity p){
        return p!=null && p.isAlive() && p.level()==l && mob.distanceToSqr(p)<h.range*h.range &&
            mob.hasLineOfSight(p) && (!(p instanceof ServerPlayer player)||h.canNotice(player));
    }
    void tick(ServerPlayer p){
        int now=mob.tickCount;
        if(phase==4){
            h.halt();
            int left=until-now;
            if(left==43 || left==16){
                h.sound(ranger?SoundEvents.CROSSBOW_LOADING_MIDDLE.value():SoundEvents.TRIPWIRE_CLICK_ON,.94f,left>30?.94f:1.42f);
                h.fx(ParticleTypes.WAX_OFF,mob.getEyePosition().add(mob.getLookAngle().scale(.54)),3,.088,.028);
            }
            if(left<=0){phase=0;next=now+5;}
            return;
        }
        if(phase!=0){
            h.halt();
            LivingEntity marked=l.getEntity(target) instanceof LivingEntity e?e:null;
            if(phase==3){
                if(!fired && now>=until-16){
                    fired=true;
                    // Committed to the previously signalled line. Stepping
                    // aside or ducking behind a wall actually evades the shot.
                    if(marked!=null && marked.isAlive() && (!(marked instanceof ServerPlayer sp)||Bestiary.valid(sp)))
                        shoot(sight);
                }
                if(now>=until){
                    h.sound(SoundEvents.IRON_TRAPDOOR_CLOSE,.69f,1.66f);
                    set(4,"reload",48);
                }
                return;
            }
            if(!canAim(marked)){
                phase=0;next=now+13;Bestiary.stop(mob);return;
            }
            h.face(marked);
            if(now>=until){
                if(ranger&&phase==1){
                    set(2,"hold",30);
                    h.sound(SoundEvents.POWDER_SNOW_STEP,.91f,.52f);
                }else{
                    sight=new Vec3(marked.getX(),marked.getY(.57),marked.getZ());
                    fired=false;
                    set(3,"fire",20);
                }
            }
            return;
        }
        LivingEntity foe=mob.getTarget()!=null&&!(mob.getTarget() instanceof net.minecraft.world.entity.player.Player)
                ?mob.getTarget():p;
        if(!mob.getMainHandItem().is(Items.BOW)&&!mob.getOffhandItem().is(Items.BOW)){
            // Keep the melee fallback for a disarmed skeleton.
            if(foe!=null&&foe.isAlive()&&mob.distanceToSqr(foe)<324){
                if(now%10==0)h.move(foe.position(),1.08);
                if(now>=next&&h.hit(foe,2.1))next=now+22;
            }else patrol();
            return;
        }
        boolean visible=canAim(foe);
        if(visible && now>=next){
            boolean far=mob.distanceToSqr(foe)>44;
            if(ranger && far && !snow(foe) && now<reposition){
                h.halt();h.face(foe);h.loop("ambush",60);return;
            }
            h.halt();h.face(foe);
            target=foe.getId();
            set(1,"aim",ranger?28:24);
            h.sound(ranger?SoundEvents.CROSSBOW_QUICK_CHARGE_1.value():SoundEvents.COPPER_BULB_TURN_ON,.75f,.84f);
            reposition=now+172;
        }else if(!visible){
            if(ranger && p!=null && mob.distanceToSqr(p)<361 && cover!=null && now%33==0){
                Vec3 toward=p.position().subtract(mob.position()).multiply(1,0,1).normalize();
                double side=(now/33)%2==0?1.5:-1.5;
                h.move(Vec3.atBottomCenterOf(cover).add(-toward.z*side,0,toward.x*side),.85);
            }else patrol();
        }
    }
    private boolean snow(LivingEntity p){
        BlockPos at=p.blockPosition();
        return l.getBlockState(at).is(Blocks.SNOW)||l.getBlockState(at.below()).is(BlockTags.SNOW)||
               l.getBlockState(at.below()).is(BlockTags.ICE);
    }
    private void patrol(){
        int now=mob.tickCount;
        if(now<scan){
            if(!mob.getNavigation().isDone())h.loop(ranger?"stalk":"march",ranger?40:28);
            else if(ranger&&cover!=null)h.loop("ambush",60);
            else h.loop(ranger?"track":"scan",56);
            return;
        }
        scan=now+74+mob.getRandom().nextInt(40);
        if(ranger){
            if(cover==null || mob.distanceToSqr(Vec3.atCenterOf(cover))>169)cover=tree();
            if(cover!=null){
                Vec3 pos=Vec3.atBottomCenterOf(cover);
                if(mob.distanceToSqr(pos)>2.25)h.move(pos,.85);
                else h.halt();
                reposition=now+47;
                return;
            }
        }
        Vec3 post=HuntLandmarks.post(mob,++patrolIndex);
        if(post!=null)h.move(post,.91);
        else{
            Vec3 roam=net.minecraft.world.entity.ai.util.DefaultRandomPos.getPos(mob,7,3);
            if(roam!=null)h.move(roam,.82);
        }
    }
    private BlockPos tree(){
        // Only search loaded ground, at most once per patrol.
        BlockPos center=mob.blockPosition();
        for(int r=1;r<=5;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
            BlockPos stem=center.offset(x,0,z);
            if(!l.hasChunkAt(stem)||!l.getBlockState(stem.above()).is(BlockTags.LOGS))continue;
            BlockPos pos=stem.offset(-Integer.signum(x),0,-Integer.signum(z));
            if(!l.hasChunkAt(pos)||Bestiary.protectedAt(l,pos)||
                !l.getBlockState(pos.below()).isFaceSturdy(l,pos.below(),net.minecraft.core.Direction.UP)||
                !l.noCollision(mob,mob.getBoundingBox().move(Vec3.atBottomCenterOf(pos).subtract(mob.position()))))continue;
            return pos;
        }
        return null;
    }
    private void shoot(Vec3 point){
        ItemStack weapon=mob.getMainHandItem().is(Items.BOW)?mob.getMainHandItem():mob.getOffhandItem();
        if(!weapon.is(Items.BOW))return;
        AbstractArrow round=ProjectileUtil.getMobArrow(mob,new ItemStack(Items.ARROW),1f,weapon);
        if(ranger&&round instanceof Arrow a)a.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,120));
        float velocity=ranger?3.63f:2.86f;
        Vec3 diff=point.subtract(round.position());
        double flight=diff.horizontalDistance()/velocity;
        round.setBaseDamage(ranger?1.87:1.69);
        round.pickup=AbstractArrow.Pickup.DISALLOWED;
        round.shoot(diff.x,diff.y+.025*flight*flight,diff.z,velocity,ranger?.74f:1.91f);
        if(!l.addFreshEntity(round))return;
        Vec3 muzzle=round.position().add(diff.normalize().scale(.77));
        h.fx(ParticleTypes.FLAME,muzzle,5,.079,.065);
        h.fx(ParticleTypes.SMOKE,muzzle,11,.154,.055);
        h.sound(SoundEvents.FIREWORK_ROCKET_BLAST,1.16f,ranger?.68f:1.17f);
        h.sound(SoundEvents.IRON_TRAPDOOR_OPEN,.62f,.72f);
    }
}
