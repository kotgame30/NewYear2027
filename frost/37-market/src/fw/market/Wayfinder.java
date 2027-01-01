package fw.market;

import fw.market.guide.MarketBook.Row;
import fw.market.guide.MarketBook.State;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;

/** Public signpost at the physical noticeboard. The only spatial information in
 * the form is an azimuth and a walking band, never a pin, house
 * position, entity lookup, journey schedule, hidden site or personal marker. */
final class Wayfinder {
    private Wayfinder(){}
    private record Stop(String id,String name,String sign,String task,String example){}
    private static final List<Stop> STOPS=List.of(
        new Stop("grinch","Гринч","Почта","Сорви ленту. Выигрыш можно забрать сразу.","rods"),
        new Stop("sable","Соболь","Ателье","Примерь рюкзак. Потом выбери цвет.","quartz"),
        new Stop("beaver","Бобёр","Шахта","Тяни вручную. С углём поднимешь весь груз.","burner"),
        new Stop("crow","Ворон","Башня","На столе меняют блеск и торгуют слухами.","quartz"),
        new Stop("yeti","Йети","Баня","Поддай пару. Вдвоём топить дешевле.","wart"),
        new Stop("walrus","Морж","Пристань","Под красным поплавком прячется сундук.","sand")
    );
    private static boolean open(Stop stop){
        return SiteBook.here(stop.id)!=null&&SiteBook.visible(stop.id);
    }
    static boolean available(){
        return Market.noticeAnchor()!=null&&SiteBook.visible("board")&&STOPS.stream().anyMatch(Wayfinder::open);
    }
    private static String band(int dx,int dz){
        double r=Math.hypot(dx,dz);
        return r<105?"У площади":r<455?"Прогулка":r<900?"Дальний путь":r<1500?"0,9–1,5 км":r<2000?"1,5–2 км":r<2500?"2–2,5 км":r<3000?"2,5–3 км":"от 3 км";
    }
    private static int score(Row row,Stop s,String hand){
        if(!row.route().id().startsWith(s.id+".w07_")||row.route().coins()
                ||row.state()!=State.REPEAT&&row.state()!=State.ALLOWANCE)return 0;
        return (row.route().cost().icon().equals(hand)?20:0)
            +(row.route().id().endsWith("_"+s.example)?3:1);
    }
    static void show(ServerPlayer p,String key,Runnable back){
        if(!Page.atBoard(p))return;
        if(!available()){back.run();return;}
        BlockPos here=Market.noticeAnchor();
        var rows=MarketSources.current(p);
        String hand=BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).toString();
        Stop selected=null;int best=-1;
        for(var s:STOPS){
            if(!open(s))continue;
            if(s.id.equals(key)){selected=s;break;}
            int rating=rows.stream().mapToInt(r->score(r,s,hand)).max().orElse(0);
            if(selected==null||rating>=20&&rating>best){best=rating;selected=s;}
        }
        if(selected==null){back.run();return;}
        Stop s=selected;
        BlockPos there=SiteBook.here(s.id).anchor();
        int dx=there.getX()-here.getX(),dz=there.getZ()-here.getZ();
        // Centres of the two registered blocks. No player offset or chunk load.
        var bearing=BoardBearing.to(dx,dz);
        var u=new Page("board","От площади",s.name);
        u.skin("bearings");
        var data=u.form();
        data.addProperty("site",s.id);
        data.addProperty("sign",s.sign);
        data.addProperty("task",s.task);
        data.addProperty("bearing",bearing.degrees());
        data.addProperty("band",band(dx,dz));
        rows.stream().filter(r->score(r,s,hand)>0)
            .max(Comparator.comparingInt(r->score(r,s,hand))).ifPresent(row->{
                var a=row.route().cost();var b=row.route().result();
                data.addProperty("in",a.icon());data.addProperty("qty",a.qty());
                data.addProperty("out",b.icon());data.addProperty("get",b.qty());
                if(row.state()==State.ALLOWANCE)data.addProperty("left",row.left());
            });
        for(int i=0;i<STOPS.size();i++){
            var dest=STOPS.get(i);
            Runnable change=open(dest)?()->show(p,dest.id,back):null;
            int y=38+25*i;
            if(dest==s)u.primary(300,y,85,23,dest.name,dest.sign,change);
            else u.button(300,y,85,23,dest.name,change!=null?dest.sign:"Пока закрыто",change);
        }
        PocketLetters.pocket(p,u,s.id,()->show(p,s.id,back));
        u.button(164,200,60,20,"Фома",Journey.linked()?"Остановки, посадка и торговля у Гелика":"Торговая стоянка",
            ()->foma(p,()->show(p,s.id,back)));
        u.button(227,200,60,20,"Походы","4 публичных подхода и 8 ориентиров. Направления от доски",
            ()->trails(p,false,()->show(p,s.id,back)));
        u.button(303,191,79,20,"Назад",back);
        u.show(p);
    }

    // Only the person standing at the board receives the rough description.
    // The azimuth is measured from the real board, never from a roaming player.
    private static final String[] WINDS={
        "Север","Север, чуть правее","Север, правее","СВ, ближе к северу",
        "Северо-восток","СВ, ближе к востоку","Восток, левее","Восток, чуть левее",
        "Восток","Восток, чуть правее","Восток, правее","ЮВ, ближе к востоку",
        "Юго-восток","ЮВ, ближе к югу","Юг, левее","Юг, чуть левее",
        "Юг","Юг, чуть правее","Юг, правее","ЮЗ, ближе к югу",
        "Юго-запад","ЮЗ, ближе к западу","Запад, левее","Запад, чуть левее",
        "Запад","Запад, чуть правее","Запад, правее","СЗ, ближе к западу",
        "Северо-запад","СЗ, ближе к северу","Север, левее","Север, чуть левее"
    };
    private static String sector(BlockPos origin,int x,int z){
        double dx=(double)x-origin.getX(),dz=(double)z-origin.getZ();
        double distance=Math.hypot(dx,dz);
        if(distance<128)return "У площади";
        int wind=Math.floorMod((int)Math.round(Math.atan2(dx,-dz)*16/Math.PI),32);
        String band=distance<500?"до 500 м":distance<1000?"0,5–1 км":
            distance<1500?"1–1,5 км":distance<2000?"1,5–2 км":
            distance<2500?"2–2,5 км":distance<3000?"2,5–3 км":"от 3 км";
        return WINDS[wind]+" · "+band;
    }
    private static String parkingBearing(BlockPos origin,BlockPos there){
        double dx=(double)there.getX()-origin.getX(),dz=(double)there.getZ()-origin.getZ();
        double distance=Math.hypot(dx,dz);
        int wind=Math.floorMod((int)Math.round(Math.atan2(dx,-dz)*16/Math.PI),32);
        String band=distance<50?"до 50 блоков":distance<100?"50–100 блоков":
            distance<200?"100–200 блоков":distance<400?"200–400 блоков":
            distance<800?"400–800 блоков":"свыше 800 блоков";
        return WINDS[wind]+" · "+band;
    }
    private static void foma(ServerPlayer p,Runnable back){
        if(!Page.atBoard(p)||!SiteBook.visible("board"))return;
        BlockPos at=Market.noticeAnchor();if(at==null)return;
        var u=new Page("letter","Фома","Торговля у Гелика");
        u.text(20,43,360,"Где купить и продать",0x255543);
        if(Journey.linked()){
            var gate=Journey.bay(0).pos();
            int metres=(int)(Math.round(Math.sqrt(at.distSqr(gate))/10)*10);
            u.text(20,62,360,"Первая остановка · "+RoadLine.NAMES.getFirst(),0x853c2a);
            u.text(20,75,360,"От доски "+sector(at,gate.getX(),gate.getZ())+" · около "+metres+" м");
            u.wrap(20,94,360,3,"Нажми на колокол и жди у навеса. Товар — у багажника. Для поездки открой пассажирскую дверь, выбери остановку и пристегнись.");
            u.text(20,132,360,"Разъезд   ·   Гараж Доминика   ·   Мыс Фонарей   ·   Шахта",0x255543);
            u.wrap(20,150,360,3,"Можно подсесть в пути. Присядь на обочине лицом к машине с пустой рукой. Дай Фоме место затормозить.");
        }else if(Journey.enabled()){
            u.wrap(20,66,360,5,"Рейс действует. На обочине присядь лицом к Гелику и освободи основную руку. Посадка зависит от обстановки.");
        }else{
            BlockPos stop=Parking.publicStop();
            u.text(20,64,360,"Поездок и вызова машины сейчас нет.",0x5e4937);
            if(stop!=null){
                u.text(20,83,360,"От этой доски: "+parkingBearing(at,stop),0x255543);
                u.wrap(20,104,360,5,"Ищи чёрный Гелик на открытой площадке. Подойди к Фоме с пустой рукой и открой торговлю. Стоянка может смениться; перед выходом обнови направление.");
            }else{
                u.wrap(20,83,360,5,"Стоянка пока недоступна. Не жди у столба: торговля с остальными жителями открыта. Проверь эту страницу позже.");
            }
        }
        // The paired public poles come from the validated native crossing, not a proposal or hardcoded coordinate.
        java.util.List<BlockPos> poles=java.util.List.of();
        try{poles=Semaphore.publicPoles();}catch(NoSuchMethodError ignored){} // older local test JAR: no guidance, fail closed
        if(poles.size()==2){
            String first=sector(at,poles.get(0).getX(),poles.get(0).getZ()),second=sector(at,poles.get(1).getX(),poles.get(1).getZ());
            u.text(20,151,360,"Переправа: ищи два столба",0x255543);
            u.text(20,164,360,(first.equals(second)?"Оба столба: ":"Первый столб: ")+first);
            if(!first.equals(second))u.text(20,177,360,"Второй столб: "+second);
        }
        u.button(20,193,113,21,"Назад",back);
        u.primary(139,193,125,21,"Обновить",()->foma(p,back));
        u.show(p);
    }
    private static void trails(ServerPlayer p, boolean places, Runnable back){
        if(!Page.atBoard(p) || !SiteBook.visible("board"))return;
        BlockPos at=Market.noticeAnchor();
        if(at==null)return;
        var u=new Page("letter", places?"Ориентиры":"Походы","Направления от доски");
        if(places){
            u.text(20,43,360,"Куда смотреть с площади",0x255543);
            // FW17_LANDMARKS
            survey(u,at,0,"Излучина подо льдом",1608,-952);
            survey(u,at,1,"Северный перевал",1896,-3656);
            survey(u,at,2,"Таёжное седло",424,-2872);
            survey(u,at,3,"Голубые торосы",-200,-1976);
            survey(u,at,4,"Ледовое поле",1032,-904);
            survey(u,at,5,"Южная круча",1224,360);
            survey(u,at,6,"Каменная пустошь",3032,-472);
            survey(u,at,7,"Каштановая высота",3208,-1656);
            // FW17_END
        }else{
            // Approximate headings for the four public approaches in Fjord.
            trip(u,at,0,"Театр под снегом",-429,-3308,"Ищи кассу у входа в театр.");
            trip(u,at,1,"Синий дозор",3856,-64,"Ориентируйся по заставе над оврагом.");
            trip(u,at,2,"Оранжерея последнего света",2168,-2783,"Осмотри возвышенности. Ищи теплицу.");
            trip(u,at,3,"Белый лес",166,862,"Ищи голубые огни на восточном склоне.");
            u.wrap(20,166,360,2,Journey.enabled()?"Увидишь Гелик — присядь на обочине лицом к машине. Держи основную руку пустой.":"Поездок Фомы сейчас нет. Открой «Фома» на экране мастерских: там направление к торговой стоянке.",0x5e4937);
        }
        u.button(16,193,113,21,"К мастерским",back);
        u.primary(139,193,125,21,places?"Походы":"Ориентиры",()->trails(p,!places,back));
        u.hint("Курс от площади, не GPS. Доставка: книга смерти → Гараж (Y по умолчанию).");
        u.show(p);
    }
    private static void survey(Page u,BlockPos at,int row,String name,int x,int z){
        int y=61+row*15;
        u.text(20,y,140,name,0x265647);
        u.text(164,y,218,sector(at,x,z));
    }
    private static void trip(Page u,BlockPos at,int row,String name,int x,int z,String note){
        int y=43+row*30;
        u.text(20,y,179,name,0x265647);
        u.text(203,y,179,sector(at,x,z));
        u.text(20,y+12,361,note);
    }
}
