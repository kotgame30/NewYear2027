package fw.trials;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Canonical clear counts and the live dungeon bounds. Never pays a world-first instead of a participant. */
public final class SeasonWins {
    private SeasonWins(){}
    private static final Dungeon[] ORDER={Dungeon.LYNX,Dungeon.THEATRE,Dungeon.GLASS};
    public static int victories(ServerLevel level,UUID id){
        var db=RunLedger.of(level);int mask=0;
        for(int i=0;i<ORDER.length;i++){
            var me=db.entries.get(ORDER[i]).pages.get(id);
            if(me!=null&&me.clears>0)mask|=(me.clears>=2?17:1)<<i;
        }
        return mask;
    }
    /** Pure authored geometry works on a local map as well as a server with the reset controller. */
    private static final class Boundaries {
        static final Site[] FALLBACK={new trace.FreshSnow(),new fw.theatre.Encore(),new fw.ll.Rekindle()};
    }
    public static boolean inside(ServerLevel level,BlockPos pos,int site){
        if(level.dimension()!=net.minecraft.world.level.Level.OVERWORLD||site<0||site>=ORDER.length)return false;
        var area=Returns.active(level)?Returns.current().sites.get(ORDER[site]):Boundaries.FALLBACK[site];
        return area!=null&&area.inside(pos);
    }
    public static boolean inside(ServerLevel level,BlockPos pos){
        for(int i=0;i<ORDER.length;i++)if(inside(level,pos,i))return true;
        return false;
    }
}
