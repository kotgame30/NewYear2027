package groundwork;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

/** Shortest path on surveyed blocks, with an edge only at an explicitly marked passage.
 * A passage is directional: descending a marked drop does not imply it can be climbed.
 * No segment crosses a floor boundary. The next segment is recalculated from the actual
 * location after reopening the physical atlas, rather than assuming a landing coordinate.
 */
final class AtlasFloorRoute {
    record Portal(AtlasFolio.Cell from,AtlasFolio.Cell to,String label) {}
    record Plan(int[] segment,Portal first,int transitions) {}
    private record Edge(int to,Portal portal) {}

    static Plan find(int[] survey,int origin,AtlasFolio.Cell goal,List<Portal> portals){
        if(!goal.valid() || !AtlasSurvey.valid(survey))return null;
        int n=survey.length,start=Arrays.binarySearch(survey,origin);
        if(start<0)return null;
        if(AtlasSurvey.floor(origin)==goal.floor()){
            int[] direct=AtlasDungeonRoute.nearest(survey,origin,goal.u(),goal.v());
            if(direct.length>0)return new Plan(direct,null,0);
        }
        var vertical=new HashMap<Integer,List<Edge>>();
        var reps=new HashMap<AtlasFolio.Cell,Integer>();
        for(var p:portals){
            if(!p.from.valid() || !p.to.valid() || p.from.floor()==p.to.floor())continue;
            int a=reps.computeIfAbsent(p.from,cell->representative(survey,cell));
            int b=reps.computeIfAbsent(p.to,cell->representative(survey,cell));
            if(a>=0 && b>=0)vertical.computeIfAbsent(a,k->new ArrayList<>()).add(new Edge(b,p));
        }
        int[] previous=new int[n],queue=new int[n];
        Portal[] via=new Portal[n];
        Arrays.fill(previous,-1);
        previous[start]=start;
        queue[0]=start;
        int head=0,tail=1,best=-1;
        int w=AtlasSurvey.WIDTH;
        while(head<tail){
            int index=queue[head++],pixel=survey[index];
            if(inTile(pixel,goal)){best=index;break;}
            int x=AtlasSurvey.x(pixel),z=AtlasSurvey.z(pixel);
            if(x>0)tail=visit(Arrays.binarySearch(survey,pixel-1),index,null,previous,via,queue,tail);
            if(x+1<w)tail=visit(Arrays.binarySearch(survey,pixel+1),index,null,previous,via,queue,tail);
            if(z>0)tail=visit(Arrays.binarySearch(survey,pixel-w),index,null,previous,via,queue,tail);
            if(z+1<w)tail=visit(Arrays.binarySearch(survey,pixel+w),index,null,previous,via,queue,tail);
            var exits=vertical.get(index);
            if(exits!=null)for(var edge:exits)
                tail=visit(edge.to,index,edge.portal,previous,via,queue,tail);
        }
        if(best<0)return null;
        int count=1,transitions=0,firstFrom=-1;
        Portal first=null;
        for(int p=best;p!=start;p=previous[p],count++){
            if(via[p]!=null){first=via[p];firstFrom=previous[p];transitions++;}
        }
        int[] path=new int[count];
        int cut=count;
        for(int i=count-1,p=best;i>=0;i--,p=previous[p]){
            path[i]=survey[p];
            if(p==firstFrom)cut=i+1;
        }
        return new Plan(cut==count?path:Arrays.copyOf(path,cut),first,transitions);
    }

    private static int visit(int p,int from,Portal portal,int[] previous,Portal[] via,int[] queue,int tail){
        if(p>=0 && previous[p]==-1){
            previous[p]=from;via[p]=portal;queue[tail++]=p;
        }
        return tail;
    }

    private static boolean inTile(int p,AtlasFolio.Cell c){
        return AtlasSurvey.floor(p)==c.floor()
            && AtlasSurvey.x(p)/AtlasFolio.TILE-AtlasFolio.RADIUS==c.u()
            && AtlasSurvey.z(p)/AtlasFolio.TILE-AtlasFolio.RADIUS==c.v();
    }

    /** Existing notes identify a 6x6 tile, not a particular surveyed block. Use a single,
     * deterministic surveyed block per end to avoid silently joining disconnected areas
     * within a tile. The UI presents this as a marked passage, not a measured ladder shaft.
     */
    private static int representative(int[] survey,AtlasFolio.Cell c){
        int u=(c.u()+AtlasFolio.RADIUS)*AtlasFolio.TILE;
        int v=(c.v()+AtlasFolio.RADIUS)*AtlasFolio.TILE;
        int cx=u*2+AtlasFolio.TILE-1,cz=v*2+AtlasFolio.TILE-1;
        int best=-1,score=Integer.MAX_VALUE;
        for(int i=0;i<survey.length;i++){
            int p=survey[i];
            if(!inTile(p,c))continue;
            int dx=AtlasSurvey.x(p)*2-cx,dz=AtlasSurvey.z(p)*2-cz;
            int d=dx*dx+dz*dz;
            if(d<score){best=i;score=d;}
        }
        return best;
    }
    private AtlasFloorRoute(){}
}
