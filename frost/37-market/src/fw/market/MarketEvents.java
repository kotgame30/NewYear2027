package fw.market;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Server only. No chat, client broadcasts, world positions, party identities or raw item data.
 * Durable facts have stable ids, in contrast to presentation cues, which can be replayed. */
public final class MarketEvents {
    public static final int API=1;
    public record Fact(long sequence,UUID id,UUID operation,int version,String name,UUID actor,String source,
                       String item,int count,String result,int price,int discount) {}
    public record Cue(UUID actor,String source,String action) {}
    public record Terms(String source,String offer,String item,int quantity,int base,int minimum) {}
    /** A pure server-side quote. Coins are for the whole lot, before negotiation.
     * An empty key keeps compatibility with the earlier discount-only hook. */
    public record Benefit(String skill,int coins) {
        public Benefit {
            if(skill==null||skill.length()>96||!skill.isEmpty()&&!SKILL.matcher(skill).matches())
                throw new IllegalArgumentException("Expected a namespaced skill key");
        }
    }
    private static final java.util.regex.Pattern SKILL=java.util.regex.Pattern.compile("[a-z0-9._-]+:[a-z0-9._/-]+");
    /** Optional breakdown of a completed catalogue purchase. The immutable
     * fact still contains the final total, never an unpaid recommendation. */
    public record Pricing(int listed,String skill,int afterSkill,int charged){
        public int skillSavings(){return listed-afterSkill;}
        public int bargainingSavings(){return afterSkill-charged;}
        Pricing charged(int amount){return new Pricing(listed,skill,afterSkill,amount);}
        void store(CompoundTag row){
            if(listed<afterSkill||afterSkill<charged||charged<1)
                throw new IllegalArgumentException("Invalid price breakdown");
            row.putInt("listed",listed);
            row.putInt("afterSkill",afterSkill);
            if(!skill.isEmpty())row.putString("skill",skill);
        }
        static Pricing read(CompoundTag row,int price){
            int base=row.getInt("listed"),net=row.getInt("afterSkill");
            if(base<net||net<price||price<1)return null;
            return new Pricing(base,row.getString("skill"),net,price);
        }
    }
    /** Server only. No re-evaluation at current rates, including after a restart. */
    public static Optional<Pricing> pricing(MinecraftServer server,UUID fact){
        guard(server);
        if(fact==null)return Optional.empty();
        var root=Ledger.data();
        long n=root.getCompound("eventIds").getLong(fact.toString());
        if(n<1)return Optional.empty();
        var row=root.getCompound("events").getCompound(Long.toString(n));
        if(!row.hasUUID("event")||!fact.equals(row.getUUID("event")))return Optional.empty();
        return Optional.ofNullable(Pricing.read(row,row.getInt("price")));
    }
    public interface Conditions {
        default boolean phase(String key){return key.isEmpty();}
        default boolean flag(String key){return key.isEmpty();}
        default boolean access(UUID actor,String key){return key.isEmpty();}
        default long clock(UUID actor,String key){return key.isEmpty()?Ledger.now():-1;}
        default boolean personal(UUID actor,String key){return false;}
        default boolean service(UUID actor,String key){return true;}
        default int discount(UUID actor,Terms terms){return 0;}
        default Benefit benefit(UUID actor,Terms terms){return new Benefit("",discount(actor,terms));}
    }
    private static final Conditions NEUTRAL=new Conditions(){};
    private static Conditions conditions=NEUTRAL;
    private static final Map<String,Consumer<Fact>> taps=new LinkedHashMap<>();
    private static final Map<String,Consumer<Cue>> direction=new LinkedHashMap<>();
    private static MinecraftServer owner;
    private static boolean delivering;
    private static long cursor;
    private MarketEvents(){}
    static void start(MinecraftServer server){owner=server;cursor=Ledger.data().getLong("eventIndex");}
    static void stop(){Freight.stop();conditions=NEUTRAL;taps.clear();direction.clear();owner=null;delivering=false;}
    private static void guard(MinecraftServer server){
        if(owner==null||owner!=server||!server.isSameThread())throw new IllegalStateException("Inactive market");
    }
    /**
     * API 1, additive. A clock owned by the season calls again on load and
     * when the window changes. Never pass a player, coordinates or secrets.
     * Same event, stage and positive batch is idempotent. Higher numbers
     * supersede older ones in that stream. Repeat only a deferred call.
     * Results are open, ready, closed, stale or deferred.
     */
    public static String urgent(MinecraftServer server,String event,String stage,long batch,boolean open){
        if(server==null||owner!=server||!server.isSameThread()||delivering||!Ledger.live(server))return "deferred";
        return Freight.signal(event,stage,batch,open);
    }
    /** Register a unique named observer; the consumer persists its own progress by Fact.id. */
    public static void listen(MinecraftServer server,String module,Consumer<Fact> listener){
        guard(server);taps.put(module,Objects.requireNonNull(listener));
    }
    public static void cues(MinecraftServer server,String module,Consumer<Cue> listener){
        guard(server);direction.put(module,Objects.requireNonNull(listener));
    }
    public static void rules(MinecraftServer server,Conditions gate){guard(server);conditions=Objects.requireNonNull(gate);}
    public static List<Fact> since(MinecraftServer server,long previous,int limit){
        guard(server);
        var root=Ledger.data();var facts=root.getCompound("events");
        List<Fact> result=new ArrayList<>();
        if(previous<0||limit<1||limit>256)return List.of();
        for(long i=previous;i<root.getLong("eventIndex")&&result.size()<limit;){
            String key=String.valueOf(++i);
            if(facts.contains(key))result.add(decode(i,facts.getCompound(key)));
        }
        return List.copyOf(result);
    }
    static void cue(ServerPlayer p,String source,String name){
        try{Settlement.listen(p,source,name);}
        catch(RuntimeException bad){System.err.println("[FrostMarket] Optional performance skipped: "+name);}
        if(direction.isEmpty())return;
        var cue=new Cue(p.getUUID(),source,name);
        for(var listener:List.copyOf(direction.values()))try{listener.accept(cue);}
        catch(RuntimeException bad){System.err.println("[FrostMarket] Cue subscriber failed: "+name);}
    }
    static boolean allowed(ServerPlayer p,String phase,String flag,String access,String clock,long from,long until){
        try{
            var who=p.getUUID();
            long time=conditions.clock(who,clock);
            return time>=from&&(until==0||time<until)&&conditions.phase(phase)&&conditions.flag(flag)&&conditions.access(who,access);
        }catch(RuntimeException unavailable){return false;}
    }
    static boolean service(ServerPlayer p,String key){
        try{return conditions.service(p.getUUID(),key);}
        catch(RuntimeException unavailable){return false;}
    }
    static boolean personal(ServerPlayer p,String key){
        try{return conditions.personal(p.getUUID(),key);}
        catch(RuntimeException unavailable){return true;}
    }
    static Pricing quote(ServerPlayer p,String source,String offer,String item,int quantity,int base,int minimum){
        var terms=new Terms(source,offer,item,quantity,base,minimum);
        try{
            var pick=conditions.benefit(p.getUUID(),terms);
            if(pick!=null&&pick.coins()>0&&minimum<base){
                int net=base-Math.min(pick.coins(),base-minimum);
                return new Pricing(base,pick.skill(),net,net);
            }
        }catch(RuntimeException unavailable){/* optional integration */}
        return new Pricing(base,"",base,base);
    }
    static int cost(ServerPlayer p,String source,String offer,String item,int quantity,int base,int minimum){
        return quote(p,source,offer,item,quantity,base,minimum).charged();
    }
    static void record(CompoundTag root,UUID operation,UUID actor,String name,String source,String item,int count,
                       String result,int price,int discount){
        record(root,operation,actor,name,source,item,count,result,price,discount,null);
    }
    static void record(CompoundTag root,UUID operation,UUID actor,String name,String source,String item,int count,
                       String result,int price,int discount,Pricing pricing){
        if(operation==null||actor==null||count<0||!name.matches("[a-z0-9._/-]{1,60}")||
            !source.matches("[a-z0-9._/-]{1,64}")||!item.matches("[a-z0-9.:_@/-]{0,192}"))
            throw new IllegalArgumentException("Invalid market fact");
        UUID event=UUID.nameUUIDFromBytes((operation+"/"+name+"/"+actor).getBytes(StandardCharsets.UTF_8));
        var ids=root.getCompound("eventIds");if(ids.contains(event.toString()))return;
        long n=Math.addExact(root.getLong("eventIndex"),1);
        CompoundTag tag=new CompoundTag();
        tag.putUUID("event",event);tag.putUUID("operation",operation);tag.putUUID("actor",actor);
        tag.putString("name","frostmarket:"+name);tag.putString("source",source);
        tag.putString("item",item);tag.putInt("count",count);tag.putString("result",result);
        tag.putInt("price",price);tag.putInt("discount",discount);tag.putInt("version",API);
        if(pricing!=null){
            if(price!=pricing.charged()||discount!=pricing.listed()-price)
                throw new IllegalArgumentException("Inconsistent market fact");
            pricing.store(tag);
        }
        var facts=root.getCompound("events");facts.put(Long.toString(n),tag);root.put("events",facts);
        ids.putLong(event.toString(),n);root.put("eventIds",ids);root.putLong("eventIndex",n);
    }
    private static Fact decode(long n,CompoundTag t){
        return new Fact(n,t.getUUID("event"),t.getUUID("operation"),t.getInt("version"),t.getString("name"),t.getUUID("actor"),
            t.getString("source"),t.getString("item"),t.getInt("count"),t.getString("result"),t.getInt("price"),t.getInt("discount"));
    }
    static void deliver(long previous){
        if(delivering||owner==null)return;
        delivering=true;
        try{
            cursor=Math.max(cursor,previous);
            while(cursor<Ledger.data().getLong("eventIndex")){
                long i=++cursor;
                if(taps.isEmpty())continue;
                var fact=decode(i,Ledger.data().getCompound("events").getCompound(Long.toString(i)));
                for(var tap:List.copyOf(taps.values()))try{tap.accept(fact);}
                catch(RuntimeException bad){System.err.println("[FrostMarket] Observer failed at "+i);}
            }
        }finally{delivering=false;}
    }
}
