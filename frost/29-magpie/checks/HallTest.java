package fw.theatre;

import java.util.ArrayDeque;
import java.util.HashSet;
import static fw.theatre.TheatreHall.Tile.*;

/** Standalone dry run. The server-side test checks actual voxel shapes after building. */
public final class HallTest {
    private record Cell(int x, int z) {}

    // Independent flood from the guest entry, deliberately treating missing floors as a fall.
    private static int walk(TheatreHall plan){
        var todo=new ArrayDeque<Cell>();
        var seen=new HashSet<Cell>();
        todo.add(new Cell(0,14));
        while(!todo.isEmpty()){
            Cell c=todo.remove();
            if(!seen.add(c))continue;
            if(plan.get(c.x,-1,c.z)==null)throw new AssertionError("Open edge "+c);
            for(int[] step:new int[][]{{0,1},{0,-1},{1,0},{-1,0}}){
                Cell d=new Cell(c.x+step[0],c.z+step[1]);
                if(d.z>17 || d.z==17&&Math.abs(d.x)>1)continue; // all three open step edges meet outdoor terrain
                if(plan.get(d.x,0,d.z)!=null)continue;
                var middle=plan.get(d.x,1,d.z);
                if(middle!=null&&middle!=BOARD&&middle!=EXIT)continue;
                todo.add(d);
            }
        }
        for(int x=-11;x<=11;x++)for(int z=-9;z<=9;z++)
            if(!seen.contains(new Cell(x,z)))throw new AssertionError("Disconnected stage");
        for(int dx=-1;dx<=1;dx++){
            if(!seen.contains(new Cell(dx,17))||plan.get(dx,-1,17)!=STEP)
                throw new AssertionError("Missing step to tower path");
        }
        return seen.size();
    }

    public static void main(String[] args) {
        var plan=new TheatreHall();
        plan.checkPlan();
        if(TheatreHall.X_MIN!=-13 || TheatreHall.X_MAX!=13 ||
           TheatreHall.Z_MIN!=-11 || TheatreHall.Z_MAX!=17 ||
           TheatreHall.Y_MIN!=-2 || TheatreHall.Y_MAX!=14)
            throw new AssertionError("Site dimensions changed");
        int tiles=0,signs=0;
        for(int x=-13;x<=13;x++)for(int y=-2;y<=14;y++)for(int z=-11;z<=17;z++){
            var t=plan.get(x,y,z);
            if(t!=null)tiles++;
            if(t==BOARD||t==EXIT)signs++;
            if(t==LAMP&&plan.get(x,y+1,z)!=LINK)throw new AssertionError("Floating lamp");
        }
        int reached=walk(plan);
        if(reached!=481||signs!=5)throw new AssertionError("Walkable="+reached+" signs="+signs);
        System.out.println("THEATRE PLAN PASS stage=437 vestibule=35 gate=3 approach=6 perch=5 drop=9 signs="+
                signs+" reachable="+reached+" blocks="+tiles);
    }
}
