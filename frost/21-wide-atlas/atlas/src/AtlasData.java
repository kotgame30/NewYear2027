
package northatlas;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.BiomeTags;

final class AtlasData extends SavedData {
    static final int SIZE=275, STEP=20, WEST=-1070, NORTH=-4326, RADIUS=52;
    static final int FINE=1100, SAMPLE=5, DETAIL_LEN=FINE*FINE*2, MAX_MARKS=40;
    static final int TIMBER=8, MASONRY=9;
    static final String KEY="frostwar_northern_atlas_v1";
    static final Factory<AtlasData> FACTORY=new Factory<>(AtlasData::new, AtlasData::load);
    static final class Page {
        final byte[] cells;
        final byte[] detail=new byte[DETAIL_LEN];
        final LinkedHashMap<Long,AtlasPackets.Pin> marks=new LinkedHashMap<>();
        int seen;
        // Transient change set since the last ordered send. Never persist connection state.
        final BitSet dirtySamples=new BitSet();
        boolean coarseDirty;
        java.lang.ref.WeakReference<ServerPlayer> recipient=new java.lang.ref.WeakReference<>(null);
        boolean issued;
        Page(){this(new byte[SIZE*SIZE],0,false);}
        Page(byte[] cells,int seen,boolean issued){this.cells=cells;this.seen=seen;this.issued=issued;}
    }
    private final Map<UUID,Page> pages=new HashMap<>();
    static AtlasData of(ServerLevel level){return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY,KEY);}
    Page page(UUID id){return pages.computeIfAbsent(id,k->new Page());}
    static int grid(int block,int origin){return Math.floorDiv(block-origin,STEP);}
    static boolean valid(int v){return v>=0&&v<SIZE;}
    boolean reveal(Page p,ServerLevel level,BlockPos pos,int radius){
        int mx=grid(pos.getX(),WEST), mz=grid(pos.getZ(),NORTH);
        boolean changed=false;
        for(int z=Math.max(0,mz-(radius/STEP+1));z<=Math.min(SIZE-1,mz+(radius/STEP+1));z++)
            for(int x=Math.max(0,mx-(radius/STEP+1));x<=Math.min(SIZE-1,mx+(radius/STEP+1));x++){
                int dx=WEST+x*STEP+STEP/2-pos.getX(),dz=NORTH+z*STEP+STEP/2-pos.getZ();
                if(dx*dx+dz*dz>radius*radius)continue;
                int index=z*SIZE+x;
                // Already surveyed cells are refreshed only inside this same local circle.
                int wx=WEST+x*STEP+STEP/2,wz=NORTH+z*STEP+STEP/2;
                if(!level.hasChunk(wx>>4,wz>>4))continue;
                int h=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,wx,wz);
                var bp=new BlockPos(wx,h-1,wz);
                var s=level.getBlockState(bp);
                var b=level.getBiome(bp);
                int land;
                if(s.is(Blocks.ICE)||s.is(Blocks.PACKED_ICE)||s.is(Blocks.BLUE_ICE)||s.is(Blocks.FROSTED_ICE)
                  ||s.getFluidState().is(FluidTags.WATER))land=1;
                else if(h>=101)land=4;
                else if(b.is(BiomeTags.IS_TAIGA)||b.is(BiomeTags.IS_FOREST))land=2;
                else land=3;
                int altitude=Math.max(0, Math.min(7,(h-48)/9));
                byte next=(byte)(land*8+altitude);
                if(p.cells[index]!=next){p.cells[index]=next;p.coarseDirty=true;changed=true;}
            }
        int fx=gridFine(pos.getX(),WEST),fz=gridFine(pos.getZ(),NORTH);
        for(int z=Math.max(0,fz-(radius/SAMPLE+1));z<=Math.min(FINE-1,fz+(radius/SAMPLE+1));z++)
            for(int x=Math.max(0,fx-(radius/SAMPLE+1));x<=Math.min(FINE-1,fx+(radius/SAMPLE+1));x++){
                int wx=WEST+x*SAMPLE+2,wz=NORTH+z*SAMPLE+2;
                int dx=wx-pos.getX(),dz=wz-pos.getZ();
                if(dx*dx+dz*dz>radius*radius)continue;
                int i=(z*FINE+x)*2;
                if(!level.hasChunk(wx>>4,wz>>4))continue;
                int surface=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,wx,wz);
                var bp=new BlockPos(wx,surface-1,wz);
                var bs=level.getBlockState(bp);var below=level.getBlockState(bp.below());
                int crafted=craftedKind(bs.is(Blocks.SNOW)?below:bs);
                int type;
                if(bs.getFluidState().is(FluidTags.WATER))type=1;
                else if(bs.is(Blocks.ICE)||bs.is(Blocks.PACKED_ICE)||bs.is(Blocks.BLUE_ICE)||bs.is(Blocks.FROSTED_ICE))type=2;
                else if(crafted!=0)type=crafted;
                else if(bs.is(Blocks.DIRT_PATH)||bs.is(Blocks.GRAVEL)||bs.is(Blocks.COBBLESTONE))type=6;
                else {
                    int crown=level.getHeight(Heightmap.Types.MOTION_BLOCKING,wx,wz);
                    if(crown>surface&&level.getBlockState(new BlockPos(wx,crown-1,wz)).is(BlockTags.LEAVES))type=3;
                    else if(bs.is(Blocks.SNOW)||bs.is(Blocks.SNOW_BLOCK)||bs.is(Blocks.POWDER_SNOW)||below.is(Blocks.SNOW_BLOCK))type=4;
                    else if(bs.is(Blocks.STONE)||bs.is(Blocks.ANDESITE)||bs.is(Blocks.DEEPSLATE)||bs.is(Blocks.TUFF)||surface>=110)type=5;
                    else type=7;
                }
                byte encodedHeight=(byte)Math.clamp(surface+32,1,255);
                if(p.detail[i]!=(byte)type||p.detail[i+1]!=encodedHeight){
                    p.detail[i]=(byte)type;p.detail[i+1]=encodedHeight;p.dirtySamples.set(i/2);changed=true;
                }
            }
        if(changed)setDirty();
        return changed;
    }
    private static int craftedKind(BlockState s){
        if(s.is(BlockTags.PLANKS)||s.is(BlockTags.WOODEN_STAIRS)||s.is(BlockTags.WOODEN_SLABS)
            ||s.is(BlockTags.WOODEN_FENCES)||s.is(BlockTags.WOODEN_DOORS)||s.is(BlockTags.WOODEN_TRAPDOORS))return TIMBER;
        if(s.is(BlockTags.STAIRS)||s.is(BlockTags.SLABS)||s.is(BlockTags.WALLS))return MASONRY;
        String id=BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        if(id.equals("bricks")||id.endsWith("_bricks")||id.endsWith("_tiles")||id.endsWith("_concrete")
            ||id.endsWith("_terracotta")||id.equals("terracotta")||id.equals("glass")||id.endsWith("_glass")
            ||id.endsWith("_glass_pane")||id.equals("glass_pane")||id.startsWith("polished_")
            ||id.startsWith("cut_copper")||id.endsWith("_cut_copper"))return MASONRY;
        return 0;
    }
    static int gridFine(int block,int origin){return Math.floorDiv(block-origin,SAMPLE);}
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    static boolean pinInMap(int x,int z){return x>=WEST&&x<WEST+SIZE*STEP&&z>=NORTH&&z<NORTH+SIZE*STEP;}
    boolean edit(Page p,int x,int z,int kind,String label){
        if(!pinInMap(x,z)||kind<0||kind>5)return false;
        long key=key(x,z);
        if(kind==0){if(p.marks.remove(key)!=null)setDirty();return true;}
        if(!p.marks.containsKey(key)&&p.marks.size()>=MAX_MARKS)return false;
        p.marks.put(key,new AtlasPackets.Pin(x,z,kind,clean(label)));setDirty();
        return true;
    }
    private static String clean(String s){
        String n=s.replaceAll("[\\p{Cc}\\p{Cf}§]","").strip();
        int units=Math.min(n.length(),24);
        if(units>0&&Character.isHighSurrogate(n.charAt(units-1)))units--;
        return n.substring(0,units);
    }
    static AtlasData load(CompoundTag tag,HolderLookup.Provider lookup){
        AtlasData result=new AtlasData();
        ListTag list=tag.getList("journals",Tag.TAG_COMPOUND);
        for(int i=0;i<list.size();i++){
            CompoundTag entry=list.getCompound(i);
            if(!entry.hasUUID("id"))continue;
            byte[] cells=entry.getByteArray("cells");
            if(cells.length==85*85){
                byte[] expanded=new byte[SIZE*SIZE];
                for(int row=0;row<85;row++)System.arraycopy(cells,row*85,expanded,(row+95)*SIZE+95,85);
                cells=expanded;
            }
            var p=new Page(cells.length==SIZE*SIZE?cells:new byte[SIZE*SIZE],
                entry.getInt("seen")&((1<<Sites.values().length)-1),entry.getBoolean("issued"));
            byte[] detail=entry.getByteArray("detail");if(detail.length==DETAIL_LEN)System.arraycopy(detail,0,p.detail,0,DETAIL_LEN);
            else if(detail.length==340*340*2)
                for(int row=0;row<340;row++)System.arraycopy(detail,row*680,p.detail,((row+380)*FINE+380)*2,680);
            ListTag pins=entry.getList("marks",Tag.TAG_COMPOUND);
            for(int j=0;j<Math.min(pins.size(),MAX_MARKS);j++){
                var m=pins.getCompound(j);int x=m.getInt("x"),z=m.getInt("z"),k=m.getInt("kind");
                if(pinInMap(x,z)&&k>=1&&k<=5)p.marks.put(key(x,z),new AtlasPackets.Pin(x,z,k,clean(m.getString("label"))));
            }
            result.pages.put(entry.getUUID("id"),p);
        }
        return result;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup){
        ListTag list=new ListTag();
        pages.forEach((id,p)->{
            CompoundTag entry=new CompoundTag();entry.putUUID("id",id);
            entry.putByteArray("cells",p.cells.clone());entry.putInt("seen",p.seen);entry.putBoolean("issued",p.issued);
            entry.putByteArray("detail",p.detail.clone());
            ListTag marks=new ListTag();
            for(var pin:p.marks.values()){
                var m=new CompoundTag();m.putInt("x",pin.x());m.putInt("z",pin.z());m.putByte("kind",(byte)pin.kind());m.putString("label",pin.label());marks.add(m);
            }
            entry.put("marks",marks);list.add(entry);
        });tag.put("journals",list);return tag;
    }
}
