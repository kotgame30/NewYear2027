package fw.market;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import fw.market.TradeOffer.*;

/** One server-thread encounter. Each participant navigates their own screen.
 * Offers are references until both parties seal exactly the same published terms. */
final class Trade {
    private static final int GREEN=0x155744, RED=0x863926;
    private static int inviteTime,delay,timeoutTicks,limit;
    static void configure(int invitation,int cooldownSeconds,int seconds,int slots){
        inviteTime=invitation;delay=cooldownSeconds;timeoutTicks=seconds*20;limit=slots;
    }
    private static final Map<UUID,Long> cooldown=new HashMap<>(),lastTouch=new HashMap<>(),gunHint=new HashMap<>();
    private static final Map<UUID,Request> requests=new HashMap<>();
    private static final Set<Trade> active=new HashSet<>();
    private static long next;
    private record Request(ServerPlayer from,ServerPlayer to,long deadline,Hand hand,Hand second){
        boolean valid(){return Ledger.now()<deadline&&Market.ready(from)&&Market.ready(to)&&Market.near(from,to);}
    }
    private static String name(ServerPlayer p){return p.getGameProfile().getName();}
    static void clear(){requests.clear();cooldown.clear();lastTouch.clear();gunHint.clear();active.clear();}
    static void leave(ServerPlayer p){
        requests.values().removeIf(x->x.from==p||x.to==p);
        lastTouch.remove(p.getUUID());gunHint.remove(p.getUUID());
        for(var t:List.copyOf(active))if(t.a.p==p||t.b.p==p)t.end("Участник ушёл. Обмен отменён.");
    }
    static void tick(){
        requests.values().removeIf(x->!x.valid());
        for(var t:List.copyOf(active)){
            if(!t.valid()){t.end("Встреча закончилась. Вещи остались у владельцев.");continue;}
            if((t.a.agreed>=0||t.b.agreed>=0)&&Ledger.now()%5==0&&(!t.a.fresh()||!t.b.fresh())){
                t.reset();t.both("Состав или оплата изменились. Обе печати сняты.");
            }
        }
    }
    private static final class Guns {
        static boolean held(Player actor){
            return com.tacz.guns.api.item.IGun.getIGunOrNull(actor.getMainHandItem())!=null;
        }
    }
    static boolean gunInHand(Player actor){
        return net.neoforged.fml.ModList.get().isLoaded("tacz")&&Guns.held(actor);
    }
    static void freeHand(ServerPlayer p){
        if(gunHint.getOrDefault(p.getUUID(),0L)>Ledger.now())return;
        gunHint.put(p.getUUID(),Ledger.now()+100);
        Page.message(p,"Для обмена убери оружие и нажми Shift + ПКМ по игроку.");
    }
    static void invite(ServerPlayer p,ServerPlayer q){
        var id=p.getUUID();
        if(gunInHand(p)){freeHand(p);return;}
        if(Objects.equals(lastTouch.put(id,Ledger.now()),Ledger.now()))return;
        if(!Market.ready(p)||!Market.ready(q)||!Market.near(p,q)||Page.busy(p)||Page.busy(q)){
            Page.message(p,"Сейчас неудобно. Попробуй позже.");return;
        }
        var pending=requests.get(id);
        if(pending!=null&&pending.from==q&&pending.valid()){
            var hand=Hand.main(p);var second=Hand.take(p,36);
            Page.open(p,()->pending.valid()&&requests.get(id)==pending,false,()->{
                Page u=new Page("trade","Приглашение",name(q)+" предлагает обмен");
                u.art(29,66,79,79,"handshake");
                u.text(123,63,246,"Личная встреча",GREEN);
                u.wrap(123,82,245,6,"Каждый сам выкладывает вещи и монеты. Проверь обе стороны перед согласием. Изменения снимают обе печати.");
                u.button(16,174,166,28,"Отказать",()->{
                    requests.remove(id);Page.close(p);Page.message(q,"Обмен отклонён.");
                });
                u.primary(190,174,194,28,"Посмотреть",()->{
                    if(Page.busy(q)||!pending.valid()||gunInHand(p)||gunInHand(q)){
                        requests.remove(id);Page.close(p);
                        Page.message(p,"Пусть оба уберут оружие и освободят руки.");return;
                    }
                    requests.values().removeIf(x->x.to==p||x.to==q||x.from==p||x.from==q);
                    var t=new Trade(new TradeOffer(q,pending.hand,pending.second),new TradeOffer(p,hand,second));
                    t.both("Добавь вещь из руки или открой сумку.");
                });
                u.hint("До второго согласия можно уйти без потерь.");u.show(p);
            });return;
        }
        if(cooldown.getOrDefault(id,0L)>Ledger.now()||requests.containsKey(q.getUUID())||
            requests.values().stream().anyMatch(x->x.from==p)){
            Page.message(p,"Подожди ответа перед новым приглашением.");return;
        }
        cooldown.put(id,Ledger.now()+delay*20L);
        requests.put(q.getUUID(),new Request(p,q,Ledger.now()+inviteTime*20L,Hand.main(p),Hand.take(p,36)));
        String text=name(p)+" предлагает обмен · Shift + ПКМ по игроку";
        q.sendSystemMessage(Component.literal(text).withColor(0xe4c688));
        Page.message(q,text);Page.message(p,"Приглашение отправлено · ждём "+inviteTime+" с");
    }

    private final TradeOffer a,b;
    private final long flow=++next;
    private long revision=1,timeout;
    private Trade(TradeOffer one,TradeOffer two){
        a=one;b=two;timeout=Ledger.now()+timeoutTicks;active.add(this);
    }
    private boolean valid(){
        return active.contains(this)&&Ledger.now()<timeout&&Market.ready(a.p)&&Market.ready(b.p)&&Market.near(a.p,b.p)&&!gunInHand(a.p)&&!gunInHand(b.p);
    }
    private void end(String note){
        if(!active.remove(this))return;
        for(var s:List.of(a,b)){Page.close(s.p);Page.message(s.p,note);}
    }
    private void both(String msg){main(a,b,msg);main(b,a,msg);}
    private void reset(){revision++;a.agreed=b.agreed=-1;}
    private void inform(TradeOffer who,TradeOffer other,String message){
        if(who.view==View.TABLE)main(who,other,message);
        else {
            // Patch only the status strip. The EditBox, focus, selection, page,
            // hover tooltip and reading scroll position all survive exactly.
            if(who.view==View.GIFT)message+=" · Вернись к обмену";
            Page.notice(who.p,message);
        }
    }
    private void edit(TradeOffer me,TradeOffer other,Runnable editor){
        reset();me.view=View.EDIT;
        if(other.view==View.TABLE)main(other,me,name(me.p)+" меняет условия. Согласия сняты.");
        else if(other.view==View.GIFT)Page.notice(other.p,"Условия меняются. Вернись к обмену.");
        else Page.notice(other.p,name(me.p)+" меняет условия. Обмен пока приостановлен.");
        editor.run();
    }
    private void cancel(TradeOffer me,TradeOffer other){
        boolean editing=me.view==View.EDIT;
        main(me,other,"Предложение не изменено.");
        if(editing&&other.view==View.TABLE)main(other,me,"Сверь условия перед согласием.");
        else if(editing&&other.view!=View.GIFT)Page.notice(other.p,name(me.p)+" оставил прежние условия.");
    }
    private void changed(TradeOffer me,TradeOffer other,String diff,int slot,String delta){
        reset();timeout=Ledger.now()+timeoutTicks;
        // Only the latest revision is a change relative to the preceding terms.
        other.changedSlot=-1;other.change="";other.delta="";
        me.change=diff;me.changedSlot=slot;me.delta=delta;me.pending="";
        other.pending=name(me.p)+" · "+diff;
        main(me,other,diff);
        inform(other,me,other.pending);
    }
    private boolean canSeal(long version){
        return valid()&&version==revision&&a.view!=View.EDIT&&b.view!=View.EDIT&&!(a.empty()&&b.empty());
    }
    private void confirm(TradeOffer me,TradeOffer other,long version,boolean gift){
        if(!canSeal(version)||gift!=other.empty()||me.view!=(gift?View.GIFT:View.TABLE)){
            if(valid())main(me,other,"Условия изменились. Проверь обе стороны.");
            return;
        }
        if(!a.fresh()||!b.fresh()){reset();both("Состав изменился. Уточните вещи и оплату.");return;}
        me.agreed=version;
        if(other.agreed!=version){
            main(me,other,"Ждём второго согласия. До него можно выйти.");
            // No terms changed. A second honest click may already be in flight
            // against this very page. Only change the peer's seal, never the id.
            if(other.view==View.TABLE)Page.notice(other.p,name(me.p)+" согласен. Сверь обе стороны.",true);
            else if(other.view==View.READ)Page.notice(other.p,name(me.p)+" согласен на обмен.");
            return;
        }
        String error=Ledger.pair(a.p,b.p,(root,left,right)->{
            if(!canSeal(version)||a.agreed!=version||b.agreed!=version)return "Условия изменились.";
            var l=a.remove(left);if(l!=null)return l;
            var r=b.remove(right);if(r!=null)return r;
            if(!a.give(right)||!b.give(left))return "Не хватает места. Отмените обмен и освободите ячейки.";
            var operation=UUID.randomUUID();
            if(!a.empty())a.record(root,operation,b.empty());
            if(!b.empty())b.record(root,operation,a.empty());
            if(a.sheets()||b.sheets())a.p.server.overworld().getDataStorage().save();
            return null;
        });
        if(error!=null){reset();both(error);return;}
        end(null);
        Page.receipt(a.p,name(b.p),a.receipt(),b.receipt());
        Page.receipt(b.p,name(a.p),b.receipt(),a.receipt());
        if(a.coins()==0&&b.coins()==0){Page.stamp(a.p);Page.stamp(b.p);}
    }
    private Page page(String title,TradeOffer other,String subtitle){
        var u=new Page("trade",title+" · "+name(other.p),subtitle).bind(this::valid,()->end("Обмен отменён. Вещи у владельцев."),false);
        u.trade(flow);
        return u;
    }

    private void main(TradeOffer me,TradeOffer other,String msg){
        me.view=View.TABLE;
        long version=revision;
        var u=page("Личный торг",other,"У меня "+Bag.of(me.p).balance()+" мон.");u.skin("barter_mats");
        column(u,16,me,other,true);column(u,204,other,me,false);
        hand(u,16,75,me,other,me.hand,"Из руки");
        hand(u,94,77,me,other,me.second,"Из второй");
        u.button(174,164,64,21,"Сумка",()->edit(me,other,()->pick(me,other,0,-1,"")));
        u.button(241,164,70,21,"Монеты",()->edit(me,other,()->money(me,other,"")));
        u.button(314,164,70,21,"Прошу",me.wish.isEmpty()?"Желаемая цена или условие. Можно оставить пустым.":me.wish,
            ()->edit(me,other,()->wish(me,other)));
        u.button(16,190,84,24,"Уйти",()->end("Обмен отменён. Вещи у владельцев."));
        boolean bothEmpty=me.empty()&&other.empty(),waiting=other.view==View.EDIT;
        u.text(109,198,103,waiting?"Идёт правка":bothEmpty?"Нет условий":me.agreed==version?"Жду ответа":other.empty()?"Без оплаты":
            me.empty()?"Подарок":"Сверь условия",waiting||other.empty()&&!bothEmpty?0xffb69b:0xb8ecd5);
        if(me.agreed==version)u.button(217,190,167,24,"Снять согласие",()->{
            reset();main(me,other,"Согласие снято.");inform(other,me,name(me.p)+" снял согласие.");
        });
        else {
            String label=bothEmpty?"Подтвердить":other.empty()?"Подарить…":me.empty()?"Принять подарок":"Подтвердить";
            String tip=(other.empty()?"Проверить безвозмездную передачу.":"После двух согласий вещи перейдут к новым владельцам.")+
                (me.coins()==0?"":"\n"+me.money.source());
            u.seal(217,190,167,24,label,tip,waiting||bothEmpty?null:()->{
                if(other.empty())gift(me,other,version);else confirm(me,other,version,false);
            });
        }
        if(!me.pending.isBlank()){msg=me.pending;me.pending="";}
        u.hint(msg);u.show(me.p);
    }
    private String unavailable(TradeOffer side,ItemStack stack){
        if(stack.isEmpty())return "В руке пусто";
        String known=Cash.blocked(stack);
        if(known!=null)return known;
        if(Cash.protectedGoods(side.p,stack))return "Эта вещь или её содержимое закреплены за тобой.";
        if(Cash.backpack(stack)&&!Cash.singlePack(side.p))return "Примерь или убери второй рюкзак перед обменом.";
        return null;
    }
    private void hand(Page u,int x,int w,TradeOffer me,TradeOffer other,Hand hand,String label){
        var s=hand.seen();
        boolean own=me.lines.containsKey(hand.slot());
        String hint=s.isEmpty()?"В руке пусто":Cash.sheet(s)?TradeOffer.privateLabel(hand.slot(),s):Cash.describe(s);
        String why=unavailable(me,s);
        if(!s.isEmpty()&&why!=null)hint+="\n"+why;
        if(own)hint+="\nВещь уже в обмене. Нажми на неё вверху.";
        String icon=why==null?(Cash.sheet(s)?"frostmarket:sealed_sheet":Cash.icon(s)):"";
        u.hand(x,164,w,label,icon,hint,why!=null||own||me.lines.size()>=limit?null:()->{
            if(!hand.same(me.p)){
                me.hand=Hand.main(me.p);me.second=Hand.take(me.p,36);
                main(me,other,"В руке уже другая вещь. Проверь её и выбери заново.");return;
            }
            select(me,other,hand.slot(),s,-1,hand);
        });
    }
    private void column(Page u,int x,TradeOffer side,TradeOffer other,boolean own){
        u.text(x+7,45,77,own?"Отдаю":"Получаю",own?0xffdda7:0xadf1cc);
        boolean sealed=side.agreed==revision;
        u.badge(x+81,41,sealed?"Согласен":side.view==View.EDIT?"Меняет":"Проверяет",sealed,own);
        int y=60;
        for(var line:side.lines.values()){
            String title=line.title();
            String tip=line.tip();
            if(own&&line.sheet()!=null){
                title=TradeOffer.privateLabel(line.slot(),line.seen());
                tip=title+"\n"+tip;
            }
            u.offer(x+3,y,174,line.icon(),title,line.amount(),tip+(own?"\nИзменить":"\nОсмотреть"),
                line.slot()==side.changedSlot?side.delta:"",
                own?()->edit(side,other,()->quantity(side,other,line.slot(),line.seen(),-1,null,"")):
                    ()->details(other,side,line));
            y+=19;
        }
        if(side.lines.isEmpty()&&side.coins()>0){
            u.bigIcon(x+12,78,38,"frostmarket:coin",own?side.money.source():"Монеты удачи");
            u.large(x+54,80,113,side.coins()+" мон.",GREEN);
            u.wrap(x+54,99,115,2,side.changedSlot==-2?"Сумма изменилась":own?"Оплачу монетами":"Оплата монетами");
        }else if(side.changedSlot>=0&&!side.lines.containsKey(side.changedSlot)&&y<=119)
            u.text(x+7,y+6,166,side.change,RED);
        else if(side.lines.isEmpty())
            u.wrap(x+12,81,156,3,own?"Выбери вещь из руки, из сумки или укажи сумму.":"Здесь появится встречное предложение.");
        if(side.changedSlot==-2||side.changedSlot==-3)u.note(x+3,138,174,19,"delta");
        u.icon(x+6,139,"frostmarket:coin",own?side.money.source():"Монеты удачи");
        String amount=(side.changedSlot==-2?side.delta:""+side.coins())+" мон.";
        u.text(x+26,side.wish.isBlank()?143:138,150,amount,side.changedSlot==-2?RED:GREEN);
        if(!side.wish.isBlank())u.text(x+26,148,150,(own?"Прошу ":"Просит ")+side.wish,RED);
    }
    private void gift(TradeOffer me,TradeOffer other,long version){
        if(!canSeal(version)||!other.empty())return;
        me.view=View.GIFT;
        Page u=page("Подарок",other,"Ты ничего не получишь взамен.");
        u.art(28,66,74,74,"parcel");
        u.text(118,56,255,"Получатель · "+name(other.p),RED);
        u.read(118,75,249,7,"Отдаю\n"+me.receipt()+(me.coins()>0?"\n"+me.money.source():""));
        if(!me.wish.isBlank())u.text(118,152,258,"Просьба «"+me.wish+"» останется без оплаты.",RED);
        // Positive action is deliberately away from the table's approval button.
        u.seal(16,187,154,26,"Подарить","Без встречной платы",()->confirm(me,other,version,true));
        u.button(179,187,205,26,"Вернуться к торгу",()->cancel(me,other));
        u.hint("Передача только после согласия получателя.");u.show(me.p);
    }
    private void details(TradeOffer me,TradeOffer other,Line line){
        me.view=View.READ;
        boolean sheet=line.sheet()!=null;
        Page u=page(sheet?"Закрытый лист":"Осмотр вещи",other,"В предложении · "+line.amount()+" шт.");
        // The player is still reading the original item. Patch only the status
        // above it, including on subsequent edits to other lines or payments.
        u.inspect(()->{
            var live=other.lines.get(line.slot());
            if(live==line)return "";
            if(live==null)return sheet?"Открыт прежний лист · проверь новый состав сделки":"Эту вещь убрали из предложения";
            if(!ItemStack.matches(live.seen(),line.seen()))return "В этой строке уже другая вещь";
            if(live.amount()!=line.amount())return "При открытии "+line.amount()+" шт. · сейчас "+live.amount()+" шт.";
            return sheet?"Открыта старая подпись · проверь лист ещё раз":"Условия изменились · сверь предложение";
        });
        u.panel(16,45,368,138);
        if(sheet){
            u.art(32,63,90,100,"cover");
            u.wrap(140,55,229,5,line.sheet().text());
            u.text(140,111,225,"Со слов продавца",RED);
            u.wrap(140,127,226,5,line.note().isBlank()?"Без описания":line.note());
        }else{
            u.bigIcon(35,81,55,line.icon(),line.tip());
            u.read(111,55,256,12,Cash.properties(line.seen()));
        }
        u.button(16,190,368,23,"К обмену",()->cancel(me,other));
        u.hint(sheet?"Путь откроется после передачи. За рассказ отвечает продавец.":"Сверь свойства. Длинное описание прокручивается колёсиком.");
        u.show(me.p);
    }
    private void pick(TradeOffer me,TradeOffer other,int offset,int replace,String note){
        var bag=Bag.of(me.p);List<Integer> occupied=new ArrayList<>();
        for(int i=0;i<37;i++)if(!bag.get(i).isEmpty()&&(replace<0||Cash.sheet(bag.get(i))&&i!=replace))occupied.add(i);
        int pages=Math.max(1,(occupied.size()+9)/10);
        int pg=Math.min(pages-1,offset);
        Page u=page(replace<0?"Сумка":"Заменить лист",other,"Страница "+(pg+1)+" / "+pages+"     В сделке "+me.lines.size()+" из "+limit);
        for(int i=0;i<10&&pg*10+i<occupied.size();i++){
            int slot=occupied.get(pg*10+i);
            ItemStack s=bag.get(slot);
            int x=16+(i%2)*188,y=44+i/2*28;
            String blocked=unavailable(me,s),tip=Cash.describe(s);
            String label=Cash.sheet(s)?TradeOffer.privateLabel(slot,s):s.getCount()+" × "+tip.split("\n",2)[0];
            if(me.lines.containsKey(slot))label="✓ "+label;
            u.icon(x+4,y+4,Cash.icon(s),tip);
            String hint=TradeOffer.slot(slot)+"\n"+tip+(blocked==null?"":"\n"+blocked);
            u.button(x+25,y,155,23,label,hint,()->{
                if(blocked!=null)pick(me,other,pg,replace,blocked);
                else if(replace>=0&&me.lines.containsKey(slot))pick(me,other,pg,replace,"Этот лист уже в сделке.");
                else if(replace<0&&!me.lines.containsKey(slot)&&me.lines.size()>=limit)
                    pick(me,other,pg,replace,"Места закончились. Убери одну позицию.");
                else select(me,other,slot,s,replace,null);
            });
        }
        if(occupied.isEmpty())u.text(25,75,330,replace<0?"В инвентаре пусто.":"Других печатных листов нет.");
        u.button(16,190,144,23,"К обмену",()->cancel(me,other));
        u.button(168,190,104,23,"Назад",pg>0?()->pick(me,other,pg-1,replace,""):null);
        u.button(280,190,104,23,"Дальше",pg+1<pages?()->pick(me,other,pg+1,replace,""):null);
        u.hint(note.isEmpty()?"Выбери вещь. Названия твоих листов видны только тебе.":note);u.show(me.p);
    }

    private void select(TradeOffer me,TradeOffer other,int slot,ItemStack seen,int replace,Hand hand){
        boolean quick=seen.getCount()==1&&!me.lines.containsKey(slot)&&replace<0;
        var sheet=Cash.sheet(seen)?SheetView.inspect(me.p,slot,seen):null;
        if(quick&&(!Cash.sheet(seen)||sheet!=null)){
            post(me,other,new Line(slot,seen,1,sheet,""),-1,hand);
            return;
        }
        Runnable editor=()->quantity(me,other,slot,seen,replace,hand,"");
        if(me.view==View.EDIT)editor.run();else edit(me,other,editor);
    }
    private void post(TradeOffer me,TradeOffer other,Line line,int replace,Hand hand){
        int slot=line.slot();
        if(hand!=null&&!hand.same(me.p)||!line.exact(me.p,Bag.of(me.p))){
            me.hand=Hand.main(me.p);me.second=Hand.take(me.p,36);
            if(me.view==View.EDIT)cancel(me,other);
            main(me,other,"Вещь или рука изменились. Проверь выбор заново.");return;
        }
        var old=me.lines.get(slot);
        if(replace>=0){
            if(old!=null||line.sheet()==null||!me.lines.containsKey(replace)||me.lines.get(replace).sheet()==null)return;
            me.lines.remove(replace);
        }else if(old==null&&me.lines.size()>=limit){main(me,other,"Сначала убери одну вещь.");return;}
        me.lines.put(slot,line);
        String diff,delta;
        if(replace>=0||old!=null&&line.sheet()!=null&&(!Objects.equals(old.sheet(),line.sheet())||
            !ItemStack.matches(old.seen(),line.seen()))){
            diff="Лист заменён";delta="замена";
        }else if(old==null){
            diff="Добавлено · "+line.amount()+" × "+line.title();delta="+";
        }else if(old.amount()!=line.amount()){
            diff=line.title()+" "+old.amount()+" → "+line.amount();delta=old.amount()+" →";
        }else{
            diff=line.sheet()!=null?"Подпись листа обновлена":"Обновлено · "+line.title();delta="правка";
        }
        changed(me,other,diff,slot,delta);
    }
    private void quantity(TradeOffer me,TradeOffer other,int slot,ItemStack s,int replace,Hand hand,String note){
        var old=me.lines.get(slot);
        boolean paper=Cash.sheet(s),single=s.getCount()==1;
        SheetView sheet=paper?SheetView.inspect(me.p,slot,s):null;
        boolean available=(!paper||sheet!=null)&&ItemStack.matches(Bag.of(me.p).get(slot),s);
        String tip=sheet!=null?sheet.text():Cash.describe(s);
        int n=s.getCount(),chosen=old==null?n:old.amount();
        Page u=page(paper?"Мой лист":single?"Моя вещь":"Сколько отдать",other,
            paper?TradeOffer.privateLabel(slot,s):TradeOffer.slot(slot)+" · "+n+" шт.");
        if(paper){
            u.art(20,46,74,78,"cover");
            u.text(106,50,268,"Покупатель увидит",GREEN);
            u.wrap(106,65,260,5,tip);
            u.input(16,123,368,23,"note",old==null?"":old.note(),"Со слов продавца · без самого пути",64);
            if(old!=null)u.button(199,152,185,23,"Заменить лист",()->pick(me,other,0,slot,""));
        }else{
            u.bigIcon(32,61,40,Cash.icon(s),tip);
            u.read(91,52,280,single?9:6,Cash.properties(s));
            if(!single){
                u.input(16,119,72,23,"count",""+chosen,"Шт.",3);
                u.adjust(93,119,26,23,"count","−1",-1,n);u.adjust(123,119,26,23,"count","+1",1,n);
                u.preset(156,119,48,23,"count","1",1);
                u.preset(209,119,91,23,"count","Половина",n/2);
                u.preset(305,119,79,23,"count","Всё",n);
                u.remaining(210,160,169,"count",n);
            }
        }
        if(old!=null)u.button(16,152,176,23,"Убрать из сделки",()->{
            me.lines.remove(slot);changed(me,other,"Убрано · "+old.title(),slot,"−");
        });
        u.button(16,189,143,24,"К обмену",()->cancel(me,other));
        u.primary(165,189,219,24,replace>=0?"Заменить":paper&&old!=null?"Сохранить подпись":"Предложить",
            !available?null:()->{
                int amount=single?1:number(u.value("count"));
                if(amount<1||amount>n){quantity(me,other,slot,s,replace,hand,"Нужно от 1 до "+n);return;}
                post(me,other,new Line(slot,s,amount,sheet,Cash.plain(u.value("note")).strip()),replace,hand);
            });
        u.hint(!available?(paper?"Лист недоступен. Проверь оригинал и совместимость Полевого атласа.":"Вещь изменилась. Выбери заново."):
            !note.isBlank()?note:paper?"Заголовок листа и данные пути останутся закрыты.":"Черновик виден только тебе.");
        u.show(me.p);
    }
    private static int number(String value){try{return Integer.parseInt(value.strip());}catch(NumberFormatException e){return -1;}}
    private void money(TradeOffer me,TradeOffer other,String note){
        Bag b=Bag.of(me.p);
        Page u=page("Предложить монеты",other,b.funds());
        u.art(23,58,74,57,"billfold_"+Cash.fullness(b.balance()));
        u.text(107,58,258,"На столе · "+me.coins()+" мон.",GREEN);
        u.text(107,76,258,"Доступно · "+b.balance()+" мон.");
        u.sources(107,95,261,b);
        u.adjust(16,127,45,24,"coins","−1",-1,b.balance());
        u.input(66,127,82,24,"coins",""+me.coins(),"Сумма",5);
        u.adjust(153,127,45,24,"coins","+1",1,b.balance());
        u.preset(203,127,69,24,"coins","Ноль",0);
        u.preset(277,127,107,24,"coins","Всё · "+b.balance(),b.balance());
        u.text(20,163,355,"Ноль убирает сумму. Отмена сохраняет прежнюю ставку.");
        u.button(16,189,143,24,"К обмену",()->cancel(me,other));
        u.primary(165,189,219,24,"Указать сумму",()->{
            int n=number(u.value("coins"));Payment payment=Payment.quote(me.p,n);
            if(payment==null){money(me,other,"Укажи от 0 до "+Bag.of(me.p).balance());return;}
            int before=me.coins();
            me.money=payment;
            String delta=before+" → "+n;
            changed(me,other,n==0?"Монеты убраны · "+delta:"Монеты "+delta,-2,delta);
        });
        u.hint(note.isBlank()?"Черновик виден только тебе. Оплата после двух согласий.":note);u.show(me.p);
    }
    private void wish(TradeOffer me,TradeOffer other){
        Page u=page("Моя просьба",other,"Цена или встречная вещь · по желанию");
        u.art(27,60,62,54,"envelope");
        u.wrap(104,63,265,5,"Попроси монеты или предмет. Друг сам положит их на стол. Можно договориться на других условиях.");
        u.input(16,125,368,24,"wish",me.wish,"Например, 3 монеты или пару поршней",26);
        u.text(21,161,352,"Оставь строку пустой, чтобы убрать просьбу.");
        u.button(16,189,143,24,"К обмену",()->cancel(me,other));
        u.primary(165,189,219,24,"Показать просьбу",()->{
            String text=Cash.plain(u.value("wish")).strip();
            me.wish=text.matches("[1-9][0-9]{0,4}")?text+" мон.":text;
            changed(me,other,me.wish.isEmpty()?"Просьба снята":"Просит "+me.wish,-3,"");
        });
        u.hint("Просьба сама по себе ничего не списывает.");u.show(me.p);
    }
}
