
package groundwork;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

public final class BathSeat extends Entity{
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"luckygroundwork");
    public static final DeferredHolder<EntityType<?>,EntityType<BathSeat>> TYPE=TYPES.register("bath_seat",()->
        EntityType.Builder.<BathSeat>of(BathSeat::new,MobCategory.MISC).sized(.12f,.10f)
            .noSave().clientTrackingRange(6).updateInterval(10).build("luckygroundwork:bath_seat"));
    public static void register(IEventBus bus){TYPES.register(bus);}
    public BathSeat(EntityType<? extends BathSeat> type,Level level){
        super(type,level);setNoGravity(true);setInvisible(true);setInvulnerable(true);setSilent(true);noPhysics=true;
    }
    @Override public void tick(){
        super.tick();
        if(!level().isClientSide()&&(!level().getBlockState(BlockPos.containing(getX(),getY(),getZ())).is(Blocks.SPRUCE_SLAB)
            ||(tickCount>2&&!isVehicle())))discard();
    }
    @Override protected boolean canAddPassenger(Entity rider){return getPassengers().isEmpty();}
    @Override protected void positionRider(Entity rider,Entity.MoveFunction mover){
        if(hasPassenger(rider))mover.accept(rider,getX(),getY(),getZ());
    }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity rider){
        return new Vec3(getX(),65.05,getZ()-1.8);
    }
    @Override public boolean isPickable(){return false;}
    @Override public boolean isPushable(){return false;}
    @Override protected void defineSynchedData(SynchedEntityData.Builder data){}
    @Override protected void readAdditionalSaveData(CompoundTag tag){}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
}
