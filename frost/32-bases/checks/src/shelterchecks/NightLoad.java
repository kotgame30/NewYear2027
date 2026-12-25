package shelterchecks;

import frostbases.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Bounded load sample. Uses real FE networks on a disposable shop copy only.
 * Deliberately excludes setup time from the two steady-state 100-tick rings. */
final class NightLoad {
    private final ServerLevel level;
    private final List<PowerNode> sensors=new ArrayList<>(), supplies=new ArrayList<>();
    private final Set<Long> forced;
    private int installed;
    private final Object grid;
    NightLoad(ServerLevel level) {
        this.level=level;
        forced=new HashSet<>(level.getForcedChunks());
        try {
            var get=Class.forName("frostbases.PowerGrid").getDeclaredMethod("existing",ServerLevel.class);
            get.setAccessible(true);
            grid=Objects.requireNonNull(get.invoke(null,level));
        } catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private int size(String key){
        try {
            var field=grid.getClass().getDeclaredField(key);field.setAccessible(true);
            var collection=field.get(grid);
            return collection instanceof Map<?,?> m?m.size():((Collection<?>)collection).size();
        } catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private PowerNode copy(BlockPos from,BlockPos to){
        if(!level.isPositionEntityTicking(to) || !level.isEmptyBlock(to))
            throw new AssertionError("not a vacant ticking site: "+to);
        var state=level.getBlockState(from);
        var original=(PowerNode)level.getBlockEntity(from);
        var nbt=original.saveWithoutMetadata(level.registryAccess());
        nbt.getCompound("post").remove("serial");
        if(original.type().station())state=state.setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.EAST);
        level.setBlock(to,state,3);
        if(original.type().storage())level.setBlock(to.above(),level.getBlockState(from.above()),3);
        var node=(PowerNode)level.getBlockEntity(to);
        node.loadWithComponents(nbt,level.registryAccess());
        node.setChanged();
        installed++;
        return node;
    }
    void row(int i){
        var start=new BlockPos(90+6*(i%10),82,32+19*(i/10));
        var samples=List.of(new BlockPos(121,62,47),new BlockPos(128,63,50),new BlockPos(122,62,50));
        supplies.add(copy(new BlockPos(121,61,50),start));
        for(int j=0;j<12;j++){
            var pad=start.south(j+1);
            copy(new BlockPos(121,61,47),pad);
            var post=copy(samples.get(j%3),pad.above());
            if(post.type()==PowerType.BEAM)level.setBlockAndUpdate(pad.above().east(4),Blocks.POLISHED_ANDESITE.defaultBlockState());
            sensors.add(post);
        }
    }
    void measure(String label,int seq) {
        var ticks=level.getServer().getTickTimesNanos().clone();
        Arrays.sort(ticks);
        long live=sensors.stream().filter(n->(n.dial()&10)==2).count();
        if(live!=sensors.size() || supplies.stream().anyMatch(n->n.charge()<=0))
            throw new AssertionError("inactive sensors "+live+"/"+sensors.size());
        if(!forced.equals(new HashSet<Long>(level.getForcedChunks())) || size("watchers")!=1)
            throw new AssertionError("force tickets or feed count changed");
        System.out.printf(Locale.ROOT,"FROSTBASES LOAD %s %d ticks | mean %.2f median %.2f p95 %.2f max %.2f ms | nodes %d (+%d) networks %d postChunks %d loaded %d forced %d | live %d feeds %d seq %d%n",
            label,ticks.length,Arrays.stream(ticks).average().orElseThrow()*1e-6,ticks[ticks.length/2]*1e-6,ticks[(ticks.length*95-1)/100]*1e-6,
            ticks[ticks.length-1]*1e-6,size("nodes"),installed,size("circuits"),size("chunks"),
            level.getChunkSource().getLoadedChunksCount(),forced.size(),live,size("watchers"),seq);
    }
    /** Full batteries are an explicit synthetic load fixture, not survival progression. */
    void seedSuppliesForSoak(){
        try{
            var capacity=PowerType.class.getDeclaredMethod("volume");capacity.setAccessible(true);
            for(var node:supplies){int max=(int)capacity.invoke(node.type());var tag=node.saveWithoutMetadata(level.registryAccess());tag.putInt("fe",max);node.loadCustomOnly(tag,level.registryAccess());node.setChanged();if(node.charge()!=max)throw new AssertionError("soak fixture capacity");}
            telemetry(0);
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
    }
    void telemetry(int minute){
        long min=supplies.stream().mapToInt(PowerNode::charge).min().orElseThrow(),max=supplies.stream().mapToInt(PowerNode::charge).max().orElseThrow();
        long heap=(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/(1024*1024);
        System.out.printf(Locale.ROOT,"FROSTBASES SOAK minute %d | minFE %d maxFE %d | used heap %d MiB (snapshot, not leak measurement)%n",minute,min,max,heap);
    }
    void verifyClosed(){
        if(size("watchers")!=0)throw new AssertionError("stale live screen");
    }
}
