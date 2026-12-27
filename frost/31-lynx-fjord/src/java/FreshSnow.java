package trace;

import fw.trials.*;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** The Fjord terrain and all refit markers survive a shift. */
public final class FreshSnow implements Site {
    public Dungeon dungeon(){return Dungeon.LYNX;}
    public boolean loaded(ServerLevel w){return Trace.live!=null;}
    public boolean inside(BlockPos pos){return Trace.inside(pos);}
    public void importPrevious(ServerLevel w){fw.lynx.Watch.importPrevious(w);}
    public void chunks(ServerLevel w,Set<ChunkPos> work){
        Trace.live.plan(this,work);
        include(work,Headworks.HUB,3);
        include(work,new BlockPos(4136,83,-194),5);
        include(work,new BlockPos(3926,124,-157),3);
        include(work,new BlockPos(3929,135,-140),3);
    }
    public void restore(ServerLevel w,int next){
        fw.lynxlab.LynxLab.shift(w,next);
        Trace.live.rearm(w,next);
        fw.lynx.Watch.restart();
    }
    public String hint(ServerLevel w){return Trace.live==null?"Застава":Trace.live.hint();}
}
