package frostdeath;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import static frostdeath.Contraband.*;

/** Immutable appraisal of this particular presentation. No client-supplied prices or item data. */
final class TradeBook {
    final Lot lot;
    final Terms terms;
    final boolean buyer,vault;
    final Map<Integer,Line> shown=new LinkedHashMap<>();
    final Map<Integer,Integer> handles=new LinkedHashMap<>();
    final int left;
    final Partner partner;
    TradeBook(Lot l,Partner provider){
        lot=l;partner=provider;
        terms=Dispatch.terms(l);
        vault=Dispatch.raid(l);
        buyer=Dispatch.sale(l);
        left=buyer?0:Dispatch.budget(l);
        var family=new LinkedHashMap<Assay,Integer>();
        var units=new HashMap<Assay,Price>();
        for(var e:terms.rows().entrySet()){
            int k=e.getKey();var q=e.getValue();var s=l.stock(k);
            boolean forced=Surrender.auto(l,q)&&!buyer;
            boolean looseCoin=!buyer&&q.money()&&!vault;
            if(Satchel.fixed(l)){
                int handle=TicketRows.id(l,k);
                int count=Satchel.cargo(l).getOrDefault(handle,0);
                if(count>0){
                    int number=family.computeIfAbsent(q,key->family.size());
                    shown.put(handle,new Line(handle,q.displayIcon(),q.name(),q.grade(),count,0,1,number,
                        "Получишь вместе со всем мешком.","К выдаче",null,false,true,false));
                }
                handles.put(handle,k);
                continue;
            }
            if(Dispatch.phase(l)==Dispatch.PUBLIC&&q.free())throw new IllegalStateException("Protected public item");
            boolean special=q.special();
            boolean lock=special?Dispatch.spent(l)>0:forced||looseCoin||!buyer&&!vault&&(q.cost()>left||lot.policy.getBoolean("magazine"));
            String name=q.name();
            int number=family.computeIfAbsent(q,key->family.size());
            boolean inner=Pockets.inside(k);
            boolean shell=Pockets.backpack(s);
            String from=inner?(Pockets.tool(k)?"В рюкзаке · инструмент":"В рюкзаке"):shell?
                buyer&&Dispatch.phase(l)==Dispatch.BUYBACK?"Рюкзак · вернётся с выбранным":"Рюкзак без вещей":vault?"Зафиксировано в сейфе":buyer?"На приёмке":"Запечатанный груз";
            if(special)from="Только перепривязка";
            String detail=q.free()?q.why():q.notes();
            if(special)detail=lock?"Припасы уже взяты. Право на заявку закрыто.":"Вместо всей доли. Потребуется подтверждение и защита заявки.";
            else if(forced){from="С пломбой";detail=q.money()?"Эти монеты получишь при сдаче. Они уже в мешке и не занимают место в нём.":"Семь патронов из магазина вместо всей предметной доли."; }
            else if(looseCoin)detail="Россыпь можно взять только у огня. Оставшиеся монеты вернутся владельцу бесплатно.";
            else if(lock)detail="В оставшуюся долю не помещается. "+detail;
            else if(vault)detail="Уже изъято из сейфа. Забери на стойке. "+detail;
            int id=TicketRows.id(l,k);
            Price price=special||q.free()||looseCoin||forced||vault?null:units.computeIfAbsent(q,a->price(provider,s,a));
            if(buyer&&!q.free()&&price==null){lock=true;detail="Ставка не подтверждена. Вещь сохранена на стойке.";}
            if(forced)name=q.money()?"Монеты за доставку":"Патроны из магазина";
            if(shown.put(id,new Line(id,q.displayIcon(),name,q.grade(),s.getCount(),q.free()||looseCoin||forced?0:q.cost(),
                    q.portion(),number,detail,from,price,special,lock,!forced&&(q.free()||special||looseCoin||!buyer&&!vault&&q.cost()>terms.cap())))!=null)
                throw new IllegalStateException("Duplicate selection");
            handles.put(id,k);
        }
    }
    static Product product(ItemStack s,Assay q){
        int wear=s.isDamageableItem()&&s.getMaxDamage()>0?(int)((long)s.getDamageValue()*100/s.getMaxDamage()):0;
        return new Product(q.key(),"",q.grade(),q.cost(),q.portion(),wear,q.supply());
    }
    static Price price(Partner partner,ItemStack s,Assay q){
        if(partner==null||q.volume())return null;
        try{return partner.quote(product(s,q));}
        catch(RuntimeException|LinkageError failure){return null;}
    }
    private Map<Integer,Integer> physical(Map<Integer,Integer> basket){
        Map<Integer,Integer> items=new LinkedHashMap<>();
        for(var e:basket.entrySet()){
            Integer k=handles.get(e.getKey());
            if(k==null||e.getValue()<1||e.getValue()>lot.stock(k).getCount())throw new IllegalArgumentException("Изменилось количество.");
            items.put(k,e.getValue());
        }
        return items;
    }
    Invoice invoice(ServerPlayer player,Order o,Preview v){
        var ticket=new Ticket(o.operation(),player.getUUID(),o.action(),v.charge(),v.reward(),v.work(),partner.site().key());
        return new Invoice(ticket,player.getGameProfile().getName(),v.spent(),physical(v.receive()),physical(v.sold()),
            buyer&&player.getUUID().equals(lot.owner)).withOrder(o,v);
    }
    private int coins(Map<Integer,Integer> basket,boolean sell){
        Map<Integer,Integer> amounts=new LinkedHashMap<>();
        Map<Integer,Line> sample=new HashMap<>();
        for(var e:basket.entrySet()){
            Line row=shown.get(e.getKey());
            if(row.price()==null)continue;
            amounts.merge(row.family(),e.getValue(),Math::addExact);sample.put(row.family(),row);
        }
        int due=0;
        for(var e:amounts.entrySet()){
            Line row=sample.get(e.getKey());
            int unit=Dispatch.phase(lot)==Dispatch.PUBLIC?row.price().publicCost():row.price().redeem();
            // The buyer pays at least the quantity-based fraction. The fence never pays for a missing unit.
            int amount=sell?row.price().payout(row.portion(),e.getValue()):
                Math.toIntExact(((long)unit*e.getValue()+row.portion()-1)/row.portion());
            if(sell&&amount==0)throw new IllegalArgumentException("Часть товара не даёт целой монеты. Оставь её себе в режиме «Вещи + деньги».");
            due=Math.addExact(due,amount);
        }
        return due;
    }
    private record Choice(int reward,Map<Integer,Integer> take){}
    /** Bounded knapsack over ACTUAL remaining units. Same-price fragments share a single rounding.
     * With equal proceeds prefer spending fewer points. Nothing reserved until confirmation. */
    private Map<Integer,Integer> sell(Map<Integer,Integer> keep,int used){
        if(vault){
            Map<Integer,Integer> all=new LinkedHashMap<>();
            shown.forEach((id,row)->{
                int n=row.count()-keep.getOrDefault(id,0);
                if(n>0&&!row.special()&&!row.locked())all.put(id,n);
            });
            return all;
        }
        var groups=new LinkedHashMap<Integer,List<Line>>();
        for(var row:shown.values())if(!row.locked()&&!row.special()&&row.price()!=null&&row.price().sell()>0)
            groups.computeIfAbsent(row.family(),k->new ArrayList<>()).add(row);
        int target=left-used;
        if(target<0||target>256)throw new IllegalArgumentException("Слишком большой лимит для автоматического разбора.");
        var plans=new Choice[target+1];plans[0]=new Choice(0,Map.of());
        for(var lines:groups.values()){
            Line sample=lines.getFirst();
            int n=0,held=0;
            for(var row:lines){int h=keep.getOrDefault(row.id(),0);n+=row.count()-h;held+=h;}
            if(n<=0)continue;
            int portion=sample.portion(),cost=sample.points();
            int rounding=(portion-held%portion)%portion;
            var old=plans.clone();
            for(int step=0;step*cost<=target;step++){
                int max=rounding+step*portion;
                if(max==0)continue;
                int units=Math.min(max,n);
                // Don't take extra units at a rounding plateau.
                int amount=sample.price().payout(portion,units);
                if(amount==0)continue;
                int needed=sample.price().needed(portion,amount);
                int actual=Math.max(0,(needed-rounding+portion-1)/portion)*cost;
                for(int prev=0;prev+actual<=target;prev++){
                    if(old[prev]==null)continue;
                    int at=prev+actual,value=Math.addExact(old[prev].reward,amount);
                    if(plans[at]!=null&&plans[at].reward>=value)continue;
                    var map=new LinkedHashMap<>(old[prev].take);
                    int rest=needed;
                    for(var row:lines){
                        int take=Math.min(row.count()-keep.getOrDefault(row.id(),0),rest);
                        if(take>0)map.put(row.id(),take);
                        rest-=take;if(rest==0)break;
                    }
                    if(rest>0)throw new IllegalStateException("Missing sale stock");
                    plans[at]=new Choice(value,map);
                }
                if(max>=n)break;
            }
        }
        Choice best=plans[0];
        for(var x:plans)if(x!=null&&x.reward>best.reward)best=x;
        return best.take;
    }
    static String toUser(int value){return value+" мон.";}
    Preview preview(ServerPlayer p,Order o,Ledger store){
        try{return evaluate(p,o,store);}
        catch(IllegalArgumentException ex){return Preview.fail(State.INVALID,ex.getMessage());}
        catch(ArithmeticException ex){return Preview.fail(State.INVALID,"Слишком крупная партия. Уменьши выбор.");}
    }
    private Preview evaluate(ServerPlayer p,Order o,Ledger store){
        if(Satchel.fixed(lot)){
            if(o.action()!=Action.TAKE||!o.items().isEmpty()||o.contribution()!=0)
                return Preview.fail(State.INVALID,"Состав уже закреплён у огня.");
            Satchel.check(lot,terms);
            var contents=Satchel.cargo(lot);
            var parcel=Remainder.award(store,lot,p.getUUID(),p.getGameProfile().getName(),physical(contents));
            var space=new ReturnPlan(p,parcel,false,-1,0);
            boolean fits=space.pending==0;
            return new Preview(State.READY,fits?"Всё поместится в инвентарь.":
                "Что не поместится, останется на стойке на твоё имя.",lot.policy.getInt("price30"),
                0,0,0,0,contents,Map.of(),Satchel.pledge(lot),fits);
        }
        var keys=new LinkedHashMap<>(o.items());
        if(o.action()!=Action.WORK&&o.contribution()!=0)throw new IllegalArgumentException("Лишний платёж.");
        boolean sale=o.action()==Action.SELL,mix=o.action()==Action.MIXED;
        if(sale&&!keys.isEmpty()||mix&&keys.isEmpty())throw new IllegalArgumentException("Определи часть вещами.");
        if(vault&&o.action()!=Action.TAKE)throw new IllegalArgumentException("Состав закреплён в сейфе. Здесь только выдача.");
        var automatic=Surrender.automatic(lot);
        if(!buyer&&vault&&o.action()==Action.TAKE){
            if(!keys.isEmpty())throw new IllegalArgumentException("Состав закреплён в сейфе.");
            for(var row:shown.values())if(!row.special())keys.put(row.id(),row.count());
        }
        if(!buyer&&vault&&shown.values().stream().anyMatch(Line::special))throw new IllegalArgumentException("Нужна отдельная заявка.");
        if(!sale&&keys.isEmpty()&&automatic.isEmpty())throw new IllegalArgumentException("Выбери хотя бы одну вещь.");
        var actual=physical(keys);
        for(int k:keys.keySet()){
            var line=shown.get(k);
            if(buyer&&!line.ownerFree()&&line.price()==null)throw new IllegalArgumentException("Касса не подтвердила ставку.");
            if(line.special()||line.locked())throw new IllegalArgumentException("Эта вещь закрыта для обычной сделки.");
        }
        int total=buyer||vault||keys.isEmpty()?0:terms.total(actual,lot::stock);
        if(total<0||total>left)throw new IllegalArgumentException("Столько не поместится. Убери часть из лотка.");
        Map<Integer,Integer> transferred=sale||mix?sell(keys,total):Map.of();
        int reward=coins(transferred,true);
        if((sale||mix)&&(transferred.isEmpty()||reward<=0))throw new IllegalArgumentException(
            "Выбери вещи, которые хочешь продать.");
        if(!buyer&&!vault){
            var debit=new LinkedHashMap<>(actual);
            physical(transferred).forEach((k,n)->debit.merge(k,n,Math::addExact));
            total=debit.isEmpty()?0:terms.total(debit,lot::stock);
            if(total<0||total==0&&automatic.isEmpty()||total>left)throw new IllegalArgumentException("Выбери вещи, которые помещаются в мешок.");
        }
        for(var e:automatic.entrySet()){
            int handle=TicketRows.id(lot,e.getKey());
            if(keys.putIfAbsent(handle,e.getValue())!=null)throw new IllegalArgumentException("Пломба уже учтена.");
            actual.put(e.getKey(),e.getValue());
        }
        if(lot.policy.getBoolean("magazine"))total=left;
        Map<Integer,Integer> owner=new LinkedHashMap<>();
        for(var row:shown.values()){
            int n=row.count()-keys.getOrDefault(row.id(),0)-transferred.getOrDefault(row.id(),0);
            if(n<0||vault&&n!=0)throw new IllegalArgumentException("Проверь количество в партии.");
            if(n>0)owner.put(row.id(),n);
        }
        int amount=buyer?coins(keys,false):0;
        if(buyer&&(amount==0&&keys.keySet().stream().anyMatch(k->!shown.get(k).ownerFree())||
                o.action()==Action.WORK&&amount==0))throw new IllegalArgumentException("Сверь цену выбранного товара.");
        int cash=o.action()==Action.WORK?o.contribution():amount;
        if(cash>amount)throw new IllegalArgumentException("Взнос превышает стоимость.");
        boolean fits=true;
        Packing space=null;
        if(!actual.isEmpty()){
            var parcel=Remainder.award(store,lot,p.getUUID(),p.getGameProfile().getName(),actual);
            var plan=new ReturnPlan(p,parcel,buyer&&lot.owner.equals(p.getUUID()),-1,0);
            fits=plan.pending==0;space=plan.packing;
        }
        // Never start a sale that has nowhere for even a physical payout. A wallet is optional
        // and only the till can decide whether to credit it. No client-supplied capacity.
        if(reward>0&&fits&&partner instanceof Reception){
            if(space==null)space=new Packing(p);
            for(int n=reward;n>0;n-=64){
                int piece=Math.min(n,64);
                if(space.insert(Assay.coinShape().copyWithCount(piece),piece,-1)!=piece){
                    return Preview.fail(State.NO_SPACE,"Освободи место под выплату и вещи. Груз остался у тебя.");
                }
            }
        }
        String note=buyer?(amount>cash?"Внесёшь "+Wire.coins(cash)+". За работу зачтут ещё "+Wire.coins(amount-cash)+".":"Проверь, какие вещи забираешь."):
            transferred.isEmpty()?(vault?"Забираешь всё изъятое. Лимит уже учтён.":"Проверь, что получишь и что останется владельцу."):keys.isEmpty()?
                "Отмеченные вещи перейдут скупщику. Ты получишь только выплату.":
                "Зелёные строки получишь ты. Золотые выкупит скупщик.";
        if(!automatic.isEmpty())note=lot.policy.getBoolean("magazine")?"За предметную долю получишь семь патронов.":
            "В выдачу уже включены монеты за доставку · "+Surrender.sealed(lot)+".";
        // Sealed raid cargo has already been paid for at the safe. Only its
        // carrier can leave the uncollected part on a named receipt.
        boolean hold=!fits&&vault&&!buyer&&o.action()==Action.TAKE&&Satchel.direct(lot);
        return new Preview(fits||hold?State.READY:State.NO_SPACE,fits?note:hold?
            "Что не поместится, останется на стойке на твоё имя.":"Освободи место в инвентаре. Ничего не списано.",total,
            Math.max(0,left-total),cash,reward,amount-cash,keys,transferred,owner,fits);
    }
}
