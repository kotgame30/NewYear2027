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
    static String left(CompoundTag a){return remaining(a.getLong("end"));}
    static String remaining(long until){
        long secs=Math.max(0,(until-Ledger.now()+19)/20);
        return secs>=60?(secs+59)/60+" мин":secs+" с";
    }
    static boolean busy(CompoundTag root,ServerPlayer p){
        if(Ledger.pendingBoard(root,p.getUUID()))return true;
        var all=posts(root);
        for(String key:all.getAllKeys()){
            var a=all.getCompound(key); int s=a.getInt("state");
            if(s==TAKEN&&(mine(p,a)||worker(p,a))||s==GOODS&&mine(p,a))return true;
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
    private static String category(CompoundTag a){return a.getBoolean("order")?"Поставка":KINDS[a.getInt("kind")];}
    private static String price(CompoundTag a){
        if(a.getBoolean("order"))return a.getInt("qty")+" шт. за "+a.getInt("cost")+" мон.";
        return a.getString("quote").isBlank()?"Договоримся":a.getString("quote");
    }
    static void picture(Page u,CompoundTag a,int x,int y){
        String item=a.getString("item");
        if(item.isBlank())u.icon(x,y,"minecraft:"+PICTURES[a.getInt("kind")],category(a));
        else u.icon(x,y,item,a.getString("label")+(a.getBoolean("order")?" · без изменений":" · образец, без гарантии"));
    }
    static void hint(Page u,String message,String fallback){u.hint(message==null||message.isBlank()?fallback:message);}
    static void reject(ServerPlayer p,String message){browse(p,1,0,message);}
    public static void open(ServerPlayer p){browse(p,0,0,null);}
    private static void browse(ServerPlayer p,int mode,int offset,String message){
        var data=posts(Ledger.data());
        List<CompoundTag> list=new ArrayList<>();
        int unread=0,archived=0;
        for(String k:data.getAllKeys()){
            var a=data.getCompound(k);
            if(!visible(p,a))continue;
            boolean participant=mine(p,a)||worker(p,a)||mail(a).contains(uid(p));
            int state=a.getInt("state");
            if(participant&&fresh(p,a)){if(state>=DONE)archived++;else unread++;}
            if(mode==0?state==OPEN:participant&&((mode==2)==(state>=DONE)))list.add(a);
        }
        list.sort(Comparator.comparingLong((CompoundTag a)->a.getLong("changed")).reversed());
        if(mode==1)list.sort(Comparator.comparingInt(a->fresh(p,a)?0:a.getInt("state")>0?1:2));
        int pages=Math.max(1,(list.size()+3)/4), page=Math.clamp(offset,0,pages-1);
        String header=mode==0?"Объявления · "+list.size():mode==1?"Мои записки и отклики":"Завершённые договорённости";
        if(unread>0)header+="   ✦ Мои "+unread;
        if(archived>0)header+="   ✦ Архив "+archived;
        Page u=new Page("board","Торговая площадь",header);
        String[] tabs={"Все","Мои","Архив"};
        for(int i=0;i<3;i++){
            int t=i; Runnable click=()->browse(p,t,0,null); int x=16+i*51;
            if(mode==i)u.primary(x,43,49,19,tabs[i],"Обновить список",click);
            else u.button(x,43,49,19,tabs[i],click);
        }
        u.button(171,43,128,19,"Спрос поселения","Где сегодня заработать",()->Shops.summary(p));
        u.button(302,43,82,19,"Как торговать",()->help(p));
        if(list.isEmpty()){
            u.panel(16,69,368,108);
            u.icon(32,83,"minecraft:paper","Бумага для записки не нужна");
            u.text(58,86,310,mode==0?"Будь первым на площади":mode==1?"Здесь будут твои записки и ответы":"Пока здесь пусто",GREEN);
            u.wrap(32,106,335,5,mode==0?"За монетой загляни в «Спрос поселения». Свой товар, услугу или маршрут предложи в записке. Для закупки партии с проверкой выбери «Заказ».":mode==1?"Открой чужую записку, договорись о встрече или размести свою. Новые ответы останутся здесь.":"Закрытые записки и итог поставки увидят только участники. Сроки идут, пока игра не на паузе.");
        }
        for(int i=0;i<4&&i+page*4<list.size();i++){
            var a=list.get(i+page*4); int y=66+29*i;
            u.panel(16,y,368,27);
            picture(u,a,21,y+5);
            u.text(42,y+3,253,category(a)+" · "+a.getString("title"),GREEN);
            u.text(42,y+15,253,a.getString("by")+" · "+price(a)+" · "+status(a));
            String action=mine(p,a)&&a.getInt("state")==GOODS?"Забрать":
                worker(p,a)&&a.getInt("state")==TAKEN?"Сдать":fresh(p,a)?"✦ Ответ":"Открыть";
            Runnable see=()->view(p,id(a),null);
            if(fresh(p,a)||a.getInt("state")==GOODS)u.primary(300,y+4,79,19,action,see);
            else u.button(300,y+4,79,19,action,see);
        }
        u.primary(16,190,126,23,"+ Объявление","Разговор и встреча без списаний",()->compose(p,false));
        boolean available=BoardOrders.available();
        u.button(146,190,110,23,"+ Заказ",available?"Проверяемая поставка с оплатой":"Пока нет доступных товаров",available?()->compose(p,true):null);
        u.button(267,190,33,23,"‹",page>0?()->browse(p,mode,page-1,null):null);
        u.text(309,197,38,(page+1)+" / "+pages);
        u.button(351,190,33,23,"›",page+1<pages?()->browse(p,mode,page+1,null):null);
        hint(u,message,Ledger.pendingBoard(Ledger.data(),p.getUUID())
            ?"Ожидает возврат. Освободи место в кошельке или вещах и снова открой доску."
            :"«Мои» · ответы и заказы. Повторный выбор вкладки обновляет её.");
        u.show(p);
    }
    private static void help(ServerPlayer p){
        var u=new Page("letter","Первые шаги","Три способа договориться");
        u.text(20,46,360,"1   У продавцов",GREEN);
        u.wrap(20,60,357,2,"Открой спрос. Наведи на товар, чтобы узнать место. Собери партию и нажми Shift + ПКМ по продавцу.");
        u.text(20,86,360,"2   На доверии",GREEN);
        u.wrap(20,100,357,3,"Пример записки — «Обход башни за монету». Обсудите встречу в ответах и обменяйтесь лично. За маршрут и обещания отвечает автор.");
        u.text(20,135,360,"3   Заказ с проверкой",GREEN);
        u.wrap(20,149,357,4,"Выбери товар и условия. Исполнитель откликается. Встретьтесь у доски для подписи. Исполнитель сдаёт всю партию здесь, покупатель забирает её позже.");
        u.button(16,194,105,20,"К запискам",()->open(p));
        u.primary(218,194,166,20,"Спрос поселения",()->Shops.summary(p));
        u.hint("Секретные заметки не прикладываются к образцу.");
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
        var u=new Page("letter",newPost?(order?"Заказ партии":"Новая записка"):"Правка записки",
            order?"Деньги вносятся при личной подписи":"Без списаний · образец останется у тебя");
        if(order){
            u.panel(16,43,222,22);picture(u,d,19,46);
            u.text(40,50,189,d.getString("label")+" · обычный",GREEN);
            u.button(242,43,142,22,"Выбрать товар",()->{readFields(u,d);BoardOrders.goods(p,d);});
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
            u.button(183,129,201,19,attached?d.getString("label"):"Прикрепить образец","Показать только вид вещи. Без изъятия.",()->{readFields(u,d);samples(p,d);});
        }
        String pen=d.getString("pen");
        u.button(16,154,166,19,"От "+who(p,pen),newPost?"Переключить имя и псевдоним":"Подпись сохранена для собеседников",newPost?()->{
            readFields(u,d);d.putString("pen",pen.isEmpty()?alias(d):"");edit(p,d,null);
        }:null);
        u.text(190,159,192,newPost?"На "+life/1200+" мин · "+(pen.isEmpty()?"под именем":"под псевдонимом"):"Срок и подпись сохранятся");
        u.button(16,186,95,24,"Отмена",()->{if(newPost)open(p);else view(p,id(d),null);});
        u.primary(210,186,174,24,newPost?"Опубликовать":"Сохранить",()->{readFields(u,d);publish(p,d);});
        hint(u,msg,order?"1–"+maxPrice+" мон. Аванс входит в цену. Залог вносит исполнитель.":"Коснись подписи для псевдонима. Не пиши секретов в тексте.");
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
            u.icon(x+10,y+5,item,label);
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
        if(muted(p)){edit(p,draft,"Чернила ещё не высохли. Подожди пару секунд.");return;}
        var d=draft.copy();
        if(d.getBoolean("order")){
            String err=BoardOrders.validate(d);
            if(err!=null){edit(p,draft,err);return;}
            if(d.getString("title").isBlank())d.putString("title",d.getString("label")+" × "+d.getInt("qty"));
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
                var old=checked(root,d,OPEN);if(old==null||!mine(p,old))return STALE;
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
        boolean o=a.getBoolean("order"), own=mine(p,a);
        var u=new Page("letter",a.getString("title"),category(a)+" · "+a.getString("by")+" · "+status(a));
        u.panel(16,44,368,31);picture(u,a,23,51);
        u.text(46,50,334,o?a.getString("label")+" × "+a.getInt("qty")+" · за всю партию "+a.getInt("cost")+" мон.":price(a),GREEN);
        u.text(46,62,334,o?"Аванс "+a.getInt("adv")+" · залог "+a.getInt("bond")+" · после подписи "+a.getInt("minutes")+" мин":
            a.contains("item")?"Образец · "+a.getString("label"):"Личная договорённость");
        u.wrap(18,81,362,3,a.getString("body"));
        u.wrap(18,116,362,3,o?"Пока без резерва. Напиши автору и встреться у доски. Сервер проверит только обычный товар без изменений. Остальное на доверии.":"Встреча и оплата по договорённости. Образец не доказывает наличие вещи. Правдивость маршрута, услуги и обещания не проверяются.");
        if(own&&s==OPEN){
            u.button(16,153,119,20,"Править",()->edit(p,a.copy(),null));
            u.button(140,153,119,20,"Снять","Убрать с доски без сделки",()->close(p,a,REMOVED));
            u.button(264,153,120,20,"Закрыть","Отметить выполненным и убрать в архив",()->close(p,a,CLOSED));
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
            u.panel(16,y,368,32);
            u.text(22,y+5,251,(thread.getBoolean("toBuyer")?"✦  ":"")+thread.getString("guest"),GREEN);
            u.text(22,y+17,251,thread.getCompound("0").getString("txt"));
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
    private static final List<Meeting> MEET=List.of(new Meeting("У доски",5),new Meeting("У Моржа",10),new Meeting("У Йети",5));
    static void thread(ServerPlayer p,String key,String guest,int offset,String writing,String pen,String msg){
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
        int size=t.getInt("size"), page=Math.clamp(offset,0,Math.max(0,(size-1)/2));
        if(!started){
            u.panel(16,44,368,64);
            u.wrap(22,51,355,4,"Письмо прочтёт только автор. До первого ответа выбери подпись. Говорить о встрече можно здесь, без координат и общего чата.");
        }
        for(int i=0;i<2&&page*2+i<size;i++){
            int n=page*2+i,y=44+35*i;var letter=t.getCompound(""+n);
            boolean self=letter.getBoolean("owner")==author;
            u.panel(16,y,368,33);
            u.text(20,y+2,358,(self?"Я":other)+" · "+(Ledger.now()-letter.getLong("when"))/1200+" мин назад",self?GREEN:RED);
            u.wrap(20,y+13,357,2,letter.getString("txt"));
        }
        boolean canSend=open(a)||a.getInt("state")==TAKEN;
        boolean meeting=t.getLong("meetAt")>Ledger.now();
        if(canSend){
            u.input(16,117,277,19,"say",writing,meeting?"Напиши ответ":"Напиши ответ или выбери место внизу",84);
            u.primary(296,117,88,19,"Отправить",()->send(p,a,guest,u.value("say"),pen,Reply.LETTER));
            if(meeting){
                boolean agreed=t.getBoolean("agreed"),inviter=t.getBoolean("host")==author;
                String prefix=agreed?"Встреча":inviter?"Ждём ответ":"Приглашение";
                u.text(16,144,218,prefix+" · "+t.getString("place")+" · через "+remaining(t.getLong("meetAt")),agreed?GREEN:RED);
                if(!agreed&&!inviter)u.primary(237,139,61,18,"Буду",()->send(p,a,guest,u.value("say"),pen,Reply.ACCEPT));
                u.button(301,139,83,18,"Не приду","Отменить только встречу",()->send(p,a,guest,u.value("say"),pen,Reply.DECLINE));
            }else for(int i=0;i<MEET.size();i++){
                var place=MEET.get(i);
                u.button(16+124*i,139,120,18,place.place+" · "+place.minutes+" мин","Вставить приглашение в письмо",
                    ()->thread(p,key,guest,0,place.invitation(),pen,null));
            }
        }
        if(!started)u.button(16,161,188,19,"От "+myself,"Переключить имя и псевдоним",()->thread(p,key,guest,page,safe(u.value("say"),84),pen.isEmpty()?alias(a):"",null));
        else u.text(16,165,181,"Моя подпись · "+myself);
        if(size>2){
            u.button(210,161,64,19,"Раньше",2*page+2<size?()->thread(p,key,guest,page+1,safe(u.value("say"),84),pen,null):null);
            u.button(278,161,106,19,"Новые письма",page>0?()->thread(p,key,guest,page-1,safe(u.value("say"),84),pen,null):null);
        }
        u.button(16,189,90,23,"Назад",()->{if(author&&open(a))inbox(p,key,0);else view(p,key,null);});
        u.button(110,189,92,23,"Обновить",()->thread(p,key,guest,0,canSend?safe(u.value("say"),84):"",pen,null));
        if(a.getBoolean("order")&&open(a)&&started)u.primary(206,189,178,23,author?"Оформить поставку":"Подписать условия",()->BoardOrders.terms(p,a,guest,false,null));
        hint(u,msg,!canSend?"Архив переписки":meeting?"«Обновить» сверит время встречи. Явка на доверии.":
            a.getBoolean("order")&&!started?"Сначала напиши автору. Потом появится кнопка подписи.":"Выбери место и нажми «Отправить», чтобы пригласить на встречу.");
        u.show(p);
    }
    private static void send(ServerPlayer p,CompoundTag shown,String guest,String text,String pen,Reply reply){
        String line=safe(text,84),key=id(shown);boolean author=mine(p,shown);
        boolean empty=reply==Reply.LETTER&&line.isBlank();
        if(muted(p)||empty){
            thread(p,key,guest,0,line,pen,empty?"Впиши текст письма.":"Подожди пару секунд перед следующим письмом.");return;
        }
        String error=Ledger.update(root->{
            int phase=shown.getInt("state");var a=checked(root,shown,phase);
            if(a==null||phase!=OPEN&&phase!=TAKEN||guest.equals(a.getString("buyer")))return STALE;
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
            }else for(var place:MEET)if(place.invitation().equals(line)){
                if(t.getLong("meetAt")>Ledger.now())return "Встреча уже предложена. Сначала ответь на приглашение.";
                t.putLong("meetAt",Ledger.now()+1200L*place.minutes);t.putString("place",place.place);
                t.putBoolean("host",author);t.putBoolean("agreed",false);t.putInt("meeting",t.getInt("meeting")+1);
            }
            int size=Math.min(24,t.getInt("size")+1);
            for(int i=size-1;i>0;i--)t.put(""+i,t.getCompound(""+(i-1)));
            var note=new CompoundTag();
            note.putString("txt",sent);note.putBoolean("owner",author);note.putLong("when",Ledger.now());
            t.put("0",note);t.putInt("size",size);t.putLong("time",Ledger.now());t.putBoolean(author?"toGuest":"toBuyer",true);
            return null;
        });
        if(error==null)sent(p);
        thread(p,key,guest,0,error==null&&reply==Reply.LETTER?"":line,pen,error==null?"Письмо передано. Новые ответы — в «Мои».":error);
    }
}
