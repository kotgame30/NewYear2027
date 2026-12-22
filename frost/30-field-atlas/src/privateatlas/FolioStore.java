package privateatlas;

import com.mojang.logging.LogUtils;
import java.util.*;
import java.nio.file.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Owned by a world, never by a player. Unknown versions are kept intact and fail closed. */
final class FolioStore extends SavedData {
    static final int LIMIT=4096;
    private static final String FILE="frost_physical_atlas";
    private static final Factory<FolioStore> FACTORY=new Factory<>(FolioStore::new,FolioStore::load,null);
    final Map<UUID,Folio> volumes=new LinkedHashMap<>();
    final Set<String> imported=new LinkedHashSet<>();
    private CompoundTag unrecognized;
    static FolioStore get(MinecraftServer server){
        var storage=server.overworld().getDataStorage();
        var result=storage.get(FACTORY,FILE);
        if(result!=null)return result;
        // A failed gzip/NBT read can also look like "no saved data" to vanilla. Never create
        // a new writable ledger over an existing unreadable file.
        var path=server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(FILE+".dat");
        result=new FolioStore();
        if(!Files.notExists(path,LinkOption.NOFOLLOW_LINKS)){
            result.unrecognized=new CompoundTag();
            LogUtils.getLogger().error("Atlas storage could not be decoded. Writes disabled. Restore a matching backup.");
        }
        storage.set(FILE,result);
        return result;
    }
    boolean writable(){return unrecognized==null;}
    boolean room(){return writable()&&volumes.size()<LIMIT;}
    void put(UUID id,Folio v){if(writable()){v.revision++;volumes.put(id,v);setDirty();}}
    void remove(UUID id){if(writable()&&volumes.remove(id)!=null)setDirty();}
    private static FolioStore load(CompoundTag t,HolderLookup.Provider ignored){
        var store=new FolioStore();
        try{
            Folio.require(t.contains("format",Tag.TAG_INT)&&(t.getInt("format")==1||t.getInt("format")==2));
            var list=Folio.list(t,"volumes",Tag.TAG_COMPOUND);
            Folio.require(list.size()<=LIMIT);
            for(int i=0;i<list.size();i++){
                var row=list.getCompound(i);var id=row.getUUID("key");
                Folio.require(!id.equals(Folio.NONE)&&store.volumes.put(id,Folio.load(row))==null);
            }
            var log=Folio.list(t,"converted",Tag.TAG_STRING);
            for(int i=0;i<log.size();i++)store.imported.add(log.getString(i));
        }catch(RuntimeException malformed){
            LogUtils.getLogger().error("Atlas storage unreadable, refusing edits. Restore a matching backup.",malformed);
            store.volumes.clear();store.unrecognized=t;
        }
        return store;
    }
    @Override public CompoundTag save(CompoundTag t,HolderLookup.Provider ignored){
        if(!writable())return unrecognized;
        var list=new ListTag();
        volumes.forEach((id,volume)->{var row=volume.save();row.putUUID("key",id);list.add(row);});
        var log=new ListTag();imported.forEach(k->log.add(StringTag.valueOf(k)));
        t.putInt("format",2);t.put("volumes",list);t.put("converted",log);return t;
    }
}
