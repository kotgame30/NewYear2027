package fw.witchvisual;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import java.util.Random;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import static fw.witchvisual.WitchContact.Mark.*;

/** Server-authoritative combat scheduling and per-cast hit resolution. */
public class WitchMob extends PathfinderMob {
    private static final EntityDataAccessor<Integer> PHASE=idInt(), CLIP=idInt(), START=idInt(), ROLE=idInt(), DESTROYED=idInt(), PREVIOUS=idInt(), PREVIOUS_START=idInt(), STRIDE_SIGN=idInt(), PREVIOUS_SIGN=idInt(), SPENT=idInt(), LAUNCHED=idInt();
    private static final EntityDataAccessor<Float> LOCK_X=idFloat(),LOCK_Y=idFloat(),LOCK_Z=idFloat(),LOCK_YAW=idFloat(), ORIGIN_X=idFloat(), ORIGIN_Y=idFloat(), ORIGIN_Z=idFloat(), STRIDE_FRAME=idFloat(), STRIDE_RATE=idFloat(), PREVIOUS_STRIDE=idFloat();
    private static final EntityDataAccessor<Boolean> LOCKED=SynchedEntityData.defineId(WitchMob.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> PREVIOUS_PHASE=idInt(),MIST_START=idInt(),SPLIT_START=idInt(),MIRROR_HP=idInt();
    private static final EntityDataAccessor<Float> PREVIOUS_END=idFloat(),PREVIOUS_YAW=idFloat(),
        MIST_X=idFloat(),MIST_Y=idFloat(),MIST_Z=idFloat();
    private static EntityDataAccessor<Integer> idInt(){return SynchedEntityData.defineId(WitchMob.class,EntityDataSerializers.INT);}
    private static EntityDataAccessor<Float> idFloat(){return SynchedEntityData.defineId(WitchMob.class,EntityDataSerializers.FLOAT);}
    private final WitchBrain brain=new WitchBrain();
    private final ServerBossEvent bossBar=new ServerBossEvent(Component.literal("Морозная ведьма • I фаза"),BossEvent.BossBarColor.BLUE,BossEvent.BossBarOverlay.PROGRESS);
    private final Random decisions=new Random();
    private Vec3 home, previousTargetPosition, moveDestination, lastTickPosition, dashDestination;
    private UUID lockedPlayer, lastTargetId, recentAttacker;
    private long nextDecision,nextMove,lastSeen,attackerUntil,hitUntil,pressureUntil,actionEnd;
    private long pressUntil,introUntil;
    private int stillTicks,side=1;
    private UUID focusPlayer;
    private int focusedCasts;
    private float pathYaw;
    private boolean separateFacing,rightLead;
    private final WitchStride.Trail trail=new WitchStride.Trail();
    float visualStride(float partial){
        return trail.frame(clip(),castStartTick(),partial,strideFrame(partial));
    }
    float visualPreviousStride(){
        return trail.outgoing(clip(),castStartTick(),previousClip(),previousStride());
    }
    private WitchHit mist;
    private boolean preview,engaged,transitioned,returning,committed,dashed;
    private WitchBrain.Spell spell; private WitchHit hit;
    private final float[] crystalHp={12f,12f,12f};private final WitchCrystal[] physicalCrystals=new WitchCrystal[3];
    private WitchMob reflectionOwner; private long reflectionExpiry; private final List<WitchMob> reflections=new ArrayList<>();
    enum State { PATROL, DETECT, FOOTWORK, CAST, TRANSITION, HIT, RETURN, DEAD, PREVIEW }
    private State state=State.PATROL;
    public WitchMob(EntityType<? extends WitchMob> type,Level level){super(type,level);setPersistenceRequired();}
    @Override protected void registerGoals(){}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        super.defineSynchedData(b);
        b.define(PREVIOUS_PHASE,1);b.define(PREVIOUS_END,0f);b.define(PREVIOUS_YAW,0f);
        b.define(MIRROR_HP,0xffffff);
        b.define(SPLIT_START,Integer.MIN_VALUE);
        b.define(MIST_START,Integer.MIN_VALUE);b.define(MIST_X,0f);b.define(MIST_Y,0f);b.define(MIST_Z,0f);
        b.define(PHASE,1);b.define(CLIP,1);b.define(START,0);b.define(DESTROYED,0);b.define(ROLE,1);b.define(PREVIOUS,1);b.define(PREVIOUS_START,0);
        b.define(LOCK_X,0f);b.define(LOCK_Y,0f);b.define(LOCK_Z,0f);b.define(LOCK_YAW,0f);b.define(LOCKED,false);b.define(ORIGIN_X,0f);b.define(ORIGIN_Y,0f);b.define(ORIGIN_Z,0f);b.define(STRIDE_SIGN,1);b.define(PREVIOUS_SIGN,1);b.define(STRIDE_FRAME,0f);b.define(STRIDE_RATE,0f);b.define(PREVIOUS_STRIDE,0f);b.define(SPENT,0);b.define(LAUNCHED,0);
    }
    // Explicit operator preview mode retains the original visual-QA behavior.
    public void play(int clip,int phase){playDelayed(clip,phase,0);}
    public void playDelayed(int clip,int phase,int delay){if(isReflection())return;bossBar.removeAllPlayers();discardPhysicalCrystals();discardReflections();clearMist();preview=true;clearCast();setTarget(null);engaged=false;returning=false;lastTargetId=null;previousTargetPosition=null;state=State.PREVIEW;stopMoving();setNoAi(true);setInvulnerable(true);setActorRole(0);setClip(clip,phase,delay);}
    public void enableBrain(){if(isReflection())return;discardReflections();clearMist();preview=false;setNoAi(false);setInvulnerable(false);setActorRole(1);state=State.PATROL;engaged=false;returning=false;clearCast();setTarget(null);lastTargetId=null;previousTargetPosition=null;stopMoving();lastTickPosition=position();setClip(1,transitioned?2:1,0);}
    private void setClip(int clip,int phase,int delay){
        if(clip==8||clip==16||clip==17||clip==23||clip==24)phase=2;
        entityData.set(PREVIOUS_PHASE,phase());entityData.set(PREVIOUS_END,frame(0));
        entityData.set(PREVIOUS_YAW,getYRot());
        entityData.set(PREVIOUS,clip());entityData.set(PREVIOUS_START,entityData.get(START));entityData.set(PREVIOUS_SIGN,entityData.get(STRIDE_SIGN));entityData.set(PREVIOUS_STRIDE,entityData.get(STRIDE_FRAME));entityData.set(STRIDE_FRAME,0f);entityData.set(STRIDE_RATE,0f);
        entityData.set(PHASE,phase);entityData.set(CLIP,clip);entityData.set(START,(int)level().getGameTime()+delay);
    }
    private void motion(int clip){motion(clip,1);}
    private void motion(int clip,int sign){
        if(clip()==clip&&strideSign()==sign)return;
        float start=WitchStride.transfer(clip(),strideFrame(0),strideSign(),clip,sign);
        // Recovery can be shorter than a stride. Do not start every correction
        // after every cast on the same foot.
        if(!WitchStride.moving(clip())&&WitchStride.moving(clip)){
            start=WitchStride.opening(clip,rightLead);
            rightLead=!rightLead;
        }
        setClip(clip,phase(),0);
        entityData.set(STRIDE_SIGN,sign);
        entityData.set(STRIDE_FRAME,start);
    }
    public int previousPhase(){return entityData.get(PREVIOUS_PHASE);}
    public float previousEndFrame(){return entityData.get(PREVIOUS_END);}
    public float previousYaw(){return entityData.get(PREVIOUS_YAW);}
    public Vec3 mistCenter(){
        return entityData.get(MIST_START)==Integer.MIN_VALUE?null:
            new Vec3(entityData.get(MIST_X),entityData.get(MIST_Y),entityData.get(MIST_Z));
    }
    float splitFrame(float partial){
        int split=entityData.get(SPLIT_START);
        return split==Integer.MIN_VALUE?-1:((int)level().getGameTime()-split)+partial;
    }
    private void copyCrystals(WitchMob source) {
        setDestroyedMask(source.destroyedMask());
        int shades=0;
        for(int i=0;i<3;i++)shades|=Math.round(255*source.crystalHp[i]/WitchCrystal.MAX_HP)<<(8*i);
        entityData.set(MIRROR_HP,shades);
    }
    float mirrorHealth(int index){return ((entityData.get(MIRROR_HP) >>> (8*index)) & 255)/255f;}
    float silhouette(float at,float partial){
        if(isNoAi())return clip()==13 || clip()==21 ? WitchVeil.dash(at):1;
        float elapsed=splitFrame(partial);
        return WitchVeil.alpha(clip(),at,elapsed>5?-1:elapsed);
    }
    boolean inTransit(){
        return !isNoAi()&&castLocked()&&WitchVeil.absent(clip(),frame(0));
    }
    @Override public boolean isPickable(){return super.isPickable()&&!inTransit();}
    @Override public boolean isAttackable(){return super.isAttackable()&&!inTransit();}
    @Override public boolean isPushable(){return super.isPushable()&&!inTransit();}
    public float mistFrame(float partial){
        int start=entityData.get(MIST_START);
        return start==Integer.MIN_VALUE?0:Math.max(0,(int)level().getGameTime()-start+partial);
    }
    private void clearMist(){
        mist=null;
        entityData.set(MIST_START,Integer.MIN_VALUE);
    }
    private void updateMist(){
        if(entityData.get(MIST_START)==Integer.MIN_VALUE)return;
        int age=(int)mistFrame(0);
        if(age>=WitchSpellGeometry.SILENCE_END){clearMist();return;}
        if(mist!=null&&mist!=hit)mist.tick(age);
    }
    private void releaseMist(){
        Vec3 center=lockedPoint();
        entityData.set(MIST_X,(float)center.x);entityData.set(MIST_Y,(float)center.y);entityData.set(MIST_Z,(float)center.z);
        entityData.set(MIST_START,castStartTick());
        // Copies carry only the visual center and clock. The original keeps its own occupancy ledger.
        mist=isReflection()?null:hit;
    }
    public int castStartTick(){return entityData.get(START);} WitchHit currentHit(){return hit;} public int launchedProjectiles(){return entityData.get(LAUNCHED);} public void setLaunchedProjectiles(int bits){entityData.set(LAUNCHED,bits&255);} public int spentProjectiles(){return entityData.get(SPENT);} public void setSpentProjectiles(int bits){entityData.set(SPENT,bits&255);} public int phase(){return entityData.get(PHASE);} public int clip(){return entityData.get(CLIP);}
    public int previousClip(){return entityData.get(PREVIOUS);} public float previousFrame(float partial){return Math.max(0f,(int)level().getGameTime()-entityData.get(PREVIOUS_START)+partial);}
    public int actorRole(){return entityData.get(ROLE);} public void setActorRole(int role){entityData.set(ROLE,Math.max(0,Math.min(4,role)));}
    public int destroyedMask(){return entityData.get(DESTROYED);} public void setDestroyedMask(int mask){int old=destroyedMask();mask&=7;entityData.set(DESTROYED,mask);if(!level().isClientSide&&!isReflection()){for(int i=0;i<3;i++){int bit=1<<i;if((mask&bit)!=0){crystalHp[i]=0;WitchCrystal c=physicalCrystals[i];if(c!=null){c.discard();physicalCrystals[i]=null;}if((old&bit)==0&&hit!=null)hit.cancelCrystal(i);}else if((old&bit)!=0)crystalHp[i]=12;}}}
    public float frame(float partial){return Math.max(0f,(int)level().getGameTime()-entityData.get(START)+partial);}
    public int strideSign(){return entityData.get(STRIDE_SIGN);} public int previousSign(){return entityData.get(PREVIOUS_SIGN);} public float strideFrame(float partial){return entityData.get(STRIDE_FRAME)+entityData.get(STRIDE_RATE)*partial;} public float previousStride(){return entityData.get(PREVIOUS_STRIDE);} public Vec3 castOrigin(){return new Vec3(entityData.get(ORIGIN_X),entityData.get(ORIGIN_Y),entityData.get(ORIGIN_Z));} public boolean castLocked(){return entityData.get(LOCKED);}
    public Vec3 lockedPoint(){return new Vec3(entityData.get(LOCK_X),entityData.get(LOCK_Y),entityData.get(LOCK_Z));}
    public float lockedYaw(){return entityData.get(LOCK_YAW);}
    State state(){return state;} UUID lockedPlayer(){return lockedPlayer;} boolean committed(){return committed;}
    WitchBrain.Spell currentSpell(){return spell;}
    private void clearCast(){if(hit!=null&&hit!=mist)hit.cancel();hit=null;setLaunchedProjectiles(0);setSpentProjectiles(0);spell=null;lockedPlayer=null;committed=false;dashDestination=null;dashed=false;entityData.set(LOCKED,false);setActorRole(isReflection()?4:preview?0:1);}
    private boolean viable(ServerPlayer p){return p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&p.level()==level()&&p.distanceToSqr(this)<=26*26&&(home==null||p.position().distanceToSqr(home)<=42*42);}
    private ServerPlayer selectTarget(ServerLevel level,long now){
        ServerPlayer best=null;double score=Double.POSITIVE_INFINITY;
        for(ServerPlayer p:level.players()){
            if(!viable(p))continue;
            double d=distanceToSqr(p);boolean old=p.getUUID().equals(lastTargetId);
            boolean seen=hasLineOfSight(p);
            double s=WitchBrain.targetScore(d,old,seen,now-lastSeen,p.getUUID().equals(recentAttacker)&&now<attackerUntil);
            if(p.getUUID().equals(focusPlayer))s=WitchBrain.focusScore(s,seen,focusedCasts);
            if(seen&&readsMist(p))s-=16;
            if(s<score){score=s;best=p;}
        }
        return best;
    }
    private boolean facing(Vec3 point,float tolerance){
        Vec3 d=point.subtract(position());
        return d.horizontalDistanceSqr()<.001||Math.abs(Mth.wrapDegrees(
            (float)Math.toDegrees(Math.atan2(-d.x,d.z))-getYRot()))<tolerance;
    }
    private void face(Vec3 point, float maxTurn){
        double dx=point.x-getX(),dz=point.z-getZ();if(dx*dx+dz*dz<.0001)return;
        float desired=(float)Math.toDegrees(Math.atan2(-dx,dz));
        faceYaw(desired,maxTurn);
    }
    private void faceYaw(float desired,float maxTurn){
        float yaw=getYRot()+Mth.clamp(Mth.wrapDegrees(desired-getYRot()),-maxTurn,maxTurn);
        setYRot(yaw);setYBodyRot(yaw);setYHeadRot(yaw);
    }
    private void stopMoving(){separateFacing=false;getNavigation().stop();moveDestination=null;setXxa(0);setZza(0);Vec3 v=getDeltaMovement();setDeltaMovement(0,v.y,0);}
    private boolean targetStillEligible(Player p){return p!=null&&p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&p.level()==level();}
    private boolean bodyClear(Vec3 p){AABB box=getBoundingBox().move(p.subtract(position()));return level().noCollision(this,box)&&level().getEntities(this,box,e->e instanceof LivingEntity&&!(e instanceof WitchCrystal)&&e.isAlive()&&!e.isSpectator()).isEmpty();}
    private boolean safe(Vec3 p){
        if(home!=null&&p.distanceToSqr(home)>32*32)return false;
        BlockPos at=BlockPos.containing(p);
        if(!level().hasChunkAt(at))return false;
        if(!level().getFluidState(at).isEmpty())return false;
        if(!bodyClear(p))return false; AABB support=new AABB(p.x-.24,p.y-.075,p.z-.24,p.x+.24,p.y+.001,p.z+.24); return level().getBlockCollisions(this,support).iterator().hasNext();
    }
    private Vec3 ground(Vec3 p){
        for(int dy:new int[]{0,1,-1,2,-2}) {
            BlockPos floor=BlockPos.containing(p.x,Math.floor(p.y)+dy-1,p.z); if(!level().hasChunkAt(floor))continue; var shape=level().getBlockState(floor).getCollisionShape(level(),floor); if(shape.isEmpty())continue; Vec3 v=new Vec3(p.x,floor.getY()+shape.max(net.minecraft.core.Direction.Axis.Y),p.z); if(safe(v))return v;
        }
        return null;
    }
    private boolean pathTo(Vec3 point,double speed){
        Vec3 dest=ground(point);if(dest==null)return false;
        var path=getNavigation().createPath(dest.x,dest.y,dest.z,0);
        if(path==null||!path.canReach())return false;
        if(!getNavigation().moveTo(path,speed))return false;moveDestination=dest;return true;
    }
    private void startAction(State s,int animation,long now,int duration){
        stopMoving();state=s;setClip(animation,phase(),0);actionEnd=now+duration;
    }
    private boolean dashPathClear(Vec3 end){if(end==null||!safe(end))return false;Vec3 a=position(),d=end.subtract(a);double distance=d.length();if(distance<5||distance>9)return false;for(double n=.25;n<distance;n+=.25){Vec3 p=a.add(d.scale(n/distance));if(!level().hasChunkAt(BlockPos.containing(p))||!bodyClear(p))return false;}return true;} private Vec3 dashPoint(ServerPlayer target){return dashPoint(target.position());} private Vec3 dashPoint(Vec3 target){Vec3 dir=target.subtract(position()).multiply(1,0,1).normalize();if(dir.lengthSqr()<.9)return null; Vec3 end=position().add(dir.scale(WitchSpellGeometry.DASH_DISTANCE)); return end.distanceToSqr(target)>=2.25&&dashPathClear(end)?end:null;}
    private void beginCast(WitchBrain.Spell chosen,ServerPlayer target,long now){
        float previousFacing=getYRot();
        if(hit!=null&&hit!=mist)hit.cancel();
        stopMoving();face(target.position(),180);spell=chosen;lockedPlayer=target.getUUID();
        focusedCasts=lockedPlayer.equals(focusPlayer)?Math.min(4,focusedCasts+1):1;
        focusPlayer=lockedPlayer;
        entityData.set(ORIGIN_X,(float)getX());entityData.set(ORIGIN_Y,(float)getY());entityData.set(ORIGIN_Z,(float)getZ());dashDestination=chosen==WitchBrain.Spell.DASH?dashPoint(target):null;dashed=false;
        Vec3 v=target.position();if(chosen==WitchBrain.Spell.ROOTS||chosen==WitchBrain.Spell.SILENCE)v=WitchTerrain.groundAnchor(level(),v);entityData.set(LOCK_X,(float)v.x);entityData.set(LOCK_Y,(float)v.y);entityData.set(LOCK_Z,(float)v.z);entityData.set(LOCK_YAW,getYRot());entityData.set(LOCKED,true);committed=false;
        brain.used(chosen,now,decisions,phase());state=State.CAST;setActorRole(isReflection()?4:1);
        setClip(chosen.clip,phase(),0);entityData.set(PREVIOUS_YAW,previousFacing);actionEnd=now+(chosen==WitchBrain.Spell.SILENCE?WitchBalance.CURSE_RELEASE:chosen.duration);setLaunchedProjectiles(0);setSpentProjectiles(0);hit=new WitchHit(this,chosen);
    }
    private void phaseChange(long now){
        introUntil=now+76+205;
        discardReflections();clearCast();clearMist();transitioned=true;setDestroyedMask(0);startAction(State.TRANSITION,8,now,76);
    }
    private void updateTargetMotion(ServerPlayer p){
        if(!p.getUUID().equals(lastTargetId)){stillTicks=0;previousTargetPosition=null;}
        if(previousTargetPosition!=null&&previousTargetPosition.distanceToSqr(p.position())<.0064)stillTicks=Math.min(80,stillTicks+1);else stillTicks=Math.max(0,stillTicks-4);
        previousTargetPosition=p.position();lastTargetId=p.getUUID();
    }
    private WitchBrain.Context tactics(ServerLevel level,ServerPlayer target,long now,boolean seen){
        Vec3 here=position(),point=target.position();
        double d=point.subtract(here).horizontalDistance();
        boolean dashSafe=seen&&d>=8.25&&d<=9.95&&brain.ready(WitchBrain.Spell.DASH,now)
                &&Math.abs(point.y-here.y)<1.25&&dashPoint(target)!=null;
        boolean fanClear=seen&&d>=4&&d<=18&&brain.ready(WitchBrain.Spell.FAN,now)
                &&WitchNeedle.predictedFan(level,this,here,point,phase(),target.getBoundingBox());
        boolean anchored=false,path=false;
        if(seen&&d<=14){
            Vec3 anchor=WitchTerrain.groundAnchor(level,point);
            anchored=Double.isFinite(WitchTerrain.floor(level,anchor.x,anchor.z,anchor.y,.18,.18));
            path=anchored&&d<=10&&WitchTerrain.linked(level,here,anchor);
        }
        int close=d<=6?1:0;
        boolean clustered=false;
        for(ServerPlayer other:level.players()){
            if(other==target||!viable(other)||!hasLineOfSight(other))continue;
            if(other.distanceToSqr(this)<=36)close++;
            if(other.distanceToSqr(target)<=3.25*3.25)clustered=true;
        }
        boolean blocking=target.isBlocking()&&target.getViewVector(1).dot(here.subtract(point).normalize())>.2;
        boolean meleeHeight=target.getBoundingBox().maxY>=here.y-.15&&point.y<=here.y+2.7;
        var info=new WitchBrain.Tactics(anchored,path,close>=2,clustered,blocking,isReflection(),meleeHeight,readsMist(target));
        return new WitchBrain.Context(d,seen,stillTicks/50.0,now<pressureUntil,dashSafe,
                phase(),unavailableCrystals(),fanClear,info);
    }
    boolean readsMist(ServerPlayer player){return mist!=null&&mist.contains(player);}
    // On stone, a path multiplier of .37 produced only .019 block/tick;
    // a copy could finish two windups before it had taken one readable step.
    // Aim for the authored .04–.043 blocks/tick. Stride still uses actual travel.
    private double lateralSpeed(){return phase()==2?.60:.554;}
    private int splitRecovery(){return 21+decisions.nextInt(8);}
    private void footwork(ServerPlayer p,long now){
        double d=distanceTo(p);Vec3 away=position().subtract(p.position()).multiply(1,0,1).normalize();
        if(away.lengthSqr()<.001)away=new Vec3(1,0,0);
        boolean visible=hasLineOfSight(p);
        if(now>=nextMove){
            nextMove=now+(phase()==2?10:13);
            boolean moving=false;
            boolean climbing=now<pressUntil&&Math.abs(p.getY()-getY())>1.5;
            if(d<5&&visible&&!climbing){
                // First clear the weapon line; if cornered, slide along the wall instead.
                for(boolean retreat:new boolean[]{true,false}){
                    for(int s:new int[]{side,-side}){
                        Vec3 lateral=new Vec3(-away.z*s,0,away.x*s);
                        Vec3 step=position().add(away.scale(retreat?(d<3?2.8:1.6):0))
                            .add(lateral.scale(retreat?.8:2.4));
                        if(pathTo(step,retreat?(phase()==2?.61:.56):lateralSpeed())){
                            if(retreat)motion(5);else motion(4,s);
                            side=s;moving=true;break;
                        }
                    }
                    if(moving)break;
                }
            }else if(d>9||!visible||climbing){
                Vec3 dest=p.position().add(away.scale(visible&&!climbing?7:1.4));
                Vec3 offset=dest.subtract(home);
                if(offset.horizontalDistance()>30){
                    double f=30/offset.horizontalDistance();
                    dest=new Vec3(home.x+offset.x*f,dest.y,home.z+offset.z*f);
                }
                boolean run=d>12||!visible||climbing;
                double speed=d>18?1.08:run?.90:.53;
                moving=pathTo(dest,speed);
                if(!moving&&(d>9||climbing)&&p.position().distanceToSqr(home)<=30*30)moving=getNavigation().moveTo(p,speed);
                if(moving)motion(run?3:2);
            }else{
                // Hold a flank rather than reversing every few ticks.
                if(getNavigation().isDone()&&decisions.nextInt(4)==0)side=-side;
                for(int s:new int[]{side,-side}){
                    Vec3 lateral=new Vec3(-away.z*s,0,away.x*s);
                    if(pathTo(position().add(lateral.scale(2.4)).add(away.scale(d<7?.6:-.6)),lateralSpeed())){
                        motion(4,s);side=s;moving=true;break;
                    }
                }
            }
            if(!moving){stopMoving();motion(1);nextMove=now+7;}
        }
        if(getNavigation().isDone()&&WitchStride.moving(clip()))motion(1);
        if(visible||clip()==1)face(p.position(),18);
        else faceYaw(pathYaw,22);
    }
    private void advanceStride(Vec3 here){
        if(lastTickPosition!=null&&WitchStride.moving(clip())){
            Vec3 step=here.subtract(lastTickPosition);
            float rate=WitchStride.advance(clip(),step.horizontalDistance());
            float before=entityData.get(STRIDE_FRAME);
            WitchFoley.contact(this,before,before+rate);
            entityData.set(STRIDE_RATE,rate);
            entityData.set(STRIDE_FRAME,before+rate);
        }
        lastTickPosition=here;
    }
    private void idlePatrol(long now){
        if(returning){
            state=State.RETURN;
            if(position().distanceToSqr(home)<2.25){returning=false;stopMoving();motion(1);state=State.PATROL;nextMove=now+40;return;}
            if(now>=nextMove){nextMove=now+20;Vec3 delta=home.subtract(position()); boolean found=false;if(delta.length()>16){Vec3 dir=delta.multiply(1,0,1).normalize();for(double angle:new double[]{0,.4,-.4,.8,-.8}){double a=Math.cos(angle),b=Math.sin(angle);Vec3 waypoint=position().add((dir.x*a-dir.z*b)*14,delta.y*14/delta.length(),(dir.x*b+dir.z*a)*14);if(pathTo(waypoint,1.0)){found=true;break;}}}else found=pathTo(home,1.0); if(!found){for(int i=0;i<8;i++){double a=i*Math.PI/4;if(pathTo(home.add(Math.cos(a)*1.35,0,Math.sin(a)*1.35),1.0)){found=true;break;}}}if(found)motion(3);else{stopMoving();motion(1);}}
            return;
        }
        state=State.PATROL;
        if(!getNavigation().isDone())return;
        motion(1);
        if(now<nextMove)return;
        nextMove=now+60+decisions.nextInt(70);
        for(int attempt=0;attempt<5;attempt++){
            double a=decisions.nextDouble()*Math.PI*2;Vec3 v=home.add(Math.cos(a)*(3+decisions.nextDouble()*5),0,Math.sin(a)*(3+decisions.nextDouble()*5));
            if(pathTo(v,.493)){motion(2);break;}
        }
    }
    @Override protected void playStepSound(BlockPos pos,net.minecraft.world.level.block.state.BlockState state){
        if(!WitchStride.moving(clip()))super.playStepSound(pos,state);
    }
    @Override public void tick(){
        // Vanilla MoveControl turns the body towards the path, including when backing up.
        // Preserve that heading only for its next physics step; render the combat facing.
        float heading=getYRot();
        boolean navigating=!level().isClientSide&&state==State.FOOTWORK&&!preview&&!isNoAi();
        if(navigating&&separateFacing)setYRot(pathYaw);
        super.tick();
        if(level().isClientSide&&!isNoAi()){
            trail.tick(clip(),strideSign(),castStartTick(),strideFrame(0),Math.hypot(getX()-xo,getZ()-zo));
        }
        if(!level().isClientSide&&!isRemoved()&&(clip()>=6||preview&&WitchStride.moving(clip())))WitchFoley.tick(this);
        if(!(level() instanceof ServerLevel server)||preview||isDeadOrDying()||isNoAi())return;
        pathYaw=getYRot();separateFacing=navigating;
        if(navigating&&state==State.FOOTWORK){
            yRotO=heading;setYRot(heading);setYBodyRot(heading);setYHeadRot(heading);
        }
        try{
        if(isReflection()&&(reflectionOwner==null||!reflectionOwner.isAlive()||reflectionOwner.isRemoved()||reflectionOwner.returning||reflectionOwner.preview||reflectionOwner.phase()!=phase()||server.getGameTime()>=reflectionExpiry)){dissolve();return;}
        if(isReflection())copyCrystals(reflectionOwner);
        long now=server.getGameTime();
        advanceStride(position());
        updateMist();
        if(home==null){home=position();nextMove=now+45;}
        if(!isReflection()&&!transitioned&&getHealth()<=getMaxHealth()*.5f){phaseChange(now);return;}
        if(state!=State.TRANSITION&&(returning||position().distanceToSqr(home)>32*32)){if(!returning){returning=true;engaged=false;if(isReflection()){dissolve();return;}discardReflections();clearMist();clearCast();stopMoving();setTarget(null);lastTargetId=null;previousTargetPosition=null;nextMove=now;}idlePatrol(now);return;}
        if(state==State.TRANSITION||state==State.DETECT||state==State.HIT||state==State.CAST){
            // Remember what was actually seen through long casts; the locked aim stays unchanged.
            if(lastTargetId!=null){
                if(server.getPlayerByUUID(lastTargetId) instanceof ServerPlayer tracked&&viable(tracked)&&hasLineOfSight(tracked)){
                    lastSeen=now;
                    updateTargetMotion(tracked);
                }
            }
            if(state==State.CAST){
                faceYaw(lockedYaw(),180); if(!committed && !targetStillEligible(server.getPlayerByUUID(lockedPlayer))){clearCast(); state=State.FOOTWORK; nextDecision=now+WitchBrain.recovery(phase()); nextMove=now; motion(1);return;}
                // Cast damage is evaluated only against this current action and authored timeline.
                if(spell==WitchBrain.Spell.DASH&&!dashed&&frame(0)>=WitchSpellGeometry.DASH_WARP){
                    if(!dashPathClear(dashDestination)||position().distanceToSqr(castOrigin())>.25){
                        clearCast();state=State.FOOTWORK;nextDecision=now+WitchBrain.recovery(phase());
                        nextMove=now;motion(1);return;
                    }
                    teleportTo(dashDestination.x,dashDestination.y,dashDestination.z);
                    dashed=true;lastTickPosition=position();
                }
                if(!committed&&frame(0)>=spell.commitTick){
                    committed=true;
                    if(spell==WitchBrain.Spell.SILENCE)releaseMist();
                }
                if(spell==WitchBrain.Spell.REFLECTION&&!isReflection()&&committed){
                    boolean spawned=spawnReflections(server,now);
                    clearCast();state=State.FOOTWORK;nextDecision=now+(spawned?splitRecovery():20);
                    nextMove=now;motion(1);return;
                }
                if(hit!=null)hit.tick((int)frame(0));
            }
            if(now<actionEnd)return;
            if(lastTargetId!=null&&server.getPlayerByUUID(lastTargetId) instanceof ServerPlayer player){
                boolean first=state==State.DETECT||state==State.TRANSITION;
                boolean ranged=spell==WitchBrain.Spell.FAN||spell==WitchBrain.Spell.CRYSTALS;
                pressUntil=first||ranged?now+WitchBrain.approachWindow(
                    player.position().subtract(position()).horizontalDistance(),player.getY()-getY(),first):0;
            }
            nextDecision=now+WitchBalance.recovery(spell,phase());
            clearCast();state=State.FOOTWORK;nextMove=now;
        }
        ServerPlayer target=selectTarget(server,now);
        if(target==null){
            setTarget(null);if(engaged){focusPlayer=null;focusedCasts=0;engaged=false;returning=true;if(isReflection()){dissolve();return;}discardReflections();clearMist();clearCast();stopMoving();nextMove=now;lastTargetId=null;previousTargetPosition=null;}
            idlePatrol(now);return;
        }
        boolean seen=hasLineOfSight(target);if(seen)lastSeen=now;
        updateTargetMotion(target);setTarget(target);returning=false;
        if(!engaged){
            engaged=true;
            float previousFacing=getYRot();
            face(target.position(),180);
            startAction(State.DETECT,6,now,44);
            entityData.set(PREVIOUS_YAW,previousFacing);
            return;
        }
        state=State.FOOTWORK;
        if(target.position().subtract(position()).horizontalDistance()<=(Math.abs(target.getY()-getY())>1.5?2.45:10.5))pressUntil=0;
        // A navigable, elevated target calls for footwork, not four volleys
        // from the same ledge. If we have no path, don't wait out a long timer.
        if(now<pressUntil&&now>=nextDecision&&getNavigation().isDone()&&now<nextMove)pressUntil=0;
        if(now>=nextDecision&&now>=pressUntil&&seen&&onGround()){
            // Finish turning before starting a tell. A flanking player gets a readable correction.
            if(facing(target.position(),19)){
                var context=tactics(server,target,now,seen);
                var selected=now<introUntil?brain.introduction(context,now):null;
                if(selected!=null)introUntil=0;
                else selected=brain.choose(context,now,decisions);
                // A sealed passage should produce another legal cast, never a
                // complete summoning animation when no two slots are connected.
                if(selected==WitchBrain.Spell.REFLECTION&&splitSites(position(),0)==null)
                    selected=brain.choose(context,now,decisions,false);
                if(selected!=null){beginCast(selected,target,now);return;}
                nextDecision=now+5;
            }
        }
        footwork(target,now);
        }finally{if(!isReflection()){if(!isRemoved()&&isAlive()&&phase()==2&&!isNoAi())updatePhysicalCrystals(server);updateBossBar(server);}}
    }
    @Override public void knockback(double strength,double x,double z){if(state!=State.CAST&&state!=State.TRANSITION)super.knockback(strength,x,z);}
    private int unavailableCrystals(){
        int mask=destroyedMask();
        if(phase()!=2||isReflection())return mask;
        // Never grant protection for a temporarily invisible or obstructed hitbox.
        // Dormancy is not destruction: the persistent HP and destroyed mask are untouched.
        for(int i=0;i<physicalCrystals.length;i++){
            WitchCrystal c=physicalCrystals[i];
            if(c==null||!c.isAlive()||!c.active())mask|=1<<i;
        }
        return mask;
    }
    @Override public boolean hurt(DamageSource source,float amount){
        if(inTransit() && source.getEntity() instanceof Player)return false;
        if(isReflection()){if(level().isClientSide||isRemoved()||amount<=0||isInvulnerableTo(source))return false;dissolve();return true;}
        float factor=source.getEntity() instanceof Player&&!preview?WitchBalance.incoming(phase(),state.name(),frame(0),spell==null?0:spell.commitTick,unavailableCrystals()):1f;boolean result=super.hurt(source,amount*factor);
        if(result&&factor<.99f&&level() instanceof ServerLevel l)RIME.at(l,position().add(0,1.6,0));
        if(result&&!level().isClientSide&&!preview&&!isDeadOrDying()){
            long now=level().getGameTime();pressureUntil=now+80;
            if(source.getEntity() instanceof ServerPlayer p){recentAttacker=p.getUUID();attackerUntil=now+100;}
            if(!transitioned&&getHealth()<=getMaxHealth()*.5f)phaseChange(now);
            else if(now>=hitUntil&&(state==State.PATROL||state==State.RETURN||state==State.FOOTWORK&&source.getEntity()!=null&&distanceTo(source.getEntity())>8&&now<nextDecision)){hitUntil=now+140;startAction(State.HIT,7,now,36);}
        }
        return result;
    }
    @Override public void die(DamageSource source){
        if(isReflection()){if(!level().isClientSide)dissolve();return;}
        if(!level().isClientSide&&!preview){bossBar.removeAllPlayers();discardReflections();clearMist();clearCast();stopMoving();state=State.DEAD;setDestroyedMask(7);setClip(9,phase(),0);}
        super.die(source);
    }
    @Override protected void tickDeath(){
        if(preview){super.tickDeath();return;}
        // Preserve the full authored 64-tick death animation. No custom rewards in this milestone.
        if(++deathTime>=64&&!level().isClientSide&&!isRemoved()){level().broadcastEntityEvent(this,(byte)60);remove(RemovalReason.KILLED);}
    }
    private void updateBossBar(ServerLevel server){if(!isAlive()||isRemoved()||preview||!engaged||returning){bossBar.removeAllPlayers();return;}boolean showFirst=phase()==1||state==State.TRANSITION&&frame(0)<5;bossBar.setName(Component.literal(showFirst?"Морозная ведьма • I фаза":"Морозная ведьма • II фаза"));bossBar.setColor(showFirst?BossEvent.BossBarColor.BLUE:BossEvent.BossBarColor.WHITE);bossBar.setProgress(showFirst&&phase()==2?0f:WitchBalance.phaseProgress(getHealth(),getMaxHealth(),phase()));for(ServerPlayer p:server.players())if(!p.isSpectator()&&p.distanceToSqr(this)<=32*32)bossBar.addPlayer(p);for(ServerPlayer p:List.copyOf(bossBar.getPlayers()))if(p.level()!=server||p.isSpectator()||p.distanceToSqr(this)>32*32)bossBar.removePlayer(p);}
    private void discardPhysicalCrystals(){for(int i=0;i<3;i++){var c=physicalCrystals[i];if(c!=null)c.discard();physicalCrystals[i]=null;}}
    void crystalHealthChanged(int index,float hp){if(isReflection()||index<0||index>=3||(destroyedMask()&(1<<index))!=0)return;crystalHp[index]=Math.max(0,Math.min(12,hp));if(crystalHp[index]<=0)setDestroyedMask(destroyedMask()|(1<<index));}
    private void updatePhysicalCrystals(ServerLevel server){for(int i=0;i<3;i++){if((destroyedMask()&(1<<i))!=0)continue;try{var pose=WitchCrystalTracks.pose(this,i,0);WitchCrystal c=physicalCrystals[i];if(c==null||c.isRemoved()){if(pose.scale()<.12f)continue;c=WitchMod.CRYSTAL.get().create(server);if(c==null)continue;c.initialize(this,i,crystalHp[i]);c.follow(pose);if(!c.active()||!server.addFreshEntity(c))continue;physicalCrystals[i]=c;}else c.follow(pose);}catch(Exception ex){com.mojang.logging.LogUtils.getLogger().error("Crystal track failed",ex);discardPhysicalCrystals();break;}}}
    WitchCrystal crystal(int i){return physicalCrystals[i];}
    public boolean isReflection(){return getType()==WitchMod.REFLECTION.get();}
    private void dissolve(){
        if(isRemoved())return;
        if(level() instanceof ServerLevel s)SHED.at(s,position().add(0,1.4,0));
        clearMist();clearCast();discard();
    }
    private void discardReflections(){for(WitchMob c:List.copyOf(reflections))if(!c.isRemoved())c.dissolve();reflections.clear();}
    @Override public void remove(RemovalReason reason){
        if(!level().isClientSide){bossBar.removeAllPlayers();discardPhysicalCrystals();discardReflections();if(hit!=null)hit.cancel();}
        super.remove(reason);
    }
    @Override public boolean shouldBeSaved(){return !isReflection()&&super.shouldBeSaved();}
    @Override public boolean save(CompoundTag t){return !isReflection()&&super.save(t);}
    @Override public boolean saveAsPassenger(CompoundTag t){return !isReflection()&&super.saveAsPassenger(t);}
    private void initializeReflection(WitchMob owner,Vec3 at,long now){
        entityData.set(SPLIT_START,(int)now);
        reflectionOwner=owner;reflectionExpiry=now+140;home=owner.home==null?owner.position():owner.home;
        transitioned=owner.phase()==2;setActorRole(4);setClip(1,owner.phase(),0);
        // Match the interrupted summoning pose, including facing and phase.
        entityData.set(PREVIOUS,14);entityData.set(PREVIOUS_PHASE,owner.phase());
        entityData.set(PREVIOUS_END,owner.frame(0));entityData.set(PREVIOUS_YAW,owner.getYRot());
        copyCrystals(owner);moveTo(at.x,at.y,at.z,owner.getYRot(),0);setOnGround(true);
        setHealth(getMaxHealth());lastTickPosition=at;engaged=true;state=State.FOOTWORK;
        nextDecision=now+splitRecovery();nextMove=now;lastTargetId=owner.lockedPlayer;lastSeen=now;
        brain.used(WitchBrain.Spell.REFLECTION,now,decisions);
    }
    private record Split(Vec3 left,Vec3 right){}
    private record Cell(Vec3 at,int steps){}
    private static final int[] DX={1,0,-1,0},DZ={0,1,0,-1};

    private boolean splitStep(Vec3 from,Vec3 to){
        // Move at the HIGHER of the two supported foot planes, just as a
        // one-block step lifts the boot before its leading edge reaches the rise.
        // Sweep full body width. No support on the other side means no edge.
        double y=Math.max(from.y,to.y);
        if(Math.abs(to.y-from.y)>1.001)return false;
        Vec3 a=new Vec3(from.x,y,from.z);
        AABB volume=getBoundingBox().move(a.subtract(position()))
            .expandTowards(to.x-from.x,0,to.z-from.z);
        return level().noCollision(this,volume)&&level().getEntities(this,volume,
            e->e instanceof LivingEntity&&!(e instanceof WitchCrystal)&&e.isAlive()&&!e.isSpectator()).isEmpty();
    }
    private boolean splitVisible(Vec3 center,Vec3 at){
        var context=new net.minecraft.world.level.ClipContext(center.add(0,1.35,0),at.add(0,1.35,0),
            net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,this);
        return level().clip(context).getType()==net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /** At most 81 connected cells within five blocks. No diagonal cuts past
     * fence corners or landing on a ledge isolated by a pit. The extra sight
     * check excludes a slot hidden on the far side of a closed gate. */
    private Split splitSites(Vec3 center,double turn){
        if(!onGround()||!safe(center))return null;
        var candidates=new ArrayList<Vec3>();
        var cells=new ArrayList<Cell>();
        int cx=Mth.floor(center.x),cz=Mth.floor(center.z);
        boolean[] seen=new boolean[11*11];
        seen[60]=true;
        cells.add(new Cell(center,0));
        for(int i=0;i<cells.size();i++){
            Cell here=cells.get(i);
            if(here.steps>=6)continue;
            int x=Mth.floor(here.at.x),z=Mth.floor(here.at.z);
            for(int j=0;j<4;j++){
                int ax=x+DX[j],az=z+DZ[j];
                if(Math.abs(ax-cx)>5||Math.abs(az-cz)>5)continue;
                int key=60+(ax-cx)+11*(az-cz);
                if(seen[key])continue;
                double u=ax+.5,v=az+.5;
                double d=(u-center.x)*(u-center.x)+(v-center.z)*(v-center.z);
                if(d>22)continue;
                double y=WitchTerrain.floor(level(),u,v,here.at.y,1,1);
                if(!Double.isFinite(y)||Math.abs(y-center.y)>2)continue;
                Vec3 dest=new Vec3(u,y,v);
                if(!safe(dest)||!splitStep(here.at,dest))continue;
                seen[key]=true;
                cells.add(new Cell(dest,here.steps+1));
                if(d>=5.29&&splitVisible(center,dest))candidates.add(dest);
            }
        }
        // Prefer opposed flanks about 3.6 blocks away. Angle only breaks ties,
        // never determines whether an otherwise walkable slot can be found.
        double best=-Double.MAX_VALUE,cos=Math.cos(turn),sin=Math.sin(turn);
        Split pair=null;
        for(int i=0;i<candidates.size();i++)for(int j=i+1;j<candidates.size();j++){
            Vec3 l=candidates.get(i),r=candidates.get(j);
            double dx=r.x-l.x,dz=r.z-l.z,span=Math.hypot(dx,dz);
            if(span<2.8)continue;
            double dl=Math.hypot(l.x-center.x,l.z-center.z)-3.6;
            double dr=Math.hypot(r.x-center.x,r.z-center.z)-3.6;
            double score=span-1.6*(dl*dl+dr*dr)-.35*(Math.abs(l.y-center.y)+Math.abs(r.y-center.y))
                +.32*Math.abs(dx*cos+dz*sin);
            if(score>best){best=score;pair=new Split(l,r);}
        }
        return pair;
    }
    private boolean spawnReflections(ServerLevel server,long now){
        reflections.removeIf(WitchMob::isRemoved);if(!reflections.isEmpty())return false;
        Vec3 center=position();
        double angle=Math.toRadians(lockedYaw())+decisions.nextDouble()*.6-.3;
        // Re-evaluate the actual world at release. A door can close after windup.
        Split pair=splitSites(center,angle);
        if(pair==null)return false;
        var slots=new ArrayList<>(List.of(center,pair.left,pair.right));java.util.Collections.shuffle(slots,decisions);
        Vec3 destination=slots.removeFirst();
        for(Vec3 at:slots){WitchMob c=WitchMod.REFLECTION.get().create(server);if(c==null){discardReflections();return false;}c.initializeReflection(this,at,now);if(!server.addFreshEntity(c)){discardReflections();return false;}reflections.add(c);}
        entityData.set(SPLIT_START,(int)now);
        teleportTo(destination.x,destination.y,destination.z);setDeltaMovement(Vec3.ZERO);lastTickPosition=position();
        return true;
    }
    @Override public void addAdditionalSaveData(CompoundTag t){
        super.addAdditionalSaveData(t);for(int i=0;i<3;i++)t.putFloat("WitchCrystalHP"+i,crystalHp[i]);t.putInt("WitchPhase",phase());t.putInt("WitchClip",clip());t.putInt("WitchStart",entityData.get(START));t.putInt("WitchDestroyed",destroyedMask());t.putInt("WitchRole",actorRole());t.putBoolean("WitchPreview",preview);t.putBoolean("WitchTransitioned",transitioned);t.putLongArray("WitchCooldowns",brain.cooldowns());t.putInt("WitchLastSpell",brain.lastOrdinal());t.putInt("WitchPreviousSpell",brain.previousOrdinal());t.putIntArray("WitchPriorSpells",brain.prior());t.putInt("WitchRepeatCount",brain.repeats());t.putLong("WitchNextDecision",nextDecision);
        if(home!=null){t.putDouble("WitchHomeX",home.x);t.putDouble("WitchHomeY",home.y);t.putDouble("WitchHomeZ",home.z);}
    }
    @Override public void readAdditionalSaveData(CompoundTag t){
        super.readAdditionalSaveData(t);if(t.contains("WitchCooldowns"))brain.restore(t.getLongArray("WitchCooldowns"),t.getInt("WitchLastSpell"),t.getInt("WitchRepeatCount"),t.contains("WitchPreviousSpell")?t.getInt("WitchPreviousSpell"):-1);brain.restorePrior(t.getIntArray("WitchPriorSpells"));nextDecision=Math.max(level().getGameTime()+20,t.getLong("WitchNextDecision"));if(t.contains("WitchHomeX"))home=new Vec3(t.getDouble("WitchHomeX"),t.getDouble("WitchHomeY"),t.getDouble("WitchHomeZ"));
        preview=t.getBoolean("WitchPreview")||(!t.contains("WitchPreview")&&isNoAi());transitioned=t.getBoolean("WitchTransitioned")||(!preview&&t.getInt("WitchPhase")==2);setDestroyedMask(t.getInt("WitchDestroyed"));for(int i=0;i<3;i++)if((destroyedMask()&(1<<i))==0&&t.contains("WitchCrystalHP"+i))crystalHp[i]=Math.max(.01f,Math.min(12,t.getFloat("WitchCrystalHP"+i)));
        if(preview){playDelayed(Math.max(1,Math.min(24,t.getInt("WitchClip"))),Math.max(1,Math.min(2,t.getInt("WitchPhase"))),0);setActorRole(t.getInt("WitchRole"));}
        else{enableBrain();if(isDeadOrDying()){state=State.DEAD;setClip(9,transitioned?2:1,0);setDestroyedMask(7);}}
    }
}
