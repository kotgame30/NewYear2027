package fw.market;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Two unsaved hit volumes attached to the real machine. No inventory or player ID
 * is replicated. The authoritative operation survives the loss of either visual. */
public final class WinchRig extends Entity {
    static final int CAR=1,LOADED=2,FAST=4,RETURN=8,TURN=16,RED=32;
    private static final EntityDataAccessor<Integer> FLAGS=key(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START=key(EntityDataSerializers.LONG);
    private static <T> EntityDataAccessor<T> key(EntityDataSerializer<T> s){return SynchedEntityData.defineId(WinchRig.class,s);}
    private double destX,destY,destZ;
    private int frames;
    SiteFrame frame;
    WinchRig(EntityType<? extends WinchRig> type,Level world){
        super(type,world);noPhysics=true;setNoGravity(true);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(FLAGS,0);b.define(START,0L);
    }
    @Override protected void readAdditionalSaveData(CompoundTag n){}
    @Override protected void addAdditionalSaveData(CompoundTag n){}
    @Override public boolean isPickable(){return true;}
    @Override public boolean isPushable(){return false;}
    @Override public boolean canBeCollidedWith(){return cart()&&!turning()&&!returning();}
    @Override protected boolean canAddPassenger(Entity rider){return false;}
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source,float amount){return false;}
    private boolean flag(int bit){return (entityData.get(FLAGS)&bit)!=0;}
    public boolean cart(){return flag(CAR);}
    public boolean delivered(){return flag(LOADED);}
    public boolean returning(){return flag(RETURN);}
    public boolean full(){return flag(FAST);}
    public boolean turning(){return flag(TURN);}
    public boolean blocked(){return flag(RED);}
    public double age(float partial){return Math.max(0,level().getGameTime()+partial-entityData.get(START));}
    public double reach(float partial){return reach(entityData.get(FLAGS),age(partial));}
    public static double reach(int bits,double t){
        if((bits&LOADED)!=0)return 1;
        double fraction=(bits&RETURN)!=0?1-t/37:(bits&TURN)==0?0:(t-31)/((bits&FAST)!=0?45:62);
        double x=Math.clamp(fraction,0,1);
        return (3-2*x)*x*x;
    }
    static Vec3 location(SiteFrame frame,boolean cart,double distance){
        return cart?frame.local(.5,.105,1.31+distance*4.04):frame.local(4.29,.35,5.04);
    }
    void align(SiteFrame f,int bits,long time,boolean wagon){
        frame=f;
        var pos=location(f,wagon,reach(bits,time));
        int flags=bits|(wagon?CAR:0);
        if(entityData.get(FLAGS)!=flags||Math.abs(age(0)-time)>3&&(bits&(TURN|RETURN|RED))!=0)
            entityData.set(START,level().getGameTime()-time);
        entityData.set(FLAGS,flags);
        if(distanceToSqr(pos)>1.e-10)setPos(pos);
        setYRot(f.yaw(0));
    }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps){
        setYRot(yaw);
        if(!level().isClientSide||distanceToSqr(x,y,z)>2||!cart()){
            frames=0;setPos(x,y,z);return;
        }
        destX=x;destY=y;destZ=z;frames=2;
    }
    @Override public void tick(){
        super.tick();
        if(level().isClientSide&&frames>0){
            setPos(getX()+(destX-getX())/frames,getY()+(destY-getY())/frames,getZ()+(destZ-getZ())/frames);frames--;
        }
    }
    @Override public InteractionResult interact(Player user,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(user instanceof ServerPlayer p)Winch.touch(p,this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
