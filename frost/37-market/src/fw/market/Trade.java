package fw.market;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Offers refer to exact server stacks. No property changes owners until both approve the same revision. */
final class Trade {
    private static final int GREEN=0x155744, RED=0x923927;
    private static int inviteTime,delay,timeoutTicks,limit;
    static void configure(int invitation,int cooldownSeconds,int seconds,int slots){
        inviteTime=invitation;delay=cooldownSeconds;timeoutTicks=seconds*20;limit=slots;
    }
    private static final Map<UUID,Long> cooldown=new HashMap<>();
    private static final Map<UUID,Request> requests=new HashMap<>();
    private static final Set<Trade> active=new HashSet<>();
    private record Request(ServerPlayer from,ServerPlayer to,long deadline){
        boolean valid(){return Ledger.now()<deadline&&Market.ready(from)&&Market.ready(to)&&Market.near(from,to);}
    }
    private static String name(ServerPlayer p){return p.getGameProfile().getName();}
    static void clear(){requests.clear();cooldown.clear();active.clear();}
    static void leave(ServerPlayer p){
        requests.values().removeIf(x->x.from==p||x.to==p);
        for(var t:List.copyOf(active))if(t.a.p==p||t.b.p==p)t.end("Участник ушёл. Обмен отменён.");
    }
    static void tick(){
        requests.values().removeIf(x->!x.valid());
        for(var t:List.copyOf(active))if(!t.valid())t.end("Встреча закончилась. Вещи остались у владельцев.");
    }
    static void invite(ServerPlayer p,ServerPlayer q){
        if(!Market.ready(p)||!Market.ready(q)||!Market.near(p,q)||Page.busy(p)||Page.busy(q)){
            Page.message(p,"Сейчас неудобно. Попробуй позже.");return;
        }
        var pending=requests.get(p.getUUID());
        if(pending!=null&&pending.from==q&&pending.valid()){
            Page.open(p,()->pending.valid()&&requests.get(p.getUUID())==pending,false,()->{
                Page u=new Page("trade","Приглашение",name(q)+" предлагает обмен");
                u.panel(16,54,368,93);u.icon(33,82,"minecraft:bundle","Личный обмен");
                u.wrap(62,71,302,6,"Сначала выложите предложения и проверьте вещи. Любая правка снимает оба согласия. Выйти без потерь можно до второго подтверждения.");
                u.button(16,174,166,28,"Отказать",()->{
                    requests.remove(p.getUUID());Page.close(p);Page.message(q,"Обмен отклонён.");
                });
                u.primary(190,174,194,28,"Посмотреть",()->{
                    if(Page.busy(q)||!pending.valid()){Page.close(p);return;}
                    requests.values().removeIf(x->x.to==p||x.to==q||x.from==p||x.from==q);
                    new Trade(p,q).redraw("Выбери вещи или монеты. Проверь обе стороны.");
                });
                u.hint("Вещи передаются только при личной встрече.");u.show(p);
            });return;
        }
        if(cooldown.getOrDefault(p.getUUID(),0L)>Ledger.now()||requests.containsKey(q.getUUID())){
            Page.message(p,"Подожди ответа перед новым приглашением.");return;
        }
        cooldown.put(p.getUUID(),Ledger.now()+delay*20L);
        requests.put(q.getUUID(),new Request(p,q,Ledger.now()+inviteTime*20L));
        String text=name(p)+" предлагает обмен · Shift + ПКМ по игроку";
        q.sendSystemMessage(Component.literal(text).withColor(0xe4c688));
        Page.message(q,text);Page.message(p,"Приглашение отправлено · ждём "+inviteTime+" с");
    }
    private record Line(int slot,ItemStack seen,int amount,SheetView sheet,String note){
        ItemStack stack(){return seen.copyWithCount(amount);}
        String tip(){return sheet==null?Cash.describe(seen):sheet.text()+(note.isBlank()?"":"\nПродавец · "+note);}
        String title(){return tip().split("\n",2)[0];}
        boolean exact(ServerPlayer p,Bag bag){
            return ItemStack.matches(seen,bag.get(slot))&&amount>=1&&amount<=seen.getCount()
                &&Cash.blocked(seen)==null&&(!Cash.sheet(seen)||sheet!=null&&sheet.equals(SheetView.inspect(p,slot,seen)));
        }
    }
    private static final class Side {
        final ServerPlayer p;
        final Map<Integer,Line> lines=new LinkedHashMap<>();
        long agreed=-1;
        int coins;
        String debit="";
        Side(ServerPlayer p){this.p=p;}
        boolean empty(){return lines.isEmpty()&&coins==0;}
        boolean sheets(){return lines.values().stream().anyMatch(x->x.sheet!=null);}
        String remove(Bag bag){
            if(coins>0&&!Shops.debit(bag,coins).equals(debit))return "Источник оплаты изменился. Укажи сумму заново.";
            for(var x:lines.values())if(!x.exact(p,bag))return "Вещь или лист изменились. Убери их и предложи заново.";
            if(!bag.pay(coins))return "Не хватает монет.";
            for(var x:lines.values())bag.get(x.slot).shrink(x.amount);
            return null;
        }
        boolean give(Bag bag){
            for(var line:lines.values())if(!bag.add(line.stack()))return false;
            return bag.credit(coins);
        }
    }
    private final Side a,b;
    private long revision=1,timeout;
    private Trade(ServerPlayer one,ServerPlayer two){
        a=new Side(one);b=new Side(two);timeout=Ledger.now()+timeoutTicks;active.add(this);
    }
    private boolean valid(){
        return active.contains(this)&&Ledger.now()<timeout&&Market.ready(a.p)&&Market.ready(b.p)&&Market.near(a.p,b.p);
    }
    private void end(String note){
        if(!active.remove(this))return;
        for(var s:List.of(a,b)){Page.close(s.p);Page.message(s.p,note);}
    }
    private void changed(){
        revision++;a.agreed=b.agreed=-1;timeout=Ledger.now()+timeoutTicks;
        redraw("Условия изменились. Проверь новую версию.");
    }
    private void redraw(String msg){main(a,b,msg);main(b,a,msg);}
    private void edit(Runnable editor){
        // Do not finalize an older offer while someone is changing it.
        if(a.agreed==revision||b.agreed==revision)changed();
        editor.run();
    }
    private void confirm(Side side,long version){
        if(!valid()||version!=revision||a.empty()&&b.empty())return;
        side.agreed=version;
        if(a.agreed!=version||b.agreed!=version){redraw("Ждём второго согласия. До него можно выйти.");return;}
        String error=Ledger.pair(a.p,b.p,(root,left,right)->{
            if(!valid()||a.agreed!=revision||b.agreed!=revision)return "Условия изменились.";
            var l=a.remove(left);if(l!=null)return l;
            var r=b.remove(right);if(r!=null)return r;
            if(!a.give(right)||!b.give(left))return "Не хватает места. Отмените обмен и освободите ячейки.";
            if(a.sheets()||b.sheets())a.p.server.overworld().getDataStorage().save();
            return null;
        });
        if(error!=null){revision++;a.agreed=b.agreed=-1;redraw(error);return;}
        end("Обмен завершён. Проверь инвентарь.");
        Page.chime(a.p);Page.chime(b.p);
    }
    private Page page(String title,String subtitle){
        return new Page("trade",title,subtitle).bind(this::valid,()->end("Обмен отменён. Вещи у владельцев."),false);
    }
    private void main(Side me,Side other,String msg){
        long version=revision;
        var p=me.p;
        Page u=page("Личный обмен · "+name(other.p),"Версия "+version+"     "+Bag.of(p).funds());
        column(u,16,me,true,other);column(u,204,other,false,me);
        u.button(16,164,88,21,"+ Вещи",()->edit(()->pick(me,other,0,"")));
        u.button(108,164,88,21,"Монеты",()->edit(()->money(me,other,"")));
        u.text(207,170,174,other.agreed==version?"Согласие получено":"Ещё выбирает",other.agreed==version?GREEN:RED);
        u.button(16,191,91,23,"Отменить",()->end("Обмен отменён. Вещи у владельцев."));
        if(me.agreed==version)u.button(112,191,272,23,"Снять согласие",this::changed);
        else u.primary(112,191,272,23,other.empty()?"Отдать даром · версия "+version:"Подтвердить · версия "+version,
            "При согласии обоих обмен сразу завершится."+(me.coins==0?"":"\n"+me.debit),
            me.empty()&&other.empty()?null:()->confirm(me,version));
        u.hint(msg);u.show(p);
    }
    private void column(Page u,int x,Side side,boolean own,Side other){
        u.panel(x,43,180,117);
        u.text(x+6,49,102,own?"Отдаю":"Получаю",own?RED:GREEN);
        u.icon(x+106,45,"frostmarket:coin",own?side.debit:"Монета удачи");
        u.text(x+125,49,51,""+side.coins);
        int y=65;
        for(var line:side.lines.values()){
            u.icon(x+5,y+2,Cash.id(line.seen),line.tip());
            String label=line.amount+" × "+line.title();
            u.button(x+25,y,151,20,label,line.tip()+(own?"\nНажми для изменения":"\nНажми для осмотра"),
                own?()->edit(()->quantity(side,other,line.slot,line.seen,"")):()->details(other,side,line));
            y+=23;
        }
        if(side.lines.isEmpty())u.wrap(x+9,82,160,4,own?"Нажми «+ Вещи» или укажи сумму.":"Предметов пока нет.");
    }
    private void details(Side me,Side other,Line line){
        Page u=page("Осмотр · "+line.amount+" шт.","Предлагает "+name(other.p)+" · версия "+revision);
        u.panel(16,46,368,137);u.icon(28,60,Cash.id(line.seen),line.tip());
        u.wrap(55,59,316,11,line.tip());
        u.button(16,191,368,22,"К обмену",()->main(me,other,"Сверь количество и свойства."));
        u.hint("Подлинность рассказа продавца никто не проверяет.");u.show(me.p);
    }
    private void pick(Side me,Side other,int offset,String note){
        var bag=Bag.of(me.p);List<Integer> occupied=new ArrayList<>();
        for(int i=0;i<37;i++)if(!bag.get(i).isEmpty())occupied.add(i);
        int pages=Math.max(1,(occupied.size()+9)/10);
        int pg=Math.min(pages-1,offset);
        Page u=page("Выбрать предмет","У тебя · "+(pg+1)+" / "+pages+"     В сделке "+me.lines.size()+" из "+limit);
        for(int i=0;i<10&&pg*10+i<occupied.size();i++){
            int slot=occupied.get(pg*10+i);
            ItemStack s=bag.get(slot);
            int x=16+(i%2)*188,y=44+i/2*28;
            String blocked=Cash.blocked(s),tip=Cash.describe(s);
            String label=(me.lines.containsKey(slot)?"✓ ":"")+s.getCount()+" × "+tip.split("\n",2)[0];
            u.icon(x+4,y+4,Cash.id(s),tip);
            String hint=(slot==36?"Вторая рука":"Ячейка "+(slot+1))+"\n"+tip+(blocked==null?"":"\n"+blocked);
            u.button(x+25,y,155,23,label,hint,()->{
                if(blocked!=null)pick(me,other,pg,blocked);
                else if(!me.lines.containsKey(slot)&&me.lines.size()>=limit)pick(me,other,pg,"Места закончились. Убери одну позицию.");
                else quantity(me,other,slot,s,"");
            });
        }
        if(occupied.isEmpty())u.text(25,75,330,"В инвентаре пусто.");
        u.button(16,190,144,23,"К обмену",()->main(me,other,"Выбор не изменён."));
        u.button(168,190,104,23,"Назад",pg>0?()->pick(me,other,pg-1,""):null);
        u.button(280,190,104,23,"Дальше",pg+1<pages?()->pick(me,other,pg+1,""):null);
        u.hint(note.isEmpty()?"Наведи на вещь, чтобы узнать свойства.":note);u.show(me.p);
    }
    private void quantity(Side me,Side other,int slot,ItemStack s,String note){
        var old=me.lines.get(slot);
        SheetView sheet=Cash.sheet(s)?SheetView.inspect(me.p,slot,s):null;
        String tip=sheet!=null?sheet.text():Cash.describe(s);
        boolean available=(!Cash.sheet(s)||sheet!=null)&&ItemStack.matches(Bag.of(me.p).get(slot),s);
        Page u=page("Сколько предложить","В ячейке "+s.getCount()+" шт. · версия "+revision);
        u.panel(16,45,368,71);u.icon(24,62,Cash.id(s),tip);u.wrap(51,51,323,6,tip);
        if(sheet!=null)u.input(16,122,368,23,"note",old==null?"":old.note,"Короткое описание без самого пути",64);
        u.text(20,159,86,"Количество");
        u.input(109,151,70,23,"count",""+(old==null?s.getCount():old.amount),"Шт.",3);
        u.button(189,151,195,23,"Убрать из сделки",old==null?null:()->{me.lines.remove(slot);changed();});
        u.button(16,190,118,23,"К обмену",()->main(me,other,"Выбор не изменён."));
        u.primary(141,190,243,23,"Предложить",!available?null:()->{
            int n=number(u.value("count"));
            if(n<1||n>s.getCount()){quantity(me,other,slot,s,"Нужно от 1 до "+s.getCount());return;}
            var line=new Line(slot,s,n,sheet,Cash.plain(u.value("note")));
            if(!line.exact(me.p,Bag.of(me.p))){pick(me,other,0,"Вещь изменилась.");return;}
            me.lines.put(slot,line);changed();
        });
        u.hint(!available?"Копия изменилась или недоступна. Выбери другую.":note.isBlank()?"Предложение можно изменить до расчёта.":note);
        u.show(me.p);
    }
    private static int number(String value){try{return Integer.parseInt(value.strip());}catch(NumberFormatException e){return -1;}}
    private void money(Side me,Side other,String note){
        Bag b=Bag.of(me.p);
        Page u=page("Предложить монеты",b.funds());
        u.panel(16,48,368,65);u.icon(27,65,"frostmarket:coin","Монета удачи");
        u.wrap(54,58,313,5,"Сначала платишь из инвентаря, затем из второй руки и кошельков. Впиши 0, чтобы убрать монеты из сделки.");
        u.input(16,126,126,24,"coins",""+me.coins,"Сумма",5);
        u.primary(152,126,232,24,"Указать сумму",()->{
            int n=number(u.value("coins"));Bag bag=Bag.of(me.p);
            if(n<0||n>bag.balance()){money(me,other,"Укажи от 0 до "+bag.balance());return;}
            me.coins=n;me.debit=n==0?"":Shops.debit(bag,n);changed();
        });
        u.button(16,189,368,24,"К обмену",()->main(me,other,"Выбор не изменён."));
        u.hint(note.isBlank()?"Перед подтверждением наведи на монету.":note);u.show(me.p);
    }
}
