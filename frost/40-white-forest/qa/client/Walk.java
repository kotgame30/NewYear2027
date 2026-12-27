package fw.forestproof;
import static fw.forestproof.ForestProof.*;
import static fw.forestproof.Probe.*;
import java.util.*;
import java.nio.file.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;

class Walk {
    record Mark(String id,Vec3 v){}
    static ArrayList<Mark> trail=new ArrayList<>();
    static int idx=0,bad=0,passed=0,blocked=0,notResting=0,slice=0,edges=0;
    static ArmorStand dummy;
    static Vec3 watch=null;
    static final Set<String> seen=new HashSet<>();
    static List<String> all=new ArrayList<>();
    static void report(String s){all.add(s);log(s);}
    static void start()throws Exception{
        for(String row:Files.readAllLines(Path.of("steps.txt"))){
            var v=row.split(" ");
            trail.add(new Mark(v[0],new Vec3(Double.parseDouble(v[1]),Double.parseDouble(v[2]),Double.parseDouble(v[3]))));
        }
        p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        // Only in the isolated walkability copy. The independent circuits run must
        // open the same four passages with actual clicks and encounters.
        for(String k:List.of("cascade","secret","pupilgate","vigil")){
            for(var pt:keys.get(k).motion()){
                var q=l.getBlockState(pt);
                if(!q.hasProperty(BEAT))throw new IllegalStateException(k+" "+pt+" "+q);
                l.setBlock(pt,q.setValue(BEAT,15),2|16);
            }
        }
        dummy=new ArmorStand(l,0,180,0){
            @Override public EntityDimensions getDefaultDimensions(Pose p){return EntityDimensions.fixed(.6f,1.8f);}
        };
        dummy.refreshDimensions();
        dummy.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(.6);
        report("WALK "+trail.size()+" positions. Probe "+dummy.getBbWidth()+"x"+dummy.getBbHeight()+" step "+dummy.maxUpStep());
    }
    static boolean solid(AABB box){return l.getBlockCollisions(dummy,box).iterator().hasNext();}
    static AABB player(Vec3 v){
        return new AABB(v.x-.29999,v.y+.00014,v.z-.29999,v.x+.29999,v.y+1.79997,v.z+.29999);
    }
    static boolean cross(Vec3 v,Vec3 t,boolean backwards){
        dummy.setPos(v.x,v.y+.00000001,v.z);dummy.setOnGround(true);dummy.setDeltaMovement(Vec3.ZERO);
        Vec3 step=t.subtract(v).multiply(1./6,0,1./6);
        for(int j=0;j<6;j++)dummy.move(MoverType.SELF,step.add(0,-.0784,0));
        dummy.move(MoverType.SELF,new Vec3(0,-.63,0));
        // A whole descending vanilla stair leaves 0.0564 blocks of fall after six substeps.
        // Settle under gravity before comparing the real foot height to the planned tread.
        dummy.move(MoverType.SELF,new Vec3(0,-.12,0));
        Vec3 got=dummy.position();
        if(got.distanceTo(t)>.003){
            if(bad<125)report("MOTION "+trail.get(idx).id+" "+(backwards?"back ":"out ")+v+" -> "+t+" at "+got);
            bad++;return false;
        }
        return true;
    }
    static void mobtest(){
        for(Entity e:l.getAllEntities())if(e.getTags().contains("whiteforest")){
            String tag=e.getTags().stream().filter(k->!k.equals("whiteforest")).findFirst().orElse("");
            if(!e.isAlive()||e.tickCount<3||tag.isBlank()||!seen.add(tag))continue;
            boolean coll=solid(e.getBoundingBox().deflate(.0015));
            if(coll){report("PINNED "+tag+" "+e.position());blocked++;}
        }
    }
    static void tick()throws Exception{
        if(trail.isEmpty())start();
        if(slice>0){slice--;return;}
        if(idx>=trail.size()){
            report("TOTAL "+edges+" paths, "+passed+" spans both ways; rests failed "+notResting+", moves failed "+bad+", mobs "+seen.size()+" colliding "+blocked);
            Files.write(Path.of("walk.txt"),all);
            exit("walk");return;
        }
        mobtest();
        for(int j=0;j<16&&idx<trail.size();j++){
            Mark m=trail.get(idx);
            Vec3 v=m.v;
            if(watch==null||watch.distanceToSqr(v)>39*39){
                watch=v;fly(v.add(0,2,0),v.add(1,2,2));slice=23;return;
            }
            if(idx==0||!trail.get(idx-1).id.equals(m.id)){report("EDGE "+m.id);edges++;}
            boolean through=solid(player(v)),stand=solid(player(v).move(0,-.008,0));
            if(through||!stand){
                if(notResting<100)report("FOOT "+m.id+" "+v+" coll="+through+" resting="+stand);
                notResting++;
            }
            if(idx+1<trail.size()&&m.id.equals(trail.get(idx+1).id)){
                Vec3 nxt=trail.get(idx+1).v;
                cross(v,nxt,false);cross(nxt,v,true);passed++;
            }
            idx++;
        }
    }
}
