package frostbases.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Properties;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.storage.LevelResource;

/** Listener-wide limits survive dimension changes, relogs and resource reloads.
 * Only introductions are specific to a world. No identity, address, location,
 * inventory, sample path or server-side state is written here. */
final class PrivateHistory {
    private final Properties log=new Properties();
    private final Path file;
    private final String world;
    private boolean readable=true;

    private static String key(String text){
        return UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_8)).toString();
    }

    PrivateHistory(Minecraft mc){
        var owner=mc.player.getUUID();
        var local=mc.getSingleplayerServer();
        var host=mc.getCurrentServer();
        String place=local!=null?"save/"+local.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName()
            :host==null?"direct":"host/"+host.ip.toLowerCase(java.util.Locale.ROOT);
        world=key(owner+"/"+place)+".";
        file=mc.gameDirectory.toPath().resolve("config").resolve("frostbases-scenes")
            .resolve(key("listener/"+owner)+".properties");
        try(var in=Files.newInputStream(file)){log.load(in);}
        catch(NoSuchFileException firstVisit){}
        catch(IOException | IllegalArgumentException | SecurityException error){readable=false;}
    }

    private boolean elapsed(String slot,long seconds,long now){
        try{return now-Long.parseLong(log.getProperty(slot,"0"))>=seconds;}
        catch(NumberFormatException e){return false;}
    }

    boolean first(String slot){return readable && !log.containsKey(world+slot);}
    boolean ready(String slot,boolean spontaneous){
        if(TheatreCues.rehearsal())return true;
        long now=System.currentTimeMillis()/1000;
        boolean shared=slot.equals("mishap") || slot.equals("PUFF");
        int gap=switch(slot){
            case "LAUNDRY"->1800; // the only musical joke, always deliberate
            case "BEACONS"->135;
            case "HAT","PUFF","escape","taste"->35;
            case "print","SCAN","stroke","cover"->33;
            default->42;
        };
        return readable && elapsed(slot,gap,now) && (!shared || elapsed("puffAndLaugh",35,now))
            && (!spontaneous || elapsed("recent",4,now) && elapsed("sixth",105,now));
    }

    void mark(String slot,boolean spontaneous,boolean first){
        if(TheatreCues.rehearsal() && !first)return;
        String now=Long.toString(System.currentTimeMillis()/1000);
        if(first)log.setProperty(world+slot,"1");
        if(spontaneous){
            log.setProperty("sixth",log.getProperty("fifth","0"));
            log.setProperty("fifth",log.getProperty("fourth","0"));
            log.setProperty("fourth",log.getProperty("third","0"));
            log.setProperty("third",log.getProperty("second","0"));
            log.setProperty("second",log.getProperty("recent","0"));
            log.setProperty("recent",now);
        }
        log.setProperty(slot,now);
        if(slot.equals("mishap") || slot.equals("PUFF"))log.setProperty("puffAndLaugh",now);
        Path tmp=file.resolveSibling(file.getFileName()+".tmp");
        try{
            Files.createDirectories(file.getParent());
            try(var out=Files.newOutputStream(tmp)){log.store(out,null);}
            try{Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException unavailable){
                Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);
            }
        }catch(IOException | SecurityException unavailable){
            // Preserve the session limits even for read-only profiles.
        }
    }
}
