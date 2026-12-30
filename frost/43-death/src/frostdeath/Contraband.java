package frostdeath;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

/**
 * FrostDeath exchange v1. Server thread only. No raw inventory or price authority on a client.
 * An implementation of Partner belongs in the server's merchant adapter. No dependency in reverse.
 */
public final class Contraband {
    private Contraband(){}
    public static final int API=1;

    public record Site(String key,ResourceLocation dimension,BlockPos desk,AABB safe,BlockPos challenge){
        public Site{
            Objects.requireNonNull(dimension);
            if(!key.matches("[a-z0-9._-]{1,48}")||!safe.contains(desk.getCenter())||safe.contains(challenge.getCenter())||
                safe.getXsize()>60||safe.getYsize()>80||safe.getZsize()>60)throw new IllegalArgumentException("Invalid exchange site");
            desk=desk.immutable();challenge=challenge.immutable();
        }
    }
    public record Access(boolean available,String reason,int combatTicks){}
    public enum Kind { CARGO,RAID,RETURN,BUYBACK,PUBLIC,CLAIM,CONTEST }
    public enum Action { TAKE,SELL,MIXED,REDEEM,WORK,BUY,RESTORE,STOW,APPLY,INTERRUPT,FINISH }
    public enum State {
        READY,OK,HELD,WAITING,DENIED,STALE,EXPIRED,NO_SPACE,OFFLINE,IN_COMBAT,INVALID,REFUSED,UNKNOWN
    }
    public enum Proof { ACCEPTED,REJECTED,PENDING,ABSENT }
    public enum Event { CHANGED,OPEN,WORK_BEGIN,WORK_WAIT,WORK_DONE,WORK_CANCEL,COMMITTED,RELEASED,
                        CHALLENGE,BOUND,INTERRUPTED,EXPIRED }
    public record Card(UUID id,int version,Kind kind,String label,int available,int spent,long left,
                       boolean carrier,boolean legend,Set<Action> actions) {
        public Card {actions=Set.copyOf(actions);}
    }
    /** Only sanitised server prices. The application cannot reconstruct notes or a book from this. */
    public record Product(String key,String label,String grade,int points,int portion,int wear,boolean supply){}
    /** Redemption and public prices are per portion. Fence returns sell coins per sellPortions
     * portions, rounded down once for a whole product. No floating-point currency. */
    public record Price(int sell,int redeem,int publicCost,int sellPortions){
        public Price(int sell,int redeem,int publicCost){this(sell,redeem,publicCost,1);}
        public Price {
            if(sell<0||sellPortions<1||sellPortions>65535||redeem<1||publicCost<1||
                sell>(long)redeem*sellPortions||sell>(long)publicCost*sellPortions||
                redeem>50000||publicCost>50000)throw new IllegalArgumentException("Unsafe quote");
        }
        /** Bound a simulated bid to a real store's cheapest reproducible source.
         * All three arguments refer to physical item counts or whole coins. */
        public Price capped(int portion,int storeCount,int storeCoins){
            if(portion<1||portion>99||storeCount<1||storeCount>65535||storeCoins<0||storeCoins>50000)
                throw new IllegalArgumentException("Invalid reference price");
            int numerator=portion*storeCoins;
            if((long)sell*storeCount<=(long)numerator*sellPortions)return this;
            int a=storeCount,b=numerator;
            while(b!=0){int next=a%b;a=b;b=next;}
            return new Price(numerator/a,redeem,publicCost,storeCount/a);
        }
        public int payout(int portion,int count){
            if(count<0||portion<1)throw new IllegalArgumentException("Invalid quantity");
            return Math.toIntExact((long)sell*count/((long)portion*sellPortions));
        }
        public int needed(int portion,int coins){
            if(portion<1||coins<0||sell==0)throw new IllegalArgumentException("No bid");
            if(coins==0)return 0;
            long units=Math.multiplyExact((long)coins*portion,sellPortions);
            return Math.toIntExact(1+(units-1)/sell);
        }
    }
    public record Line(int id,String icon,String name,String grade,int count,int points,int portion,
                       int family,String reason,String source,Price price,boolean special,boolean locked,
                       boolean ownerFree){}
    public record View(State state,String note,Card card,List<Line> lines) {
        public View {lines=List.copyOf(lines);}
    }
    /** Quantity keys are the server's Line.id scoped to one version. A null basket never means ALL. */
    public record Order(UUID operation,UUID id,int version,Action action,Map<Integer,Integer> items,int contribution){
        public Order{
            Objects.requireNonNull(operation);Objects.requireNonNull(id);Objects.requireNonNull(action);
            items=Map.copyOf(items);
            if(items.size()>256||contribution<0||items.values().stream().anyMatch(n->n<=0||n>65535))
                throw new IllegalArgumentException("Bad request");
        }
        public Order(UUID id,int revision,Action action,Map<Integer,Integer> items){
            this(UUID.randomUUID(),id,revision,action,items,0);
        }
    }
    public record Preview(State state,String note,int spent,int left,int charge,int reward,int work,
                          Map<Integer,Integer> receive,Map<Integer,Integer> sold,Map<Integer,Integer> owner,
                          boolean fits){
        public Preview{receive=Map.copyOf(receive);sold=Map.copyOf(sold);owner=Map.copyOf(owner);}
        static Preview fail(State s,String why){return new Preview(s,why,0,0,0,0,0,Map.of(),Map.of(),Map.of(),false);}
    }
    public record Ticket(UUID operation,UUID actor,Action action,int debit,int credit,int work,String site){}
    public record Result(State state,String note,UUID operation,UUID right,int points,int debit,int credit,int work) {
        static Result fail(State s,String note,UUID op){return new Result(s,note,op,null,0,0,0,0);}
        public boolean committed(){return state==State.OK||state==State.HELD;}
    }
    /** Snapshot of the confirmed distribution in the original View's Line.id space.
     * remaining is the balance at this operation, never an inventory that can be claimed.
     * collectible is live: a right may have been collected since the immutable result. */
    public record Receipt(Result result,UUID lot,Action action,int version,boolean detailed,
                          Map<Integer,Integer> receive,Map<Integer,Integer> sold,
                          Map<Integer,Integer> remaining,boolean collectible){
        public Receipt{
            receive=Map.copyOf(receive);sold=Map.copyOf(sold);remaining=Map.copyOf(remaining);
        }
    }
    public interface Partner {
        Site site();
        boolean available(MinecraftServer server);
        default long combatTicks(ServerPlayer p){return 0;}
        /** Prices for the specified portion. No serials, user content or inventory in this callback. */
        Price quote(Product product);
        /** Only called after a durable reservation. Repeating the same ticket must never charge twice. */
        Proof transact(Ticket ticket);
        /** ABSENT is a final guarantee that no charge was made and cannot appear later. */
        Proof status(Ticket ticket);
        /** Atomic close of unfinished work at the personal deadline. Return ACCEPTED for a final
         * receipt, REJECTED only after cancellation/refund is durable. PENDING quarantines just
         * the disputed units until the service can verify the outcome. */
        default Proof deadline(Ticket ticket){return status(ticket);}
        /** Invalidate and schedule a refresh next tick. Do not trade inside a callback. */
        default void changed(UUID actor,UUID lot,Event event){}
        /** Invalidate the public list without disclosing any private lot or participant. */
        default void shelfChanged(){}
    }
    public interface Desk {
        Access access(ServerPlayer actor);
        List<Card> mine(ServerPlayer actor);
        List<Card> shelf(ServerPlayer actor);
        View open(ServerPlayer actor,UUID lot);
        Preview preview(ServerPlayer actor,Order order);
        Result confirm(ServerPlayer actor,Order order);
        Result status(ServerPlayer actor,UUID operation);
        Optional<Receipt> receipt(ServerPlayer actor,UUID operation);
        /** Optional use of the bundled screens with the partner's location, prices and receipts. */
        void interact(ServerPlayer actor);
    }
    public static Optional<Desk> find(MinecraftServer server){
        var game=FrostDeath.current;
        return game!=null&&game.server==server&&server.isSameThread()&&game.shipping.enabled?
            Optional.of(game.shipping.desk):Optional.empty();
    }
    public static Desk register(MinecraftServer server,Partner partner){
        var game=FrostDeath.current;
        if(game==null||game.server!=server||!server.isSameThread()||!server.isDedicatedServer())
            throw new IllegalStateException("Attach on the server thread after ServerStartingEvent");
        return game.shipping.register(Objects.requireNonNull(partner));
    }
    /** Snapshot for campaign admission only, server thread, before switching inventories.
     * A reserved workshop order is resumable. Refuse admission during an actual machine
     * cycle or a cash decision, never for a saved debt, an open page or an unclaimed grave.
     * No pause callback here: JourneyClock follows the campaign's Integrated.freezes.
     */
    public static final int IN_COMBAT=1, CARRYING=2, SETTLING=4, UNAVAILABLE=8;
    public static int activity(ServerPlayer actor){
        var game=FrostDeath.current;
        if(actor==null||game==null||actor.server!=game.server||!game.server.isSameThread()||
            !game.ledger.ready()||!game.shipping.enabled||game.server.getPlayerList().getPlayer(actor.getUUID())!=actor)
            return UNAVAILABLE;
        var road=game.shipping;
        UUID who=actor.getUUID();
        int flags=Math.max(road.clock.fight(who),road.garage.remaining(actor))>0?IN_COMBAT:0;
        if(road.workshop.running(who))flags|=SETTLING;
        for(var lot:game.ledger.all()){
            if(Dispatch.sameCourier(lot,who))flags|=CARRYING;
            if(Workshop.owns(lot,who)&&!Workshop.held(lot))flags|=SETTLING;
        }
        return flags;
    }
    /** Called on a server-verified lock attempt, before the first progress tick. */
    public static void exposed(ServerPlayer actor){
        if(FrostDeath.current!=null&&actor.server==FrostDeath.current.server&&actor.server.isSameThread())Exposure.commit(actor);
    }
    /** Hook for a trusted turret that applies damage synchronously. Never accepts an owner from a packet. */
    public static boolean sentry(net.minecraft.world.entity.LivingEntity target,UUID owner,
                                 net.minecraft.world.damagesource.DamageSource source,float damage){
        if(FrostDeath.current==null||owner==null||!(target instanceof ServerPlayer player))
            return target.hurt(source,damage);
        return Incident.sentry(player,owner,source,damage);
    }
}
