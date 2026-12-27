package fw.rimewild;

import java.util.*;
import net.minecraft.network.syncher.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Every quill has its own velocity, range and earliest intersection. No tracking after release. */
final class Lance extends Entity implements TraceableEntity {
    private static EntityDataAccessor<Float> f(){return SynchedEntityData.defineId(Lance.class,EntityDataSerializers.FLOAT);}
    static final EntityDataAccessor<Integer> TYPE=SynchedEntityData.defineId(Lance.class,EntityDataSerializers.INT);
    static final EntityDataAccessor<Float> DX=f(),DY=f(),DZ=f();
    Denizen owner;float power;double remains;boolean harmless;
    Lance(EntityType<? extends Lance> t,Level w){super(t,w);noPhysics=true;setNoGravity(true);}
    @Override public Entity getOwner(){return owner;}
    static void fire(Denizen m,String socket,Vec3 target,int count,float spread,double speed){
        Vec3 muzzle=m.at(socket);
        if(!Combat.clear(m,Combat.chest(m),muzzle))return;
        Vec3 direction=target.subtract(muzzle).normalize();
        if(direction.lengthSqr()<.9)direction=m.forward();
        for(int i=0;i<count;i++){
            int side=i-count/2;
            Vec3 vector=direction.yRot(side*spread).add(0,count==3&&side!=0?-.024*Math.abs(side):.0,0).normalize().scale(speed);
            Lance q=Rimewild.BOLT.get().create(m.level());
            if(q==null)continue;
            q.owner=m;q.power=m.act().damage();q.harmless=m.copy();q.remains=m.act().reach();
            q.setPos(muzzle);q.setOldPosAndRot();
            q.entityData.set(TYPE,m.kin.ordinal()|(q.harmless?16:0));
            q.entityData.set(DX,(float)vector.x);q.entityData.set(DY,(float)vector.y);q.entityData.set(DZ,(float)vector.z);
            m.realm().addFreshEntity(q);
        }
        Flake.forKin(m.kin).emit(m.realm(),muzzle,5,.06,.05);
    }
    Vec3 velocity(){return new Vec3(entityData.get(DX),entityData.get(DY),entityData.get(DZ));}
    int type(){return entityData.get(TYPE)&15;}
    boolean fake(){return (entityData.get(TYPE)&16)!=0;}
    @Override public void tick(){
        super.tick();
        if(level().isClientSide)return;
        if(owner==null||owner.isRemoved()||!owner.isAlive()||remains<.01||tickCount>60){discard();return;}
        Vec3 v=velocity(),a=position(),b=a.add(v.scale(Math.min(1,remains/Math.max(.0001,v.length()))));
        if(!level().hasChunkAt(BlockPos.containing(b))){discard();return;}
        var hit=Combat.clip(this,a,b);
        boolean wall=hit.getType()!=HitResult.Type.MISS;
        Vec3 end=wall?hit.getLocation():b;
        Player closest=null;Vec3 point=null;double dist=a.distanceToSqr(end)+.0001;
        for(var p:owner.realm().players()){
            if(!Combat.valid(p))continue;
            Vec3 cut=Combat.intersect(p.getBoundingBox(),a,end,.114);
            if(cut==null||a.distanceToSqr(cut)>=dist||!Combat.clear(this,cut,Combat.chest(p)))continue;
            dist=a.distanceToSqr(cut);closest=p;point=cut;
        }
        if(closest!=null){
            if(!harmless)Combat.hit(owner,closest,power,a,point,.18,new HashSet<>(),this);
            else Flake.ECHO.emit(owner.realm(),point,4,.09,.04);
            discard();return;
        }
        if(wall){
            Flake.POWDER.emit(owner.realm(),end.subtract(v.scale(.025)),3,.036,.034);
            discard();return;
        }
        setPos(end);remains-=a.distanceTo(end);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(TYPE,0);b.define(DX,0f);b.define(DY,0f);b.define(DZ,0f);
    }
    @Override protected void addAdditionalSaveData(CompoundTag t){}
    @Override protected void readAdditionalSaveData(CompoundTag t){}
}
