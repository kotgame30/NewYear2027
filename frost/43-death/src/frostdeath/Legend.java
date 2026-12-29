package frostdeath;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import static frostdeath.Contraband.*;

/** No production P09 issuer. The proof used in the isolated exercise is a receipt of this ledger.
 * Its current version is derived from completed transfers; it is not an independent item registry. */
final class Legend {
    private static final String KEY="fw_p09_sample";
    private final Exchange desk;
    private final Ledger store;
    private final JourneyClock clock;
    private final Map<UUID,Seal> current=new HashMap<>();
    private record Seal(UUID owner,int revision){}
    Legend(Exchange reception){
        desk=reception;store=desk.ledger;clock=desk.clock;
        for(var l:store.closed())notice(l);
        for(var l:store.all())notice(l);
    }
    void notice(Lot lot){
        var p=lot.policy;
        if(!p.hasUUID("p09_id")||!p.hasUUID("p09_owner"))return;
        var id=p.getUUID("p09_id");
        var seal=new Seal(p.getUUID("p09_owner"),p.getInt("p09_revision"));
        var old=current.get(id);
        if(old==null||old.revision<seal.revision)current.put(id,seal);
        else if(old.revision==seal.revision&&!old.equals(seal))throw new IllegalStateException("Conflicting sample receipts");
    }
    static void stamp(Lot record,UUID id,UUID who,int epoch){
        record.policy.putUUID("p09_id",id);
        record.policy.putUUID("p09_owner",who);
        record.policy.putInt("p09_revision",epoch);
    }
    static CompoundTag data(ItemStack s){return s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).getUnsafe();}
    static boolean sample(ItemStack s){
        if(!Campaign.DEMO||!s.is(Items.IRON_SWORD)||s.getCount()!=1)return false;
        var t=data(s);
        if(!t.getAllKeys().equals(Set.of(KEY,"frost_legendary","owner","epoch"))||
            !t.hasUUID(KEY)||!t.hasUUID("owner")||!t.getBoolean("frost_legendary")||t.getInt("epoch")<=0)return false;
        for(var e:s.getComponentsPatch().entrySet()){
            var k=e.getKey();
            if(e.getValue().isEmpty()||k!=DataComponents.CUSTOM_DATA&&k!=DataComponents.CUSTOM_NAME&&k!=DataComponents.DAMAGE)return false;
        }
        return true;
    }
    static ItemStack key(){
        var s=new ItemStack(Items.ECHO_SHARD);
        CustomData.update(DataComponents.CUSTOM_DATA,s,d->d.putBoolean("frost_mock_matrix",true));
        s.set(DataComponents.CUSTOM_NAME,Component.literal("Пробная матрица привязки"));
        return s;
    }
    boolean valid(ItemStack s,UUID owner){
        if(!sample(s))return false;
        var t=data(s);
        var seal=current.get(t.getUUID(KEY));
        return seal!=null&&owner.equals(t.getUUID("owner"))&&owner.equals(seal.owner)&&seal.revision==t.getInt("epoch");
    }
    private static boolean same(ItemStack s,UUID id){return sample(s)&&data(s).getUUID(KEY).equals(id);}
    private boolean unique(Lot source,ItemStack s){
        if(!valid(s,source.owner))return false;
        UUID id=data(s).getUUID(KEY);
        int n=0;
        for(var l:store.all())for(int k:Remainder.positions(l))if(same(l.stock(k),id))n++;
        var actors=new HashSet<>(store.server.getPlayerList().getPlayers());
        for(var key:List.of("holder","applicant")){
            var q=Dispatch.uid(source,key);
            if(q!=null)actors.add(store.server.getPlayerList().getPlayer(q));
        }
        actors.add(store.server.getPlayerList().getPlayer(source.owner));
        for(var p:actors)if(p!=null)for(int i=0;i<41;i++)
            if(same(p.getInventory().getItem(i),id))n++;
        return n==1;
    }
    boolean canWield(ServerPlayer user,ItemStack s){
        if(!Campaign.DEMO||!data(s).hasUUID(KEY))return true;
        if(!valid(s,user.getUUID()))return false;
        var id=data(s).getUUID(KEY);
        int found=0;
        var online=new HashSet<>(store.server.getPlayerList().getPlayers());
        online.add(user);
        for(var p:online)for(int i=0;i<41;i++)
            if(same(p.getInventory().getItem(i),id))found++;
        for(var l:store.all())for(int k:Remainder.positions(l))if(same(l.stock(k),id))return false;
        return found==1;
    }
    private long remaining(Lot l){return Math.max(0,l.policy.getLong("contest_until")-clock.personal(l.owner));}
    private long retention(Lot l){return Math.max(0,l.policy.getLong("retention_until")-clock.now());}
    Card card(ServerPlayer p,Lot l){
        boolean own=p.getUUID().equals(l.owner);
        long left=remaining(l);
        String label=own?"Оспорить заявку":"Заявка на привязку";
        return new Card(l.id,l.revision,Kind.CONTEST,label,0,0,left,false,true,own?
            (left>0?Set.of(Action.INTERRUPT):Set.of()):(left==0?Set.of(Action.FINISH):Set.of()));
    }
    List<Line> lines(Lot l){
        return List.of(new Line(0,"minecraft:iron_sword","Образец P09","Под печатью",1,0,1,0,
            "На вмешательство у владельца "+Shipping.format(remaining(l))+" его времени. Без завершения вернётся ему через "+
                Shipping.format(retention(l))+" кампании.","Мачта за воротами",null,true,true,true));
    }
    boolean advance(Lot l){
        if(retention(l)>0)return true;
        var next=store.edit(l);Dispatch.release(next,clock.now(),"bind_expired",true);
        clock.save();store.commit(null,null,next);
        desk.signal(l.owner,l.id,Event.EXPIRED);
        desk.road.note(Dispatch.uid(l,"applicant"),"Срок привязки вышел. Образец возвращён прежнему хозяину.");
        return false;
    }
    Preview preview(ServerPlayer p,Lot l,Order o){
        if(!Campaign.DEMO||o.contribution()!=0)return Preview.fail(State.DENIED,"Для легендарных вещей нужен модуль P09.");
        if(o.action()==Action.APPLY){
            if(!Dispatch.sameCourier(l,p.getUUID())||Dispatch.spent(l)!=0||o.items().size()!=1)return Preview.fail(
                State.DENIED,"Заявка заменяет всю долю. Нельзя совместить её с расходниками или оплатой.");
            int key=o.items().keySet().iterator().next();
            int k=TicketRows.slot(l,key);
            var q=Dispatch.terms(l).rows().get(k);
            if(q==null||!q.special()||o.items().get(key)!=1||!unique(l,l.stock(k)))return Preview.fail(State.DENIED,
                "Нужен один подлинный образец в действующей привязке.");
            if(!new Packing(p).consume(key()))return Preview.fail(State.DENIED,"Нужна пробная матрица привязки. Осколок без метки не подходит.");
            Map<Integer,Integer> keep=new LinkedHashMap<>();
            Dispatch.terms(l).rows().forEach((slot,price)->{if(slot!=k)keep.put(TicketRows.id(l,slot),l.stock(slot).getCount());});
            return new Preview(State.READY,"Одна матрица сгорит при подаче. У владельца будет "+
                Shipping.format(desk.road.rules.contest())+" на срыв у мачты.",Dispatch.budget(l),0,0,0,0,Map.of(),Map.of(),keep,true);
        }
        if(!o.items().isEmpty()||Dispatch.phase(l)!=Dispatch.BIND||!Sites.accessible(p,desk.road.site.challenge()))
            return Preview.fail(State.DENIED,"Нужна мачта перехвата за воротами. Подойди ближе.");
        if(o.action()==Action.INTERRUPT&&(!p.getUUID().equals(l.owner)||remaining(l)==0)||
            o.action()==Action.FINISH&&(!p.getUUID().equals(Dispatch.uid(l,"applicant"))||remaining(l)!=0))
            return Preview.fail(State.DENIED,"Время заявления изменилось.");
        return new Preview(State.READY,"После подтверждения забери предмет на приёмке.",0,0,0,0,0,Map.of(0,1),Map.of(),Map.of(),true);
    }
    Result confirm(ServerPlayer p,Lot l,Order o){
        var v=preview(p,l,o);
        if(v.state()!=State.READY)return Result.fail(v.state(),v.note(),o.operation());
        UUID who=p.getUUID();
        var ticket=new Ticket(o.operation(),who,o.action(),0,0,0,desk.road.site.key());
        Lot next=store.edit(l);
        if(o.action()==Action.APPLY){
            var packing=new Packing(p);
            if(!packing.consume(key()))return Result.fail(State.DENIED,"Нет матрицы.",o.operation());
            int slot=TicketRows.slot(l,o.items().keySet().iterator().next());
            var selected=Map.of(slot,1);
            var held=Remainder.award(store,l,l.owner,l.ownerName(),selected);
            Dispatch.setShelf(held,Dispatch.BIND);
            held.policy.putUUID("applicant",who);
            held.policy.putLong("retention_until",clock.now()+desk.road.rules.retention());
            held.policy.putLong("contest_until",clock.personal(l.owner)+desk.road.rules.contest());
            Dispatch.event(held,clock.now(),"bind_opened",who);
            var terms=Remainder.debit(next,selected);
            Dispatch.receipt(next,clock.now(),o.operation(),v.spent(),selected);
            if(!Dispatch.raid(l))Remainder.price(next,terms,clock.personal(next.owner),desk.road.rules.buyback());
            var unsought=Remainder.freeSamples(store,next,clock.now());
            var order=new Invoice(ticket,p.getGameProfile().getName(),v.spent(),selected,Map.of(),false).withOrder(o,v);
            var result=order.record(next,State.OK,"Матрица использована. Следи за заявкой. Завершение у мачты за воротами.",held.id);
            clock.save();
            if(unsought==null)store.commit(p,packing,next,held);
            else store.commit(p,packing,next,held,unsought);
            desk.road.refreshLoads();desk.signal(l.owner,held.id,Event.CHALLENGE);
            var target=store.server.getPlayerList().getPlayer(l.owner);
            if(target!=null){
                desk.road.game.follow(target,held.id);
                desk.road.note(l.owner,"Заявка на твой образец. Подойди к медной мачте за воротами. На срыв "+
                    Shipping.format(remaining(held))+" твоего времени.");
            }
            desk.road.game.follow(p,held.id);
            return result;
        }
        var receipt=new Invoice(ticket,"",0,Map.of(),Map.of(),false).withOrder(o,v);
        if(o.action()==Action.INTERRUPT){
            Dispatch.release(next,clock.now(),"interrupted",true);
            var result=receipt.record(next,State.OK,"Привязка прервана. Забери предмет бесплатно на приёмке.",l.id);
            clock.save();store.commit(null,null,next);
            desk.signal(l.owner,l.id,Event.INTERRUPTED);
            desk.road.note(Dispatch.uid(l,"applicant"),"Заявка оспорена. Образец вернулся прежнему хозяину.");
            return result;
        }
        int index=Remainder.positions(next).getFirst();
        var weapon=next.item(index);
        if(!unique(l,weapon))return Result.fail(State.DENIED,"Не подтверждена уникальность образца.",o.operation());
        var id=data(weapon).getUUID(KEY);
        int epoch=data(weapon).getInt("epoch")+1;
        var paid=l.split(store,who,p.getGameProfile().getName(),"Подтверждённая привязка");
        CustomData.update(DataComponents.CUSTOM_DATA,weapon,t->{t.putUUID("owner",who);t.putInt("epoch",epoch);});
        paid.append(weapon,Outfit.Place.loose());next.remove(index,1);
        stamp(paid,id,who,epoch);
        Dispatch.setShelf(paid,Dispatch.PAID);Dispatch.setShelf(next,Dispatch.RETURN);
        Dispatch.event(next,clock.now(),"bound",who);
        var result=receipt.record(next,State.HELD,"Привязка изменена. Забери предмет на приёмке.",paid.id);
        clock.save();store.commit(null,null,next,paid);
        desk.signal(who,l.id,Event.BOUND);
        return result;
    }
}
