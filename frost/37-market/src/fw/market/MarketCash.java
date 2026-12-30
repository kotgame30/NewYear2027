package fw.market;

import com.google.gson.Gson;
import fw.market.api.CashDesk;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Optional cash boundary. No reference to the garage mod, its users, storage or site objects. */
public final class MarketCash implements CashDesk {
    private static final Gson JSON=new Gson();
    private static final String BOOK="cashReceipts", REFUND="cash-back-";
    private static MarketCash current;
    private final MinecraftServer server;
    private final GarageRates rates;
    private MarketCash(MinecraftServer server,Path path)throws IOException{
        this.server=server;rates=new GarageRates(path);
    }
    static void open(MinecraftServer server,Path dir)throws IOException{
        current=new MarketCash(server,dir);
    }
    static void close(){current=null;}
    public static CashDesk find(Object server){
        var c=current;
        return c!=null&&c.server==server&&c.live()?c:null;
    }
    private boolean live(){return current==this&&server.isSameThread()&&Ledger.live(server);}
    @Override public int version(){return API;}
    @Override public String tariff(){return rates.version();}
    @Override public Price quote(Product product){
        if(!live()||product==null)return null;
        var price=rates.get(product);
        if(price!=null&&price.sell()>0&&GarageRates.balance(Ledger.data())<1)
            return new Price(0,price.redeem(),price.publicCost(),price.sellPortions());
        return price;
    }
    private ServerPlayer player(UUID id){
        return live()&&id!=null?server.getPlayerList().getPlayer(id):null;
    }
    @Override public boolean ready(UUID actor){
        var p=player(actor);
        return p!=null&&Ledger.idle()&&Market.ready(p)&&!InventoryFence.foreign(server,actor);
    }
    @Override public void granted(UUID actor){
        if(ready(actor))Ledger.grant(player(actor));
    }
    @Override public int available(UUID actor){return ready(actor)?Bag.of(player(actor)).balance():0;}
    @Override public int held(UUID actor){return live()?reserved(actor):0;}
    static int reserved(UUID actor){
        var root=Ledger.data();
        if(root==null||actor==null)return 0;
        return root.getCompound("heldMoney").getInt(actor.toString());
    }
    private static void hold(CompoundTag root,UUID actor,int change){
        if(change==0)return;
        var totals=root.getCompound("heldMoney");String key=actor.toString();
        int n=Math.addExact(totals.getInt(key),change);
        if(n<0)throw new IllegalStateException("Reservation mismatch");
        if(n==0)totals.remove(key);else totals.putInt(key,n);
        root.put("heldMoney",totals);
    }
    private static CompoundTag row(CompoundTag root,Ticket t){
        return root.getCompound(BOOK).getCompound(t.operation().toString());
    }
    private static String key(Ticket t){return JSON.toJson(t);}
    private static boolean bounded(Ticket t){
        if(t==null||t.operation()==null||t.actor()==null||t.lot()==null||t.reservation()==null||t.action()==null||
            t.site()==null||t.site().length()>48||t.clock()==null||t.clock().length()>16||
            t.tariff()==null||t.tariff().length()>128||t.lines().size()>128)return false;
        for(var l:t.lines()){
            if(l==null||l.product()==null||l.price()==null||l.product().grade()==null||l.product().key()==null||
                l.product().key().length()>160||l.product().grade().length()>48)return false;
        }
        return key(t).getBytes(java.nio.charset.StandardCharsets.UTF_8).length<58000;
    }
    @Override public Proof status(Ticket t){
        if(!live())return Proof.PENDING;
        if(!bounded(t))return Proof.CONFLICT;
        var receipt=row(Ledger.data(),t);
        if(receipt.isEmpty())return Proof.PENDING;
        if(!key(t).equals(receipt.getString("terms")))return Proof.CONFLICT;
        if(Ledger.blocked(t.actor()))return Proof.PENDING;
        try{return Proof.valueOf(receipt.getString("state"));}
        catch(IllegalArgumentException unknown){return Proof.PENDING;}
    }
    private static void put(CompoundTag root,Ticket t,Proof outcome,String reason){
        var map=root.getCompound(BOOK);
        String id=t.operation().toString();var r=map.getCompound(id);
        if(r.isEmpty()){
            r.putString("terms",key(t));r.putUUID("actor",t.actor());r.putString("tariff",t.tariff());
            r.putLong("started",Ledger.now());r.putInt("debit",t.debit());r.putInt("credit",t.credit());
            r.putString("action",t.action().name());
        }
        r.putString("state",outcome.name());r.putString("result",reason);r.putLong("changed",Ledger.now());
        map.put(id,r);root.put(BOOK,map);
    }
    private static void fact(CompoundTag root,Ticket t,String name,String result,int money){
        int count=t.lines().stream().mapToInt(Line::count).sum();
        String item=t.lines().stream().map(l->l.product().key()).distinct().count()==1?
            t.lines().getFirst().product().key():"";
        MarketEvents.record(root,t.operation(),t.actor(),name,"garage",item,count,result,money,0);
    }
    private static boolean sale(Ticket t){return t.action()==Action.MIXED||t.action()==Action.SELL;}
    /** Validate the current server's own quote, never the number displayed by either screen. */
    private String check(Ticket t){
        if(!"garage".equals(t.site())||t.revision()<0||t.limitTicks()<0||
            !Set.of("personal","campaign","none").contains(t.clock())||t.lines().isEmpty())return "ticket";
        if(!tariff().equals(t.tariff()))return "tariff";
        if(t.debit()<0||t.credit()<0||t.work()<0||t.contribution()<0||t.workSeconds()<0)return "amount";
        boolean sell=sale(t);
        var rows=new HashSet<Integer>();var families=new HashMap<Integer,Line>();
        var units=new HashMap<Integer,Long>();var byProduct=new HashMap<Product,Integer>();
        for(Line l:t.lines()){
            if(l.row()<0||l.family()<0||!rows.add(l.row())||l.count()<1||l.count()>65535)return "row";
            var p=l.product();var expected=quote(p);
            if(expected==null||!expected.equals(l.price())||sell&&expected.sell()==0)return "quote";
            var old=families.putIfAbsent(l.family(),l);
            if(old!=null&&!old.product().equals(p))return "family";
            var family=byProduct.putIfAbsent(p,l.family());
            if(family!=null&&family!=l.family())return "split";
            units.merge(l.family(),(long)l.count(),Math::addExact);
        }
        long total=0;
        for(var l:families.values()){
            long portion=l.product().portion(),n=units.get(l.family());
            var price=l.price();
            if(sell)total+=n*price.sell()/(portion*price.sellPortions());
            else total+=(n*(t.action()==Action.BUY?price.publicCost():price.redeem())+portion-1)/portion;
        }
        if(total<=0||total>50000)return "total";
        if(t.action()==Action.WORK){
            long seconds=t.work()==0?0:30L+10L*t.work();
            if(t.credit()!=0||t.debit()!=t.contribution()||(long)t.debit()+t.work()!=total||
                t.workSeconds()!=seconds)return "work";
        }else if(t.work()!=0||t.contribution()!=0||t.workSeconds()!=0||t.credit()!=(sell?total:0)||
            t.debit()!=(sell?0:total))return "payment";
        return null;
    }
    @Override public Proof transact(Ticket t){
        if(!live()||!Ledger.idle())return Proof.PENDING;
        if(!bounded(t))return Proof.CONFLICT;
        if(!row(Ledger.data(),t).isEmpty())return status(t);
        if(!ready(t.actor()))return Proof.PENDING;
        String error=Ledger.commit(player(t.actor()),(root,bag)->{
            if(!row(root,t).isEmpty())return "Already recorded";
            var reservations=root.getCompound("cashReservations");
            var binding=t.reservation().toString();
            if(reservations.contains(binding))return "Reservation in use";
            String fail=check(t);
            if(fail==null&&t.credit()>0&&!GarageRates.reserve(root,t.credit()))fail="limit";
            if(fail==null&&t.debit()>0&&!bag.pay(t.debit()))fail="balance";
            if(fail!=null){
                put(root,t,Proof.REJECTED,fail);
                return null;
            }
            boolean waiting=t.action()==Action.WORK&&t.work()>0;
            if(t.credit()>0&&!bag.credit(t.credit()))return "No room";
            reservations.putUUID(binding,t.operation());root.put("cashReservations",reservations);
            if(waiting)hold(root,t.actor(),t.debit());
            put(root,t,waiting?Proof.HELD:Proof.ACCEPTED,waiting?"reserved":"settled");
            fact(root,t,waiting?"deposit":"garage_sale",waiting?"hold":sale(t)?"issue":"sink",t.credit()+t.debit());
            return null;
        });
        if("Reservation in use".equals(error))return Proof.CONFLICT;
        return status(t);
    }
    @Override public Proof finish(Ticket t){return resolve(t,true,"work_done");}
    @Override public Proof cancel(Ticket t){return resolve(t,false,"cancelled");}
    @Override public Proof deadline(Ticket t){return resolve(t,false,"expired");}
    private Proof resolve(Ticket t,boolean finish,String reason){
        if(!live()||!Ledger.idle())return Proof.PENDING;
        Proof old=status(t);
        if(old!=Proof.HELD&&old!=Proof.PENDING)return old;
        var record=row(Ledger.data(),t);
        if(record.isEmpty()&&!finish){
            Ledger.update(root->{if(row(root,t).isEmpty())put(root,t,Proof.ABSENT,reason);return null;});
            return status(t);
        }
        if(old!=Proof.HELD||t.action()!=Action.WORK)return old;
        if(finish||t.debit()==0){
            Ledger.update(root->{
                hold(root,t.actor(),-t.debit());put(root,t,finish?Proof.ACCEPTED:Proof.REJECTED,reason);
                fact(root,t,finish?"work_completed":"deposit_released",finish?"sink":"return",t.debit());
                return null;
            });
        }else{
            if(ready(t.actor())){
                String err=Ledger.commit(player(t.actor()),(root,b)->{
                    if(!b.credit(t.debit()))return "No room";
                    refunded(root,t,reason);return null;
                });
                if(err==null)return status(t);
            }
            // No space or offline. The deposit remains accounted as held. Only an
            // actual inventory credit changes PENDING to REJECTED, even after restart.
            Ledger.update(root->{
                Ledger.queue(root,t.actor(),t.debit(),REFUND+t.operation());
                put(root,t,Proof.PENDING,reason);return null;
            });
        }
        return status(t);
    }
    private static void refunded(CompoundTag root,Ticket t,String reason){
        hold(root,t.actor(),-t.debit());put(root,t,Proof.REJECTED,reason);
        fact(root,t,"deposit_released","return",t.debit());
    }
    static void collected(CompoundTag root,String id,UUID actor,int amount){
        if(!id.startsWith(REFUND))return;
        var r=root.getCompound(BOOK).getCompound(id.substring(REFUND.length()));
        var t=JSON.fromJson(r.getString("terms"),Ticket.class);
        if(!"PENDING".equals(r.getString("state"))||t.debit()!=amount||!actor.equals(t.actor())||
            !id.equals(REFUND+t.operation()))throw new IllegalStateException("Mismatched refund");
        refunded(root,t,r.getString("result"));
    }
    static String diagnostics(UUID id){
        var r=Ledger.data().getCompound(BOOK).getCompound(id.toString());
        if(r.isEmpty())return "Номер не найден. До сверки результат неизвестен.";
        return r.getString("action")+" · "+r.getString("state")+" · "+r.getString("result")+
            " · −"+r.getInt("debit")+" +"+r.getInt("credit")+" · "+r.getString("tariff")+
            (Ledger.blocked(r.getUUID("actor"))?" · сверка инвентаря":"");
    }
}
