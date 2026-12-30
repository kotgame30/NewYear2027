package fw.market;

import com.google.gson.JsonObject;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Bearer notes. Only a fixed vocabulary is accepted. No names, coordinates,
 * player text or map data can enter either the preview or the publication.
 * A fresh serial replaces the old one every time a slip leaves the counter. */
final class RavenPress {
    static final String NOTE="frostmarket:ink_leaf";
    private static DeferredHolder<Item,Leaf> leaf;
    static void register(DeferredRegister<Item> items){leaf=items.register("ink_leaf",Leaf::new);}
    private static final String TAG="press", SERIAL="fw_imprint", STALE="Лист уже сняли с продажи.",
        ROOM="Для листа нужна свободная ячейка.",WAIT="Здесь уже есть твой лист.";
    private static final String[] STOPS={"Лавка","Ателье","Шахта","Башня","Баня","Пирс"};
    private static final String[] NAMES={"лавки","ателье","шахты","башни","бани","пирса"};
    private static final String[] CARGO={"лес","уголь","металл","рыба","инструмент","шерсть","горючее","варево"};
    private static final String[] TALK={"ждут засаду","заметили пустой тайник","ищут попутчиков","слышали стрельбу",
        "торгуют с рук","ищут лекаря","видели ценный груз","просят проводника"};
    private static final String[] WAYS={"вдоль воды","напрямую","в обход по лесу","по гребню"};
    private record Tip(boolean rumour,int start,int finish,int cargo,int way){
        boolean valid(){
            return start>=0&&start<STOPS.length&&finish>=0&&finish<STOPS.length&&start!=finish&&
                cargo>=0&&cargo<CARGO.length&&way>=0&&way<WAYS.length;
        }
        void seal(CompoundTag row){
            row.putBoolean("heard",rumour);row.putInt("from",start);row.putInt("to",finish);
            row.putInt("cargo",cargo);row.putInt("way",way);
        }
        static Tip read(CompoundTag row){return new Tip(row.getBoolean("heard"),row.getInt("from"),
            row.getInt("to"),row.getInt("cargo"),row.getInt("way"));}
        String heading(){return (rumour?"Слух у ":"Рейс от ")+NAMES[start];}
        String line(){return rumour?"У "+NAMES[start]+" "+TALK[cargo]+".":STOPS[start]+" → "+STOPS[finish];}
        String detail(){return rumour?"Со слов прохожего":"Груз · "+CARGO[cargo]+" · "+WAYS[way];}
        Tip advance(int i){
            int a=start,b=finish,c=cargo,w=way;
            if(i==0){a=(a+1)%STOPS.length;if(a==b)b=(b+1)%STOPS.length;}
            if(i==1){do b=(b+1)%STOPS.length;while(a==b);}
            if(i==2)c=(c+1)%CARGO.length;
            if(i==3)w=(w+1)%WAYS.length;
            return new Tip(i==4?!rumour:rumour,a,b,c,w);
        }
    }
    private static class Leaf extends Item {
        Leaf(){super(new Properties().stacksTo(1));}
        @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> info,TooltipFlag f){
            info.add(Component.translatable("tooltip.frostmarket.ink_leaf").withColor(0xe4c077));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            var held=player.getItemInHand(hand);
            if(player instanceof ServerPlayer p&&Market.ready(p)&&!Page.busy(p)){
                var seen=held.copy();
                Page.open(p,()->ItemStack.matches(seen,p.getItemInHand(hand)),false,
                    ()->readable(p,find(Ledger.data(),seen),false));
            }
            return InteractionResultHolder.sidedSuccess(held,level.isClientSide);
        }
    }
    private static ItemStack print(UUID id){
        ItemStack sheet=new ItemStack(leaf.get());
        CustomData.update(DataComponents.CUSTOM_DATA,sheet,t->t.putUUID(SERIAL,id));
        return sheet;
    }
    private static UUID serial(ItemStack s){
        if(!s.is(leaf.get())||s.getCount()!=1)return null;
        var tag=s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        if(!tag.hasUUID(SERIAL))return null;
        UUID id=tag.getUUID(SERIAL);
        return ItemStack.matches(s,print(id))?id:null;
    }
    private static boolean fresh(CompoundTag t,long shift){return t.getLong("expires")>shift&&Tip.read(t).valid();}
    private static CompoundTag find(CompoundTag root,ItemStack s){
        UUID id=serial(s);
        if(id==null)return null;
        var t=root.getCompound(TAG).getCompound("leaves").getCompound(id.toString());
        return !t.hasUUID("seller")&&fresh(t,Shops.active())?t:null;
    }
    static boolean hasProceeds(ServerPlayer p){return owed(Ledger.data(),p)>0;}
    private static int owed(CompoundTag root,ServerPlayer p){
        return root.getCompound(TAG).getCompound("dues").getInt(p.getStringUUID());
    }
    private static int advance(int price){return price%4+1;}
    private static boolean there(ServerPlayer p,Entity e){
        var role=ShopRole.identify(e);
        return role!=null&&"crow".equals(role.face)&&Market.near(p,e)&&SiteBook.visible("crow");
    }
    private static boolean enabled(ServerPlayer p){return MarketEvents.service(p,"crow.press");}
    private static void sound(ServerPlayer p,boolean ok){
        MarketEvents.cue(p,"crow",ok?"approved":"denied");
        p.playNotifySound(ok?SoundEvents.BOOK_PUT:SoundEvents.BOOK_PAGE_TURN,SoundSource.NEUTRAL,.34f,ok?.89f:.68f);
    }
    private static void reveal(JsonObject form,CompoundTag row){
        var tip=Tip.read(row);
        form.addProperty("line",tip.line());form.addProperty("detail",tip.detail());
        form.addProperty("life",row.getLong("expires")-Shops.active());
        form.addProperty("origin",tip.start);form.addProperty("end",tip.rumour?-1:tip.finish);
    }
    private static void readable(ServerPlayer p,CompoundTag r,boolean purchase){
        var u=new Page("crow",r==null?"Чернила выцвели":Tip.read(r).heading(),purchase?"Лист в инвентаре":"Лист без подписи");u.skin("press");
        var form=u.form();form.addProperty("mode","read");
        if(r!=null)reveal(form,r);
        u.primary(116,193,166,24,"Сложить лист",()->Page.close(p));
        u.show(p);
    }
    private record Listing(String key,int price,Tip tip,boolean own,long end,long listing){}
    private static List<Listing> listings(ServerPlayer p,CompoundTag root,long shift){
        var result=new ArrayList<Listing>();
        var paper=root.getCompound(TAG).getCompound("leaves");
        for(String key:paper.getAllKeys()){
            var row=paper.getCompound(key);
            int price=row.getInt("price");
            if(fresh(row,shift)&&row.hasUUID("seller")&&price>0&&price<=4)
                result.add(new Listing(key,price,Tip.read(row),p.getUUID().equals(row.getUUID("seller")),row.getLong("expires"),row.getLong("listed")));
        }
        result.sort(Comparator.comparing(Listing::own).reversed().thenComparingLong(Listing::listing).thenComparing(Listing::key));
        return result;
    }
    private static void publish(ServerPlayer p,Entity e,int tab,Tip tip,int coins,long shift,ItemStack seen){
        String error=Ledger.commit(p,(root,b)->{
            if(!there(p,e)||!enabled(p)||Shops.active()!=shift||coins<1||coins>4||!tip.valid())return STALE;
            if(listings(p,root,shift).stream().anyMatch(Listing::own))return WAIT;
            var press=root.getCompound(TAG);var paper=press.getCompound("leaves");
            for(var k:List.copyOf(paper.getAllKeys()))if(!fresh(paper.getCompound(k),shift))paper.remove(k);
            var unique=UUID.randomUUID();
            if(seen==null){
                var run=press.getCompound("edition");
                if(run.getLong(p.getStringUUID())==shift+1)return "Один оттиск за смену.";
                if(!b.take(new ItemStack(Items.PAPER),1))return "Нужен один чистый лист.";
                run.putLong(p.getStringUUID(),shift+1);press.put("edition",run);
                var row=new CompoundTag();tip.seal(row);row.putLong("expires",shift+2);
                paper.put(unique.toString(),row);
            }else{
                int slot=p.getInventory().selected;
                var item=b.get(slot);
                var row=find(root,item);
                if(!ItemStack.matches(seen,item)||row==null||!Tip.read(row).equals(tip))return "Лист изменился.";
                paper.remove(serial(item).toString());b.set(slot,ItemStack.EMPTY);
                paper.put(unique.toString(),row);
            }
            var row=paper.getCompound(unique.toString());
            row.putUUID("seller",p.getUUID());row.putInt("price",coins);row.putLong("listed",Ledger.now());
            press.put("leaves",paper);root.put(TAG,press);
            return null;
        });
        sound(p,error==null);
        index(p,e,tab,0,error==null?"Лист на прилавке · "+coins+" мон.":error);
    }
    private static void collect(ServerPlayer p,Entity e,int tab,int amount){
        String problem=Ledger.commit(p,(root,b)->{
            // The seller can still retrieve a balance after new listings are disabled.
            if(!there(p,e)||amount<1||amount!=owed(root,p))return "Выручка изменилась.";
            if(!b.credit(amount))return "Нужно место для монет.";
            root.getCompound(TAG).getCompound("dues").remove(p.getStringUUID());return null;
        });
        sound(p,problem==null);
        index(p,e,tab,0,problem==null?"Выручка получена · "+amount+" мон.":problem);
    }
    private static void withdraw(ServerPlayer p,Entity e,int tab,Listing expected){
        UUID next=UUID.randomUUID();
        String error=Ledger.commit(p,(root,b)->{
            if(!there(p,e)||!expected.own&&!enabled(p)||!listings(p,root,Shops.active()).contains(expected))return STALE;
            var press=root.getCompound(TAG);var paper=press.getCompound("leaves");
            var row=paper.getCompound(expected.key);
            if(!expected.own){
                if(!b.pay(expected.price))return "Не хватает монет.";
                var seller=row.getUUID("seller").toString();
                var dues=press.getCompound("dues");
                dues.putInt(seller,Math.addExact(dues.getInt(seller),expected.price));press.put("dues",dues);
            }
            if(!b.add(print(next)))return ROOM;
            paper.remove(expected.key);
            row.remove("price");row.remove("seller");row.remove("listed");
            paper.put(next.toString(),row);
            // Change of ownership, no minting, workshop XP or order credit.
            return null;
        });
        sound(p,error==null);
        if(error!=null){index(p,e,tab,0,error);return;}
        readable(p,find(Ledger.data(),print(next)),true);
    }

    private static Page desk(String title,String note,String state,Tip tip,boolean resale){
        var u=new Page("crow",title,note);u.skin("press");
        var form=u.form();form.addProperty("mode",state);
        form.addProperty("line",tip.line());form.addProperty("detail",tip.detail());
        form.addProperty("resale",resale);form.addProperty("rumour",tip.rumour);
        return u;
    }
    private static void create(ServerPlayer p,Entity e,int tab,Tip tip,int coins,long shift,ItemStack held){
        if(!there(p,e)||!enabled(p))return;
        var u=desk(held==null?"Новая наводка":"Вторая рука",held==null?"Бумага × 1 · до конца следующей смены":
            "При перепродаже срок не продлевается","compose",tip,held!=null);
        if(held==null){
            u.button(27,46,160,24,tip.rumour?"Слух":"Рейс","Сменить вид записи",()->create(p,e,tab,tip.advance(4),coins,shift,null));
            u.button(27,79,160,24,STOPS[tip.start],"Откуда",()->create(p,e,tab,tip.advance(0),coins,shift,null));
            if(!tip.rumour)u.button(209,79,163,24,STOPS[tip.finish],"Куда",()->create(p,e,tab,tip.advance(1),coins,shift,null));
            u.button(27,111,tip.rumour?345:160,24,tip.rumour?TALK[tip.cargo]:CARGO[tip.cargo],"Изменить рассказ",()->create(p,e,tab,tip.advance(2),coins,shift,null));
            if(!tip.rumour)u.button(209,111,163,24,WAYS[tip.way],"Изменить дорогу",()->create(p,e,tab,tip.advance(3),coins,shift,null));
        }
        u.button(209,46,163,24,"Цена · "+coins+" мон.","Выбери цену от одной до четырёх",()->create(p,e,tab,tip,advance(coins),shift,held));
        u.button(27,194,160,26,"Отложить",()->index(p,e,tab,0,""));
        u.primary(209,194,163,26,"На прилавок",()->publish(p,e,tab,tip,coins,shift,held));
        u.show(p);
    }
    private static void index(ServerPlayer p,Entity e,int tab,int page,String note){
        if(!there(p,e))return;
        var root=Ledger.data();var shift=Shops.active();
        var offers=listings(p,root,shift);
        boolean own=offers.stream().anyMatch(Listing::own);
        var hand=p.getMainHandItem().copy();var relist=find(root,hand);
        boolean first=root.getCompound(TAG).getCompound("edition").getLong(p.getStringUUID())!=shift+1;
        boolean can=!own&&enabled(p)&&(relist!=null||first);
        int balance=owed(root,p),cash=Bag.of(p).balance();
        int last=Math.max(0,(offers.size()-1)/3),at=Math.clamp(page,0,last);
        if(note.isBlank()&&offers.isEmpty())note="Пока пусто. Оставишь наводку?";
        if(note.isBlank())note="Кто-то врёт. Ворон не проверяет.";
        var u=new Page("crow","Без подписи",note);u.skin("press");
        var form=u.form();form.addProperty("mode","index");form.addProperty("cash",cash);
        form.addProperty("count",offers.size());form.addProperty("at",at+1);form.addProperty("last",last+1);
        for(int i=0;i<3&&at*3+i<offers.size();i++){
            var entry=offers.get(at*3+i);int y=48+i*33;
            u.button(27,y,286,26,entry.own?"Твой лист · снять":entry.tip.heading()+" · "+entry.price+" мон.",
                entry.own?"Забрать без продажи":entry.end==shift+1?"Чернила выцветут в конце смены":"Прочесть можно после покупки",
                ()->review(p,e,tab,at,entry));
        }
        u.button(325,48,44,26,"‹",at==0?null:()->index(p,e,tab,at-1,""));
        u.button(325,114,44,26,"›",at==last?null:()->index(p,e,tab,at+1,""));
        u.button(26,193,90,25,"К столу",()->open(p,e,tab,""));
        u.button(120,193,105,25,"Выручка · "+balance,balance>0?()->collect(p,e,tab,balance):null);
        u.primary(229,193,145,25,own?"Твой лист в продаже":relist!=null?"Перепродать":first?"Оставить лист":"В следующую смену",
            can?()->create(p,e,tab,relist==null?new Tip(false,2,4,1,1):Tip.read(relist),1,shift,relist==null?null:hand):null);
        u.show(p);
    }
    private static void review(ServerPlayer p,Entity e,int tab,int at,Listing entry){
        var u=new Page("crow",entry.tip.heading(),entry.own?"Снять с продажи":"Слова игрока. Возможна засада.");u.skin("press");
        var form=u.form();form.addProperty("mode","preview");form.addProperty("own",entry.own);
        form.addProperty("cash",Bag.of(p).balance());form.addProperty("price",entry.price);
        form.addProperty("origin",entry.tip.start);form.addProperty("life",entry.end-Shops.active());
        u.button(27,193,147,25,"К листам",()->index(p,e,tab,at,""));
        u.primary(188,193,186,25,entry.own?"Забрать свой лист":"Купить за "+entry.price+" мон.",
            entry.own||Bag.of(p).balance()>=entry.price?()->withdraw(p,e,tab,entry):null);
        u.show(p);
    }
    /** The Groundwork counter keeps its own animation, cost, cooldown and quest hook.
     * Nothing is rolled on the client or in a mirrored stock here. */
    private static void peck(ServerPlayer p,Entity e,int tab,Entity counter,ItemStack paid){
        if(!there(p,e)||!Market.near(p,counter)||!p.hasLineOfSight(counter)
            ||!ItemStack.matches(paid,p.getMainHandItem())||!Resident.quick(counter,paid)){
            open(p,e,tab,"Нужен осколок в руке у клюва Ворона.");return;
        }
        var original=Bag.of(p);
        counter.interact(p,InteractionHand.MAIN_HAND);
        var after=Bag.of(p);
        for(int i=0;i<36;i++){
            ItemStack got=after.get(i),old=original.get(i);
            if(got.isEmpty())continue;
            int extra=got.getCount()-(ItemStack.isSameItemSameComponents(old,got)?old.getCount():0);
            if(extra<=0)continue;
            var u=new Page("crow","Выдано Вороном","Находка в инвентаре");u.skin("press");
            var form=u.form();form.addProperty("mode","prize");
            ClaimTray.describe(form,List.of(got.copyWithCount(extra)));
            u.button(106,191,188,25,"К столу",()->open(p,e,tab,""));u.show(p);return;
        }
        open(p,e,tab,"Клюв занят или нет места. Плата при тебе.");
    }
    static void open(ServerPlayer p,Entity e,int tab,String msg){
        if(!there(p,e))return;
        var role=ShopRole.identify(e);
        long shift=Shops.active();
        var stock=Shops.scheduled(role).stream().filter(o->o.id().equals("crow.hitch")&&o.swap()
            &&o.goods().item()==Items.AMETHYST_SHARD&&o.receive().item()==Items.LEAD&&OfferRules.visible(p,o)).findFirst().orElse(null);
        int left=stock==null?0:Shops.remaining(Ledger.data().getCompound("shops"),p.getStringUUID(),shift,stock);
        var counter=p.serverLevel().getEntity(SitePlan.COUNTER);
        var hand=p.getMainHandItem().copy();
        boolean reach=counter!=null&&Market.near(p,counter)&&p.hasLineOfSight(counter);
        int cooldown=(int)Math.clamp((p.getPersistentData().getLong("FrostCrowNextTrade")-p.serverLevel().getGameTime()+19)/20,0L,60L);
        boolean offered=reach&&Resident.quick(counter,hand);
        boolean ready=offered&&cooldown==0;
        int amethysts=Bag.of(p).count(new ItemStack(Items.AMETHYST_SHARD));
        var u=new Page("crow","Ворон · конторка",msg);u.skin("press");
        var form=u.form();form.addProperty("mode","desk");form.addProperty("cash",amethysts);
        form.addProperty("quantity",stock==null?0:stock.receive().amount());
        form.addProperty("price",stock==null?0:stock.goods().amount());
        form.addProperty("left",left);form.addProperty("time",Shops.time());
        form.addProperty("cooldown",cooldown);
        form.addProperty("input",offered?Cash.id(hand):"");
        form.addProperty("due",owed(Ledger.data(),p));
        form.addProperty("noteInHand",find(Ledger.data(),hand)!=null);
        u.primary(26,102,148,25,left==0?"Катушка пуста":"Обменять",
            left>0&&amethysts>=stock.goods().amount()?()->{
                String error=Shops.settle(p,e,role,stock,shift,"",1,0,-1);
                open(p,e,tab,error==null?"У тебя поводки × "+stock.receive().amount():error);
            }:null);
        u.button(208,102,166,25,ready?"Дать одну штуку":cooldown>0?"Сверить часы":reach?"Аметист в руку":"Ближе к клюву",
            "Один осколок для коллекции",ready?()->peck(p,e,tab,counter,hand):cooldown>0?()->open(p,e,tab,""):null);
        u.button(26,144,348,26,(find(Ledger.data(),hand)!=null?"Продать лист":"Слухи и рейсы")+" · "+listings(p,Ledger.data(),shift).size()
            +(owed(Ledger.data(),p)>0?"     Ждут монеты":""),()->index(p,e,tab,0,""));
        u.button(26,195,121,24,"К прилавку",()->Shops.browse(p,e,role,tab,0,"",false));
        u.button(151,195,93,24,"Коллекция",()->JobCounter.letters(p,e,tab));
        u.button(248,195,126,24,"Что в цене?",()->ArchiveLens.offer(p,e,role,()->open(p,e,tab,""),()->index(p,e,tab,0,"")));
        u.show(p);
    }
}
