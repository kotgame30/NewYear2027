package frostbases;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import static frostbases.EquipmentSeries.Signal.*;
import static frostbases.PowerType.*;

/** A pull is physically local and one-way. Returning the handle does not open a
 * gate or re-energise cut cables, even if a different device now occupies the space. */
final class Escape {
    static final String[] CUT={"","Левый","Верх","Правый","Не резать"};
    private final Station f;
    static final int WASH=3;
    private boolean rinsing;
    private long ordered;
    private boolean sameLine(Station device){
        return device!=f && (device.type==BLOWER || device.still!=null) && device.n.grid==f.n.grid &&
            device.level()==f.level() && device.n.circuit==f.n.circuit && !f.wireless() && !device.wireless() &&
            device.linked(f) && device.n.livePort() && AirRoute.same(f,device.at);
    }
    // A held handle is an interlock, not a radio command or timed restart.
    // Replacing a device can never energise it. Returning the handle does
    // not restore an order to spray, a reversed shaft or a cut feeder.
    static boolean flushing(Station device){
        if(device.group==null || device.n.circuit==null || !device.n.active)return false;
        for(var peer:device.group.posts)if(peer.escape!=null && peer.escape.down && peer.escape.rinsing &&
            peer.live && !peer.jam && peer.n.livePort() && peer.escape.sameLine(device))return true;
        return false;
    }
    private String wash(){
        rinsing=true;ordered=f.clock();
        boolean fan=false,shaft=false,flask=false;
        for(var peer:f.group.posts)if(sameLine(peer)){
            if(peer.still!=null){flask=true;peer.still.closeForWash();}
            else {
                fan=true;peer.air.exhaust();
                shaft|=peer.air.checkShaft();
            }
        }
        if(shaft)return "Промывка · проверь вал Create и направление тяги";
        if(fan)return "Промывка · проверь тягу у решётки";
        return flask?"Выпуск колб закрыт":"Промывка · нет приборов на линии";
    }
    void read(CompoundTag t,boolean owner){
        if(!owner || f.mode!=WASH && !rinsing)return;
        int fans=0,turns=0,clear=0,stills=0;
        boolean shaft=false;
        if(f.group!=null && f.n.livePort())for(var peer:f.group.posts)if(sameLine(peer)){
            if(peer.still!=null){stills++;continue;}
            fans++;
            if(peer.air.pulling())turns++;
            if(peer.air.clearSince(ordered))clear++;
            if(peer.air.checkShaft())shaft=true;
        }
        t.putBoolean("washing",down && rinsing);
        t.putInt("washFans",fans);t.putInt("washTurns",turns);t.putInt("washClosed",stills);
        t.putBoolean("washed",down && rinsing && fans>0 && clear==fans);
        String condition=fans==0?stills==0?"Нет приборов на этой линии":rinsing?"Выпуск колб закрыт":"Колб "+stills+" · вытяжки нет":
            !down?"Моторов "+fans+" · колб "+stills:
            !rinsing?"Сначала подними рычаг":
            shaft?"Проверь обороты вала Create":
            turns<fans?"Тяга "+turns+"/"+fans+" · проверь ток и заслонки":
            clear<fans?"Идёт вытяжка · чисто "+clear+"/"+fans:"У решёток чисто · проверь путь";
        t.putString("stock",condition);
        String hint=down && rinsing?
            "Для возврата подними рукоять. Подать смесь снова можно только новой командой.":
            "Потяни рукоять. Колбы закроются, машины на этой линии получат команду на вытяжку.";
        if(shaft && down)hint="Проверь, крутится ли вал Create на вытяжку. После очистки подними рукоять.";
        if(fans==0 && stills==0)hint="Соедини проводом с тяговой машиной или колбой. Выбери у них ту же линию.";
        if(f.delay!=4 && adjacent(false)!=null)
            hint+=down?" Проверь питание ветки на щитке.":" Рычаг также отключит выбранную ветку щитка.";
        t.putString("washTip",hint);
    }
    private boolean down,sampled;
    private long release;
    private String latch="",breaker="";
    private BlockPos thrown;
    Escape(Station f){this.f=f;}
    void idle(){
        sampled=false;release=0;thrown=null;
    }
    void save(CompoundTag t){t.putBoolean("tripped",down);t.putBoolean("rinsing",down && rinsing);}
    void load(CompoundTag t){
        down=t.getBoolean("tripped");rinsing=down && t.getBoolean("rinsing");ordered=0;
        if(f.delay<1 || f.delay>4)f.delay=2;
    }
    void next(){
        f.delay=f.delay%4+1;
        f.n.sound(CONTACT);
    }
    private PowerNode side(Direction side,boolean door){
        BlockPos at=f.at.relative(side);
        if(!f.here(at) || f.service().reserved(at) || RaidPolicy.held(f.level(),at))return null;
        PowerNode n=door?GateBlock.root(f.level(),at):f.level().getBlockEntity(at) instanceof PowerNode x?x:null;
        if(n==null || (door?!n.type().door():n.type()!=DISTRIBUTOR) || f.n.owner()==null || !f.n.owner().equals(n.owner()) ||
            !f.here(n.getBlockPos()) || f.service().store.at(n.getBlockPos())!=f.service().store.at(f.at) ||
            !n.active || !n.complete(f.level()) || !n.livePort())return null;
        return n;
    }
    private PowerNode adjacent(boolean door){
        var a=side(f.n.front().getClockWise(),door);
        var b=side(f.n.front().getCounterClockWise(),door);
        // Never guess if the installation is ambiguous.
        return a==null?b:b==null?a:null;
    }
    String checkDoor(){
        if(down)return "Верни рычаг вверх";
        if(f.mode==WASH)return "";
        var n=adjacent(true);
        if(n==null)return "Сбоку нужна одна дверь";
        if(!n.access.powered())return "Подай ток на дверь";
        return "";
    }
    String status(){
        if(rinsing)return "Идёт промывка";
        return down?"Рычаг внизу":f.mode==WASH?"Готов к промывке":"Готов к сбросу";
    }
    String display(){
        if(rinsing)return "Промывка · подача закрыта";
        if(!down && f.mode==WASH)return "Подача не заблокирована";
        if(down)return breaker.isEmpty()?"Проверьте щиток вручную":breaker+" · "+latch;
        String cut=f.delay==4?"Без отсечки":adjacent(false)==null?"Проверьте щиток":"Щиток · "+CUT[f.delay];
        return cut+(adjacent(true)==null?" / дверь не найдена":" / есть дверь");
    }
    void pull(ServerPlayer actor){
        if(!f.enabled || !f.live || !f.n.livePort() || f.group==null || f.service().reserved(f.at)){
            if(actor!=null)f.hint(actor,"Нет связи с рычагом");
            return;
        }
        if(down){
            if(actor==null)return;
            if(f.clock()<release){f.hint(actor,"Подними рукоять через "+((release-f.clock()+19)/20)+" с");return;}
            var panel=f.delay==4?null:adjacent(false);
            boolean off=panel!=null && (panel.switches()&(1<<(f.delay-1)))==0;
            boolean washed=rinsing;
            down=false;rinsing=false;ordered=0;f.lit=false;f.previous=true;f.output(0);thrown=null;
            f.hint(actor,off?"Рычаг взведён · проверь ветку на щитке":
                washed?"Промывка снята · для подачи нужна новая команда":"Рычаг снова взведён");
            f.n.sound(CONTACT);f.n.persist();return;
        }
        String washNote=null;
        if(f.mode==WASH){
            if(actor==null || !f.owner(actor) || !f.service().player(actor) || f.jam || !AirRoute.same(f,f.at)){
                if(actor!=null)f.hint(actor,"Нет связи с линией промывки");
                return;
            }
            washNote=wash();
        }
        down=true;f.lit=true;release=f.service().store.until(Rules.TRIP_TICKS.get());
        f.output(15);f.n.sound(ESCAPE_TRIP);
        PowerNode door=adjacent(true);
        latch="Нет двери";
        if(rinsing){
            latch=door!=null && door.type()==HATCH?"Ручной выход":"Проверь выход";
        }else if(door!=null){
            if(!door.access.powered())latch="Замок без тока";
            else if(!door.access.isOpen())latch="Закрыто";
            else if(door.access.closing() || door.access.setBy(false,false,actor)){
                thrown=door.getBlockPos();latch="Закрывается";
            } else latch="Проход занят";
        }
        PowerNode cutoff=adjacent(false);
        if(f.delay==4)breaker="Без отсечки";
        else if(cutoff==null)breaker="Нет щитка";
        else {
            if((cutoff.switches()&(1<<(f.delay-1)))!=0)cutoff.toggle(f.delay);
            breaker=CUT[f.delay]+" снят";
        }
        String extra=rinsing && cutoff!=null && f.delay!=4?" · "+breaker:"";
        if(actor!=null)f.hint(actor,(washNote!=null?washNote:display())+extra);
        SignalLine.report(f,display()+extra);f.n.persist();
    }
    void step(long t){
        if(down && thrown!=null){
            var n=adjacent(true);
            if(n==null || !n.getBlockPos().equals(thrown)){latch="Нет двери";thrown=null;}
            else if(!n.access.isOpen()){latch="Закрыто";thrown=null;}
            else if(!n.access.closing()){latch="Проход занят";thrown=null;}
        }
        f.lit=down;
        f.severity=down?2:0;
        f.output(down && f.clock()<release?15:0);
        if(f.mode==0 || f.mode==WASH)return;
        boolean hit=f.mode==1?SignalLine.request(f):SignalLine.hits(f)>=2;
        var desk=f.group.desk(f);
        if(desk!=null && (!desk.live || desk.mode==3 || desk.mode==2))hit=false;
        if(hit && sampled && !f.previous && !down)pull(null);
        f.previous=hit;sampled=true;
    }
}
