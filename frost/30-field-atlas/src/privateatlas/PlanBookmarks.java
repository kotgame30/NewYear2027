package privateatlas;

import java.util.*;

/** Reading positions for one authorised book in one dimension. No cells or routes
 * are copied here. Turning a page must never start a survey or select another book. */
final class PlanBookmarks {
    record View(int level,double x,double z,double scale){
        void apply(Chart chart){
            chart.level=level;chart.center(x,z);chart.scale=scale;
        }
    }
    private final Map<UUID,Map<Integer,View>> views=new HashMap<>();
    private final Map<UUID,Integer> levels=new HashMap<>();
    private UUID recent;

    void remember(Survey plan,Chart chart){
        if(plan==null||plan.cells.isEmpty())return;
        var floors=views.computeIfAbsent(plan.id,key->new HashMap<>());
        var old=floors.get(chart.level);
        if(old==null||old.x!=chart.cx||old.z!=chart.cz||old.scale!=chart.scale)
            floors.put(chart.level,new View(chart.level,chart.cx,chart.cz,chart.scale));
        levels.put(plan.id,chart.level);recent=plan.id;
    }
    View view(Survey plan,Integer level){
        if(plan==null)return null;
        var floors=views.get(plan.id);
        return floors==null?null:floors.get(level!=null?level:levels.get(plan.id));
    }
    Survey recent(Survey live,LinkedHashMap<UUID,Survey> saved){
        // Resolve only against the pages that can be read now. A deleted page,
        // a different draft or a print preview must never revive a cached plan.
        if(recent!=null&&saved.containsKey(recent))return saved.get(recent);
        if(live!=null&&!live.cells.isEmpty())return live;
        return saved.isEmpty()?null:saved.lastEntry().getValue();
    }
    void forget(UUID id){
        views.remove(id);levels.remove(id);
        if(id.equals(recent))recent=null;
    }
}
