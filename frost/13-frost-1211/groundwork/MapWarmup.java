package groundwork;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Optional console-only pre-generation on an empty server. All work stays on the server thread. */
final class MapWarmup {
    private static final TicketType<ChunkPos> LOAD = TicketType.create("frost_load", java.util.Comparator.comparingLong(ChunkPos::toLong));
    private static final int MAX_PENDING=24, BATCH=8, TIMEOUT=1200;
    private final Integrated mod;
    private final ArrayDeque<ChunkPos> queue=new ArrayDeque<>();
    private final Map<ChunkPos,Integer> pending=new LinkedHashMap<>();
    private String state="idle";
    private int total,done;

    MapWarmup(Integrated mod) { this.mod=mod; }

    void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("frost")
            .then(Commands.literal("warmup").requires(s -> s.source==s.getServer() && s.getEntity()==null)
                .then(Commands.literal("start").executes(c -> start()))
                .then(Commands.literal("status").executes(c -> { report(); return 1; }))
                .then(Commands.literal("cancel").executes(c -> { cancel("cancelled"); return 1; }))));
    }

    private boolean running() { return !queue.isEmpty() || !pending.isEmpty(); }
    private boolean available() {
        return mod.ready() && !mod.arena.active() && mod.server.getPlayerCount()==0;
    }

    private int start() {
        if (!available() || running()) {
            System.out.println("FROST WARMUP refused: need an empty, unpaused survival server and no active warmup");
            return 0;
        }
        var border=mod.server.overworld().getWorldBorder();
        if (border.getSize()!=1700) {
            System.out.println("FROST WARMUP refused: unexpected map size");
            return 0;
        }
        int left=(int)Math.floor(border.getMinX()/16), right=(int)Math.ceil(border.getMaxX()/16)-1;
        int top=(int)Math.floor(border.getMinZ()/16), bottom=(int)Math.ceil(border.getMaxZ()/16)-1;
        // Snake through narrow strips so neighbouring chunks can reuse generation work.
        for (int x=left;x<=right;x+=8)
            for (int z=top;z<=bottom;z++)
                for (int i=x;i<=Math.min(right,x+7);i++)
                    queue.add(new ChunkPos(i,((x-left)/8%2==0)?z:bottom-(z-top)));
        state="running";
        total=queue.size();
        done=0;
        report();
        return 1;
    }

    void tick() {
        if (!running()) return;
        if (!available()) { cancel("interrupted"); return; }
        var source=mod.server.overworld().getChunkSource();
        int now=mod.server.getTickCount();
        var iterator=pending.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry=iterator.next();
            var pos=entry.getKey();
            // Never wait for generation or force simulation of mobs and blocks.
            if (source.getChunkNow(pos.x,pos.z)==null) {
                if (now-entry.getValue()>TIMEOUT) { cancel("timeout"); return; }
                continue;
            }
            source.removeRegionTicket(LOAD,pos,0,pos);
            iterator.remove();
            if (++done%1000==0) report();
        }
        for (int n=0;n<BATCH && pending.size()<MAX_PENDING && !queue.isEmpty();n++) {
            var pos=queue.remove();
            source.addRegionTicket(LOAD,pos,0,pos);
            pending.put(pos,now);
        }
        if (!running()) { state="complete"; report(); }
    }

    void cancel(String reason) {
        if (!running()) return;
        var source=mod.server.overworld().getChunkSource();
        for (var pos:pending.keySet()) source.removeRegionTicket(LOAD,pos,0,pos);
        pending.clear();
        queue.clear();
        state=reason;
        report();
    }

    private void report() {
        System.out.println("FROST WARMUP "+state+" chunks="+done+"/"+total+" pending="+pending.size());
    }
}
