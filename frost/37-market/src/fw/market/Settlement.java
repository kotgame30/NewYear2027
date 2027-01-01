package fw.market;

import com.google.gson.*;
import java.util.*;
import java.io.IOException;
import java.nio.file.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Resident performances are part of a fresh campaign. Each performer is the same Groundwork entity.
 * Only public posture and a nonverbal vocalization reach nearby witnesses.
 * No contract, inventory, customer, receipt or quest data goes on this channel.
 */
public final class Settlement {
    private static final Set<String> CAST=Set.of("beaver","sable","crow","yeti","walrus","grinch");
    private static Set<String> active=Set.of();
    private static boolean sound;
    private static final class Voice {
        long next,important;
        int take;
        String last="";
        final Map<String,Integer> choices=new HashMap<>();
    }
    private static final Map<String,Voice> voices=new HashMap<>();
    private Settlement(){}
    static void configure(Path dir,boolean silent){
        reset();
        if(silent)return;
        var path=dir.resolve("settlement.properties");
        var p=new Properties();
        try{
            if(Files.notExists(path))Files.writeString(path,"""
                # Визуальный слой. После изменения перезапусти мир.
                # false оставляет исходные образы. Счета и задания не меняются.
                enabled=true
                residents=beaver,sable,crow,yeti,walrus,grinch
                sound=true
                """,StandardOpenOption.CREATE_NEW);
            try(var in=Files.newBufferedReader(path)){p.load(in);}
        }catch(IOException|IllegalArgumentException ex){
            System.err.println("[FrostMarket] Original resident art retained. Cannot read settlement.properties.");
            return;
        }
        if(!Boolean.parseBoolean(p.getProperty("enabled","true")))return;
        sound=Boolean.parseBoolean(p.getProperty("sound","true"));
        var cast=new TreeSet<String>();
        for(String id:p.getProperty("residents",String.join(",",CAST)).split(","))
            if(CAST.contains(id.trim()))cast.add(id.trim());
        active=Set.copyOf(cast);
    }
    static void reset(){active=Set.of();voices.clear();sound=false;}
    static boolean sounds(String id){return sound&&active(id);}
    static boolean active(String id){return active.contains(id);}
    static void wardrobe(JsonObject root){
        var a=new JsonArray();active.forEach(a::add);root.add("wardrobe",a);
        root.addProperty("foley",sound);
    }
    /** A local cast list is meaningless without the correct UUID and registered type. */
    public static String actor(Entity actor){
        if(actor==null)return "";
        var r=ShopRole.identify(actor);
        return r==null||!r.resident()||!r.uuid.equals(actor.getUUID())?"":r.face;
    }
    public static void quest(ServerPlayer player,int index){
        if(active.isEmpty())return;
        // A pose after a successful Atlas save. Do not retain, publish or send
        // a quest ID to villagers, clients, or the public economy fact stream.
        try{
            var type=Class.forName("northatlas.QuestDef");
            var list=type.getDeclaredField("ALL");list.setAccessible(true);
            var npc=type.getDeclaredMethod("npc");npc.setAccessible(true);
            var defs=(Object[])list.get(null);
            if(index<0||index>=defs.length)return;
            String role=switch((int)npc.invoke(defs[index])){
                case 0->"grinch";case 1->"yeti";case 2->"crow";
                case 3->"walrus";case 4->"beaver";case 5->"sable";default->"";
            };
            listen(player,role,"delivered");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){
            // The optional performance must never affect the caller's commit.
        }
    }
    public static void barter(ServerPlayer p){
        if(!Boolean.getBoolean("frost.lodge")&&active("crow"))MarketEvents.cue(p,"crow","peck");
    }
    /** Only the dial is shared. No identity of the tester, prices, balances or reward. */
    static void valve(ServerPlayer p,Entity npc,int notch,int reading){
        if(!active("yeti")||!"yeti".equals(actor(npc))||!Market.near(p,npc))return;
        var cue=new JsonObject();cue.addProperty("role","yeti");cue.addProperty("actor",npc.getId());
        var view=new JsonObject();view.add("performance",cue);view.addProperty("tool","flue");
        view.addProperty("notch",notch);view.addProperty("reading",reading);
        String payload=view.toString();
        for(var observer:p.serverLevel().players())if(observer.distanceToSqr(npc)<16*16)Wire.send(observer,payload);
    }
    public static void reel(ServerPlayer p){
        if(!active("walrus"))return;
        var role=ShopRole.values().stream().filter(r->r.face.equals("walrus")).findFirst().orElse(null);
        if(role==null)return;
        var npc=p.serverLevel().getEntity(role.uuid);
        if(npc!=null&&npc.distanceToSqr(p)<256)rig(p,npc,"winch");
    }
    static void provisions(ServerPlayer p,Entity npc,boolean fish){
        if(active("walrus")&&Market.near(p,npc))rig(p,npc,fish?"brine":"rope");
    }
    private static void rig(ServerPlayer p,Entity npc,String tool){
        if(!"walrus".equals(actor(npc)))return;
        var cue=new JsonObject();cue.addProperty("role","walrus");cue.addProperty("actor",npc.getId());
        var view=new JsonObject();view.add("performance",cue);view.addProperty("tool",tool);
        String payload=view.toString();
        for(var observer:p.serverLevel().players())if(observer.distanceToSqr(npc)<14*14)Wire.send(observer,payload);
    }
    static boolean canPause(String role,Entity e){
        if(!active(role)||!role.equals(actor(e)))return false;
        if(e instanceof groundwork.BeaverMiner b&&b.phase()!=0||
           e instanceof groundwork.SableTailor s&&s.scene()!=0)return false;
        var v=voices.get(role);
        return v==null||e.level().getGameTime()>=v.next;
    }
    // Only the person standing at the counter gets the sense of the mumble.
    // Neighbours hear the ordinary greeting, even when there is money waiting.
    private static String greeting(ServerPlayer p,String id,String action){
        if(!action.equals("first_meeting")&&!action.equals("return_visit"))return action;
        if(!action.equals("first_meeting")){
            switch(id){
                case "crow" -> {if(RavenPress.hasProceeds(p))return "sales";}
                case "walrus" -> {if(Lifeline.waiting(p))return "on_line";}
                case "beaver" -> {if(Winch.waiting(p))return "haul";}
                case "grinch" -> {if(Ribbon.hasParcel(p))return "wrapped";}
                case "yeti" -> {
                    String steam=Banya.greeting(p);
                    if(!steam.isEmpty())return steam;
                }
            }
        }
        var held=p.getMainHandItem();
        if(id.equals("crow")&&held.is(net.minecraft.world.item.Items.AMETHYST_SHARD))return "stone";
        if(id.equals("sable")&&Legacy.hasPack(p))return "fitted";
        if(id.equals("yeti")&&p.getTicksFrozen()>0)return "chill";
        if(id.equals("walrus")&&p.isInWaterOrRain())return "wet";
        if(id.equals("beaver")&&held.is(net.minecraft.world.item.Items.CHARCOAL))return "coal";
        if(action.equals("first_meeting"))return action;
        if(p.serverLevel().isNight())return "night";
        return switch((int)Math.floorMod(Shops.active()+Math.floorDiv(Ledger.now(),2400),3L)){
            case 1->"back_a";
            case 2->"back_b";
            default->action;
        };
    }
    static void listen(ServerPlayer who,String source,String action){
        if(!active(source)||SiteBook.locked(source))return;
        var level=who.serverLevel();
        ShopRole role=null;
        for(var r:ShopRole.values())if(r.face.equals(source)){role=r;break;}
        if(role==null)return;
        var e=level.getEntity(role.uuid);
        if(e==null||!e.isAlive()||e.distanceToSqr(who)>64||!source.equals(actor(e)))return;
        MarketDirection.interrupt(source);
        if(action.equals("mesh")){
            var cue=new JsonObject();cue.addProperty("role",source);cue.addProperty("actor",e.getId());
            var view=new JsonObject();view.add("performance",cue);view.addProperty("tool","switch");
            Wire.send(who,view.toString());return;
        }
        var word=switch(action){
            case "first_meeting","return_visit" -> "hello";
            case "completed","packed","delivered","peck" -> "done";
            case "accept","run","approved" -> "yes";
            case "doubt","service","measure" -> "think";
            case "decline","denied","changed" -> "no";
            default -> "";
        };
        if(word.isEmpty())return;
        long t=level.getGameTime();
        var voice=voices.computeIfAbsent(source,k->new Voice());
        boolean heavy=switch(action){
            case "first_meeting","return_visit","service" -> false;
            default -> true;
        };
        // First-cut reactions can interrupt a greeting. A repeated click may
        // change the private caption but never starts an overlapping voice.
        boolean perform=t>=voice.next||heavy&&t>=voice.important&&!voice.last.equals(action);
        int variant=voice.choices.getOrDefault(word,1);
        if(perform){
            if(voice.choices.containsKey(word))variant=3-variant;
            voice.choices.put(word,variant);
            voice.next=t+(heavy?36:62);voice.important=t+(heavy?22:8);
            voice.last=action;voice.take++;
        }
        var cue=new JsonObject();cue.addProperty("role",source);cue.addProperty("actor",e.getId());
        double dx=who.getX()-e.getX(),dz=who.getZ()-e.getZ();
        double bearing=Math.toDegrees(Math.atan2(-dx,dz))-e.getYRot();
        // Five coarse directions suffice. No spectator needs the visitor's identity.
        cue.addProperty("glance",Math.clamp(Math.round(net.minecraft.util.Mth.wrapDegrees(bearing)/26),-2,2));
        cue.addProperty("take",voice.take);cue.addProperty("word",word+variant);
        for(var observer:level.players()){
            boolean customer=observer==who;
            if(!customer&&(!perform||observer.distanceToSqr(e)>16*16||observer.isSpectator()))continue;
            var view=new JsonObject();view.add("performance",cue);
            view.addProperty("play",perform);
            if(source.equals("grinch")&&action.equals("packed"))view.addProperty("tool","parcel");
            if(customer){
                view.addProperty("meaning",greeting(who,source,action));
                if(source.equals("beaver")&&action.equals("run"))view.addProperty("tool","drive");
                if(source.equals("sable")&&action.equals("completed")&&e instanceof groundwork.SableTailor tailor)
                    view.addProperty("tool",tailor.presenting()?"trim":"needle");
            }
            Wire.send(observer,view.toString());
        }
    }
}
