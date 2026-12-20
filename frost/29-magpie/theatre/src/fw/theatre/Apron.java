package fw.theatre;

import java.util.ArrayDeque;
import static fw.theatre.Duel.*;

/** The two aisle stairs extend pursuit only. The original board and combo timing
 * remain the default on the lower stage. A room never borrows this board. */
final class Apron {
    private Apron(){}
    static boolean main(Target t){return Math.abs(t.x())<=11.25 && Math.abs(t.z())<=9.25;}
    static double x(Target p,double x){return main(p)?clampX(x):Math.clamp(x,-13.1,13.1);}
    static double z(Target p,double z){return main(p)?clampZ(z):Math.clamp(z,-9.2,34.4);}
    // Highest tread below the footprint. The central 3 lanes have a half-step,
    // the two side aisles use full blocks. Both are monotonic within a stair.
    static double floor(double x,double z,double radius){
        double lead=z+radius-15;
        if(lead<=0)return 0;
        if(Math.abs(x)+radius<=1.5)return Math.clamp(Math.floor(lead*2)*.5,0,13);
        return Amphitheatre.deck(z+radius);
    }
    private static final int LOW=-10,HIGH=35,SIDE=14;
    private static final int COLS=2*SIDE+1;
    private static int index(int i,int k){return (k-LOW)*COLS+i+SIDE;}
    /** A bounded routing cache per performance. Idle frames never search.
     * Cells cache only static seat/rail clearance. Each step is rechecked by Duel. */
    static final class Aisles{
        private final byte[] passage=new byte[(HIGH-LOW+1)*COLS];
        Cell around(Board b,double x,double z,double tx,double tz){
            if(Math.abs(x)<=10.5 && Math.abs(tx)<=10.5 && Math.abs(z)<=8.5 && Math.abs(tz)<=8.5)
                return Duel.route(b,x,z,tx,tz);
            ArrayDeque<Cell> queue=new ArrayDeque<>();
            boolean[] seen=new boolean[passage.length];
            int a=(int)Math.round(x),c=(int)Math.round(z);
            for(int i=a-1;i<=a+1;i++)for(int k=c-1;k<=c+1;k++){
                if(Math.abs(i)>13||k< -9||k>34||!ray(b,x,z,i,k))continue;
                seen[index(i,k)]=true;queue.add(new Cell(i,k,null));
            }
            Cell best=null;double close=Math.hypot(tx-x,tz-z);
            while(!queue.isEmpty()){
                Cell here=queue.removeFirst();
                double d=Math.hypot(here.x()-tx,here.z()-tz);
                if(d<close){best=here;close=d;}
                if(close<.75)break;
                for(int axis=0;axis<4;++axis){
                    int i=here.x()+(axis<2?(axis==0?-1:1):0),k=here.z()+(axis>1?(axis==2?-1:1):0);
                    if(Math.abs(i)>13||k< -9||k>34)continue;
                    int id=index(i,k);
                    if(seen[id])continue;
                    seen[id]=true;
                    if(passage[id]==0)passage[id]=(byte)(b.clear(i,k)?1:-1);
                    if(passage[id]>0)queue.add(new Cell(i,k,here));
                }
            }
            // Trace back to a visible waypoint; the creature never warps to that cell.
            if(best==null)return null;
            while(best.prev()!=null&&!ray(b,x,z,best.x(),best.z()))best=best.prev();
            return best;
        }
    }
}
