package fw.market;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;

/**
 * The season owns the time window. We accept its monotonically numbered
 * batches, persist the exact manifest, and account for goods and receipts.
 * No tick, no wall clock and no reconstructed or guessed deadline here.
 */
final class Freight {
    private static final String STATE="urgentFreight", HISTORY="freightWindows";
    private static final Pattern NAME=Pattern.compile("[a-z0-9._:/-]{1,64}");
    private static final int SALE_LIMIT=8, SALE_PRICE=1;
    private static int parts(CompoundTag row){return row.getInt("parts")==2?2:3;}
    private static int all(CompoundTag row){return (1<<parts(row))-1;}
    private static int cardX(CompoundTag row,int i){return (parts(row)==2?88:31)+115*i;}
    // Not persisted. A reloaded save must hear from the clock owner again.
    private static UUID confirmed;
    private Freight(){}
    static void stop(){confirmed=null;}

    private record Parcel(Item material,int amount,int price,String label){
        ItemStack unit(){return new ItemStack(material);}
        ItemStack display(){return new ItemStack(material,amount);}
    }
    // Never derive a running order from the shift or from a player's skill.
    private static final List<Parcel> PARTS=List.of(
        new Parcel(Items.CHARCOAL,12,1,"Древесный уголь"),
        new Parcel(Items.DRIED_KELP_BLOCK,3,1,"Сухая ламинария"),
        new Parcel(Items.CHAIN,6,2,"Цепь"),
        new Parcel(Items.LEATHER,9,2,"Кожа"),
        new Parcel(Items.SPRUCE_TRAPDOOR,6,1,"Еловый люк"),
        new Parcel(Items.GLASS_PANE,24,1,"Стеклянная панель")
    );
    private static Parcel part(CompoundTag row,int i){return PARTS.get(row.getInt("part"+i));}
    private static boolean same(CompoundTag row,UUID expected){
        return expected!=null&&!row.getBoolean("closed")&&row.hasUUID("id")&&expected.equals(row.getUUID("id"));
    }
    private static CompoundTag row(CompoundTag root){return root.getCompound(STATE);}
    private static String status(CompoundTag row){
        return row.getBoolean("closed")?"closed":row.getInt("loads")==all(row)?"ready":"open";
    }
    static String signal(String event,String stage,long batch,boolean open){
        if(!Ledger.idle())return "deferred";
        if(event==null||stage==null||batch<=0||!NAME.matcher(event).matches()||!NAME.matcher(stage).matches())return "stale";
        String stream=event+"|"+stage;
        var root=Ledger.data();
        var last=row(root);
        boolean current=stream.equals(last.getString("stream"))&&batch==last.getLong("batch");
        if(current&&(last.getBoolean("closed")||open)){
            confirmed=last.getBoolean("closed")?null:last.getUUID("id");
            return status(last);
        }
        // A delayed close must not end somebody else's window. Likewise, a
        // close received before its matching open fences out a late resend.
        if(!current){
            var history=root.getCompound(HISTORY);
            if(history.getLong(stream)>=batch||(!history.contains(stream)&&history.size()>=256))return "stale";
            if(last.hasUUID("id")&&!last.getBoolean("closed")&&!stream.equals(last.getString("stream")))return "stale";
        }
        String error=Ledger.update(next->{
            var data=row(next);
            if(!current){
                data=new CompoundTag();data.putString("stream",stream);data.putLong("batch",batch);
                data.putUUID("id",UUID.randomUUID());
                boolean world=net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse("luckygroundwork:neighbors_canned")).isPresent();
                if(world){data.putInt("parts",2);for(int i=0;i<2;i++)data.putInt("part"+i,2*(int)((batch-1+i)%3)+(int)(((batch-1)>>i)&1));}
                else for(int i=0;i<3;i++)data.putInt("part"+i,2*i+(int)(((batch-1)>>i)&1));
                var history=next.getCompound(HISTORY);history.putLong(stream,batch);next.put(HISTORY,history);
            }
            data.putBoolean("closed",!open);next.put(STATE,data);
            return null;
        });
        if(error!=null)return "deferred";
        last=row(Ledger.data());
        confirmed=open?last.getUUID("id"):null;
        return status(last);
    }
    static boolean active(){return same(row(Ledger.data()),confirmed);}
    private static boolean accepted(CompoundTag row,int i){return (row.getInt("loads")&(1<<i))!=0;}
    private static boolean ready(CompoundTag row){return row.getInt("loads")==all(row);}
    private static boolean used(CompoundTag row,ServerPlayer p){return row.getCompound("hauled").contains(p.getStringUUID());}
    static String label(ServerPlayer p){
        var row=row(Ledger.data());
        return ready(row)?parts(row)==2?"Распродажа":used(row,p)?"Мой рейс":"Доп. рейс":"Срочно "+Integer.bitCount(row.getInt("loads"))+"/"+parts(row);
    }
    /** Called only inside the same ledger transaction that seals a cart.
     * A later clock edge must not consume or retract that cart. */
    static String takeRide(CompoundTag root,ServerPlayer p,UUID wanted){
        var row=row(root);
        if(parts(row)==2||!same(row,confirmed)||!same(row,wanted)||!ready(row))return "Дополнительный рейс уже закрыт.";
        if(used(row,p))return "Твой дополнительный рейс уже отправлен.";
        Board.child(row,"hauled").putBoolean(p.getStringUUID(),true);
        return null;
    }
    static boolean validDraft(CompoundTag draft){
        int i=draft.getInt("loadIndex");var row=row(Ledger.data());
        return active()&&i>=0&&i<parts(row)&&draft.hasUUID("freight")&&same(row,draft.getUUID("freight"))&&!accepted(row,i);
    }
    private static void ask(ServerPlayer p,UUID id,int i){
        var row=row(Ledger.data());
        if(!Page.atBoard(p))return;
        if(!active()||!same(row,id)||i<0||i>=parts(row)||accepted(row,i)){show(p,null,0,"Уже привезли. Сверь новую заявку.");return;}
        var part=part(row,i);
        int missing=part.amount-Bag.of(p).count(part.unit());
        if(missing<1){show(p,null,0,"Партия собрана. Приём у Бобра.");return;}
        var d=new CompoundTag();
        d.putUUID("freight",id);d.putInt("loadIndex",i);
        d.putBoolean("request",true);d.putString("fromDemand","beaver.freight");
        d.putString("item",Cash.id(part.unit()));d.putString("label",part.label);d.putInt("missing",missing);
        d.putString("title",part.label+" × "+missing);
        d.putString("body","Для подъёмника Бобра. Куплю "+missing+" шт. у доски, пока идёт сбор.");
        Board.edit(p,d,null);
    }
    private static String receive(ServerPlayer p,Entity e,UUID id,int i){
        return Ledger.commit(p,(root,bag)->{
            var row=row(root);
            if(i<0||i>=parts(row)||!same(row,confirmed)||!same(row,id))return "Сбор закончился.";
            if(!Winch.ready(p,e)||!MarketEvents.service(p,"beaver.winch"))return "Приём у Бобра закрыт.";
            if(accepted(row,i))return "Другой грузчик успел первым. Твой груз остался у тебя.";
            var part=part(row,i);
            var stack=part.unit();String material=Cash.id(stack);
            if(MarketEvents.personal(p,material))return "Личные вещи Бобёр не принимает.";
            if(!bag.take(stack,part.amount))return "Нужна вся партия обычного товара.";
            if(!bag.credit(part.price))return "Освободи место под монеты.";
            row.putInt("loads",row.getInt("loads")|1<<i);
            row.putUUID("supplier"+i,p.getUUID());
            UUID operation=UUID.nameUUIDFromBytes((id+"/freight/"+i).getBytes(StandardCharsets.UTF_8));
            MarketEvents.record(root,operation,p.getUUID(),"urgent_delivery","beaver.freight",material,part.amount,"lot"+i,part.price,0);
            if(ready(row)){if(parts(row)==2)row.putLong("saleUntil",Ledger.now()+5*1200L); MarketEvents.record(root,id,p.getUUID(),"urgent_ready","beaver.freight","",0,parts(row)==2?"sale":"hoist",0,0);}
            return null;
        });
    }
    private static void deliver(ServerPlayer p,Entity e,int tab,UUID id,int i){
        String error=receive(p,e,id,i);
        MarketEvents.cue(p,"beaver",error==null?"completed":"denied");
        if(error==null)Page.stamp(p);
        show(p,e,tab,error);
    }
    private static int saleLeft(CompoundTag row){return parts(row)==2&&ready(row)&&same(row,confirmed)&&Ledger.now()<row.getLong("saleUntil")?Math.max(0,SALE_LIMIT-row.getInt("saleSold")):0;}
    private static void buyCan(ServerPlayer p,Entity e,int tab,UUID id){
        String error=Ledger.commit(p,(root,bag)->{
            var row=row(root);if(!same(row,id)||saleLeft(row)<1||!Winch.ready(p,e))return "Распродажа закончилась.";
            var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse("luckygroundwork:neighbors_canned"));
            if(item.isEmpty())return "Банок нет в этой сборке.";
            if(!bag.pay(SALE_PRICE))return "Нужна одна монета.";
            if(!bag.add(new ItemStack(item.get())))return "Освободи место в сумке.";
            row.putInt("saleSold",row.getInt("saleSold")+1);
            MarketEvents.record(root,UUID.randomUUID(),p.getUUID(),"purchase","beaver.freight.sale","luckygroundwork:neighbors_canned",1,"sink",SALE_PRICE,0);return null;
        });
        if(error==null)MarketAsides.purchased(p,e.blockPosition());
        show(p,e,tab,error==null?"Куплено: 1 банка за 1 монету.":error);
    }
    static void show(ServerPlayer p,Entity e,int tab,String feedback){
        boolean board=e==null;
        if(board?!Page.atBoard(p):!Winch.ready(p,e)){Page.close(p);return;}
        if(!active()){
            if(board)Board.open(p);else Winch.open(p,e,tab);
            return;
        }
        var id=confirmed;
        var row=row(Ledger.data());
        var bag=Bag.of(p);
        var u=new Page(board?"board":"beaver","Срочно для Бобра","Шахтный подъёмник");
        u.skin("winch");var form=u.form();
        form.addProperty("mode","freight");form.addProperty("depot",!board);
        form.addProperty("loads",row.getInt("loads"));form.addProperty("parts",parts(row));form.addProperty("saleLeft",saleLeft(row));form.addProperty("used",used(row,p));
        form.addProperty("err",feedback==null?"":feedback);
        var displays=new ArrayList<ItemStack>();for(int i=0;i<parts(row);i++)displays.add(part(row,i).display());ClaimTray.describe(form,displays);
        var cells=form.getAsJsonArray("items");
        for(int i=0;i<parts(row);i++){
            int lane=i;var part=part(row,i);int held=bag.count(part.unit());
            var data=cells.get(i).getAsJsonObject();
            data.addProperty("short",part.label);data.addProperty("pay",part.price);data.addProperty("have",held);
            boolean filled=accepted(row,i);
            boolean own=filled&&row.getUUID("supplier"+i).equals(p.getUUID());
            data.addProperty("ours",own);
            if(filled)continue;
            String value="+"+part.price+" мон.";
            String tooltip=part.label+" × "+part.amount+"    "+value;
            if(!board){
                u.primary(cardX(row,i),137,108,31,"Сдать · "+value,tooltip,()->deliver(p,e,tab,id,lane));
            }else if(held<part.amount){
                u.button(cardX(row,i),137,108,31,"Искать · "+value,tooltip+"\nПредложить сделку игрокам",()->ask(p,id,lane));
            }
        }
        if(!board&&ready(row)&&parts(row)==2&&saleLeft(row)>0)u.primary(74,137,252,31,"Купить банку · 1 мон.","Остаток: "+saleLeft(row)+". Одна за клик.",()->buyCan(p,e,tab,id));
        if(!board&&ready(row)&&parts(row)==3&&!used(row,p)){
            if(Winch.waiting(p))u.primary(74,137,252,31,"Забрать прошлый груз",()->Winch.open(p,e,tab));
            else u.primary(74,137,252,31,"Поднять всё · бесплатно","Гудок будет слышно из леса.",()->Winch.special(p,e,tab,id));
        }
        u.button(36,201,156,24,board?"К запискам":"К подъёмнику",()->{
            if(board)Board.open(p);else Winch.open(p,e,tab);
        });
        u.button(206,201,156,24,"Сверить груз",()->show(p,e,tab,null));
        u.show(p);
    }
}
