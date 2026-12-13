package groundwork;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueOutput;

final class SurvivalStore {
    private final Path file;
    private CompoundTag state;

    SurvivalStore(MinecraftServer server) throws IOException {
        file=server.getWorldPath(LevelResource.ROOT).resolve("lucky-integrated.nbt");
        if(Files.notExists(file)){
            state=new CompoundTag();
            state.putInt("format",1);
            commit(state);
        }else{
            state=NbtIo.readCompressed(file,NbtAccounter.create(32L*1024*1024));
            if(state.getIntOr("format",0)!=1)throw new IOException("Unsupported survival journal");
        }
    }

    CompoundTag view(){return state;}
    CompoundTag edit(){return state.copy();}
    void commit(CompoundTag next) throws IOException {write(file,next);state=next;}

    static CompoundTag child(CompoundTag root,String key){
        var tag=root.getCompoundOrEmpty(key);
        root.put(key,tag);
        return tag;
    }

    static CompoundTag snapshot(ServerPlayer p){
        var output=TagValueOutput.createWithContext(ProblemReporter.DISCARDING,p.registryAccess());
        p.saveWithoutId(output);
        return output.buildResult();
    }

    static void persist(MinecraftServer server,ServerPlayer p) throws IOException {
        var directory=server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        write(directory.resolve(p.getStringUUID()+".dat"),snapshot(p));
    }

    private static void write(Path file,CompoundTag data) throws IOException {
        Files.createDirectories(file.getParent());
        Path fresh=Files.createTempFile(file.getParent(),".lucky-",".tmp");
        try {
            NbtIo.writeCompressed(data,fresh);
            try(var channel=FileChannel.open(fresh,StandardOpenOption.WRITE)){channel.force(true);}
            Files.move(fresh,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally {Files.deleteIfExists(fresh);}
    }
}
