package groundwork;
import net.minecraft.core.BlockPos;
final class Waystation {
    static boolean ready(net.minecraft.server.level.ServerLevel level,BlockPos at){
        return level.hasChunkAt(at) && level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(at))
            && level.isPositionEntityTicking(at);
    }
    static boolean contains(BlockPos p){
        return Math.abs(p.getX()-MerchantDock.ANCHOR.getX())<=5 &&
            Math.abs(p.getZ()-MerchantDock.ANCHOR.getZ())<=6 && p.getY()>=63 && p.getY()<=75;
    }
}
