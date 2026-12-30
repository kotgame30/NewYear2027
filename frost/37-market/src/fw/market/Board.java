package fw.market;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Server-only correspondence. No player identifiers, raw stacks, positions or NBT enter a Page. */
public final class Board {
    private Board() {}
    static final int OPEN=0, TAKEN=1, GOODS=2, DONE=3, CLOSED=4, REMOVED=5, EXPIRED=6, FAILED=7;
    static final int GREEN=0x185849, RED=0x8e3828;
    static final String STALE="Записка изменилась. Открой её заново.";
    static final String[] KINDS={"Куплю","Продам","Обменяю","Услуги","Разведка","Свободное"};
    static final String[] PENS={"Сойка","Снегирь","Белка","Рябина","Зяблик","Север","Синица","Метель","Чайка","Лисица","Морошка","Вереск"};
    static final String[] PICTURES={"chest","emerald","bundle","anvil","compass","writable_book"};
    static int limit, maxPrice, deadline, signTime, batch, failureFee;
    private static int archiveLimit;
    private static long life, archive;
    private static final Map<UUID,Long> cooldown=new HashMap<>();
    private static final Set<UUID> alerted=new HashSet<>();

    public static void config(Path dir) throws IOException {
        cooldown.clear(); alerted.clear(); BoardOrders.reset();
        Path f=dir.resolve("board.properties");
        if(Files.notExists(f)) Files.writeString(f,"""
            # Считается только активное время выживания.
            # Срок записки, хранение закрытых записей и срок после подписания (минуты).
            postMinutes=180
            archiveMinutes=360
            contractMinutes=25
            # Время подписания (секунды), одновременно открытых записок у автора,
            # верхняя граница награды за одну партию.
            signatureSeconds=90
            postsPerPlayer=4
            maxReward=8
            maxBatch=64
            # Сбор только при срыве поставки. Не больше резерва.
            failedDeliveryFee=1
            # Личная встреча. Время в секундах.
            invitationSeconds=20
            cooldownSeconds=25
            exchangeSeconds=180
            positionsPerSide=4
            # На автора, без активных поставок и непринятых партий.
            archivesPerPlayer=12
            # Для заказа допустимы только обычные предметы без вложений и изменений.
            # Формат строки — supply.номер=мод:предмет|Короткое название
            """+BoardOrders.DEFAULTS, StandardOpenOption.CREATE_NEW);
        var c=new Properties();
        try(var r=Files.newBufferedReader(f)){c.load(r);}
        life=1200L*setting(c,"postMinutes",180,1,1440);
        archive=1200L*setting(c,"archiveMinutes",360,1,2880);
        deadline=setting(c,"contractMinutes",25,1,60);
        signTime=setting(c,"signatureSeconds",90,10,180);
        limit=setting(c,"postsPerPlayer",4,1,10);
        maxPrice=setting(c,"maxReward",8,1,32);
        failureFee=setting(c,"failedDeliveryFee",1,1,maxPrice);
        Trade.configure(setting(c,"invitationSeconds",20,10,120),setting(c,"cooldownSeconds",25,5,300),
            setting(c,"exchangeSeconds",180,45,900),setting(c,"positionsPerSide",4,1,4));
        batch=setting(c,"maxBatch",64,1,64);
        archiveLimit=setting(c,"archivesPerPlayer",12,4,50);
        Supply.contracts(dir,c);
        BoardOrders.load(c);
    }
    private static int setting(Properties c,String key,int standard,int min,int max) {
        try{return Math.clamp(Integer.parseInt(c.getProperty(key,"").strip()),min,max);}
        catch(NumberFormatException ex){return standard;}
    }

    static CompoundTag child(CompoundTag parent,String key) {
        if(!parent.contains(key)) parent.put(key,new CompoundTag());
        return parent.getCompound(key);
    }
    static String id(CompoundTag a){return a.getString("id");}
    static String uid(ServerPlayer p){return p.getStringUUID();}
    static boolean mine(ServerPlayer p,CompoundTag a){return uid(p).equals(a.getString("buyer"));}
    static boolean worker(ServerPlayer p,CompoundTag a){return uid(p).equals(a.getString("worker"));}
    static CompoundTag posts(CompoundTag root){return root.getCompound("board").getCompound("posts");}
    static CompoundTag find(String id){return posts(Ledger.data()).getCompound(id);}
    static CompoundTag mail(CompoundTag a){return a.getCompound("mail");}
    static boolean open(CompoundTag a){return a.contains("id")&&a.getInt("state")==OPEN&&Ledger.now()<a.getLong("end");}
    static boolean visible(ServerPlayer p,CompoundTag a){
        if(!a.contains("id"))return false;
        int s=a.getInt("state");
        if(s==OPEN)return open(a);
        if(mine(p,a)||worker(p,a))return true;
        return s>=CLOSED && s<=EXPIRED && mail(a).contains(uid(p));
    }
    /** Expected revision and state are captured when the page is drawn. */
    static CompoundTag checked(CompoundTag root, CompoundTag shown, int state){
        CompoundTag a=posts(root).getCompound(id(shown));
        if(!a.contains("id")||a.getInt("rev")!=shown.getInt("rev")||a.getInt("state")!=state)return null;
        if((state==OPEN||state==TAKEN)&&Ledger.now()>=a.getLong("end"))return null;
        return a;
    }
    static void state(CompoundTag a,int next,long ends){
        a.putInt("state",next); a.putLong("end",ends); a.putInt("rev",a.getInt("rev")+1);
        a.putLong("changed",Ledger.now());
    }
    static void finish(CompoundTag root,CompoundTag a,int reason){
        PublicOrder.release(root,a);
        state(a,reason,Ledger.now()+archive);
        var all=posts(root);
        var old=all.getAllKeys().stream().map(all::getCompound)
            .filter(b->b!=a&&b.getInt("state")>=DONE&&b.getString("buyer").equals(a.getString("buyer")))
            .sorted(Comparator.comparingLong((CompoundTag b)->b.getLong("changed")).reversed())
            .skip(archiveLimit-1).map(Board::id).toList();
        old.forEach(all::remove);
    }
    static String status(CompoundTag a){
        return switch(a.getInt("state")){
            case OPEN -> "Ещё "+left(a);
            case TAKEN -> "В работе · "+left(a);
            case GOODS -> "Партия сдана";
            case DONE -> "Получено";
            case CLOSED -> "Закрыто";
            case REMOVED -> "Снято";
            case EXPIRED -> "Срок истёк";
            default -> "Не исполнено";
        };
    }
    static String left(CompoundTag a){return a.contains("remainingOnHold")?"срок на паузе":remaining(a.getLong("end"));}
    static String remaining(long until){
        long secs=Math.max(0,(until-Ledger.now()+19)/20);
        return secs>=60?(secs+59)/60+" мин":secs+" с";
    }
    static boolean busy(CompoundTag root,ServerPlayer p){
        if(Ledger.pendingBoard(root,p.getUUID()))return true;
        var all=posts(root);
        for(String key:all.getAllKeys()){
            var a=all.getCompound(key); int s=a.getInt("state");
            if(s==TAKEN&&(mine(p,a)||worker(p,a))||(s==GOODS||s==OPEN&&a.getBoolean("funded"))&&mine(p,a))return true;
        }
        return false;
    }
    private static boolean fresh(ServerPlayer p,CompoundTag a){
        var threads=mail(a);
        if(mine(p,a)){
            if(a.getBoolean("buyerNew"))return true;
            for(var k:threads.getAllKeys())if(threads.getCompound(k).getBoolean("toBuyer"))return true;
            return false;
        }
        return threads.getCompound(uid(p)).getBoolean("toGuest");
    }
    static void notice(ServerPlayer p){
        var all=posts(Ledger.data()); boolean unread=false;
        for(var k:all.getAllKeys()){
            var a=all.getCompound(k);
            if(visible(p,a)&&fresh(p,a)){unread=true;break;}
        }
        if(!unread)alerted.remove(p.getUUID());
        else if(alerted.add(p.getUUID()))Page.message(p,"Доска · есть новости в записках и заказах");
    }
    public static void tick(MinecraftServer server){
        BoardOrders.expireSignatures();
        long now=Ledger.now(); var all=posts(Ledger.data());
        if(all.getAllKeys().stream().map(all::getCompound).anyMatch(a->a.getInt("state")!=GOODS&&a.getLong("end")<=now)){
            Ledger.update(root->{
                var posts=posts(root);
                for(String k:Set.copyOf(posts.getAllKeys())){
                    var a=posts.getCompound(k);
                    if(!a.contains("id")||a.getLong("end")>now)continue;
                    switch(a.getInt("state")){
                        case OPEN -> finish(root,a,EXPIRED);
                        case TAKEN -> BoardOrders.fail(root,a);
                        case GOODS -> {} // Never age uncollected delivered goods out of existence.
                        default -> posts.remove(k);
                    }
                }
                return null;
            });
        }
        for(var p:server.getPlayerList().getPlayers())notice(p);
    }
    static String safe(String text,int max){
        if(text==null)return "";
        StringBuilder s=new StringBuilder();
        text.codePoints().filter(c->!Character.isISOControl(c)&&Character.getType(c)!=Character.FORMAT
            &&Character.getType(c)!=Character.SURROGATE&&c!='§'&&c!=0x2028&&c!=0x2029)
            .limit(max).forEach(s::appendCodePoint);
        return s.toString().strip();
    }
    private static String alias(CompoundTag post){
        List<String> options=new ArrayList<>(List.of(PENS));
        options.remove(post.getString("pen"));
        var inbox=mail(post);
        for(var id:inbox.getAllKeys()){
            String name=inbox.getCompound(id).getString("guest");
            options.removeIf(s->name.equals("✦ "+s));
        }
        if(options.isEmpty())return "Ветер "+new Random().nextInt(10,100);
        return options.get(new Random().nextInt(options.size()));
    }
    static String who(ServerPlayer p,String pen){return pen.isBlank()?p.getGameProfile().getName():"✦ "+pen;}
    private static String category(CompoundTag a){return a.getBoolean("funded")?"Оплачено":a.getBoolean("order")?"Поставка":KINDS[a.getInt("kind")];}
    private static String price(CompoundTag a){
        if(a.getBoolean("order"))return a.getInt("qty")+" шт. за "+a.getInt("cost")+" мон.";
        return a.getString("quote").isBlank()?"Договоримся":a.getString("quote");
    }
    // Old notice samples store the registry ID plus a server-generated label. An anvil
    // name never supplies this label (BoardOrders.nameOf uses the item description).
    static String sampleIcon(CompoundTag a){
        String item=a.getString("item");
        return !a.getBoolean("order")&&item.equals("minecraft:gold_nugget")
            &&"Монета удачи".equals(a.getString("label"))?"frostmarket:coin":item;
    }
    static void picture(Page u,CompoundTag a,int x,int y){
        String item=a.getString("item");
        if(item.isBlank())u.icon(x,y,"minecraft:"+PICTURES[a.getInt("kind")],category(a));
        else u.icon(x,y,sampleIcon(a),a.getString("label")+(a.getBoolean("order")?" · без изменений":" · образец, без гарантии"));
    }
    static void hint(Page u,String message,String fallback){u.hint(message==null||message.isBlank()?fallback:message);}
    static void reject(ServerPlayer p,String message){browse(p,1,0,message);}
    public static void open(ServerPlayer p){if(Page.atBoard(p))browse(p,0,0,null);}
    static void mineList(ServerPlayer p){if(Page.atBoard(p))browse(p,1,0,null);}
    private static boolean owes(CompoundTag thread,boolean author){
        if(thread.getLong("meetAt")>Ledger.now())
            return !thread.getBoolean("agreed")&&thread.getBoolean("host")!=author;
        if(thread.getCompound("0").getBoolean("meetingReply"))return false;
        return thread.getInt("size")>0&&thread.getCompound("0").getBoolean("owner")!=author;
    }
    private static String last(CompoundTag t,boolean author){
        var line=t.getCompound("0");
        return (line.getBoolean("owner")==author?"Я · ":"")+line.getString("txt");
    }
    private static String appointment(CompoundTag t,boolean author){
        long at=t.getLong("meetAt");
        if(at<=Ledger.now()){
            if(t.getCompound("0").getBoolean("meetingReply"))
                return at>0?t.getString("place")+" · время вышло":"Встреча отменена";
            return owes(t,author)?"Твой ответ":"Ждём ответ";
        }
        String status=t.getBoolean("agreed")?"Оба идут":owes(t,author)?"Твой ответ":"Ждём ответ";
        return t.getString("place")+" · "+remaining(at)+" · "+status;
    }
    // A public row never has a correspondence key. Only the author sees more
    // than one row for a note, one per conversation in the private tab.
    private record Row(CompoundTag ad,String guest,boolean unread,long time) {
        int priority(){
            if(ad.getInt("state")==GOODS||ad.getInt("state")==TAKEN||ad.getBoolean("funded")&&ad.getInt("state")==OPEN)return 0;
            if(unread)return 1;
            return guest==null?3:2;
        }
    }
    private static Row personal(CompoundTag a,String guest,boolean author){
        var t=mail(a).getCompound(guest);
        return new Row(a,guest,t.getBoolean(author?"toBuyer":"toGuest"),t.getLong("time"));
    }
    private static void browse(ServerPlayer p,int mode,int offset,String message){
        var data=posts(Ledger.data());
        List<Row> list=new ArrayList<>();
        int unread=0,archived=0;
        for(String k:data.getAllKeys()){
            var a=data.getCompound(k);
            if(!visible(p,a))continue;
            boolean participant=mine(p,a)||worker(p,a)||mail(a).contains(uid(p));
            int state=a.getInt("state");
            if(participant&&fresh(p,a)){if(state>=DONE)archived++;else unread++;}
            if(mode==0?state!=OPEN:!participant||((mode==2)!=(state>=DONE)))continue;
            if(mode==1&&state==OPEN&&!mail(a).isEmpty()){
                if(mine(p,a)){
                    for(var g:mail(a).getAllKeys())list.add(personal(a,g,true));
                    continue;
                }
                if(mail(a).contains(uid(p))){list.add(personal(a,uid(p),false));continue;}
            }
            list.add(new Row(a,null,fresh(p,a),a.getLong("changed")));
        }
        list.sort(Comparator.comparingLong(Row::time).reversed());
        if(mode==0)list.sort(Comparator.comparing(r->mine(p,r.ad())));
        if(mode==1)list.sort(Comparator.comparingInt(Row::priority));
        int pages=Math.max(1,(list.size()+3)/4), page=Math.clamp(offset,0,pages-1);
        String header=mode==0?"Объявления · "+list.size():mode==1?"Мои записки и отклики":"Завершённые договорённости";
        if(unread>0)header+="   ✦ Мои "+unread;
        if(archived>0)header+="   ✦ Архив "+archived;
        Page u=new Page("board","Торговая площадь",header);
        u.skin("pinboard");
        String[] tabs={"Все","Мои","Архив"};
        for(int i=0;i<3;i++){
            int t=i; Runnable click=()->browse(p,t,0,null); int x=13+i*53;
            String name=tabs[i]+(i==1&&unread>0||i==2&&archived>0?" ✦":"");
            if(mode==i)u.primary(x,14,50,21,name,"Обновить список",click);
            else u.button(x,14,50,21,name,click);
        }
        if(Wayfinder.available()){
            boolean urgent=Freight.active();
            u.button(171,14,urgent?45:64,21,"Спрос","Где сегодня заработать",()->Shops.summary(p));
            u.button(urgent?218:238,14,urgent?61:70,21,"Куда идти","Направления от доски и обмен в мастерских",
                ()->Wayfinder.show(p,"",()->browse(p,mode,page,null)));
            if(urgent)u.primary(281,14,64,21,Freight.label(p),"Подъёмник Бобра",()->Freight.show(p,null,0,null));
            u.button(urgent?347:311,14,urgent?18:53,21,urgent?"?":"Правила","Правила",()->help(p));
        }else if(Freight.active()){
            u.button(174,14,55,21,"Спрос","Где сегодня заработать",()->Shops.summary(p));
            u.primary(232,14,100,21,Freight.label(p),"Подъёмник Бобра",()->Freight.show(p,null,0,null));
            u.button(335,14,29,21,"?","Правила",()->help(p));
        }else{
            u.button(180,14,118,21,"Спрос поселения","Где сегодня заработать",()->Shops.summary(p));
            u.button(302,14,62,21,"Правила",()->help(p));
        }
        if(list.isEmpty()){
            u.note(69,59,262,91,"plain");
            u.bigIcon(87,82,28,mode==0?"minecraft:writable_book":"minecraft:paper","Бумага не нужна");
            u.text(123,79,197,mode==0?"Первая записка за тобой":mode==1?"Твои дела":"В архиве пусто",GREEN);
            u.wrap(123,96,194,4,mode==0?"Предложи вещь или услугу.\nЗа заработком загляни в спрос поселения.":mode==1?"Здесь останутся ответы, твои объявления и заказы.":"Здесь останутся закрытые сделки. Видны только участникам.");
        }
        for(int i=0;i<4&&i+page*4<list.size();i++){
            var entry=list.get(i+page*4);
            var a=entry.ad;
            int x=15+i%2*187,y=40+i/2*76;
            int phase=a.getInt("state");
            boolean obligation=phase==TAKEN||phase==GOODS,order=a.getBoolean("order");
            u.note(x,y,181,70,obligation?"order":entry.guest!=null?"personal":order?"supply":"public");
            if(entry.guest!=null){
                var t=mail(a).getCompound(entry.guest);boolean author=mine(p,a);
                String peer=author?t.getString("guest"):a.getString("by");
                u.art(x+10,y+13,22,22,"envelope");
                u.text(x+38,y+12,133,peer,entry.unread?RED:GREEN);
                u.text(x+38,y+25,133,last(t,author));
                u.text(x+10,y+49,91,appointment(t,author));
                Runnable see=()->thread(p,id(a),entry.guest,0,"","",null);
                String act=owes(t,author)?"Ответить":"Письмо";
                if(entry.unread)u.primary(x+103,y+43,70,19,"✦ "+act,a.getString("title"),see);
                else u.button(x+103,y+43,70,19,act,a.getString("title"),see);
                continue;
            }
            String author=a.getString("by");
            if(order){
                u.bigIcon(x+9,y+10,23,sampleIcon(a),a.getString("label")+" · обычный товар\n"+author+" · "+a.getString("title"));
                u.text(x+37,y+11,137,a.getInt("qty")+" × "+a.getString("label"),0x39211d);
                boolean funded=a.getBoolean("funded");
                int cost=a.getInt("cost");
                String take=mine(p,a)?"Цена ":"Заработок ";
                u.text(x+37,y+24,137,take+cost+" мон.",GREEN);
                String deadline=phase==OPEN&&!funded?"Сдать за "+a.getInt("minutes")+" мин":phase==TAKEN||funded&&phase==OPEN?"Ещё "+left(a):status(a);
                u.text(x+10,y+40,91,deadline,RED);
                String line=funded?"Без встречи":"Аванс "+a.getInt("adv")+" Залог "+a.getInt("bond");
                u.text(x+8,y+53,95,line);
            }else{
                picture(u,a,x+11,y+12);
                u.text(x+34,y+10,139,category(a)+" · "+author,GREEN);
                u.text(x+34,y+25,140,a.getString("title"));
                u.text(x+10,y+40,90,price(a),GREEN);
                u.text(x+10,y+53,90,status(a),RED);
            }
            String action=mine(p,a)&&phase==GOODS?"Забрать":
                !mine(p,a)&&phase==OPEN&&a.getBoolean("funded")?"Сдать":
                worker(p,a)&&phase==TAKEN?"Сдать":fresh(p,a)?"✦ Ответ":order&&phase==OPEN?(mine(p,a)?"Мой заказ":"К заказу"):"Открыть";
            Runnable see=()->view(p,id(a),null);
            String tip=author+" · "+a.getString("title")+"\n"+status(a);
            if(fresh(p,a)||phase==GOODS||order)u.primary(x+103,y+43,70,19,action,tip,see);
            else u.button(x+103,y+43,70,19,action,tip,see);
        }
        u.button(15,195,127,23,"+ Объявление","Разговор и встреча без списаний",()->compose(p,false));
        boolean available=BoardOrders.available();
        u.primary(146,195,110,23,"+ Заказ",available?"Проверяемая поставка с оплатой":"Пока нет доступных товаров",available?()->compose(p,true):null);
        u.button(267,195,33,23,"‹",page>0?()->browse(p,mode,page-1,null):null);
        u.text(309,202,38,(page+1)+" / "+pages,0xffe6ad);
        u.button(351,195,33,23,"›",page+1<pages?()->browse(p,mode,page+1,null):null);
        hint(u,message,Ledger.pendingBoard(Ledger.data(),p.getUUID())
            ?"Ждёт возврат. Освободи место в кошельке или вещах и снова открой доску."
            :header);
        u.show(p);
    }
    private static void help(ServerPlayer p){
        var u=new Page("letter","Первые шаги","Три способа договориться");
        u.text(20,46,360,"1   У продавцов",GREEN);
        u.wrap(20,60,357,2,"Открой спрос и выбери строку. Недостающее попроси у друзей. Собери партию и нажми Shift + ПКМ по продавцу.");
        u.text(20,86,360,"2   На доверии",GREEN);
        u.wrap(20,100,357,3,"Пример записки — «Обход башни за монету». Обсудите встречу в ответах и обменяйтесь лично. За маршрут и обещания отвечает автор.");
        u.text(20,135,360,"3   Заказ с проверкой",GREEN);
        u.wrap(20,149,357,4,"Выбери товар и условия. Исполнитель откликается. Встретьтесь у доски для подписи. Исполнитель сдаёт всю партию здесь, покупатель забирает её позже.");
        u.button(16,194,105,20,"К запискам",()->open(p));
        if (SupplyGuide.available()) u.button(124,194,91,20,"В цех",()->SupplyGuide.show(p,"crow",()->help(p),null));
        u.primary(218,194,166,20,"Спрос поселения",()->Shops.summary(p));
        u.hint("Секретные заметки не прикладываются к образцу.");
        u.show(p);
    }

    /** Match a structured request, never parse a free-text title or somebody else's letters. */
    static String existingRequest(ServerPlayer p,String item){
        var all=posts(Ledger.data());
        for(var key:all.getAllKeys()){
            var a=all.getCompound(key);
            if(!mine(p,a)||!item.equals(a.getString("item")))continue;
            if(!a.getBoolean("order")&&!a.getBoolean("request")&&a.getInt("kind")!=0)continue;
            int state=a.getInt("state");
            if(open(a)||state==TAKEN||state==GOODS)return key;
        }
        return null;
    }

    static void request(ServerPlayer p,ShopCatalog.Offer offer,int missing,long shift,boolean secured){
        if(!Page.atBoard(p)||missing<=0||!offer.demand())return;
        var g=offer.goods();
        if(secured&&!BoardOrders.canRequest(g,missing)){Demand.open(p);return;}
        var existing=existingRequest(p,g.id());
        if(existing!=null){view(p,existing,"У тебя уже есть такая записка.");return;}
        var d=new CompoundTag();
        d.putString("fromDemand",offer.id());
        d.putLong("forShift",shift);
        d.putInt("missing",missing);
        d.putBoolean("request",true);
        d.putBoolean("order",secured);
        d.putString("item",g.id());d.putString("label",g.name());
        if(secured){
            d.putString("n",Integer.toString(missing));
            d.putString("a","0");d.putString("b","0");
        }else{
            String suffix=" × "+missing;
            d.putString("title",safe(g.name(),34-suffix.length())+suffix);
            d.putString("body","Нужно "+missing+" шт. без изменений. Обсудим встречу в ответах.");
        }
        edit(p,d,null);
    }
    private static boolean outdated(ServerPlayer p,CompoundTag d){
        if(d.hasUUID("freight"))return !Freight.validDraft(d);
        return Demand.changed(p,d.getLong("forShift"),d.getString("fromDemand"),d.getInt("missing"));
    }
    private static void preview(ServerPlayer p,CompoundTag d){
        if(!Page.atBoard(p))return;
        boolean order=d.getBoolean("order");
        if(order){
            String error=BoardOrders.validate(d);
            if(error!=null){edit(p,d,error);return;}
        }else if(d.getString("title").isBlank()){edit(p,d,"Нужен короткий заголовок.");return;}
        boolean stale=outdated(p,d);
        var u=new Page("letter",order?"Черновик заказа":"Черновик записки",
            category(d)+" · "+who(p,d.getString("pen"))+" · на "+life/1200+" мин");
        u.panel(16,44,368,36);picture(u,d,23,54);
        String title=d.getString("title");
        u.text(46,51,330,title.isBlank()?BoardOrders.goodsLabel(d):title,GREEN);
        u.text(46,65,330,price(d)+(order?" · аванс "+d.getInt("adv")+" · залог "+d.getInt("bond"):" · без залога"));
        u.wrap(18,86,362,3,d.getString("body"));
        u.wrap(18,122,362,2,order?"Деньги вносятся при подписи у доски. Для сдачи жителю понадобится отдельная встреча.":
            "Без списаний. Договоритесь о цене или обмене в письмах и встретьтесь лично.");
        u.wrap(18,150,362,3,stale?"Спрос или твои вещи изменились. Проверь недостачу заново.":
            "Записка не закрепляет заказ жителя. Общую партию могут сдать раньше. В новой смене спрос меняется.");
        u.button(16,189,136,23,"Править",()->edit(p,d,null));
        if(stale&&d.hasUUID("freight"))u.primary(158,189,226,23,"Сверить груз",()->Freight.show(p,null,0,null));
        else if(stale)u.primary(158,189,226,23,"Проверить спрос",()->Demand.open(p));
        else u.primary(158,189,226,23,"Опубликовать",()->publish(p,d));
        u.hint("Заголовок, условия и подпись увидят все. Ответы личные.");
        u.show(p);
    }
    private static void compose(ServerPlayer p,boolean order){
        var d=new CompoundTag();
        d.putBoolean("order",order);
        if(order){
            BoardOrders.defaults(d);
        }
        edit(p,d,null);
    }
    private static void readFields(Page u,CompoundTag d){
        d.putString("title",safe(u.value("title"),34));d.putString("body",safe(u.value("body"),126));
        if(d.getBoolean("order")){
            for(var k:List.of("n","r","a","b"))d.putString(k,safe(u.value(k),2));
        }else d.putString("quote",safe(u.value("quote"),18));
    }
    static void edit(ServerPlayer p,CompoundTag d,String msg){
        boolean order=d.getBoolean("order"); boolean newPost=id(d).isEmpty();
        boolean requested=d.contains("fromDemand");
        var u=new Page("letter",newPost?(order?"Заказ партии":"Новая записка"):"Правка записки",
            order?"Без встречи · аванс и залог по нулям. Или личная подпись":requested?"Черновик · без залога и брони у жителя":"Без списаний · образец останется у тебя");
        if(order){
            u.panel(16,43,222,22);picture(u,d,19,46);
            if(d.getString("label").length()>20)u.wrap(40,45,190,2,d.getString("label"),GREEN);
            else u.text(40,50,189,d.getString("label")+" · обычный",GREEN);
            if(requested)u.text(246,50,134,"Не хватает "+d.getInt("missing"),GREEN);
            else u.button(242,43,142,22,"Выбрать товар",()->{readFields(u,d);BoardOrders.goods(p,d);});
        }else if(requested){
            for(int i=0;i<2;i++){
                int kind=2*i;
                Runnable pick=()->{readFields(u,d);d.putInt("kind",kind);edit(p,d,null);};
                if(kind==d.getInt("kind"))u.primary(16+110*i,43,106,20,KINDS[kind],pick);
                else u.button(16+110*i,43,106,20,KINDS[kind],pick);
            }
            u.button(236,43,148,20,"Договоримся","Оставить цену открытой",()->{
                readFields(u,d);d.remove("quote");edit(p,d,null);
            });
        }else for(int i=0;i<KINDS.length;i++){
            int t=i; Runnable pick=()->{readFields(u,d);d.putInt("kind",t);edit(p,d,null);};
            if(i==d.getInt("kind"))u.primary(16+62*i,43,58,20,KINDS[i],pick);
            else u.button(16+62*i,43,58,20,KINDS[i],pick);
        }
        u.input(16,69,368,19,"title",d.getString("title"),order?"Заголовок · можно оставить пустым":"Заголовок · например, ищу проводника",34);
        u.input(16,92,368,19,"body",d.getString("body"),order?"Примечание · проверяется только выбранный товар":"Подробности и условия встречи",126);
        if(order){
            String[] labels={"Штук до "+BoardOrders.capacity(d),"Цена всего","Аванс","Залог"};
            String[] tips={"Размер партии","1–"+maxPrice,"Из цены","От исполнителя"};
            for(int i=0;i<4;i++){
                int x=16+i*93;String k="nrab".substring(i,i+1);
                u.text(x,117,88,labels[i],i>=2?RED:GREEN);
                u.input(x,129,88,19,k,d.getString(k),tips[i],2);
            }
        }else{
            u.text(17,117,143,"Цена или обмен",GREEN);
            u.input(16,129,140,19,"quote",d.getString("quote"),"Договоримся",18);
            boolean attached=!d.getString("item").isBlank();
            if(attached)picture(u,d,163,131);
            if(requested)u.text(184,134,196,d.getString("label")+" × "+d.getInt("missing"),GREEN);
            else u.button(183,129,201,19,attached?d.getString("label"):"Прикрепить образец","Показать только вид вещи. Без изъятия.",()->{readFields(u,d);samples(p,d);});
        }
        String pen=d.getString("pen");
        u.button(16,154,166,19,"От "+who(p,pen),newPost?"Переключить имя и псевдоним":"Подпись сохранена для собеседников",newPost?()->{
            readFields(u,d);d.putString("pen",pen.isEmpty()?alias(d):"");edit(p,d,null);
        }:null);
        u.text(190,159,192,newPost?"На "+life/1200+" мин · "+(pen.isEmpty()?"под именем":"под псевдонимом"):"Срок и подпись сохранятся");
        u.button(16,186,95,24,"Отмена",()->{if(requested)Demand.open(p);else if(newPost)open(p);else view(p,id(d),null);});
        u.primary(210,186,174,24,requested?"Проверить":newPost?"Опубликовать":"Сохранить",()->{
            readFields(u,d);if(requested)preview(p,d);else publish(p,d);
        });
        hint(u,msg,order?"1–"+maxPrice+" мон. Аванс входит в цену. Залог вносит исполнитель.":
            requested?"Укажи цену или обмен, либо оставь поле пустым.":"Коснись подписи для псевдонима. Не пиши секретов в тексте.");
        u.show(p);
    }
    private static void samples(ServerPlayer p,CompoundTag d){
        var u=new Page("letter","Показать образец","Только вид предмета · без свойств, содержимого и владельца");
        var b=Bag.of(p);
        for(int i=0;i<=36;i++){
            int slot=i,x=17+41*(i%9),y=44+29*(i/9);
            ItemStack s=b.get(i);
            if(s.isEmpty()){u.panel(x,y,37,26);continue;}
            // A plain item ID, not the physical copy, is all this listing stores.
            String item=Cash.id(s), label=Cash.isCoin(s)?"Монета удачи":Cash.wallet(s)?"Кошелёк":
                Cash.sheet(s)?"Печатный лист":Cash.backpack(s)?"Походный рюкзак":BoardOrders.nameOf(s);
            u.button(x,y,37,26,"",label,()->{
                var current=Bag.of(p).get(slot);
                if(current.isEmpty()||!Cash.id(current).equals(item)||Cash.isCoin(current)!=Cash.isCoin(s)){edit(p,d,"Предмет в ячейке изменился.");return;}
                d.putString("item",item);d.putString("label",label);edit(p,d,null);
            });
            u.icon(x+10,y+5,Cash.icon(s),label);
        }
        u.text(65,169,290,"← Вторая рука");
        u.button(16,193,108,20,"Назад",()->edit(p,d,null));
        u.button(198,193,186,20,"Убрать образец",()->{d.remove("item");d.remove("label");edit(p,d,null);});
        u.hint("Образец не гарантирует, что вещь ещё у автора.");
        u.show(p);
    }
    private static boolean muted(ServerPlayer p){return cooldown.getOrDefault(p.getUUID(),0L)>Ledger.now();}
    private static void sent(ServerPlayer p){cooldown.put(p.getUUID(),Ledger.now()+40);}
    private static void publish(ServerPlayer p,CompoundTag draft){
        if(!Page.atBoard(p))return;
        if(muted(p)){edit(p,draft,"Чернила ещё не высохли. Подожди пару секунд.");return;}
        var d=draft.copy();
        if(d.contains("fromDemand")){
            if(outdated(p,d)){preview(p,draft);return;}
            String existing=existingRequest(p,d.getString("item"));
            if(existing!=null){view(p,existing,"У тебя уже есть такая записка.");return;}
            d.remove("freight");d.remove("loadIndex");d.remove("fromDemand");d.remove("forShift");d.remove("missing");
        }
        if(d.getInt("kind")!=0&&d.getInt("kind")!=2)d.remove("request");
        if(d.getBoolean("order")){
            String err=BoardOrders.validate(d);
            if(err!=null){edit(p,draft,err);return;}
            if(d.getString("title").isBlank())d.putString("title",BoardOrders.headline(d));
        }
        if(d.getString("title").isBlank()){edit(p,draft,"Нужен короткий заголовок.");return;}
        String result=Ledger.update(root->{
            var b=child(root,"board");var items=child(b,"posts");
            if(id(d).isEmpty()){
                long count=items.getAllKeys().stream().map(items::getCompound).filter(a->mine(p,a)&&open(a)).count();
                if(count>=limit)return "До "+limit+" активных записок. Сними старую в «Мои».";
                long seq=b.getLong("next")+1;b.putLong("next",seq);
                d.putString("id",Long.toString(seq));d.putString("buyer",uid(p));
                d.putString("by",who(p,d.getString("pen")));state(d,OPEN,Ledger.now()+life);
            }else{
                var old=checked(root,d,OPEN);if(old==null||old.getBoolean("funded")||!mine(p,old))return STALE;
                d.put("mail",mail(old).copy()); // Preserve replies that arrived during editing.
                for(String k:mail(d).getAllKeys())mail(d).getCompound(k).putBoolean("toGuest",true);
                state(d,OPEN,old.getLong("end"));
            }
            items.put(id(d),d);return null;
        });
        if(result!=null){edit(p,draft,result);return;}
        sent(p);view(p,id(d),"Записка на доске. Ответы видны только участникам.");
    }
    private static void close(ServerPlayer p,CompoundTag shown,int reason){
        String error=Ledger.update(root->{
            var a=checked(root,shown,OPEN);if(a==null||!mine(p,a))return STALE;
            finish(root,a,reason);return null;
        });
        browse(p,2,0,error==null?"Записка убрана из общего списка.":error);
    }
    static void view(ServerPlayer p,String key,String msg){
        var a=find(key);
        if(!visible(p,a)){reject(p,STALE);return;}
        int s=a.getInt("state");
        if(s==TAKEN||s==GOODS||s==DONE||s==FAILED){
            if(mine(p,a)&&a.getBoolean("buyerNew"))Ledger.update(root->{posts(root).getCompound(key).remove("buyerNew");return null;});
            BoardOrders.active(p,a,msg);return;
        }
        if(a.getBoolean("funded")&&s==OPEN){PublicOrder.display(p,a,msg);return;}
        boolean o=a.getBoolean("order"), own=mine(p,a);
        var u=new Page("letter",a.getString("title"),category(a)+" · "+a.getString("by")+" · "+status(a));
        u.panel(16,44,368,31);picture(u,a,23,51);
        u.text(46,50,334,o?a.getInt("cost")+" мон. за "+BoardOrders.goodsLabel(a):price(a),GREEN);
        u.text(46,62,334,o?"Аванс "+a.getInt("adv")+" · залог "+a.getInt("bond")+" · после подписи "+a.getInt("minutes")+" мин":
            a.contains("item")?"Образец · "+a.getString("label"):"Личная договорённость");
        u.wrap(18,81,362,3,a.getString("body"));
        u.wrap(18,116,362,3,o?own&&PublicOrder.possible(a)?"Договорись лично или внеси оплату первому поставщику без встречи. Пока деньги у тебя.":"Пока без резерва. Встретьтесь у доски. Проверяется только обычный товар без изменений.":"Встреча и оплата по договорённости. Образец не доказывает наличие вещи. Правдивость маршрута, услуги и обещания не проверяются.");
        if(own&&s==OPEN){
            u.button(16,153,119,20,"Править",()->edit(p,a.copy(),null));
            u.button(140,153,119,20,"Снять","Убрать с доски без сделки",()->close(p,a,REMOVED));
            if(PublicOrder.possible(a))u.primary(264,153,120,20,"Без встречи","Оставь сумму первому поставщику",()->PublicOrder.offer(p,a));
            else u.button(264,153,120,20,"Закрыть","Отметить выполненным и убрать в архив",()->close(p,a,CLOSED));
        }
        u.button(16,188,94,23,"К списку",()->open(p));
        if(o&&s==OPEN)u.button(114,188,117,23,"Условия",()->BoardOrders.terms(p,a,null,false,null));
        String text=own?"Ответы · "+mail(a).getAllKeys().size():mail(a).contains(uid(p))?"Переписка":"Ответить лично";
        u.primary(237,188,147,23,text,()->{
            if(own)inbox(p,key,0);
            else thread(p,key,uid(p),0,"",alias(a),null);
        });
        hint(u,msg,own?"В переписке можно назначить встречу.":"Можно ответить под псевдонимом прямо здесь.");
        u.show(p);
    }

    private static void inbox(ServerPlayer p,String key,int offset){
        var a=find(key);if(!visible(p,a)||!mine(p,a)){reject(p,STALE);return;}
        var m=mail(a);List<String> ids=new ArrayList<>(m.getAllKeys());
        ids.sort(Comparator.comparingLong((String k)->m.getCompound(k).getLong("time")).reversed());
        int page=Math.clamp(offset,0,Math.max(0,(ids.size()-1)/4));
        Page u=new Page("letter","Личные ответы",a.getString("title")+" · "+ids.size());
        if(ids.isEmpty()){
            u.icon(19,53,"minecraft:feather","Чернила в пути");
            u.wrap(44,55,324,4,"Пока тихо. Новые письма увидишь во вкладке «Мои». Можно оставить доску и вернуться позже.");
        }
        for(int i=0;i<4&&i+page*4<ids.size();i++){
            String guest=ids.get(i+page*4);var thread=m.getCompound(guest);int y=44+35*i;
            u.note(16,y,368,32,"personal");
            u.text(25,y+5,249,(thread.getBoolean("toBuyer")?"✦  ":"")+thread.getString("guest")+" · "+appointment(thread,true),GREEN);
            u.text(25,y+17,249,last(thread,true));
            u.button(279,y+5,99,22,"Письма",()->thread(p,key,guest,0,"","",null));
        }
        u.button(16,190,102,22,"К записке",()->view(p,key,null));
        u.button(122,190,90,22,"Обновить",()->inbox(p,key,0));
        u.button(232,190,40,22,"‹",page>0?()->inbox(p,key,page-1):null);
        u.text(287,197,49,(page+1)+" / "+Math.max(1,(ids.size()+3)/4));
        u.button(344,190,40,22,"›",(page+1)*4<ids.size()?()->inbox(p,key,page+1):null);
        u.hint("У каждого собеседника своё письмо. Ответ виден только двоим.");u.show(p);
    }

    private record Meeting(String place,int minutes){
        String invitation(){return place+" через "+minutes+" минут";}
    }
    private enum Reply { LETTER, ACCEPT, DECLINE }
    private static final List<Meeting> MEET=List.of(new Meeting("У доски",5),new Meeting("У Моржа",10),new Meeting("У бани",5),new Meeting("У шахты",10));
    static void thread(ServerPlayer p,String key,String guest,int offset,String writing,String pen,String msg){
        letter(p,key,guest,offset,writing,pen,msg,null);
    }
    private static void letter(ServerPlayer p,String key,String guest,int offset,String writing,String pen,String msg,Meeting plan){
        var a=find(key);boolean author=mine(p,a);
        if(!visible(p,a)||(!author&&!guest.equals(uid(p)))||guest.equals(a.getString("buyer"))){reject(p,STALE);return;}
        if(a.contains("worker")&&!guest.equals(a.getString("worker"))){
            reject(p,STALE);return;
        }
        var t=mail(a).getCompound(guest);boolean started=t.contains("guest");
        if(author&&!started){reject(p,STALE);return;}
        String seen=author?"toBuyer":"toGuest";
        if(t.getBoolean(seen))Ledger.update(root->{mail(posts(root).getCompound(key)).getCompound(guest).remove(seen);return null;});
        String other=author?t.getString("guest"):a.getString("by");
        String myself=author?a.getString("by"):started?t.getString("guest"):who(p,pen);
        Page u=new Page("letter","Письма · "+other,a.getString("title")+" · "+status(a));
        u.skin("mail");
        int size=t.getInt("size"), page=Math.clamp(offset,0,Math.max(0,(size-1)/2));
        if(!started){
            u.art(22,46,61,61,"envelope");
            u.wrap(94,53,275,5,"Письмо прочтёт только автор. Выбери подпись перед отправкой. Можно сразу предложить место встречи.");
        }
        for(int i=0;i<2&&page*2+i<size;i++){
            int n=page*2+i,y=44+35*i;var line=t.getCompound(""+n);
            boolean self=line.getBoolean("owner")==author;
            int x=self?34:16;
            u.note(x,y,350,33,self?"out":"in");
            long ago=Math.max(0,(Ledger.now()-line.getLong("when"))/1200);
            String stamp=(ago==0?"сейчас":ago+" мин назад");
            boolean pending=n==0&&t.getLong("meetAt")<=Ledger.now()&&!line.getBoolean("meetingReply");
            u.text(x+9,y+3,331,(self?"Я":other)+" · "+stamp+(pending?" · "+(self?"жду ответ":"твой ответ"):""),self?GREEN:RED);
            u.wrap(x+9,y+14,332,2,line.getString("txt"));
        }
        boolean canSend=!a.getBoolean("funded")&&(open(a)||a.getInt("state")==TAKEN);
        boolean meeting=t.getLong("meetAt")>Ledger.now();
        Meeting choice=meeting?null:plan;
        if(canSend){
            u.input(16,117,277,19,"say",writing,choice==null?"Напиши ответ":"Комментарий к приглашению",84);
            u.primary(296,117,88,19,choice==null?"Отправить":"Пригласить",()->send(p,a,guest,u.value("say"),pen,Reply.LETTER,choice));
            if(meeting){
                boolean agreed=t.getBoolean("agreed"),inviter=t.getBoolean("host")==author;
                u.note(16,139,218,19,"personal");
                u.text(24,145,207,appointment(t,author),agreed?GREEN:RED);
                if(!agreed&&!inviter)u.primary(237,139,61,19,"Буду",()->send(p,a,guest,u.value("say"),pen,Reply.ACCEPT,null));
                u.button(301,139,83,19,"Не приду","Отменить только встречу",()->send(p,a,guest,u.value("say"),pen,Reply.DECLINE,null));
            }else if(choice!=null){
                u.text(19,145,253,choice.invitation()+" · в активной игре",GREEN);
                u.button(278,139,106,19,"Убрать место",()->thread(p,key,guest,page,safe(u.value("say"),84),pen,null));
            }else for(int i=0;i<MEET.size();i++){
                var place=MEET.get(i);
                u.button(16+93*i,139,89,19,place.place+" · "+place.minutes+" мин","Предложить встречу с письмом",
                    ()->letter(p,key,guest,page,safe(u.value("say"),84),pen,null,place));
            }
        }
        if(!started)u.button(16,161,188,19,"От "+myself,"Переключить имя и псевдоним",
            ()->letter(p,key,guest,page,safe(u.value("say"),84),pen.isEmpty()?alias(a):"",null,choice));
        else u.text(17,166,183,"Моя подпись · "+myself);
        if(size>2){
            u.button(210,161,64,19,"Раньше",2*page+2<size?()->letter(p,key,guest,page+1,safe(u.value("say"),84),pen,null,choice):null);
            u.button(278,161,106,19,"Новые письма",page>0?()->letter(p,key,guest,page-1,safe(u.value("say"),84),pen,null,choice):null);
        }
        u.button(16,189,90,23,"Мои",()->browse(p,1,0,null));
        u.button(110,189,92,23,"Обновить",()->letter(p,key,guest,0,canSend?safe(u.value("say"),84):"",pen,null,choice));
        if(a.getBoolean("order")&&!a.getBoolean("funded")&&open(a)&&started)u.primary(206,189,178,23,author?"Оформить поставку":"Подписать условия",()->BoardOrders.terms(p,a,guest,false,null));
        else{
            u.button(206,189,author&&open(a)?83:178,23,"К записке",()->view(p,key,null));
            if(author&&open(a))u.button(293,189,91,23,"Все ответы",()->inbox(p,key,0));
        }
        hint(u,msg,!canSend?"Архив переписки":meeting?"Время активной игры. «Обновить» сверит часы. Явка на доверии.":
            a.getBoolean("order")&&!started?"Сначала напиши автору. Потом появится кнопка подписи.":"Предложи место встречи или просто отправь письмо.");
        u.show(p);
    }
    private static void send(ServerPlayer p,CompoundTag shown,String guest,String text,String pen,Reply reply,Meeting choice){
        String line=safe(text,84),key=id(shown);boolean author=mine(p,shown);
        boolean empty=reply==Reply.LETTER&&line.isBlank()&&choice==null;
        if(muted(p)||empty){
            letter(p,key,guest,0,line,pen,empty?"Впиши текст письма.":"Подожди пару секунд перед следующим письмом.",choice);return;
        }
        String error=Ledger.update(root->{
            int phase=shown.getInt("state");var a=checked(root,shown,phase);
            if(a==null||a.getBoolean("funded")||phase!=OPEN&&phase!=TAKEN||guest.equals(a.getString("buyer")))return STALE;
            if(phase==TAKEN&&!guest.equals(a.getString("worker")))return STALE;
            if(!author&&!guest.equals(uid(p)))return STALE;
            var inbox=child(a,"mail");
            if(author&&!inbox.contains(guest))return STALE;
            if(!inbox.contains(guest)&&inbox.size()>=24)return "Много откликов. Открой свою записку.";
            var t=child(inbox,guest);
            if(!t.contains("guest")){
                String title=who(p,pen);
                if(!pen.isEmpty()&&inbox.getAllKeys().stream().anyMatch(k->inbox.getCompound(k).getString("guest").equals(title)))
                    return "Такая подпись уже занята. Выбери другую.";
                t.putString("guest",title);
            }
            String sent=line;
            if(reply!=Reply.LETTER){
                var before=mail(shown).getCompound(guest);
                if(before.getInt("meeting")!=t.getInt("meeting")||t.getLong("meetAt")<=Ledger.now())return "Время встречи изменилось или уже прошло.";
                if(reply==Reply.ACCEPT){
                    if(t.getBoolean("host")==author||t.getBoolean("agreed"))return STALE;
                    t.putBoolean("agreed",true);sent="Буду на встрече.";
                }else{t.remove("meetAt");sent="Не приду. Отменяю встречу.";}
            }else if(choice!=null){
                var place=choice;
                if(!MEET.contains(place))return STALE;
                sent=place.invitation()+(line.isBlank()?"":" · "+line);
                if(t.getLong("meetAt")>Ledger.now())return "Встреча уже предложена. Сначала ответь на приглашение.";
                t.putLong("meetAt",Ledger.now()+1200L*place.minutes);t.putString("place",place.place);
                t.putBoolean("host",author);t.putBoolean("agreed",false);t.putInt("meeting",t.getInt("meeting")+1);
            }
            int size=Math.min(24,t.getInt("size")+1);
            for(int i=size-1;i>0;i--)t.put(""+i,t.getCompound(""+(i-1)));
            var note=new CompoundTag();
            note.putString("txt",sent);note.putBoolean("owner",author);note.putLong("when",Ledger.now());
            if(reply!=Reply.LETTER)note.putBoolean("meetingReply",true);
            t.put("0",note);t.putInt("size",size);t.putLong("time",Ledger.now());t.putBoolean(author?"toGuest":"toBuyer",true);
            return null;
        });
        if(error==null)sent(p);
        letter(p,key,guest,0,error==null&&reply==Reply.LETTER?"":line,pen,error==null?"Письмо передано. Новые ответы — в «Мои».":error,error==null?null:choice);
    }
}
