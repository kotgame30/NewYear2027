package lynx.qa;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.Blocks;

/** Independent shape query of the running game. No teleportation or changes
 * to the level. Every step sweeps a 60 x 180 cm box, at ground level or with
 * standing jump clearance, and must land on an actual solid collision. */
final class Cliff {
    final FjordTest r;
    final Map<BlockPos,Boolean> floor=new HashMap<>();
    static final BlockPos ENTRY=new BlockPos(3856,124,-64);
    static final List<BlockPos> targets=List.of(new BlockPos(3948,144,-192),new BlockPos(3915,144,-164),
            new BlockPos(3984,144,-142),new BlockPos(3998,144,-192));
    final boolean exit;
    Cliff(FjordTest test){r=test;exit=r.mode.equals("escape");}
    AABB body(BlockPos p){
        return new AABB(p.getX()+.2,p.getY()+.00001,p.getZ()+.2,p.getX()+.8,p.getY()+1.8,p.getZ()+.8);
    }
    boolean clear(AABB box){return !r.w.getBlockCollisions(null,box).iterator().hasNext();}
    boolean canLand(BlockPos p){
        if(exit){
            if(p.getX()<3985||p.getX()>4077||p.getZ()<-173||p.getZ()>-63||p.getY()<44||p.getY()>90)return false;
        }else if(p.getX()<3820||p.getX()>4018||p.getZ()<-216||p.getZ()>-19||p.getY()<100||p.getY()>169)return false;
        return floor.computeIfAbsent(p,q->{
            var below=r.w.getBlockState(q.below());
            if(below.isAir()||below.is(Blocks.LIGHT)||!below.getFluidState().isEmpty())return false;
            var a=body(q);
            return clear(a)&&!clear(a.move(0,-.061,0));
        });
    }
    boolean canStep(BlockPos a,BlockPos b){
        var va=body(a);var vb=body(b);
        int delta=b.getY()-a.getY();
        if(delta==0)return clear(va.minmax(vb));
        if(delta==1)return clear(va.expandTowards(0,1.25,0))&&clear(va.move(0,1.25,0).minmax(vb.move(0,.25,0)));
        return clear(va.minmax(vb.move(0,-delta,0)))&&clear(vb.expandTowards(0,-delta,0));
    }
    boolean search(int maxDrop){return search(ENTRY,targets,maxDrop);}
    boolean search(BlockPos origin,List<BlockPos> destinations,int maxDrop){
        ArrayDeque<BlockPos> queue=new ArrayDeque<>();queue.add(origin);
        Map<BlockPos,BlockPos> parent=new HashMap<>();parent.put(origin,null);
        while(!queue.isEmpty()){
            BlockPos p=queue.remove();
            if(destinations.contains(p)){
                var route=new ArrayList<BlockPos>();
                for(BlockPos k=p;k!=null;k=parent.get(k))route.add(k);
                Collections.reverse(route);
                r.say("CLIFF open maxDrop="+maxDrop+" cells="+route.size()+" end="+p.toShortString());
                for(int i=0;i<route.size();i++){
                    var k=route.get(i);
                    if(i%18==0||i>route.size()-21)r.say("STEP "+i+" "+k.toShortString());
                }
                return true;
            }
            for(Direction d:Direction.Plane.HORIZONTAL){
                var n=p.relative(d);
                for(int dy=1;dy>=-maxDrop;dy--){
                    var b=n.above(dy);
                    if(parent.containsKey(b)||!canLand(b)||!canStep(p,b))continue;
                    parent.put(b,p);queue.add(b);
                }
            }
        }
        r.say("CLIFF closed maxDrop="+maxDrop+" space="+parent.size());return false;
    }
    void test()throws Exception{
        if(exit){
            for(int z=-173;z<=-49;z+=16)for(int x=3985;x<=4092;x+=16)r.w.getChunk(x>>4,z>>4);
            var west=new BlockPos(4076,72,-84);
            var first=new BlockPos(4012,71,-164);
            r.check(canLand(west)&&canLand(first),"west exit and D1 are real surfaces");
            boolean old=!r.flags().containsKey("dl_works_3");
            boolean connected=search(west,List.of(first),2);
            r.check(connected!=old,old?"W11 west stair has no foot return":"E3 joins D1 without courtyard or D8");
            r.check(!search(first,List.of(west),4),"D1 cannot climb in through E3");
            r.done();return;
        }
        for(int z=-216;z<=-3;z+=16)for(int x=3820;x<=4034;x+=16)r.w.getChunk(x>>4,z>>4);
        r.check(!r.flags().containsKey("signal"),"A5 dark");
        r.check(canLand(ENTRY)&&targets.stream().allMatch(this::canLand),"real start and target surfaces");
        boolean breach=search(1);
        if(!breach)breach=search(4);
        if(Boolean.getBoolean("lynx.cliff.assert"))r.check(!breach,"no walking route with drops up to 4");
        // Longer falls are diagnostic. Party exercises the A5 server guard.
        if(!breach)search(10);
        r.done();
    }
}
