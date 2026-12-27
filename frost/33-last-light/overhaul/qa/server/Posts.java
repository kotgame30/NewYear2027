package bench;

import java.io.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import fw.ll.Actor;
import static java.nio.charset.StandardCharsets.UTF_8;

/** A synchronized arrival of three test players at the visible border of a loaded area.
 *  Force the previously peripheral chunks in the second part and check stable live identities. */
final class Posts {
    final Map<UUID,BlockPos> want=new LinkedHashMap<>();
    final Map<UUID,Integer> seen=new LinkedHashMap<>();
    void survey(GlassBench b) throws IOException {
        try(var in=new BufferedReader(new InputStreamReader(Actor.class.getResourceAsStream("/assets/fwnocturne/posts.txt"),UTF_8))){
            int n=0;
            for(String line:in.lines().toList()){
                int[] a=Arrays.stream(line.split(" ")).mapToInt(Integer::parseInt).toArray();
                var at=new BlockPos(a[2],a[3],a[4]);
                var v=Vec3.atBottomCenterOf(at);
                var id=UUID.nameUUIDFromBytes(("fwnocturne-"+n++).getBytes(UTF_8));
                if(b.players.stream().anyMatch(p->v.distanceToSqr(p.position())<=48*48))want.put(id,at);
            }
            b.check(n==168&&want.size()==49,"49 distinct posts within reach of three players");
        }
        // Terrain may already be available while the entity section is not tracking yet.
        for(var p:want.values())b.w.getChunk(p.getX()>>4,p.getZ()>>4);
    }
    void tick(GlassBench b)throws Exception{
        if(want.isEmpty()&&b.w.getGameTime()%10!=9)return;
        b.move(2257.5,146,-2837.5);
        boolean arrival=want.isEmpty();
        if(arrival)survey(b);
        if(arrival||b.tick%10==5){
            int resident=0,ticking=0,live=0,known=0;
            var ids=new HashSet<Integer>();
            for(var e:want.entrySet()){
                var p=e.getValue();
                if(b.w.hasChunkAt(p))resident++;
                if(b.w.areEntitiesLoaded(ChunkPos.asLong(p)))known++;
                if(b.w.isNaturalSpawningAllowed(p))ticking++;
                var a=b.w.getEntity(e.getKey());
                if(a==null)continue;
                if(!(a instanceof Actor)||!a.isAlive()||!ids.add(a.getId()))throw new AssertionError("Wrong actor "+p);
                live++;
                if(b.tick>=85&&seen.computeIfAbsent(e.getKey(),k->a.getId())!=a.getId())
                    throw new AssertionError("Live actor replaced "+p);
            }
            System.out.printf(Locale.ROOT,"BENCH POSTS at=%d resident=%d ready=%d ticking=%d live=%d stable=%d%n",
                b.tick,resident,known,ticking,live,seen.size());
            if(b.tick==55)b.load(2257,-2837,3);
            if(b.tick==125){
                b.check(known==want.size()&&ticking==known,"all nursery sections ticking");
                b.check(seen.size()==want.size()&&live==seen.size(),"49 original live IDs kept across admission of outer chunks");
                b.end();
            }
        }
    }
}
