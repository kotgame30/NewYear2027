package fw.market.guide;

import java.util.*;

/** Common data only. The server filters approved public rows BEFORE transmission.
 * Client keeps one book per JEI runtime. Never reference JEI from server code. */
public final class MarketBook {
    public enum State { REPEAT, CURRENT, SOLD_OUT, ROTATING, CHECK_LOCAL, ALLOWANCE, WAIT, LIMIT }
    public record Good(String icon, int qty) {
        public Good {
            if (icon == null || icon.length()>160 || qty<1 || qty>4096 ||
                !icon.matches("[a-z0-9_.-]+:[a-z0-9_./-]+(#[a-z0-9_.-]+:[a-z0-9_./-]+)?"))
                throw new IllegalArgumentException("Invalid icon/count");
        }
    }
    /** Public stable id, public vendor label, normalized price and result for ONE lot.
     * STOCK uses the base price. Individual discounts are resolved at the actual shop. */
    public record Route(String id, String vendor, Good cost, Good result, boolean coins) {
        public Route {
            if (id==null || !id.matches("[a-z0-9_]{1,48}(?:\\.[a-z0-9_]{1,48})?") || vendor==null || vendor.isBlank() ||
                vendor.length()>48 || vendor.indexOf('§')>=0 || vendor.chars().anyMatch(Character::isISOControl))
                throw new IllegalArgumentException("Invalid display label");
            Objects.requireNonNull(cost);
            Objects.requireNonNull(result);
        }
        /** Permanent counter stock has no opening quota or bargaining. */
        public boolean fixedPrice(State state){return coins&&state==State.REPEAT;}
    }
    public record Row(Route route,State state,int left) {
        public Row(Route route,State state){this(route,state,-1);}
        public Row {
            Objects.requireNonNull(route); Objects.requireNonNull(state);
            if(left < -1 || left>512)throw new IllegalArgumentException("Invalid availability");
        }
    }

    /** allowed must include the public allowlist, server config, role, access, and valid item checks.
     * For time-limited offers send ROTATING only if that fact is public and the route is verified. */
    public static Optional<Row> project(boolean allowed, String id, String vendor, String kind,
                                        Good goods, Good receive, int basePrice, State state) {
        if (!allowed || goods==null || kind==null || state==null) return Optional.empty();
        return switch (kind) {
            case "SWAP" -> receive==null ? Optional.empty() :
                    Optional.of(new Row(new Route(id,vendor,goods,receive,false),state));
            case "STOCK" -> basePrice<1 || basePrice>4096 ? Optional.empty() :
                    Optional.of(new Row(new Route(id,vendor,new Good("frostmarket:coin",basePrice),goods,true),state));
            default -> Optional.empty();
        };
    }

    /** Identity is intentional. JEI must see the same object on hide and unhide. */
    public static final class Card {
        public final Route route;
        private State state;
        private int left;
        private boolean visible;
        private Card(Row row) { route=row.route(); state=row.state(); left=row.left(); visible=true; }
        public int left(){return left;}
        public State state() { return state; }
        public boolean visible() { return visible; }
    }
    public record Change(List<Card> add, List<Card> hide, List<Card> show) {
        public Change { add=List.copyOf(add); hide=List.copyOf(hide); show=List.copyOf(show); }
        public boolean empty(){return add.isEmpty() && hide.isEmpty() && show.isEmpty();}
    }
    private final Map<Route,Card> known=new LinkedHashMap<>();
    private long revision=-1;

    /** Feed complete snapshots for one connection in strict revision order. Client thread only.
     * A transient stock change changes state only and does not create another card. */
    public Change apply(long version, List<Row> rows) {
        if (version < 0 || version <= revision) return new Change(List.of(),List.of(),List.of());
        if (rows.size()>512) throw new IllegalArgumentException("oversize snapshot");
        var next=new LinkedHashMap<Route,Row>();
        var ids=new HashSet<String>();
        int newCount=0;
        for(var row:rows) {
            if(!ids.add(row.route().id())) throw new IllegalArgumentException("duplicate offer id");
            next.put(row.route(),row);
            if(!known.containsKey(row.route())) newCount++;
        }
        if(known.size()+newCount>4096) throw new IllegalArgumentException("unstable offer keys");
        var hide=new ArrayList<Card>(); var add=new ArrayList<Card>(); var show=new ArrayList<Card>();
        for(var c:known.values()) if(c.visible && !next.containsKey(c.route)) {
            c.visible=false; hide.add(c);
        }
        for(var r:next.values()){
            var c=known.get(r.route());
            if(c==null){c=new Card(r);known.put(c.route,c);add.add(c);}
            else {
                c.state=r.state(); c.left=r.left();
                if(!c.visible){ c.visible=true; show.add(c); }
            }
        }
        revision=version;
        return new Change(add,hide,show);
    }
}
