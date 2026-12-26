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
    private boolean down,sampled;
    private long release;
    private String latch="",breaker="";
    private BlockPos thrown;
    Escape(Station f){this.f=f;}
    void idle(){
        sampled=false;release=0;thrown=null;
    }
    void save(CompoundTag t){t.putBoolean("tripped",down);}
    void load(CompoundTag t){down=t.getBoolean("tripped");if(f.delay<1 || f.delay>4)f.delay=2;}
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
        var n=adjacent(true);
        if(n==null)return "Сбоку нужна одна дверь";
        if(!n.access.powered())return "Подай ток на дверь";
        return "";
    }
    String status(){return down?"Рычаг внизу":"Готов к сбросу";}
    String display(){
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
            if(f.clock()<release){f.hint(actor,"Дождитесь конца импульса");return;}
            down=false;f.lit=false;f.previous=true;f.output(0);thrown=null;
            f.hint(actor,"Рычаг взведён · питание верните на щитке");
            f.n.sound(CONTACT);f.n.persist();return;
        }
        down=true;f.lit=true;release=f.service().store.until(Rules.TRIP_TICKS.get());
        f.output(15);f.n.sound(ESCAPE_TRIP);
        PowerNode door=adjacent(true);
        latch="Нет двери";
        if(door!=null){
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
        if(actor!=null)f.hint(actor,display());
        SignalLine.report(f,display());f.n.persist();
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
        if(f.mode==0)return;
        boolean hit=f.mode==1?SignalLine.request(f):SignalLine.hits(f)>=2;
        var desk=f.group.desk(f);
        if(desk!=null && (!desk.live || desk.mode==3 || desk.mode==2))hit=false;
        if(hit && sampled && !f.previous && !down)pull(null);
        f.previous=hit;sampled=true;
    }
}
