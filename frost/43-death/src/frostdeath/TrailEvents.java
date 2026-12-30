package frostdeath;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

/** Server only. No raw item data, routes, player names or customer prices. Consumers deduplicate by Fact.id. */
public final class TrailEvents {
    private TrailEvents(){}
    public static final int API=1;
    public record Identity(UUID instance,UUID owner,long revision){}
    public record Context(String phase, Set<String> flags, long campaignTicks, long personalTicks) {
        public Context{flags=Set.copyOf(flags);}
    }
    public interface Scenario {
        default boolean personal(ItemStack copy){return false;}
        default Optional<Identity> legend(ItemStack copy){return Optional.empty();}
        default String phase(){return "";}
        default Set<String> flags(){return Set.of();}
        /** Applies to new commercial proposals only. Never a gate on existing rights. */
        default boolean offer(UUID player,String service,Context context){return true;}
    }
    public record Fact(int version,UUID id,UUID operation,UUID source,UUID actor,String name,String kind,
                       String item,int count,String result){}
    private static final Scenario NORMAL=new Scenario(){};
    private static Scenario scenario=NORMAL;
    private static final List<Consumer<Fact>> observers=new ArrayList<>();
    private static Service instance(MinecraftServer server){
        var service=FrostDeath.current;
        if(!server.isSameThread()||service==null||service.server!=server)throw new IllegalStateException("Server thread required");
        return service;
    }
    public static void scenario(MinecraftServer server,Scenario value){
        instance(server);scenario=value==null?NORMAL:value;
    }
    public static AutoCloseable subscribe(MinecraftServer server,Consumer<Fact> observer,boolean history){
        var ledger=instance(server).ledger;
        Objects.requireNonNull(observer);
        if(history){for(var l:ledger.closed())deliver(l,observer,true);for(var l:ledger.all())deliver(l,observer,true);}
        observers.add(observer);
        return ()->{instance(server);observers.remove(observer);};
    }
    static void stop(){observers.clear();scenario=NORMAL;}
    static boolean personal(ItemStack stack){
        if(scenario==NORMAL)return false;
        try{return scenario.personal(stack.copy())||scenario.legend(stack.copy()).isPresent();}
        catch(RuntimeException failure){return true;}
    }
    static boolean offer(Shipping road,UUID id,String service){
        try{return scenario.offer(id,service,new Context(scenario.phase(),scenario.flags(),road.clock.now(),road.clock.personal(id)));}
        catch(RuntimeException failure){return false;}
    }
    private static String kind(Lot l){
        if(Dispatch.raid(l))return "raid";
        if(l.policy.contains("winner"))return "pvp";
        if(l.policy.hasUUID("receipt28"))return "claim";
        return "return";
    }
    static void add(Lot l,UUID op,UUID actor,String name,String item,int count,String result){
        if(actor==null||l.policy.contains("training_owner"))return;
        var list=l.policy.getList("facts28",Tag.TAG_COMPOUND);
        var row=new CompoundTag();
        var operation=op==null?UUID.nameUUIDFromBytes((l.id+"/"+(l.revision+1)).getBytes(StandardCharsets.UTF_8)):op;
        row.putUUID("operation",operation);
        row.putUUID("id",UUID.nameUUIDFromBytes((operation+"/"+l.id+"/"+name+"/"+list.size()).getBytes(StandardCharsets.UTF_8)));
        row.putUUID("actor",actor);row.putString("event",name);row.putString("kind",kind(l));
        row.putString("item",item);row.putInt("quantity",count);row.putString("result",result);
        row.putInt("revision",l.revision+1);list.add(row);l.policy.put("facts28",list);
    }
    static void units(Lot target,Lot source,UUID op,UUID actor,String name,Map<Integer,Integer> items,String result){
        var types=new TreeMap<String,Integer>();
        var t=source.policy.contains("terms")?Dispatch.terms(source):null;
        items.forEach((k,n)->{
            var quote=t==null?null:t.rows().get(k);
            String key=quote==null||quote.free()||quote.special()?"":quote.key();
            if(n>0)types.merge(key,n,Math::addExact);
        });
        types.forEach((key,n)->add(target,op,actor,name,key,n,result));
    }
    static void change(Lot l,String event,UUID actor){
        String name=switch(event){
            case "granted","buyback_ready"->"right.changed";
            case "passed","opened","handoff","handed_back","abandoned","ambush","fallen","hidden","unpaid_drop"->"right.changed";
            case "pickup"->"cargo.picked";
            case "bonus","intercept"->"cargo.intercepted";
            case "vault_take"->"raid.sealed";
            case "timeout","destroyed","unsafe_cache","lost_during_payment","quick_only"->"return.available";
            default->"";
        };
        if(!name.isEmpty())add(l,null,actor==null?l.owner:actor,name,"",0,event);
    }
    static void committed(Lot l){
        for(var observer:List.copyOf(observers))deliver(l,observer,false);
    }
    private static void deliver(Lot l,Consumer<Fact> receiver,boolean history){
        for(var t:l.policy.getList("facts28",Tag.TAG_COMPOUND)){
            var r=(CompoundTag)t;
            if(!history&&r.getInt("revision")!=l.revision)continue;
            try{receiver.accept(new Fact(API,r.getUUID("id"),r.getUUID("operation"),l.root(),r.getUUID("actor"),
                r.getString("event"),r.getString("kind"),r.getString("item"),r.getInt("quantity"),r.getString("result")));}
            catch(RuntimeException ignored){System.err.println("[FrostDeath] Subscriber interrupted. Replay confirmed events by ID.");}
        }
    }
}
