package frostdeath;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.neoforged.fml.loading.FMLPaths;

/** Survival preset. Durations become active ticks at the boundary, never milliseconds. */
record Rules(int priority,int interception,int bonuses,int buyback,int reconnect,int combat,int bags,
             int secondSlow,int thirdSlow,int food,int aid,int ammo,int coins,int quickShare,
             int repeatWindow,int secondKill,int furtherKill,int contest,int retention,
             int wornAt,int discount,int enchantStep,int enchantExtra, Set<String> serial,boolean sks,int workBase,int workUnit,
             int openTicks,int pocketCoins,int deliveryCoins,int pledgeShare,int pledgePerCargo,boolean oneTrophy,
             int shelterTicks,int shelterRadius,int tipTicks,int tipCount,int tipCoins) {
    static Rules load()throws IOException {
        var path=FMLPaths.CONFIGDIR.get().resolve("frostdeath/route.properties");
        Files.createDirectories(path.getParent());
        if(Files.notExists(path))try(var src=Rules.class.getResourceAsStream("/route.properties")){
            Files.copy(Objects.requireNonNull(src),path);
        }
        try(var r=Files.newBufferedReader(path,StandardCharsets.UTF_8)){
            return parse(r);
        }catch(IllegalArgumentException ex){throw new IOException(path+" | "+ex.getMessage(),ex);}
    }
    static Rules standard(){
        try(var r=new InputStreamReader(Objects.requireNonNull(Rules.class.getResourceAsStream("/route.properties")),StandardCharsets.UTF_8)){
            return parse(r);
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    static Rules parse(Reader file)throws IOException{
        var v=new Properties(){
            @Override public synchronized Object put(Object key,Object val){
                if(containsKey(key))throw new IllegalArgumentException("Duplicate "+key);
                return super.put(key,val);
            }
            int n(String k,int lo,int hi){
                String s=(String)remove(k);
                if(s==null||!s.matches("[0-9]{1,7}"))throw new IllegalArgumentException("Bad "+k);
                int x=Integer.parseInt(s);
                if(x<lo||x>hi)throw new IllegalArgumentException(k+" must be in "+lo+".."+hi);
                return x;
            }
            int time(String k,int lo,int hi){return 20*n(k,lo,hi);}
        };
        v.load(file);
        v.putIfAbsent("cheapSeries","create:shaft,create:cogwheel,create:large_cogwheel,create:fluid_pipe");
        v.putIfAbsent("sksMagazine","0");
        v.putIfAbsent("workBase","30");
        v.putIfAbsent("workUnit","10");
        v.putIfAbsent("openSeconds","30");v.putIfAbsent("pocketCoins","4");v.putIfAbsent("deliveryCoins","20");
        v.putIfAbsent("pledgeShare","20");v.putIfAbsent("pledgePerCargo","50");v.putIfAbsent("oneTrophy","1");
        v.putIfAbsent("shelterSeconds","20");v.putIfAbsent("shelterRadius","12");
        v.putIfAbsent("tipSeconds","60");v.putIfAbsent("tipCount","2");v.putIfAbsent("tipCoins","1");
        var series=new LinkedHashSet<String>();
        for(String key:((String)v.remove("cheapSeries")).split(",")){
            if(key.isBlank())continue;
            if(!key.strip().matches("[a-z0-9_]+:[a-z0-9_./-]+")||!series.add(key.strip()))
                throw new IllegalArgumentException("Invalid cheapSeries entry");
        }
        Rules r=new Rules(v.time("priority",1,3600),v.time("intercept",0,3600),v.n("intercepts",0,3),
            v.time("buyback",14400,604800),v.time("reconnect",5,600),v.time("combat",1,300),v.n("bags",1,3),
            v.n("secondSlowPercent",0,50),v.n("thirdSlowPercent",0,65),v.n("food",0,64),v.n("aid",0,32),
            v.n("ammo",0,99),v.n("coins",0,512),v.n("quickShare",0,100),v.time("repeatWindow",60,86400),
            v.n("secondKill",1,100),v.n("furtherKill",1,100),v.time("contest",10,3600),v.time("retention",60,86400),
            v.n("wornAt",0,90),v.n("wearDiscount",0,2),v.n("enchantStep",1,20),v.n("enchantExtra",1,4),Set.copyOf(series),
            v.n("sksMagazine",0,1)==1,v.n("workBase",1,300),v.n("workUnit",1,120),
            v.time("openSeconds",0,300),v.n("pocketCoins",0,4),v.n("deliveryCoins",0,20),
            v.n("pledgeShare",0,20),v.n("pledgePerCargo",0,50),v.n("oneTrophy",0,1)==1,
            v.time("shelterSeconds",5,90),v.n("shelterRadius",3,24),v.time("tipSeconds",30,180),
            v.n("tipCount",0,3),v.n("tipCoins",1,5));
        if(!v.isEmpty()||r.retention<=r.contest||r.secondSlow>r.thirdSlow||r.furtherKill>r.secondKill)
            throw new IllegalArgumentException("Invalid route settings "+v.keySet());
        return r;
    }
}
