package frostfield;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class Stops {
    static final int CATALOGUE=0,VISIT=1,AUDIO=2,TOOLS=3;
    record Stop(int section,String group,String code,String key,String title,String note,
                double x,double y,double z,float yaw,float pitch,String aliases) {
        boolean exhibit(){return section==CATALOGUE;}
        boolean audio(){return section==AUDIO;}
        boolean effect(){return audio() && key.startsWith("device.");}
        boolean theme(){return Set.of("gallery","office","ridge","laundry").contains(key);}
        ResourceLocation sound(){return ResourceLocation.fromNamespaceAndPath("frostbases",effect()?key:"local_scene."+key);}
        String find(){return norm(title+" "+code+" "+group+" "+aliases+" "+key);}
    }
    static String norm(String raw){
        return raw.toLowerCase(Locale.ROOT).replace('ё','е').strip();
    }
    static final List<Stop> ALL=load();
    private static double n(String raw){return Double.parseDouble(raw);}
    private static List<String> file(String path){
        try(var stream=Objects.requireNonNull(Stops.class.getResourceAsStream("/"+path));
            var reader=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
            return reader.lines().filter(line->!line.isBlank()).toList();
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    private static List<Stop> load(){
        var rows=new ArrayList<Stop>();
        for(var line:file(Exercises.ENABLED?"field15.tsv":"field14.tsv")){
            var f=line.split("\\t",-1);
            rows.add(new Stop(f[0].equals("stand")?CATALOGUE:VISIT,f[1],f[2],f[3],f[4],f[5],n(f[6]),n(f[7]),n(f[8]),
                             Float.parseFloat(f[9]),Float.parseFloat(f[10]),f[11]));
        }
        // Only neutral event ids and captions, no source audio in this distribution.
        for(var line:file(Exercises.ENABLED?"field15-sound.tsv":"field14-sound.tsv")){
            var f=line.split("\\t",-1);
            rows.add(new Stop(AUDIO,f[0],switch(f[5]){case "new"->"+";case "old"->"2";default->"М";},
                             f[1],f[2],f[4],0,0,0,0,0,f[3]));
        }
        if(rows.stream().filter(Stop::exhibit).count()!=(Exercises.ENABLED?62:60))throw new IllegalStateException("Display manifest incomplete");
        return List.copyOf(rows);
    }
    static Stop lookup(int section,String key){
        return ALL.stream().filter(s->s.section==section && s.key.equals(key)).findFirst().orElse(null);
    }
    // A code beside an exhibit always points to an actual assembly. Machines
    // without such a station still have their own article in the handbook.
    static Stop example(Stop row){
        if(!row.exhibit())return null;
        if(Exercises.ENABLED){
            String key=switch(row.key()){
                case "core"->"base";
                case "vault"->"secure";
                case "notices"->"board";
                case "bell","trip"->"doorbell";
                case "secret"->"hidden";
                case "hatch","lock","escape"->"locks";
                case "shutter","remote"->"gate";
                case "generator","turbo","wind","solar"->"motors";
                case "cell","meter","crank","bank","lamp"->"handle";
                case "battery","inlet","distributor","cable"->"press";
                case "lens","periscope","decoy_lens","viewer"->"screen";
                case "patrol","beam","horn","dispatch"->"alarm";
                case "watch","geophone","moth","call","sequencer"->"watching";
                case "drop_floor","shove","cut_gate","paint_jet","tines"->"test_"+row.key();
                case "lancer","ratchet","squall","dummy","sentry","snare","torchjet","railgun"->"gun_"+row.key();
                case "blower","damper","duct"->"fan";
                case "grille"->"chamber";
                case "diffuser"->"fog";
                case "sluice","cistern","booster"->"fill";
                case "fabricator","charger"->"solder";
                case "shredder"->"paper";
                case "last_seal"->"seal";
                default->throw new IllegalArgumentException(row.key());
            };
            return Objects.requireNonNull(lookup(VISIT,key),key);
        }
        String id=switch(row.key()){
            case "core"->"base";
            case "vault"->"secure";
            case "notices"->"board";
            case "bell","trip"->"doorbell";
            case "secret"->"hidden";
            case "shutter","remote"->"gate";
            case "generator","battery"->"motors";
            case "crank"->"cranks";
            case "cell","meter","lamp"->"handle";
            case "inlet","distributor","cable"->"press";
            case "lens","periscope","decoy_lens"->"rear";
            case "viewer"->"screen";
            case "patrol","beam","horn"->"alarm";
            case "drop_floor","shove","cut_gate","paint_jet","tines"->"test_"+row.key();
            case "lancer","ratchet","squall"->"gun_"+row.key();
            case "dummy"->"rear_dummy";
            case "blower"->"fan";
            case "grille"->"chamber";
            case "sluice","cistern","booster"->"fill";
            case "fabricator","charger"->"solder";
            case "shredder"->"paper";
            default->"";
        };
        return id.isEmpty()?null:Objects.requireNonNull(lookup(VISIT,id),id);
    }
    static List<String> groups(int section){
        return ALL.stream().filter(s->s.section==section).map(Stop::group).distinct().toList();
    }
}
