package fw.witchvisual;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraft.core.BlockPos;
import static fw.witchvisual.WitchContact.Mark.*;

/** Independent damageable orbiting ice crystal. The witch owns persistent HP, never the transient entity. */
public final class WitchCrystal extends PathfinderMob {
    public static final float MAX_HP=12f, HALF_HEIGHT=.28f;
    private static final EntityDataAccessor<Integer> OWNER=SynchedEntityData.defineId(WitchCrystal.class,EntityDataSerializers.INT),INDEX=SynchedEntityData.defineId(WitchCrystal.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ACTIVE=SynchedEntityData.defineId(WitchCrystal.class,EntityDataSerializers.BOOLEAN);
    private WitchMob owner;
    public WitchCrystal(EntityType<? extends WitchCrystal> type,Level l){super(type,l);setNoAi(true);setNoGravity(true);noPhysics=true;setPersistenceRequired();}
    @Override protected void registerGoals(){}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(OWNER,-1);b.define(INDEX,0);b.define(ACTIVE,false);}
    public int index(){return entityData.get(INDEX);} public boolean active(){return entityData.get(ACTIVE);}
    public WitchMob owner(){if(!level().isClientSide)return owner;Entity e=level().getEntity(entityData.get(OWNER));return e instanceof WitchMob w?w:null;}
    void initialize(WitchMob witch,int i,float hp){owner=witch;entityData.set(OWNER,witch.getId());entityData.set(INDEX,i);setHealth(hp);}
    private boolean clear(Vec3 p){return level().hasChunkAt(BlockPos.containing(p))&&!level().getBlockCollisions(this,new AABB(p.x-.25,p.y-HALF_HEIGHT,p.z-.25,p.x+.25,p.y+HALF_HEIGHT,p.z+.25)).iterator().hasNext();}
    void follow(WitchCrystalTracks.Pose pose){
        if(pose.scale()<.12f||owner!=null&&owner.inTransit()){entityData.set(ACTIVE,false);Vec3 at=pose.center();setPos(at.x,at.y-HALF_HEIGHT,at.z);setDeltaMovement(Vec3.ZERO);return;}
        Vec3 ideal=pose.center(),at=ideal;
        // Never position a real hitbox inside a block. Minor offsets preserve the authored orbit in sparse woods.
        if(!clear(at)){at=null;for(double dy:new double[]{0,.35,-.35,.7,-.7}){for(int j=0;j<8;j++){double a=j*Math.PI/4;Vec3 p=ideal.add(Math.cos(a)*.58,dy,Math.sin(a)*.58);if(clear(p)){at=p;break;}}if(at!=null)break;}}
        if(at==null){entityData.set(ACTIVE,false);return;}
        boolean was=active();setPos(at.x,at.y-HALF_HEIGHT,at.z);setYRot(pose.yaw());setDeltaMovement(Vec3.ZERO);if(!was)setOldPosAndRot();entityData.set(ACTIVE,true);
    }
    @Override public void tick(){
        super.tick();setDeltaMovement(Vec3.ZERO);
        if(!level().isClientSide&&(owner==null||owner.isRemoved()||!owner.isAlive()||owner.phase()!=2||owner.isNoAi()||(owner.destroyedMask()&(1<<index()))!=0))discard();
    }
    @Override public boolean isPickable(){return active()&&!isRemoved();}
    @Override public boolean isAttackable(){return active()&&!isRemoved();}
    @Override public boolean isPushable(){return false;}
    @Override public boolean canBeCollidedWith(){return false;}
    @Override public void push(Entity e){}
    @Override public void knockback(double strength,double x,double z){}
    @Override public boolean hurt(DamageSource source,float amount){
        if(level().isClientSide||!active()||owner==null||owner.isRemoved()||!owner.isAlive()||isRemoved()||!(source.getEntity() instanceof Player p)||p.isSpectator()||amount<=0)return false;
        // Standard weapon damage and immunity frames; no fall, suffocation or unrelated environmental damage.
        boolean applied=super.hurt(source,amount);
        if(applied&&!isRemoved()){owner.crystalHealthChanged(index(),getHealth());if(level() instanceof ServerLevel l)SNAP.at(l,position().add(0,HALF_HEIGHT,0));playSound(net.minecraft.sounds.SoundEvents.GLASS_HIT,.75f,1.3f);}
        return applied;
    }
    @Override public void die(DamageSource source){
        if(level() instanceof ServerLevel l&&!isRemoved()){
            if(owner!=null)owner.crystalHealthChanged(index(),0);
            FRACTURE.at(l,position().add(0,HALF_HEIGHT,0));l.playSound(null,blockPosition(),net.minecraft.sounds.SoundEvents.GLASS_BREAK,net.minecraft.sounds.SoundSource.HOSTILE,1f,1.1f);
            discard();
        }
    }
    @Override public boolean shouldBeSaved(){return false;}
    @Override public boolean save(CompoundTag t){return false;}
    @Override public boolean saveAsPassenger(CompoundTag t){return false;}
    @Override protected boolean shouldDropLoot(){return false;}
    @Override public boolean shouldDropExperience(){return false;}
}
