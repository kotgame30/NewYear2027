package fw.trials;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Per-location adapters only own authored moving cells, cast marks and caches. */
public interface Site {
    Dungeon dungeon();
    boolean loaded(ServerLevel w);
    boolean inside(BlockPos pos);
    void chunks(ServerLevel w,Set<ChunkPos> work);
    void importPrevious(ServerLevel w);
    void restore(ServerLevel w,int next);
    String hint(ServerLevel w);
    default void include(Set<ChunkPos> work,BlockPos pos,int margin){
        for(int x=(pos.getX()-margin)>>4;x<=(pos.getX()+margin)>>4;x++)
            for(int z=(pos.getZ()-margin)>>4;z<=(pos.getZ()+margin)>>4;z++)work.add(new ChunkPos(x,z));
    }
}
