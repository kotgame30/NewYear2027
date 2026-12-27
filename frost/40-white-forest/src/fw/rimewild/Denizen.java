package fw.rimewild;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

final class Denizen extends PathfinderMob {
    private static EntityDataAccessor<Integer> integer(){return SynchedEntityData.defineId(Denizen.class,EntityDataSerializers.INT);}
    private static EntityDataAccessor<Float> decimal(){return SynchedEntityData.defineId(Denizen.class,EntityDataSerializers.FLOAT);}
    static final EntityDataAccessor<String> ACTION=SynchedEntityData.defineId(Denizen.class,EntityDataSerializers.STRING);
    static final EntityDataAccessor<Integer> EPOCH=integer(), FLAGS=integer(), LOST=integer(), WALK=integer(), ECHO=integer();
    static final EntityDataAccessor<Float> X=decimal(),Y=decimal(),Z=decimal(),FACING=decimal();
    static final EntityDataAccessor<org.joml.Vector3f> TRAVEL=SynchedEntityData.defineId(Denizen.class,EntityDataSerializers.VECTOR3);
    static final int FRAUD=1, FOLDED=2, AIR=4;
    final Kin kin;
    final Brain brain;
    final Rig.Pose rig;
    final Breakables breaks;
    final Set<UUID> struck=new HashSet<>();
    Vec3 start=Vec3.ZERO, aim=Vec3.ZERO, lastFoot;
    int still, lastStride, previousWalk, lastSound=-50, awakenedClock, life;
    float path;
    double stepMeter;
    boolean resolve;
    Denizen original;
    Denizen(EntityType<? extends PathfinderMob> t,Level w,Kin k){
        super(t,w);kin=k;
        brain=new Brain(this);rig=new Rig.Pose(k);breaks=new Breakables(this);
        setPersistenceRequired();
        if(k==Kin.HUSHBELL)setNoGravity(true);
        if(k==Kin.WHITEHART)bit(FOLDED,true);
        entityData.set(ACTION,k==Kin.WHITEHART?"awaken":k.idle());
        xpReward=0;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        super.defineSynchedData(b);
        b.define(TRAVEL,new org.joml.Vector3f());
        b.define(ACTION,"idle");b.define(EPOCH,0);b.define(FLAGS,0);b.define(LOST,0);
        b.define(WALK,0);b.define(ECHO,0);b.define(X,0f);b.define(Y,0f);b.define(Z,0f);b.define(FACING,0f);
    }
    ServerLevel realm(){return (ServerLevel)level();}
    boolean flag(int f){return (entityData.get(FLAGS)&f)!=0;}
    void bit(int f,boolean v){int old=entityData.get(FLAGS);entityData.set(FLAGS,v?old|f:old&~f);}
    boolean copy(){return flag(FRAUD);}
    boolean asleep(){return flag(FOLDED);}
    boolean air(){return flag(AIR);}
    int loss(){return entityData.get(LOST);}
    boolean lost(int i){return (loss()&(1<<i))!=0;}
    boolean on(String key){return action().equals(key);}
    String action(){return entityData.get(ACTION);}
    int stamp(){return entityData.get(EPOCH);}
    int age(){return asleep()?0:Math.max(0,(int)level().getGameTime()-stamp());}
    float face(){return entityData.get(FACING);}
    Score.Act act(){return kin.get(action());}
    boolean busy(){return !asleep()&&!act().loop();}
    boolean underground(){return on("burrow")||on("bury")&&age()>8||on("leap")&&age()<5;}
    boolean vanished(){return on("phase")&&age()>=10&&age()<=18||on("emerge")&&age()<9||on("refract");}
    Vec3 focus(){return new Vec3(entityData.get(X),entityData.get(Y),entityData.get(Z));}
    void focus(Vec3 v){
        aim=v;
        entityData.set(X,(float)v.x);entityData.set(Y,(float)v.y);entityData.set(Z,(float)v.z);
    }
    void align(float f){
        setYRot(f);setYBodyRot(f);setYHeadRot(f);entityData.set(FACING,f);
    }
    // These bursts already arrive at one position per server tick. Vanilla's usual
    // three-step catch-up leaves claw strikes behind both the cue and the hit.
    @Override public void lerpTo(double x,double y,double z,float heading,float pitch,int steps){
        int n=switch(action()){
            case "lift","land","burrow","leap","skid","ram","rush","lunge","dive","phase" -> Math.min(steps,1);
            default -> steps;
        };
        super.lerpTo(x,y,z,heading,pitch,n);
    }
    float yaw(float partial){
        return busy()||on("burrow")?face():Mth.rotLerp(partial,yRotO,getYRot());
    }
    float frame(float partial){
        if(asleep())return 0;
        var a=act();int clock=entityData.get(WALK);
        if(a.stride()>0){
            float next=clock/1024f;
            if(level().isClientSide)next=Mth.lerp(partial,previousWalk/1024f,next);
            return (next%1)*a.ticks();
        }
        float t=age()+partial;
        if(on("rush"))t=Burst.gallop(t,loss()==3);
        return a.loop()?t%a.ticks():Math.min(a.ticks(),t);
    }
    void pose(float partial){
        rig.sample(action(),frame(partial),stamp(),age()+partial);
    }
    Vec3 at(String socket){
        pose(0);
        return rig.world(socket,position(),yaw(0));
    }
    Vec3 forward(){return Vec3.directionFromRotation(0,face());}
    void play(String id){play(id,position().add(Vec3.directionFromRotation(0,getYRot()).scale(3)));}
    void play(String id,Vec3 target){
        var next=kin.get(id);
        if(next==null)throw new IllegalArgumentException(kin+" "+id);
        boolean locomote=next.stride()>0&&act().stride()>0;
        start=position();focus(target);struck.clear();resolve=false;
        if(Burst.of(id)!=null)entityData.set(TRAVEL,target.subtract(start).toVector3f());
        if(!locomote){path=0;entityData.set(WALK,0);previousWalk=0;}
        if(!next.loop()||id.equals("burrow")){
            getNavigation().stop();setXxa(0);setZza(0);
            setDeltaMovement(0,isNoGravity()?0:getDeltaMovement().y,0);
            if(!id.equals("hurt")&&!id.equals("death")&&target.subtract(start).horizontalDistanceSqr()>.01)
                align(Combat.yaw(target.subtract(start)));
            else align(getYRot());
        }
        bit(FOLDED,false);
        entityData.set(ACTION,id);entityData.set(EPOCH,(int)level().getGameTime());
        if(!level().isClientSide)cue(0);
    }
    void mood(String id){if(!on(id))play(id);}
    void cue(int time){
        if(asleep())return;
        if(act().loop())time%=act().ticks();
        for(var c:act().cues())if(c.t()==time){
            boolean soft=act().loop()&&!on("burrow");
            if(soft&&(life<1||life<lastSound+95))continue;
            Rimewild.sound(this,c.sound(),getBoundingBox().getCenter(),soft?.38f:.86f);
            lastSound=life;
        }
    }
    @Override protected void playStepSound(BlockPos pos,BlockState state){}
    void feet(){
        double d=lastFoot==null?0:position().subtract(lastFoot).horizontalDistance();
        lastFoot=position();
        if(d>1.3||d<.001)return;
        if(act().stride()>0){
            path+=d/act().stride();
            entityData.set(WALK,Math.round(path*1024));
            if(!on("burrow")){
                stepMeter+=d;
                double stride=kin.flying()?act().stride():act().stride()*(kin==Kin.RUSTLE||kin==Kin.SNOWHARE?1:.5);
                if(stepMeter>=stride&&life>lastStride+4){
                    stepMeter%=stride;lastStride=life;
                    Rimewild.sound(this,"step",position(),kin==Kin.HUSHBELL?.15f:kin.large()?.64f:.32f);
                    if(Combat.frost(level(),position())&&!kin.flying())Flake.POWDER.emit(realm(),position().add(0,.07,0),2,.09,.024);
                }
            }
        }
    }
    @Override public void tick(){
        super.tick();life++;
        if(level().isClientSide()){
            previousWalk=still;still=entityData.get(WALK);
            Burst motion=Burst.of(action());
            if(motion!=null)motion.interpolate(this);
            return;
        }
        if(!isAlive())return;
        if(life==1){
            if(brain.home==null)brain.home=position();
            if(stamp()==0)entityData.set(EPOCH,(int)level().getGameTime());
            if(!busy())align(getYRot());
        }
        int t=age();
        if(t!=0)cue(t);
        if(copy()){
            if(original==null||!original.isAlive()||original.isRemoved()||life>=brain.expiry){
                Flake.ECHO.emit(realm(),getBoundingBox().getCenter(),8,.27,.055);discard();return;
            }
        }
        if(busy())align(face());
        if(!isNoAi()){
            if(copy())brain.mirror();
            else brain.think();
        }
        feet();
        if(!copy())breaks.follow();
    }
    @Override public boolean isPickable(){return super.isPickable()&&!underground()&&!vanished();}
    @Override public boolean isPushable(){return super.isPushable()&&!underground()&&!vanished()&&!copy()&&!kin.large();}
    @Override public boolean hurt(DamageSource src,float n){
        if(level().isClientSide()||!isAlive())return false;
        Entity other=src.getEntity();
        if(copy()){
            if(!on("refract")){
                if(kin==Kin.INVERSE){play("refract");brain.expiry=life+15;}
                else {Flake.ECHO.emit(realm(),getBoundingBox().getCenter(),12,.33,.06);discard();}
            }
            return true;
        }
        if(other!=null&&(underground()||vanished()))return false;
        if(other instanceof Player p){
            if(on("guard")&&age()>=4&&age()<30 && Combat.front(this,src.getSourcePosition()!=null?src.getSourcePosition():p.position(),.15)){
                Rimewild.sound(this,"block",position(),.65f);
                Flake.PRISM.emit(realm(),position().add(forward().scale(.64)).add(0,1.08,0),6,.1,.041);
                return false;
            }
            if(kin==Kin.WINDFALL &&!on("stuck")&&!on("core")&&Combat.front(this,p.position(),.4))n*=.64f;
            if(on("snag")||on("tumble")||on("stuck")||on("stifle")||on("core"))n*=1.33f;
        }
        boolean ok=super.hurt(src,n);
        if(!ok||!isAlive())return ok;
        brain.fright=life+75;
        if(other instanceof Player p && kin!=Kin.SNOWHARE)brain.notice(p);
        if(asleep())brain.awake();
        else if(kin==Kin.HUSHBELL && (on("wake")||on("toll")||on("mute")) &&age()<act().hit()){
            play("stifle");
            Flake.BRASS.emit(realm(),at("note"),11,.11,.08);
            brain.rest=life+44;
        }else if(!busy()&&life>awakenedClock&&!on("burrow")&&!(kin==Kin.SNOWOWL&&!air())){
            play("hurt");awakenedClock=life+(kin.large()?43:22);
        }else Rimewild.sound(this,"hurt",getBoundingBox().getCenter(),.6f);
        return true;
    }
    @Override public void die(DamageSource src){
        if(!level().isClientSide&&!on("death")){
            play("death");setNoGravity(false);
            breaks.clean();brain.clear();
        }
        super.die(src);
    }
    @Override protected void tickDeath(){
        deathTime++;
        if(level().isClientSide)return;
        if(!on("death"))play("death");
        cue(age());
        if(age()>=act().ticks()&&!isRemoved()){
            Flake.forKin(kin).emit(realm(),position().add(0,.25,0),kin.large()?17:7,.28,.05);
            remove(RemovalReason.KILLED);
        }
    }
    @Override public boolean shouldBeSaved(){return !copy()&&super.shouldBeSaved();}
    @Override public void addAdditionalSaveData(CompoundTag t){
        super.addAdditionalSaveData(t);
        t.putInt("RWLoss",loss());t.putBoolean("RWRisen",!asleep());
        t.putBoolean("RWAir",air());
        for(int i=0;i<3;i++)t.putFloat("RWP"+i,breaks.left[i]);
        brain.save(t);
    }
    @Override public void readAdditionalSaveData(CompoundTag t){
        super.readAdditionalSaveData(t);
        entityData.set(LOST,t.getInt("RWLoss")&7);
        if(kin==Kin.WHITEHART&&t.getBoolean("RWRisen")){bit(FOLDED,false);entityData.set(ACTION,"idle");}
        if(kin==Kin.SNOWOWL&&t.getBoolean("RWAir")){bit(AIR,true);setNoGravity(true);entityData.set(ACTION,"idle");}
        for(int i=0;i<3;i++)if(t.contains("RWP"+i))breaks.left[i]=Math.clamp(t.getFloat("RWP"+i),0,breaks.max);
        brain.load(t);
    }
}
