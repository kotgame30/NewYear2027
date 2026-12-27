package northatlas;

import com.google.gson.*;
import java.util.*;
import java.util.zip.*;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import net.neoforged.fml.loading.FMLPaths;
import static java.nio.charset.StandardCharsets.UTF_8;

public final class CombatPack {
    private static boolean ready;
    private static final String PREFIX="assets/tacz/custom/tacz_default_gun/";
    private static String hash(Path p)throws Exception{
        var md=MessageDigest.getInstance("SHA-256");
        try(var stream=new DigestInputStream(Files.newInputStream(p),md)){
            stream.transferTo(OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(md.digest());
    }
    private static void edit(JsonObject obj,JsonObject patch){
        for(var e:patch.entrySet()){
            var v=e.getValue();
            if(v.isJsonObject())edit(obj.getAsJsonObject(e.getKey()),v.getAsJsonObject());
            else obj.add(e.getKey(),v);
        }
    }
    private static byte[] tune(String key,byte[] raw,JsonObject rules){
        if(key.equals("assets/tacz/animations/glock_17.animation.json"))
            return new String(raw,UTF_8).replace("\"p24_pi_golf17_stockskel_raise\"","\"tacz:glock_17/glock17_draw\"").getBytes(UTF_8);
        var patches=rules.getAsJsonObject("patches");
        if(!patches.has(key))return raw;
        var obj=JsonParser.parseString(new String(raw,UTF_8).replaceAll("(?m)\\s*//.*$","")).getAsJsonObject();
        var patch=patches.getAsJsonObject(key);
        if(patch.has("tabs")){
            var tabs=new JsonArray();
            for(var item:obj.getAsJsonArray("tabs")){
                var tab=item.getAsJsonObject();
                String id=tab.get("id").getAsString();
                if(patch.getAsJsonObject("tabs").has(id)){
                    edit(tab,patch.getAsJsonObject("tabs").getAsJsonObject(id));
                    tabs.add(tab);
                }
            }
            if(tabs.size()!=3)throw new IllegalStateException(key);
            obj.add("tabs",tabs);
            patch.remove("tabs");
        }
        edit(obj,patch);
        return obj.toString().getBytes(UTF_8);
    }
    private static void verify(Path pack,JsonObject files)throws Exception{
        try(var paths=Files.walk(pack)){
            if(paths.filter(Files::isRegularFile).count()!=files.size())throw new IOException("Unexpected TaCZ files");
        }
        for(var e:files.entrySet()){
            Path p=pack.resolve(e.getKey());
            if(!hash(p).equals(e.getValue().getAsString()))throw new IOException("TaCZ mismatch: "+p);
        }
    }
    public static synchronized void prepare(){
        if(ready)return;
        try(var in=CombatPack.class.getResourceAsStream("/northatlas/combat.json")){
            var rules=JsonParser.parseReader(new InputStreamReader(in,UTF_8)).getAsJsonObject();
            Path home=FMLPaths.GAMEDIR.get(),dir=home.resolve("tacz"),pack=dir.resolve("tacz_default_gun");
            Files.createDirectories(dir);
            if(Files.isSymbolicLink(dir)||Files.isSymbolicLink(pack))throw new IOException("Linked gun pack");
            Path marker=dir.resolve("frost-0916.json");
            if(Files.exists(pack)){
                var saved=JsonParser.parseString(Files.readString(marker)).getAsJsonObject();
                verify(pack,saved);
                System.out.println("FROST 0916 verified arsenal: Glock 17 / SKS / M870");
            }else{
                Path jar=home.resolve("mods").resolve(rules.get("jar").getAsString());
                if(!hash(jar).equals(rules.get("sha256").getAsString()))throw new IOException("Unexpected TaCZ version");
                Path tmp=Files.createTempDirectory(dir,"fw-");
                var files=new JsonObject();
                try(var z=new ZipFile(jar.toFile())){
                    for(var item:rules.getAsJsonArray("keep")){
                        String name=item.getAsString();
                        Path path=tmp.resolve(name).normalize();
                        if(!path.startsWith(tmp))throw new IOException(name);
                        Files.createDirectories(path.getParent());
                        try(var raw=z.getInputStream(z.getEntry(PREFIX+name))){
                            Files.write(path,tune(name,raw.readAllBytes(),rules),StandardOpenOption.CREATE_NEW);
                        }
                        files.addProperty(name,hash(path));
                    }
                }
                Files.writeString(marker,files.toString());
                Files.move(tmp,pack);
                System.out.println("FROST 0916 created arsenal: Glock 17 / SKS / M870");
            }
            ready=true;
        }catch(Exception e){throw new IllegalStateException("FROST WAR 0.9.16 requires a fresh profile with the original TaCZ jar",e);}
    }
}
