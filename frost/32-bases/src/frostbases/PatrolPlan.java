package frostbases;

import net.minecraft.nbt.CompoundTag;
import static frostbases.PowerType.*;

/** A private wiring ticket. Read on demand by the installer at the desk only.
 * One line, no coordinates, no foreign junctions, no simulated sensor event. */
final class PatrolPlan {
    private static final int EMPTY=0, READY=1, CHECK=2, ACTIVE=3;
    private static final class Row {
        int found,ready,active;
        String fault="",working="";
        void add(String reason,boolean on,String ok){
            found++;
            if(!reason.isBlank()){if(fault.isBlank())fault=reason;return;}
            if(working.isBlank() || on)working=ok;
            ready++;
            if(on)active++;
        }
        void put(CompoundTag t,int i,String absent){
            String line=found==0?absent:ready<found?fault:working;
            int state=found==0?EMPTY:active>0?ACTIVE:ready<found?CHECK:READY;
            put(t,i,state,found>1?ready+"/"+found+" · "+line:line);
        }
        static void put(CompoundTag t,int i,int state,String text){
            t.putString("part"+i,text);t.putInt("led"+i,state);
        }
    }
    private static String condition(Station n){
        if(!n.enabled)return "Включи прибор";
        if(!n.live)return "Нет питания";
        if(n.jam)return "Помеха на линии";
        if(n.damaged)return n.type==BEAM?"Проверь отражатель":n.type==TRIP?"Язычком к двери":"Проверь связь";
        return "";
    }
    private static String needs(Station f,Station d,int single,int sensors){
        if(f.mode!=single && f.mode!=single+1)return "Задай режим «Тревога»";
        if(f.group.desk(f)!=d)return "Убери второй пост";
        if(f.mode==single+1 && sensors<2)return "Нужны два датчика";
        return "";
    }
    // Only the owner on a readable circuit gets guidance about other
    // endpoints. Use the same contacts and radio group as the real alarm.
    static String feedback(Station f,byte[] lines){
        if(!f.enabled || !f.live || f.jam || f.group==null)return "";
        boolean red=f.type==SLUICE || f.type==DIFFUSER;
        if(f.type!=ESCAPE && f.type!=HORN && !red)return "";
        if(red && f.mode<2 || f.type==ESCAPE && (f.mode==0 || f.mode==3 || f.lit))return "";
        if(!f.wireless() && f.n.physical()==0)return "Для тревоги подведи кабель снизу или сзади";
        if(f.wireless() && !f.radio.ready())return "Проверь связь с радиопостом";
        var desk=f.group.desk(f);
        if(desk!=null){
            if(!desk.live)return "Верни питание посту охраны";
            if(desk.mode==3)return "На посту идёт обслуживание";
            if(desk.mode==2)return "Тихий пост · автоматика отключена";
        }
        boolean direct=(f.type==ESCAPE && f.mode==2) || red && f.mode==3;
        boolean two=direct || f.type==HORN && f.mode==2 || desk!=null && desk.mode==1;
        var source=direct || desk==null?f:desk;
        int available=SignalLine.count(source,true);
        if(available<(two?2:1)){
            if(SignalLine.count(source,false)>available)return "Проверь датчик и его питание";
            if(available>0)return "Для подтверждения нужен второй датчик";
            for(int i=0;i<8;i++)if(i!=f.channel && lines[i*4+1]>0)return "На линии "+(i+1)+" есть датчик · сверь номер";
            return "Подключи датчик на эту же линию";
        }
        return "";
    }
    static void read(Station post,CompoundTag t){
        t.putBoolean("plan",true);t.putInt("routeId",post.channel);
        var group=post.group;
        var grid=post.n.circuit;
        boolean present=group!=null && grid!=null && !grid.oversize && post.n.active;
        var sense=new Row();var horn=new Row();var gates=new Row();var mist=new Row();var water=new Row();
        int screens=0,lenses=0,paired=0,others=0;
        int healthy=present?SignalLine.count(post,true):0;
        if(present)for(var f:group.posts){
            if(!post.linked(f))continue;
            String reason=condition(f);
            if(f.type.detector()){
                sense.add(reason,f.lit,f.lit?"Есть сигнал":"Под наблюдением");
                if(reason.isEmpty() && SignalLine.hasRoute(f))paired++;
            } else if(f.type==PATROL && f!=post)others++;
            else if(f.type.camera() && reason.isEmpty())lenses++;
            else if(f.type==VIEWER && reason.isEmpty())screens++;
            else if(f.type==HORN){
                if(reason.isEmpty() && group.desk(f)!=post)reason="Убери второй пост";
                if(reason.isEmpty() && f.mode==2 && healthy<2)reason="Нужны два датчика";
                if(reason.isEmpty() && (post.mode==2 || post.mode==3))reason="Пост без тревоги";
                horn.add(reason,f.lit,f.lit?"Сигнал":f.mode==1?"Только свет":"Сирена готова");
            } else if(f.escape!=null){
                if(reason.isEmpty())reason=needs(f,post,1,healthy);
                if(reason.isEmpty())reason=f.escape.checkDoor();
                gates.add(reason,f.lit,"Закроет проход");
            } else if(f.still!=null){
                if(reason.isEmpty())reason=needs(f,post,2,healthy);
                if(reason.isEmpty() && f.charge<=0 && !f.lit)reason="Заправь колбу";
                if(reason.isEmpty() && !f.lit)reason=f.still.checkNozzle();
                mist.add(reason,f.lit,f.lit?f.status():f.still.stock());
            } else if(f.sluice!=null){
                if(reason.isEmpty())reason=needs(f,post,2,healthy);
                if(reason.isEmpty() && new Hydraulics.Rack(f).buckets()==0 && !f.sluice.busy())reason="Долей воду";
                water.add(reason,f.sluice.busy(),f.sluice.busy()?f.sluice.status():"Проверь зал тестером");
            }
        }
        sense.put(t,0,"Подключи датчик");
        horn.put(t,1,"Добавь рупор");
        gates.put(t,2,"Подключи рычаг");
        mist.put(t,3,"Можно добавить колбу");
        water.put(t,4,"Нет затвора на линии");
        Row.put(t,5,lenses==0 && screens==0?EMPTY:lenses==0 || screens==0 || paired==0?CHECK:READY,
            lenses==0?"Подключи камеру":screens==0?"Подключи экран":paired==0?"Сверь названия зон":paired+" → «По сигналу»");
        if(grid!=null && grid.readable(post.n)){
            int charge=grid.capacity>0?(int)(grid.stored*100L/grid.capacity):0;
            Row.put(t,6,grid.capacity==0?EMPTY:grid.stored==0 || grid.shortfall>0?CHECK:grid.balance<0?ACTIVE:READY,
                grid.capacity==0?"Подключи батарею":grid.stored==0?"Батарея пуста":
                (grid.stored>0 && charge==0?"<1":charge)+"% · "+(grid.shortfall>0?"перегрузка":grid.balance<0?"расход":grid.balance>0?"зарядка":"в запасе"));
        }else Row.put(t,6,EMPTY,"Сеть без показаний");
        String detail=!post.enabled?"Включи пост охраны":!post.live?post.n.diagnosis():
            post.jam?"Устрани помеху":others>0?"Два поста рядом. Раздели линии":
            post.mode==3?"Сервис · автоматика на паузе":post.mode==2?"Тихий пост · только наблюдение":
            healthy==0?"Проверь датчик, номер и провод":
            post.mode==1 && healthy<2?"Дома · нужен второй датчик":
            healthy<post.expected?"Потерян датчик · осмотри провод":
            post.lit?"Тревога · проверь вход":post.testUntil>post.level().getGameTime()?"Учения · только рупор":
            Rules.LINK.get()==0?"Проводная линия готова":"Проводная линия · до "+Rules.LINK.get()+" бл.";
        t.putString("brief",detail);
    }
}
