package fw.wander;

import fw.aware.Awareness;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;
import java.util.*;

public final class Walker extends Monster {
    private static final EntityDataAccessor<Integer> MOTION=SynchedEntityData.defineId(Walker.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START=SynchedEntityData.defineId(Walker.class,EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> CHARGE=SynchedEntityData.defineId(Walker.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> FOCUS=SynchedEntityData.defineId(Walker.class,EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Long> AURA=SynchedEntityData.defineId(Walker.class,EntityDataSerializers.LONG);
    public final Kind kind;
    public final boolean echo;
    final Tactics fight;
    private final ServerBossEvent bar;
    boolean natural;
    UUID original;
    int seek,roam,path,blind,unsafe,age;
    Vec3 retreat;
    // Rendering interpolation only. Never used to determine damage.
    public float stride,prevStride,pace,prevPace;
    Walker(EntityType<? extends Walker> type,Level world,Kind kind,boolean echo){
        super(type,world);
        this.kind=kind;this.echo=echo;
        fight=new Tactics(this);
        bar=world.isClientSide||echo?null:new ServerBossEvent(getName(),kind.bar,BossEvent.BossBarOverlay.PROGRESS);
        xpReward=echo?0:26;
        setPersistenceRequired();
        setPathfindingMalus(PathType.WATER,-1);setPathfindingMalus(PathType.POWDER_SNOW,0);
        setPathfindingMalus(PathType.DANGER_FIRE,-1);setPathfindingMalus(PathType.DAMAGE_FIRE,-1);
        getNavigation().setCanFloat(true);
        if(echo){setNoAi(true);setNoGravity(true);setSilent(true);}
    }
    @Override protected void registerGoals(){goalSelector.addGoal(0,new FloatGoal(this));}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        super.defineSynchedData(b);
        b.define(MOTION,0);b.define(START,0L);b.define(CHARGE,0);b.define(FOCUS,new Vector3f());b.define(AURA,0L);
    }
    public Move motion(){return Move.ALL[entityData.get(MOTION)];}
    public int phase(){return (int)Math.max(0,level().getGameTime()-entityData.get(START));}
    public int charge(){return entityData.get(CHARGE);}
    public int aura(){return (int)Math.max(0,entityData.get(AURA)-level().getGameTime());}
    public Vec3 focus(){return new Vec3(entityData.get(FOCUS));}
    void charge(int n){entityData.set(CHARGE,n);}
    void aura(int n){entityData.set(AURA,level().getGameTime()+n);}
    void aim(Vec3 v){entityData.set(FOCUS,v.toVector3f());}
    void begin(Move move){
        if(kind==Kind.LYNX||kind==Kind.OWL)charge(0);
        entityData.set(START,level().getGameTime());entityData.set(MOTION,move.ordinal());
        getNavigation().stop();path=0;
    }
    @Override public void addAdditionalSaveData(CompoundTag t){
        super.addAdditionalSaveData(t);
        t.putInt("Tuning",1);
        t.putBoolean("Journey",natural);t.putInt("Charge",charge());t.putInt("Age",age);
        t.putInt("Cooldown",Math.clamp(fight.wait,10,120));t.putInt("Pattern",fight.cycle);
        t.putInt("Ward",Math.clamp(fight.ward,0,500));t.putInt("Retreat",unsafe);
    }
    @Override public void readAdditionalSaveData(CompoundTag t){
        super.readAdditionalSaveData(t);
        if(!level().isClientSide&&!echo&&t.contains("Journey")&&!t.contains("Tuning"))upgradeStats(t);
        natural=t.getBoolean("Journey");charge(Math.clamp(t.getInt("Charge"),0,5));age=Math.max(0,t.getInt("Age"));
        fight.wait=Math.clamp(t.getInt("Cooldown"),10,120);fight.cycle=t.getInt("Pattern");
        fight.ward=Math.clamp(t.getInt("Ward"),0,500);unsafe=t.getInt("Retreat");
    }
    // Old saves may contain explicit base values, or just Health when all
    // attributes were inherited. Respect custom stats and keep all modifiers.
    private void upgradeStats(CompoundTag t){
        var health=getAttribute(Attributes.MAX_HEALTH);
        if(health.getBaseValue()==kind.oldHp){
            float ratio=getHealth()/getMaxHealth();
            health.setBaseValue(kind.hp);
            setHealth(ratio*getMaxHealth());
        }else if(health.getBaseValue()==kind.hp&&t.contains("Health")){
            float oldMax=getMaxHealth()+kind.oldHp-kind.hp;
            setHealth(t.getFloat("Health")/oldMax*getMaxHealth());
        }
        var armor=getAttribute(Attributes.ARMOR);
        if(armor.getBaseValue()==kind.oldArmor)armor.setBaseValue(kind.armor);
        var attack=getAttribute(Attributes.ATTACK_DAMAGE);
        if(attack.getBaseValue()==7)attack.setBaseValue(kind.attack);
    }
    public boolean roaming(){return natural;}
    boolean retired(){return natural&&!dead&&level() instanceof ServerLevel w&&!Journey.get(w).owns(this);}
    @Override public boolean canUsePortal(boolean vehicle){return false;}
    @Override protected boolean canRide(Entity e){return false;}
    @Override public boolean canFreeze(){return false;}
    @Override public boolean isPushable(){return !echo&&super.isPushable();}
    @Override public AABB getBoundingBoxForCulling(){
        double r=switch(motion()){case TOLL->10;case CROSS->9;case FORGE->6;case SCRIPT->17;default->2;};
        return super.getBoundingBoxForCulling().inflate(r,1.8,r);
    }
    @Override public void onRemovedFromLevel(){
        if(bar!=null)bar.removeAllPlayers();
        super.onRemovedFromLevel();
    }
    @Override public void stopSeenByPlayer(ServerPlayer p){
        super.stopSeenByPlayer(p);
        if(bar!=null)bar.removePlayer(p);
    }
    private void refresh(ServerLevel w){
        if(bar==null)return;
        bar.setProgress(Math.clamp(getHealth()/getMaxHealth(),0f,1f));
        if(tickCount%6!=0)return;
        bar.setName(getDisplayName());
        for(var p:w.players()){
            double range=kind==Kind.OWL?46:kind==Kind.STAG?37:30;
            if(isAlive()&&distanceToSqr(p)<range*range&&Frontier.player(p)
                &&(getTarget()==p||distanceToSqr(p)<100||hasLineOfSight(p)))bar.addPlayer(p);
            else bar.removePlayer(p);
        }
    }
    @Override public void tick(){
        if(level() instanceof ServerLevel w){
            if(retired()){discard();return;}
            if(echo){
                if(tickCount>=40||original==null||!(w.getEntity(original) instanceof Walker caster)||
                        !caster.isAlive()||caster.motion()!=Move.FADE){discard();return;}
                setDeltaMovement(Vec3.ZERO);
            }
            if(!isNoAi()&&isAlive())age++;
        }
        super.tick();
        if(level().isClientSide){
            prevPace=pace;prevStride=stride;
            float v=(float)Math.min(.4,Math.hypot(getX()-xo,getZ()-zo));
            pace+=.28f*(Math.min(1f,v*5.7f)-pace);
            if(onGround()||kind==Kind.WIDOW)stride+=v*(kind==Kind.DANCER?2.45f:kind==Kind.OWL||kind==Kind.SMITH?4.7f:3.2f);
            Trails.client(this);
        }else if(!echo)refresh((ServerLevel)level());
    }
    @Override protected void customServerAiStep(){
        super.customServerAiStep();
        if(echo)return;
        var w=(ServerLevel)level();
        if(groundwork.Integrated.freezes(w)){stopFight();return;}
        if(kind==Kind.OWL)fight.frost(w);
        if(fight.wait>0)fight.wait--;
        if(fight.ward>0)fight.ward--;
        if(Frontier.restricted(w,blockPosition())){
            stopFight();unsafe++;
            if(retreat!=null&&unsafe%12==1)getNavigation().moveTo(retreat.x,retreat.y,retreat.z,1.15);
            if(natural&&unsafe>160){Journey.get(w).died(this);discard();}
            return;
        }
        unsafe=0;
        if(onGround()&&(retreat==null||retreat.distanceToSqr(position())>36))retreat=position();
        var p=getTarget() instanceof ServerPlayer a?a:null;
        if(p!=null&&(!valid(p)||distanceToSqr(p)>58*58||blind>110)){
            stopFight();p=null;
        }
        if(p==null&&--seek<=0){
            seek=7+random.nextInt(5);
            ServerPlayer best=null;double nearest=Double.MAX_VALUE;
            for(var a:w.players()){
                boolean returning=getLastHurtByMob()==a&&tickCount-getLastHurtByMobTimestamp()<125;
                double d=distanceToSqr(a);
                if(d>nearest||d>52*52||!valid(a)||!returning&&!Awareness.within(this,a,kind.range)||!hasLineOfSight(a))continue;
                if(!returning&&(a.isInvisible()&&d>36||Awareness.delay(this,a,false)))continue;
                best=a;nearest=d;
            }
            if(best!=null){
                setTarget(best);
                if(getTarget() instanceof ServerPlayer locked){p=locked;blind=0;path=0;fight.wait=Math.max(10,fight.wait);}
            }
        }
        if(p==null){
            if(motion()!=Move.IDLE)stopFight();
            wander(w);return;
        }
        if(hasLineOfSight(p))blind=0;else blind++;
        fight.tick(w,p);
    }
    boolean valid(ServerPlayer p){
        return p.level()==level()&&Frontier.player(p)&&!isAlliedTo(p)&&canAttack(p);
    }
    void stopFight(){
        if(getTarget()!=null)setTarget(null);
        if(motion()!=Move.IDLE){begin(Move.IDLE);fight.clear();}
        blind=0;
    }
    boolean patrol(ServerLevel w,Vec3 v,double speed){
        if(v==null||v.distanceToSqr(position())<9)return false;
        BlockPos dest=BlockPos.containing(v);
        if(!Frontier.loaded(w,dest,2)||!Frontier.active(w,dest,4)||Frontier.restricted(w,dest))return false;
        var route=getNavigation().createPath(dest,0);
        if(route==null||route.getNodeCount()<2)return false;
        BlockPos end=route.getNodePos(route.getNodeCount()-1);
        if(end.distSqr(blockPosition())<5)return false;
        for(int i=1;i<route.getNodeCount();i++){
            var step=route.getNodePos(i);
            if(!Frontier.active(w,step,3)||Frontier.restricted(w,step))return false;
        }
        return getNavigation().moveTo(route,speed);
    }
    void wander(ServerLevel w){
        if(--roam>0)return;
        if(!getNavigation().isDone()){roam=10;return;}
        // Vanilla LandRandomPos requires isSolidRender below a destination.
        // On this map whole lakes are made of transparent, walkable ice, so that
        // rule can yield no destinations at all. Sample the collision surface,
        // then let the ordinary navigator choose and check the actual route.
        double heading=random.nextDouble()*2*Math.PI;
        for(int i=0;i<8;i++){
            double angle=heading+i*2.39996323;
            double radius=i<5?8+random.nextDouble()*6:4+random.nextDouble()*4;
            int x=(int)Math.floor(getX()+Math.cos(angle)*radius);
            int z=(int)Math.floor(getZ()+Math.sin(angle)*radius);
            Vec3 v=Frontier.surface(w,kind,x,z,false);
            if(v!=null&&Math.abs(v.y-getY())<=5&&patrol(w,v,.79)){
                roam=22+random.nextInt(24);return;
            }
        }
        // Under a canopy or arcade the height map may see a roof. Only sample
        // vanilla destinations if the entire local neighbourhood is in memory.
        if(Frontier.loaded(w,blockPosition(),14))for(int i=0;i<3;i++){
            if(patrol(w,LandRandomPos.getPos(this,10,5),.79)){roam=22+random.nextInt(24);return;}
        }
        roam=9;
    }
    private int nextCall;
    @Override public void setTarget(LivingEntity target){
        var old=getTarget();
        super.setTarget(target);
        if(kind!=Kind.BELL&&!echo && !level().isClientSide && old!=getTarget()
                && getTarget() instanceof ServerPlayer && tickCount>=nextCall){
            if(kind==Kind.DANCER)sound(DancerSounds.MASK,.68f,1);
            else if(kind==Kind.WIDOW)sound(WidowSounds.WAKE,.81f,1);
            else if(kind==Kind.OWL)sound(OwlSounds.ALERT,1.38f,1);
            else if(kind==Kind.STAG)sound(StagSounds.ALERT,.82f,1);
            else if(kind==Kind.SMITH)sound(SmithSounds.ALERT,.82f,1);
            else if(kind==Kind.LYNX)sound(LynxSounds.ALERT,1.05f,1);
            else sound(GrouseSounds.ALERT,1.08f,1);
            nextCall=tickCount+160;
        }
    }
    @Override protected void playStepSound(BlockPos pos,BlockState block){
        if(kind==Kind.WIDOW)return;
        if(kind==Kind.OWL){
            if(!level().isClientSide&&motion()==Move.IDLE)sound(OwlSounds.STEP,.43f,1);
            return;
        }
        if(kind==Kind.STAG){
            if(!level().isClientSide&&motion()==Move.IDLE)sound(StagSounds.STEP,.43f,1);
            return;
        }
        if(kind==Kind.SMITH){
            if(!level().isClientSide&&motion()==Move.IDLE)sound(SmithSounds.STEP,.45f,1);
            return;
        }
        if(kind==Kind.LYNX){
            if(!level().isClientSide&&motion()==Move.IDLE)sound(LynxSounds.PAW,.36f,1);
            return;
        }
        if(kind!=Kind.BELL&&kind!=Kind.DANCER){super.playStepSound(pos,block);return;}
        if(!level().isClientSide && !(block.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock))
            sound(kind==Kind.BELL?BellSounds.STEP:DancerSounds.STEP,.42f,1);
    }
    void sound(SoundEvent event,float volume,float pitch){playSound(event,volume,pitch);}
    @Override public boolean hurt(DamageSource source,float amount){
        if(level().isClientSide)return false;
        if(retired()){discard();return false;}
        if(echo){
            if(amount>0){Trails.shatter(this);discard();return true;}
            return false;
        }
        if(source.getEntity() instanceof ServerPlayer p){
            if((!Frontier.player(p)&&!p.isCreative())||Frontier.restricted((ServerLevel)level(),blockPosition()))return false;
            amount=fight.defend(source,p,amount);
            if(amount<=0)return false;
        }
        return super.hurt(source,amount);
    }
    @Override public void die(DamageSource source){
        if(retired()||echo){discard();return;}
        super.die(source);
        if(level() instanceof ServerLevel w&&isDeadOrDying()&&dead){
            fight.clear();
            if(natural)Journey.get(w).died(this);
            bar.removeAllPlayers();Trails.farewell(this);
        }
    }
    @Override protected SoundEvent getHurtSound(DamageSource source){
        return switch(kind){
            case CAPERCAILLIE->GrouseSounds.HURT;
            case BELL->BellSounds.HURT;
            case WIDOW->WidowSounds.HURT;
            case LYNX->LynxSounds.HURT;
            case DANCER->DancerSounds.HURT;
            case SMITH->SmithSounds.HURT;
            case STAG->StagSounds.HURT;
            case OWL->OwlSounds.HURT;
        };
    }
    @Override protected SoundEvent getDeathSound(){
        if(kind==Kind.OWL)return OwlSounds.FALL;
        if(kind==Kind.STAG)return StagSounds.FALL;
        if(kind==Kind.SMITH)return SmithSounds.FALL;
        if(kind==Kind.LYNX)return LynxSounds.FALL;
        if(kind==Kind.BELL)return BellSounds.FALL;
        if(kind==Kind.DANCER)return DancerSounds.FALL;
        if(kind==Kind.WIDOW)return WidowSounds.FALL;
        return kind==Kind.CAPERCAILLIE?GrouseSounds.FALL:SoundEvents.AMETHYST_CLUSTER_BREAK;
    }
}
