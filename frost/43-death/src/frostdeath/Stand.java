package frostdeath;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import static frostdeath.Contraband.*;

/** Thin packet router. The bundled stand uses the same server views and confirmations as a partner. */
final class Stand {
    final Shipping road;
    final Exchange desk;
    final Service game;
    // Never use a real lot id or a player name on the client. A short-lived
    // comparison key only allows the player to restore their draft for THIS lot.
    private record Scope(UUID lot,int number){}
    private final Map<UUID,Scope> atDesk=new HashMap<>();
    private int serial;
    private int scope(ServerPlayer p,Lot l){
        return atDesk.compute(p.getUUID(),(id,old)->old!=null&&old.lot.equals(l.id)?old:new Scope(l.id,++serial)).number;
    }
    private int balance(ServerPlayer p){
        if(!(road.partner instanceof Reception))return -1;
        try{
            var till=CashPort.get(p.server);
            return till==null?-1:till.available(p.getUUID());
        }catch(RuntimeException|LinkageError failure){return -1;}
    }
    private record Verify(Order order,Preview price,List<Wire.Line> lines){}
    private final Map<UUID,Verify> checks=new HashMap<>();
    private final Map<UUID,Map<UUID,Integer>> lists=new HashMap<>();
    Stand(Shipping road){this.road=road;desk=road.desk;game=road.game;}
    void leave(ServerPlayer p){atDesk.remove(p.getUUID());discardDraft(p);road.notes.forget(p.getUUID());}
    private void discardDraft(ServerPlayer p){checks.remove(p.getUUID());lists.remove(p.getUUID());desk.leave(p);}
    private static int ticks(long left){return (int)Math.clamp(left,0,Integer.MAX_VALUE);}
    void refresh(){
        for(var p:game.server.getPlayerList().getPlayers()){
            var menu=game.session(p);
            if(menu==null||!Campaign.present(p))continue;
            if(menu.mode()==Wire.DESK){
                var old=lists.get(p.getUUID());
                if(old!=null&&!old.equals(versions(p)))counter(p,"Состав на стойке изменился.");
                continue;
            }
            if(menu.lot().equals(Wire.NONE))continue;
            var l=game.ledger.get(menu.lot());
            if(l==null||l.revision!=menu.revision()){
                discardDraft(p);
                if(l!=null&&!Dispatch.pending(l)&&Dispatch.allowed(l,p.getUUID(),road.clock.now())&&
                    !Dispatch.hauled(l)&&Sites.accessible(p,l.place)){
                    offer(p,l,"Условия изменились. Проверь доступное количество и срок.");
                }else if(l!=null&&!Dispatch.pending(l)&&road.here(p)&&
                    (menu.mode()==Wire.REDEEM||menu.mode()==Wire.PUBLIC||menu.mode()==Wire.PRICE)&&
                    desk.card(p,l)!=null){
                    show(p,l,"Часть уже забрали. Сверь, какие вещи остались.");
                }else if(road.here(p)&&switch(menu.mode()){
                    case Wire.PRICE,Wire.REDEEM,Wire.FIXED,Wire.PUBLIC,Wire.VERIFY -> true;
                    default -> false;
                })counter(p,"Состав или право изменились. Проверь доступные партии.");
                else game.close(p,"Права изменились. Открой актуальную запись.");
            }
        }
    }
    private Map<UUID,Integer> versions(ServerPlayer p){
        var result=new LinkedHashMap<UUID,Integer>();
        for(var v:cards(p))result.put(v.id(),v.version());
        return result;
    }
    private static Wire.Line row(int k,String icon,String title,String hint,String detail,int flags){
        return new Wire.Line(k,icon,title,hint,detail,1,0,1,0).layout(-1,flags,"","",k);
    }
    private static boolean fragile(net.minecraft.world.item.ItemStack stack){
        return stack.isDamageableItem()&&((long)stack.getMaxDamage()-stack.getDamageValue())*6<=stack.getMaxDamage();
    }
    static String condition(net.minecraft.world.item.ItemStack stack){
        if(stack.isEmpty())return "";
        String wear=stack.isDamageableItem()?"Прочность "+Math.max(0,stack.getMaxDamage()-stack.getDamageValue())+"/"+stack.getMaxDamage():"";
        if(stack.isEnchanted())wear+=(wear.isEmpty()?"":" · ")+"Чары";
        return wear;
    }
    // A separated magazine and several stacks of sealed coins may travel together.
    // Use frozen handles and assay data, never a translated row caption or an icon.
    private static Map<Integer,Integer> sealedRows(Lot l){
        if(!Surrender.current(l)||!Dispatch.hauled(l))return Map.of();
        var out=new HashMap<Integer,Integer>();
        Dispatch.terms(l).rows().forEach((slot,q)->{
            if(Surrender.auto(l,q))out.put(TicketRows.id(l,slot),Wire.INCLUDED|(q.money()?Wire.COIN:0));
        });
        return out;
    }
    private static String contents(int cash,int ammo){
        if(ammo<=0)return Wire.coins(cash);
        return (cash>0?Wire.coins(cash)+" и ":"")+ammo+" патронов";
    }
    private static int sealedCount(List<Wire.Line> rows,boolean cash){
        int sum=0;
        for(var row:rows)if(row.has(Wire.INCLUDED)&&row.has(Wire.COIN)==cash)sum+=row.count();
        return sum;
    }
    private static Wire.Line fromLine(Line row,Lot l,boolean buy,boolean fixed,boolean publicly,int included){
        int cost=row.points(),portion=row.portion();
        int flags=(row.locked()?Wire.CLOSED_ROW:0)|(row.special()?Wire.SPECIAL:0);
        if(row.source().startsWith("В рюкзаке"))flags|=Wire.INSIDE;
        if(row.source().startsWith("Рюкзак"))flags|=Wire.PACK;
        String reason=row.reason();
        if(buy){
            flags|=publicly?Wire.PUBLIC_ROW:0;
            if(row.price()==null){
                cost=0;
                if(row.ownerFree()&&!row.locked())flags|=Wire.NO_COST;
                else flags|=Wire.CLOSED_ROW;
            }
            else cost=publicly?row.price().publicCost():row.price().redeem();
            // Points select a trophy. A buyer at a shelf only deals in physical coins.
            if(!row.locked()){
                String grouping=portion>1?" за "+portion+" шт.":" за штуку.";
                reason=cost==0?"Эти вещи можно вернуть бесплатно.":
                    "Цена "+Wire.coins(cost)+grouping+(portion>1?" За часть порции сумма округляется вверх.":"");
            }
        }else if(!row.special()&&row.price()!=null){
            var price=row.price();
            if(!row.locked()&&!fixed&&included==0){
                String buyout=price.sell()==0?"Скупщик не принимает.":"Скупщик · "+Wire.coins(price.sell())+" за "+(portion*price.sellPortions())+" шт.";
                reason=buyout+"\n"+reason;
            }
        }
        flags|=included;
        if(!buy&&row.ownerFree()&&!row.special())flags|=Wire.RESTRICTED;
        if(fixed)flags|=Wire.FIRM;
        var stack=l.stock(TicketRows.slot(l,row.id()));
        if(stack.isEnchanted())flags|=Wire.ENCHANTED;
        if(fragile(stack))flags|=Wire.WORN_OUT;
        return new Wire.Line(row.id(),row.icon(),row.name(),row.grade(),reason,row.count(),cost,portion,
            Math.max(0,Rates.LEVELS.indexOf(row.grade())+1)).layout(-1,flags,row.source(),condition(stack),row.family()).withValue(row.price()==null||row.price().sell()==0||buy?0:
                        row.price().needed(portion,1));
    }
    private List<Wire.Line> manifest(Lot l){
        var t=Dispatch.terms(l);
        List<Wire.Line> rows=new ArrayList<>();
        var families=new LinkedHashMap<Assay,Integer>();
        int piles=0;
        for(var e:t.rows().entrySet())if(e.getValue().money()&&!l.stock(e.getKey()).isEmpty())piles++;
        int loose=Math.max(0,l.policy.getInt("limit_coins")-l.policy.getInt("taken_coins"));
        for(var e:t.rows().entrySet()){
            int k=e.getKey();var q=e.getValue();var stock=l.stock(k);
            if(stock.isEmpty())continue;
            int instant=Quick.available(l,k);
            boolean closed=!Dispatch.raid(l)&&!q.money()&&q.cost()>Dispatch.budget(l)||q.special()&&Dispatch.spent(l)>0;
            boolean inside=Pockets.inside(k);
            String where=inside?"В рюкзаке":Pockets.backpack(stock)?"Рюкзак без вещей":Dispatch.raid(l)?"Уже изъято":q.money()?"Россыпь":"Из походного снаряжения";
            int bundle=Surrender.sealed(l);
            String detail=q.money()&&!Dispatch.raid(l)?
                (instant>0?piles>1?"Из всех стопок сразу не больше "+loose+". ":"Сейчас "+Wire.coins(instant)+". ":"")+
                (bundle>0?"За весь мешок "+Wire.coins(bundle)+". ":"")+
                "Всё, что останется вне пломбы, вернётся хозяину.":q.notes();
            boolean rounds=!q.money()&&Surrender.auto(l,q);
            if(rounds)detail="Патроны за всю предметную долю. СКС и патрон в стволе остаются хозяину.";
            if(q.special())detail=closed?"Припасы уже взяты. Заявка закрыта.":"Заявка заменяет всю долю. Подать её можно на приёмке.";
            if(instant>0){if(!q.money())detail+=" Предел общий для всех посетителей.";}
            else if(closed)detail="В оставшуюся долю не помещается. "+detail;
            else if(!q.money())detail=(Dispatch.raid(l)?"Выдача только на приёмке. ":"Пока под печатью. ")+detail;
            int flags=(inside?Wire.INSIDE:0)|(Pockets.backpack(stock)?Wire.PACK:0)|(q.special()?Wire.SPECIAL:0)|
                (q.money()&&!Dispatch.raid(l)?Wire.COIN:0)|(closed?Wire.CLOSED_ROW:0);
            if(fragile(stock))flags|=Wire.WORN_OUT;
            if(rounds)flags|=Wire.INCLUDED;
            var wear=condition(stock);
            if(!wear.isBlank())detail=wear+". "+detail;
            var row=new Wire.Line(k,q.displayIcon(),q.name(),q.grade(),detail,stock.getCount(),q.money()&&!Dispatch.raid(l)?0:q.cost(),
                q.portion(),q.tone()).withValue(instant).layout(-1,flags,where,instant>0?"Сразу · до "+instant:closed?"Закрыто":Dispatch.raid(l)?"Зафиксировано":
                    q.money()?bundle>0?"За весь мешок · "+bundle:"Хозяину":rounds?"Вся доля":"Под печатью",
                    families.computeIfAbsent(q,key->families.size()));
            rows.add(row);
        }
        rows.sort(Comparator.comparingInt(v->v.has(Wire.COIN)&&v.variable()>0?-1:v.variable()>0?0:v.has(Wire.CLOSED_ROW)?2:1));
        return rows;
    }
    void offer(ServerPlayer p,Lot l,String note){
        offer(p,l,note,note.isBlank()?Wire.Page.INFO:Wire.Page.ATTENTION);
    }
    private void offer(ServerPlayer p,Lot l,String note,int feedback){
        UUID who=p.getUUID();
        if(!road.valid(p,l)||!Dispatch.allowed(l,who,road.clock.now())){
            game.close(p,"Это право уже недоступно.");return;
        }
        boolean held=Dispatch.hauled(l);
        if(!held&&!Sites.accessible(p,l.place)){game.close(p,"Подойди к грузу.");return;}
        // Keep the carried view available even at the desk, e.g. for a voluntary handoff.
        boolean ground=Dispatch.ground(l),mine=l.owner.equals(who);
        if(Satchel.choosing(l)&&!mine){road.parcels.choose(p,l,note);return;}
        if(Satchel.fixed(l)){road.parcels.bag(p,l,note);return;}
        int mode=held?Wire.CARRIER:mine?Wire.MINE:ground?Wire.GROUND:Wire.PROMPT;
        var rows=manifest(l);
        if(rows.size()>Wire.MAX){game.close(p,"Слишком много строк. Обратись к смотрителю.");return;}
        var menu=game.issue(p,mode,l,List.of());
        long priority=Math.max(0,Dispatch.priority(l)-road.clock.now());
        String hint=held?"В пути. При гибели груз выпадет и его сможет поднять любой. Выдача у приёмщика.":
            mine?"Отбей всё оставшееся бесплатно. Уже взятые припасы не вернутся.":
            ground?"Мешок на земле. Взять может любой. Перехвати и доставь его к приёмщику.":
            priority>0?"До конца преимущества только ты можешь взять добычу. Припасы можно взять перед отправкой.":
                "Приоритет закончился. Кто первым возьмёт груз, тот и повезёт его.";
        String label=held?"Груз · "+l.ownerName():mine?"Твой груз":ground?"Брошенный мешок":"Трофеи";
        String summary="Доставка · "+road.timer(l);
        int factor=l.policy.getInt("factor");
        if(factor>0&&factor<100)summary="Повтор · "+factor+" % доли";
        String limit=Dispatch.raid(l)?"Сейф · состав закреплён":Dispatch.spent(l)>0?"Часть припасов уже взята":"Припасы пока не трогали";
        boolean cargo=Surrender.cargo(l);
        if(Surrender.sealed(l)>0){
            int keep=held||ground?0:Math.max(0,Surrender.total(l,Dispatch.terms(l))-Surrender.sealed(l)-
                Math.max(0,l.policy.getInt("limit_coins")-l.policy.getInt("taken_coins")));
            limit="В мешке "+Wire.coins(Surrender.sealed(l))+(keep>0?" · хозяину "+keep:"");
        }
        if(ground&&!mine){
            String load=road.nextLoad(p);
            if(!load.isEmpty())hint=load+". Доставь мешок в гараж. При гибели уронишь его.";
        }
        if(!cargo&&!mine)hint="Можно забрать только быструю часть. Путь до гаража не нужен.";
        else if(l.policy.getBoolean("magazine"))hint="За доставку "+contents(Surrender.sealed(l),7)+". СКС и патрон в стволе остаются хозяину.";
        else if(!mine&&!held&&!ground)hint=rows.stream().anyMatch(a->a.variable()>0)?
            "Стрелка — можно взять сейчас. Пломба — в гараже.":"Унеси мешок. На приёмке выберешь свою долю.";
        Wire.send(p,new Wire.Page(menu.nonce(),mode,label,note.isBlank()?hint:note,held?"Спрятать":mine?"Вернуть своё":cargo?"Унести мешок":"Оставить",
            Dispatch.budget(l),rows,ticks(Dispatch.left(l,road.clock.now())),summary,limit,cargo||mine?1:0,
            mode==Wire.PROMPT?ticks(priority):0).message(feedback));
    }
    void quick(ServerPlayer p,Lot l,String note){
        if(!road.valid(p,l)||!Dispatch.allowed(l,p.getUUID(),road.clock.now())||!Sites.accessible(p,l.place)||
            Dispatch.phase(l)!=Dispatch.READY||l.owner.equals(p.getUUID())){game.close(p,"Подбор уже недоступен.");return;}
        List<Wire.Line> rows=new ArrayList<>();
        boolean special=Dispatch.terms(l).rows().values().stream().anyMatch(Assay::special)&&Dispatch.spent(l)==0;
        for(var q:manifest(l)){
            int n=Quick.available(l,q.key());if(n==0)continue;
            rows.add(new Wire.Line(q.key(),q.icon(),q.name(),q.hint(),q.detail(),n,q.cost(),q.portion(),q.tone())
                .layout(-1,q.flags()|(special&&!q.has(Wire.COIN)?Wire.DANGER:0),q.source(),"Сразу в инвентарь",q.family()));
        }
        if(rows.isEmpty()){offer(p,l,note.isBlank()?"Быстрые порции закончились. Вези остаток к приёмщику.":note);return;}
        var menu=game.issue(p,Wire.QUICK,l,List.of());
        Wire.send(p,new Wire.Page(menu.nonce(),Wire.QUICK,"Взять сразу",note.isBlank()?
            (special?"Если взять припасы, заявку на оружие подать уже не получится. Монеты можно брать.":
            "Лимит на всю партию. Монеты идут отдельно. Каждую взятую порцию списываем из доли."):note,
            "Взять",Dispatch.budget(l),rows,ticks(Dispatch.left(l,road.clock.now())),"Выбери припасы","",0,ticks(Math.max(0,Dispatch.priority(l)-road.clock.now()))));
    }
    private void people(ServerPlayer p,Lot l){
        if(!road.valid(p,l)||!Dispatch.sameCourier(l,p.getUUID())){game.close(p,"У тебя уже нет груза.");return;}
        List<UUID> whom=new ArrayList<>();List<Wire.Line> rows=new ArrayList<>();
        for(var other:game.server.getPlayerList().getPlayers())if(Shipping.together(p,other)){
            boolean own=l.owner.equals(other.getUUID());
            rows.add(row(whom.size(),own?"minecraft:lantern":"minecraft:lead",other.getGameProfile().getName(),
                own?"Вернуть хозяину":"Передать груз",own?"Человек получит своё бесплатно.":"Получатель сможет присвоить долю. Ты лишишься прав на неё.",
                own?Wire.NO_COST:Wire.DANGER));whom.add(other.getUUID());
        }
        if(rows.isEmpty()){offer(p,l,"Рядом никого. Подойди к получателю на четыре блока.");return;}
        var menu=game.issue(p,Wire.PEOPLE,l,whom);
        Wire.send(p,new Wire.Page(menu.nonce(),Wire.PEOPLE,"Передача","Добровольная передача не добавляет времени. Получатель сможет забрать долю себе.",
            "Передать",0,rows,ticks(Dispatch.left(l,road.clock.now()))));
    }
    List<Card> cards(ServerPlayer p){
        var list=new ArrayList<>(desk.mine(p));
        list.addAll(desk.shelf(p));
        list.sort(Comparator.comparingInt(c->c.carrier()?0:c.kind()==Kind.CLAIM?1:c.kind()==Kind.PUBLIC?3:2));
        return list;
    }
    void counter(ServerPlayer p,String note){
        var gate=desk.access(p);
        if(!gate.available()){game.close(p,gate.reason());return;}
        road.floor.visit(p);road.speech.menu(p);
        var all=cards(p);
        if(note.isEmpty()&&!all.isEmpty()&&all.getFirst().carrier()&&all.stream().filter(Card::carrier).count()==1){
            var single=game.ledger.get(all.getFirst().id());
            if(Satchel.direct(single)&&!Dispatch.pending(single)){show(p,single,"");return;}
        }
        boolean tips=road.notes.offered(p);
        if(!tips&&all.size()==1&&note.isEmpty()){
            var lot=game.ledger.get(all.getFirst().id());
            if(lot!=null&&!Dispatch.pending(lot)){show(p,lot,"");return;}
        }
        var rows=new ArrayList<Wire.Line>();
        var ids=new ArrayList<UUID>();
        for(var c:all){
            if(ids.size()>=Wire.MAX)break;
            String detail=switch(c.kind()){
                case CARGO -> Satchel.fixed(game.ledger.get(c.id()))?"Забери всё, что выбрал у огня, вместе с монетами.":"Забери вещи, продай долю или совмести оба варианта.";
                case RAID -> "Изъятие уже выбрано в сейфе. Здесь выдаётся только то, что ты довёз.";
                case CLAIM -> "Заказ уже оплачен. Возьми вещи здесь. Повторно платить не придётся.";
                case RETURN -> "Забери бесплатно. Если нет места, остаток можно получить позже.";
                case BUYBACK -> "Только твоё время в выживании. Оплати часть или отработай без денег. Потом вещи попадут в продажу.";
                case PUBLIC -> "Срок выкупа закончился. Купить может любой. Товар не пополняется.";
                case CONTEST -> "Перепривязку можно оспорить у мачты за воротами.";
            };
            String hint=c.kind()==Kind.PUBLIC?"Купить":c.kind()==Kind.BUYBACK?"До продажи "+Shipping.format(c.left()):
                c.carrier()?"В пути · "+Shipping.format(c.left()):c.kind()==Kind.CONTEST?"Окно · "+Shipping.format(c.left()):
                    c.kind()==Kind.CLAIM?"Готово к выдаче":"Без оплаты";
            String symbol=c.kind()==Kind.PUBLIC?"minecraft:chest":c.carrier()?"minecraft:lead":c.kind()==Kind.CONTEST?"minecraft:iron_sword":
                c.kind()==Kind.BUYBACK?"minecraft:gold_nugget@lucky_coin":"minecraft:lantern";
            var physical=game.ledger.get(c.id());
            boolean wait=Workshop.owns(physical,p.getUUID());
            if(wait){
                detail=road.workshop.label(physical);
                hint=Workshop.held(physical)?"Работа · "+Wire.duration(Workshop.remaining(physical)):"Проверить чек";
                symbol="minecraft:anvil";
            }
            rows.add(row(ids.size(),symbol,wait?"Мой заказ · "+physical.number:c.label(),hint,detail,c.kind()==Kind.PUBLIC?Wire.PUBLIC_ROW:c.carrier()?Wire.CARRIER_ROW:0));
            ids.add(c.id());
        }
        if(tips&&ids.size()<Wire.MAX){
            rows.add(row(ids.size(),"minecraft:compass","Дорожные слухи","Спросить о грузе",
                "Доминик слышал о мешках в пути. Выбери пломбу и посмотри цену. Список бесплатный.",Wire.PUBLIC_ROW));
            ids.add(Wire.NONE);
        }
        var session=game.issue(p,Wire.DESK,null,ids);
        lists.put(p.getUUID(),versions(p));
        Wire.send(p,new Wire.Page(session.nonce(),Wire.DESK,"Приёмка",note.isEmpty()?
            rows.isEmpty()?"Пока нечего получать. Принеси запечатанный груз.":"Выбери партию. У каждой свои часы и своё право получения.":note,
            rows.isEmpty()?"Закрыть":"Открыть",0,rows).message(note.isBlank()?Wire.Page.INFO:Wire.Page.ATTENTION));
    }
    private void pending(ServerPlayer p,Lot l,boolean cancel){
        if(!Workshop.owns(l,p.getUUID())||!road.here(p)){game.close(p,"Подойди к своей стойке.");return;}
        var receipt=Invoice.read(l.policy.getCompound("pending"));
        var ticket=receipt.ticket();
        var job=Workshop.job(l);
        long left=Dispatch.phase(l)==Dispatch.BUYBACK?Math.max(0,l.policy.getLong("buy_until")-road.clock.personal(l.owner)):0;
        var rows=new ArrayList<Wire.Line>();
        for(var part:receipt.items().entrySet()){
            var q=Dispatch.terms(l).rows().get(part.getKey());if(q==null)continue;
            rows.add(new Wire.Line(rows.size(),q.displayIcon(),q.name(),cancel?"Вернётся на стойку":"Заказано ×"+part.getValue(),
                cancel?"Незавершённая работа будет сброшена. Взнос вернётся после подтверждения кассы.":
                "Готовые этапы сохраняются. Можешь уйти и вернуться до окончания личного срока.",part.getValue(),0,1,q.tone()));
        }
        if(rows.isEmpty())rows.add(row(0,"minecraft:paper","Расчёт за груз","Ожидает сверки","После сверки забери результат у стойки.",0));
        int mode=cancel?Wire.STOP_JOB:Wire.JOB;
        var page=game.issue(p,mode,l,List.of());
        boolean cancellable=!job.getBoolean("done")&&!job.getBoolean("conflict")&&!job.getBoolean("cancel");
        String title=cancel?"Отменить заказ?":Workshop.held(l)?"Наряд на работу":"Мой чек";
        String info=cancel?"Сделанные этапы пропадут. Касса вернёт взнос. Оплаченные вещи останутся за тобой.":road.workshop.label(l);
        Wire.send(p,new Wire.Page(page.nonce(),mode,title,info,cancel?"Да, отменить":Workshop.held(l)?"Продолжить":"Проверить",
            0,rows,ticks(left),"Взнос · "+Wire.coins(ticket.debit()),"",cancellable?1:0,0).work(Workshop.progress(l)));
    }
    void show(ServerPlayer p,Lot l,String note){
        if(Workshop.owns(l,p.getUUID())){pending(p,l,false);return;}
        if(l==null){game.close(p,"Этой партии уже нет.");return;}
        if(Dispatch.free(l)){
            if(!road.here(p)||!p.getUUID().equals(l.owner)){game.close(p,"Подойди к приёмщику.");return;}
            game.open(p,l,note);return;
        }
        if(Dispatch.sameCourier(l,p.getUUID())&&!road.here(p)){offer(p,l,note);return;}
        if(Satchel.direct(l)){road.parcels.show(p,l,note);return;}
        var view=desk.open(p,l.id);
        if(view.state()!=State.READY){game.close(p,view.note());return;}
        var c=view.card();
        boolean shop=c.kind()==Kind.PUBLIC,buy=c.kind()==Kind.BUYBACK;
        boolean raid=c.kind()==Kind.RAID;
        int mode=shop?Wire.PUBLIC:buy?Wire.REDEEM:raid?Wire.FIXED:c.kind()==Kind.CONTEST?Wire.CONTEST:Wire.PRICE;
        var included=sealedRows(l);
        var rows=view.lines().stream().map(r->fromLine(r,l,shop||buy,raid,shop,included.getOrDefault(r.id(),0))).toList();
        if(rows.size()>Wire.MAX){game.close(p,"Слишком много строк. Обратитесь к смотрителю.");return;}
        String info=switch(mode){
            case Wire.REDEEM -> "Срок идёт только пока ты играешь. Выбери часть или всё. Можно вернуть без монет за работу.";
            case Wire.PUBLIC -> "Продаются реальные вещи. После чужой покупки свободное количество уменьшится.";
            case Wire.FIXED -> "Мешок опечатан у сейфа. Забери всю добычу сразу.";
            case Wire.CONTEST -> rows.getFirst().detail();
            default -> c.legend()&&c.spent()==0?"Можно подать заявку вместо всей доли. Остальные вещи останутся у владельца.":
                l.policy.getBoolean("magazine")?"К выдаче "+contents(sealedCount(rows,true),sealedCount(rows,false))+". Патроны заменяют предметную долю.":
                Surrender.sealed(l)>0?"За доставку выдаём "+Wire.coins(Surrender.sealed(l))+". Добавь вещи или забери только монеты.":
                "Добавь вещи, которые хочешь забрать. Рюкзак и вещи внутри выбираются отдельно.";
        };
        String title=switch(mode){
            case Wire.REDEEM->"Личный выкуп";
            case Wire.PUBLIC->"Открытая полка";
            case Wire.FIXED->"Добыча из сейфа";
            case Wire.CONTEST->"Спор за образец";
            default->"Выбор трофеев";
        };
        String label=switch(mode){
            case Wire.REDEEM->"Выкупить";
            case Wire.PUBLIC->"Купить";
            case Wire.FIXED->"Получить всё";
            case Wire.CONTEST->p.getUUID().equals(l.owner)?"Оспорить":"Завершить";
            default->"Проверить выбор";
        };
        var menu=game.issue(p,mode,l,List.of());
        String summary=raid?"Сейф · под пломбой":c.carrier()?(c.spent()>0?"Припасы уже учтены":"Доставка"):buy?"До открытой продажи":"";
        Wire.send(p,new Wire.Page(menu.nonce(),mode,title,note.isBlank()?info:note,label,c.available(),
            rows,ticks(c.left()),summary,Campaign.DEMO?"Пробная квитанция":"",
            c.actions().stream().mapToInt(a->1<<a.ordinal()).sum(),0,road.rules.workBase(),road.rules.workUnit())
            .slip(scope(p,l),shop||buy?balance(p):-1).message(note.isBlank()?Wire.Page.INFO:Wire.Page.ATTENTION));
    }
    private List<Wire.Line> review(View view,Preview plan,Lot l){
        var paid=Surrender.current(l)&&view.card().carrier()?CounterTerms.owners(new TradeBook(l,road.partner),plan):null;
        var result=new ArrayList<Wire.Line>();
        var included=sealedRows(l);
        for(int pass=0;pass<3;pass++)for(var row:view.lines()){
            int k=row.id();
            int amount=(pass==0?plan.receive():pass==1?plan.sold():plan.owner()).getOrDefault(k,0);
            if(amount<1)continue;
            if(pass==2&&paid!=null){
                int payable=paid.getOrDefault(k,0);
                if(payable>0)result.add(new Wire.Line(result.size(),row.icon(),row.name(),"На выкуп хозяину","Владелец сможет вернуть за монеты или работой.",
                    payable,row.points(),row.portion(),1).layout(-1,Wire.REST,row.source(),"На выкуп хозяину",row.family()));
                if(amount>payable)result.add(new Wire.Line(result.size(),row.icon(),row.name(),"Бесплатно хозяину","Вернётся сразу без оплаты.",
                    amount-payable,0,1,1).layout(-1,Wire.REST,row.source(),"Бесплатно хозяину",row.family()));
                continue;
            }
            String status=pass==0?"Получишь":pass==1?"Выкупит скупщик":view.card().carrier()?
                row.ownerFree()?"Бесплатно хозяину":"На выкуп хозяину":row.ownerFree()?"Бесплатно на стойке":"Останется на стойке";
            int flags=pass==0?0:pass==1?Wire.SOLD:Wire.REST;
            if(pass==0)flags|=included.getOrDefault(k,0);
            var stock=l.stock(TicketRows.slot(l,row.id()));
            if(fragile(stock))flags|=Wire.WORN_OUT;
            var condition=condition(stock);
            String explain=pass==1?"Скупщик заберёт эту часть.":!condition.isBlank()?condition:
                view.card().carrier()?row.reason():status.equals("Получишь")?"Вещь из твоего заказа.":status;
            result.add(new Wire.Line(result.size(),row.icon(),row.name(),status,explain,amount,row.points(),row.portion(),row.special()?4:1)
                .layout(-1,flags,row.source(),status,row.family()));
        }
        return result;
    }
    private void prepare(ServerPlayer p,Lot l,Action type,Map<Integer,Integer> items,int contribution){
        var view=desk.open(p,l.id);
        if(view.state()!=State.READY){game.close(p,view.note());return;}
        if(items.values().stream().anyMatch(n->n<=0||n>65535)||contribution<0){show(p,l,"Проверь количество.");return;}
        var order=new Order(UUID.randomUUID(),l.id,l.revision,type,items,contribution);
        var plan=desk.preview(p,order);
        if(plan.state()!=State.READY){
            road.actor.add(p.getUUID(),GarageCues.Cue.REFUSAL);
            var current=game.ledger.get(l.id);
            if(current!=null&&current.revision==l.revision)show(p,current,plan.note());
            else counter(p,plan.note());
            return;
        }
        if(plan.charge()>0&&road.partner instanceof Reception){
            var till=CashPort.get(p.server);
            int balance=till==null?0:till.available(p.getUUID());
            road.speech.review(p,plan.charge(),plan.work(),balance>=plan.charge(),balance==plan.charge());
            if(balance<plan.charge()){
                road.actor.add(p.getUUID(),GarageCues.Cue.SHORT_OF_COINS);
                show(p,l,"Есть "+balance+" мон. Не хватает "+(plan.charge()-balance)+
                    (type==Action.BUY?". Уменьши выбор.":". Можно отработать даже без взноса."));
                return;
            }
        }
        var rows=review(view,plan,l);
        if(plan.charge()==0&&plan.work()>0)road.speech.review(p,0,plan.work(),true,false);
        if(type==Action.APPLY){
            var chosen=view.lines().stream().filter(v->items.containsKey(v.id())).findFirst().orElseThrow();
            rows.addFirst(row(rows.size(),chosen.icon(),"Заявка на оружие","Матрица сгорит",plan.note(),Wire.SPECIAL));
        }
        if(rows.size()>Wire.MAX){show(p,l,"Слишком много частей. Уменьши выбор.");return;}
        var check=new Verify(order,plan,List.copyOf(rows));checks.put(p.getUUID(),check);
        var session=game.issue(p,Wire.VERIFY,l,List.of());
        String pay=plan.reward()>0?"Выплата "+plan.reward()+" мон.":plan.charge()>0||plan.work()>0?
            plan.work()>0?"Взнос "+plan.charge()+" · "+Wire.duration(CounterTerms.seconds(road.rules,plan.work())):"К оплате "+plan.charge()+" мон.":"Без оплаты";
        String used=view.card().carrier()?Dispatch.raid(l)?"Сейф · списано при изъятии":
            plan.left()>0?"Часть доли":"Вся доля":"";
        String note=type==Action.WORK&&plan.work()>0?"Взнос "+Wire.coins(plan.charge())+" · работа "+Wire.duration(CounterTerms.seconds(road.rules,plan.work()))+". Забери заказ здесь, когда закончишь.":plan.note();
        if(view.card().carrier()&&!Dispatch.raid(l)&&!l.policy.getBoolean("magazine")&&type!=Action.APPLY){
            String sealed=Surrender.sealed(l)>0?" + "+Wire.coins(Surrender.sealed(l))+" из пломбы":"";
            if(plan.reward()>0)note="Продажа · "+Wire.coins(plan.reward())+sealed+". Остаток — хозяину.";
            else if(plan.left()>0)note="Заберёшь выбранное"+sealed+". Остальные вещи вернутся хозяину.";
            else note="Вся доля использована"+(sealed.isEmpty()?".":". Ещё "+Wire.coins(Surrender.sealed(l))+" из пломбы.");
            pay=plan.reward()>0?"Всего "+Wire.coins(plan.reward()+Surrender.sealed(l)):
                Surrender.sealed(l)>0?"Пломба · "+Wire.coins(Surrender.sealed(l)):"Выбор без доплаты";
        }
        int rounds=sealedCount(rows,false);
        if(rounds>0){
            pay=contents(sealedCount(rows,true),rounds);
            note="Патроны заменяют предметную долю. Оружие остаётся хозяину.";
        }
        if(Campaign.DEMO&&plan.charge()+plan.reward()+plan.work()>0)
            note=(type==Action.WORK&&plan.work()>0?"На стенде работа зачтётся сразу. ":"Учебный чек. Баланс не изменится. ")+note;
        if(type==Action.APPLY||type==Action.FINISH||type==Action.INTERRUPT)
            pay=type==Action.APPLY?"Матрица ×1":"Привязка";
        Wire.send(p,new Wire.Page(session.nonce(),Wire.VERIFY,"Проверка сделки",note,type==Action.WORK&&plan.work()>0?(Campaign.DEMO?"Сдать работу":"Начать работу"):"Подтвердить",
            plan.left(),rows,ticks(view.card().left()),used,pay,1<<type.ordinal(),0));
    }
    private void stamp(ServerPlayer p,Lot l){
        var check=checks.remove(p.getUUID());
        if(check==null||!check.order.id().equals(l.id)){game.close(p,"Проверь сделку заново.");return;}
        var result=desk.confirm(p,check.order);
        if(!result.committed()){
            var after=game.ledger.get(l.id);
            if(result.state()==State.WAITING&&Workshop.owns(after,p.getUUID())){
                game.follow(p,l.id);
                if(Workshop.held(after)){game.close(p,road.workshop.choose(p,after));return;}
                pending(p,after,false);return;
            }
            road.actor.add(p.getUUID(),GarageCues.Cue.REFUSAL);
            if(after!=null&&road.here(p)&&!Dispatch.pending(after)&&desk.card(p,after)!=null)
                show(p,after,result.note());
            else game.close(p,result.note());
            return;
        }
        Contact.STAMP.only(p,.69f);
        var v=check.price();
        if(v.charge()>=7)road.speech.mood(p,"dear",8,"TOUGH","LOST");
        else if(v.work()>0)road.speech.mood(p,"long",3,"LONG_TASK");
        String pay=v.reward()>0?"Выплата "+v.reward()+" мон.":v.work()+v.charge()>0?v.work()>0?"Взнос "+v.charge()+" · работа "+Wire.duration(CounterTerms.seconds(road.rules,v.work())):"Оплачено "+v.charge()+" мон.":"Печать снята";
        boolean binding=check.order.action()==Action.APPLY;
        boolean parked=result.state()==State.HELD||check.order.action()==Action.INTERRUPT;
        var rows=check.lines().stream().map(line->{
            String got=line.hint().replace("Получишь",parked?"Забрать у приёмщика":"Получено")
                .replace("Выкупит скупщик","Принято скупщиком").replace("Матрица сгорит","Матрица израсходована");
            return new Wire.Line(line.key(),line.icon(),line.name(),got,binding&&line.has(Wire.SPECIAL)?result.note():line.detail(),
                line.count(),line.cost(),line.portion(),line.tone()).layout(line.cell(),line.flags()|(parked&&!line.has(Wire.SOLD)&&!line.has(Wire.REST)?Wire.PARKED:0),line.source(),got,line.family());
        }).toList();
        if(binding)pay="Матрица ×1";
        if(!binding&&check.lines().stream().anyMatch(a->a.has(Wire.INCLUDED)))
            pay="Всего "+contents(v.reward()+sealedCount(rows,true),sealedCount(rows,false));
        game.receipt(p,new Wire.Page(Wire.NONE,Wire.SETTLED,binding?"Заявка принята":parked?"Вещи на стойке":"Сделка завершена",result.note(),"Готово",0,
            rows,0,Dispatch.raid(l)?"Списано в сейфе":result.points()>0?"Выбор подтверждён":"",pay));
    }
    boolean handle(ServerPlayer p,Service.Session menu,Wire.Intent r){
        int mode=menu.mode();
        if(mode==Wire.REPORTS){road.notes.handle(p,menu,r);return true;}
        if(mode==Wire.STUB){counter(p,"");return true;}
        if(mode==Wire.DESK){
            if(r.verb()==Wire.HISTORY){
                if(!road.here(p))game.close(p,"Подойди к стойке.");
                else LossNotes.show(game,p,true);
                return true;
            }
            if(r.verb()!=Wire.OPEN||r.row()<0||r.row()>=menu.choices().size()){game.close(p,"Приёмка закрыта.");return true;}
            var id=menu.choices().get(r.row());
            if(id.equals(Wire.NONE)){road.notes.open(p,"",null);return true;}
            var lot=game.ledger.get(id);
            if(lot==null||lists.getOrDefault(p.getUUID(),Map.of()).getOrDefault(id,-1)!=lot.revision)
                counter(p,"Остаток изменился. Проверь список.");
            else show(p,lot,"");
            return true;
        }
        if(ParcelPage.accepts(mode)){
            var lot=game.ledger.get(menu.lot());
            if(lot==null||lot.revision!=menu.revision()){
                // Crossing the end of priority changes the revision, never the meaning of the old click.
                if(mode==Wire.FOLD&&Satchel.choosing(lot)&&Dispatch.allowed(lot,p.getUUID(),road.clock.now())&&
                    Sites.accessible(p,lot.place))road.parcels.choose(p,lot,"Огонь открыт всем. Проверь набор и подтверди.");
                else game.close(p,"Состав изменился. Открой заново.");
                return true;
            }
            road.parcels.handle(p,lot,mode,r);return true;
        }
        if(mode!=Wire.PRICE&&mode!=Wire.PROMPT&&mode!=Wire.CARRIER&&mode!=Wire.GROUND&&mode!=Wire.MINE&&
            mode!=Wire.QUICK&&mode!=Wire.PEOPLE&&mode!=Wire.REDEEM&&mode!=Wire.PUBLIC&&mode!=Wire.FIXED&&
            mode!=Wire.JOB&&mode!=Wire.STOP_JOB&&mode!=Wire.VERIFY&&mode!=Wire.CONTEST)return false;
        Lot l=game.ledger.get(menu.lot());
        if(l==null||menu.revision()!=l.revision){game.close(p,"Состав партии изменился.");return true;}
        if(mode==Wire.JOB||mode==Wire.STOP_JOB){
            if(!Workshop.owns(l,p.getUUID())||!road.here(p)){game.close(p,"Права на чек изменились.");return true;}
            if(mode==Wire.JOB&&r.verb()==Wire.DECLINE){pending(p,l,true);road.speech.mood(p,"leaving",3,"STOP");}
            else if(r.verb()==Wire.ACCEPT)game.close(p,mode==Wire.STOP_JOB?road.workshop.cancel(p,l):road.workshop.choose(p,l));
            else if(mode==Wire.STOP_JOB)pending(p,l,false);
            else counter(p,"Все доступные партии.");
            return true;
        }
        if(mode==Wire.REDEEM&&r.verb()==Wire.HISTORY&&l.owner.equals(p.getUUID())&&road.here(p)){
            LossNotes.show(game,p,true);return true;
        }
        if(mode==Wire.VERIFY){
            if(r.verb()==Wire.ACCEPT)stamp(p,l);
            else {checks.remove(p.getUUID());show(p,l,"");}
            return true;
        }
        if(mode==Wire.QUICK){
            if(r.verb()==Wire.BACK){offer(p,l,"");return true;}
            var choice=Map.of(r.row(),r.amount());
            int price=Quick.total(l,choice);
            if(r.verb()!=Wire.TAKE||price<0||
               (price>0&&Dispatch.spent(l)==0&&Dispatch.terms(l).rows().values().stream().anyMatch(Assay::special)
                  &&!r.basket().equals(choice))){
                quick(p,l,"Проверь порцию и условия заявки.");return true;
            }
            String problem=road.fast(p,l,choice);
            var next=game.ledger.get(l.id);
            if(!problem.isEmpty())quick(p,l,problem);
            else if(next==null||!Dispatch.active(next))game.close(p,"Получено ×"+r.amount()+". Больше доступной добычи нет.");
            else offer(p,next,"У тебя в инвентаре ×"+r.amount()+". "+(Dispatch.budget(next)>0?"Остальное выберешь в гараже.":"Вся доля использована."),Wire.Page.RECEIVED);
            return true;
        }
        if(mode==Wire.PEOPLE){
            if(r.verb()!=Wire.PASS||r.row()<0||r.row()>=menu.choices().size()){offer(p,l,"");return true;}
            var receiver=game.server.getPlayerList().getPlayer(menu.choices().get(r.row()));
            String issue=road.pass(p,l,receiver);
            game.close(p,issue.isEmpty()?"Груз передан. У тебя больше нет прав на него.":issue);
            return true;
        }
        if(mode==Wire.CARRIER||mode==Wire.PROMPT||mode==Wire.GROUND||mode==Wire.MINE)respond(p,l,r);
        else settle(p,l,r);
        return true;
    }
    void respond(ServerPlayer p,Lot l,Wire.Intent r){
        if(!r.basket().isEmpty()){game.close(p,"Открой груз заново.");return;}
        if(r.verb()==Wire.RATIONS){quick(p,l,"");return;}
        if(r.verb()==Wire.TAKE&&Dispatch.phase(l)==Dispatch.READY&&!p.getUUID().equals(l.owner)){
            int count=Quick.available(l,r.row());
            if(count<=0||count!=r.amount()||Dispatch.terms(l).rows().values().stream().anyMatch(Assay::special)){
                offer(p,l,"Проверь доступную порцию.");return;
            }
            var issue=road.fast(p,l,Map.of(r.row(),count));
            var after=game.ledger.get(l.id);
            if(!issue.isBlank()){offer(p,l,issue);return;}
            String got=Dispatch.terms(l).rows().get(r.row()).money()?"Получено "+Wire.coins(count)+". ":"Припасы получены ×"+count+". ";
            if(after==null||!Dispatch.active(after))game.close(p,got+"Обыск закончен.");
            else offer(p,after,got+(Surrender.cargo(after)?"Мешок ещё у огня.":"Можно забрать остаток припасов."),Wire.Page.RECEIVED);
            return;
        }
        if(r.verb()==Wire.GIVE){people(p,l);return;}
        if(r.verb()==Wire.DROP){
            if(r.row()!=0||r.amount()!=0){game.close(p,"Открой груз заново.");return;}
            var result=road.drop(p,l);
            if(result.isEmpty())game.close(p,"Тайник на земле. Найти его может любой.");
            else if(road.valid(p,l)&&!Dispatch.pending(l)&&Dispatch.sameCourier(l,p.getUUID()))offer(p,l,result);
            else game.close(p,result);
            return;
        }
        if(r.verb()!=Wire.SEND||r.row()!=0||r.amount()!=1){game.close(p,"Осмотр завершён.");return;}
        String result=road.pickup(p,l);
        if(!result.isEmpty()){game.close(p,result);return;}
        var current=game.ledger.get(l.id);
        if(p.getUUID().equals(l.owner)){
            game.open(p,current,"Мешок снова твой. Забери бесплатно сейчас или вернись за остатком.");
            return;
        }
        game.close(p,"");
    }
    void settle(ServerPlayer p,Lot l,Wire.Intent r){
        if(r.verb()==Wire.BACK){counter(p,"Выбери другую партию.");return;}
        if(r.verb()==Wire.STAMP&&p instanceof Shipping.Training&&Campaign.DEMO){
            prepare(p,l,Action.TAKE,r.basket(),0);
            if(checks.containsKey(p.getUUID()))stamp(p,l);
            return;
        }
        if(r.verb()!=Wire.CHECK||r.row()<0||r.row()>=Action.values().length){
            game.close(p,"Подтверди предварительный расчёт.");return;
        }
        prepare(p,l,Action.values()[r.row()],r.basket(),r.amount());
    }
}
