package privateatlas;

import java.util.*;
import net.minecraft.core.BlockPos;
import static privateatlas.Survey.*;

/**
 * A measured height band is a storage unit, not a floor. Keep ramps, landings
 * and open courts on one drawing until two distinct passages share a column.
 * All edits resolve back to the original page and its exact surveyed band.
 */
final class PlanView {
    private final Map<Integer,Integer> levels=new HashMap<>();
    private final Map<BlockPos,BlockPos> sources=new HashMap<>();
    private final Map<Integer,Integer> high=new HashMap<>();
    final Survey drawing;
    final List<Integer> floors;

    PlanView(Survey raw){
        drawing=new Survey(raw.id,raw.title);
        var bands=new TreeMap<Integer,List<BlockPos>>();
        for(var p:raw.cells.keySet())bands.computeIfAbsent(p.getY(),k->new ArrayList<>()).add(p);
        var pages=new ArrayList<Integer>();
        int level=0;
        for(var band:bands.entrySet()){
            int height=band.getKey();
            if(pages.isEmpty()||overlap(raw,band.getValue(),level)){
                level=height;
                pages.add(level);
            }
            levels.put(height,level);
            high.put(level,height);
            for(var p:band.getValue()){
                var cell=project(p);
                int ink=raw.cells.get(p);
                var old=sources.get(cell);
                if(old!=null){
                    // At the lip of a flight the upper survey may see an apparent drop
                    // where the lower one has since measured a walkable landing.
                    if(raw.notes.containsKey(old)||!raw.notes.containsKey(p)&&(ink&DROP)!=0)continue;
                    if((ink&STEP)!=0&&(drawing.cells.get(cell)&STEP)!=0)
                        ink=STEP|(ink&drawing.cells.get(cell)&15);
                }
                sources.put(cell,p);
                drawing.cells.put(cell,ink);
                drawing.feature(cell,Byte.toUnsignedInt(raw.features.getOrDefault(p,(byte)0)));
                if(raw.rises.containsKey(p))drawing.rises.put(cell,raw.rises.get(p));
            }
        }
        floors=List.copyOf(pages);
        raw.notes.forEach((p,n)->drawing.notes.put(project(p),n));
        for(var link:raw.links){
            var a=project(link.from());
            var b=project(link.to());
            if(a.getY()!=b.getY())drawing.links.add(new Link(a,b));
        }
    }

    private boolean overlap(Survey raw,List<BlockPos> band,int level){
        for(var p:band){
            var q=sources.get(new BlockPos(p.getX(),level,p.getZ()));
            if(q==null)continue;
            if(raw.notes.containsKey(q)&&raw.notes.containsKey(p))return true;
            int lower=raw.cells.get(q),upper=raw.cells.get(p);
            if(((lower|upper)&DROP)!=0)continue;
            // Minecraft can sample both the lower half of a stair and the air
            // above the very same tread. Never merge two ordinary floors.
            if(raw.rises.containsKey(p)&&raw.rises.containsKey(q)){
                if(Math.abs(raw.height(p)-raw.height(q))<2)continue;
            }else if(p.getY()==q.getY()+1&&(lower&upper&STEP)!=0)continue;
            return true;
        }
        return false;
    }

    int level(int band){return levels.getOrDefault(band,band);}
    int footLevel(BlockPos foot){return level(Survey.floor(foot.getY()));}
    BlockPos project(BlockPos p){
        int y=level(p.getY());
        return p.getY()==y?p:new BlockPos(p.getX(),y,p.getZ());
    }
    BlockPos source(BlockPos cell){return sources.getOrDefault(cell,cell);}
    int shade(BlockPos cell){
        int y=cell.getY(),span=high.getOrDefault(y,y)-y;
        return span==0?255:188+67*(source(cell).getY()-y)/span;
    }
}
