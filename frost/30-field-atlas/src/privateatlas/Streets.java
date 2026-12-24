package privateatlas;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import static privateatlas.Folio.*;

/** Elevations and materials of actually visible surfaces. At most one impression
 * per column. No structure metadata, block entities, named landmarks or POIs. */
final class Streets {
    static final int STONE=1, WOOD=2, ROOF=3, COPPER=4, WALL=5, GATE=6, ROAD=7, BRIDGE=8, WINDOW=9;
    static final int LIMIT=49152;
    // The lower visible edge is measured separately from the uppermost observation.
    record Mark(BlockPos pos,int kind,int depth){}
    private final Map<Long,Mark> known=new LinkedHashMap<>();
    private final Set<Long> dirty=new LinkedHashSet<>();
    private final Map<Long,HashMap<Long,Mark>> sectors=new HashMap<>();
    boolean isEmpty(){return known.isEmpty();}
    int size(){return known.size();}
    Collection<Mark> sector(int x,int z){
        var row=sectors.get(ChunkPos.asLong(x,z));return row==null?List.of():row.values();
    }
    Mark at(int x,int z){return known.get(ChunkPos.asLong(x,z));}
    Collection<Mark> all(){return known.values();}
    private static long key(BlockPos p){return ChunkPos.asLong(p.getX(),p.getZ());}
    private void put(long k,Mark m,boolean track){
        var previous=known.get(k);
        if(Objects.equals(previous,m)||previous==null&&known.size()>=LIMIT)return;
        long zone=ChunkPos.asLong(ChunkPos.getX(k)>>4,ChunkPos.getZ(k)>>4);
        if(m==null){
            known.remove(k);var group=sectors.get(zone);group.remove(k);if(group.isEmpty())sectors.remove(zone);
        }else{
            known.put(k,m);sectors.computeIfAbsent(zone,s->new HashMap<>()).put(k,m);
        }
        if(track)dirty.add(k);
    }
    void copyTo(Streets out,Bounds bounds){
        known.forEach((k,m)->{
            if(!out.known.containsKey(k)&&(bounds==null||bounds.contains(m.pos.getX(),m.pos.getZ())))out.put(k,m,false);
        });
    }
    void hide(java.util.function.Predicate<BlockPos> mask){
        var keys=new ArrayList<Long>();
        known.forEach((k,m)->{if(mask.test(m.pos))keys.add(k);});
        for(long key:keys)put(key,null,false);
    }
    boolean changed(){return !dirty.isEmpty();}
    private CompoundTag packet(Collection<Long> keys,boolean consume){
        int n=consume?Math.min(512,keys.size()):keys.size();
        var places=new long[n];var styles=new byte[n];var depths=new byte[n];var it=keys.iterator();
        for(int i=0;i<n;i++){
            var k=it.next();var m=known.get(k);
            if(m==null)places[i]=new BlockPos(ChunkPos.getX(k),0,ChunkPos.getZ(k)).asLong();
            else{places[i]=m.pos.asLong();styles[i]=(byte)m.kind;depths[i]=(byte)m.depth;}
            if(consume)it.remove();
        }
        var t=new CompoundTag();t.putLongArray("blocks",places);t.putByteArray("ink",styles);t.putByteArray("depth",depths);return t;
    }
    CompoundTag tag(){return packet(known.keySet(),false);}
    CompoundTag patch(){return packet(dirty,true);}
    void read(CompoundTag t){
        var places=t.getLongArray("blocks");var styles=t.getByteArray("ink");
        var depths=t.getByteArray("depth");
        require(!t.contains("depth")||depths.length==places.length);
        require(t.contains("blocks",12)&&t.contains("ink",7)&&places.length<=LIMIT&&styles.length==places.length);
        for(int i=0;i<places.length;i++){
            var p=BlockPos.of(places[i]);int v=styles[i];
            require(position(p.getX(),p.getZ())&&v>=0&&v<=WINDOW);
            put(key(p),v==0?null:new Mark(p,v,depths.length==0?0:Byte.toUnsignedInt(depths[i])),false);
        }
    }
    static int ink(Level w,BlockPos pos,boolean horizontal){
        var s=w.getBlockState(pos);
        if(s.is(BlockTags.DOORS)||s.getBlock() instanceof FenceGateBlock||s.is(BlockTags.TRAPDOORS))return GATE;
        if(s.is(BlockTags.WALLS)||s.is(BlockTags.FENCES)||s.is(Blocks.IRON_BARS))return WALL;
        if(s.is(BlockTags.LEAVES)||s.is(BlockTags.LOGS)||s.is(Blocks.SNOW)||s.is(Blocks.SNOW_BLOCK))return 0;
        var id=BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        if(id.contains("glass")&&!id.contains("tinted"))return WINDOW;
        if(s.is(Blocks.DIRT_PATH)||id.contains("paving")||id.contains("asphalt"))return ROAD;
        if(id.contains("copper")&&(id.contains("cut")||id.contains("oxidized")||id.contains("weathered")))return COPPER;
        if(s.is(BlockTags.STAIRS))return horizontal?STONE:ROOF;
        if(s.is(BlockTags.PLANKS)||s.is(BlockTags.WOODEN_SLABS))return horizontal?WOOD:BRIDGE;
        if(s.is(BlockTags.STONE_BRICKS)||id.endsWith("bricks")||id.endsWith("_tiles")||
            id.contains("polished_")||id.contains("chiseled_")||id.contains("cut_")||id.endsWith("_concrete")
            ||id.endsWith("_brick_slab")||id.endsWith("_tile_slab")||id.startsWith("smooth_"))return horizontal?STONE:ROAD;
        return 0;
    }
    private void record(BlockPos p,int kind){
        var k=key(p);var old=known.get(k);
        if(old==null){put(k,new Mark(p.immutable(),kind,0),true);return;}
        int low=Math.min(p.getY(),old.pos.getY()-old.depth);
        if(old.pos.getY()>p.getY()&&old.kind!=ROAD&&old.kind!=BRIDGE){
            int finish=kind==GATE?GATE:old.kind;
            int depth=Math.min(63,old.pos.getY()-low);
            if(old.depth!=depth||finish!=old.kind)put(k,new Mark(old.pos,finish,depth),true);
            return;
        }
        int depth=Math.clamp(p.getY()-low,0,63);
        if(old.kind==GATE&&old.depth>0&&kind!=GATE&&p.getY()>=old.pos.getY())kind=GATE;
        if(old.kind==kind&&old.pos.equals(p)&&depth==old.depth)return;
        put(k,new Mark(p.immutable(),kind,depth),true);
    }
    /** Piggyback on the visible, dry floor sample. A solid first hit is required
     * before drawing even one face, including at the edge of an open court. */
    void ground(Level w,BlockPos at){
        var q=at.below();int v=ink(w,q,false);
        if((v==ROAD||v==BRIDGE||v==COPPER)&&w.canSeeSky(at))record(q,v);
    }
    static final class Sight {
        private int cursor,revisit;
        private static boolean loaded(Level w,Vec3 eye,Vec3 target){
            int x=(int)Math.floor(eye.x)>>4,z=(int)Math.floor(eye.z)>>4;
            int a=(int)Math.floor(target.x)>>4,b=(int)Math.floor(target.z)>>4;
            for(int i=Math.min(x,a)-1;i<=Math.max(x,a)+1;i++)
                for(int j=Math.min(z,b)-1;j<=Math.max(z,b)+1;j++)
                    if(!w.getChunkSource().hasChunk(i,j))return false;
            return true;
        }
        private static BlockHitResult first(ServerPlayer p,Vec3 eye,Vec3 target){
            return p.level().clip(new ClipContext(eye,target,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        }
        void observe(ServerPlayer p,Streets book,boolean opening){
            var w=p.serverLevel();var eye=p.getEyePosition();var foot=p.blockPosition();
            // Sweep nearby facades and the view ahead. Rotate the pattern across ticks.
            int count=opening?72:22;
            for(int i=0;i<count;i++){
                int j=cursor++&2047;
                double angle=(i%3==0?j*2.39996323:Math.toRadians(p.getYRot())+((j*37)%125-62)*.015);
                double slope=switch(j%9){case 0->-.55;case 1->-.24;case 2->-.09;case 3->0;case 4->.15;
                    case 5->.32;case 6->.66;case 7->1.12;default->-Math.tan(Math.toRadians(Math.clamp(p.getXRot(),-56,56)));};
                var end=eye.add(-Math.sin(angle)*28,slope*28,Math.cos(angle)*28);
                if(!loaded(w,eye,end))continue;
                var hit=first(p,eye,end);
                if(hit.getType()!=HitResult.Type.BLOCK)continue;
                var at=hit.getBlockPos();boolean side=hit.getDirection().getAxis().isHorizontal();
                var face=at.relative(hit.getDirection());
                if(hit.getDirection()==Direction.DOWN||!w.canSeeSky(face)&&!w.canSeeSky(at.above()))continue;
                int kind=ink(w,at,side);
                if(kind==0)continue;
                if((kind==STONE||kind==WOOD)&&at.getY()<foot.getY())kind=ROAD;
                if(kind==ROOF&&at.getY()<=foot.getY()+1)kind=ROAD;
                book.record(at,kind);
            }
            // A remembered building can change only after its old face is back in view.
            // Reinspect a few known positions instead of sweeping entire chunks.
            for(int i=0;i<12;i++){
                int n=Math.floorMod((revisit++)*137,625);
                long k=ChunkPos.asLong(foot.getX()+n%25-12,foot.getZ()+n/25-12);
                var m=book.known.get(k);if(m==null)continue;
                var end=Vec3.atCenterOf(m.pos);if(!loaded(w,eye,end))continue;
                var hit=first(p,eye,end);
                if(hit.getType()==HitResult.Type.MISS){
                    var state=w.getBlockState(m.pos);
                    if(state.isAir()||ink(w,m.pos,true)==0&&!state.is(Blocks.SNOW))book.put(k,null,true);
                    continue;
                }
                if(!hit.getBlockPos().equals(m.pos))continue;
                int ink=ink(w,m.pos,hit.getDirection().getAxis().isHorizontal());
                if(ink==0&&!w.getBlockState(m.pos).is(Blocks.SNOW))book.put(k,null,true);
                else if(m.kind==GATE&&m.depth>0&&ink!=GATE){
                    var base=m.pos.below(m.depth);
                    var lower=first(p,eye,Vec3.atCenterOf(base));
                    if((lower.getType()==HitResult.Type.MISS||lower.getBlockPos().equals(base))&&ink(w,base,true)!=GATE)
                        book.put(k,new Mark(m.pos,ink,m.depth),true);
                }
            }
        }
    }
}
