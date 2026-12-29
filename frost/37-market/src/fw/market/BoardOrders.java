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
        supply.25=minecraft:piston|Поршни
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
            // The catalogue is the only source of this name. Keep the full label
            // for the hand-off and tooltip, even when the pinned note is narrow.
            String label=safe(parts[1],96);
            if(!label.isBlank())catalog.add(new Supply(id.toString(),label));
        }
    }
    static boolean available(){return !catalog.isEmpty();}
    // The local whitelist and batch cap also apply to pre-filled orders.
    static boolean canRequest(ShopCatalog.Goods goods,int missing){
        return missing>0 && missing<=Math.min(batch,goods.sample().getMaxStackSize())
            && catalog.stream().anyMatch(s->s.item.equals(goods.id()));
    }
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
    static ItemStack template(CompoundTag a){
        var id=ResourceLocation.tryParse(a.getString("item"));
        if(id==null)return ItemStack.EMPTY;
        return BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }
    static boolean listed(CompoundTag a){
        return catalog.stream().anyMatch(row->row.item.equals(a.getString("item")))&&
            a.getInt("qty")>0&&a.getInt("qty")<=capacity(a)&&!template(a).isEmpty();
    }
    static boolean available(CompoundTag a,ServerPlayer p){
        return !a.contains("remainingOnHold")&&sameProduct(a,p.getServer());
    }
    private static boolean sameProduct(CompoundTag a,net.minecraft.server.MinecraftServer server){
        try{
            var sample=template(a);
            return !sample.isEmpty()&&a.getInt("qty")>0&&a.getInt("qty")<=sample.getMaxStackSize()
                &&sample.isItemEnabled(server.getWorldData().enabledFeatures())
                &&(!a.contains("plain")||sample.save(server.registryAccess()).equals(a.get("plain")));
        }catch(RuntimeException invalid){return false;}
    }
    // Item availability changes at registry load. Only freeze the affected contract.
    // The form's whitelist, today's tariff and a renamed translation do not change a signed deal.
    static void reconcile(net.minecraft.server.MinecraftServer server)throws java.io.IOException{
        var all=posts(Ledger.data());
        var changed=new LinkedHashMap<String,Boolean>();
        for(String key:all.getAllKeys()){
            var a=all.getCompound(key);int phase=a.getInt("state");
            if(phase!=TAKEN&&!(phase==OPEN&&a.getBoolean("funded")))continue;
            boolean paused=a.contains("remainingOnHold");
            if(!paused&&a.getLong("end")<=Ledger.now())continue;
            if(paused==sameProduct(a,server))changed.put(key,!paused);
        }
        if(changed.isEmpty())return;
        String err=Ledger.update(root->{
            var posts=posts(root);
            for(var change:changed.entrySet()){
                var a=posts.getCompound(change.getKey());
                if(change.getValue()){
                    a.putLong("remainingOnHold",a.getLong("end")-Ledger.now());
                    state(a,a.getInt("state"),Long.MAX_VALUE);
                }else{
                    state(a,a.getInt("state"),Math.addExact(Ledger.now(),a.getLong("remainingOnHold")));
                    a.remove("remainingOnHold");
                }
            }
            return null;
        });
        if(err!=null)throw new java.io.IOException("Нельзя сохранить сроки при смене модов");
    }
    static void freeze(ServerPlayer p,CompoundTag a){
        a.put("plain",template(a).save(p.registryAccess()));a.putUUID("contract",UUID.randomUUID());
    }
    static void fact(CompoundTag root,CompoundTag a,UUID actor,String name,String kind,int amount){
        if(!a.hasUUID("contract"))a.putUUID("contract",UUID.randomUUID());
        MarketEvents.record(root,a.getUUID("contract"),actor,name,"board",a.getString("item"),a.getInt("qty"),kind,amount,0);
    }
    static int held(UUID actor){
        int total=0;
        var list=posts(Ledger.data());
        for(var key:list.getAllKeys()){
            var a=list.getCompound(key);String who=actor.toString();
            if(a.getInt("state")==TAKEN){
                if(a.getString("buyer").equals(who))total+=split(a).rest();
                if(a.getString("worker").equals(who))total+=split(a).bond();
            }
            if(a.getInt("state")==OPEN&&a.getBoolean("funded")&&a.getString("buyer").equals(who))total+=a.getInt("cost");
        }
        return total;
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

    /** Display, settlement and the expired order handler read the same signed figures. */
    private record Split(int cost,int advance,int bond,int agreedFee) {
        int rest(){return cost-advance;}
        int held(){return rest()+bond;}
        int fee(){return Math.clamp(agreedFee,1,held());}
        int refund(){return held()-fee();}
    }
    private static Split split(CompoundTag a){
        return new Split(a.getInt("cost"),a.getInt("adv"),a.getInt("bond"),a.getInt("fee"));
    }
    private static void outcomes(Page u,CompoundTag a,int y){
        var s=split(a);
        u.text(19,y,363,"При сдаче +"+s.held()+" · оплата "+s.rest()+" и возврат залога "+s.bond()+". Всего заработок "+s.cost()+".",GREEN);
        u.text(19,y+13,363,"Срыв · заказчику "+s.refund()+", у исполнителя аванс "+s.advance()+", сбор "+s.fee(),RED);
    }
    static String goodsLabel(CompoundTag a){return a.getInt("qty")+" × "+a.getString("label");}
    static String headline(CompoundTag a){
        String name=goodsLabel(a);
        if(name.length()<=34)return name;
        int n=33;
        if(Character.isHighSurrogate(name.charAt(n-1)))n--;
        return name.substring(0,n).stripTrailing()+"…";
    }
    private static void amounts(Page u,CompoundTag a,int y,boolean signed){
        String[] icons={"advance","pledge","reserve"};
        String[] titles={signed?"Уже выдано":"Аванс","Залог",signed?"Удержано":"В резерв"};
        String[] tips={"Аванс из цены партии. Остаётся у исполнителя даже при срыве.",
            "Вносит исполнитель. Получит обратно при сдаче.",
            "Остаток оплаты и залог до сдачи или срыва."};
        int[] values={a.getInt("adv"),a.getInt("bond"),split(a).held()};
        for(int i=0;i<3;i++){
            int x=16+124*i;
            u.panel(x,y,120,23);u.icon(x+5,y+3,"frostmarket:"+icons[i],tips[i]);
            u.text(x+24,y+7,93,titles[i]+" "+values[i],i==1?RED:GREEN);
        }
    }
    static void terms(ServerPlayer p,CompoundTag shown,String guest,boolean sign,String msg){
        var a=find(id(shown));
        boolean buyer=mine(p,a);
        if(!Board.open(a)||a.getBoolean("funded")||!a.getBoolean("order")||shown.getInt("rev")!=a.getInt("rev")
            ||guest!=null&&(!mail(a).contains(guest)||!buyer&&!guest.equals(uid(p))||guest.equals(a.getString("buyer")))){
            reject(p,STALE);return;
        }
        if(!buyer&&guest!=null&&sign&&busy(Ledger.data(),p)){
            terms(p,a,guest,false,"Заверши текущий заказ или забери товар в «Мои».");return;
        }
        if(!Page.atBoard(p)){reject(p,"Для подписания встретьтесь у доски.");return;}
        boolean waiting=sign&&!buyer&&guest!=null;
        boolean occupied=guest!=null&&busy(Ledger.data(),p);
        String other=guest==null?"Условия поставки":buyer?"Исполнитель · "+mail(a).getCompound(guest).getString("guest"):"Заказчик · "+a.getString("by");
        Page u=new Page("letter",waiting?"Ждём заказчика":"Подпись у доски",other);
        u.skin("way_contract");
        var amount=split(a);
        u.bigIcon(24,38,25,sampleIcon(a),goodsLabel(a)+"\nОбычная партия, без изменений");
        if(goodsLabel(a).length()>29){
            u.wrap(57,37,206,2,goodsLabel(a),GREEN);
            u.text(57,59,206,"Обычный товар без изменений");
        }else{
            u.text(57,39,207,goodsLabel(a),GREEN);
            u.text(57,53,206,"Обычный товар без изменений");
        }
        u.text(269,40,107,"Срок сдачи",RED);
        u.text(269,53,107,a.getInt("minutes")+" мин от оплаты");
        u.text(24,77,152,"Исполнитель получит",GREEN);
        u.icon(24,90,"frostmarket:advance","Из цены заказа. Исполнитель оставит аванс даже при срыве.");
        u.text(45,94,134,"Аванс сразу  +"+amount.advance());
        u.text(25,108,150,"При сдаче  +"+amount.rest());
        u.icon(198,74,"frostmarket:pledge","Исполнитель вносит залог при подписании. Деньги вернутся при сдаче.");
        u.text(220,78,157,"Залог при подписи  −"+amount.bond(),RED);
        u.text(200,94,179,"Возврат залога  +"+amount.bond(),GREEN);
        u.text(200,110,178,"На руки при сдаче  "+amount.held());
        u.text(200,122,176,"Оплата "+amount.rest()+" и залог "+amount.bond(),GREEN);
        u.text(24,141,352,"Срыв · заказчику "+amount.refund()+", исполнителю аванс "+amount.advance()+", сбор "+amount.fee()+".",RED);
        u.wrap(24,155,352,2,occupied?"У тебя уже есть заказ или возврат. Заверши его в «Мои» и вернись к письму.":waiting?"Подпись действует "+signTime+" с у доски. Дождись оплаты. Закроешь лист — снимешь подпись.":
            guest==null?"Сначала договоритесь в письмах. Оба подписывают у доски. Товар сдаёт здесь исполнитель и только он может отказаться.":
            buyer?"Исполнитель подпишет первым. Внеси всю оплату. Забери партию у доски в «Мои». Отказаться сможет только исполнитель.":
            "Останься у доски до оплаты. Сдать партию можно без заказчика. Только ты сможешь отказаться.");
        u.text(24,119,151,"Заработок  "+amount.cost()+" мон.",GREEN);
        u.button(16,190,126,23,waiting?"Снять подпись":"Назад",()->{
            signatures.remove(p.getUUID());
            if(guest==null)view(p,id(a),null);else thread(p,id(a),guest,0,"","",null);
        });
        if(occupied)u.primary(158,190,226,23,"К моим заказам",()->mineList(p));
        else if(guest!=null&&!waiting){
            if(buyer)u.seal(158,190,226,23,"Внести "+a.getInt("cost")+" и заключить","Проверь цену партии и залог",()->book(p,a,guest));
            else u.primary(158,190,226,23,"Подписать · залог "+a.getInt("bond"),()->terms(p,a,guest,true,null));
        }else if(waiting)u.text(151,197,225,"Деньги уйдут по двум подписям.",RED);
        hint(u,msg,Bag.of(p).funds());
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
            if(a==null||a.getBoolean("funded")||!a.getBoolean("order")||!mine(buyer,a)||mine(seller,a)||!mail(a).contains(guest)||!uid(seller).equals(guest)
                ||!sig.valid()||!Page.atBoard(buyer)||buyer.level()!=seller.level()||buyer.distanceToSqr(seller)>100)return STALE;
            if(busy(root,buyer)||busy(root,seller))return "Сначала завершите прежний заказ в «Мои».";
            if(MarketEvents.personal(seller,a.getString("item")))return "У исполнителя личный предмет. Менять его нельзя.";
            if(!listed(a))
                return "Товар или размер партии недоступен. Измени заказ.";
            var split=split(a);
            int advance=split.advance(),bond=split.bond();
            if(!b.pay(split.cost()))return "Не хватает монет на заказ.";
            if(bond>0&&!s.pay(bond)||advance>0&&!s.credit(advance))return "Исполнитель пока не может внести залог или взять аванс.";
            freeze(buyer,a);
            a.putString("worker",guest);
            fact(root,a,buyer.getUUID(),"contract_signed","hold",split.rest());
            if(bond>0)fact(root,a,seller.getUUID(),"pledge","hold",bond);
            if(advance>0)fact(root,a,seller.getUUID(),"advance","transfer",advance);
            state(a,TAKEN,Ledger.now()+1200L*a.getInt("minutes"));
            // Other replies remain private, and can never become alternate recipients.
            var chosen=mail(a).getCompound(guest);chosen.remove("toBuyer");chosen.remove("toGuest");
            for(var k:mail(a).getAllKeys())mail(a).getCompound(k).remove("toBuyer");
            return null;
        });
        if(err!=null){terms(buyer,shown,guest,false,err);return;}
        signatures.remove(seller.getUUID());
        view(buyer,id(shown),"Поставка оформлена. Забери готовую партию у доски.");
        view(seller,id(shown),"Договор подписан. Сдача у доски во вкладке «Мои».");
    }

    static void fail(CompoundTag root,CompoundTag a){
        if(a.getInt("state")!=TAKEN)return;
        // The signed fee is frozen with the contract. No cancellation by the buyer.
        int refund=split(a).refund();
        root.putLong("failedFees",root.getLong("failedFees")+split(a).fee());
        if(refund>0)Ledger.queue(root,UUID.fromString(a.getString("buyer")),refund,"board-return-"+id(a));
        a.putBoolean("buyerNew",true); mail(a).getCompound(a.getString("worker")).putBoolean("toGuest",true);
        fact(root,a,UUID.fromString(a.getString("buyer")),"failed","return",refund);
        finish(root,a,FAILED);
    }
    private static void settle(ServerPlayer p,CompoundTag shown,boolean refuse){
        boolean buyer=mine(p,shown);
        String err=Ledger.commit(p,(root,b)->{
            var a=checked(root,shown,buyer?GOODS:TAKEN);
            if(a==null||!Page.atBoard(p)||!a.getBoolean("order")||!(buyer?mine(p,a):worker(p,a)))return STALE;
            int qty=a.getInt("qty"); ItemStack stack=template(a);
            if(!available(a,p)&&!refuse)return "Товар недоступен. Партия сохранена.";
            if(buyer){
                if(!b.add(stack.copyWithCount(qty)))return "Освободи место для партии и попробуй снова.";
                fact(root,a,p.getUUID(),"order_collected","delivery",0);
                finish(root,a,DONE);
            }else if(refuse){
                fail(root,a);
            }else{
                if(MarketEvents.personal(p,a.getString("item"))||!b.take(stack,qty))return "Нужна вся партия без переименований и изменений.";
                if(!b.credit(split(a).held()))return "Освободи место для оплаты. Товар остался у тебя.";
                fact(root,a,p.getUUID(),"supplied","transfer",split(a).rest());
                if(split(a).bond()>0)fact(root,a,p.getUUID(),"pledge_return","return",split(a).bond());
                state(a,GOODS,Long.MAX_VALUE);a.putBoolean("buyerNew",true);
            }
            return null;
        });
        view(p,id(shown),err==null?(buyer?"Партия получена.":refuse?"Заказ отменён.":"Партия принята, плата и залог выданы."):err);
    }
    static void active(ServerPlayer p,CompoundTag a,String msg){
        boolean buyer=mine(p,a);int phase=a.getInt("state");
        if(!buyer&&!worker(p,a)){reject(p,STALE);return;}
        String guest=a.getString("worker"),peer=buyer?mail(a).getCompound(guest).getString("guest"):a.getString("by");
        Page u=new Page("letter",goodsLabel(a),status(a)+" · "+peer);
        u.skin("contract");
        u.panel(16,45,368,31);picture(u,a,23,52);
        u.text(46,51,334,a.getString("title"),GREEN);
        u.text(46,63,333,"Цена партии "+a.getInt("cost")+" мон. · аванс "+a.getInt("adv")+" уже передан");
        if(phase==TAKEN){
            amounts(u,a,79,true);
            int have=buyer||!available(a,p)?0:Bag.of(p).count(template(a)),need=a.getInt("qty");
            u.wrap(18,106,364,3,!available(a,p)?"Вариант недоступен. Договор и деньги сохранены. Срок продолжится после возврата предмета.":
                buyer?"Исполнитель сам приносит партию. Вернись к доске во вкладку «Мои». Забрать может только заказчик.":
                (have>=need?"Всё на месте. Сдашь "+need+" шт., останется "+(have-need)+".":"При тебе "+have+" из "+need+" шт. Не хватает "+(need-have)+".")+" Заказчик может быть офлайн.");
            outcomes(u,a,141);
            if(!buyer){
                u.button(16,172,111,17,"Сверить часы","Проверить остаток времени и товар",()->view(p,id(a),null));
                u.button(210,172,174,17,"Отказаться от заказа",()->confirmRefusal(p,a));
                u.primary(218,193,166,21,"Сдать · получить "+split(a).held(),available(a,p)&&have>=need?()->settle(p,a,false):null);
            }else u.button(218,193,166,21,"Обновить",()->view(p,id(a),null));
        }else{
            if(phase==FAILED){
                u.art(294,91,76,76,"cancelled");
                u.text(18,87,268,"Срыв поставки · сбор "+split(a).fee()+" мон.",RED);
                u.wrap(18,103,267,7,"Аванс остался у исполнителя. Возврат заказчику с учётом залога — "+(split(a).refund())+" мон. Выдача при посещении доски в выживании, когда есть место.");
            }else{
                u.art(294,91,76,76,"approved");
                u.text(18,87,269,"Заработок "+split(a).cost()+" · аванс "+split(a).advance()+" + остаток "+split(a).rest(),GREEN);
                u.text(18,102,269,"При сдаче +"+split(a).held()+" · включая залог "+split(a).bond(),GREEN);
                u.wrap(18,121,266,5,phase==GOODS&&!available(a,p)?"Товар временно недоступен. Партия закреплена за заказчиком без ограничения срока.":phase==GOODS?"Вся партия хранится у доски до личного получения заказчиком. Новый заказ покупателя доступен после получения.":"Заказчик забрал товар. Операция завершена.");
                if(phase==GOODS&&buyer)u.primary(218,193,166,21,"Забрать партию",available(a,p)?()->settle(p,a,false):null);
            }
        }
        u.button(16,193,84,21,"К списку",()->Board.open(p));
        if(!a.getBoolean("funded"))u.button(104,193,102,21,"Письма",()->thread(p,id(a),guest,0,"","",null));
        hint(u,msg,"Согласованный товар сверяется по виду и свойствам.");
        u.show(p);
    }
    private static void confirmRefusal(ServerPlayer p,CompoundTag a){
        Page u=new Page("letter","Отказ от поставки",goodsLabel(a));
        u.skin("contract");
        u.text(19,54,362,"Закрыть договор без сдачи?",RED);
        u.wrap(19,76,359,7,"Полученный аванс "+a.getInt("adv")+" мон. останется у тебя. Залог "+a.getInt("bond")+" мон. удерживается. Заказчику вернётся "+(split(a).refund())+" с учётом залога и сбора в "+split(a).fee()+" мон. Отменить это решение нельзя.");
        u.primary(16,188,171,24,"Сохранить заказ",()->view(p,id(a),null));
        u.button(198,188,186,24,"Отказаться от заказа",()->settle(p,a,true));
        u.hint("Получатель выплаты назначен при подписании.");u.show(p);
    }
}
