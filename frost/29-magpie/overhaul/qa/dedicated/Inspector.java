package fw.theatre;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import static fw.theatre.Pilot.*;
import static fw.theatre.SnowPlay.at;

/** Reachability at real walkable cell centres. Relies on actual, live VoxelShapes, not snow.tsv's
 * path. Only the entrance, room centres and gate ids are taken from the fixture.
 * Reset the disposable game after this test. Never include these classes in the play build. */
final class Inspector {
    private static final String[] gates={"jump","lights","masks","guard","victory"};
    private static final String[] beyond={"fly","wardin","drop3","rest","out"};
    private static final Map<BlockPos,Boolean> floor=new HashMap<>();
    private static final Map<BlockPos,BlockPos> parent=new HashMap<>();
    private static final Map<String,BlockPos> rooms=new LinkedHashMap<>();
    private static boolean clear(BlockPos p){
        double x=p.getX()+.5,z=p.getZ()+.5,y=p.getY();
        var box=new AABB(x-.296,y+.012,z-.296,x+.296,y+1.79,z+.296);
        return !w.getBlockCollisions(null,box).iterator().hasNext();
    }
    private static boolean supported(BlockPos p){
        var b=p.below();
        var shape=w.getBlockState(b).getCollisionShape(w,b);
        if(shape.isEmpty()||shape.max(Direction.Axis.Y)>1.01)return false;
        return clear(p);
    }
    private static boolean contains(BlockPos p){return Boolean.TRUE.equals(floor.computeIfAbsent(p,Inspector::supported));}
    private static String local(BlockPos p){return (p.getX()-SnowPlay.BASE.getX())+","+p.getY()+","+(SnowPlay.BASE.getZ()-p.getZ());}
    private static void trace(BlockPos p){
        var path=new ArrayList<String>();
        while(p!=null){path.add(local(p));p=parent.get(p);}
        log("backtrace "+String.join(" ",path));
    }
    private static void explore(){
        var root=at(0,68,0);
        floor.clear();parent.clear();parent.put(root,null);
        var q=new ArrayDeque<BlockPos>();q.add(root);
        while(!q.isEmpty()){
            BlockPos s=q.remove();
            for(var side:Direction.Plane.HORIZONTAL){
                var adj=s.relative(side);
                for(int rise=1;rise>=-3;rise--){
                    var n=adj.above(rise);
                    if(n.getZ()>SnowPlay.BASE.getZ()+4&&n.getY()>59)continue;
                    if(!SnowPlay.inside(n))continue;
                    if(!contains(n))continue;
                    if(rise>0&&!clear(s.above()))continue;
                    if(rise<0&&!clear(adj))continue;
                    if(!parent.containsKey(n)){
                        parent.put(n,s);q.add(n);
                        if(parent.size()>38000){trace(n);throw new IllegalStateException("Rift leak");}
                    }
                    break;
                }
            }
        }
    }
    private static void containers()throws Exception{
        p=spawn(0,at(0,68,0));
        int count=0;
        try(var in=new java.io.BufferedReader(new java.io.InputStreamReader(
              SnowPlay.class.getResourceAsStream("/snow.tsv"),java.nio.charset.StandardCharsets.UTF_8))){
            for(String row;(row=in.readLine())!=null;){
                if(!row.startsWith("loot\t"))continue;
                String[] r=row.split("\t");
                var pin=at(Integer.parseInt(r[1]),Integer.parseInt(r[2]),Integer.parseInt(r[3]));
                var anchor=(SnowDecor.Prop)w.getBlockEntity(pin);
                if(anchor==null||anchor.cache==null)throw new IllegalStateException("Missing cache "+pin);
                var choices=parent.keySet().stream().filter(q->q.distSqr(pin)<24&&q.distSqr(pin)>=2)
                    .sorted(Comparator.comparingDouble(q->Math.abs(q.distSqr(pin)-6))).toList();
                boolean seen=false;
                walk:
                for(var test:choices){
                    var v=net.minecraft.world.phys.Vec3.atBottomCenterOf(test);
                    p.teleportTo(v.x,v.y,v.z);
                    if(!anchor.cache.stillValid(p))continue;
                    for(double height:new double[]{.53,.28,.8,1.08}){
                        var point=net.minecraft.world.phys.Vec3.atBottomCenterOf(pin).add(0,height,0);
                        var eye=p.getEyePosition();
                        var pick=w.clip(new net.minecraft.world.level.ClipContext(eye,point.add(point.subtract(eye).normalize().scale(.4)),
                            net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
                        if(pick.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK||!p.canInteractWithBlock(pick.getBlockPos(),0))continue;
                        if(!SnowDecor.origin(w,pick.getBlockPos()).equals(pin))continue;
                        var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),net.minecraft.world.InteractionHand.MAIN_HAND,pick);
                        if(result!=net.minecraft.world.InteractionResult.CONSUME)continue;
                        if(!(p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu menu)||menu.getContainer()!=anchor.cache)continue;
                        seen=true;count++;p.closeContainer();
                        log("inventory "+r[4]+" anchor="+local(pin)+" stand="+local(test)+" slots="+anchor.cache.getContainerSize());
                        break walk;
                    }
                }
                if(!seen)throw new IllegalStateException("Unreachable "+r[4]+" "+pin+" alternatives="+choices.size());
            }
        }
        if(count!=30)throw new IllegalStateException("Wrong inventory count");
        log("all "+count+" physical inventory menus opened and closed");
    }
    static void gates()throws Exception{
        for(var m:route)if(!m.id().equals("walk"))rooms.put(m.id(),m.pos());
        if(rooms.size()!=69)throw new IllegalStateException("Room count");
        for(int i=0;i<=gates.length;i++){
            explore();
            var reached=rooms.entrySet().stream().filter(e->parent.containsKey(e.getValue())).map(Map.Entry::getKey).toList();
            var absent=new ArrayList<>(rooms.keySet());absent.removeAll(reached);
            log("gates="+i+" cells="+parent.size()+" centres="+reached.size()+" last="+reached.getLast()+" missing="+absent.stream().limit(7).toList());
            for(int j=0;j<gates.length;j++){
                if(reached.contains(beyond[j])!=(i>j)){
                    trace(rooms.get(beyond[j]));
                    throw new IllegalStateException("Frontier violated "+beyond[j]+" gates="+i);
                }
            }
            if(i<gates.length)SnowPlay.complete(gates[i]);
            else if(!absent.isEmpty())throw new IllegalStateException("No approach "+absent);
        }
        if(run.startsWith("sealsfull"))containers();
        exit(true,"barriers");
    }
}
