package privateatlas;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import static privateatlas.Folio.*;
import static privateatlas.Transfers.check;

/** A seller's cut list. Apply once to an independent sheet, never store it on the impression. */
final class Redactions {
    static final int MAX=12;
    record Cut(int x,int z,int endX,int endZ){
        Cut{require(position(x,z)&&position(endX,endZ)&&x<=endX&&z<=endZ);}
        boolean covers(int a,int b){return a>=x&&b>=z&&a<=endX&&b<=endZ;}
    }
    final ArrayList<Cut> cuts=new ArrayList<>();
    private boolean hidden(int x,int z){
        for(var cut:cuts)if(cut.covers(x,z))return true;
        return false;
    }
    private boolean hidden(BlockPos p){return hidden(p.getX(),p.getZ());}
    void write(CompoundTag t){
        if(cuts.isEmpty())return;
        int[] a=new int[cuts.size()*4];int i=0;
        for(var cut:cuts){a[i++]=cut.x;a[i++]=cut.z;a[i++]=cut.endX;a[i++]=cut.endZ;}
        t.putIntArray("omit",a);
    }
    static void apply(Page out,CompoundTag t){
        if(!t.contains("omit"))return;
        int[] a=t.getIntArray("omit");require(a.length>=4&&a.length<=4*MAX&&a.length%4==0);
        var mask=new Redactions();
        for(int i=0;i<a.length;i+=4)mask.cuts.add(new Cut(a[i],a[i+1],a[i+2],a[i+3]));
        mask.hide(out);
    }
    private void hide(Page page){
        for(var path:page.routes.values()){
            if(path.exact())for(var step:path.course().steps)
                check(!hidden(step.pos()),"Путь выдаёт скрытое место. Сократи его или убери с листа");
            else for(var stop:path.points())
                check(!hidden(stop.x(),stop.z()),"Ориентир внутри скрытого места. Измени путь");
        }
        for(var plan:page.plans.values()){
            plan.cells.keySet().removeIf(this::hidden);
            plan.rises.keySet().removeIf(this::hidden);plan.features.keySet().removeIf(this::hidden);
            plan.notes.keySet().removeIf(this::hidden);
            plan.links.removeIf(link->hidden(link.from())||hidden(link.to()));
            if(plan.entrance!=null&&hidden(plan.entrance))plan.entrance=null;
            // A door is encoded on the visible floor beside it. Remove that mark too.
            plan.features.replaceAll((p,trim)->(byte)(trim&
                ~(hidden(p.north())?1:0)&~(hidden(p.east())?2:0)&~(hidden(p.south())?4:0)&~(hidden(p.west())?8:0)));
            plan.features.values().removeIf(v->v==0);
        }
        page.plans.values().removeIf(p->p.cells.isEmpty());
        page.pins.values().removeIf(pin->hidden(pin.x(),pin.z()));
        page.pins.replaceAll((k,pin)->!pin.plan().equals(NONE)&&!page.plans.containsKey(pin.plan())?
            pin.identity(k,NONE):pin);
        page.streets.hide(this::hidden);
    }
}
