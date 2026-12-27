package fw.theatre;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.Blocks.*;
import static fw.theatre.SnowPlay.at;

/** Optional lighting gallery on a blind branch from act IV. The two switches have
 * no inventory, completion bit, loot interaction or effect on the combat lights.
 * A switch held when a chunk unloads returns to dark on its next loaded tick. */
final class Booth {
    static final BlockPos AMBER=at(60,13,-30),ICE=at(66,13,-30);
    private static final BlockPos[] LEVERS={AMBER,ICE};
    private static final int TIME=240;
    private static int active,dirty=3;
    private static long end;
    private Booth(){}
    private record Fit(int x,int y,int d,String from,String to,boolean tread){}
    private static final class Balcony {
        static final int[][] heights=new int[37][44];
        static final List<Fit> cells=read();
        private static List<Fit> read(){
            List<Fit> rows=new ArrayList<>();
            Set<BlockPos> occupied=new HashSet<>();
            int boards=0;
            try(var src=Booth.class.getResourceAsStream("/assets/frosttheatre/decor/booth.tsv.gz");
                var f=new BufferedReader(new InputStreamReader(new GZIPInputStream(Objects.requireNonNull(src)),StandardCharsets.US_ASCII))){
                for(String s;(s=f.readLine())!=null;){
                    var row=s.split("\t");
                    var a=new Fit(Integer.parseInt(row[0]),Integer.parseInt(row[1]),Integer.parseInt(row[2]),row[3],row[4],row[5].equals("board"));
                    if(!occupied.add(at(a.x,a.y,a.d)))throw new IOException("Overlapping seat");
                    rows.add(a);
                    if(!a.tread)continue;
                    if(heights[a.x-34][a.d+38]!=0)throw new IOException("Duplicate landing");
                    heights[a.x-34][a.d+38]=a.y+1;
                    boards++;
                }
                if(boards!=244)throw new IOException("Lost gallery treads "+boards);
                // The centre of a .6-wide player pressed against a thin fence
                // can cross the edge of its board by a few centimetres.
                for(var b:rows)if(b.tread){
                    for(int i=Math.max(34,b.x-1);i<=Math.min(70,b.x+1);i++)
                        for(int k=Math.max(-38,b.d-1);k<=Math.min(5,b.d+1);k++)
                            if(heights[i-34][k+38]==0)heights[i-34][k+38]=b.y+1;
                }
                return List.copyOf(rows);
            }catch(IOException ex){throw new UncheckedIOException(ex);}
        }
    }
    static void plan(ServerLevel level,Map<BlockPos,BlockState> work){
        var registry=level.registryAccess().lookupOrThrow(Registries.BLOCK);
        Map<String,BlockState> states=new HashMap<>();
        int count=0;
        try{
            for(var a:Balcony.cells){
                BlockPos pos=at(a.x,a.y,a.d);
                if(!SnowWild.authored(pos))throw new IOException("Gallery outside theatre "+pos);
                for(String name:List.of(a.from,a.to))if(!states.containsKey(name)){
                    var block=net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(registry,name,false).blockState();
                    if(block.hasBlockEntity()||!block.getFluidState().isEmpty())throw new IOException("Interactive booth material");
                    states.put(name,block);
                }
                var present=work.containsKey(pos)?work.get(pos):level.getBlockState(pos);
                var target=states.get(a.to);
                if(present==target)continue;
                if(present!=states.get(a.from))throw new IOException("Changed gallery site "+pos+" "+present);
                work.put(pos,target);count++;
            }
        }catch(IOException|com.mojang.brigadier.exceptions.CommandSyntaxException ex){
            throw new IllegalStateException("Cannot fit the lighting gallery",ex);
        }
        Theatre.LOG.info("SNOW BOOTH tread=244 changes={} checks={}",count,Balcony.cells.size());
    }
    static boolean over(int x,int y,int d){
        if(x<34||x>70||d< -38||d>5)return false;
        int h=Balcony.heights[x-34][d+38];
        return h!=0&&y>=h-1&&y<=h+3;
    }
    static boolean input(BlockPos pos){return AMBER.equals(pos)||ICE.equals(pos);}
    static void reset(){active=0;dirty=3;end=0;}
    static void call(ServerLevel w,ServerPlayer p,BlockPos pos){
        if(!input(pos)||p.isCreative()||!SnowPlay.done("masks")||!w.getBlockState(pos).is(LEVER))return;
        int mode=pos.equals(AMBER)?1:2;
        active=active==mode?0:mode;
        end=w.getGameTime()+TIME;dirty=3;
        sync(w);
        Foley.LATCH.at(w,pos,.65f,mode==1?.84f:1.13f);
        (active==0?Foley.SHUTTER:Foley.IRIS).at(w,pos.above(3),.75f,mode==1?.84f:1.14f);
        Theatre.LOG.info("SNOW BOOTH cue={}",active);
    }
    static void tick(ServerLevel w){
        if(active!=0&&(w.getGameTime()>=end||!w.hasChunkAt(LEVERS[active-1]))){
            var lamp=LEVERS[active-1];
            active=0;dirty=3;
            Foley.SHUTTER.at(w,lamp.above(3),.58f,.95f);
        }
        if(dirty!=0)sync(w);
    }
    private static void sync(ServerLevel w){
        for(int i=0;i<LEVERS.length;i++){
            int bit=1<<i;
            var pos=LEVERS[i];
            if((dirty&bit)==0||!w.hasChunkAt(pos))continue;
            var state=w.getBlockState(pos);
            if(state.is(LEVER)){
                var desired=state.setValue(LeverBlock.POWERED,active==i+1);
                if(state!=desired)w.setBlock(pos,desired,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS);
            }
            dirty &= ~bit;
        }
    }
}
