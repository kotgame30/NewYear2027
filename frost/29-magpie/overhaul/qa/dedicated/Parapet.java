package fw.theatre;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.*;
import static fw.theatre.Pilot.*;
import static fw.theatre.SnowPlay.at;

/** Collision trials in a single disposable tick. Probe each rail with the actual
 * Survival bounding box at three heights and five positions along the joint.
 * The test starts from a rest pose, independently for each sampled approach. */
final class Parapet {
    record Edge(String room, BlockPos from, int dx, int dz){}
    private static Vec3 offset(Edge e,double lateral,double height){
        return Vec3.atBottomCenterOf(e.from).add(-lateral*e.dz,height,lateral*e.dx);
    }
    private static boolean blocked(Vec3 v){
        AABB body=p.getBoundingBox().move(v.subtract(p.position()));
        return w.getBlockCollisions(p,body).iterator().hasNext();
    }
    private static int test(List<Edge> trials,String key){
        int attempts=0,misses=0,obstructed=0,trapped=0;
        // At an inside L, walking north can legally continue along the eastern
        // side of the perpendicular rail. A player has left the boardwalk only
        // if the body passed BOTH half-planes. Then push from both directions
        // as a separate test of the diagonal joint.
        int along=0,diagonal=0;
        Map<BlockPos,List<Edge>> fence=new LinkedHashMap<>();
        for(Edge e:trials)fence.computeIfAbsent(e.from.offset(e.dx,0,e.dz),q->new ArrayList<>()).add(e);
        for(Edge e:trials){
            var rail=e.from.offset(e.dx,0,e.dz);
            var joint=fence.get(rail);
            for(double shift:new double[]{-.46,-.23,0,.23,.46}){
                for(double y:new double[]{.001,.611,1.253}){
                    var start=offset(e,shift,y);
                    if(blocked(start)){obstructed++;continue;}
                    // Calling vanilla Entity.move includes the step-up behavior on
                    // the walking probe. Also check the full swept segment away
                    // from the player, in case the box caught on an inner corner.
                    p.setPos(start);p.setDeltaMovement(Vec3.ZERO);
                    boolean wall=false;
                    for(int i=1;i<=8;i++)wall|=blocked(start.add(e.dx*i*.213,0,e.dz*i*.213));
                    for(int i=0;i<6;i++){
                        p.setOnGround(y<.1);
                        p.move(MoverType.SELF,new Vec3(e.dx*.291,0,e.dz*.291));
                    }
                    double travel=(p.getX()-start.x)*e.dx+(p.getZ()-start.z)*e.dz;
                    attempts++;
                    boolean spill=!wall||travel>.998;
                    if(spill&&joint.size()==2){
                        Edge perpendicular=joint.get(0)==e?joint.get(1):joint.get(0);
                        var v=p.position().subtract(Vec3.atBottomCenterOf(rail));
                        double other=v.x*perpendicular.dx+v.z*perpendicular.dz;
                        if(other<-.415&&blocked(p.position().add(0,-y-.117,0))){
                            along++;
                            for(int i=0;i<6;i++)p.move(MoverType.SELF,new Vec3(perpendicular.dx*.291,0,perpendicular.dz*.291));
                            v=p.position().subtract(Vec3.atBottomCenterOf(rail));
                            spill=v.x*perpendicular.dx+v.z*perpendicular.dz>-.299;
                        }
                    }
                    if(spill){
                        if(misses<16)log("rail leak "+e+" lateral="+shift+" y="+y+" travel="+travel+" wall="+wall+" material="+w.getBlockState(rail));
                        misses++;
                    }
                    if(blocked(p.position()))trapped++;
                }
            }
        }
        for(var entry:fence.entrySet())if(entry.getValue().size()==2){
            var a=entry.getValue().get(0);var b=entry.getValue().get(1);
            if(a.dx*b.dx+a.dz*b.dz!=0)throw new IllegalStateException("Nonorthogonal corner");
            Vec3 center=Vec3.atBottomCenterOf(entry.getKey());
            for(double shift:new double[]{-.407,0,.407})for(double y:new double[]{.001,.611,1.253}){
                Vec3 dest=center.add(0,y,0);
                Vec3 start=dest.add(-a.dx*(1-shift)-b.dx*(1+shift),0,-a.dz*(1-shift)-b.dz*(1+shift));
                if(blocked(start)){obstructed++;continue;}
                p.setPos(start);p.setDeltaMovement(Vec3.ZERO);
                for(int i=0;i<10;i++){
                    p.setOnGround(y<.1);
                    p.move(MoverType.SELF,new Vec3((a.dx+b.dx)*.203,0,(a.dz+b.dz)*.203));
                }
                Vec3 v=p.position().subtract(dest);
                diagonal++;
                if(v.x*a.dx+v.z*a.dz>-.299 && v.x*b.dx+v.z*b.dz>-.299){
                    if(misses<16)log("rail leak diagonal "+entry.getKey().toShortString()+" axes="+(a.dx+b.dx)+","+(a.dz+b.dz)+" start="+shift+" y="+y+
                         " offset="+v+" material="+w.getBlockState(entry.getKey()));
                    misses++;
                }
                if(blocked(p.position()))trapped++;
            }
        }
        log("face "+key+" edges="+trials.size()+" rails="+fence.size()+" tested="+attempts+
            " alongBend="+along+" diagonals="+diagonal+" obstructed="+obstructed+" leaks="+misses+" trapped="+trapped);
        return misses+trapped;
    }
    static void step()throws Exception{
        if(t!=45)return;
        List<Edge> high=new ArrayList<>(),low=new ArrayList<>(),gallery=new ArrayList<>();
        for(String row:Files.readAllLines(Path.of("edges.txt"))){
            var fields=row.split(" ");
            boolean top=fields[0].equals("gallery"),regie=fields[0].equals("regie");
            int[] n=Arrays.stream(fields).skip(1).mapToInt(Integer::parseInt).toArray();
            if(Math.abs(n[3])+Math.abs(n[4])!=1||n[0]<24||n[0]>114||n[2]<(regie?-37:5)||n[2]>31)
                throw new IllegalStateException("normal "+row);
            var e=new Edge(fields[0],at(n[0],n[1],n[2]),n[3],-n[4]);
            (top?high:regie?gallery:low).add(e);
            w.getChunk(e.from);
            w.getChunk(e.from.offset(e.dx*2,0,e.dz*2));
        }
        if(high.size()!=160||low.size()!=86||gallery.size()!=160)throw new IllegalStateException("Deck perimeter");
        Vec3 origin=p.position();
        int n=test(high,"upper")+test(low,"lower")+test(gallery,"regie");
        // The same harness must also compile against the unchanged W11 jar,
        // which has no bridge. This test is specific to the relocated theatre.
        var fly=Class.forName("fw.theatre.FlyRail");
        var sync=fly.getDeclaredMethod("sync",net.minecraft.server.level.ServerLevel.class,int.class,boolean.class);
        int start=(int)fly.getDeclaredMethod("initial",int.class).invoke(null,1);
        try{
            sync.invoke(null,w,fly.getDeclaredField("CENTRE").getInt(null),false);
            n+=test(low,"lower-open");
        }finally{
            sync.invoke(null,w,start,false);
            p.setPos(origin);p.fallDistance=0;p.setDeltaMovement(Vec3.ZERO);
        }
        exit(n==0,"treads contacts="+n);
    }
}
