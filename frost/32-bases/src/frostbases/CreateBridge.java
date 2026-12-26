package frostbases;

import java.lang.reflect.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

/** No runtime linkage to Create on a standalone installation. Inspect target cells before disassembly. */
public final class CreateBridge {
    private CreateBridge() {}
    /** Loaded only on Create's own actuator. No assembly scan and no direct link
     * from the dedicated server to a class from an optional mod. */
    private static final ClassValue<Field> CARGO=new ClassValue<>(){
        protected Field computeValue(Class<?> type){
            try {return type.getField("movedContraption");}
            catch(ReflectiveOperationException ex){throw new IllegalStateException("Create 6.0.10 actuator field unavailable",ex);}
        }
    };
    // Only the stationary family has a fixed controller. A passing train
    // must keep its seats, actors and steering even above someone's roof.
    private static final ClassValue<Boolean> STATIONARY=new ClassValue<>(){
        protected Boolean computeValue(Class<?> type){
            for(Class<?> c=type;c!=null;c=c.getSuperclass())
                if(c.getName().equals("com.simibubi.create.content.contraptions.ControlledContraptionEntity"))return true;
            return false;
        }
    };
    public static boolean anchored(Entity e){return STATIONARY.get(e.getClass());}
    public interface Drive {
        boolean frostbases$engaged();
    }
    public static boolean locked(BlockEntity be){
        if(!(be instanceof Drive drive) || !drive.frostbases$engaged())return false;
        try {return protectedCargo((Entity)CARGO.get(be.getClass()).get(be));}
        catch(IllegalAccessException ex){return true;}
    }
    public static boolean locked(net.minecraft.world.level.Level level,BlockPos pos){
        return level instanceof ServerLevel w && ShelterService.forLevel(w)!=null && w.getServer().isSameThread()
            && w.hasChunkAt(pos) && w.getBlockState(pos).hasBlockEntity() && locked(w.getBlockEntity(pos));
    }
    public interface Carriage {
        void frostbases$rest();
    }
    public static boolean protectedCargo(Entity e){
        if(e==null || !(e.level() instanceof ServerLevel w))return false;
        var service=ShelterService.forLevel(w);
        return service!=null && (!w.getServer().isSameThread() ||
            service.store.intersectsFrozen(e.getBoundingBox().deflate(.00001),service));
    }
    public static boolean hold(BlockEntity controller,Vec3 stroke){
        if(!(controller.getLevel() instanceof ServerLevel w))return false;
        var service=ShelterService.forLevel(w);
        if(service==null)return false;
        boolean home=RaidPolicy.frozen(w,controller.getBlockPos());
        Entity cargo;
        try {cargo=(Entity)CARGO.get(controller.getClass()).get(controller);}
        catch(IllegalAccessException ex){return true;}
        if(cargo==null || !cargo.isAlive())return home;
        if(!home && !service.store.intersectsFrozen(cargo.getBoundingBox().expandTowards(stroke).deflate(.00001),service))
            return false;
        ((Carriage)cargo).frostbases$rest();
        return true;
    }
    public static boolean obstructed(Entity entity) {
        if (!entity.isAlive() || ShelterService.forLevel(entity.level()) == null) return false;
        try {
            Object structure = entity.getClass().getMethod("getContraption").invoke(entity);
            if (structure == null) return false;
            Class<?> parent = Class.forName("com.simibubi.create.content.contraptions.AbstractContraptionEntity");
            Method transform = parent.getDeclaredMethod("makeStructureTransform");
            transform.setAccessible(true);
            Object mapping = transform.invoke(entity);
            Method apply = mapping.getClass().getMethod("apply", BlockPos.class);
            Map<?, ?> blocks = (Map<?, ?>) structure.getClass().getMethod("getBlocks").invoke(structure);
            for (Object key : blocks.keySet()) {
                BlockPos dest = (BlockPos) apply.invoke(mapping, key);
                if (RaidPolicy.closedInventory(entity.level(),dest) || RaidPolicy.machine(entity.level(), dest)) return true;
            }
            return false;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unsupported Create disassembly API", e);
        }
    }
}
