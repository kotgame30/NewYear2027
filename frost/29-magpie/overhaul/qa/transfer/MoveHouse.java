package fw.theatre;

import java.io.*;
import java.util.zip.GZIPInputStream;
import java.nio.file.*;
import java.util.*;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Compiled only into the one-use transfer tool. StageCache.stock is never called.
 * The launch script checks all 1,570,758 old cells and operates only on a closed copy.
 * A failed attempt is not a map to play on. Always restart from its untouched input. */
final class MoveHouse {
    private static final BlockPos OLD=new BlockPos(1662,68,-1597);
    private static final int FLAGS=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
    private static final Set<BlockPos> moved=new HashSet<>();
    private static BlockState[] materials;
    private static int[] coords;
    private static short[] natural;
    static void prepare(ServerLevel world,boolean installed,long anchor) {
        var server=world.getServer();
        if(!installed||anchor!=OLD.asLong()||!server.isDedicatedServer()||server.getPort()!=39312
          ||!Files.isRegularFile(Path.of("magpie.qa"))||!"copy".equals(System.getProperty("magpie.transfer"))
          ||!server.getPlayerList().getPlayers().isEmpty())
            throw new IllegalStateException("Expected a closed W11 staging copy");
        var registry=world.registryAccess().lookupOrThrow(Registries.BLOCK);
        try(var raw=Files.newInputStream(Path.of("restore.bin.gz"));
            var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw,65536),65536));
            var layout=new DataInputStream(new BufferedInputStream(new GZIPInputStream(
                 Objects.requireNonNull(SnowBuild.class.getResourceAsStream("/snow.bin.gz")),65536),65536))){
            if(in.readInt()!=0x46574d32||in.readLong()!=world.getSeed())throw new IOException("Wrong terrain");
            int size=in.readUnsignedShort();
            materials=new BlockState[size];
            for(int j=0;j<size;j++){
                var state=BlockStateParser.parseForBlock(registry,in.readUTF(),false).blockState();
                if(state.hasBlockEntity())throw new IOException("Refusing to synthesize block data");
                materials[j]=state;
            }
            int palette=layout.readInt();
            for(int j=0;j<palette;j++)layout.readUTF();
            int count=layout.readInt();
            if(count!=1570758||in.readInt()!=count)throw new IOException("Wrong cell count");
            coords=new int[count];
            natural=new short[count];
            for(int i=0;i<count;i++){
                int x=layout.readShort(),y=layout.readShort(),z=layout.readShort();
                if(layout.readUnsignedShort()==0)throw new IOException("Cell outside mask");
                coords[i]=((x+64)<<16)|((y+128)<<8)|(z+128);
                int id=in.readUnsignedShort();
                if(id>=size)throw new IOException("Invalid terrain cell");
                natural[i]=(short)id;
            }
            if(layout.read()!=-1||in.read()!=-1)throw new IOException("Trailing terrain data");
        }catch(Exception ex){throw new IllegalStateException("Unreadable restore data",ex);}
    }
    static void move(ServerLevel level,BlockPos pos){
        var old=SnowPlay.stockKey(pos);
        if(!moved.add(old)||!(level.getBlockEntity(old) instanceof SnowDecor.Prop source)
           ||!(level.getBlockEntity(pos) instanceof SnowDecor.Prop target)||source.cache==null||target.cache!=null
           ||source.rig==null||source.rig!=target.rig)throw new IllegalStateException("Broken cache pair "+old+" "+pos);
        var original=new CompoundTag();
        source.cache.save(original,level.registryAccess());
        target.cache=StageCache.read(target,original,level.registryAccess());
        var copy=new CompoundTag();target.cache.save(copy,level.registryAccess());
        if(!original.equals(copy))throw new IllegalStateException("Inventory codec mismatch "+old);
        target.setChanged();
        source.cache=null;source.setChanged();
    }
    static void restore(ServerLevel w){
        if(moved.size()!=30)throw new IllegalStateException("Cache total "+moved.size());
        var v=new BlockPos.MutableBlockPos();
        int applied=0;
        var loose=new ArrayList<BlockPos>();
        for(int i=0;i<coords.length;i++){
            int packed=coords[i], x=(packed>>>16)-64, y=((packed>>8)&255)-128,z=(packed&255)-128;
            v.set(OLD.getX()+x,OLD.getY()+y,OLD.getZ()+z);
            var expected=materials[Short.toUnsignedInt(natural[i])];
            if(w.getBlockState(v)==expected)continue;
            var be=w.getBlockEntity(v);
            if(be instanceof SnowDecor.Prop prop && prop.cache!=null)
                throw new IllegalStateException("Untransferred cache "+v);
            // Generated overhangs have no pending gravity update. Placing gravel by hand schedules one.
            if(expected.getBlock() instanceof net.minecraft.world.level.block.FallingBlock
                && !w.getBlockTicks().hasScheduledTick(v,expected.getBlock()))loose.add(v.immutable());
            if(!w.setBlock(v.immutable(),expected,FLAGS)&&w.getBlockState(v)!=expected)
                throw new IllegalStateException("Could not return "+v+" to "+expected);
            applied++;
        }
        // Limit the cancellation to the new tick created at that exact restored cell.
        int held=0;
        for(var pos:loose)if(net.minecraft.world.level.block.FallingBlock.isFree(w.getBlockState(pos.below()))
                && w.getBlockTicks().hasScheduledTick(pos,w.getBlockState(pos).getBlock())){
            w.getBlockTicks().clearArea(new net.minecraft.world.level.levelgen.structure.BoundingBox(pos));
            held++;
        }
        Theatre.LOG.info("THEATRE RESTORE preserved {} natural overhangs",held);
        Theatre.LOG.info("THEATRE TRANSFER checks={} restored={} stocks={}",coords.length,applied,moved.size());
        coords=null;natural=null;materials=null;moved.clear();
    }
}
