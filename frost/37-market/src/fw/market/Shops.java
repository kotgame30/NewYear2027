package fw.market;

import fw.market.ShopCatalog.Goods;
import fw.market.ShopCatalog.Kind;
import fw.market.ShopCatalog.Offer;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Settlement trade lives beside the original conversation, quest and minigame handlers. */
public final class Shops {
    private Shops() {}
    private static final int GREEN=0x165740, RED=0x943522, INK=0x48392c, RUST=0x814722;
    private static final String FULL="Нет места. Освободи ячейку и попробуй снова.";
    private static final String EXPIRED="Смена закончилась. Посмотри новые предложения.";
    private static final String[] TABS={"Сдать","Купить","Обменять"};
    private static ShopCatalog catalog;
    private static long cycle = -1;
    private static final Map<ShopRole,List<Offer>> schedule = new LinkedHashMap<>();

    /**
     * Optional integration, call once on both sides before server configuration.
     * The owner supplies the registered type and stable UUID of its own actor.
     * Its catalogue is read from vendors[key] like the other settlement offers.
     */
    public static void attach(String key, ResourceLocation type, UUID id, String title, String place,
                              String greeting, String hint, String thanks) {
        new ShopRole(key, title, type.toString(), id.toString(), place, greeting, hint, thanks);
    }

    static void config(Path directory) {
        catalog = ShopCatalog.load(directory);
        cycle = -1;
        schedule.clear();
    }

    static ShopCatalog.Tailor fee(boolean upgrade) { return upgrade ? catalog.upgrade() : catalog.sew(); }

    static boolean handles(Entity npc,boolean shift) {
        return shift && npc.isAlive() && ShopRole.identify(npc) != null;
    }

    static void tick(MinecraftServer server) {
        if (catalog != null) active();
    }

    private static long active() {
        long next = catalog.shift(Ledger.now());
        if (cycle != next) {
            schedule.clear();
            for (ShopRole role : ShopRole.values()) schedule.put(role, catalog.active(role,next));
            cycle = next;
        }
        return next;
    }

    private static String time() {
        long remaining = catalog.shiftTicks() - Ledger.now() % catalog.shiftTicks();
        return (remaining + 1199) / 1200 + " мин";
    }

    private static String clockTip() {
        return "До смены примерно " + time() + ". Заказы и товары меняются каждые "
            + catalog.shiftTicks()/1200 + " минут игры. На паузе время стоит. Нажми, чтобы обновить.";
    }

    private static boolean present(ServerPlayer p, Entity npc, ShopRole role) {
        return npc.isAlive() && !npc.isRemoved() && p.level() == npc.level() && p.level().dimension() == Level.OVERWORLD
            && p.distanceToSqr(npc) <= 36 && p.hasLineOfSight(npc) && ShopRole.identify(npc) == role;
    }

    static void open(ServerPlayer p, Entity npc) {
        ShopRole role = ShopRole.identify(npc);
        if (role != null && catalog != null && present(p,npc,role))
            browse(p,npc,role,0,0,"",false);
    }

    // One first delivery per person, at any of the six desks. Later personal commissions
    // use a separate, shared-by-person clock, so a busy group cannot shut someone out.
    private static Kind personal(CompoundTag shops, String player, long shift) {
        CompoundTag last = shops.getCompound("visitors");
        if (!last.contains(player)) return Kind.FIRST;
        return last.getLong(player) < shift ? Kind.PERSONAL : null;
    }

    private static int remaining(CompoundTag shops, String player, long shift, Offer o) {
        if (o.personal()) return personal(shops,player,shift)==o.kind() ? 1 : 0;
        int sold = shops.getLong("shift")==shift ? shops.getCompound("used").getInt(o.id()) : 0;
        return Math.max(0, o.limit()-sold);
    }

    private static void record(CompoundTag root, String player, long shift, Offer o) {
        CompoundTag shops = root.getCompound("shops");
        if (o.personal()) {
            CompoundTag visitors = shops.getCompound("visitors");
            visitors.putLong(player,shift);
            shops.put("visitors",visitors);
        } else {
            var used = shops.getLong("shift")==shift ? shops.getCompound("used") : new CompoundTag();
            used.putInt(o.id(),used.getInt(o.id())+1);
            shops.putLong("shift",shift);
            shops.put("used",used);
        }
        String key = o.sell() ? "spent" : o.swap() ? "barters" : "issued";
        shops.putLong(key,shops.getLong(key) + (o.swap() ? 1 : o.price()));
        root.put("shops",shops);
    }

    static String exchange(Bag bag, Offer o) {
        if (o.sell()) {
            if (!bag.pay(o.price())) return "Не хватает монет при себе.";
        } else if (!bag.take(o.goods().sample(),o.goods().amount())) {
            return "Нужна полная партия обычных вещей без изменений.";
        }
        if (o.demand()) return bag.credit(o.price()) ? null : FULL;
        Goods prize = o.sell() ? o.goods() : o.receive();
        ItemStack unit = prize.sample();
        int max = unit.getMaxStackSize();
        for (int n=prize.amount();n>0;n-=max)
            if (!bag.add(unit.copyWithCount(Math.min(max,n)))) return FULL;
        return null;
    }

    private static void accept(ServerPlayer p, Entity npc, ShopRole role, int tab, int page, Offer o, long expected, String payment) {
        String failure = Ledger.commit(p, (root,bag) -> {
            if (!present(p,npc,role)) return "Вернись к прилавку.";
            if (active()!=expected || !schedule.get(role).contains(o)) return EXPIRED;
            String player=p.getStringUUID();
            if (remaining(root.getCompound("shops"),player,expected,o)<=0)
                return "Партия уже закрыта. Твои вещи на месте.";
            if (o.sell() && (bag.balance()<o.price() || !payment.equals(debit(bag,o.price()))))
                return "Средства изменились. Проверь оплату ещё раз.";
            String problem=exchange(bag,o);
            if (problem!=null) return problem;
            record(root,player,expected,o);
            return null;
        });
        String receipt=o.sell() ? o.goods().label()+"  ·  "+o.payout() : o.payout();
        browse(p,npc,role,tab,page,failure==null ? "Получено: "+receipt : failure, failure!=null);
        if (failure==null)
            p.playNotifySound(net.minecraft.sounds.SoundEvents.VILLAGER_YES,net.minecraft.sounds.SoundSource.NEUTRAL,.45f,1.08f);
    }

    private static String stock(Offer o,int left) {
        if (o.kind()==Kind.FIRST) return "Лично · первый заказ";
        if (o.kind()==Kind.PERSONAL) return "Лично · на смену";
        return left>0 ? "Партий: "+left+"/"+o.limit() : "До новой смены";
    }

    private static String conditions(Offer o,int left) {
        return switch (o.kind()) {
            case FIRST -> "Лично тебе. Один первый заказ на выбор во всём поселении. Он дождётся тебя.";
            case PERSONAL -> "Лично тебе. Один заказ на выбор у любого торговца за смену.";
            default -> "Общий запас для всех. Осталось партий: "+left+" из "+o.limit()+".";
        };
    }

    private static boolean matches(Offer o,int tab) {
        return tab==0 ? o.demand() : tab==1 ? o.sell() : o.swap();
    }

    private static void browse(ServerPlayer p, Entity npc, ShopRole role, int tab, int requested, String note,boolean error) {
        if (!present(p,npc,role)) { Page.close(p); return; }
        long shift=active();
        CompoundTag shops=Ledger.data().getCompound("shops");
        String id=p.getStringUUID();
        Kind mine=personal(shops,id,shift);
        Bag bag=Bag.of(p);
        var all = schedule.get(role);
        var rows=all.stream().filter(o -> matches(o,tab) && (!o.personal() || o.kind()==mine))
            .sorted(Comparator.comparingInt(o -> o.personal()?0:1)).toList();
        int last=Math.max(0,rows.size()-1)/3, page=Math.clamp(requested,0,last);
        Page u=new Page(role.face,role.name+"  ·  "+role.place,bag.funds());
        for (int i=0;i<TABS.length;i++) {
            int target=i,x=16+i*90;
            boolean enabled=all.stream().anyMatch(o -> matches(o,target));
            if (i==tab) u.primary(x,43,86,19,TABS[i],()->browse(p,npc,role,tab,0,"",false));
            else u.button(x,43,86,19,TABS[i],enabled ? ()->browse(p,npc,role,target,0,"",false) : null);
        }
        u.button(286,43,98,19,"Смена: "+time(),clockTip(),()->browse(p,npc,role,tab,page,"",false));
        u.text(18,68,364,note.isEmpty()?role.hello:note,note.isEmpty()?INK:error?RED:GREEN);
        if (rows.isEmpty()) u.wrap(31,107,330,3,"Сейчас здесь всё разобрали. Посмотри другие предложения или загляни в новую смену.");
        for (int k=0;k<3 && page*3+k<rows.size();k++) {
            Offer o=rows.get(page*3+k);
            int y=81+35*k, left=remaining(shops,id,shift,o);
            int available=o.sell()?bag.balance():bag.count(o.goods().sample());
            boolean enough=available >= (o.sell()?o.price():o.goods().amount());
            u.panel(16,y,368,32);
            u.icon(23,y+8,o.goods().id(),o.goods().label()+" · "+o.line());
            u.text(46,y+6,186,o.goods().label(),INK);
            u.text(46,y+18,222,stock(o,left)+(o.sell()?"":" · Есть "+available),left==0?RED:o.personal()?GREEN:RUST);
            if (o.swap()) {
                u.icon(246,y+8,o.receive().id(),"Получишь: "+o.receive().label());
                u.text(266,y+12,29,"×"+o.receive().amount(),GREEN);
            } else u.text(230,y+7,65,o.payout(),o.sell()?RUST:GREEN);
            Runnable detail = ()->details(p,npc,role,tab,page,o,shift);
            String label=left==0?"Закрыто":o.sell()?"Купить":o.swap()?"Обменять":"Сдать";
            if (enough && left>0) u.primary(297,y+5,82,22,label,o.line(),detail);
            else u.button(297,y+5,82,22,left>0?"Условия":label,o.line(),left>0?detail:null);
        }
        if(last>0) {
            u.button(16,190,67,22,"Назад",page>0?()->browse(p,npc,role,tab,page-1,"",false):null);
            u.text(94,197,47,(page+1)+" / "+(last+1));
            u.button(139,190,67,22,"Дальше",page<last?()->browse(p,npc,role,tab,page+1,"",false):null);
            u.text(214,197,165,"Заказ на одну партию");
        } else {
            u.wrap(20,191,360,2,!note.isEmpty()&&!error ? role.thanks : tab==0
                ? (mine==null ? "Личный заказ сдан. Новый будет в следующую смену." :
                  "Можно выбрать одну личную поставку на всё поселение. Остальные партии общие.")
                : tab==1 ? "Цена указана за всю партию. Перед оплатой увидишь, откуда спишутся монеты."
                : "Отдай указанную партию и забери товар. Монеты не нужны.");
        }
        u.hint(role.hint);
        u.show(p);
    }

    /** Explain the same debit order as Bag.pay without opening or reading remote containers. */
    static String debit(Bag bag, int price) {
        int loose=0;
        for(int i=0;i<36;i++) {
            var s=bag.get(i);
            if (Cash.isCoin(s)) loose+=s.getCount();
        }
        int hand=Cash.isCoin(bag.get(36))?bag.get(36).getCount():0;
        int a=Math.min(price,loose), b=Math.min(price-a,hand), c=price-a-b;
        List<String> parts=new ArrayList<>();
        if (a>0) parts.add("из инвентаря "+a);
        if (b>0) parts.add("из второй руки "+b);
        if (c>0) parts.add("из кошельков "+c);
        return "Спишем "+String.join(", ",parts)+".";
    }

    private static void party(Page u,int x,String title, Goods goods,int count,boolean incoming) {
        u.panel(x,74,179,44);
        u.text(x+7,80,164,title,incoming?GREEN:RUST);
        if (goods==null) {
            u.icon(x+6,95,"frostmarket:coin","Монета удачи");
            u.text(x+28,99,145,"Монеты: "+count);
        } else {
            u.icon(x+6,95,goods.id(),goods.label());
            u.text(x+28,99,145,goods.label());
        }
    }

    private static void details(ServerPlayer p, Entity npc, ShopRole role, int tab,int page, Offer o,long shift) {
        if (!present(p,npc,role)) { Page.close(p); return; }
        Runnable back=()->browse(p,npc,role,tab,page,"",false);
        if (active()!=shift) { browse(p,npc,role,tab,page,EXPIRED,true); return; }
        int left=remaining(Ledger.data().getCompound("shops"),p.getStringUUID(),shift,o);
        Bag bag=Bag.of(p);
        int owned=o.sell()?bag.balance():bag.count(o.goods().sample());
        int need=o.sell()?o.price():o.goods().amount();
        Page u=new Page(role.face,role.name+"  ·  "+(o.sell()?"Покупка":o.swap()?"Обмен":"Поставка"),bag.funds());
        u.wrap(18,47,364,2,o.line());
        party(u,16,"Отдаёшь",o.sell()?null:o.goods(),o.price(),false);
        party(u,205,"Получаешь",o.sell()?o.goods():o.receive(),o.price(),true);
        u.wrap(19,125,362,2,conditions(o,left));
        String source=o.sell() ? (owned<need?"При себе "+owned+" монет. Нужно "+need+".":debit(bag,need))
            : "При себе "+owned+" из "+need+". Только обычные вещи без изменений, включая вторую руку.";
        u.wrap(19,150,362,2,source);
        u.text(19,175,361,left==0?"Партию уже разобрали.":owned<need?"Не хватает: "+(need-owned):"Хватит на одну партию.",left==0||owned<need?RED:GREEN);
        u.button(16,192,109,22,"Назад",back);
        String action=o.sell()?"Купить за "+o.price()+" мон.":o.swap()?"Обменять партию":"Сдать за "+o.price()+" мон.";
        u.primary(132,192,252,22, action,left>0&&owned>=need?()->accept(p,npc,role,tab,page,o,shift,source):null);
        u.hint("До смены около "+time()+". Рюкзаки и сундуки не открываем.");
        u.show(p);
    }

    private record Entry(ShopRole role, Offer offer, int left) {}

    static void summary(ServerPlayer p) { summary(p,0); }

    /** Public order book with no settlement buttons. The actual hand-in always needs the NPC. */
    private static void summary(ServerPlayer p,int requested) {
        long shift=active();
        var shops=Ledger.data().getCompound("shops");
        var rows=new ArrayList<Entry>();
        for (var v:schedule.entrySet()) for (Offer o:v.getValue()) {
            if (!o.demand()) continue;
            int left=remaining(shops,p.getStringUUID(),shift,o);
            if (left>0) rows.add(new Entry(v.getKey(),o,left));
        }
        rows.sort(Comparator.comparingInt(e -> e.offer.personal()?0:1));
        int last=Math.max(0,rows.size()-1)/5, page=Math.clamp(requested,0,last);
        Page u=new Page("board","Спрос поселения","Смена через "+time()+" активной игры");
        u.text(17,45,366,"Сдача у торговца: присядь и нажми ПКМ по нему.",GREEN);
        if(rows.isEmpty()) u.wrap(22,99,345,3,"Все партии разобрали. Загляни в новую смену или предложи товар друзьям на доске.");
        for (int k=0;k<5 && page*5+k<rows.size();k++) {
            var e=rows.get(page*5+k);
            var o=e.offer;
            int y=59+k*25;
            u.panel(16,y,368,23);
            u.icon(21,y+3,o.goods().id(),e.role.place+" · "+conditions(o,e.left));
            u.text(43,y+8,59,e.role.name);
            u.text(104,y+8,141,o.goods().label());
            u.text(248,y+8,63,o.payout(),GREEN);
            u.text(312,y+8,67,o.personal()?"Личное":"Ещё "+e.left,o.personal()?GREEN:RUST);
        }
        u.button(16,190,128,23,"К объявлениям",()->Board.open(p));
        u.button(150,190,68,23,"Назад",page>0?()->summary(p,page-1):null);
        u.button(223,190,86,23,(page+1)+" / "+(last+1),clockTip(),()->summary(p,page));
        u.button(314,190,70,23,"Дальше",page<last?()->summary(p,page+1):null);
        u.hint("Одна личная поставка на выбор. Наведи на товар, чтобы узнать место.");
        u.show(p);
    }
}
