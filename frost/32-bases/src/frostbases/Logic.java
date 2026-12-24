package frostbases;

import net.minecraft.core.Direction;
import static frostbases.PowerType.*;
import static frostbases.EquipmentSeries.Signal.*;

/** The dial has two physical inputs, one directional output and a read-only wired
 * input from the local group. It has no target addresses and no door commands. */
final class Logic {
    static final int ANY=0, TWO=1, AND=2, OR=3, TIMER=4, HOLD=5, LATCHED=6, LOW_POWER=7, LOSS=8;
    static final String[] MODES={"С поста","Два датчика","А и Б","А или Б","Задержка","Продление","Память","Резерв","Обрыв"};
    final Station f;
    int inputs;
    long nextSound;
    boolean low;
    Logic(Station f){this.f=f;}
    void clear(){
        inputs=0;low=false;
        f.previous=false;f.started=-1;f.reset();
    }
    void reset(){clear();f.previous=true;f.n.sound(CONTACT);}
    private boolean pin(Direction side){
        var at=f.at.relative(side);
        if(!f.here(at) || RaidPolicy.held(f.level(),at) || f.service().reserved(at))return false;
        return f.level().getSignal(at,side)>0;
    }
    boolean reserve() {
        var c=f.n.circuit;
        if(!c.readable(f.n) || c.capacity==0){low=false;return false;}
        int trip=Rules.RESERVE.get();
        if(c.stored*100L<=c.capacity*(long)trip)low=true;
        else if(c.stored*100L>c.capacity*(trip+5L))low=false;
        return low;
    }
    void step(long t) {
        Direction front=f.n.front();
        boolean a=pin(front.getClockWise()),b=pin(front.getCounterClockWise());
        var desk=f.group.desk(f);
        int hits=SignalLine.hits(f);
        boolean silent=desk!=null && (!desk.live || desk.mode==3 || desk.mode==2);
        boolean signal=!silent && (desk==null?hits>0:desk.lit);
        inputs=(a?1:0)|(b?2:0)|(signal?4:0);
        boolean trigger=signal || a || b;
        boolean edge=trigger && !f.previous;
        boolean active=f.lit;
        f.damaged=false;
        if(f.mode==LOW_POWER){
            f.damaged=!f.n.circuit.readable(f.n) || f.n.circuit.capacity<=0;
            f.message="Нет своего резерва";
        }
        switch(f.mode){
            case ANY -> active=signal;
            case TWO -> active=!silent && hits>=2;
            case AND -> active=a && b;
            case OR -> active=a || b;
            case TIMER -> {
                if(edge && f.started<0 && f.until<=t)f.started=t+f.delay*20L;
                if(f.started>=0 && t>=f.started){f.started=-1;f.until=t+12;}
                active=f.until>t;
            }
            case HOLD -> {
                if(trigger)f.until=t+f.delay*20L;
                active=f.until>t;
            }
            case LATCHED -> {if(edge)active=true;}
            case LOW_POWER -> active=reserve();
            case LOSS -> active=desk!=null && (!desk.live || desk.damaged);
            default -> active=false;
        }
        if(active!=f.lit && t>=nextSound){
            f.n.sound(active?ON:CONTACT);nextSound=t+12;
        }
        f.severity=f.started>=0?4:active?1:0;
        if(active && !f.lit && f.mode==LOW_POWER){
            // Carry the physical trip on this edge even if the adjacent block's scheduled
            // redstone notification is coalesced with another neighbor update.
            var out=f.at.relative(front);
            if(f.here(out) && f.level().getBlockEntity(out) instanceof PowerNode device)
                trip(device,f.n);
        }
        f.lit=active;f.output(active?15:0);f.previous=trigger;
    }
    String status(){
        if(f.started>=0)return "Через "+Math.max(1,(f.started-f.level().getGameTime()+19)/20)+" с";
        return ((inputs&1)!=0?"А+ ":"А− ")+((inputs&2)!=0?"Б+ ":"Б− ")+(f.lit?"→ 15":"→ 0");
    }
    // A real, adjacent, same-installer thermal trip. Direction matters. It can only
    // unlatch the top switch, never energise a circuit or create a release from inside.
    private static void trip(PowerNode n,PowerNode other){
        if(!n.active || n.type()!=DISTRIBUTOR || (n.switches()&2)==0 || n.owner()==null || !n.livePort())return;
        if(other.front()==n.front() && other.livePort() && n.owner().equals(other.owner()) &&
            !ShelterService.forLevel(n.getLevel()).reserved(n.getBlockPos()))n.toggle(2);
    }
}
