package groundwork;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

final class ExpandedLuck {
    static final Logger LOG=LogUtils.getLogger();
    static final int WIDTH=5500, WEST=-1070, NORTH=-4326, CORE_W=830, CORE_N=-2426, CORE=1700, NEW=2727;
    static final boolean ENABLED=Boolean.getBoolean("frost.expand5500");
    static final TicketType<ChunkPos> TICKET=TicketType.create("frost_outer_lucky",Comparator.comparingLong(ChunkPos::toLong));
    record Tile(int key,int x,int z,int tier) { ChunkPos chunk(){return new ChunkPos(x>>4,z>>4);} }
    final Map<Integer,Tile> plan=new TreeMap<>();
    final Map<Long,Tile> unloaded=new HashMap<>();
    final Map<Integer,BlockPos> built=new HashMap<>();
    final Set<Long> queued=new LinkedHashSet<>();
    final LinkedHashMap<Long,Tile> tickets=new LinkedHashMap<>();
    final ServerLevel level;
    final Map<BlockPos,String> sites;
    final Path index;
    boolean validated;
    boolean started;
    ExpandedLuck(ServerLevel l,Map<BlockPos,String> s,Path root) throws Exception {
        level=l; sites=s; index=root.resolve("frost-outer-lucky.tsv");
        Random r=new Random(550020270101L);
        List<Integer> ids=new ArrayList<>(), skips=new ArrayList<>();
        for(int z=0;z<55;z++)for(int x=0;x<55;x++)if(x<19||x>=36||z<19||z>=36){int id=z*55+x;ids.add(id);skips.add(id);}
        Collections.shuffle(skips,r);Set<Integer> omitted=new HashSet<>(skips.subList(0,9));
        List<Integer> tiers=new ArrayList<>();
        for(int i=0;i<NEW;i++)tiers.add(i<388?1:i<814?2:0);
        Collections.shuffle(tiers,r);
        int i=0;
        for(int id:ids)if(!omitted.contains(id)){
            int x=anchor(WEST+id%55*100+r.nextInt(45)+28);
            int z=anchor(NORTH+id/55*100+r.nextInt(45)+28);
            Tile t=new Tile(id,x,z,tiers.get(i++));plan.put(id,t);
            if(unloaded.put(t.chunk().toLong(),t)!=null)throw new IllegalStateException("Duplicate outer tile chunk");
        }
        if(plan.size()!=NEW)throw new IllegalStateException("Invalid outer plan");
        if(Files.exists(index))for(String row:Files.readAllLines(index)){
            String[] f=row.split("\t");if(f.length!=4)throw new IllegalStateException("Invalid outer index record");
            int key=Integer.parseInt(f[0]);Tile t=plan.get(key);
            BlockPos p=new BlockPos(Integer.parseInt(f[1]),Integer.parseInt(f[2]),Integer.parseInt(f[3]));
            if(t==null||level.isOutsideBuildHeight(p)||!outsideCore(p.getX(),p.getZ())||!new ChunkPos(p).equals(t.chunk())||
                built.put(key,p)!=null || sites.put(p,Long.toString(p.asLong()))!=null)
                throw new IllegalStateException("Invalid outer index site: "+row);
            unloaded.remove(t.chunk().toLong());
        }
        if(!unloaded.isEmpty() && !Boolean.getBoolean("frost.pregenerateOuter"))
            throw new IllegalStateException("Incomplete outer index. Restore the matching world and index before starting.");
        if(!unloaded.isEmpty()) NeoForge.EVENT_BUS.addListener(this::chunk);
        LOG.info("FROST EXPANDED border={} center={},{} core=288 outerPlanned={} outerSaved={}",l.getWorldBorder().getSize(),l.getWorldBorder().getCenterX(),l.getWorldBorder().getCenterZ(),NEW,built.size());
    }
    static int anchor(int n){return Math.floorDiv(n,16)*16+8;}
    static boolean outsideCore(int x,int z){return x<CORE_W||x>=CORE_W+CORE||z<CORE_N||z>=CORE_N+CORE;}
    static boolean accepts(ServerLevel l){
        double size=l.getWorldBorder().getSize();
        return size==1700||ENABLED&&size==WIDTH;
    }
    static void resize(ServerLevel l){
        if(ENABLED&&l.getWorldBorder().getSize()==1700)l.getWorldBorder().setSize(WIDTH);
    }
    private void chunk(ChunkEvent.Load e){
        if(e.getLevel()!=level)return;long key=e.getChunk().getPos().toLong();
        if(unloaded.containsKey(key))queued.add(key);
    }
    private static double distance(Tile t,int x,int z){return (double)(t.x-x)*(t.x-x)+(double)(t.z-z)*(t.z-z);}
    void tick(){
        if(validated && unloaded.isEmpty())return;
        var src=level.getChunkSource();
        if(!started){started=true;
            for(var e:unloaded.entrySet()){Tile t=e.getValue();if(src.getChunkNow(t.x>>4,t.z>>4)!=null)queued.add(e.getKey());}
        }
        for(var it=queued.iterator();it.hasNext();){
            long k=it.next();Tile t=unloaded.get(k);
            if(t==null){it.remove();continue;}
            if(src.getChunkNow(t.x>>4,t.z>>4)==null){it.remove();continue;}
            it.remove();
            if(place(t)){unloaded.remove(k);if(tickets.remove(k)!=null)src.removeRegionTicket(TICKET,t.chunk(),0,t.chunk());}
            break;
        }
        if(Boolean.getBoolean("frost.pregenerateOuter")&&level.getGameTime()%4==0){
            for(var e:tickets.entrySet()){
                Tile t=e.getValue();if(src.getChunkNow(t.x>>4,t.z>>4)!=null)queued.add(e.getKey());
            }
            if(tickets.size()<12){
                List<Tile> candidates=unloaded.values().stream().filter(t->!tickets.containsKey(t.chunk().toLong())).sorted(Comparator.comparingDouble(t->distance(t,WEST,NORTH))).limit(12-tickets.size()).toList();
                for(Tile t:candidates){tickets.put(t.chunk().toLong(),t);src.addRegionTicket(TICKET,t.chunk(),0,t.chunk());}
            }
        }
        if(!validated&&level.getGameTime()%20==0){validated=true;validateWinter();}
    }
    void validateWinter(){
        var possible=level.getChunkSource().getGenerator().getBiomeSource().possibleBiomes();
        boolean frozen=true;
        for(var biome:possible)for(int y:new int[]{-64,63,128,255,319})
            if(biome.value().getPrecipitationAt(new BlockPos(1680,y,-1576))!=Biome.Precipitation.SNOW)frozen=false;
        int n=0,bad=0;
        for(int x=WEST-512;x<=WEST+WIDTH+512;x+=64)for(int z=NORTH-512;z<=NORTH+WIDTH+512;z+=64){
            n++;
            if(level.getUncachedNoiseBiome(x>>2,16,z>>2).value().getPrecipitationAt(new BlockPos(x,64,z))!=Biome.Precipitation.SNOW)bad++;
        }
        LOG.info("FROST EXPANDED CLIMATE allGeneratorBiomesSnow={} sampled={} nonSnow={} winterBuffer=512 palette={}",frozen,n,bad,possible.stream().map(h->h.unwrapKey().orElseThrow().location().toString()).sorted().toList());
        if(!frozen||bad>0){LOG.error("Aborting expanded world: mixed climate");level.getServer().halt(false);}
    }
    private boolean place(Tile t){
        BlockPos at=null;boolean pad=false;
        int best=Integer.MIN_VALUE;
        for(int a=-6;a<=6;a++)for(int b=-6;b<=6;b++){
            int x=t.x+a,z=t.z+b;
            if(!outsideCore(x,z))continue;
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            var p=new BlockPos(x,y,z);
            if(!level.getBlockState(p).canBeReplaced()||!level.getBlockState(p.above()).canBeReplaced()||level.getBlockEntity(p)!=null)continue;
            var floor=level.getBlockState(p.below());
            boolean water=floor.is(Blocks.WATER);
            if(!floor.isFaceSturdy(level,p.below(),net.minecraft.core.Direction.UP)&&!water)continue;
            int score=100-Math.abs(a)-Math.abs(b)-(water?40:0)-(level.getBlockState(p).is(Blocks.POWDER_SNOW)?20:0);
            if(score>best){at=p;pad=water;best=score;}
        }
        if(at==null){
            // A forest canopy is a safe fallback in dense terrain without a clearing.
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING,t.x,t.z);
            var p=new BlockPos(t.x,y,t.z);
            if(!level.getBlockState(p).canBeReplaced()||!level.getBlockState(p.above()).canBeReplaced())return false;
            at=p;
        }
        var state=BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("luckygroundwork",
            switch(t.tier){case 1->"aurora_block";case 2->"eclipse_block";default->"lucky_block";})).defaultBlockState();
        if(state.isAir())throw new IllegalStateException("Lucky mod blocks missing");
        if(pad)level.setBlock(at.below(),Blocks.PACKED_ICE.defaultBlockState(),3);
        if(!level.setBlock(at,state,3))return false;
        try{Files.writeString(index,t.key+"\t"+at.getX()+"\t"+at.getY()+"\t"+at.getZ()+System.lineSeparator(),StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
        catch(Exception ex){LOG.error("Could not save an outer Lucky Block",ex);level.getServer().halt(false);return false;}
        sites.put(at,Long.toString(at.asLong()));built.put(t.key,at);
        if(built.size()%100==0||built.size()==NEW)LOG.info("FROST OUTER LUCKY PLACED {}/{}",built.size(),NEW);
        return true;
    }
}