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
    private static final int BUFFER=64;
    private double positionOnRail,rate;
    private long stopped;
    private int lidTime;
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
    @Override public boolean canBeCollidedWith(){return cart();}
    @Override protected boolean canAddPassenger(Entity rider){return false;}
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source,float amount){return false;}
    private boolean flag(int bit){return (entityData.get(FLAGS)&bit)!=0;}
    public boolean cart(){return flag(CAR);}
    public boolean delivered(){return flag(LOADED);}
    public boolean returning(){return flag(RETURN);}
    public boolean full(){return flag(FAST);}
    public boolean turning(){return flag(TURN);}
    public boolean blocked(){return flag(RED);}
    public int panel(){return flag(128)?(entityData.get(FLAGS)>>>8)&3:-1;}
    public int echo(){return panel()<0?0:(entityData.get(FLAGS)>>>10)&3;}
    void gauge(SiteFrame f,int i){
        frame=f;entityData.set(FLAGS,128|(i<<8));
        Vec3 pos=f.local((i-1)*7+1.50,1.10,2.14);
        setPos(pos);setYRot(f.yaw(0));setOldPosAndRot();
    }
    void strike(int value){
        entityData.set(FLAGS,128|(panel()<<8)|(value<<10));
        entityData.set(START,level().getGameTime());
    }
    public double age(float partial){return Math.max(0,level().getGameTime()+partial-entityData.get(START));}
    public double reach(float partial){
        int bits=entityData.get(FLAGS);
        return (bits&BUFFER)==0?reach(bits,age(partial)):(bits>>>8)/4096.;
    }
    public static double reach(int bits,double t){
        if((bits&LOADED)!=0)return 1;
        double fraction=(bits&RETURN)!=0?1-t/37:(bits&TURN)==0?0:(t-31)/((bits&FAST)!=0?45:62);
        double x=Math.clamp(fraction,0,1);
        return (3-2*x)*x*x;
    }
    // A siding joins the original centre rail with a continuous tangent.
    // The modeller, the server collision check and the wheels use one curve.
    public static double trackZ(double t){return 1.91+t*3.44;}
    public static double trackX(double t){
        double bend=Math.clamp(t/.82,0,1);
        return -1.05+1.55*bend*bend*(3-2*bend);
    }
    public static double heading(double t){
        double bend=Math.clamp(t/.82,0,1);
        return Math.toDegrees(Math.atan(1.55*6*bend*(1-bend)/(.82*3.44)));
    }
    static Vec3 location(SiteFrame frame,boolean cart,double distance){
        return cart?frame.local(trackX(distance),.105,trackZ(distance)):frame.local(4.29,.35,5.04);
    }
    // A spectator can see the same delayed cart as the owner. Never phase
    // through a bystander and never let a jam hold a paid manifest hostage.
    boolean obstructed(Vec3 step){
        double turn=Math.abs(heading(positionOnRail))/40.;
        var box=getBoundingBox().expandTowards(step).inflate(.054+turn*.196,0,.11+turn*.128);
        return !level().getEntitiesOfClass(LivingEntity.class,box,e->e.isAlive()&&!e.isSpectator()).isEmpty();
    }
    void align(SiteFrame f,int bits,long time,boolean wagon){
        double desired=reach(bits,time);
        int flags=bits|(wagon?CAR:0);
        if(wagon&&frame!=null){
            double old=positionOnRail;
            double gap=desired-old;
            if(Math.abs(gap)>1e-6){
                rate=Math.min(.042,rate+.005);
                double next=old+Math.clamp(gap,-rate,rate);
                var step=location(f,true,next).subtract(position());
                if(obstructed(step)){
                    if(stopped==0)Winch.brake(this);
                    stopped++;rate=0;flags|=RED;
                }else{positionOnRail=next;stopped=0;}
            }else{positionOnRail=desired;stopped=0;rate=0;}
            if(Math.abs(desired-positionOnRail)>1e-6){
                flags=(flags&~LOADED)|BUFFER|((int)Math.round(positionOnRail*4096)<<8);
            }
            if((flags&LOADED)!=0){
                time=lidTime++;
            }else lidTime=0;
        }else positionOnRail=desired;
        frame=f;
        var pos=location(f,wagon,positionOnRail);
        if((entityData.get(FLAGS)&(TURN|RETURN|LOADED|CAR))!=(flags&(TURN|RETURN|LOADED|CAR))||
            Math.abs(age(0)-time)>3&&(bits&(TURN|RETURN|LOADED))!=0)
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
        if(user instanceof ServerPlayer p){
            if(panel()>=0)Sounding.listen(p,this);else Winch.touch(p,this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
