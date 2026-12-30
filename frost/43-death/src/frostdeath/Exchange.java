package frostdeath;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import static frostdeath.Contraband.*;

/** One settlement path for the real partner, the isolated stand and the recovery worker. */
final class Exchange implements Desk {
    final Shipping road;
    final Ledger ledger;
    final JourneyClock clock;
    final Legend contest;
    private final Map<UUID,UUID> receipts=new HashMap<>();
    private final Map<UUID,Opened> open=new HashMap<>();
    private final Map<UUID,Draft> drafts=new HashMap<>();
    private final Set<UUID> calling=new HashSet<>();
    private boolean notifying;
    private record Opened(UUID lot,int revision,String site,long placement,CompoundTag rates){}
    private record Draft(Order order,Preview price,CompoundTag terms){}
    Lot reserved(UUID operation){return ledger.get(receipts.get(operation));}
    void invalidate(){open.clear();drafts.clear();}
    Exchange(Shipping road){
        this.road=road;ledger=road.store;clock=road.clock;
        for(var l:ledger.closed())index(l);
        for(var l:ledger.all())index(l);
        contest=new Legend(this);
        ledger.observe((before,next)->{
            index(next);
            contest.notice(next);
            if(road.partner!=null){
                var audience=new LinkedHashSet<UUID>();
                if(before!=null)audience(before,audience);
                audience(next,audience);
                for(var actor:audience)signal(actor,next.id,Event.CHANGED);
                if(Dispatch.phase(next)==Dispatch.PUBLIC||before!=null&&Dispatch.phase(before)==Dispatch.PUBLIC)
                    notifyPartner(()->road.partner.shelfChanged());
            }
        });
    }
    private void index(Lot lot){
        for(var r:lot.policy.getList("operations",Tag.TAG_COMPOUND))
            remember(((CompoundTag)r).getUUID("operation"),lot.id);
        if(Dispatch.pending(lot))remember(lot.policy.getCompound("pending").getUUID("operation"),lot.id);
    }
    private void remember(UUID op,UUID key){
        var old=receipts.putIfAbsent(op,key);
        if(old!=null&&!old.equals(key))throw new IllegalStateException("Duplicate receipt");
    }
    void leave(ServerPlayer actor){open.remove(actor.getUUID());drafts.remove(actor.getUUID());}
    private static void audience(Lot l,Set<UUID> out){
        if(Dispatch.phase(l)==Dispatch.PUBLIC||Dispatch.phase(l)==Dispatch.VAULT_PENDING)return;
        out.add(l.owner);
        for(String key:List.of("holder","applicant")){
            var id=Dispatch.uid(l,key);
            if(id!=null&&Dispatch.knows(l,id))out.add(id);
        }
    }
    private void notifyPartner(Runnable change){
        if(notifying)return;
        notifying=true;
        try{change.run();}
        catch(RuntimeException ignored){System.err.println("[FrostDeath] Merchant notification unavailable.");}
        finally{notifying=false;}
    }
    void signal(UUID actor,UUID lot,Event event){
        if(road.partner!=null&&actor!=null)notifyPartner(()->road.partner.changed(actor,lot,event));
    }
    boolean advance(Lot l){
        if(!ledger.ready()||ledger.get(l.id)!=l||Dispatch.pending(l))return false;
        if(Dispatch.active(l))return !road.expire(l);
        if(Dispatch.phase(l)==Dispatch.BUYBACK&&clock.personal(l.owner)>=l.policy.getLong("buy_until")){
            clock.save();
            ledger.commit(null,null,Remainder.publish(ledger,l,clock.now()).toArray(Lot[]::new));
            signal(l.owner,l.id,Event.EXPIRED);
            return false;
        }
        if(Dispatch.phase(l)==Dispatch.BIND)return contest.advance(l);
        return true;
    }
    private boolean ready(ServerPlayer p){
        return p!=null&&ledger.server.isSameThread()&&!notifying&&FrostDeath.current==road.game&&ledger.ready()&&p.server==ledger.server&&Campaign.present(p)&&road.enabled;
    }
    public Access access(ServerPlayer p){
        if(!ready(p))return new Access(false,"Вернись в основное выживание.",0);
        return road.garage.access(p);
    }
    public void interact(ServerPlayer p){if(ready(p))road.counter(p);}
    private static Set<Action> allowed(Action... actions){return Set.of(actions);}
    Card card(ServerPlayer p,Lot l){
        var who=p.getUUID();boolean carrier=Dispatch.sameCourier(l,who);
        Kind kind;
        String note;
        int available=0,spent=0;
        long left=0;
        boolean special=false;
        Set<Action> actions;
        if(carrier){
            var terms=Dispatch.terms(l);
            boolean raid=Dispatch.raid(l);
            kind=raid?Kind.RAID:Kind.CARGO;
            note=(raid?"Сейф · ":"Груз · ")+l.ownerName();
            available=raid?0:Dispatch.budget(l);spent=raid?l.policy.getInt("raid_cost"):Dispatch.spent(l);
            left=Dispatch.left(l,clock.now());
            special=terms.rows().values().stream().anyMatch(Assay::special);
            var set=EnumSet.noneOf(Action.class);
            if(special&&(raid||spent==0))set.add(Action.APPLY);
            if(!special||!raid)set.add(Action.TAKE);
            if(!raid&&!Satchel.fixed(l)&&!l.policy.getBoolean("magazine")&&(!(road.partner instanceof Reception rx)||rx.openFor(who,"sell")))set.addAll(allowed(Action.SELL,Action.MIXED));
            actions=Set.copyOf(set);
        }else if(Dispatch.free(l)&&who.equals(l.owner)){
            kind=Dispatch.phase(l)==Dispatch.PAID?Kind.CLAIM:Kind.RETURN;
            note=(kind==Kind.CLAIM?"Уже оплачено":"Бесплатный возврат")+" · "+l.number;
            actions=allowed(Action.RESTORE,Action.STOW);
        }else if(Dispatch.phase(l)==Dispatch.BUYBACK&&who.equals(l.owner)){
            kind=Kind.BUYBACK;note="Личный выкуп · "+l.number;
            left=Math.max(0,l.policy.getLong("buy_until")-clock.personal(l.owner));
            actions=allowed(Action.REDEEM,Action.WORK);
        }else if(Dispatch.phase(l)==Dispatch.PUBLIC){
            kind=Kind.PUBLIC;note="Открытая продажа · "+l.stacks()+" поз.";
            actions=allowed(Action.BUY);
        }else if(Dispatch.phase(l)==Dispatch.BIND&&Dispatch.knows(l,who))return contest.card(p,l);
        else return null;
        if(Dispatch.pending(l))actions=Set.of();
        return new Card(l.id,l.revision,kind,note,available,spent,left,carrier,special,actions);
    }
    private List<Card> list(ServerPlayer p,boolean publicOnly){
        if(!ready(p)||publicOnly&&!access(p).available())return List.of();
        var cards=new ArrayList<Card>();
        for(var l:ledger.all()){
            if(!Dispatch.pending(l)&&!advance(l))continue;
            if(Dispatch.pending(l)&&!p.getUUID().equals(l.policy.getCompound("pending").getUUID("actor")))continue;
            Card v=card(p,l);
            if(v!=null&&publicOnly==(v.kind()==Kind.PUBLIC))cards.add(v);
        }
        return List.copyOf(cards);
    }
    public List<Card> mine(ServerPlayer p){return list(p,false);}
    public List<Card> shelf(ServerPlayer p){return list(p,true);}
    private static View denied(State state,String note){return new View(state,note,null,List.of());}
    public View open(ServerPlayer p,UUID id){
        if(!ready(p))return denied(State.OFFLINE,"Приёмка недоступна.");
        leave(p);
        Lot l=ledger.get(id);
        if(l==null)return denied(State.STALE,"Партия уже закрыта.");
        if(Dispatch.pending(l))return denied(State.WAITING,"Сверяем предыдущую квитанцию.");
        if(!advance(l))return denied(State.EXPIRED,"Срок изменился. Открой список заново.");
        Card v=card(p,l);
        if(v==null)return denied(State.DENIED,"Нет права на эту партию.");
        var point=access(p);
        boolean dispute=v.kind()==Kind.CONTEST;
        if(!point.available()&&!(dispute&&Sites.accessible(p,road.site.challenge())))
            return denied(point.combatTicks()>0?State.IN_COMBAT:State.DENIED,point.reason());
        List<Line> lines;
        var rates=new CompoundTag();
        try{
            if(dispute)lines=contest.lines(l);
            else if(Dispatch.free(l)){
                lines=new ArrayList<>();
                for(int i=0;i<l.size();i++)if(!l.item(i).isEmpty())lines.add(new Line(i,Service.icon(l.item(i)),"","Возврат",
                    l.item(i).getCount(),0,1,i,"Уже принадлежит тебе.",Outfit.origin(l,i).label(),null,false,false,true));
            }else{
                var book=new TradeBook(l,road.partner);
                rates=CounterTerms.rates(book);lines=List.copyOf(book.shown.values());
            }
        }catch(RuntimeException ex){return denied(State.OFFLINE,"Скупщик не подтвердил цены. Имущество сохранено.");}
        if(point.available()||dispute){
            open.put(p.getUUID(),new Opened(id,l.revision,road.site.key(),road.placement,rates));
            signal(p.getUUID(),l.id,Event.OPEN);
        }
        return new View(State.READY,point.available()?"":point.reason(),v,lines);
    }
    private Preview authorize(ServerPlayer p,Order o){
        if(!ready(p)||p.containerMenu!=p.inventoryMenu||!p.containerMenu.getCarried().isEmpty())
            return Preview.fail(State.DENIED,"Закрой другое меню и освободи курсор.");
        Lot l=ledger.get(o.id());
        if(l==null||l.revision!=o.version())return Preview.fail(State.STALE,"Состав партии изменился.");
        if(Dispatch.pending(l))return Preview.fail(State.WAITING,"Ждём ответ приёмщика.");
        if(!advance(l))return Preview.fail(State.EXPIRED,"Время вышло. Открой актуальную запись.");
        Card v=card(p,l);
        if(v==null||!v.actions().contains(o.action()))return Preview.fail(State.DENIED,"Сейчас это действие недоступно.");
        var gate=access(p);
        if(v.kind()!=Kind.CONTEST&&!gate.available())return Preview.fail(gate.combatTicks()>0?State.IN_COMBAT:State.DENIED,gate.reason());
        var window=open.get(p.getUUID());
        if(window==null||!window.lot().equals(o.id())||window.revision()!=o.version()||window.placement()!=road.placement||
            !window.site().equals(road.site.key()))
            return Preview.fail(State.STALE,"Заново открой партию возле приёмщика.");
        if(!CashPort.allow(ledger.server,p.getUUID()))return Preview.fail(State.WAITING,"Предыдущая выдача ещё сверяется. Вещи сохранены.");
        if(road.partner instanceof Reception rx){
            if(Satchel.direct(l)&&rx.tariff().isBlank())return Preview.fail(State.OFFLINE,"Касса не отвечает. Мешок остаётся у тебя.");
            if(o.action()==Action.BUY&&!rx.openFor(p.getUUID(),"public"))
                return Preview.fail(State.OFFLINE,"Сейчас полка закрыта. Покупка не проведена.");
            if((o.action()==Action.REDEEM||o.action()==Action.WORK)&&rx.tariff().isBlank())
                return Preview.fail(State.OFFLINE,"Касса недоступна. Бесплатную часть можно получить отдельно.");
        }
        return null;
    }
    private Preview quote(ServerPlayer p,Order o){
        var failure=authorize(p,o);
        if(failure!=null)return failure;
        Lot l=ledger.get(o.id());
        if(Dispatch.phase(l)==Dispatch.BIND||o.action()==Action.APPLY)return contest.preview(p,l,o);
        if(Dispatch.free(l)){
            if(o.contribution()!=0||o.items().size()>1)return Preview.fail(State.INVALID,"Выбери одну стопку или весь возврат.");
            int pick=o.items().keySet().stream().findFirst().orElse(-1);
            int qty=o.items().getOrDefault(pick,0);
            if(!o.items().isEmpty()&&(pick<0||pick>=l.size()||qty>l.item(pick).getCount()))
                return Preview.fail(State.INVALID,"Неверное количество.");
            var plan=new ReturnPlan(p,l,o.action()==Action.RESTORE,pick,qty);
            var get=new LinkedHashMap<Integer,Integer>();
            plan.moves.forEach((k,m)->{if(m.count()>0)get.put(k,m.count());});
            var rest=new LinkedHashMap<Integer,Integer>();
            for(int i=0;i<l.size();i++){
                int left=l.item(i).getCount()-get.getOrDefault(i,0);
                if(left>0)rest.put(i,left);
            }
            return new Preview(get.isEmpty()?State.NO_SPACE:State.READY,plan.summary(),0,0,0,0,0,get,Map.of(),rest,plan.pending==0);
        }
        try{
            var b=new TradeBook(l,road.partner);
            if(!CounterTerms.rates(b).equals(open.get(p.getUUID()).rates()))return Preview.fail(State.STALE,"Цена изменилась. Открой партию ещё раз.");
            return b.preview(p,o,ledger);
        }
        catch(RuntimeException e){return Preview.fail(State.OFFLINE,"Стоимость не подтверждена. Попробуй позже.");}
    }
    private CompoundTag reviewed(Order o,Preview v){
        var l=ledger.get(o.id());
        if(l==null||Dispatch.free(l)||Dispatch.phase(l)==Dispatch.BIND||o.action()==Action.APPLY)return new CompoundTag();
        return CounterTerms.review(new TradeBook(l,road.partner),v);
    }
    public Preview preview(ServerPlayer p,Order o){
        if(!ready(p))return Preview.fail(State.OFFLINE,"Приёмка недоступна.");
        drafts.remove(p.getUUID());
        var v=quote(p,o);
        if(v.state()==State.READY)drafts.put(p.getUUID(),new Draft(o,v,reviewed(o,v)));
        return v;
    }
    // A held receipt is live. Replaying a request while the first cycle
    // is waiting must describe the same next action, not an unknown debit.
    private Result progress(Lot lot,net.minecraft.nbt.CompoundTag row){
        return !row.contains("state")&&row.getInt("work")>0&&Dispatch.pending(lot)?
            Result.fail(State.WAITING,road.workshop.label(lot),row.getUUID("operation")):Invoice.result(row);
    }
    public Result status(ServerPlayer p,UUID op){
        if(!ready(p)||!receipts.containsKey(op))return Result.fail(State.UNKNOWN,"Квитанция не найдена.",op);
        var l=ledger.history(receipts.get(op));
        var row=l==null?null:Invoice.find(l,op);
        if(row==null||!p.getUUID().equals(row.getUUID("actor")))return Result.fail(State.UNKNOWN,"Квитанция не найдена.",op);
        return progress(l,row);
    }
    public Optional<Receipt> receipt(ServerPlayer p,UUID op){
        if(!ready(p)||!receipts.containsKey(op))return Optional.empty();
        var l=ledger.history(receipts.get(op));
        var row=l==null?null:Invoice.find(l,op);
        if(row==null||!p.getUUID().equals(row.getUUID("actor")))return Optional.empty();
        Lot right=row.hasUUID("right")?ledger.get(row.getUUID("right")):null;
        boolean collectible=right!=null&&right.owner.equals(p.getUUID())&&Dispatch.free(right)&&!right.empty();
        return Optional.of(Invoice.receipt(row,l.id,collectible,progress(l,row)));
    }
    public Result confirm(ServerPlayer p,Order o){
        if(!ready(p))return Result.fail(State.OFFLINE,"Приёмка недоступна.",o.operation());
        if(receipts.containsKey(o.operation())){
            var source=ledger.history(receipts.get(o.operation()));
            var row=source==null?null:Invoice.find(source,o.operation());
            if(row==null||!p.getUUID().equals(row.getUUID("actor")))
                return Result.fail(State.UNKNOWN,"Квитанция не найдена.",o.operation());
            if(!o.id().equals(source.id)||!Invoice.same(row,o))
                return Result.fail(State.STALE,"Номер использован для другого заказа. Запроси квитанцию.",o.operation());
            return progress(source,row);
        }
        var previous=drafts.remove(p.getUUID());
        var v=quote(p,o);
        if(v.state()!=State.READY)return Result.fail(v.state(),v.note(),o.operation());
        if(!new Draft(o,v,reviewed(o,v)).equals(previous))return Result.fail(State.STALE,"Проверь итог ещё раз.",o.operation());
        var l=ledger.get(o.id());var actor=p.getUUID();
        if(Dispatch.phase(l)==Dispatch.BIND||o.action()==Action.APPLY)return contest.confirm(p,l,o);
        if(Dispatch.free(l)){
            int pick=o.items().keySet().stream().findFirst().orElse(-1);
            var plan=new ReturnPlan(p,l,o.action()==Action.RESTORE,pick,o.items().getOrDefault(pick,0));
            var next=ledger.edit(l);
            TrailEvents.units(next,l,o.operation(),actor,Dispatch.phase(l)==Dispatch.PAID?"goods.received":"goods.returned",v.receive(),"counter");
            plan.apply(next);
            var invoice=new Invoice(new Ticket(o.operation(),actor,o.action(),0,0,0,road.site.key()),"",0,v.receive(),Map.of(),true).withOrder(o,v);
            Result result=invoice.record(next,State.OK,plan.summary(),next.empty()?null:next.id);
            clock.save();ledger.commit(p,plan.packing,next);
            return result;
        }
        var book=new TradeBook(l,road.partner);
        var invoice=book.invoice(p,o,v);
        try{CounterTerms.bind(road,book,invoice,v,previous.terms());}
        catch(RuntimeException|LinkageError failure){return Result.fail(State.STALE,"Ставка не подтверждена. Снова открой партию.",o.operation());}
        if(!invoice.billable())return complete(l,invoice,p);
        var locked=ledger.edit(l);
        locked.policy.put("pending",invoice.tag());
        Dispatch.event(locked,clock.now(),"reserved",actor);
        clock.save();ledger.commit(null,null,locked);
        if(invoice.ticket().work()>0)signal(actor,l.id,Event.WORK_BEGIN);
        return prove(locked,invoice,p,true);
    }
    private Result prove(Lot l,Invoice invoice,ServerPlayer p,boolean first){
        var ticket=invoice.ticket();
        if(!road.site.key().equals(ticket.site())||!calling.add(ticket.operation()))
            return Result.fail(State.WAITING,"Проверяем чек у выдавшего его приёмщика.",ticket.operation());
        try{
            Proof payment;
            boolean due=Dispatch.phase(l)==Dispatch.BUYBACK&&clock.personal(l.owner)>=l.policy.getLong("buy_until")||
                Dispatch.active(l)&&clock.now()>=Dispatch.until(l);
            boolean response=true;
            try{payment=first?road.partner.transact(ticket):due?road.partner.deadline(ticket):road.partner.status(ticket);}
            catch(RuntimeException|LinkageError failure){response=false;payment=Proof.PENDING;}
            if(payment==null||payment==Proof.PENDING){
                boolean split=Dispatch.sale(l)&&!l.policy.getBoolean("partial_reserve");
                boolean update=road.workshop.changed(l);
                Lot locked=l;
                if(split||update){
                    var portions=split?Remainder.reserve(ledger,l,invoice,clock.now()):List.of(ledger.edit(l));
                    locked=portions.getFirst();
                    road.workshop.apply(locked);
                    clock.save();ledger.commit(null,null,portions.toArray(Lot[]::new));
                    if(portions.size()>1)advance(portions.get(1));
                }
                if(first&&ticket.work()>0)signal(ticket.actor(),l.id,Event.WORK_WAIT);
                return Result.fail(State.WAITING,road.workshop.label(locked),ticket.operation());
            }
            if(payment==Proof.ACCEPTED)return complete(l,invoice,p);
            Lot next=ledger.edit(l);
            road.workshop.clear(next);
            next.policy.remove("partial_reserve");
            road.declined(next);
            var result=invoice.record(next,State.REFUSED,"Приёмщик не подтвердил операцию. Списание отменено.",null);
            Dispatch.event(next,clock.now(),"cancelled",ticket.actor());
            clock.save();ledger.commit(null,null,next);
            signal(ticket.actor(),l.id,ticket.work()>0?Event.WORK_CANCEL:Event.RELEASED);
            advance(next);
            return result;
        }finally{calling.remove(ticket.operation());}
    }
    void recover(Lot l){
        if(!Dispatch.pending(l)||!ledger.ready()||!road.enabled)return;
        var invoice=Invoice.read(l.policy.getCompound("pending"));
        prove(l,invoice,null,false);
    }
    /** The merchant has one durable proof. The actual award, original debit and receipt now
     * commit together, or remain recoverable from that proof if the process stops here. */
    private Result complete(Lot l,Invoice order,ServerPlayer p){
        var ticket=order.ticket();
        if(ledger.get(l.id)!=l)return Result.fail(State.STALE,"Уже обработано.",ticket.operation());
        var changed=new ArrayList<Lot>();
        var next=ledger.edit(l);
        road.workshop.clear(next);
        next.policy.remove("partial_reserve");next.policy.remove("pending_fall");
        Lot parcel=null;
        if(!order.items().isEmpty())parcel=Remainder.award(ledger,l,ticket.actor(),order.alias(),order.items());
        var terms=Remainder.debit(next,order.debit());
        boolean closing=Dispatch.hauled(l);
        if(closing){
            LossNotes.record(next,l,order.items(),Dispatch.raid(l)?"raid":"counter");
            LossNotes.record(next,l,order.sold(),"sold");
            Dispatch.receipt(next,clock.now(),ticket.operation(),order.points()+Dispatch.spent(l),order.debit());
            if(Dispatch.raid(l)&&!next.empty())throw new IllegalStateException("Remainder in a fixed consignment");
            if(Satchel.fixed(l)){
                // Everything outside the recorded subset was released at the fire.
                var due=Satchel.pledge(l);
                var actual=new LinkedHashMap<Integer,Integer>();
                for(int k:Remainder.positions(next))actual.put(TicketRows.id(next,k),next.stock(k).getCount());
                if(!actual.equals(due))throw new IllegalStateException("Changed pledge");
                if(!actual.isEmpty()){
                    Dispatch.setShelf(next,Dispatch.BUYBACK);
                    Dispatch.freeze(next,terms);
                    next.policy.putLong("buy_until",Math.addExact(clock.personal(next.owner),road.rules.buyback()));
                    Dispatch.event(next,clock.now(),"buyback_ready",next.owner);
                }
            }else if(Surrender.current(l)){
                var free=CounterTerms.split(ledger,next,terms,order,clock.now(),clock.personal(next.owner),road.rules.buyback());
                if(free!=null)changed.add(free);
            }else if(!Dispatch.raid(l)){
                Remainder.price(next,terms,clock.personal(next.owner),road.rules.buyback());
                var protectedSample=Remainder.freeSamples(ledger,next,clock.now());
                if(protectedSample!=null)changed.add(protectedSample);
            }
        }else{
            Remainder.afterPurchase(next,terms);
            Dispatch.event(next,clock.now(),"purchased",ticket.actor());
        }
        // When an asynchronous proof arrives later, always hold the paid goods. The payer might be
        // offline, in the lobby or standing at another shop. They can collect from the same API.
        Packing packing=null;
        var received=new LinkedHashMap<Integer,Integer>();
        var held=new LinkedHashMap<>(order.items());
        if(parcel!=null&&p!=null&&ready(p)&&p.getUUID().equals(ticket.actor())&&road.here(p)
            &&CashPort.allow(ledger.server,p.getUUID())
            &&p.containerMenu==p.inventoryMenu&&p.containerMenu.getCarried().isEmpty()){
            var plan=new ReturnPlan(p,parcel,order.restore(),-1,0);
            if(plan.pending==0){
                packing=plan.packing;parcel=null;received.putAll(held);held.clear();
            }else if(Satchel.direct(l)&&plan.given>0){
                // Foreign awards append in sorted source order, with no home-slot remapping.
                packing=plan.packing;
                int out=41;
                for(int k:new TreeSet<>(order.items().keySet())){
                    var m=plan.moves.get(out++);
                    if(m==null||m.qty()!=order.items().get(k))throw new IllegalStateException("Changed delivery");
                    if(m.count()>0)received.put(k,m.count());
                    if(m.left()==0)held.remove(k);else held.put(k,m.left());
                }
                plan.apply(parcel);
            }
        }
        if(parcel!=null){
            parcel.policy.putUUID("receipt28",ticket.operation());
            TrailEvents.units(next,l,ticket.operation(),ticket.actor(),"claim.available",held,"held");
        }
        if(closing)TrailEvents.add(next,ticket.operation(),ticket.actor(),Dispatch.raid(l)?"raid.delivered":"cargo.delivered","",1,"accepted");
        if(ticket.work()>0)TrailEvents.add(next,ticket.operation(),ticket.actor(),"work.finished","",ticket.work(),"accepted");
        if(!order.sold().isEmpty())TrailEvents.units(next,l,ticket.operation(),ticket.actor(),"goods.sold",order.sold(),"accepted");
        if(packing!=null)TrailEvents.units(next,l,ticket.operation(),ticket.actor(),"goods.received",received,"counter");
        if(Satchel.direct(l))order.request().put("held30",Dispatch.quantities(held));
        String text=parcel!=null?received.isEmpty()?"Весь мешок ждёт на стойке. Освободи место.":"Часть в инвентаре. Остаток ждёт на стойке.":
            !closing?"Получено. Повторная оплата не нужна.":
            Dispatch.raid(l)?"Выдано ровно то, что изъято из сейфа. Полки не изменились.":
            next.empty()?"Груз оформлен полностью.":Dispatch.sale(next)?
                "Остаток доступен хозяину для выкупа и работы. Личное защищено.":"Закрытая часть вернётся владельцу бесплатно.";
        var result=order.record(next,parcel==null?State.OK:State.HELD,text,parcel==null?null:parcel.id);
        changed.add(next);if(parcel!=null)changed.add(parcel);
        clock.save();
        ledger.commit(packing==null?null:p,packing,changed.toArray(Lot[]::new));
        if(closing&&!Dispatch.raid(l)){
            int sold=order.sold().values().stream().mapToInt(Integer::intValue).sum();
            int taken=order.items().values().stream().mapToInt(Integer::intValue).sum();
            road.note(l.owner,"Мешок сдан. Уже забрали "+(sold+taken)+" шт."+
                (Dispatch.sale(next)?" Часть вещей можно выкупить или отработать.":"")+
                (changed.stream().anyMatch(a->l.owner.equals(a.owner)&&Dispatch.free(a)&&!a.empty())?" Остальное забери бесплатно у стойки.":""));
        }
        if(Dispatch.sale(next))advance(next);
        road.refreshLoads();
        if(ticket.work()>0)signal(ticket.actor(),l.id,Event.WORK_DONE);
        signal(ticket.actor(),l.id,Event.COMMITTED);
        return result;
    }
}
