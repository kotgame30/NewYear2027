package trace;

import com.mojang.logging.LogUtils;
import java.io.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

/** The W11 west stair ends at the edge of its stamped stone shell. Join
 * that stair to the D1 side of the return tunnel, before the D8 latch.
 * The final two-block step is a one-way drop. No checkpoint is awarded. */
final class Egress {
    static final String VERSION="dl_works_exit_1";
    static final String MODEL="dl_exit_ready";
    private record Cell(BlockPos pos,BlockState next){}
    private static final Set<String> PREIMAGE=Set.of("air","cobbled_deepslate","deepslate",
        "deepslate_bricks","spruce_log","spruce_leaves","snow_block","snow");
    static boolean stair(BlockPos p){
        int x=p.getX(),y=p.getY(),z=p.getZ();
        return x>=4044&&x<=4077&&y>=64&&y<=75&&z>=-86&&z<=-82;
    }
    static boolean install(ServerLevel world,Trace.Progress state){
        if(state.flags.containsKey(VERSION))return true;
        Map<String,BlockState> names=new HashMap<>();
        Set<BlockPos> visited=new HashSet<>();
        List<Cell> work=new ArrayList<>();
        // Complete the survey before placing even the first block. Existing
        // containers, edited walls or an unexpected map leave the stair alone.
        try(var stream=Egress.class.getResourceAsStream("/evacuation.map")){
            if(stream==null)throw new IOException("missing E3 drawing");
            var lines=new BufferedReader(new InputStreamReader(stream,java.nio.charset.StandardCharsets.US_ASCII));
            String line;
            while((line=lines.readLine())!=null){
                String[] parts=line.split(" ");
                if(parts.length!=5||!PREIMAGE.contains(parts[3]))throw new IOException("invalid source");
                int x=Integer.parseInt(parts[0]),y=Integer.parseInt(parts[1]),z=Integer.parseInt(parts[2]);
                var pos=new BlockPos(x,y,z);
                if(x<4045||x>4052||z< -135||z> -82||y<65||y>80||!visited.add(pos)||!Trace.inside(pos))
                    throw new IOException("outside E3 drawing "+pos);
                var from=names.computeIfAbsent(parts[3],k->Fjord.parse("minecraft:"+k));
                var to=names.computeIfAbsent(parts[4],k->Fjord.parse("minecraft:"+k));
                var old=world.getBlockState(pos);
                if(old.hasBlockEntity()||to.hasBlockEntity()||!old.getFluidState().isEmpty())
                    throw new IOException("protected block "+pos);
                if(old==to)continue;
                if(!old.is(from.getBlock()))throw new IOException("unexpected "+old+" at "+pos);
                work.add(new Cell(pos,to));
            }
            if(visited.size()!=1817)throw new IOException("incomplete E3 drawing");
        }catch(IOException|RuntimeException ex){
            LogUtils.getLogger().warn("E3 stair retained. Using emergency return to D1",ex);
            return false;
        }
        for(var cell:work)world.setBlock(cell.pos,cell.next,
            Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS);
        state.flags.put(VERSION,1);
        state.setDirty();
        LogUtils.getLogger().info("Distant Light E3 west stair connected to D1. {} changed",work.size());
        return true;
    }
}
