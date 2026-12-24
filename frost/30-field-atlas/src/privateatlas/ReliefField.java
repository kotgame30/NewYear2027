package privateatlas;

import hunternif.mc.impl.atlas.core.WorldData;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Private surface survey, four observations per chunk, centred in its eight-block squares. */
public final class ReliefField {
    public static final int NO_HEIGHT=Short.MIN_VALUE;
    private static final int MAX_CANOPY=24;
    private final Long2LongOpenHashMap samples=new Long2LongOpenHashMap();

    static ReliefField read(long[] records,WorldData tiles,int cap) {
        var result=new ReliefField();
        if(records.length%2!=0||records.length/2>cap)return result;
        for(int i=0;i<records.length;i+=2){
            long key=records[i], heights=records[i+1];
            if(tiles.hasTileAt(ChunkPos.getX(key),ChunkPos.getZ(key)))result.samples.put(key,heights);
        }
        return result;
    }

    long[] save() {
        var records=new long[samples.size()*2];
        int i=0;
        for(var sample:samples.long2LongEntrySet()){
            records[i++]=sample.getLongKey();
            records[i++]=sample.getLongValue();
        }
        return records;
    }

    public int size(){return samples.size();}
    boolean contains(int x,int z){return samples.containsKey(ChunkPos.asLong(x,z));}

    void put(long key,long packed){if(packed!=Folio.NO_HEIGHT)samples.put(key,packed);else samples.remove(key);}

    static long measure(LevelChunk chunk) {
        long packed=0;
        int[] area=new int[5];
        for(int index=0;index<4;index++){
            int x=4+(index&1)*8,z=4+(index>>1)*8;
            // Keep the 0.7 grid. A single block at its exact centre (tower, floating
            // slab, shaft) is poor evidence of a mountain or valley. All five columns
            // stay inside the same known 8x8 square, never fetching another chunk.
            int middle=surface(chunk,x,z);
            int n=0;
            if(middle!=NO_HEIGHT)area[n++]=middle;
            for(int dx=-2;dx<=2;dx+=4)for(int dz=-2;dz<=2;dz+=4){
                int column=surface(chunk,x+dx,z+dz);
                if(column!=NO_HEIGHT)area[n++]=column;
            }
            int value=NO_HEIGHT;
            if(n>=3){
                java.util.Arrays.sort(area,0,n);
                int median=area[n/2];
                value=Math.abs(middle-median)<=4?middle:median;
            }
            packed|=(long)(value&0xffff)<<(index*16);
        }
        return packed;
    }

    public int height(int sampleX,int sampleZ) {
        long key=ChunkPos.asLong(Math.floorDiv(sampleX,2),Math.floorDiv(sampleZ,2));
        if(!samples.containsKey(key))return NO_HEIGHT;
        int index=(sampleZ&1)*2+(sampleX&1);
        return (short)(samples.get(key) >>> (index*16));
    }

    private static int surface(LevelChunk chunk,int localX,int localZ) {
        int y=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING,localX,localZ);
        var at=new BlockPos.MutableBlockPos(chunk.getPos().getMinBlockX()+localX,y,chunk.getPos().getMinBlockZ()+localZ);
        for(int i=0;i<MAX_CANOPY&&at.getY()>=chunk.getMinBuildHeight();i++){
            var state=chunk.getBlockState(at);
            if(!state.is(BlockTags.LOGS)&&Heightmap.Types.MOTION_BLOCKING_NO_LEAVES.isOpaque().test(state))return at.getY();
            at.move(0,-1,0);
        }
        return NO_HEIGHT;
    }

    int contourHeight(int x,int z) {
        int nw=height(x-1,z-1),ne=height(x,z-1),sw=height(x-1,z),se=height(x,z);
        if(nw==NO_HEIGHT||ne==NO_HEIGHT||sw==NO_HEIGHT||se==NO_HEIGHT)return NO_HEIGHT;
        return Math.floorDiv(nw+ne+sw+se+2,4);
    }

    /** Light from the north-west, with a gentler elevation tone under the directional shading. */
    public int lightAt(int x,int z) {
        int nw=height(x-1,z-1),ne=height(x,z-1),sw=height(x-1,z),se=height(x,z);
        int n=(nw!=NO_HEIGHT?1:0)+(ne!=NO_HEIGHT?1:0)+(sw!=NO_HEIGHT?1:0)+(se!=NO_HEIGHT?1:0);
        if(n<2)return 255;
        float center=(known(nw)+known(ne)+known(sw)+known(se))/(float)n;
        float dx=(or(ne,center)+or(se,center)-or(nw,center)-or(sw,center))/16f;
        float dz=(or(sw,center)+or(se,center)-or(nw,center)-or(ne,center))/16f;
        double incident=(0.72+0.49*dx+0.49*dz)/Math.sqrt(1+dx*dx+dz*dz);
        float highland=Math.clamp((center-64f)/145f,0f,1f);
        double value=0.925+0.115*highland+0.62*(incident-0.72);
        // A missing neighbour fades the shading into plain colour at the survey edge.
        value=1+(value-1)*(n-1)/3;
        return Math.clamp((int)Math.round(value*255),127,255);
    }

    private static int known(int h){return h==NO_HEIGHT?0:h;}
    private static float or(int h,float fallback){return h==NO_HEIGHT?fallback:h;}
}
