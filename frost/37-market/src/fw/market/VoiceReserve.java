package fw.market;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** A list of voice slots held out of ordinary visits. No story engine or script in this module. */
final class VoiceReserve {
    static final String DEFAULT="nobody,look_around,dangerous,pickup,phone_glitch";
    private static Set<String> held=Set.of();
    // An alternate take and an excerpt of an assembled conversation count as
    // uses of the same line. Never consume a held cue through another key.
    private static final Map<String,Set<String>> contains=Map.of(
        "horn_pair",Set.of("horn","office"),
        "horn_full",Set.of("horn_pair","office","horn","call_back"),
        "apology_scene",Set.of("apology_full","apology_one","teacher","problem","no","know_half"),
        "apology_full",Set.of("apology_one","no","know_half"),
        "car_radio_scene",Set.of("friend"));
    static void configure(Path dir){
        var file=dir.resolve("foma-reserve.properties");
        var p=new Properties();
        try{
            if(Files.notExists(file))Files.writeString(file,"""
                # true отделяет перечисленные реплики от обычных встреч, включая составные дубли.
                # Это не запускает постановки. Для обычной игры со всем банком укажите false.
                enabled=false
                slots="""+DEFAULT+"\n",StandardOpenOption.CREATE_NEW);
            try(var in=Files.newBufferedReader(file)){p.load(in);}
        }catch(IOException|IllegalArgumentException ex){
            System.err.println("[FrostMarket] Cannot read optional voice slots. Standard voice bank active.");
            held=Set.of();return;
        }
        if(!Boolean.parseBoolean(p.getProperty("enabled","false").strip())){held=Set.of();return;}
        var ids=new TreeSet<String>();
        for(var part:p.getProperty("slots",DEFAULT).split(",")){
            String key=VoiceClip.base(part.strip());
            if(!key.isEmpty()&&VoiceClip.ALL.containsKey(key)&&!VoiceClip.effect(key)&&!VoiceClip.music(key))ids.add(key);
        }
        held=Set.copyOf(ids);
    }
    static Set<String> slots(){return held;}
    static boolean held(String key){
        if(held.isEmpty())return false;
        String id=VoiceClip.base(key);
        if(held.contains(id))return true;
        var components=contains.getOrDefault(id,Set.of());
        for(var k:held)if(components.contains(k)||contains.getOrDefault(k,Set.of()).contains(id))return true;
        return false;
    }
}
