package fw.market;

import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import static fw.market.Resident.*;

/** The catalogue box on the raven's counter. This is a read of public,
 * current demand. Never copy a book, container, item name or hand data into
 * the response. A specimen on the desk is a template, never a deliverable. */
final class ArchiveLens {
    private record Sample(String icon,String name,int count,int slot) {}
    private record Match(ShopRole role,ShopCatalog.Offer entry,int left) {}
    private static Sample inspect(ServerPlayer p){
        var held=p.getMainHandItem();
        if(held.isEmpty())return new Sample("","",0,-1);
        for(var group:Shops.settlement().entrySet())for(var o:group.getValue()){
            if(o.sell()||held.getItem()!=o.goods().item()||!OfferRules.visible(p,o))continue;
            if(ItemStack.isSameItemSameComponents(o.goods().sample(),held)){
                return new Sample(o.goods().id(),o.goods().name(),held.getCount(),p.getInventory().selected);
            }
        }
        // Deliberately merge private, custom, unknown and not-in-this-shift.
        return new Sample("","",0,-2);
    }
    private static List<Match> matches(ServerPlayer p,Sample sample){
        long cycle=Shops.active();
        var orders=Ledger.data().getCompound("shops");
        var list=new ArrayList<Match>();
        for(var group:Shops.settlement().entrySet())for(var o:group.getValue()){
            if(o.sell()||!OfferRules.visible(p,o)||!sample.icon().isEmpty()&&!o.goods().id().equals(sample.icon()))continue;
            if(!SiteBook.visible(group.getKey().face)||SiteBook.locked(group.getKey().face))continue;
            int left=Shops.remaining(orders,p.getStringUUID(),cycle,o);
            if(left>0)list.add(new Match(group.getKey(),o,left));
        }
        // Put a lot that fits the presented stack before larger lots. On an
        // empty desk start with an entry whose price is in actual coins.
        list.sort(Comparator.comparingInt(m->(sample.slot>=0&&m.entry.goods().amount()>sample.count?4:0)
            +(m.entry.swap()?2:m.entry.personal()?0:1)));
        return list;
    }
    static void offer(ServerPlayer p,Entity npc,ShopRole role,Runnable back,Runnable ask){
        show(p,npc,role,back,ask,null,0);
    }
    private static void show(ServerPlayer p,Entity npc,ShopRole role,Runnable back,Runnable ask,
                             Sample reference,int index){
        if(!Market.near(p,npc)||ShopRole.identify(npc)!=role)return;
        var sample=inspect(p);
        boolean changed=reference!=null&&!reference.equals(sample);
        boolean allowed=MarketEvents.service(p,"crow.lens");
        boolean closed=!allowed||sample.slot==-2;
        boolean reading=reference!=null&&!changed&&!closed;
        var found=reading?matches(p,sample):List.<Match>of();
        int at=found.isEmpty()?0:Math.floorMod(index,found.size());
        var match=found.isEmpty()?null:found.get(at);
        boolean borrowed=sample.slot<0;
        var u=new Page("crow","Ворон  ·  Картотека",Bag.of(p).funds());u.skin("letter");
        String title=closed?"Нет в картотеке":reading?"Сверка со спросом":borrowed?"Образцы из ящика":"Образец из руки";
        String icon=match!=null?match.entry.goods().id():!sample.icon.isEmpty()?sample.icon:"minecraft:spyglass";
        String name=match!=null?match.entry.goods().name():!sample.name.isEmpty()?sample.name:"Стол оптики";
        String text,footer;
        boolean ok=false;
        if(!allowed){
            text="Стол оптики закрыт. Остальные услуги у прилавка.";footer="Линзы на чистке.";
        }else if(changed){
            text="В руке другой образец. Сверим его?";footer="Ничего не взято.";
        }else if(closed){
            text="Сверяю только обычные товары. Личные вещи не смотрю.";
            footer="Для каталога освободи руку.";
        }else if(match!=null){
            var o=match.entry;int need=o.goods().amount();int gap=need-sample.count;
            title=match.role.name+"  ·  "+(o.swap()?"обмен":"приём");
            text=need+" шт.  →  "+o.payout();
            ok=borrowed||gap<=0;
            footer=borrowed?"Образец "+(at+1)+" / "+found.size():
                gap<=0?"В руке "+sample.count+" шт. Хватает.":"До партии ещё "+gap+" шт.";
            if(!borrowed&&found.size()>1)footer+="  ·  "+(at+1)+" / "+found.size();
        }else if(reading){
            text="Спрос исчерпан. Проверь после смены.";footer="До смены "+Shops.time();
        }else{
            text=borrowed?"Покажу, что сейчас принимают в посёлке. Или принеси свой образец.":"Проверю, кому нужен этот товар и сколько не хватает на партию.";
            footer=borrowed?"Образцы магазина остаются здесь.":"В руке "+sample.count+" шт. Осмотр бесплатный.";
        }
        if(reference!=null&&index==0)
            MarketEvents.cue(p,"crow",changed?"changed":closed||match==null?"denied":ok?"approved":"doubt");
        var form=u.form();form.addProperty("station","lens");
        form.addProperty("read",reading);form.addProperty("found",match!=null);
        form.addProperty("ok",ok);form.addProperty("failed",closed||changed||reading&&match==null);
        u.bigIcon(42,72,48,icon,name);u.large(138,53,230,title,INK);
        u.text(139,76,183,name,0x68431c);u.wrap(139,92,reading||closed||changed?182:216,3,text);
        u.text(138,128,222,footer,closed||changed||reading&&!ok?RED:GREEN);
        String bar="На прилавок — аметист, слиток золота или лазурит.";
        u.text(24,159,350,bar,INK);
        u.button(16,190,66,23,"Назад",back);
        u.button(86,190,67,23,"Бартер",()->Shops.browse(p,npc,role,2,0,"",false));
        u.button(157,190,76,23,"Спросить",ask);
        if(found.size()>1){
            u.button(237,190,30,23,"‹",()->show(p,npc,role,back,ask,sample,at-1));
            u.primary(271,190,113,23,"Следующий  ›",()->show(p,npc,role,back,ask,sample,at+1));
        }else u.primary(237,190,147,23,closed?"Осмотреть":reading?"Сверить ещё":borrowed?"Открыть ящик":"Осмотреть",
            closed?null:()->show(p,npc,role,back,ask,sample,0));
        u.hint(changed?"Нужна новая сверка.":reading?"До смены "+Shops.time()+" · Спрос меняется":borrowed?"Находка наугад за одну штуку.":"Образец останется у тебя.");
        u.show(p);
    }
}
