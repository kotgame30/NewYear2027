package groundwork;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

record Settings(int coinOdds,List<Offer> offers,int interval,int warning,int limit,int minimum,
                int prize,int combatDelay,int cooldown,int shield,boolean reducedDebugInfo,boolean startInLobby,
                int fireworkPercent,Winter winter,Wild wild,LuckyTable outcomes,int luckWarning) {
    record Wild(int interval,int limit,int extra,int newExtra,int gun,int pactTime,int cooldown,int reveal) {}
    record Offer(int price,ItemStack item) {}
    record Winter(int interval,int duration,int minimum,int maxDistance,int radius,int zone,int window,
                  int bagWeight,int lightsWeight,int rushWeight,int bagCoins,int lightsCoins,int rushCoins) {}

    static Settings load(Path file) throws IOException {
        var properties=new Properties();
        try(var bundled=Settings.class.getResourceAsStream("/lucky-integrated.properties")){
            if(bundled==null)throw new IOException("Missing default settings");
            byte[] defaults=bundled.readAllBytes();
            properties.load(new InputStreamReader(new ByteArrayInputStream(defaults),StandardCharsets.UTF_8));
            if(Files.notExists(file)){
                Files.createDirectories(file.getParent());
                Files.write(file,defaults,StandardOpenOption.CREATE_NEW);
            }
        }
        var custom=new Properties();
        try(var reader=Files.newBufferedReader(file)){custom.load(reader);}
        // An explicitly listed assortment replaces the defaults.
        if(custom.stringPropertyNames().stream().anyMatch(k->k.startsWith("offer.")))
            properties.keySet().removeIf(k->k.toString().startsWith("offer."));
        properties.putAll(custom);
        var offers=properties.stringPropertyNames().stream().filter(k->k.startsWith("offer.")).sorted()
            .map(key->offer(properties.getProperty(key))).toList();
        if(offers.isEmpty()||offers.size()>7)throw new IllegalArgumentException("Expected 1–7 offers");
        return new Settings(number(properties,"coin.per-thousand",0,1000),offers,
            number(properties,"event.interval-seconds",0,86400),number(properties,"event.warning-seconds",1,300),
            number(properties,"event.limit-seconds",10,600),number(properties,"event.minimum-players",2,12),
            number(properties,"event.coins",0,3),number(properties,"event.combat-delay-seconds",0,600),
            number(properties,"recovery.cooldown-seconds",0,86400),number(properties,"recovery.shield-seconds",0,120),
            flag(properties,"world.reduced-debug-info"),flag(properties,"session.start-in-lobby"),
            number(properties,"firework.percent",0,100),
            new Winter(number(properties,"winter.interval-seconds",0,86400),
                number(properties,"winter.duration-seconds",10,3600),number(properties,"winter.minimum-players",1,12),
                number(properties,"winter.max-distance",300,1300),number(properties,"winter.search-radius",3,16),
                number(properties,"winter.rush-radius",50,350),number(properties,"winter.lights.window-seconds",5,120),
                number(properties,"winter.bag.weight",0,100),number(properties,"winter.lights.weight",0,100),
                number(properties,"winter.rush.weight",0,100),number(properties,"winter.bag.coins",1,3),
                number(properties,"winter.lights.coins",1,3),number(properties,"winter.rush.coins",1,3)),
            new Wild(number(properties,"wild.interval-seconds",0,7200),number(properties,"wild.world-limit",0,512),
                number(properties,"wild.original-bonus-percent",0,100),number(properties,"wild.new-bonus-percent",0,100),
                number(properties,"wild.gun-percent",0,100),
                number(properties,"pact.duration-seconds",60,3600),number(properties,"pact.cooldown-seconds",0,7200),
                number(properties,"pact.glow-seconds",10,180)),
            LuckyTable.load(properties,id->{
                var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
                return item==Items.AIR ? 0 : new ItemStack(item).getMaxStackSize();
            }),number(properties,"lucky.warning-seconds",4,15));
    }

    private static boolean flag(Properties properties,String key) {
        return switch (properties.getProperty(key).trim()) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException("Expected true or false: "+key);
        };
    }

    private static Offer offer(String text){
        String[] parts=text.split("\\|",-1);
        if(parts.length<4||parts.length>5||parts[3].isBlank()||parts[3].length()>64)
            throw new IllegalArgumentException("Invalid shop offer");
        var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(parts[1]));
        if(item==Items.AIR)throw new IllegalArgumentException("Unknown item "+parts[1]);
        var stack=new ItemStack(item);
        stack.setCount(range(Integer.parseInt(parts[2]),1,stack.getMaxStackSize(),parts[1]));
        stack.set(DataComponents.CUSTOM_NAME,Component.literal(parts[3]));
        if(parts.length==5){
            String[] effect=parts[4].split(",",-1);
            if(item!=Items.POTION || effect.length!=3)throw new IllegalArgumentException("Effect requires a potion");
            var holder=BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(effect[0])).orElseThrow();
            var buff=new MobEffectInstance(holder,20*range(Integer.parseInt(effect[1]),5,300,"effect duration"),
                range(Integer.parseInt(effect[2]),0,1,"effect amplifier"));
            stack.set(DataComponents.POTION_CONTENTS,new PotionContents(Optional.empty(),Optional.empty(),List.of(buff)));
        }
        return new Offer(range(Integer.parseInt(parts[0]),1,64,"price"),stack);
    }

    private static int number(Properties p,String key,int min,int max){return range(Integer.parseInt(p.getProperty(key)),min,max,key);}
    private static int range(int n,int min,int max,String field){
        if(n<min||n>max)throw new IllegalArgumentException("Out of range: "+field);
        return n;
    }
}
