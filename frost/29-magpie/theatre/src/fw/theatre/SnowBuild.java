package fw.theatre;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import groundwork.Groundwork;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.slf4j.Logger;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Only invoked on a fresh isolated staging world. The caller owns the installation marker.
 * Decode and validate the entire, finite mask before a single setBlock. Discard all chunk
 * references on return. No force-loaded chunks, daylight requirements or tickers. */
final class SnowBuild {
    private static final Logger LOG=LogUtils.getLogger();
    private static final int FLAGS=Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final int LIMIT=4_000_000;
    private static final Set<String> STONE=Set.of(
        "air","cave_air","stone","deepslate","tuff","diorite","andesite","granite","gravel","sand",
        "dirt","coarse_dirt","rooted_dirt","grass_block","podzol","clay","snow","snow_block","ice","packed_ice",
        "blue_ice","water","lava","glow_lichen","magma_block","smooth_basalt","calcite","amethyst_block",
        "budding_amethyst","amethyst_cluster","large_amethyst_bud","medium_amethyst_bud","small_amethyst_bud",
        "raw_iron_block","raw_copper_block","mossy_cobblestone","cobblestone","hanging_roots","short_grass",
        "tall_grass","fern","large_fern","red_mushroom","brown_mushroom","sweet_berry_bush","dandelion",
        "poppy","azure_bluet","lily_of_the_valley","seagrass","tall_seagrass","kelp","kelp_plant","vine",
        "dripstone_block","pointed_dripstone","gravelly_sand");
    private static final Set<String> WINTER=Set.of("pinecone","dry_mossy_cobblestone","shale","icicles","icicle_block",
        "bluebells","red_rose","red_rose_bush","foxglove","pine_leaves","chestnut_leaves","holly_leaves",
        "pine_log","weathered_pine_log","chestnut_log","holly_log");
    static boolean naturalCreate(String name){
        return switch(name){
            case "zinc_ore","deepslate_zinc_ore","limestone","asurine","crimsite",
                 "ochrum","scoria","veridium" -> true;
            default -> false;
        };
    }
    private static boolean terrain(Block block){
        var id=BuiltInRegistries.BLOCK.getKey(block);
        String n=id.getPath();
        if(id.getNamespace().equals("windswept"))return WINTER.contains(n);
        // Only the two natural overworld features from the pinned Create build.
        // Never allow a machine, placed casing, or container through the mask.
        if(id.getNamespace().equals("create"))return naturalCreate(n);
        if(!id.getNamespace().equals("minecraft"))return false; // includes every real Lucky Block tier
        return STONE.contains(n) || n.endsWith("_ore") || n.endsWith("_leaves") || n.endsWith("_sapling")
                || n.equals("birch_log") || n.equals("spruce_log") || n.equals("oak_log");
    }

    private static final class Slice {
        final int x0,z0,minY;
        final short[] palette;
        int from=Integer.MAX_VALUE,until;
        LevelChunk chunk;
        Slice(int cx,int cz,int floor,int height){
            x0=cx<<4;z0=cz<<4;minY=floor;
            palette=new short[height<<8];
        }
        int index(int x,int y,int z){return ((y-minY)<<8)|((z&15)<<4)|(x&15);}
        void store(int x,int y,int z,int mat){
            int i=index(x,y,z);
            if(palette[i]!=0)throw new IllegalArgumentException("Repeated mask position "+x+" "+y+" "+z);
            palette[i]=(short)mat;
            if(from>i)from=i;
            if(until<=i)until=i+1;
        }
        void at(int i,BlockPos.MutableBlockPos pos){pos.set(x0+(i&15),minY+(i>>8),z0+((i>>4)&15));}
        void check(ServerLevel world,IdentityHashMap<Block,Boolean> natural){
            for(var p:chunk.getBlockEntitiesPos()){
                if(palette[index(p.getX(),p.getY(),p.getZ())]!=0)throw conflict(p,"saved block entity");
            }
            var p=new BlockPos.MutableBlockPos();
            for(int i=from;i<until;i++){
                if(palette[i]==0)continue;
                at(i,p);
                if(!world.getWorldBorder().isWithinBounds(p) || Groundwork.protects(world,p))throw conflict(p,"protected world");
                int x=p.getX(), y=p.getY(), z=p.getZ();
                // Existing anchored venues and shelter on the source template. These rectangles
                // remain independent of where this new theatre is moved.
                if(Math.abs(x-1680)<=13 && Math.abs(z+1576)<=13)throw conflict(p,"market");
                if(x>=1614 && x<=1640 && z>=-1638 && z<=-1610 && y>=64 && y<=80)
                    throw conflict(p,"old theatre");
                if(x>=1644 && x<=1668 && z>=-1646 && z<=-1621 && y>=61 && y<=79)
                    throw conflict(p,"blue watch");
                var state=chunk.getBlockState(p);
                if(state.hasBlockEntity() || !natural.computeIfAbsent(state.getBlock(),SnowBuild::terrain))
                    throw conflict(p,"occupied "+state);
            }
        }
        int write(ServerLevel world,BlockState[] materials){
            int changed=0;
            var p=new BlockPos.MutableBlockPos();
            // Ascending Y within each column bounds repeated height-map searches on excavation.
            for(int i=from;i<until;i++){
                if(palette[i]==0)continue;
                at(i,p);
                var state=materials[Short.toUnsignedInt(palette[i])];
                if(chunk.getBlockState(p)==state)continue;
                // Lighting and block notifications may retain this position; never enqueue the cursor.
                if(!world.setBlock(p.immutable(),state,FLAGS) && chunk.getBlockState(p)!=state)
                    throw conflict(p,"write rejected for "+state);
                ++changed;
            }
            return changed;
        }
        void verify(BlockState[] materials){
            var p=new BlockPos.MutableBlockPos();
            for(int i=from;i<until;i++){
                if(palette[i]==0)continue;
                at(i,p);
                var expected=materials[Short.toUnsignedInt(palette[i])];
                if(chunk.getBlockState(p)!=expected)
                    throw conflict(p,"expected "+expected+" found "+chunk.getBlockState(p));
            }
        }
    }

    private static IllegalStateException conflict(BlockPos pos,String why){
        return new IllegalStateException("Snow theatre mask at "+pos.toShortString()+": "+why);
    }

    static void build(ServerLevel w,BlockPos anchor){
        if(w.dimension()!=Level.OVERWORLD || !w.getServer().isSameThread())
            throw new IllegalStateException("Snow theatre requires the overworld server thread");
        long start=System.nanoTime();
        var chunks=new Long2ObjectLinkedOpenHashMap<Slice>();
        BlockState[] materials;
        int total=0;
        var registry=w.registryAccess().lookupOrThrow(Registries.BLOCK);
        try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(
                Objects.requireNonNull(SnowBuild.class.getResourceAsStream("/snow.bin.gz"),"snow.bin.gz"),65536),65536))){
            int n=in.readInt();
            if(n<2||n>65536)throw new IOException("Palette length "+n);
            materials=new BlockState[n];
            in.readUTF(); // zero = outside mask
            for(int i=1;i<n;i++){
                String spec=in.readUTF();
                try{materials[i]=BlockStateParser.parseForBlock(registry,spec,false).blockState();}
                catch(CommandSyntaxException ex){throw new IOException("Palette "+i+" "+spec,ex);}
            }
            n=in.readInt();
            if(n<=0||n>LIMIT)throw new IOException("Mask size "+n);
            for(int i=0;i<n;i++){
                int x=anchor.getX()+in.readShort(),y=anchor.getY()+in.readShort(),z=anchor.getZ()+in.readShort();
                int material=in.readUnsignedShort();
                if(material==0)continue;
                if(material>=materials.length||w.isOutsideBuildHeight(y))
                    throw new IOException("Invalid mask cell "+i+" at "+x+" "+y+" "+z+" = "+material);
                long key=ChunkPos.asLong(x>>4,z>>4);
                Slice slice=chunks.get(key);
                if(slice==null){
                    if(chunks.size()>=256)throw new IOException("Mask too widely scattered");
                    slice=new Slice(x>>4,z>>4,w.getMinBuildHeight(),w.getHeight());
                    chunks.put(key,slice);
                }
                slice.store(x,y,z,material);
                total++;
            }
            if(in.read()!=-1||total==0)throw new IOException("Invalid mask tail");
        }catch(IOException ex){throw new UncheckedIOException(ex);}
        LOG.info("SNOW MASK decoded {} cells, {} materials, {} chunks at {}",total,materials.length-1,chunks.size(),anchor);
        for(Slice slice:chunks.values())slice.chunk=w.getChunk(slice.x0>>4,slice.z0>>4);
        var terrain=new IdentityHashMap<Block,Boolean>();
        for(Slice slice:chunks.values())slice.check(w,terrain);
        long begin=System.nanoTime();
        LOG.info("SNOW PREFLIGHT PASS {} cells, {} terrain materials, {} ms",total,terrain.size(),(begin-start)/1000000);
        int changed=0,n=0;
        for(Slice slice:chunks.values()){
            changed+=slice.write(w,materials);
            if(++n%16==0)LOG.info("SNOW BUILD {}/{} chunks, {} writes",n,chunks.size(),changed);
        }
        long verify=System.nanoTime();
        for(Slice slice:chunks.values())slice.verify(materials);
        LOG.info("SNOW BUILD PASS {} cells, {} changed, write {} ms, verify {} ms, total {} ms",
            total,changed,(verify-begin)/1000000,(System.nanoTime()-verify)/1000000,(System.nanoTime()-start)/1000000);
    }
    private SnowBuild(){}
}
