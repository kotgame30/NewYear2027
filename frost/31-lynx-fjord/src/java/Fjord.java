package trace;

import java.io.*;
import java.nio.file.Files;
import java.util.zip.GZIPInputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.LevelResource;

final class Fjord {
    private static <T extends Comparable<T>> BlockState apply(BlockState s, Property<T> p, String value) {
        return s.setValue(p,p.getValue(value).orElseThrow());
    }

    private static BlockState parse(String text) {
        int i=text.indexOf('[');
        var block=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(i<0?text:text.substring(0,i))).orElseThrow();
        var state=block.defaultBlockState();
        if(i>=0) for(String kv:text.substring(i+1,text.length()-1).split(",")) {
            var pair=kv.split("=");
            state=apply(state,block.getStateDefinition().getProperty(pair[0]),pair[1]);
        }
        return state;
    }

    static void install(ServerLevel level,Trace.Progress data) {
        if(!Boolean.getBoolean("frost.fjord") || !Boolean.getBoolean("frost.snowTheatre") ||
           !Files.isRegularFile(level.getServer().getWorldPath(LevelResource.ROOT).resolve("fjord.campaign"))) return;
        if(data.flags.containsKey("fjord_v1")) {
            com.mojang.logging.LogUtils.getLogger().info("FJORD existing campaign");
            return;
        }
        try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(Fjord.class.getResourceAsStream("/fjord.rle.gz"))))) {
            if(in.readInt()!=0x4c595831) throw new IOException("Unknown plan");
            var palette=new BlockState[in.readUnsignedShort()];
            for(int i=0;i<palette.length;i++) palette[i]=parse(in.readUTF());
            int count=in.readUnsignedShort(),changed=0;
            var pos=new BlockPos.MutableBlockPos();
            for(int i=0;i<count;i++) {
                int x=in.readShort(),z=in.readShort(),runs=in.readInt();
                if(x<230||x>270||z< -26||z>10||runs<0||runs>53248) throw new IOException("Invalid chunk");
                var chunk=level.getChunk(x,z);
                for(var at:java.util.Set.copyOf(chunk.getBlockEntitiesPos())) chunk.getBlockEntity(at);
                for(int r=0;r<runs;r++) {
                    int start=in.readUnsignedShort(),end=start+in.readUnsignedShort();
                    var state=palette[in.readUnsignedShort()];
                    if(end>53248) throw new IOException("Invalid run");
                    for(int k=start;k<end;k++) {
                        pos.set((x<<4)+((k/208)&15),32+k%208,(z<<4)+(k/3328));
                        var old=chunk.getBlockState(pos);
                        if(old==state) continue;
                        // Resolve pending worldgen NBT while its original block is still present.
                        if(old.hasBlockEntity()) chunk.getBlockEntity(pos);
                        chunk.setBlockState(pos,state,false);
                        changed++;
                    }
                }
            }
            if(in.read()!=-1) throw new IOException("Trailing data");
            data.flags.put("fjord_v1",1);
            data.setDirty();
            com.mojang.logging.LogUtils.getLogger().info("FJORD installed {} chunks {} blocks",count,changed);
        } catch(IOException ex) {throw new UncheckedIOException(ex);}
    }
}
