package fw.theatre;

import java.nio.file.Path;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.world.entity.Entity;
import static fw.theatre.Pilot.*;
import static fw.theatre.SnowPlay.at;

/** Let the unmodified wall clock pass W11's saved deadline in an occupied theatre.
 * Two real server Player entries, then one, then none. No writes to the clock or books. */
final class Cooldown {
    private static long deadline;
    private static int expired,cleared;
    private static Bot guest;

    static void start()throws Exception{
        var state=NbtIo.readCompressed(Path.of("Frost1211","data","frost_expeditions.dat"),NbtAccounter.create(1<<24))
            .getCompound("data").getCompound("theatre");
        deadline=state.getLong("at");
        long diff=deadline-System.currentTimeMillis();
        if(state.getInt("round")!=1||diff<4800||diff>1_240_000||!SnowPlay.done("victory"))
            throw new IllegalStateException("Start within the final twenty minutes, remaining ms "+diff);
        var booth=at(0,68,0);
        w.getChunk(booth);
        p=spawn(0,booth);
        log("START natural hold deadline="+deadline+" remaining_ms="+diff);
    }
    private static void waitInside(Bot player){
        player.doTick();
        w.getChunkSource().move(player);
        if(!player.isAlive()||!w.players().contains(player)||!SnowPlay.inside(player.blockPosition()))
            throw new IllegalStateException("Occupant left "+player.position());
    }
    private static void leave(Bot player){
        w.removePlayerImmediately(player,Entity.RemovalReason.DISCARDED);
        if(w.players().contains(player))throw new IllegalStateException("Still registered");
    }
    static void step()throws Exception{
        int round=fw.trials.Returns.round(w,fw.trials.Dungeon.THEATRE);
        if(cleared!=0){
            if(w.players().stream().anyMatch(a->SnowPlay.inside(a.blockPosition())))
                throw new IllegalStateException("Still occupied");
            if(round==2){
                if(SnowPlay.done("victory")||SnowPlay.done("jump")||SnowPlay.done("lights")||
                        SnowPlay.done("rest")||SnowPlay.done("guard")||SnowPlay.done("masks"))
                    throw new IllegalStateException("Unreset show");
                log("verified empty hall reopened once after ticks="+(t-cleared));
                exit(true,"natural hold round=2");
            }else if(round!=1||t-cleared>2200)throw new IllegalStateException("Not reopened "+round);
            return;
        }
        if(round!=1||!SnowPlay.done("victory")||!SnowPlay.done("rest"))
            throw new IllegalStateException("Reset while occupied");
        if(t>26800)throw new IllegalStateException("Hard stop");
        long delta=System.currentTimeMillis()-deadline;
        if(t==2||t%1200==0)log("waiting on actual clock t="+t+" delta="+delta);
        if(guest==null&&delta> -5200){
            var stop=at(65,-18,38);
            w.getChunk(stop);
            guest=spawn(1,stop);
            log("verified two occupants, ticket office and checkpoint");
        }
        if(p!=null)waitInside(p);
        if(guest!=null)waitInside(guest);
        if(delta<0)return;
        if(expired==0){
            expired=t;
            log("verified crossed actual clock t="+expired+" delta_ms="+delta);
        }
        if(t-expired==330){
            if(w.players().size()!=2)throw new IllegalStateException("Two occupants required");
            leave(p);p=null;
            log("verified no reset with two occupants for 330 ticks");
        }else if(t-expired==660){
            if(p!=null||w.players().size()!=1)throw new IllegalStateException("One occupant required");
            leave(guest);guest=null;
            log("verified no reset with one occupant for another 330 ticks");
            cleared=t;
        }
    }
}
