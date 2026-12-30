package frostdeath;

import java.util.*;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import static frostdeath.Contraband.*;

/** Private views of a receipt. A page is revision-bound and consumed by Service exactly once. */
final class ParcelPage {
    private final Shipping road;
    private final Service game;
    ParcelPage(Shipping road){this.road=road;game=road.game;}
    static boolean accepts(int mode){return mode==Wire.FOLD||mode==Wire.UNSEAL||mode==Wire.BAG||mode==Wire.FOUND||mode==Wire.DEED;}
    static int ticks(long t){return (int)Math.clamp(t,0,Integer.MAX_VALUE);}
    void choose(ServerPlayer p,Lot l,String warning){
        if(warning.isBlank()&&!Satchel.liveCash(road,p.getUUID()))warning="Касса не отвечает. Вещи остаются у огня.";
        var terms=Dispatch.terms(l);
        var immediate=Satchel.offer(l,terms);
        var rows=new ArrayList<Wire.Line>();
        var families=new LinkedHashMap<Assay,Integer>();
        int privateCount=0,now=0,later=0;
        for(int k=0;k<l.size();k++)if(!l.item(k).isEmpty()&&!terms.rows().containsKey(k))privateCount++;
        for(var e:terms.rows().entrySet()){
            int k=e.getKey();var q=e.getValue();var stack=l.stock(k);
            int quick=immediate.pocket().getOrDefault(k,0);
            if(q.money()){
                now+=quick;later+=immediate.delivery().getOrDefault(k,0);
                continue;
            }
            boolean one=Satchel.single(l,terms,k,q);
            boolean closed=!one&&q.cost()>terms.cap();
            boolean bag=Pockets.backpack(stack);
            int flags=(bag?Wire.PACK:0)|(Pockets.inside(k)?Wire.INSIDE:0)|(one?Wire.ONLY_ONE:0)|
                (closed?Wire.CLOSED_ROW:0)|(stack.isEnchanted()?Wire.ENCHANTED:0);
            String from=Pockets.inside(k)?"Из рюкзака":bag?"Пустой рюкзак":"У огня";
            String detail=one?"Занимает весь мешок. Припасы остаются в кармане.":
                closed?"В эту долю не помещается. Останется хозяину.":
                q.volume()?"Книга откроется после выдачи в гараже. Личные отметки из других книг останутся у владельца.":
                bag?"Внутренние карманы выбирай отдельно. Чужие вещи внутрь не попадут.":
                Pockets.inside(k)?"Вынешь отдельно. Остальное останется в рюкзаке.":
                quick>0?"В кармане можно оставить до "+quick+" шт. Остальное расходует место в мешке.":
                "В гараже получишь именно выбранное количество.";
            if(stack.isDamageableItem())detail+=" Прочность "+(stack.getMaxDamage()-stack.getDamageValue())+" из "+stack.getMaxDamage()+".";
            if(stack.isEnchanted())detail+=" Зачаровано.";
            rows.add(new Wire.Line(k,q.displayIcon(),q.name(),from,detail,stack.getCount(),q.cost(),q.portion(),q.tone())
                 .layout(-1,flags,from,"",families.computeIfAbsent(q,key->families.size())).withValue(quick));
        }
        rows.sort(Comparator.comparingInt(r->r.has(Wire.CLOSED_ROW)?3:r.variable()>0?1:0));
        if(privateCount>0)rows.add(new Wire.Line(-1,"minecraft:tripwire_hook","Личное","Только хозяину",
            "Листы, ключи и личные записи в трофеи не входят.",1,0,1,0)
            .layout(-1,Wire.RESTRICTED|Wire.CLOSED_ROW,"Только хозяину","",-1));
        if(rows.size()>Wire.MAX){game.close(p,"Слишком много вещей. Всё осталось у огня.");return;}
        var menu=game.issue(p,Wire.FOLD,l,List.of());
        long clock=road.clock.now();
        Wire.send(p,new Wire.Page(menu.nonce(),Wire.FOLD,"Добыча у огня",warning,"Забрать мешок",terms.cap(),
            rows,ticks(Dispatch.left(l,clock)),Shipping.format(l.policy.getInt("haul30")),road.nextLoad(p),0,ticks(Dispatch.priority(l)-clock),
            now,later).message(warning.isBlank()?Wire.Page.INFO:Wire.Page.ATTENTION));
    }

    /** Access to descriptions never grants the right to move the underlying item. */
    static List<Wire.Line> contents(Lot l,Map<Integer,Integer> handles,int flags,String label){
        var rows=new ArrayList<Wire.Line>();
        var t=Dispatch.terms(l);
        for(var e:t.rows().entrySet()){
            int k=e.getKey(),id=TicketRows.id(l,k);int n=handles.getOrDefault(id,0);
            if(n<=0)continue;
            var q=e.getValue();
            int mask=flags|(q.money()?Wire.COIN:0)|(l.stock(k).isEnchanted()?Wire.ENCHANTED:0);
            rows.add(new Wire.Line(id,q.displayIcon(),q.name(),label,label,n,0,1,q.tone())
                 .layout(-1,mask,label,label,id));
        }
        return rows;
    }
    void bag(ServerPlayer p,Lot l,String note){
        boolean held=Dispatch.sameCourier(l,p.getUUID()),mine=l.owner.equals(p.getUUID());
        int mode=held?Wire.BAG:Wire.FOUND;
        if(!held&&!Sites.accessible(p,l.place)){game.close(p,"Подойди к мешку.");return;}
        var rows=contents(l,Satchel.cargo(l),Wire.INCLUDED,mine?"Вернётся тебе":"В гараже");
        if(mine)rows.addAll(contents(l,Satchel.pledge(l),Wire.REST,"Залог вернётся"));
        var menu=game.issue(p,mode,l,List.of());
        String hint=mine?"Забери мешок первым. Вещи и залог вернутся бесплатно.":
            held?RoadNotes.stamp(l)+" · Доставь в гараж. При гибели мешок выпадет.":
            "В гараже получишь всё указанное. При гибели уронишь мешок.";
        if(!held&&!mine){
            String load=road.nextLoad(p);
            if(!load.isEmpty())hint=load+". "+hint;
        }
        Wire.send(p,new Wire.Page(menu.nonce(),mode,held?"За спиной":mine?"Твой мешок":"Мешок на земле",
            note.isBlank()?hint:note,held?"Спрятать":mine?"Вернуть своё":"Забрать мешок",0,rows,ticks(Dispatch.left(l,road.clock.now())))
            .message(note.isBlank()?Wire.Page.INFO:Wire.Page.ATTENTION));
    }
    void show(ServerPlayer p,Lot l,String warning){
        var view=road.desk.open(p,l.id);
        if(view.state()!=State.READY){game.close(p,view.note());return;}
        var rows=contents(l,Satchel.manifest(l),Wire.INCLUDED,"К выдаче");
        var menu=game.issue(p,Wire.UNSEAL,l,List.of());
        var parcel=Remainder.award(road.store,l,p.getUUID(),p.getGameProfile().getName(),heldBySlot(l));
        var plan=new ReturnPlan(p,parcel,false,-1,0);
        String msg=plan.pending==0?"Заберёшь всё сразу.":"Остаток подождёт на стойке. "+plan.available(parcel)+".";
        if(!Satchel.liveCash(road,p.getUUID()))warning="Касса не отвечает. Мешок остаётся у тебя.";
        Wire.send(p,new Wire.Page(menu.nonce(),Wire.UNSEAL,Dispatch.raid(l)?"Добыча из сейфа":"Доминик · Выдача",warning.isBlank()?msg:warning,"Забрать",0,rows,
           ticks(Dispatch.left(l,road.clock.now()))).message(warning.isBlank()?Wire.Page.INFO:Wire.Page.ATTENTION));
    }
    private Map<Integer,Integer> heldBySlot(Lot l){
        var bySlot=new LinkedHashMap<Integer,Integer>();
        Satchel.manifest(l).forEach((id,n)->bySlot.put(TicketRows.slot(l,id),n));
        return bySlot;
    }
    private void collect(ServerPlayer p,Lot l){
        var order=new Order(l.id,l.revision,Action.TAKE,Map.of());
        var preview=road.desk.preview(p,order);
        if(preview.state()!=State.READY){show(p,l,preview.note());return;}
        var result=road.desk.confirm(p,order);
        if(!result.committed()){game.close(p,result.note());return;}
        var row=Invoice.find(road.store.history(l.id),order.operation());
        var kept=Dispatch.quantities(row.getCompound("request").getList("held30",Tag.TAG_COMPOUND));
        var now=new LinkedHashMap<Integer,Integer>();
        heldBySlot(l).forEach((slot,n)->{
            int id=TicketRows.id(l,slot);int issued=n-kept.getOrDefault(slot,0);
            if(issued>0)now.put(id,issued);
        });
        var rows=contents(l,now,0,"Получено");
        var shelf=new LinkedHashMap<Integer,Integer>();
        kept.forEach((slot,n)->shelf.put(TicketRows.id(l,slot),n));
        rows.addAll(contents(l,shelf,Wire.PARKED,"Осталось на стойке"));
        Contact.STAMP.only(p,.69f);
        game.receipt(p,new Wire.Page(Wire.NONE,Wire.OPENED,kept.isEmpty()?"Мешок выдан":"Выдача на стойке",
            kept.isEmpty()?"Всё в инвентаре.":"Освободи место и вернись за остатком к Доминику.","Готово",0,rows));
    }

    private Lot route(Lot l){
        if(l==null)return null;
        Lot root=game.ledger.history(l.root());
        return root!=null&&root.owner.equals(l.owner)&&Satchel.current(root)&&root.policy.contains("cargo30")?root:null;
    }
    boolean owner(ServerPlayer p,Lot l,String status){
        Lot root=route(l);
        if(root==null||!p.getUUID().equals(root.owner))return false;
        Lot free=l!=root&&Dispatch.phase(l)==Dispatch.PERSONAL?l:game.ledger.all().stream()
            .filter(x->x!=root&&x.root().equals(root.id)&&x.owner.equals(root.owner)&&Dispatch.phase(x)==Dispatch.PERSONAL)
            .findFirst().orElse(null);
        boolean nearby=free!=null&&Sites.accessible(p,free.place);
        var rows=new ArrayList<Wire.Line>();
        if(free!=null)for(int i=0;i<free.size();i++){
            var stack=free.item(i);if(stack.isEmpty())continue;
            var q=Assay.assess(stack,game.rates);
            rows.add(new Wire.Line(i,q.trade()?q.displayIcon():Service.icon(stack),q.name(),"Вернуть",
                nearby?"У огня. Бесплатно.":"Подойди к своему огню.",stack.getCount(),0,1,1));
        }
        for(var e:root.policy.getList("removed28",Tag.TAG_COMPOUND)){
            var line=(net.minecraft.nbt.CompoundTag)e;
            String name=line.getString("what").equals("quick")?"Взяли у огня":"Выдано в гараже";
            rows.add(new Wire.Line(rows.size(),line.getString("icon"),line.getString("name"),name,name,
                line.getInt("count"),0,1,0).layout(-1,Wire.SOLD,"",name,rows.size()));
        }
        if(Satchel.fixed(root)){
            rows.addAll(contents(root,Satchel.cargo(root),Wire.SOLD,"В мешке. Можно вернуть перехватом."));
            rows.addAll(contents(root,Satchel.pledge(root),Wire.REST,"При возврате мешка получишь бесплатно."));
        }else if(Dispatch.sale(root)){
            var t=Dispatch.terms(root);
            for(int k:t.rows().keySet()){
                var q=t.rows().get(k);
                String label=Dispatch.phase(root)==Dispatch.BUYBACK?"Выкуп или работа у Доминика":"На открытой полке";
                rows.add(new Wire.Line(rows.size(),q.displayIcon(),q.name(),label,label,root.stock(k).getCount(),0,1,1)
                    .layout(-1,Wire.REST,"",label,rows.size()));
            }
        }
        if(rows.size()>Wire.MAX)return false;
        var menu=game.issue(p,Wire.DEED,nearby?free:l,List.of());
        String hint=nearby?
            Satchel.fixed(root)?"Забери своё здесь. Остальное можно перехватить до сдачи.":
            Dispatch.sale(root)?"Забери свободные вещи. За залогом обратись к Доминику.":
            "Всё в первой колонке можно забрать здесь. Унесённое уже выдано.":
            free!=null?"Вернись к огню за свободными вещами.":
            Satchel.fixed(root)?"Груз ещё можно перехватить. Верни его до сдачи.":"У огня ничего не осталось.";
        Wire.send(p,new Wire.Page(menu.nonce(),Wire.DEED,"Мои вещи",status.isBlank()?hint:status,nearby?"Вернуть всё":"Готово",0,
            rows,Satchel.fixed(root)?ticks(Dispatch.left(root,road.clock.now())):0,"","",nearby?1:0,0));
        return true;
    }
    void handle(ServerPlayer p,Lot l,int mode,Wire.Intent r){
        if(mode==Wire.FOLD){
            if(r.verb()==Wire.DECLINE){
                if(Satchel.choosing(l)&&r.basket().isEmpty()&&r.row()==0&&r.amount()==1&&
                    Dispatch.holder(l,p.getUUID())&&road.clock.now()<Dispatch.priority(l)&&
                    road.valid(p,l)&&!Dispatch.pending(l)&&Sites.accessible(p,l.place)){
                    road.release(l,"waived");
                    game.close(p,"Огонь оставлен хозяину. Ты ничего не взял.");
                }else game.close(p,"Право уже изменилось.");
                return;
            }
            if(!Satchel.choosing(l)||r.verb()!=Wire.SEND||r.row()!=0||r.amount()!=1){game.close(p,"");return;}
            var issue=Satchel.pack(road,p,l,r.basket());
            if(!issue.isBlank()){
                if(game.ledger.get(l.id)==l&&Sites.accessible(p,l.place)&&Dispatch.allowed(l,p.getUUID(),road.clock.now()))choose(p,l,issue);
                else game.close(p,issue);
                return;
            }
            var packed=game.ledger.get(l.id);
            boolean carried=packed!=null&&Dispatch.sameCourier(packed,p.getUUID());
            boolean rest=game.ledger.at(l.place,l.owner)!=null;
            game.close(p,carried?rest?"Мешок за спиной. У огня остались вещи хозяина.":"Мешок за спиной. Иди к гаражу.":
                rest?"Припасы в кармане. Остаток доступен хозяину.":"Припасы в кармане. Огонь погас.");
            return;
        }
        if(!r.basket().isEmpty()){game.close(p,"Открой груз заново.");return;}
        if(mode==Wire.DEED){
            if(!p.getUUID().equals(l.owner)||!Dispatch.personal(l)||!Sites.accessible(p,l.place)){game.close(p,"");return;}
            if(r.verb()==Wire.OPEN){game.openList(p,l,"");return;}
            if(r.verb()==Wire.ALL){
                var ticket=game.issue(p,Wire.OWN,l,List.of());
                game.request(p,new Wire.Intent(ticket.nonce(),Wire.ALL,0,0));return;
            }
            game.close(p,"");return;
        }
        if(mode==Wire.UNSEAL){
            if(!Satchel.direct(l)||!r.basket().isEmpty()||r.row()!=0||r.amount()!=0){
                game.close(p,"Открой выдачу заново.");return;
            }
            if(r.verb()==Wire.BACK){road.menus.counter(p,"Другие партии");return;}
            if(r.verb()==Wire.ACCEPT&&Dispatch.sameCourier(l,p.getUUID())&&road.here(p)){collect(p,l);return;}
        }
        if(!Satchel.fixed(l)){game.close(p,"Эта выдача уже закрыта.");return;}
        if(mode==Wire.BAG&&Dispatch.sameCourier(l,p.getUUID())&&(r.verb()==Wire.DROP||r.verb()==Wire.GIVE)||
           mode==Wire.FOUND&&Dispatch.ground(l)&&r.verb()==Wire.SEND){
            road.menus.respond(p,l,r);return;
        }
        game.close(p,"");
    }
}
