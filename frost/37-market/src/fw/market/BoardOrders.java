package fw.market;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import static fw.market.Board.*;

/** A signed order is never a general-purpose container. Its deliverable is exactly one plain supply stack. */
final class BoardOrders {
    private BoardOrders(){}
    static final String DEFAULTS="""
        supply.01=minecraft:iron_ingot|Железо
        supply.02=minecraft:copper_ingot|Медь
        supply.03=minecraft:gold_ingot|Золото
        supply.04=minecraft:redstone|Редстоун
        supply.05=minecraft:diamond|Алмаз
        supply.06=minecraft:amethyst_shard|Аметист
        supply.07=minecraft:coal|Уголь
        supply.08=minecraft:obsidian|Обсидиан
        supply.09=minecraft:spruce_log|Бревно ели
        supply.10=minecraft:glass|Стекло
        supply.11=minecraft:stone_bricks|Кам. кирпич
        supply.12=minecraft:torch|Факел
        supply.13=minecraft:leather|Кожа
        supply.14=minecraft:string|Нить
        supply.15=minecraft:paper|Бумага
        supply.16=minecraft:arrow|Стрела
        supply.17=minecraft:cooked_cod|Жар. треска
        supply.18=minecraft:cooked_salmon|Жар. лосось
        supply.19=minecraft:bread|Хлеб
        supply.20=minecraft:cooked_beef|Стейк
        supply.21=create:andesite_alloy|Сплав
        supply.22=create:cogwheel|Шестерня
        supply.23=create:brass_ingot|Латунь
        supply.24=create:shaft|Вал
        """;
    private record Supply(String item,String name){
        void use(CompoundTag d){d.putString("item",item);d.putString("label",name);}
    }
    private static final List<Supply> catalog=new ArrayList<>();
    static void load(Properties settings) throws java.io.IOException {
        catalog.clear();
        if(settings.stringPropertyNames().stream().noneMatch(s->s.startsWith("supply.")))
            settings.load(new java.io.StringReader(DEFAULTS));
        for(var k:new TreeSet<>(settings.stringPropertyNames())){
            if(!k.startsWith("supply."))continue;
            String[] parts=settings.getProperty(k).split("[|]",2);
            if(parts.length!=2||parts[1].isBlank())continue;
            var id=ResourceLocation.tryParse(parts[0].strip());
            if(id==null||!BuiltInRegistries.ITEM.containsKey(id))continue;
            var stack=new ItemStack(BuiltInRegistries.ITEM.get(id));
            if(stack.isEmpty()||stack.getMaxStackSize()<2||Cash.blocked(stack)!=null||Cash.sheet(stack))continue;
            catalog.add(new Supply(id.toString(),safe(parts[1],26)));
        }
    }
    static boolean available(){return !catalog.isEmpty();}
    static String nameOf(ItemStack sample){
        String id=Cash.id(sample);
        for(var s:catalog)if(s.item.equals(id))return s.name;
        return Cash.label(sample.getItem().getDescription());
    }
    static int capacity(CompoundTag d){return Math.min(batch,template(d).getMaxStackSize());}
    static void defaults(CompoundTag d){
        catalog.getFirst().use(d);
        d.putString("n",Integer.toString(Math.min(capacity(d),8)));
        d.putString("r",Integer.toString(Math.min(maxPrice,2)));d.putString("a","0");d.putString("b","0");
    }
    private record Signature(ServerPlayer player, String ad, int rev, long until, Page page) {
        boolean valid(){
            var current=Board.find(ad);
            return Ledger.now()<until&&Board.open(current)&&current.getInt("rev")==rev
                &&Page.current(player,page)&&Page.atBoard(player);
        }
    }
    private static final Map<UUID,Signature> signatures=new HashMap<>();
    static void reset(){signatures.clear();}
    static void expireSignatures(){
        signatures.values().removeIf(s->{
            if(s.valid())return false;
            if(Page.current(s.player,s.page)){
                if(Board.open(Board.find(s.ad)))Board.view(s.player,s.ad,"Подпись истекла или условия изменились. Деньги при тебе.");
                else reject(s.player,"Договор уже недоступен. Деньги при тебе.");
            }
            return true;
        });
    }

    static void goods(ServerPlayer p,CompoundTag d){goods(p,d,0);}
    private static void goods(ServerPlayer p,CompoundTag d,int page){
        Page u=new Page("letter","Товар для заказа","Одна партия · только обычные вещи без изменений");
        for(int i=0;i<20&&page*20+i<catalog.size();i++){
            int x=16+(i%4)*93,y=44+29*(i/4);
            var entry=catalog.get(page*20+i);
            u.button(x,y,90,25,"","Заказать · "+entry.name,()->{entry.use(d); Board.edit(p,d,null);});
            u.icon(x+3,y+4,entry.item,entry.name);
            u.text(x+22,y+8,66,entry.name);
        }
        u.button(16,193,111,21,"Назад",()->Board.edit(p,d,null));
        if(catalog.size()>20){
            u.button(226,193,50,21,"‹",page>0?()->goods(p,d,page-1):null);
            u.text(286,200,43,(page+1)+" / "+((catalog.size()+19)/20));
            u.button(334,193,50,21,"›",(page+1)*20<catalog.size()?()->goods(p,d,page+1):null);
        }else u.text(137,199,244,"Другой товар? Договорись лично.");
        u.hint("Зачарования и особые свойства — только при личном обмене.");
        u.show(p);
    }
    private static ItemStack template(CompoundTag a){
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(a.getString("item"))));
    }
    static String validate(CompoundTag d){
        try{
            if(catalog.stream().noneMatch(s->d.getString("item").equals(s.item)))return "Выбери товар из списка.";
            int n=Integer.parseInt(d.getString("n")),cost=Integer.parseInt(d.getString("r"));
            int advance=Integer.parseInt(d.getString("a")),bond=Integer.parseInt(d.getString("b"));
            if(n<1||n>capacity(d))return "В партии от 1 до "+capacity(d)+" штук.";
            if(cost<1||cost>maxPrice)return "Цена партии от 1 до "+maxPrice+" монет.";
            if(advance<0||advance>=cost)return "Оставь хотя бы одну монету до сдачи.";
            if(bond<0||bond>cost)return "Залог от нуля до стоимости партии.";
            d.putInt("qty",n);d.putInt("cost",cost);d.putInt("adv",advance);d.putInt("bond",bond);
            d.putInt("minutes",deadline);
            d.putInt("fee",Math.min(cost-advance+bond,failureFee));
            return null;
        }catch(NumberFormatException ex){return "Впиши целые числа. Если залог не нужен, укажи 0.";}
    }

    private static int rest(CompoundTag a){return a.getInt("cost")-a.getInt("adv");}
    private static int held(CompoundTag a){return rest(a)+a.getInt("bond");}
    private static int fee(CompoundTag a){return Math.clamp(a.getInt("fee"),1,held(a));}
    private static String goodsLabel(CompoundTag a){return a.getString("label")+" × "+a.getInt("qty");}
    private static void amounts(Page u,CompoundTag a,int y,boolean signed){
        String[] icons={"advance","pledge","reserve"};
        String[] titles={signed?"У исполнителя":"Аванс","Залог",signed?"В резерве":"В резерв"};
        String[] tips={"Аванс из цены партии. Остаётся у исполнителя даже при срыве.",
            "Вносит исполнитель. Получит обратно при сдаче.",
            "Остаток оплаты и залог до сдачи или срыва."};
        int[] values={a.getInt("adv"),a.getInt("bond"),held(a)};
        for(int i=0;i<3;i++){
            int x=16+124*i;
            u.panel(x,y,120,23);u.icon(x+5,y+3,"frostmarket:"+icons[i],tips[i]);
            u.text(x+24,y+7,93,titles[i]+" "+values[i],i==1?RED:GREEN);
        }
    }
    static void terms(ServerPlayer p,CompoundTag shown,String guest,boolean sign,String msg){
        var a=find(id(shown));
        boolean buyer=mine(p,a);
        if(!Board.open(a)||!a.getBoolean("order")||shown.getInt("rev")!=a.getInt("rev")
            ||guest!=null&&(!mail(a).contains(guest)||!buyer&&!guest.equals(uid(p))||guest.equals(a.getString("buyer")))){
            reject(p,STALE);return;
        }
        if(!buyer&&guest!=null&&sign&&busy(Ledger.data(),p)){
            terms(p,a,guest,false,"Заверши текущий заказ или забери товар в «Мои».");return;
        }
        if(!Page.atBoard(p)){reject(p,"Для подписания встретьтесь у доски.");return;}
        boolean waiting=sign&&!buyer&&guest!=null;
        String other=guest==null?"Условия поставки":buyer?"Исполнитель · "+mail(a).getCompound(guest).getString("guest"):"Заказчик · "+a.getString("by");
        Page u=new Page("letter",waiting?"Ждём заказчика":"Подпись у доски",other);
        u.panel(16,44,368,27);picture(u,a,22,49);
        u.text(45,48,332,goodsLabel(a)+" · без изменений · "+a.getInt("minutes")+" мин",GREEN);
        u.text(45,59,333,"Проверяется только товар. Сдать и получить здесь.");
        amounts(u,a,74,false);
        u.text(18,100,365,"Заказчик платит "+a.getInt("cost")+". Сразу аванс, при сдаче "+rest(a)+" и залог.",GREEN);
        u.wrap(18,112,363,3,"При срыве аванс остаётся исполнителю. Заказчик получит у доски "+(held(a)-fee(a))+" мон. с учётом залога. Сбор "+fee(a)+" мон. Заказчик отменить заказ не может.");
        u.text(18,144,363,Bag.of(p).funds(),GREEN);
        u.wrap(18,157,362,3,waiting?"Подпись действует "+signTime+" с при открытом листе. Дождись, пока заказчик внесёт оплату. Уход снимает подпись.":
            guest==null?"Согласуйте условия в письмах. Для подписи нужны оба у доски. Здесь исполнитель сдаёт товар, заказчик забирает его позже.":
            buyer?"Когда исполнитель подпишет этот лист у доски, внеси награду. Готовую партию забери здесь в «Мои».":"Стой у доски после подписи. Когда заказчик внесёт оплату, начнётся срок сдачи. Покупатель при сдаче не нужен.");
        u.button(16,190,126,23,waiting?"Снять подпись":"Назад",()->{
            signatures.remove(p.getUUID());
            if(guest==null)view(p,id(a),null);else thread(p,id(a),guest,0,"","",null);
        });
        if(guest!=null&&!waiting){
            if(buyer)u.primary(158,190,226,23,"Внести "+a.getInt("cost")+" и заключить",()->book(p,a,guest));
            else u.primary(158,190,226,23,"Подписать · залог "+a.getInt("bond"),()->terms(p,a,guest,true,null));
        }else if(waiting)u.text(151,197,225,"Взносы только после двух подписей.",RED);
        hint(u,msg,"Сначала россыпь, затем вторая рука и кошельки.");
        u.show(p);
        if(waiting)signatures.put(p.getUUID(),new Signature(p,id(a),a.getInt("rev"),Ledger.now()+signTime*20L,u));
    }
    private static void book(ServerPlayer buyer,CompoundTag shown,String guest){
        Signature sig=signatures.get(UUID.fromString(guest));
        if(sig==null||!sig.ad.equals(id(shown))||sig.rev!=shown.getInt("rev")||!sig.valid()){
            terms(buyer,shown,guest,false,"Исполнитель должен открыть письма и подписать у доски.");return;
        }
        var seller=sig.player;
        String err=Ledger.pair(buyer,seller,(root,b,s)->{
            var a=checked(root,shown,OPEN);
            if(a==null||!a.getBoolean("order")||!mine(buyer,a)||mine(seller,a)||!mail(a).contains(guest)||!uid(seller).equals(guest)
                ||!sig.valid()||!Page.atBoard(buyer)||buyer.level()!=seller.level()||buyer.distanceToSqr(seller)>100)return STALE;
            if(busy(root,buyer)||busy(root,seller))return "Сначала завершите прежний заказ в «Мои».";
            if(catalog.stream().noneMatch(row->row.item.equals(a.getString("item")))||a.getInt("qty")>capacity(a))
                return "Товар или размер партии недоступен. Измени заказ.";
            int advance=a.getInt("adv"),bond=a.getInt("bond");
            if(!b.pay(a.getInt("cost")))return "Не хватает монет на заказ.";
            if(bond>0&&!s.pay(bond)||advance>0&&!s.credit(advance))return "Исполнитель пока не может внести залог или взять аванс.";
            a.putString("worker",guest);
            state(a,TAKEN,Ledger.now()+1200L*a.getInt("minutes"));
            // Other replies remain private, and can never become alternate recipients.
            var chosen=mail(a).getCompound(guest);chosen.remove("toBuyer");chosen.remove("toGuest");
            for(var k:mail(a).getAllKeys())mail(a).getCompound(k).remove("toBuyer");
            return null;
        });
        if(err!=null){terms(buyer,shown,guest,false,err);return;}
        signatures.remove(seller.getUUID());
        Page.chime(buyer);Page.chime(seller);
        view(buyer,id(shown),"Поставка оформлена. Забери готовую партию у доски.");
        view(seller,id(shown),"Договор подписан. Сдача у доски во вкладке «Мои».");
    }

    static void fail(CompoundTag root,CompoundTag a){
        if(a.getInt("state")!=TAKEN)return;
        // The signed fee is frozen with the contract. No cancellation by the buyer.
        int refund=held(a)-fee(a);
        root.putLong("failedFees",root.getLong("failedFees")+fee(a));
        if(refund>0)Ledger.queue(root,UUID.fromString(a.getString("buyer")),refund,"board-return-"+id(a));
        a.putBoolean("buyerNew",true); mail(a).getCompound(a.getString("worker")).putBoolean("toGuest",true);
        finish(root,a,FAILED);
    }
    private static void settle(ServerPlayer p,CompoundTag shown,boolean refuse){
        boolean buyer=mine(p,shown);
        String err=Ledger.commit(p,(root,b)->{
            var a=checked(root,shown,buyer?GOODS:TAKEN);
            if(a==null||!Page.atBoard(p)||!a.getBoolean("order")||!(buyer?mine(p,a):worker(p,a)))return STALE;
            int qty=a.getInt("qty"); ItemStack stack=template(a);
            if(stack.isEmpty()||qty<1||qty>stack.getMaxStackSize())return "Товар недоступен. Партия сохранена.";
            if(buyer){
                if(!b.add(stack.copyWithCount(qty)))return "Освободи место для партии и попробуй снова.";
                finish(root,a,DONE);
            }else if(refuse){
                fail(root,a);
            }else{
                if(!b.take(stack,qty))return "Нужна вся партия без переименований и изменений.";
                if(!b.credit(held(a)))return "Освободи место для оплаты. Товар остался у тебя.";
                state(a,GOODS,Long.MAX_VALUE);a.putBoolean("buyerNew",true);
            }
            return null;
        });
        if(err==null&&!refuse)Page.chime(p);
        view(p,id(shown),err==null?(buyer?"Партия получена.":refuse?"Заказ отменён.":"Партия принята, плата и залог выданы."):err);
    }
    static void active(ServerPlayer p,CompoundTag a,String msg){
        boolean buyer=mine(p,a);int phase=a.getInt("state");
        if(!buyer&&!worker(p,a)){reject(p,STALE);return;}
        String guest=a.getString("worker"),peer=buyer?mail(a).getCompound(guest).getString("guest"):a.getString("by");
        Page u=new Page("letter",goodsLabel(a),status(a)+" · "+peer);
        u.panel(16,45,368,31);picture(u,a,23,52);
        u.text(46,51,334,a.getString("title"),GREEN);
        u.text(46,63,333,"Цена партии "+a.getInt("cost")+" мон. · аванс "+a.getInt("adv")+" уже передан");
        if(phase==TAKEN){
            amounts(u,a,79,true);
            u.wrap(18,106,364,3,buyer?"Исполнитель сам приносит партию. За получением вернись к доске во вкладку «Мои». Забрать может только заказчик.":
                "Нужно "+a.getInt("qty")+" шт. без изменений, при тебе "+Bag.of(p).count(template(a))+". Сдай партию у доски за "+rest(a)+" и залог. Покупатель может забрать её позже.");
            u.wrap(18,139,364,3,"При отказе или опоздании аванс останется у исполнителя. Заказчику у доски вернётся "+(held(a)-fee(a))+" с учётом залога. Сбор "+fee(a)+" мон.");
            if(!buyer){
                u.button(16,172,111,17,"Сверить часы","Проверить остаток времени и товар",()->view(p,id(a),null));
                u.button(210,172,174,17,"Отказаться от заказа",()->confirmRefusal(p,a));
                u.primary(218,193,166,21,"Сдать за "+held(a)+" мон.",()->settle(p,a,false));
            }else u.button(218,193,166,21,"Обновить",()->view(p,id(a),null));
        }else{
            if(phase==FAILED){
                u.text(18,87,363,"Срыв поставки · сбор "+fee(a)+" мон.",RED);
                u.wrap(18,103,360,5,"Аванс остался у исполнителя. Возврат заказчику с учётом залога — "+(held(a)-fee(a))+" мон. Выдача при посещении доски в выживании, когда есть место.");
            }else{
                u.text(18,87,360,"Исполнителю выдано "+held(a)+" мон. с залогом. Резерв пуст.",GREEN);
                u.wrap(18,106,362,4,phase==GOODS?"Вся партия хранится у доски до личного получения заказчиком. Новый заказ покупателя доступен после получения.":"Заказчик забрал товар. Операция завершена.");
                if(phase==GOODS&&buyer)u.primary(218,193,166,21,"Забрать партию",()->settle(p,a,false));
            }
        }
        u.button(16,193,84,21,"К списку",()->Board.open(p));
        u.button(104,193,102,21,"Письма",()->thread(p,id(a),guest,0,"","",null));
        hint(u,msg,"Согласованный товар сверяется по виду и свойствам.");
        u.show(p);
    }
    private static void confirmRefusal(ServerPlayer p,CompoundTag a){
        Page u=new Page("letter","Отказ от поставки",goodsLabel(a));
        u.text(19,54,362,"Закрыть договор без сдачи?",RED);
        u.wrap(19,76,359,7,"Полученный аванс "+a.getInt("adv")+" мон. останется у тебя. Залог "+a.getInt("bond")+" мон. удерживается. Заказчику вернётся "+(held(a)-fee(a))+" с учётом залога и сбора в "+fee(a)+" мон. Отменить это решение нельзя.");
        u.primary(16,188,171,24,"Сохранить заказ",()->view(p,id(a),null));
        u.button(198,188,186,24,"Отказаться от заказа",()->settle(p,a,true));
        u.hint("Получатель выплаты назначен при подписании.");u.show(p);
    }
}
