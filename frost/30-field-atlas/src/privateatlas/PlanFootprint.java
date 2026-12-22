package privateatlas;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import static privateatlas.Stationery.*;
import static privateatlas.Survey.DROP;

/** A small ink impression of measured ground on the world map. Use only the
 * plans of the page being read. Drafts have no place on a proof or a sheet. */
final class PlanFootprint {
    record Run(int z,int left,int right){}
    Iterable<Run> strips(){return rows;}
    private final List<Run> rows=new ArrayList<>();
    private final int north,south,west,east;

    PlanFootprint(Survey plan){
        var lines=new TreeMap<Integer,SortedSet<Integer>>();
        for(var e:plan.cells.entrySet()){
            if((e.getValue()&DROP)!=0)continue;
            var p=e.getKey();
            lines.computeIfAbsent(p.getZ(),k->new TreeSet<>()).add(p.getX());
        }
        int min=Integer.MAX_VALUE,max=Integer.MIN_VALUE;
        for(var row:lines.entrySet()){
            int start=row.getValue().first(),last=start;
            min=Math.min(min,start);
            for(int x:row.getValue()){
                if(x>last+1){
                    rows.add(new Run(row.getKey(),start,last+1));
                    start=x;
                }
                last=x;
            }
            rows.add(new Run(row.getKey(),start,last+1));
            max=Math.max(max,last+1);
        }
        west=min;east=max;
        north=lines.isEmpty()?0:lines.firstKey();
        south=lines.isEmpty()?0:lines.lastKey()+1;
    }
    private boolean inFrame(Chart c){
        return !rows.isEmpty()&&east>=c.blockX(c.x)&&west<=c.blockX(c.x+c.w)
            &&south>=c.blockZ(c.y)&&north<=c.blockZ(c.y+c.h);
    }
    // Opening the surface from a plan should include the whole expedition.
    // At the current scale prefer a small pan to losing map detail.
    void include(Chart c){
        if(rows.isEmpty()||c.w<70||c.h<55)return;
        int pad=18;
        if(c.sx(west)>=c.x+pad&&c.sx(east)<=c.x+c.w-pad
            &&c.sy(north)>=c.y+pad&&c.sy(south)<=c.y+c.h-pad)return;
        double previous=c.scale;
        c.fit(west-3,north-3,east+3,south+3);
        c.scale=Math.min(previous,c.scale);
    }
    private boolean compact(Chart c){
        return Math.max(east-west,south-north)*c.scale<15;
    }
    boolean contains(Chart c,double x,double y){
        if(!inFrame(c))return false;
        if(compact(c))return Math.hypot(x-c.sx((west+east)*.5),y-c.sy((north+south)*.5))<=7;
        for(var row:rows){
            int z=c.sy(row.z);
            if(y>=z&&y<Math.max(z+1,c.sy(row.z+1))&&x>=c.sx(row.left)&&x<Math.max(c.sx(row.left)+1,c.sx(row.right)))return true;
        }
        return false;
    }
    private void fill(GuiGraphics g,Chart c,int margin,int colour){
        for(var row:rows){
            int x=c.sx(row.left),z=c.sy(row.z);
            int end=Math.max(x+1,c.sx(row.right)),bottom=Math.max(z+1,c.sy(row.z+1));
            if(end<c.x||x>c.x+c.w||bottom<c.y||z>c.y+c.h)continue;
            g.fill(x-margin,z-margin,end+margin,bottom+margin,colour);
        }
    }
    private void draw(GuiGraphics g,Chart c,boolean active,boolean hot){
        if(!inFrame(c))return;
        if(compact(c)){
            int x=c.sx((west+east)*.5),z=c.sy((north+south)*.5);
            circle(g,x,z,7,hot?GOLD:WHITE);circle(g,x,z,6,DARK);
            icon(g,8,x-4,z-4,active?GOLD:WHITE);
            return;
        }
        fill(g,c,2,hot?GOLD:0xffffe5ac);
        fill(g,c,1,0xff213f48);
        fill(g,c,0,active?0xff3d7576:0xff658180);
    }
    static Survey at(FolioScreen ui,double x,double y){
        if(ui.readOnly()||ui.pane!=FolioScreen.Pane.MAP||ui.tool!=FolioScreen.Tool.READ||!ui.land.contains(x,y))return null;
        var draft=ui.client.live;
        if(draft!=null&&draft.footprint().contains(ui.land,x,y))return draft;
        for(var plan:ui.page().plans.reversed().values())if(plan.footprint().contains(ui.land,x,y))return plan;
        return null;
    }
    static void draw(FolioScreen ui){
        if(ui.readOnly()||ui.pane!=FolioScreen.Pane.MAP||ui.tool!=FolioScreen.Tool.READ)return;
        var c=ui.land;
        var g=ui.g;
        var hot=at(ui,ui.mx,ui.my);
        var draft=ui.client.live;
        for(var plan:ui.page().plans.values())plan.footprint().draw(g,c,false,plan==hot);
        if(draft!=null){
            draft.footprint().draw(g,c,true,draft==hot);
            if(c.scale>=1)for(var p:ui.client.explored){
                int x=c.sx(p.getX()+.5),z=c.sy(p.getZ()+.5);
                if(c.contains(x,z))g.fill(x,z,x+1,z+1,0xffb2e7d4);
            }
            var path=ui.client.steps;
            for(int i=1;i<path.size()&&c.scale>=.5;i++){
                var a=path.get(i-1);
                var b=path.get(i);
                int x=c.sx(a.getX()+.5),y=c.sy(a.getZ()+.5);
                if(!c.contains(x,y))continue;
                line(g,x,y,c.sx(b.getX()+.5),c.sy(b.getZ()+.5),1.7f,Blueprint.PATH);
            }
        }
        if(hot!=null)ui.tip=hot==draft?"Открыть план вылазки":"Открыть план «"+hot.title+"»";
    }
}
