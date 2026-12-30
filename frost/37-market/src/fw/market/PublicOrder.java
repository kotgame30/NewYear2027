package fw.market;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import static fw.market.Board.*;

/** Pre-funded race. One seller, one whole plain stack, a physical handover at the board.
 * No signing, advance, or deposit. Private contracts retain the original handshake. */
final class PublicOrder {
    static boolean possible(CompoundTag a){
        return a.getBoolean("order")&&a.getInt("adv")==0&&a.getInt("bond")==0&&!a.getBoolean("funded");
    }
    private static void label(Page u,CompoundTag order,int x,int y){
        String lot=BoardOrders.goodsLabel(order);
        if(lot.length()>34)u.wrap(x,y-2,296,2,lot,GREEN);
        else u.large(x,y,296,lot,GREEN);
    }
    static void offer(ServerPlayer p,CompoundTag shown){
        if(!possible(shown)||!mine(p,shown)||!Page.atBoard(p))return;
        int n=shown.getInt("cost");
        var bag=Bag.of(p);
        var u=new Page("letter","Поставка без встречи","Платит автор · срок ещё "+left(shown));u.skin("contract");
        u.bigIcon(25,60,31,shown.getString("item"),shown.getString("label"));
        label(u,shown,73,56);
        u.text(74,77,298,"В резерв · "+n+" мон.    Доступно · "+bag.balance());
        u.wrap(22,105,347,5,"Плачу первому, кто принесёт всю партию к этой доске. Вещи будут ждать меня в «Мои». Аванса и залога нет. Снять заказ с возвратом можно до сдачи.");
        boolean can=!busy(Ledger.data(),p)&&bag.balance()>=n;
        u.text(22,163,349,can?Shops.debit(bag,n):bag.balance()<n?"Не хватает монет.":"Заверши текущую поставку.",can?GREEN:RED);
        u.button(16,190,103,23,"Назад",()->view(p,id(shown),null));
        u.seal(126,190,258,23,"Оставить "+n+" мон. на доске","Деньги резервируются сейчас",can?()->fund(p,shown):null);
        u.hint("Срок закончится без поставки — заберёшь всю сумму у доски.");u.show(p);
    }
    private static void fund(ServerPlayer p,CompoundTag shown){
        String error=Ledger.commit(p,(root,b)->{
            var a=checked(root,shown,OPEN);
            if(a==null||!Page.atBoard(p)||!mine(p,a)||!possible(a)||busy(root,p)||!BoardOrders.listed(a))return STALE;
            if(!b.pay(a.getInt("cost")))return "Не хватает монет для резерва.";
            BoardOrders.freeze(p,a);
            a.putBoolean("funded",true);state(a,OPEN,a.getLong("end"));
            BoardOrders.fact(root,a,p.getUUID(),"funded","hold",a.getInt("cost"));
            return null;
        });
        view(p,id(shown),error==null?"Резерв внесён. Можно уйти с площади.":error);
    }
    static void release(CompoundTag root,CompoundTag a){
        if(a.getInt("state")!=OPEN||!a.getBoolean("funded"))return;
        UUID buyer=UUID.fromString(a.getString("buyer"));
        Ledger.queue(root,buyer,a.getInt("cost"),"board-return-"+id(a));
        BoardOrders.fact(root,a,buyer,"order_return","return",a.getInt("cost"));
        a.putBoolean("released",true);
    }
    static void display(ServerPlayer p,CompoundTag a,String msg){
        boolean own=mine(p,a);
        var stack=BoardOrders.template(a);
        boolean available=BoardOrders.available(a,p);
        int n=a.getInt("qty"),cost=a.getInt("cost"),have=stack.isEmpty()?0:Bag.of(p).count(stack);
        var u=new Page("letter","Первому поставщику",a.getString("by")+"  ·  ещё "+left(a));u.skin("contract");
        u.bigIcon(27,55,33,a.getString("item"),"Только обычный товар без изменений");
        label(u,a,75,51);
        u.text(75,71,292,"Внесено автором · "+cost+" мон.");
        u.wrap(22,100,352,3,a.getString("body"));
        u.text(21,135,359,own?"Вся плата уже у доски. Товар заберёшь в «Мои».":"При себе "+have+" / "+n+"   ·   Не хватает "+Math.max(0,n-have)+"   ·   Получишь "+cost+" мон.",GREEN);
        u.wrap(21,151,358,3,!available?"Вариант недоступен. Резерв сохранён.":own?
            "До сдачи можно снять записку. Вся оплата вернётся у доски.":"Вся партия первому, кто подтвердит. Просмотр не бронирует. Аванса и залога нет.");
        u.button(16,190,103,23,"К списку",()->Board.open(p));
        if(own)u.seal(126,190,258,23,"Снять и вернуть "+cost+" мон.","Только до сдачи",()->{
            String reason=Ledger.update(root->{
                var live=checked(root,a,OPEN);
                if(live==null||!live.getBoolean("funded")||!mine(p,live)||!Page.atBoard(p))return STALE;
                finish(root,live,REMOVED);return null;
            });
            if(reason==null)Ledger.collect(p,true);
            Board.open(p);
        });
        else u.seal(126,190,258,23,"Сдать за "+cost+" мон.","Принимается вся партия",available&&have>=n?()->deliver(p,a):null);
        hint(u,msg,"Сдача и выдача только у доски. Не нужно ждать автора.");u.show(p);
    }
    private static void deliver(ServerPlayer p,CompoundTag shown){
        String err=Ledger.commit(p,(root,b)->{
            var a=checked(root,shown,OPEN);
            if(a==null||mine(p,a)||!Page.atBoard(p)||!a.getBoolean("funded")||a.getBoolean("released"))return STALE;
            if(!BoardOrders.available(a,p)||MarketEvents.personal(p,a.getString("item")))return "Этот вариант сейчас нельзя передать.";
            if(!b.take(BoardOrders.template(a),a.getInt("qty")))return "Нужна вся партия без изменений.";
            if(!b.credit(a.getInt("cost")))return "Освободи место под оплату. Вещи остались у тебя.";
            a.putString("worker",uid(p));a.putBoolean("buyerNew",true);
            var thread=child(child(a,"mail"),uid(p));
            if(!thread.contains("guest"))thread.putString("guest","Поставщик");
            state(a,GOODS,Long.MAX_VALUE);
            BoardOrders.fact(root,a,p.getUUID(),"supplied","transfer",a.getInt("cost"));
            return null;
        });
        if(err!=null&&STALE.equals(err)){reject(p,"Опередил другой поставщик или срок вышел. Вещи при тебе.");return;}
        view(p,id(shown),err==null?"Партия сдана. Получено "+shown.getInt("cost")+" мон.":err);
    }
}
