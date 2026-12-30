package frostdeath;

import java.io.IOException;
import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

final class Service {
    final MinecraftServer server;
    final Ledger ledger;
    final Rates rates;
    final Shipping shipping;
    final Sites sites;
    final Capture capture;
    private static final Wire.Bearing CLEAR=new Wire.Bearing(0,"",0);
    private final Map<UUID,UUID> target=new HashMap<>();
    private final Map<UUID,Wire.Bearing> last=new HashMap<>();
    private final Set<UUID> quiet=new HashSet<>();
    private final Map<UUID,Long> requests=new HashMap<>();
    private final Map<UUID,Session> sessions=new HashMap<>();
    record Session(UUID nonce,int mode,UUID lot,int revision,int expires,List<UUID> choices,BiConsumer<Integer,Integer> purchase){}
    Service(MinecraftServer server) throws IOException {
        this.server=server;
        rates=Rates.load();
        ledger=new Ledger(server);
        sites=new Sites(ledger);
        capture=new Capture(this);
        shipping=new Shipping(this);
    }
    void relocate(){
        last.clear();
        for(var p:server.getPlayerList().getPlayers()){
            var menu=session(p);
            if(menu!=null&&(menu.mode()==Wire.DESK||menu.mode()==Wire.REPORTS||menu.mode()==Wire.STUB||menu.mode()==Wire.PRICE||menu.mode()==Wire.VERIFY||
                menu.mode()==Wire.JOB||menu.mode()==Wire.STOP_JOB||menu.mode()==Wire.REDEEM||menu.mode()==Wire.PUBLIC||menu.mode()==Wire.FIXED||
                menu.mode()==Wire.OWN&&ledger.get(menu.lot())!=null&&Dispatch.counter(ledger.get(menu.lot())))){
                shipping.menus.leave(p);close(p,"Гараж переехал. Открой партию на новой стойке.");
            }
        }
    }
    void intake(ServerPlayer p,Lot lot,Incident cause){
        forgetMenu(p);
        shipping.intake(p,lot,cause);
    }
    boolean tracking(ServerPlayer p,UUID id){
        return !quiet.contains(p.getUUID())&&id.equals(target.get(p.getUUID()));
    }
    void follow(ServerPlayer p,UUID id){
        target.put(p.getUUID(),id);
        quiet.remove(p.getUUID());last.remove(p.getUUID());
    }
    void respawn(ServerPlayer p){
        shipping.clock.clearAssailant(p.getUUID());
        capture.respawn(p);forgetMenu(p);
        last.remove(p.getUUID());
        if(!Campaign.eligible(p))return;
        Exposure.respawn(p,rates.route);
        var traces=visible(p);
        if(!traces.isEmpty()){
            var latest=traces.stream().filter(l->l.id.equals(target.get(p.getUUID()))).findFirst().orElse(traces.getFirst());
            if(Dispatch.active(latest)||Dispatch.counter(latest))return; // Personal post gives the live deadline on respawn.
            var message="Твои вещи ждут у огня. ";
            p.sendSystemMessage(Component.literal(message).append(Component.keybind(Wire.KEY)).append(" — выбрать след."));
        }
    }
    Session session(ServerPlayer p){return sessions.get(p.getUUID());}
    void dismiss(ServerPlayer p){sessions.remove(p.getUUID());}
    private void forgetMenu(ServerPlayer p){sessions.remove(p.getUUID());requests.remove(p.getUUID());}
    void logout(ServerPlayer p){
        shipping.workshop.leave(p.getUUID());
        shipping.desk.leave(p);ledger.post.leave(p);
        forgetMenu(p);capture.respawn(p);sites.leave(p);shipping.leave(p);last.remove(p.getUUID());
        target.remove(p.getUUID());quiet.remove(p.getUUID());
    }
    void tick(){
        shipping.tick();
        int tick=server.getTickCount();
        if(tick%8!=0)return;
        for(var p:server.getPlayerList().getPlayers()) {
            if(Campaign.present(p))Exposure.inside(p);
            sites.remember(p);
            ledger.post.deliver(p);
            if(tick%40==0&&ready(p))for(var l:visible(p))if(locate(p,l))sites.restore(p,l);
            Wire.Bearing state=guide(p);
            var prior=last.put(p.getUUID(),state);
            if(!state.equals(prior))Wire.send(p,state);
        }
        if(tick%80==0)sessions.values().removeIf(t->t.expires<tick);
    }
    private boolean ready(ServerPlayer p){
        return ledger.ready()&&Campaign.present(p);
    }
    private List<Lot> visible(ServerPlayer p){
        var who=p.getUUID();
        return ledger.all().stream().filter(l->Dispatch.knows(l,who))
            .sorted(Comparator.comparingInt((Lot l)->Dispatch.sameCourier(l,who)?0:Dispatch.holder(l,who)?1:2)
                .thenComparing(Comparator.comparingInt((Lot l)->l.number).reversed())).toList();
    }
    private static String range(ServerPlayer p,BlockPos at){
        Vec3 v=Vec3.atCenterOf(at).subtract(p.position());
        double d=v.horizontalDistance();
        String gap=d>512?"очень далеко":d>160?"далеко":d>64?"впереди":d>24?"неподалёку":d>7?"близко":"рядом";
        return gap+(v.y>4?" · выше":v.y< -4?" · ниже":"");
    }
    private static int direction(ServerPlayer p,BlockPos at){
        var d=Vec3.atCenterOf(at).subtract(p.position());
        return (int)Math.round(Math.toDegrees(Math.atan2(-d.x,d.z))/10)*10;
    }
    Wire.Bearing guide(ServerPlayer p){
        if(!ready(p))return CLEAR;
        if(shipping.invited(p))return new Wire.Bearing(0,"Предлагают груз · ответить",3);
        var bags=shipping.bags(p.getUUID());
        var bag=bags.isEmpty()?null:bags.getFirst();
        var base=trail(p,bag);
        if(bag==null)return base;
        var at=shipping.garage.desk();
        boolean near=shipping.here(p);
        long hot=shipping.garage.remaining(p);
        int n=bags.size();
        String where=hot>0?"До входа "+Shipping.format(hot):near?"Приёмка · нажми ПКМ":
            Sites.near(p,at)?"Обойди стойку":"К приёмке · "+range(p,at);
        if(n>1)where+=(n==2?" · −"+rates.route.secondSlow()+" %":" · без бега");
        return new Wire.Bearing(base.angle(),base.label(),base.mood(),direction(p,at),where,
            shipping.timer(bag),(near?2:1)+10*(n-1));
    }
    private boolean locate(ServerPlayer p,Lot l){
        if(Dispatch.ground(l)||Dispatch.pending(l))return false;
        if(Dispatch.phase(l)==Dispatch.READY){
            if(l.owner.equals(p.getUUID()))return true;
            return Dispatch.holder(l,p.getUUID());
        }
        return Dispatch.counter(l)||Dispatch.personal(l)||Dispatch.student(l,p.getUUID());
    }
    private BlockPos here(Lot l){
        return Dispatch.phase(l)==Dispatch.BIND&&shipping.site!=null?shipping.site.challenge():
            Dispatch.counter(l)?shipping.garage.desk():l.place;
    }
    private String clockLabel(Lot l){
        return switch(Dispatch.phase(l)){
            case Dispatch.BUYBACK -> "До продажи "+Shipping.format(l.policy.getLong("buy_until")-shipping.clock.personal(l.owner));
            case Dispatch.BIND -> "На спор "+Shipping.format(l.policy.getLong("contest_until")-shipping.clock.personal(l.owner));
            default -> Dispatch.active(l)?shipping.timer(l):"";
        };
    }
    private Wire.Bearing trail(ServerPlayer p,Lot bag){
        if(quiet.contains(p.getUUID()))return CLEAR;
        if(Wire.NONE.equals(target.get(p.getUUID()))&&shipping.enabled&&shipping.site!=null&&bag==null){
            var at=shipping.garage.desk();
            boolean open=shipping.here(p);
            long combat=shipping.garage.remaining(p);
            String prompt=combat>0?"До входа "+Shipping.format(combat):open?"ПКМ по стойке":range(p,at);
            return new Wire.Bearing(direction(p,at),"Гараж · "+prompt,open?2:1);
        }
        var list=visible(p);
        if(list.isEmpty())return CLEAR;
        var l=list.stream().filter(x->x.id.equals(target.get(p.getUUID()))).findFirst().orElse(list.getFirst());
        if(Dispatch.sameCourier(l,p.getUUID()))return CLEAR;
        String t=clockLabel(l);String time=t.isEmpty()?"":" · "+t;
        if(Workshop.owns(l,p.getUUID())&&shipping.enabled){
            BlockPos at=Workshop.held(l)?shipping.workshop.target(l):shipping.garage.desk();
            if(at!=null)return new Wire.Bearing(direction(p,at),Workshop.held(l)?shipping.workshop.bearing(p,l):"Проверить чек у стойки",2);
        }
        if(!locate(p,l)){
            if(bag!=null)return CLEAR;
            return new Wire.Bearing(0,(Dispatch.pending(l)?"Сверка квитанции":
                Dispatch.hauled(l)?"Груз в пути":Dispatch.ground(l)?"Груз можно отбить":"Под печатью")+time,3);
        }
        boolean challenge=Dispatch.phase(l)==Dispatch.BIND,atDesk=Dispatch.counter(l)&&!challenge;
        BlockPos at=here(l);
        boolean near=atDesk?shipping.here(p):Sites.accessible(p,at);
        String where=challenge?"Мачта":atDesk?"Приёмка":Dispatch.student(l,p.getUUID())?"Разбор":
            Dispatch.holder(l,p.getUUID())?"Груз у огня":"След "+l.number;
        String label=where+" · "+(near?"ПКМ":Sites.near(p,at)?"обойди преграду":range(p,at))+time;
        return new Wire.Bearing(direction(p,at),label,near?2:1);
    }
    void click(ServerPlayer p,BlockPos pos){
        if(!ready(p))return;
        if(!Sites.accessible(p,pos)){
            if(Sites.near(p,pos))p.displayClientMessage(Component.literal("Подойди со свободной стороны."),true);
            return;
        }
        var lot=ledger.at(pos,p.getUUID());
        if(lot!=null&&Dispatch.student(lot,p.getUUID())){shipping.lesson(p,lot);return;}
        if(lot!=null&&Dispatch.active(lot)){
            if(shipping.expire(lot)){close(p,"Срок или состояние груза изменились.");return;}
            if(Dispatch.allowed(lot,p.getUUID(),shipping.clock.now())&&!Dispatch.hauled(lot)){
                shipping.offer(p,lot);return;
            }
            if(Dispatch.phase(lot)==Dispatch.READY){
                var wait=Shipping.format(Dispatch.priority(lot)-shipping.clock.now());
                if(lot.owner.equals(p.getUUID())&&Dispatch.personal(lot))open(p,lot,"Закрытая часть доступна сейчас. До конца приоритета "+wait+".");
                else close(p,"Сначала право у победителя. До общего доступа "+wait+".");
                return;
            }
        }
        if(lot==null||!lot.owner.equals(p.getUUID())){
            p.displayClientMessage(Component.literal("Этот огонь хранит чужие вещи."),true);
            return;
        }
        if(Dispatch.personal(lot))open(p,lot,"");else book(p,"Чужая печать. Можно перехватить груз до приёмки.");
    }
    Session issue(ServerPlayer p,int mode,Lot lot,List<UUID> choices) {
        // The timer on a delivery is campaign time. The server checks it at every action.
        // Keep only the latest window per player, also while the campaign is paused.
        var session=new Session(UUID.randomUUID(),mode,lot==null?Wire.NONE:lot.id,
            lot==null?0:lot.revision,Integer.MAX_VALUE,List.copyOf(choices),null);
        sessions.put(p.getUUID(),session);return session;
    }
    void book(ServerPlayer p,String msg) {
        if(!ready(p))return;
        var list=visible(p);
        List<Wire.Line> rows=new ArrayList<>();
        List<UUID> ids=new ArrayList<>();
        for(var lot:list){
            if(rows.size()==Wire.MAX)break;
            boolean courier=Dispatch.sameCourier(lot,p.getUUID());
            boolean mine=lot.owner.equals(p.getUUID());
            boolean dock=Dispatch.counter(lot);
            boolean challenge=Dispatch.phase(lot)==Dispatch.BIND;
            boolean navigable=locate(p,lot);
            var position=here(lot);
            boolean close=navigable&&(dock&&!challenge?shipping.here(p):Sites.accessible(p,position));
            var card=shipping.desk.card(p,lot);
            String title=card!=null?card.label():Dispatch.student(lot,p.getUUID())?"Почему нет трофея":
                mine?"След "+lot.number+" · "+lot.cause:"Чужой груз";
            String detail=courier?"Осмотри мешок, положи в тайник или передай игроку рядом. На приёмке долю получает перевозчик.":
                challenge?"За воротами стоит мачта. Подойди к ней для решения спора. Срок идёт только при участии владельца.":
                Dispatch.phase(lot)==Dispatch.BUYBACK?"Оплати или отработай на приёмке. После личного срока остаток попадёт в продажу.":
                dock?"Получи на приёмке бесплатно. В инвентаре нет места? Возвращайся за оставшимся позже.":
                Dispatch.ground(lot)?"Груз можно подобрать. Следа к тайнику нет. Если никто не доставит его вовремя, забери бесплатно у приёмщика.":
                Dispatch.hauled(lot)?"В пути. Местоположение скрыто. Отбей мешок до сдачи или договорись о возврате.":
                Dispatch.active(lot)?(mine?"После преимущества победителя можешь сразу вернуть всё, что не унесли.":
                    "Подойди к огню пешком. Можно взять припасы, а основную долю получить на приёмке.") :
                "Нажми ПКМ по огню. Если знак исчез, встань рядом и открой этот след.";
            if(Workshop.owns(lot,p.getUUID()))detail=shipping.workshop.label(lot);
            if(mine&&LossNotes.count(lot)>0)detail+=" Уже забрали "+LossNotes.count(lot)+" шт.";
            String where=courier?"За спиной":!navigable?"Под печатью":close?"Здесь":range(p,position);
            String time=clockLabel(lot);
            if(!time.isEmpty())where+=" · "+time;
            int icon=courier?6:close?2:navigable?1:3;
            rows.add(new Wire.Line(ids.size(),challenge?"minecraft:iron_sword":courier?"minecraft:lead":dock?"minecraft:barrel":"minecraft:lantern",
                title,where,detail,1,0,1,icon).layout(-1,courier?Wire.CARRIER_ROW:0,"","",ids.size()));
            ids.add(lot.id);
        }
        var page=issue(p,Wire.BOOK,null,ids);
        if(msg.isEmpty())msg=list.isEmpty()?"После гибели здесь появится дорога к твоим вещам.":
            "Выбери след или осмотри свой груз. Местоположение чужого мешка скрыто.";
        int options=(shipping.enabled&&shipping.site!=null?1:0)|(shipping.actor.present(p)?2:0)|
            (p.getPersistentData().getBoolean("frost_death_quiet")?4:0);
        Wire.send(p,new Wire.Page(page.nonce,Wire.BOOK,"Белый след",msg,"Выбрать",0,rows,0,"","",options,0));
    }
    void challenge(ServerPlayer p){
        if(!ready(p)||!shipping.enabled||!Sites.accessible(p,shipping.site.challenge()))return;
        var cases=visible(p).stream().filter(l->Dispatch.phase(l)==Dispatch.BIND).toList();
        if(cases.size()==1)shipping.show(p,cases.getFirst(),"");
        else book(p,cases.isEmpty()?"Открытых заявок нет.":"Выбери заявку в списке.");
    }
    void receipt(ServerPlayer p,Wire.Page page){
        sessions.remove(p.getUUID());
        Wire.send(p,page);
        refresh(p);
    }
    void close(ServerPlayer p,String note){
        sessions.remove(p.getUUID());
        Wire.send(p,new Wire.Page(Wire.NONE,Wire.CLOSED,"",note,"",0,List.of()));
        refresh(p);
    }
    void refresh(ServerPlayer p){
        var state=guide(p);last.put(p.getUUID(),state);Wire.send(p,state);
    }
    private static String named(ItemStack s) {
        var name=s.get(DataComponents.CUSTOM_NAME);
        return name==null?"":name.getString().replaceAll("[\\p{Cntrl}§]","").strip().substring(0,
            Math.min(92,name.getString().replaceAll("[\\p{Cntrl}§]","").strip().length()));
    }
    static String icon(ItemStack s){return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();}
    private Wire.Line line(Lot l,int i,ReturnPlan.Move move){
        var s=l.item(i);
        var origin=move.origin();
        var where=origin.label();
        var desc=s.isDamageableItem()?"Прочность "+(s.getMaxDamage()-s.getDamageValue())+" из "+s.getMaxDamage():"";
        if(s.isEnchanted())desc+=(desc.isEmpty()?"":" · ")+"Зачаровано";
        var q=Assay.assess(s,rates);
        var ownName=named(s);
        String name=ownName.isBlank()?q.name():ownName;
        boolean bag=Pockets.backpack(s);
        String hint=q.trade()?q.grade():"Только владельцу";
        if(!desc.isEmpty())desc+=". ";
        if(bag){
            long occupied=TravelBags.contents(s,false).stream().filter(x->!x.isEmpty()).count();
            long tools=TravelBags.contents(s,true).stream().filter(x->!x.isEmpty()).count();
            desc=occupied+tools==0?"Пустой рюкзак.":"С вещами. Стопок "+occupied+", инструментов "+tools+".";
        }
        if(icon(s).equals("frostmarket:wallet")){
            int inside=SpecialStock.wallet(s);
            if(inside>=0)desc="Внутри "+inside+" мон. ";
        }
        int flags=(bag?Wire.PACK:0)|(move.conflict()?Wire.CROWDED:0)|(move.left()>0?Wire.LEFT:0)|
            (origin.simple()&&origin.index()==Outfit.selected(l)?Wire.ACTIVE:0)|(s.isEnchanted()?Wire.ENCHANTED:0);
        if(Dispatch.phase(l)==Dispatch.PAID&&!origin.simple()&&!origin.extra()){
            flags|=Wire.PARCEL;
            if(move.count()==0)flags|=Wire.NO_ROOM;
            where="Стойка";
        }
        int cell=origin.simple()?origin.index():origin.equals(Outfit.BACK)?41:
            origin.group().equals("neck")?42:origin.group().equals("finger")?43+origin.ordinal():-1;
        return new Wire.Line(i,q.trade()?q.displayIcon():icon(s),name,hint,desc.isBlank()?"Количество · "+s.getCount():desc.strip(),s.getCount(),q.cost(),q.portion(),q.tone())
            .layout(cell,flags,where,move.destination(),i).withValue(s.isDamageableItem()&&s.getMaxDamage()>0?
                1+(int)Math.clamp((long)(s.getMaxDamage()-s.getDamageValue())*1000/s.getMaxDamage(),0,1000):0);
    }
    private boolean access(ServerPlayer p,Lot l) {
        return ready(p)&&l!=null&&ledger.get(l.id)==l&&!Dispatch.pending(l)&&l.owner.equals(p.getUUID())&&Dispatch.personal(l)
            &&(Dispatch.counter(l)?shipping.here(p):Sites.accessible(p,l.place));
    }
    void open(ServerPlayer p,Lot l,String status) {
        if(!access(p,l))return;
        if(Dispatch.phase(l)==Dispatch.PERSONAL&&!l.id.equals(l.root())&&shipping.parcels.owner(p,l,status))return;
        openList(p,l,status);
    }
    void openList(ServerPlayer p,Lot l,String status) {
        if(!access(p,l))return;
        var rows=new ArrayList<Wire.Line>();
        var plan=new ReturnPlan(p,l,true,-1,0);
        var stow=new ReturnPlan(p,l,false,-1,0);
        for(var move:plan.moves.values())if(rows.size()<Wire.MAX)rows.add(line(l,move.key(),move));
        for(int i:Dispatch.locked(l))if(rows.size()<Wire.MAX){
            var held=l.item(i);
            var q=Assay.assess(held,rates);
            String detail=Pockets.backpack(held)?"Под печатью до расчёта. Рюкзак и вещи внутри оцениваются отдельно. Если рюкзак заберут, твои вещи останутся на стойке.":
                "До приёмки эту вещь можно вернуть перехватом. Остаток доступен после сдачи груза.";
            rows.add(new Wire.Line(i,q.trade()?q.displayIcon():icon(held),q.name(),"Под печатью",detail,held.getCount(),0,1,0)
                .layout(-1,Wire.CLOSED_ROW,"Под печатью",shipping.timer(l)+" до возврата",i));
        }
        boolean parcel=!rows.isEmpty()&&rows.stream().allMatch(row->row.has(Wire.PARCEL));
        if(parcel&&status.isBlank()){
            status=stow.given==0?"Освободи место и снова нажми ПКМ по стойке.":
                stow.pending>0?"Сейчас поместится "+stow.given+" шт. Остальное подождёт.":"Можно забрать весь заказ или выбрать часть.";
        }
        if(status.isBlank()&&!l.policy.contains("origins"))status="У старого следа нет схемы экипировки. Вещи можно забрать в свободные ячейки.";
        if(status.isBlank()&&Dispatch.active(l))status="Твоё можно забрать сразу. Остальное под печатью ещё "+shipping.timer(l)+".";
        if(status.isBlank()&&Dispatch.phase(l)==Dispatch.PAID)status="Заказ твой. Забери целиком или по частям.";
        if(status.isBlank()&&Dispatch.counter(l))status="Остаток на стойке. Забери бесплатно сейчас или по частям.";
        var page=issue(p,Wire.OWN,l,List.of());
        Wire.send(p,new Wire.Page(page.nonce,Wire.OWN,(Dispatch.phase(l)==Dispatch.PAID?"Готовый заказ":"Мои вещи")+" · № "+l.number,
            status.isBlank()?"Новые вещи останутся на месте. Если места не хватит, за остатком можно вернуться.":status,
            l.policy.contains("origins")?"Вернуть как было":"В инвентарь",0,rows,0,parcel?stow.available(l):plan.summary(),stow.summary()));
    }
    void inspect(ServerPlayer p,String info,List<Wire.Line> rows,int budget) {
        var session=issue(p,Wire.INSPECT,null,List.of());
        Wire.send(p,new Wire.Page(session.nonce,Wire.INSPECT,"Оценка сейфа",info,"Готово",budget,rows));
    }
    void vault(ServerPlayer p,String info,List<Wire.Line> rows,int left,int ticks,BiConsumer<Integer,Integer> buy){
        if(!ready(p)||ticks<1||rows.isEmpty())return;
        info=info.isBlank()?"Выбор фиксируется здесь. Получи изъятое после доставки мешка.":info;
        var s=new Session(UUID.randomUUID(),Wire.VAULT,Wire.NONE,0,server.getTickCount()+ticks,List.of(),buy);
        sessions.put(p.getUUID(),s);
        int limit=shipping.rules.bags();
        int slot=shipping.bags(p.getUUID()).size()+1;
        String next=slot>limit?"Нет креплений":slot==limit?"Последний мешок":"Мешок "+slot+" из "+limit;
        String load=shipping.loadChange(slot);
        if(slot<=limit&&!load.isEmpty())next+=" · "+load;
        Wire.send(p,new Wire.Page(s.nonce,Wire.VAULT,"Замок вскрыт",info,"В мешок",left,rows,ticks,next,slot>=limit?"Больше не унести":""));
    }
    /** No training content is packaged in this jar. A separate local adapter may supply a one-use
     * list of actions. The callback also verifies the physical button and the visitor at execution. */
    void choices(ServerPlayer p,List<Wire.Line> options,BiConsumer<Integer,Integer> callback){
        if(!Campaign.DEMO||!ready(p)||options.isEmpty()||options.size()>Wire.MAX)return;
        var s=new Session(UUID.randomUUID(),Wire.DRILL,Wire.NONE,options.size(),server.getTickCount()+2400,List.of(),callback);
        sessions.put(p.getUUID(),s);
        Wire.send(p,new Wire.Page(s.nonce,Wire.DRILL,"Контрольная партия",
            "Выбери один пример. Твои вещи и часы других партий останутся на месте. Оплата по учебному чеку.","Попробовать",0,options));
    }
    void endVault(ServerPlayer p,String note){
        var s=sessions.get(p.getUUID());
        if(s==null||s.mode==Wire.VAULT)close(p,note);
    }
    void request(ServerPlayer p,Wire.Intent r){
        if(!ready(p)||!p.containerMenu.getCarried().isEmpty()||p.containerMenu!=p.inventoryMenu){
            if(sessions.containsKey(p.getUUID())&&sessions.get(p.getUUID()).nonce.equals(r.page()))
                close(p,"Сначала вернись в выживание и освободи руки в меню.");
            return;
        }
        if(r.verb()==Wire.STRAP){
            long now=server.getTickCount();
            if(requests.getOrDefault(p.getUUID(),-10L)+3>now)return;
            requests.put(p.getUUID(),now);shipping.straps.open(p,r);return;
        }
        if(r.verb()==Wire.LIST&&r.page().equals(Wire.NONE)) {
            long now=server.getTickCount();
            if(requests.getOrDefault(p.getUUID(),-10L)+3>now)return;
            requests.put(p.getUUID(),now);if(!shipping.proposal(p))book(p,"");return;
        }
        Session s=sessions.get(p.getUUID());
        if(s==null||!s.nonce.equals(r.page()))return;
        sessions.remove(p.getUUID()); // Single use, even on cancellation or full inventory.
        if(r.verb()==Wire.CANCEL){shipping.menus.leave(p);return;}
        if(s.mode==Wire.INSPECT){close(p,"");return;}
        if(s.mode==Wire.PROPOSAL){
            if((r.verb()!=Wire.ACCEPT&&r.verb()!=Wire.BACK)||r.row()!=0||r.amount()!=0||!r.basket().isEmpty()){
                close(p,"Проверь предложение заново.");return;
            }
            shipping.answer(p,s,r.verb()==Wire.ACCEPT);return;
        }
        if(s.mode==Wire.DRILL){
            if(!Campaign.DEMO||s.purchase==null||r.verb()!=Wire.OPEN||r.amount()!=0||!r.basket().isEmpty()||
                s.expires<=server.getTickCount()||r.row()<0||r.row()>=s.revision){close(p,"Заново открой список.");return;}
            s.purchase.accept(r.row(),0);return;
        }
        if(shipping.menus.handle(p,s,r))return;
        if(s.mode==Wire.VAULT){
            if(r.verb()!=Wire.TAKE||r.amount()<1||r.amount()>99||r.row()<0||r.row()>=9||
                !r.basket().isEmpty()||s.expires<=server.getTickCount()){close(p,"Замок закрылся");return;}
            s.purchase.accept(r.row(),r.amount());
            return;
        }
        if(s.expires<server.getTickCount()){book(p,"Выбери след заново.");return;}
        if(s.mode==Wire.LOSSES){book(p,"");return;}
        if(s.mode==Wire.BOOK){
            if(r.verb()==Wire.HISTORY){LossNotes.show(this,p);return;}
            if((r.verb()==Wire.SKIP||r.verb()==Wire.QUIET)&&shipping.actor.present(p)){
                if(r.verb()==Wire.SKIP){GarageCues.skip(p);close(p,"");}
                else{
                    boolean muted=!p.getPersistentData().getBoolean("frost_death_quiet");
                    GarageCues.mute(p,muted);book(p,muted?"Реплики в гараже выключены.":"Реплики в гараже включены.");
                }
                return;
            }
            if(r.verb()==Wire.GARAGE){
                if(!shipping.enabled||shipping.site==null){book(p,"Гараж ещё закрыт.");return;}
                if(shipping.here(p)){shipping.counter(p);return;}
                follow(p,Wire.NONE);close(p,"Путь к гаражу отмечен.");return;
            }
            if(r.verb()==Wire.HIDE){quiet.add(p.getUUID());close(p,"След скрыт");return;}
            if((r.verb()!=Wire.OPEN&&r.verb()!=Wire.DECLINE)||r.row()<0||r.row()>=s.choices.size())return;
            Lot l=ledger.get(s.choices.get(r.row()));
            if(l==null||!Dispatch.knows(l,p.getUUID())){book(p,"След уже закрыт.");return;}
            if(r.verb()==Wire.DECLINE){
                if(Dispatch.sameCourier(l,p.getUUID()))shipping.offer(p,l);
                else book(p,"Печать уже снята.");
                return;
            }
            follow(p,l.id);
            if(Dispatch.student(l,p.getUUID())){
                if(Sites.accessible(p,l.place))shipping.lesson(p,l);
                else close(p,"Подойди к учебному огню, чтобы сверить цену.");
            }else if(Dispatch.phase(l)==Dispatch.BIND){
                if(Sites.accessible(p,here(l)))shipping.show(p,l,"");
                else close(p,"Подойди к мачте за воротами.");
            }else if(Dispatch.pending(l)){
                if(Workshop.owns(l,p.getUUID())&&shipping.here(p))shipping.show(p,l,"");
                else close(p,Workshop.owns(l,p.getUUID())?shipping.workshop.label(l):"Квитанция ещё проверяется.");
            }
            else if(Dispatch.counter(l)){
                if(shipping.here(p))shipping.show(p,l,"");
                else close(p,"Следуй к стойке приёмки.");
            }else if(Dispatch.sameCourier(l,p.getUUID()))shipping.offer(p,l);
            else if(!locate(p,l)){
                if(Satchel.fixed(l)&&shipping.parcels.owner(p,l,""))return;
                close(p,Dispatch.active(l)?"Позиция скрыта. До конца доставки "+shipping.timer(l):"След недоступен.");
            }else if(Sites.accessible(p,l.place)){
                if(Dispatch.active(l)&&Dispatch.allowed(l,p.getUUID(),shipping.clock.now()))shipping.offer(p,l);
                else if(access(p,l))open(p,l,"");
                else close(p,"До общего доступа "+Shipping.format(Dispatch.priority(l)-shipping.clock.now()));
            }else close(p,"Иди по стрелке к огню.");
            return;
        }
        Lot l=ledger.get(s.lot);
        if(l==null||s.revision!=l.revision){book(p,"Состав партии изменился. Выбери её снова.");return;}
        if(s.mode==Wire.LESSON){
            if(r.verb()==Wire.ACK&&Dispatch.student(l,p.getUUID())&&Sites.accessible(p,l.place)){
                var next=ledger.edit(l);
                next.policy.remove("student");
                Dispatch.event(next,shipping.clock.now(),"reviewed",p.getUUID());
                ledger.commit(null,null,next);
                close(p,"Разбор окончен. Оружие осталось у бойца.");
            }
            return;
        }
        if(s.mode!=Wire.OWN||!access(p,l)){book(p,"Подойди к месту возврата.");return;}
        boolean all=r.verb()==Wire.ALL||r.verb()==Wire.STOW;
        if(!r.basket().isEmpty()||!all&&(r.verb()!=Wire.TAKE||r.row()<0||r.row()>=l.size()||
            Dispatch.locked(l).contains(r.row())||r.amount()<1||r.amount()>l.item(r.row()).getCount())){
            open(p,l,"Эту часть сейчас забрать нельзя. Доступные вещи показаны ниже.");
            return;
        }
        if(!CashPort.allow(server,p.getUUID())){open(p,l,"Инвентарь ещё сверяется. Право на вещи сохранено.");return;}
        var plan=new ReturnPlan(p,l,r.verb()!=Wire.STOW,all?-1:r.row(),r.amount());
        if(plan.given==0){
            String where=Dispatch.counter(l)?"к стойке":"к огню";
            open(p,l,all?"Освободи место и вернись "+where+".":"Для этой вещи нет места. Выбери другую стопку.");
            return;
        }
        var next=ledger.edit(l);
        var restored=new LinkedHashMap<Integer,Integer>();
        for(var move:plan.moves.values())if(move.count()>0)restored.put(move.key(),move.count());
        boolean claimed=Dispatch.phase(l)==Dispatch.PAID;
        UUID origin=claimed&&l.policy.hasUUID("receipt28")?l.policy.getUUID("receipt28"):null;
        TrailEvents.units(next,l,origin,p.getUUID(),claimed?"goods.received":"goods.returned",restored,
            Dispatch.counter(l)?"counter":"fire");
        plan.apply(next);
        ledger.commit(p,plan.packing,next);
        Contact.CLASP.only(p,.66f);
        if(next.empty()||!Dispatch.personal(next)){
            var taken=new ArrayList<Wire.Line>();
            for(var move:plan.moves.values()){
                if(move.count()<1||taken.size()>=Wire.MAX)continue;
                var row=line(l,move.key(),move);
                String destination=plan.restore?move.destination().replace("Надеть за спину","За спиной")
                    .replace("Надеть · ","Надето · ").replace("Надеть ","Надето · ").replace("Во вторую руку","Во второй руке"):"В инвентаре";
                taken.add(new Wire.Line(row.key(),row.icon(),row.name(),destination,row.detail(),
                    move.count(),0,1,row.tone()).layout(row.cell(),plan.restore?row.flags():row.flags()&~(Wire.CROWDED|Wire.ACTIVE),
                        row.source(),destination,row.key()).withValue(row.variable()));
            }
            receipt(p,new Wire.Page(Wire.NONE,Wire.DONE,claimed?"Заказ выдан":next.empty()?"Вещи возвращены":"Личное возвращено",
                next.empty()?claimed?"Заказ получен целиком.":Dispatch.counter(l)?"Ты забрал весь возврат.":"В этом следе ничего не осталось.":"Часть под печатью. Перехвати груз или зайди на приёмку.",
                "Готово",0,taken,0,claimed&&!taken.isEmpty()&&taken.stream().allMatch(v->v.has(Wire.PARCEL))?
                    "В инвентаре · "+plan.given+" шт.":plan.summary(),""));
            return;
        }
        open(p,next,"Получено "+plan.given+" шт. "+(all?"Освободи место для остатка.":"Остаток можно забрать позже."));
    }
}
