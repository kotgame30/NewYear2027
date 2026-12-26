package frostbases;

import java.util.*;
import static frostbases.PowerType.*;
import static frostbases.EquipmentSeries.Signal.*;

/** One bus per connected FE component. Channel and installer form an additional partition.
 * No global labels, no feedback from outputs into the detector phase. */
final class SignalLine {
    final List<Station> posts=new ArrayList<>();
    private record Route(UUID owner,int channel) {}
    static final class Group {
        final List<Station> posts=new ArrayList<>(), detectors=new ArrayList<>(), desks=new ArrayList<>(), lenses=new ArrayList<>();
        void add(Station f) {
            posts.add(f);f.group=this;
            if(f.type.detector())detectors.add(f);
            if(f.type==PATROL)desks.add(f);
            if(f.type.camera())lenses.add(f);
        }
        Station desk(Station f) {
            for(var p:desks)if(f.linked(p))return p;
            return null;
        }
    }
    private final List<Station> seals=new ArrayList<>();
    private Station ringing;
    private Base home;
    private int intensity;
    void add(Station f){posts.add(f);if(f.type==LAST_SEAL)seals.add(f);}
    int alarm(PowerNode n){
        if(ringing==null || !ringing.n.owner().equals(n.owner()) || !home.contains(n.getBlockPos()))return 0;
        if(n.station!=null && !n.station.linked(ringing))return 0;
        return intensity;
    }
    private void safety(){
        ringing=null;home=null;intensity=0;
        for(var f:seals)if(f.live && f.group!=null){
            LastSeal.step(f);
            int level=LastSeal.alert(f);
            if(level>0){ringing=f;intensity=level;home=f.service().store.at(f.at);}
        }
    }
    void connect() {
        if(posts.isEmpty())return;
        posts.sort(Comparator.comparingInt((Station p)->p.type.priority()).thenComparing(p->p.at));
        var groups=new HashMap<Route,Group>();
        for(var f:posts) {
            f.group=null;
            if(f.wireless()){new Group().add(f);continue;}
            if(f.n.owner()!=null)groups.computeIfAbsent(new Route(f.n.owner(),f.channel),k->new Group()).add(f);
        }
    }
    void stop(){for(var p:posts)p.stop();}
    // A wireless endpoint stays on its own power circuit. Sample all
    // endpoints before dispatching alarms, independent of chunk order.
    void prepare(long time){
        if(!seals.isEmpty())safety();
        for(var f:posts)if(f.wireless())f.radio.sample(time);
    }
    void sense(long time){
        for(var f:posts)if(f.live && f.group!=null && f.type.detector())Sensors.sample(f,time);
    }
    void alert(long time){
        for(var f:posts)if(f.live && f.group!=null && f.type==PATROL)desk(f,time);
    }
    void tick(long time) {
        if(posts.isEmpty())return;
        for(var f:posts)if(f.live && f.group!=null && f.logic!=null)f.logic.step(time);
        for(var f:posts) {
            if(f.water!=null)f.water.tick();
            if(f.sluice!=null)f.sluice.step();
            if(f.live && f.group!=null) {
                if(f.guard!=null)f.guard.step(time);
                if(f.board!=null)f.board.step(time);
                if(f.escape!=null)f.escape.step(time);
                if(f.still!=null)f.still.step(time);
                if(f.type==DISPATCH)Radio.send(f,time);
                if(f.type==PERISCOPE)f.advance(time);
                if(f.type.camera() || f.type==VIEWER) f.lit=f.testUntil>time && !f.jam;
                if(f.type==HORN || f.type==BELL) bell(f,time);
            }
            f.finish();
        }
    }
    static int count(Station f,boolean healthy) {
        if(f.group==null)return 0;
        int n=0;
        for(var detector:f.group.detectors)
            if(f.linked(detector) && (!healthy || detector.live && !detector.fault()))n++;
        return n;
    }
    static int hits(Station f) {
        int count=0;
        if(f.group!=null)for(var d:f.group.detectors)
            if(d.live && d.lit && !d.fault() && f.linked(d))count++;
        return count;
    }
    static boolean paired(Station sensor,Station lens){
        if(!sensor.linked(lens) || !lens.live || lens.jam)return false;
        if(!sensor.label.isBlank())return sensor.label.equalsIgnoreCase(lens.label);
        // A first camera works without two anvil names. Never guess on a
        // multi-camera link or silently retarget when another lens goes dark.
        return sensor.group.lenses.size()==1 && lens.label.isBlank();
    }
    static boolean hasRoute(Station sensor){
        for(var lens:sensor.group.lenses)if(paired(sensor,lens))return true;
        return false;
    }
    // A name pairs a sensor with a lens on an already authenticated local
    // circuit. Only the time of the rising edge exists. No frame or source ID.
    static void call(Station f,long t,String cause) {
        report(f,f.label.isEmpty()?cause:f.label+" · "+cause);
        if(f.group==null || !f.live || f.jam)return;
        var desk=f.group.desk(f);
        if(desk!=null && (!desk.live || desk.mode==3))return;
        for(var lens:f.group.lenses)
            if(paired(f,lens))lens.calledAt=t;
    }
    static void report(Station f,String cause) {
        if(f.group==null)return;
        for(var d:f.group.desks)if(d.live && f.linked(d))d.log(cause);
    }
    private void desk(Station f,long t) {
        if (f.mode==3 && f.serviceEnd<=f.clock()){f.mode(0);f.log("Сервис завершён");}
        boolean service=f.mode==3;
        int good=count(f,true), count=count(f,false);
        if(count>f.expected){f.expected=count;f.n.persist();}
        if(!service && good<f.expected)f.faultTicks=Math.min(60,f.faultTicks+1);
        else f.faultTicks=0;
        boolean jam=false;
        for(var n:f.group.posts)if(n.jam && f.linked(n)){jam=true;break;}
        boolean fault=f.faultTicks>=24 || jam;
        if(fault!=f.damaged){f.log(jam?"Помеха на линии":fault?"Нет связи с прибором":"Связь восстановлена");f.n.sound(fault?LINE_FAULT:LINE_LIVE);}
        f.damaged=fault;f.message=jam?"Помеха на линии":"Линия · "+good+" из "+f.expected;
        int hits=hits(f);
        boolean single=hits==1, confirmed=hits>=2;
        boolean trigger=!service && (confirmed || single && f.mode!=1);
        if(confirmed && f.lastReading<2) f.log("Два независимых сигнала");
        f.lastReading=hits;
        if(trigger && !f.previous) {
            f.alarmUntil=t+Rules.ALARM_HOLD.get()*20L;
            f.severity=confirmed?2:1;
            f.n.sound(f.mode==2?QUIET_TAP:SENSOR_TRIP);
        } else if(confirmed && f.alarmUntil>t) f.severity=2;
        f.previous=trigger;
        f.lit=f.alarmUntil>t && !service;
        if(!f.lit)f.severity=fault?3:f.testUntil>t?4:single?1:0;
        f.output(f.lit && f.mode!=2?15:0);
    }
    static boolean request(Station f) {
        Station d=f.group.desk(f);
        if(d!=null) return d.live && d.mode!=3 && d.mode!=2 && d.lit;
        return hits(f)>0;
    }
    static boolean freshBeam(Station f,long t){
        if(f.group==null)return false;
        for(var d:f.group.detectors)
            if(d.type==BEAM && d.crossedAt==t && d.live && !d.fault() && f.linked(d))return true;
        return false;
    }
    private void bell(Station f,long t) {
        int emergency=f.type==HORN?(f.wireless()?LocalRadio.emergency(f):alarm(f.n)):0;
        if(emergency>0){
            if(t>=f.lastRing && f.mode!=1){
                f.n.sound(EVACUATION);
                f.lastRing=t+(emergency==1?62:emergency==2?38:22);
            }
            f.lit=true;f.severity=5;f.previous=false;f.until=0;
            return;
        }
        boolean input=f.input(), alert=false, drill=false;
        if(f.type==BELL){
            // Passive door loop. It has no FE requirement or radio receiver.
            for(var sensor:f.group.detectors)
                if(sensor.type==TRIP && sensor.live && sensor.lit && !sensor.fault() && f.linked(sensor)){
                    alert=true;break;
                }
        } else if(f.type==HORN){
            var d=f.group.desk(f);
            if(d!=null) {
                drill=d.live && d.testUntil>t && !d.lit;
                alert=d.live && d.mode!=2 && d.mode!=3 && d.lit && (f.mode!=2 || d.severity==2);
            } else alert=hits(f)>=(f.mode==2?2:1);
        }
        boolean on=input||alert||drill;
        if(on && !f.previous && t>=f.lastRing){
            if(f.type==BELL)f.strike(t);
            else{
                f.until=t+44;
                f.lastRing=t+64;
                if(f.mode!=1) f.n.sound(drill?DRILL_CALL:WATCH_ALARM);
            }
        }
        f.previous=on;
        f.lit=on || t<f.until;
        f.severity=drill?4:alert?2:input?1:0;
    }
}
