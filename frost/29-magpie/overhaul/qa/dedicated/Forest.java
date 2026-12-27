package fw.theatre;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;
import static fw.theatre.Pilot.*;
import static fw.theatre.SnowPlay.at;

/** Trace dry ground around the building using the server's actual collision boxes.
 * From the south-east, follow the computed track to the ticket office on foot.
 * No removal of foliage, scaffold, terrain edit, command, waypoint teleport or flight.
 */
final class Forest {
    private static final int R=99;
    private static final BlockPos entry=at(0,69,-21);
    private static final int[][] sectors={{96,78},{96,0},{96,-90},{0,-96},{-93,-93},{-96,0},{-93,94},{0,96}};
    private static final Map<BlockPos,BlockPos> parent=new HashMap<>();
    private static final List<BlockPos> track=new ArrayList<>();
    private static int cursor,time;
    private static BlockPos dry(int x,int z){
        // Snow on top of a canopy can be higher than the ground. Walk below tree
        // limbs, but never start from a canopy, log, leaf block, snow drift or water.
        // getHeight on Level returns minBuildHeight while a chunk has no ticket.
        // Query the loaded LevelChunk itself even if its warm-up ticket has expired.
        int top=w.getChunk(x>>4,z>>4).getHeight(Heightmap.Types.WORLD_SURFACE,x,z)+1;
        if(x==entry.getX()&&z==entry.getZ())
            log("forest probe x="+x+" z="+z+" top="+top+" level="+w.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)
                +" below="+w.getBlockState(entry.below()));
        for(int y=top;y>=59;--y){
            var pos=new BlockPos(x,y,z);
            var tile=pos.below();
            var state=w.getBlockState(tile);
            if(!state.getFluidState().isEmpty())return null;
            if(state.isAir()||state.is(Blocks.SNOW)||state.is(net.minecraft.tags.BlockTags.LOGS)
                ||state.is(net.minecraft.tags.BlockTags.LEAVES)||state.getCollisionShape(w,tile).isEmpty())continue;
            boolean usable=y<=96&&!SnowPlay.inside(pos)&&state.isFaceSturdy(w,tile,Direction.UP)&&clear(pos,1.835);
            if(x==entry.getX()&&z==entry.getZ())
                log("forest entry top="+top+" y="+y+" floor="+state+" feet="+w.getBlockState(pos)+" usable="+usable);
            return usable?pos:null;
        }
        return null;
    }
    private static boolean clear(BlockPos pos,double h){
        var a=new AABB(pos.getX()+.194,pos.getY()+.003,pos.getZ()+.194,
                       pos.getX()+.806,pos.getY()+h,pos.getZ()+.806);
        return !w.getBlockCollisions(null,a).iterator().hasNext()&&!w.containsAnyLiquid(a);
    }
    private static void trace(){
        int x0=SnowPlay.BASE.getX(),z0=SnowPlay.BASE.getZ();
        BlockPos[][] places=new BlockPos[R*2+1][R*2+1];
        for(int i=-R;i<=R;i++)for(int j=-R;j<=R;j++)
            places[i+R][j+R]=dry(x0+i,z0+j);
        tcheck(entry.equals(places[R][R+21]),"entry "+places[R][R+21]);
        var q=new ArrayDeque<BlockPos>();parent.put(entry,null);q.add(entry);
        while(!q.isEmpty()){
            var cur=q.removeFirst();
            for(var side:Direction.Plane.HORIZONTAL){
                var adj=cur.relative(side);
                int i=adj.getX()-x0,j=adj.getZ()-z0;
                if(Math.abs(i)>R||Math.abs(j)>R)continue;
                var n=places[i+R][j+R];
                if(n==null||parent.containsKey(n))continue;
                int rise=n.getY()-cur.getY();
                if(Math.abs(rise)>1)continue;
                if(rise!=0&&(!clear(rise>0?cur:n,3.2)||!clear(rise>0?n:cur,2.2)))continue;
                q.add(n);parent.put(n,cur);
            }
        }
        log("forest connected="+parent.size()+" dry cells, radius="+R);
        for(int k=0;k<sectors.length;k++){
            int x=x0+sectors[k][0],z=z0+sectors[k][1];
            var stop=parent.keySet().stream().min(Comparator.comparingInt(
                a->(a.getX()-x)*(a.getX()-x)+(a.getZ()-z)*(a.getZ()-z))).orElseThrow();
            int delta=Math.max(Math.abs(stop.getX()-x),Math.abs(stop.getZ()-z));
            int length=0;
            for(var v=stop;v!=null;v=parent.get(v)){
                if(k==0)track.add(v);
                length++;
            }
            log("forest sector="+k+" from="+stop.toShortString()+" steps="+(length-1)+" deviation="+delta);
            tcheck(delta<=16,"cannot reach sector "+k);
        }
        for(var mark:route){track.add(mark.pos());if(mark.id().equals("box"))break;}
        parent.clear();
        tcheck(track.getLast().equals(SnowPlay.BASE),"wrong goal");
    }
    private static void tcheck(boolean value,String what){
        if(!value)throw new IllegalStateException(what);
    }
    static void step()throws Exception{
        if(t==1){log("START forest");return;}
        final int minX=(SnowPlay.BASE.getX()-R)>>4,minZ=(SnowPlay.BASE.getZ()-R)>>4;
        final int nx=((SnowPlay.BASE.getX()+R)>>4)-minX+1,nz=((SnowPlay.BASE.getZ()+R)>>4)-minZ+1;
        if(t-2<nx*nz){
            int k=t-2;
            w.getChunk(minX+k/nz,minZ+k%nz);return;
        }
        if(p==null){
            trace();
            p=spawn(0,track.getFirst());
            log("forest depart "+track.getFirst().toShortString()+" "+p.gameMode.getGameModeForPlayer());
            time=t;return;
        }
        if(p.invulnerableTime>0)--p.invulnerableTime;
        p.doTick();w.getChunkSource().move(p);
        if(!p.isAlive()){death++;exit(false,"forest fell "+cursor);return;}
        var pos=track.get(cursor);
        if(approach(Vec3.atBottomCenterOf(pos),.16,false)){
            time=t;
            if(++cursor==track.size()){
                stop();
                exit(SnowPlay.BASE.closerToCenterThan(p.position(),1.)&&!p.isInWater()&&p.getHealth()>0,
                    "forest sectors=8 walked="+(cursor-1)+" final="+p.position());
                return;
            }
        }
        tcheck(!p.isInWater()&&t-time<105,"stopped "+pos+" "+p.position());
    }
    private Forest(){}
}
