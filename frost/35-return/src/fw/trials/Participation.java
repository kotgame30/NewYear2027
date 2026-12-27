package fw.trials;

import java.util.*;
import java.util.function.Predicate;

/** One instance per actual boss fight, so damage cannot be banked across wipes.
 * Credit real HP and resolved mechanics. Ties go to the earlier contributor. */
public final class Participation {
    static final int GRACE=400;
    private final Map<UUID,Share> shares=new LinkedHashMap<>();
    private static final class Share {
        double damage;
        int assists;
        long seen;
        double score(){return damage+Math.min(3,assists)*8;}
    }
    public void hit(UUID id,float damage,long tick){
        if(id==null||!Float.isFinite(damage)||damage<=0)return;
        Share s=shares.computeIfAbsent(id,k->new Share());
        s.damage+=damage;
        s.seen=tick;
    }
    public void assist(UUID id,long tick){
        if(id==null)return;
        Share s=shares.computeIfAbsent(id,k->new Share());
        s.assists++;
        s.seen=tick;
    }
    public void present(UUID id,long tick){
        Share s=shares.get(id);
        if(s!=null)s.seen=tick;
    }
    // A disconnected or fallen contributor gets a brief grace period. A living
    // player who leaves the arena voluntarily must re-enter by the normal door.
    List<UUID> rank(UUID finisher,long now,Predicate<UUID> present,Predicate<UUID> lost){
        var result=new ArrayList<UUID>();
        for(var e:shares.entrySet()){
            UUID id=e.getKey();
            Share s=e.getValue();
            if(s.damage<3&&s.assists==0&&!id.equals(finisher))continue;
            if(present.test(id)||(now>=s.seen&&now-s.seen<=GRACE&&lost.test(id)))result.add(id);
        }
        if(!result.contains(finisher)&&present.test(finisher))result.add(finisher);
        result.sort(Comparator.comparingDouble((UUID id)->shares.containsKey(id)?shares.get(id).score():0).reversed());
        return result;
    }
}
