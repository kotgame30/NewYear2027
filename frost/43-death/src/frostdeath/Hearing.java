package frostdeath;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.world.level.storage.LevelResource;

import static frostdeath.Repertoire.*;

/** Cosmetic history is separate from rights, cash and placement. If unreadable it
 * disables chatter for this session instead of discarding the season or any item. */
final class Hearing {
    private static void writeSet(CompoundTag row,String name,Collection<?> values){
        var tags=new ListTag();
        for(Object value:values)tags.add(StringTag.valueOf(value.toString()));
        row.put(name,tags);
    }
    private static CompoundTag save(Heard heard){
        var row=new CompoundTag();
        row.putLong("until",heard.cooldown);
        writeSet(row,"last",heard.recent);writeSet(row,"long",new TreeSet<>(heard.stories));
        var n=new CompoundTag();
        heard.counts.forEach(n::putInt);row.put("plays",n);
        return row;
    }
    private static void load(CompoundTag row,Heard heard){
        heard.cooldown=row.getLong("until");
        for(Tag item:row.getList("last",Tag.TAG_STRING)){
            if(heard.recent.size()>=24)heard.recent.removeFirst();
            heard.recent.addLast(item.getAsString());
        }
        for(Tag item:row.getList("long",Tag.TAG_STRING))heard.stories.add(item.getAsString());
        var counts=row.getCompound("plays");
        for(String id:counts.getAllKeys())heard.counts.put(id,counts.getInt(id));
    }
    static void persist(Repertoire b,Path file) throws IOException {
        var tag=new CompoundTag();
        tag.putInt("v",1);
        tag.putLong("shift",b.nextStory);
        tag.putBoolean("together",b.dinner);
        tag.put("garage",save(b.room));
        var players=new CompoundTag();
        b.audience.forEach((id,m)->players.put(id.toString(),save(m)));
        tag.put("ears",players);
        writeSet(tag,"played",new TreeSet<>(b.settled));
        writeSet(tag,"quiet",new TreeSet<>(b.muted));
        Integrity.atomic(file,tag);
    }
    static Repertoire restore(Path file,Path settings) throws IOException {
        var b=new Repertoire();
        if(Files.exists(file)){
            var tag=Integrity.read(file);
            if(tag.getInt("v")!=1||!tag.contains("garage")||!tag.contains("ears"))
                throw new IOException("Unknown garage speech data");
            b.nextStory=tag.getLong("shift");b.dinner=tag.getBoolean("together");
            load(tag.getCompound("garage"),b.room);
            var players=tag.getCompound("ears");
            for(String name:players.getAllKeys())load(players.getCompound(name),b.personal(UUID.fromString(name)));
            for(Tag id:tag.getList("played",Tag.TAG_STRING))b.settled.add(UUID.fromString(id.getAsString()));
            for(Tag id:tag.getList("quiet",Tag.TAG_STRING))b.muted.add(UUID.fromString(id.getAsString()));
        }
        if(Files.exists(settings)){
            Properties p=new Properties();
            try(var in=Files.newBufferedReader(settings,StandardCharsets.UTF_8)){p.load(in);}
            String id=p.getProperty("guest.uuid","").trim();
            if(!id.isEmpty()){
                var uid=UUID.fromString(id);
                if(!uid.toString().equalsIgnoreCase(id)||uid.equals(new UUID(0,0)))throw new IOException("guest.uuid");
                b.guest=uid;
            }
            b.supper=Supper.valueOf(p.getProperty("supper","guest").strip().toUpperCase(Locale.ROOT));
            // The supplied story-only cuts have no automatic route, even with no extra reserve.
            for(String k:p.getProperty("reserve","").split("[,\\s]+"))if(!k.isEmpty()){
                if(!INDEX.containsKey(k))throw new IOException("Unknown reserve");
                b.reserve.add(k);
            }
        }
        return b;
    }
    static Path folder(Shipping road){return road.game.server.getWorldPath(LevelResource.ROOT).resolve("frost-death");}
}
