package fw.market;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Server-only, non-escrow offer. Nothing in a draft leaves the owner's screen. */
final class TradeOffer {
    record Hand(int slot,ItemStack seen) {
        static Hand main(ServerPlayer p){return take(p,p.getInventory().selected);}
        static Hand take(ServerPlayer p,int slot){return new Hand(slot,p.getInventory().getItem(Bag.real(slot)).copy());}
        boolean same(ServerPlayer p){
            return (slot==36||p.getInventory().selected==slot)&&ItemStack.matches(seen,p.getInventory().getItem(Bag.real(slot)));
        }
        boolean usable(){return !seen.isEmpty()&&Cash.blocked(seen)==null;}
    }
    record Line(int slot,ItemStack seen,int amount,SheetView sheet,String note){
        ItemStack stack(){return seen.copyWithCount(amount);}
        String tip(){
            if(sheet==null)return Cash.describe(seen);
            return sheet.text()+"\nСо слов продавца\n"+(note.isBlank()?"Без описания":note);
        }
        String title(){return sheet==null?Cash.describe(seen).split("\n",2)[0]:"Лист · "+sheet.text().split("\n",2)[0];}
        String icon(){return sheet==null?Cash.icon(seen):"frostmarket:sealed_sheet";}
        boolean exact(ServerPlayer p,Bag bag){
            return ItemStack.matches(seen,bag.get(slot))&&amount>=1&&amount<=seen.getCount()
                &&!Cash.protectedGoods(p,seen)&&(!Cash.backpack(seen)||Cash.singlePack(p))
                &&Cash.blocked(seen)==null&&(!Cash.sheet(seen)||sheet!=null&&sheet.equals(SheetView.inspect(p,slot,seen)));
        }
    }
    // Snapshot only the stacks Bag.pay actually consumes. Equal totals in different
    // pockets are not equivalent, and picking up unrelated loot must remain safe.
    record Payment(int amount,String source,Map<Integer,ItemStack> pockets) {
        static Payment quote(ServerPlayer p,int amount){
            var before=Bag.of(p);var after=Bag.of(p);
            if(!after.pay(amount))return null;
            var pockets=new LinkedHashMap<Integer,ItemStack>();
            for(int i=0;i<37;i++)if(!ItemStack.matches(before.get(i),after.get(i)))pockets.put(i,before.get(i));
            return new Payment(amount,amount==0?"":Shops.debit(before,amount),pockets);
        }
        boolean pay(ServerPlayer p,Bag bag){
            if(amount==0)return true;
            var now=quote(p,amount);
            if(now==null||!pockets.keySet().equals(now.pockets.keySet()))return false;
            for(var e:pockets.entrySet())if(!ItemStack.matches(bag.get(e.getKey()),e.getValue()))return false;
            return bag.pay(amount);
        }
    }
    enum View {TABLE, READ, EDIT, GIFT}
    final ServerPlayer p;
    final Map<Integer,Line> lines=new LinkedHashMap<>();
    Hand hand,second;
    View view=View.TABLE;
    long agreed=-1;
    Payment money=new Payment(0,"",Map.of());
    String wish="",change="",delta="";
    int changedSlot=-1;
    String pending="";
    TradeOffer(ServerPlayer player,Hand hand,Hand second){p=player;this.hand=hand;this.second=second;}
    int coins(){return money.amount();}
    boolean empty(){return lines.isEmpty()&&coins()==0;}
    boolean sheets(){return lines.values().stream().anyMatch(x->x.sheet!=null);}
    boolean fresh(){
        var bag=Bag.of(p);
        return lines.values().stream().allMatch(line->line.exact(p,bag))&&money.pay(p,bag);
    }
    void record(net.minecraft.nbt.CompoundTag root,UUID operation,boolean gift){
        // No peer identity, offer text, sheet data or price is exposed via a client packet.
        String key=lines.size()==1?Cash.icon(lines.values().iterator().next().seen()).replace('#','@'):"";
        if(key.contains("atlas"))key="";
        MarketEvents.record(root,operation,p.getUUID(),gift?"gift":"exchange","players",key,
            lines.values().stream().mapToInt(Line::amount).sum(),"transfer",coins(),0);
    }
    String remove(Bag bag){
        for(var x:lines.values())if(!x.exact(p,bag))
            return x.sheet==null?"Вещь изменилась. Убери её и выбери заново.":"Лист изменился или недоступен. Проверь копию.";
        boolean held=!bag.get(36).isEmpty();
        if(!money.pay(p,bag))return "Источник оплаты изменился. Укажи сумму заново.";
        for(var x:lines.values())bag.get(x.slot).shrink(x.amount);
        if(held)bag.reuseOffhand();
        return null;
    }
    boolean give(Bag bag){
        for(var line:lines.values())if(!bag.add(line.stack()))return false;
        return bag.credit(coins());
    }
    String receipt(){
        var text=new StringJoiner(", ");
        if(coins()>0)text.add(coins()+" мон.");
        for(var l:lines.values())text.add(l.amount+" × "+l.title());
        return empty()?"—":text.toString();
    }
    static String slot(int i){return i==36?"Вторая рука":"Ячейка "+(i+1);}
    // This label is for the seller only. Never reuse it in a title, diff or receipt.
    static String privateLabel(int i,ItemStack s){
        var name=s.get(DataComponents.CUSTOM_NAME);
        String title=name==null?"Печатный лист":Cash.plain(name.getString()).replaceFirst("^Лист · ","");
        return (i==36?"Вторая рука":"№"+(i+1))+" · "+title;
    }
}
