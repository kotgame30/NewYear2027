package fw.witchvisual;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import static fw.witchvisual.WitchContact.Mark.*;
import com.mojang.logging.LogUtils;

/** Registered, tracked, short-lived magical projectile. Its own tick owns movement and collision.
 * No disk persistence: an interrupted/unloaded cast cannot restore bullets or repeat damage. */
public final class WitchNeedle extends Entity implements TraceableEntity {
    private static EntityDataAccessor<Integer> integer(){return SynchedEntityData.defineId(WitchNeedle.class,EntityDataSerializers.INT);}
    private static EntityDataAccessor<Float> number(){return SynchedEntityData.defineId(WitchNeedle.class,EntityDataSerializers.FLOAT);}
    private static final EntityDataAccessor<Integer> CLIP=integer(),PHASE=integer(),INDEX=integer(),START=integer();
    private static final EntityDataAccessor<Float> OX=number(),OY=number(),OZ=number(),TX=number(),TY=number(),TZ=number(),YAW=number();
    private WitchMob owner;private WitchHit cast;private int lastFrame;
    public WitchNeedle(EntityType<? extends WitchNeedle> type,Level level){super(type,level);setNoGravity(true);noPhysics=true;}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(CLIP,11);b.define(PHASE,1);b.define(INDEX,0);b.define(START,0);
        b.define(OX,0f);b.define(OY,0f);b.define(OZ,0f);b.define(TX,0f);b.define(TY,0f);b.define(TZ,0f);b.define(YAW,0f);
    }
    public int clip(){return entityData.get(CLIP);}public int phase(){return entityData.get(PHASE);}public int index(){return entityData.get(INDEX);}
    public int firstFrame(){return WitchSpellGeometry.launch(clip()==17,index());}
    public int lastFlightFrame(){return WitchSpellGeometry.flightEnd(clip()==17,index());}
    public float frame(float partial){return Math.max(firstFrame(),Math.min(lastFlightFrame(),(int)level().getGameTime()-entityData.get(START)+partial));}
    public WitchAttackLayout layout(){return new WitchAttackLayout(clip(),new Vec3(entityData.get(OX),entityData.get(OY),entityData.get(OZ)),new Vec3(entityData.get(TX),entityData.get(TY),entityData.get(TZ)),entityData.get(YAW),0);}
    @Override public Entity getOwner(){return owner;}
    public void start(WitchMob owner,WitchHit cast,WitchAttackLayout layout,int phase,int i,int startTick)throws Exception{
        this.owner=owner;this.cast=cast;entityData.set(CLIP,layout.clip);entityData.set(PHASE,phase);entityData.set(INDEX,i);entityData.set(START,startTick);
        Vec3 target=layout.world(layout.aim);entityData.set(OX,(float)layout.origin.x);entityData.set(OY,(float)layout.origin.y);entityData.set(OZ,(float)layout.origin.z);
        entityData.set(TX,(float)target.x);entityData.set(TY,(float)target.y);entityData.set(TZ,(float)target.z);entityData.set(YAW,layout.yaw);
        lastFrame=firstFrame();setPos(positionAt(lastFrame));setOldPosAndRot();
    }
    public Vec3 localAt(float frame)throws Exception{
        int a=(int)Math.floor(frame),b=Math.min(lastFlightFrame(),a+1);
        Vec3 p=WitchHitTracks.sample(clip(),phase(),index(),a).lerp(WitchHitTracks.sample(clip(),phase(),index(),b),frame-a);
        WitchAttackLayout l=layout();return clip()==11?l.fan(p,frame):l.crystal(p,index());
    }
    public Vec3 positionAt(float frame)throws Exception{return layout().world(localAt(frame));}
    private static boolean clearLaunch(Level level,Entity owner,Vec3 origin,Vec3 start){
        // The source clips already place their first live frame well in front of the caster.
        // Test that short segment too, or a wall placed inside the warning can be skipped.
        if(!level.hasChunkAt(net.minecraft.core.BlockPos.containing(start)))return false;
        Vec3 muzzle=origin.add(0,1.58,0);
        return level.clip(new ClipContext(muzzle,start,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,owner)).getType()==HitResult.Type.MISS;
    }
    boolean clearLaunch(){
        return clearLaunch(level(),owner,layout().origin,position());
    }
    private static Vec3 contact(Level level,Entity context,AABB victim,Vec3 a,Vec3 b){
        AABB inflated=victim.inflate(.22);
        Vec3 hit=inflated.contains(a)?a:inflated.clip(a,b).orElse(null);
        if(hit==null)return null;
        // A hit on the outer collision margin cannot pass through a pane or fence.
        Vec3 nearest=new Vec3(WitchAttackLayout.clamp(hit.x,victim.minX,victim.maxX),
                              WitchAttackLayout.clamp(hit.y,victim.minY,victim.maxY),
                              WitchAttackLayout.clamp(hit.z,victim.minZ,victim.maxZ));
        if(nearest.distanceToSqr(hit)>1e-10&&level.clip(new ClipContext(hit,nearest,
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,context)).getType()!=HitResult.Type.MISS)return null;
        return hit;
    }
    @Override public void tick(){
        super.tick();if(!(level() instanceof ServerLevel l))return;
        if(owner==null||cast==null||!owner.isAlive()||owner.currentHit()!=cast||(owner.actorRole()>=2&&!owner.isReflection())||(clip()==17&&(owner.destroyedMask()&(1<<index()))!=0)){discard();return;}
        int now=(int)l.getGameTime()-entityData.get(START);
        try{
            int end=Math.min(now,lastFlightFrame());
            for(int f=lastFrame+1;f<=end;f++){
                Vec3 a=positionAt(f-1),b=positionAt(f);
                if(!l.hasChunkAt(net.minecraft.core.BlockPos.containing(a))||!l.hasChunkAt(net.minecraft.core.BlockPos.containing(b))){cast.projectileEnded(this);discard();return;}
                setPos(a);
                BlockHitResult block=l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
                Vec3 hit=block.getType()==HitResult.Type.MISS?null:block.getLocation();
                double nearest=hit==null?Double.POSITIVE_INFINITY:a.distanceToSqr(hit);ServerPlayer victim=null;
                for(ServerPlayer p:l.players()){
                    if(!WitchHit.eligible(p))continue;
                    Vec3 at=contact(l,this,p.getBoundingBox(),a,b);
                    if(at!=null&&a.distanceToSqr(at)<nearest){nearest=a.distanceToSqr(at);victim=p;hit=at;}
                }
                if(hit!=null){if(Boolean.getBoolean("fw.witch.terrainqa")&&victim==null)System.out.println("WITCH_NEEDLE_BLOCK id="+getId()+" frame="+f+" block="+block.getBlockPos()+" point="+hit);if(victim!=null)cast.projectileHit(this,victim,f);
                    setPos(hit);
                    // Bias back along the incoming segment, never spawn flecks on the far side of the wall.
                    SNAP.at(l,hit.add(a.subtract(b).normalize().scale(.039)));
                    cast.projectileEnded(this);discard();return;
                }
                setDeltaMovement(b.subtract(a));setPos(b);lastFrame=f;
            }
            if(now>=lastFlightFrame()){cast.projectileEnded(this);discard();}
        }catch(Exception e){LogUtils.getLogger().error("Frost Witch projectile stopped",e);cast.projectileEnded(this);discard();}
    }
    public static boolean predictedFan(Level level,Entity context,Vec3 origin,Vec3 target,int phase,AABB targetBox){
        float yaw=(float)Math.toDegrees(Math.atan2(origin.x-target.x,target.z-origin.z));
        WitchAttackLayout layout=new WitchAttackLayout(11,origin,target,yaw,0);
        try{
            for(int i:new int[]{2,1,3,0,4}){
                int first=WitchSpellGeometry.launch(false,i);
                Vec3 a=layout.world(layout.fan(WitchHitTracks.sample(11,phase,i,first),first));
                if(!clearLaunch(level,context,origin,a))continue;
                for(int t=first+1;t<=WitchSpellGeometry.flightEnd(false,i);t++){
                    Vec3 b=layout.world(layout.fan(WitchHitTracks.sample(11,phase,i,t),t));
                    var block=level.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,context));
                    Vec3 hit=contact(level,context,targetBox,a,b);
                    if(hit!=null&&(block.getType()==HitResult.Type.MISS||a.distanceToSqr(hit)<a.distanceToSqr(block.getLocation())))return true;
                    if(block.getType()!=HitResult.Type.MISS)break;
                    a=b;
                }
            }
        }catch(Exception ex){return false;}
        return false;
    }
    @Override public boolean shouldBeSaved(){return false;}
    @Override public boolean save(CompoundTag t){return false;}
    @Override public boolean saveAsPassenger(CompoundTag t){return false;}
    @Override public boolean isPickable(){return false;}
    @Override public boolean isAttackable(){return false;}
    @Override public boolean shouldRenderAtSqrDistance(double distance){return distance<64*64;}
    @Override protected void readAdditionalSaveData(CompoundTag t){}
    @Override protected void addAdditionalSaveData(CompoundTag t){}
}
