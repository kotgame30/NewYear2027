package groundwork;

import java.util.Arrays;

/** Shortest four-connected path in already charted floor only. No diagonals, unknown cells or floor jumps. */
final class AtlasDungeonRoute {
    static int[] nearest(int[] survey,int origin,int targetU,int targetV){
        if(origin<0 || origin>=AtlasSurvey.FLOOR_PIXELS*(2*AtlasFolio.RADIUS+1)
                || Math.abs((long)targetU)>AtlasFolio.RADIUS || Math.abs((long)targetV)>AtlasFolio.RADIUS)
            return new int[0];
        int w=AtlasSurvey.WIDTH;
        int offset=origin-origin%AtlasSurvey.FLOOR_PIXELS;
        boolean[] open=new boolean[AtlasSurvey.FLOOR_PIXELS];
        int total=0;
        for(int p:survey){
            if(p>=offset && p-offset<open.length && !open[p-offset]){
                open[p-offset]=true;total++;
            }
        }
        int start=origin-offset;
        if(!open[start])return new int[0];
        int[] previous=new int[open.length],queue=new int[total];
        Arrays.fill(previous,-1);
        previous[start]=start;queue[0]=start;
        int head=0,tail=1,best=-1;
        while(head<tail){
            int p=queue[head++],x=p%w,z=p/w;
            if(x/AtlasFolio.TILE-AtlasFolio.RADIUS==targetU && z/AtlasFolio.TILE-AtlasFolio.RADIUS==targetV){
                best=p;break;
            }
            if(x>0)tail=visit(p-1,p,open,previous,queue,tail);
            if(x+1<w)tail=visit(p+1,p,open,previous,queue,tail);
            if(z>0)tail=visit(p-w,p,open,previous,queue,tail);
            if(z+1<w)tail=visit(p+w,p,open,previous,queue,tail);
        }
        if(best<0)return new int[0];
        int count=1;
        for(int at=best;at!=start;at=previous[at])count++;
        var result=new int[count];
        for(int i=count-1,at=best;i>=0;i--,at=previous[at])result[i]=offset+at;
        return result;
    }
    private static int visit(int p,int from,boolean[] open,int[] previous,int[] queue,int tail){
        if(open[p] && previous[p]==-1){
            previous[p]=from;queue[tail++]=p;
        }
        return tail;
    }
    private AtlasDungeonRoute(){}
}
