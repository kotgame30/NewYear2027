package fw.market;

import fw.market.guide.MarketBook.Row;
import fw.market.guide.MarketBook.State;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;

/** Public signpost at the physical noticeboard. The only spatial information in
 * the form is a quantised compass point and a walking band, never a pin, house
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
        return r<105?"У площади":r<455?"Прогулка":r<900?"Дальний путь":"За горизонтом";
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
        // 64 notches. North (-Z) is up. Do not query terrain or spawn an actor.
        int tick=Math.floorMod((int)Math.round(Math.atan2(dx,-dz)*32/Math.PI),64);
        var u=new Page("board","От площади",s.name);
        u.skin("bearings");
        var data=u.form();
        data.addProperty("site",s.id);
        data.addProperty("sign",s.sign);
        data.addProperty("task",s.task);
        data.addProperty("tick",tick);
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
        u.button(303,191,79,20,"Назад",back);
        u.show(p);
    }
}
