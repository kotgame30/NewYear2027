package fw.trials;

import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;

/** Warm the few required chunks incrementally. No writes or generation change
 * until every chunk is ready AND the level is still empty on the same tick. */
final class RestoreJob {
    private static final TicketType<ChunkPos> TICKET=TicketType.create(
        "fw_expedition",Comparator.comparingLong(ChunkPos::toLong),280);
    private final Set<ChunkPos> held=new LinkedHashSet<>();
    private final Deque<ChunkPos> waiting=new ArrayDeque<>();
    private int age;
    boolean preparing(){return !held.isEmpty();}
    void cancel(ServerLevel level){
        for(var c:held)level.getChunkSource().removeRegionTicket(TICKET,c,0,c);
        waiting.clear();held.clear();age=0;
    }
    boolean ready(ServerLevel level,Site site){
        if(age==0){
            Set<ChunkPos> set=new LinkedHashSet<>();
            site.chunks(level,set);
            waiting.addAll(set);
        }
        if(++age>=240){
            cancel(level);
            return false;
        }
        if(!waiting.isEmpty()){
            var c=waiting.removeFirst();
            level.getChunkSource().addRegionTicket(TICKET,c,0,c);
            held.add(c);
            return false;
        }
        for(var c:held)if(level.getChunkSource().getChunkNow(c.x,c.z)==null)return false;
        return true;
    }
}
