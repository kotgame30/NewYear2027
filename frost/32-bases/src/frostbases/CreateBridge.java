package frostbases;

import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

/** No runtime linkage to Create on a standalone installation. Inspect target cells before disassembly. */
public final class CreateBridge {
    private CreateBridge() {}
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
                if (RaidPolicy.held(entity.level(), dest) || RaidPolicy.machine(entity.level(), dest)) return true;
            }
            return false;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unsupported Create disassembly API", e);
        }
    }
}
