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
    static final String FULL="Нет места. Освободи ячейку и попробуй снова.";
    private static final String EXPIRED="Смена закончилась. Посмотри новые предложения.";
    private static final String[] TABS={"Сдать","Купить","Обменять"};
    static ShopCatalog catalog;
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

    static void invalidateStock() { cycle = -1; }

    static long active() {
        long next = catalog.shift(Ledger.now());
        if (cycle != next) {
            schedule.clear();
            for (ShopRole role : ShopRole.values()) schedule.put(role, List.copyOf(catalog.active(role,next)));
            cycle = next;
        }
        return next;
    }

    static List<Offer> offers(Foma npc) {
        active();
        return scheduled(ShopRole.identify(npc));
    }
    static List<Offer> scheduled(ShopRole role){
        return schedule.getOrDefault(role,List.of());
    }

    static String time() {
        long remaining = catalog.shiftTicks() - Ledger.now() % catalog.shiftTicks();
        return (remaining + 1199) / 1200 + " мин";
    }

    private static String clockTip() {
        return "До смены примерно " + time() + ". Заказы и товары меняются каждые "
            + catalog.shiftTicks()/1200 + " минут игры. На паузе время стоит. Нажми, чтобы обновить.";
    }

    static boolean present(ServerPlayer p, Entity npc, ShopRole role) {
        return SiteBook.visible(role.face)&&npc.isAlive() && !npc.isRemoved() && p.level() == npc.level() && p.level().dimension() == Level.OVERWORLD
            && (npc instanceof Foma f?f.available(p):Market.near(p,npc)) && ShopRole.identify(npc) == role;
    }

    static void open(ServerPlayer p, Entity npc) {
        ShopRole role = ShopRole.identify(npc);
        if (npc instanceof Foma f) { f.trunk.open(p,false); return; }
        if (role != null && catalog != null && present(p,npc,role)){
            Page.locate(p,role.face);
            Resident.enter(p,npc,role);
            if(Haul.receive(p,npc,role))return;
            if(role.face.equals("crow")&&npc.getUUID().equals(SitePlan.COUNTER)){RavenPress.open(p,npc,0,"");return;}
            if(role.face.equals("walrus")&&Lifeline.waiting(p)){Lifeline.offer(p,npc,0);return;}
            if(role.face.equals("beaver")&&Winch.waiting(p)){Winch.open(p,npc,0);return;}
            long shift=active();
            var offers=schedule.get(role);
            var held=p.getMainHandItem();
            var shop=Ledger.data().getCompound("shops");
            boolean barter=offers.stream().anyMatch(o->o.swap()&&ItemStack.isSameItemSameComponents(o.goods().sample(),held)&&
                OfferRules.visible(p,o)&&remaining(shop,p.getStringUUID(),shift,o)>0);
            boolean work=offers.stream().anyMatch(o->o.demand()&&OfferRules.visible(p,o)&&remaining(shop,p.getStringUUID(),shift,o)>0);
            browse(p,npc,role,barter?2:work?0:1,0,"",false);
        }
    }

    // One first delivery per person, at any of the six desks. Later personal commissions
    // use a separate, shared-by-person clock, so a busy group cannot shut someone out.
    private static Kind personal(CompoundTag shops, String player, long shift) {
        CompoundTag last = shops.getCompound("visitors");
        if (!last.contains(player)) return Kind.FIRST;
        return last.getLong(player) < shift ? Kind.PERSONAL : null;
    }

    // Only the three explicitly selected basic supplies have a short opening window.
    // Remaining stock stays shared. A cap is not a reservation or an extra batch.
    private static String alternative(Offer o){
        if(!o.sell()||o.limit()!=6)return "";
        String id=o.goods().id();
        return switch(o.id()){
            case "grinch.torch" -> id.equals("minecraft:torch")?"Уголь над палкой даст четыре факела.":"";
            case "walrus.food" -> id.equals("minecraft:cooked_beef")?"Можно закоптить треску у Моржа или взять хлеб у Гринча.":"";
            case "beaver.ax" -> id.equals("minecraft:iron_axe")?"На верстаке нужны три слитка железа и две палки.":"";
            default -> "";
        };
    }
    private static int opening(Offer o){
        if(catalog.earlyTicks()<=0||alternative(o).isEmpty())return 0;
        long remaining=catalog.earlyTicks()-Ledger.now()%catalog.shiftTicks();
        return remaining>0?(int)((remaining+1199)/1200):0;
    }
    static int stockLeft(CompoundTag shops,long shift,Offer o){
        int sold=shops.getLong("shift")==shift?shops.getCompound("used").getInt(o.id()):0;
        return Math.max(0,o.limit()-sold);
    }
    // During the opening window the till still shows the shared stock next
    // to the two-per-person rule. The recipe book must never promise the
    // whole common shelf to a single player.
    static int openingLeft(CompoundTag shops,String player,long shift,Offer o){
        if(opening(o)==0)return -1;
        int taken=shops.getLong("shift")==shift?shops.getCompound("opening").getCompound(player).getInt(o.id()):0;
        return Math.max(0,2-taken);
    }
    private static boolean limited(CompoundTag shops,String player,long shift,Offer o){
        return openingLeft(shops,player,shift,o)==0&&stockLeft(shops,shift,o)>0;
    }
    static int remaining(CompoundTag shops, String player, long shift, Offer o) {
        // Cart size and shift allocation are independent. Never share a starter quota.
        if (o.repeatable()) return Math.min(o.limit(),o.supply().allowance(shops,player,shift));
        if (o.personal()) return personal(shops,player,shift)==o.kind() ? 1 : 0;
        return limited(shops,player,shift,o)?0:stockLeft(shops,shift,o);
    }

    private static void record(CompoundTag root,String player,long shift,Offer o,int lots,int total,MarketEvents.Pricing quote){
        CompoundTag shops = root.getCompound("shops");
        if(o.repeatable())o.supply().mark(shops,player,shift,lots);
        else if (o.personal()) {
            CompoundTag visitors = shops.getCompound("visitors");
            visitors.putLong(player,shift);
            shops.put("visitors",visitors);
        } else if (!o.repeatable()) {
            if(shops.getLong("shift")!=shift)shops.remove("opening");
            if(opening(o)>0){
                var counts=Board.child(Board.child(shops,"opening"),player);
                counts.putInt(o.id(),counts.getInt(o.id())+lots);
            }
            var used = shops.getLong("shift")==shift ? shops.getCompound("used") : new CompoundTag();
            used.putInt(o.id(),used.getInt(o.id())+lots);
            shops.putLong("shift",shift);
            shops.put("used",used);
        }
        String key = o.sell() ? "spent" : o.swap() ? "barters" : "issued";
        shops.putLong(key,shops.getLong(key) + (o.swap() ? lots : total));
        root.put("shops",shops);MarketSources.dirty();
        boolean supply=o.id().equals("beaver.piston")&&o.kind()==Kind.ORDER&&o.limit()==1;
        UUID op=supply?UUID.nameUUIDFromBytes(("frostmarket/"+o.id()+"/"+shift).getBytes(java.nio.charset.StandardCharsets.UTF_8)):UUID.randomUUID();
        String kind=supply?"public_delivery":o.sell()?"purchase":o.swap()?"barter":o.kind()==Kind.FIRST?"first_delivery":"delivery";
        MarketEvents.record(root,op,UUID.fromString(player),kind,o.id(),
            o.goods().id().replace('#','@'),o.goods().amount()*lots,o.sell()?"sink":o.swap()?"exchange":"issue",
            total,o.sell()?o.price()*lots-total:0,o.sell()?quote.charged(total):null);
    }

    static String exchange(Bag bag, Offer o) {
        return exchange(bag,o,1,o.price());
    }

    static String exchange(Bag bag, Offer o, int lots, int total) {
        if (lots<1 || lots>o.limit() || (o.swap()?total!=0:total<=0)) return "Проверь количество и цену.";
        if (o.sell()) {
            if (!bag.pay(total)) return "Не хватает монет при себе.";
        } else if (!bag.take(o.goods().sample(),o.goods().amount()*lots)) {
            return "Нужна полная партия обычных вещей без изменений.";
        }
        if (o.demand()) return bag.credit(total) ? null : FULL;
        Goods prize = o.sell() ? o.goods() : o.receive();
        ItemStack unit = prize.sample();
        if (unit.isEmpty()) return "Груз недоступен. Деньги остались у тебя.";
        int max = unit.getMaxStackSize();
        for (int n=prize.amount()*lots;n>0;n-=max)
            if (!bag.add(unit.copyWithCount(Math.min(max,n)))) return FULL;
        return null;
    }

    static String trade(ServerPlayer p,Foma f,Offer o,long expected,int lots,int total,String source) {
        String failure=Ledger.commit(p,(root,bag)->{
            if (!f.available(p) || active()!=expected || !offers(f).contains(o)||!OfferRules.visible(p,o)) return EXPIRED;
            if (o.swap() && total!=0) return "Обмен без доплаты.";
            String player=p.getStringUUID();
            if (lots<1 || lots>remaining(root.getCompound("shops"),player,expected,o)) return Trunk.GONE;
            var quote=OfferRules.pricing(p,o,lots,0);
            if (total!=OfferRules.agreed(p,o,expected,lots,quote.charged())) return "Цена изменилась. Списано 0. Проверь итог.";
            if (o.sell() && !source.equals(debit(bag,total))) return "Средства изменились. Проверь оплату ещё раз.";
            String problem=exchange(bag,o,lots,total);
            if (problem!=null) return problem;
            record(root,player,expected,o,lots,total,quote);
            Bargain.sale(root,p,expected,o);
            return null;
        });
        if(failure==null&&o.sell())MarketAsides.purchased(p,f.blockPosition());
        return failure;
    }

    /** One path to wallet, visible price, permissions, receipt, stock and
     * post-commit reactions for both the shop list and physical stations. */
    static String settle(ServerPlayer p,Entity npc,ShopRole role,Offer o,long expected,
                         String payment,int lots,int total,int hand){
        String failure = Ledger.commit(p, (root,bag) -> {
            if (!present(p,npc,role)) return "Вернись к прилавку.";
            if (active()!=expected || !schedule.getOrDefault(role,List.of()).contains(o)||!OfferRules.visible(p,o)) return EXPIRED;
            if (!o.sell() && Legacy.sells(o.goods().item())) return "Спрос изменился. Вещи остались у тебя.";
            String player=p.getStringUUID();
            if (lots<1 || (!o.repeatable() && lots!=1) || lots>remaining(root.getCompound("shops"),player,expected,o))
                return "Партия уже закрыта. Твои вещи на месте.";
            var quote=OfferRules.pricing(p,o,lots,0);
            if (quote.charged()!=total)return "Цена изменилась. Проверь предложение.";
            if (o.sell() && (bag.balance()<total || !payment.equals(debit(bag,total))))
                return "Средства изменились. Проверь оплату ещё раз.";
            if(hand>=0){
                var seen=bag.get(hand);
                if(hand!=p.getInventory().selected||o.kind()!=Kind.FIRST||lots!=1||seen.getCount()!=o.goods().amount()
                    ||!ItemStack.isSameItemSameComponents(o.goods().sample(),seen))return "Партия в руке изменилась.";
                bag.set(hand,ItemStack.EMPTY);
                if(!bag.credit(total))return FULL;
            }else{
                String problem=exchange(bag,o,lots,total);
                if (problem!=null) return problem;
            }
            record(root,player,expected,o,lots,total,quote);
            return null;
        });
        if(failure==null){
            Keepsakes.reaction(p,o);
            if(o.sell())MarketAsides.purchased(p,npc==null?null:npc.blockPosition());
            MarketEvents.cue(p,role.face,o.swap()?"approved":"completed");
        }else MarketEvents.cue(p,role.face,"denied");
        return failure;
    }

    static void accept(ServerPlayer p, Entity npc, ShopRole role, int tab, int page, Offer o, long expected, String payment, int lots,int total) {
        accept(p,npc,role,tab,page,o,expected,payment,lots,total,-1);
    }
    private static void accept(ServerPlayer p,Entity npc,ShopRole role,int tab,int page,Offer o,long expected,
                               String payment,int lots,int total,int hand) {
        String failure=settle(p,npc,role,o,expected,payment,lots,total,hand);
        String receipt=o.sell()?o.goods().label()+" · −"+total+" мон.":o.payout();
        if (o.repeatable()) {
            int balance=o.supply().allowance(Ledger.data().getCompound("shops"),p.getStringUUID(),expected);
            receipt=o.receive().name()+" × "+(lots*o.receive().amount())+
                (o.supply().quota()==0?"   ·   Обмен доступен снова":balance==0?"   ·   Ещё через "+time():"   ·   Тебе осталось партий "+balance);
        }
        int available=failure==null&&o.kind()==Kind.FIRST?Bag.of(p).balance():-1;
        boolean first=available>0&&schedule.get(role).stream().anyMatch(x->x.sell()&&OfferRules.visible(p,x)
            &&OfferRules.total(p,x,1)<=available&&remaining(Ledger.data().getCompound("shops"),p.getStringUUID(),expected,x)>0);
        browse(p,npc,role,first?1:tab,first?0:page,failure==null ?
            (first?"Первая поставка · +"+total+" мон.   Выбери припасы.":"Получено · "+receipt) : failure, failure!=null);
        if (failure==null && o.swap()&&!Keepsakes.barter(o)&&!Settlement.active(role.face))
            p.playNotifySound(net.minecraft.sounds.SoundEvents.VILLAGER_YES,net.minecraft.sounds.SoundSource.NEUTRAL,.45f,1.08f);
    }

    private static String stock(Offer o,int left) {
        if (o.repeatable()) return o.supply().quota()==0?"Повтор":left>0?"Лично":"До смены";
        if (o.kind()==Kind.FIRST) return "Лично · первый заказ";
        if (o.kind()==Kind.PERSONAL) return "Лично · на смену";
        return left>0 ? "Партий "+left+"/"+o.limit() : "До новой смены";
    }

    static String conditions(Offer o,int left) {
        if(o.repeatable()&&o.supply().quota()>0)return "Личный запас за смену у двух продавцов · "+o.supply().quota()+". Своя доля есть у каждого.";
        if (o.repeatable()) return "Можешь менять ещё. Это не тратит твой личный заказ.";
        return switch (o.kind()) {
            case FIRST -> "Лично тебе. Один первый заказ на выбор во всём поселении. Он дождётся тебя.";
            case PERSONAL -> "Лично тебе. Один заказ на выбор у любого торговца за смену.";
            default -> "Общий запас для всех. Осталось партий: "+left+" из "+o.limit()+".";
        };
    }

    private static boolean matches(Offer o,int tab) {
        return tab==0 ? o.demand() : tab==1 ? o.sell() : o.swap();
    }

    static void browse(ServerPlayer p, Entity npc, ShopRole role, int tab, int requested, String note,boolean error) {
        if (!present(p,npc,role)) { Page.close(p); return; }
        long shift=active();
        CompoundTag shops=Ledger.data().getCompound("shops");
        String id=p.getStringUUID();
        Kind mine=personal(shops,id,shift);
        Bag bag=Bag.of(p);
        var all = schedule.get(role).stream().filter(o->OfferRules.visible(p,o)).toList();
        boolean guide=all.stream().anyMatch(Offer::repeatable);
        var held=p.getMainHandItem();
        var rows=all.stream().filter(o -> matches(o,tab) && (!o.personal() || o.kind()==mine))
            .sorted(Comparator.comparingInt(o->{
                int left=remaining(shops,id,shift,o);
                if(left==0)return 5;
                if(!o.sell()&&ItemStack.isSameItemSameComponents(o.goods().sample(),held))return 0;
                if(!o.sell()&&bag.count(o.goods().sample())>=o.goods().amount())return 1;
                return o.personal()||o.repeatable()?2:3;
            })).toList();
        int last=Math.max(0,rows.size()-1)/3, page=Math.clamp(requested,0,last);
        Page u=new Page(role.face,role.name+"  ·  "+role.place,bag.funds());
        for (int i=0;i<TABS.length;i++) {
            int width=68,target=i,x=16+i*width;
            boolean enabled=all.stream().anyMatch(o -> matches(o,target));
            if (i==tab) u.primary(x,43,width-4,19,TABS[i],()->browse(p,npc,role,tab,0,"",false));
            else u.button(x,43,width-4,19,TABS[i],enabled ? ()->browse(p,npc,role,target,0,"",false) : null);
        }
        Resident.tabs(u,p,npc,role,tab);
        // The caption belongs to the selected page, including sold-out rows.
        // A barter teaser on the paid shelf used to promise goods without coins.
        String greeting=Settlement.active(role.face)
            ? switch(tab){
                case 0 -> "Поставки   ·   сколько приму и сколько заплачу";
                case 1 -> "Покупка   ·   цена за всю партию";
                default -> "Обмен без доплаты";
            } : role.hello;
        if(tab==0&&!rows.isEmpty()){
            var first=rows.get(page*3);
            var g=first.goods();
            if(remaining(shops,id,shift,first)>0&&bag.count(g.sample())>=g.amount())
                greeting="Можно сдать сейчас · "+g.label()+" за "+first.price()+" мон.";
        } else if(tab==2&&guide&&!rows.isEmpty()){
            var first=rows.get(page*3);
            if(first.repeatable())greeting="Обмен без монет   ·   "+first.goods().label()+"  →  "+first.receive().label();
        }
        u.text(18,68,364,note.isEmpty()?greeting:note,note.isEmpty()?INK:error?RED:GREEN);
        if (rows.isEmpty()) u.wrap(31,107,330,3,"Сейчас здесь всё разобрали. Посмотри другие предложения или загляни в новую смену.");
        for (int k=0;k<3 && page*3+k<rows.size();k++) {
            Offer o=rows.get(page*3+k);
            int y=81+35*k, left=remaining(shops,id,shift,o);
            int available=o.sell()?bag.balance():bag.count(o.goods().sample());
            int total=OfferRules.total(p,o,1);
            boolean enough=available >= (o.sell()?total:o.goods().amount());
            u.note(16,y,368,32,o.personal()||o.repeatable()?"personal":"stock");
            u.bigIcon(23,y+6,20,o.goods().id(),o.goods().label()+" · "+o.line());
            u.text(49,y+6,o.repeatable()?123:179,"×"+o.goods().amount()+"  "+o.goods().name(),INK);
            boolean capped=limited(shops,id,shift,o);
            u.text(49,y+18,o.repeatable()?123:187,(capped?"Снова через "+opening(o)+" мин":stock(o,left))+(o.sell()?"":" · Есть "+available),left==0?RED:o.personal()||o.repeatable()?GREEN:RUST);
            if (o.repeatable()) {
                u.icon(174,y+8,o.receive().id(),o.line());
                u.text(193,y+6,102,o.receive().name(),GREEN);
                u.text(193,y+18,100,"×"+o.receive().amount()+"  ·  за обмен",INK);
            } else if (o.swap()) {
                u.icon(239,y+8,o.receive().id(),"Получишь: "+o.receive().label());
                u.text(258,y+12,37,"×"+o.receive().amount(),GREEN);
            } else {
                u.bigIcon(234,y+4,12,"frostmarket:coin",total+" мон. за всю партию");
                u.text(250,y+6,44,(o.sell()?"−":"+")+total,o.sell()?RUST:GREEN);
                u.text(235,y+18,60,"за партию",INK);
            }
            Runnable detail = ()->details(p,npc,role,tab,page,o,shift);
            boolean help=left==0&&!alternative(o).isEmpty();
            String label=left==0?(help?"Замена":"Закрыто"):o.sell()?"Купить":o.swap()?"Обменять":"Сдать";
            boolean firstHand=o.kind()==Kind.FIRST&&left>0&&total==1&&
                held.getCount()==o.goods().amount()&&ItemStack.isSameItemSameComponents(o.goods().sample(),held);
            if(firstHand){
                var seen=held.copy();int slot=p.getInventory().selected;
                u.primary(297,y+5,82,22,"Сдать "+held.getCount(),"Отдать ровно то, что в руке. Получишь одну монету.",()->{
                    if(!ItemStack.matches(seen,p.getMainHandItem())){
                        browse(p,npc,role,tab,page,"В руке уже другая вещь. Проверь заказ.",true);
                        return;
                    }
                    accept(p,npc,role,tab,page,o,shift,"",1,total,slot);
                });
            } else if (enough && left>0) u.primary(297,y+5,82,22,label,o.line(),detail);
            else u.button(297,y+5,82,22,left>0?"Условия":label,o.line(),left>0||help?detail:null);
        }
        boolean freight=Haul.tab(u,p,npc,role,tab,shift);
        if(last>0) {
            u.button(16,190,67,22,"Назад",page>0?()->browse(p,npc,role,tab,page-1,"",false):null);
            u.text(94,197,47,(page+1)+" / "+(last+1));
            u.button(139,190,67,22,"Дальше",page<last?()->browse(p,npc,role,tab,page+1,"",false):null);
            if(!guide&&!freight&&!Settlement.active(role.face))u.text(214,197,165,"Смена через "+time());
        } else if(Settlement.active(role.face)){
            String bottom=tab==0?(mine==Kind.FIRST?"Первый заказ твой · один на все лавки":mine==null?"Личный заказ сдан":"Личная заявка только для тебя"):
                tab==1?"Запас общий для всех":"Обмен без доплаты";
            u.wrap(20,191,guide||freight?183:360,2,bottom);
        } else {
            u.wrap(20,191,guide||freight?183:360,2,!note.isEmpty()&&!error ? role.thanks : tab==0
                ? (mine==null ? "Личный заказ сдан. Можно ещё закрыть общие партии." : mine==Kind.FIRST ? "Первая монета одна на весь посёлок. Дальше у тебя будет свой заказ каждую смену." :
                  "Личный заказ никто не перехватит. Остальные партии общие.")
                : tab==1 ? "Цена указана за всю партию. Перед оплатой увидишь, откуда спишутся монеты."
                : "Отдай указанную партию и забери товар. Монеты не нужны.");
        }
        if(guide&&!freight)u.button(214,190,166,22,"Рецепты обмена","Что принести в лавку и что можно сделать из полученного",
            ()->SupplyGuide.show(p,role.face,()->browse(p,npc,role,tab,page,"",false),()->browse(p,npc,role,2,0,"",false)));
        u.hint((error?note:"Смена через "+time()+" · "+(tab==0?(mine==null?"Личный заказ сдан.":"Одна личная поставка за смену."):tab==1?"Запас общий для всех.":"Без доплаты.")));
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

    private static void party(Page u,int x,int width,String title, Goods goods,int count,boolean incoming,int lots) {
        u.panel(x,74,width,44);
        String heading=goods==null?title:title+"   ×"+(goods.amount()*lots);
        u.text(x+7,80,width-14,heading,incoming?GREEN:RUST);
        if(goods==null){
            u.icon(x+6,95,"frostmarket:coin","Монета удачи");
            u.text(x+28,99,width-34,"Монеты · "+count);
        } else {
            u.icon(x+6,95,goods.id(),goods.name()+" × "+(goods.amount()*lots));
            // Give long item names a second line before payment.
            if(goods.name().length()*7<=width-34)u.text(x+28,99,width-34,goods.name());
            else u.wrap(x+28,94,width-34,2,goods.name());
        }
    }

    static void details(ServerPlayer p, Entity npc, ShopRole role, int tab,int page, Offer o,long shift) {
        details(p,npc,role,tab,page,o,shift,1);
    }

    private static void details(ServerPlayer p,Entity npc,ShopRole role,int tab,int page,Offer o,long shift,int lots) {
        if (!present(p,npc,role)) { Page.close(p); return; }
        Runnable back=()->browse(p,npc,role,tab,page,"",false);
        if (active()!=shift) { browse(p,npc,role,tab,page,EXPIRED,true); return; }
        int left=remaining(Ledger.data().getCompound("shops"),p.getStringUUID(),shift,o);
        Bag bag=Bag.of(p);
        int owned=o.sell()?bag.balance():bag.count(o.goods().sample());
        int total=OfferRules.total(p,o,lots);
        int need=o.sell()?total:o.goods().amount()*lots;
        Page u=new Page(role.face,role.name+"  ·  "+(o.sell()?"Покупка":o.swap()?"Обмен":"Поставка"),bag.funds());
        u.skin("letter");
        u.wrap(18,47,364,2,o.line());
        int debitWidth=o.swap()?179:o.sell()?114:244;
        party(u,16,debitWidth,"Отдаёшь",o.sell()?null:o.goods(),total,false,lots);
        party(u,26+debitWidth,358-debitWidth,"Получаешь",o.sell()?o.goods():o.receive(),total,true,lots);
        boolean leather=role.face.equals("sable")&&o.goods().item()==net.minecraft.world.item.Items.LEATHER&&o.demand()&&
            owned>=need&&owned-need<fee(false).leather();
        boolean capped=limited(Ledger.data().getCompound("shops"),p.getStringUUID(),shift,o);
        String other=alternative(o);
        int importStock=o.repeatable()?o.supply().allowance(Ledger.data().getCompound("shops"),p.getStringUUID(),shift):0;
        String availability=o.repeatable()&&o.supply().quota()>0?
            "Твои партии на обе лавки · "+importStock+" из "+o.supply().quota()+". Пополнение через "+time()+".":
            left==0&&!other.isEmpty()?other:opening(o)>0?
            "Общий запас · "+left+" из 6. По две в руки ещё "+opening(o)+" мин, затем без ограничения.":conditions(o,left);
        u.wrap(19,125,362,2,leather?"Для пошива останется "+(owned-need)+" из "+fee(false).leather()+
            " кож. Сохрани их и сдай уголь Йети или брёвна Бобру.":availability);
        String source=o.sell() ? (owned<need?"При себе "+owned+" монет. Нужно "+need+".":debit(bag,need))
            : "При себе "+owned+" из "+need+". Только обычные вещи без изменений, включая вторую руку.";
        u.wrap(19,150,362,2,source);
        String problem=capped?"Уже взял две. Снова можно через "+opening(o)+" мин.":left==0?(o.repeatable()?"Новая поставка через "+time():"Партию уже разобрали."):owned<need?"Не хватает · "+(need-owned):exchange(bag,o,lots,total);
        String after=o.swap()? "Останется сырья · "+(owned-need): "После сделки · "+bag.balance()+" мон.";
        u.text(19,175,361,problem!=null?problem:o.repeatable()?after+"   ·   Без монет":after+"   ·   "+(o.personal()?"Личный заказ": "Останется партий · "+(left-1)),problem!=null?RED:GREEN);
        u.button(16,192,109,22,leather?"Оставить кожу":"Назад",()->{MarketEvents.cue(p,role.face,"decline");back.run();});
        String action=o.sell()?"Купить за "+total+" мон.":o.swap()?"Обменять партию":"Сдать за "+o.price()+" мон.";
        boolean bulk=o.repeatable() && o.limit()>1;
        if (bulk) {
            int target=lots==1?2:1;
            u.button(132,192,94,22,target==1?"Одна партия":"Две партии",
                "Изменить размер обмена и проверить итог",()->details(p,npc,role,tab,page,o,shift,target));
            action="Взять кварц × "+(lots*o.receive().amount());
        }
        int start=bulk?233:132;
        u.primary(start,192,384-start,22,action,problem==null?()->accept(p,npc,role,tab,page,o,shift,source,lots,total):null);
        u.hint(leather?"Другой заработок виден на доске в разделе спроса.":"До смены около "+time()+". Рюкзаки и сундуки не открываем.");
        u.show(p);
    }

    /** Only the six village desks are public. Attached actors have separate, local stock. */
    static Map<ShopRole,List<Offer>> settlement() {
        active();
        var publicOffers=new LinkedHashMap<ShopRole,List<Offer>>();
        for(var e:schedule.entrySet()) if(e.getKey().resident()) publicOffers.put(e.getKey(),e.getValue().stream().filter(OfferRules::publicStock).toList());
        return publicOffers;
    }

    static void summary(ServerPlayer p) {
        if(Page.atBoard(p)) Demand.open(p);
    }
}
