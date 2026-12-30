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
    // Capabilities belong to immutable device types. A new component
    // receives a new line. All live/configuration tests stay per tick.
    private boolean radio,detectors,desks,logic,horns;
    void add(Station f){
        posts.add(f);
        if(f.type==LAST_SEAL)seals.add(f);
        radio|=f.radio!=null;
        detectors|=f.type.detector();
        desks|=f.type==PATROL;
        logic|=f.logic!=null;
        horns|=f.type==HORN;
    }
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
        if(radio)for(int i=0;i<posts.size();i++){
            var f=posts.get(i);
            if(f.wireless())f.radio.sample(time);
        }
    }
    void sense(long time){
        if(detectors)for(int i=0;i<posts.size();i++){
            var f=posts.get(i);
            if(f.live && f.group!=null && f.type.detector())Sensors.sample(f,time);
        }
    }
    void alert(long time){
        if(desks)for(int i=0;i<posts.size();i++){
            var f=posts.get(i);
            if(f.live && f.group!=null && f.type==PATROL)desk(f,time);
        }
    }
    void tick(long time) {
        if(posts.isEmpty())return;
        if(logic)for(int i=0;i<posts.size();i++){
            var f=posts.get(i);
            if(f.live && f.group!=null && f.logic!=null)f.logic.step(time);
        }
        for(int i=0;i<posts.size();i++) {
            var f=posts.get(i);
            if(f.water!=null)f.water.tick();
            if(f.sluice!=null)f.sluice.step();
            if(f.combat!=null)f.combat.step(time);
            if(f.trap!=null)f.trap.tick(time);
            if(f.tray!=null)f.tray.step(time);
            if(f.guest!=null && !f.enabled && Math.floorMod(time+f.at.hashCode(),20)==0)f.supply.indicate();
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
    record Reading(int connected,int healthy,int hits){}
    static Reading reading(Station f){
        if(f.group==null)return new Reading(0,0,0);
        int good=0,count=0,hits=0;
        var sensors=f.group.detectors;
        for(int i=0;i<sensors.size();i++){
            var detector=sensors.get(i);
            if(!f.linked(detector))continue;
            count++;
            if(detector.live && !detector.fault()){
                good++;
                if(detector.lit)hits++;
            }
        }
        return new Reading(count,good,hits);
    }
    static int count(Station f,boolean healthy) {
        if(f.group==null)return 0;
        int n=0;
        for(var detector:f.group.detectors)
            if(f.linked(detector) && (!healthy || detector.live && !detector.fault()))n++;
        return n;
    }
    static int hits(Station f) {
        if(f.group==null)return 0;
        int count=0;
        var sensors=f.group.detectors;
        for(int i=0;i<sensors.size();i++){
            var d=sensors.get(i);
            if(d.live && d.lit && !d.fault() && f.linked(d))count++;
        }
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
        if(!f.live || f.jam || f.group==null)return;
        for(var d:f.group.desks)if(d.live && !d.jam && f.linked(d))d.log(cause);
    }
    private void desk(Station f,long t) {
        if (f.mode==3 && f.serviceEnd<=f.clock()){f.mode(0);f.log("Сервис завершён");}
        boolean service=f.mode==3;
        // One consistent route check per detector. In particular a
        // radio endpoint does not need to resolve the same link three times.
        var reading=reading(f);
        int good=reading.healthy,count=reading.connected,hits=reading.hits;
        if(count>f.expected){f.expected=count;f.n.persist();}
        if(!service && good<f.expected)f.faultTicks=Math.min(60,f.faultTicks+1);
        else f.faultTicks=0;
        boolean jam=false;
        for(var n:f.group.posts)if(n.jam && f.linked(n)){jam=true;break;}
        boolean fault=f.faultTicks>=24 || jam;
        if(fault!=f.damaged){f.log(jam?"Помеха на линии":fault?"Нет связи с прибором":"Связь восстановлена");f.n.sound(fault?LINE_FAULT:LINE_LIVE);}
        f.damaged=fault;
        f.message=jam?"Помеха на линии":fault?"Линия · "+good+" из "+f.expected:"";
        boolean single=hits==1, confirmed=hits>=2;
        boolean trigger=!service && (confirmed || single && f.mode!=1);
        if(confirmed && f.lastReading<2) f.log("Два независимых сигнала");
        f.lastReading=hits;
        if(trigger && !f.previous) {
            f.alarmUntil=t+f.alarmSeconds()*20L;
            f.severity=confirmed?2:1;
            f.n.sound(f.mode==2?QUIET_TAP:SENSOR_TRIP);
            WorkshopEvents.alarm(f,confirmed);
        } else if(confirmed && f.alarmUntil>t) f.severity=2;
        f.previous=trigger;
        if(f.lit && f.alarmUntil<=t && !service && !f.jam && f.mode!=2)f.n.sound(WATCH_CLEAR);
        f.lit=f.alarmUntil>t && !service;
        if(f.lit || f.jam)f.testUntil=0; // A cancelled drill must never resume after a real alarm.
        if(!f.lit)f.severity=fault?3:f.testUntil>t?4:single?1:0;
        f.output(f.lit && f.mode!=2?15:0);
        f.continuity.update(f,t,good);
    }
    static boolean request(Station f) {
        Station d=f.group.desk(f);
        if(d!=null) return d.live && d.mode!=3 && d.mode!=2 && d.lit;
        return hits(f)>0;
    }
    static boolean freshBeam(Station f,long t){
        if(f.group==null)return false;
        var sensors=f.group.detectors;
        for(int i=0;i<sensors.size();i++){
            var d=sensors.get(i);
            if(d.type==BEAM && d.crossedAt==t && d.live && !d.fault() && f.linked(d))return true;
        }
        return false;
    }
    // Only the owner's lights on the same physical supply respond.
    // The evacuation pattern has higher priority and its own route.
    boolean warningLight(PowerNode lamp){
        if(!horns || lamp.owner()==null)return false;
        for(var f:posts)if(f.type==HORN && f.live && f.lit && !f.jam && f.severity!=5 &&
            f.n.active && lamp.owner().equals(f.n.owner()) && f.at.closerThan(lamp.getBlockPos(),20))return true;
        return false;
    }
    private void bell(Station f,long t) {
        int emergency=f.type==HORN?(f.wireless()?LocalRadio.emergency(f):alarm(f.n)):0;
        if(emergency>0){
            if((f.severity!=5 || t>=f.lastRing) && f.mode!=1){
                f.n.sound(EVACUATION);
                f.lastRing=t+(emergency==1?62:emergency==2?38:22);
            }
            f.lit=true;f.severity=5;f.previous=false;f.until=f.alarmUntil=0;
            f.hornDeadline=0;f.normalTail=false;
            f.acknowledged=false;f.strokeCount=0;
            return;
        }
        boolean input=f.input();
        if(f.type==BELL){
            // Passive door loop. One pull produces the full mechanical
            // triple stroke. A sustained contact cannot shake it forever.
            for(var sensor:f.group.detectors)
                if(sensor.type==TRIP && sensor.live && sensor.lit && !sensor.fault() && f.linked(sensor)){
                    input=true;break;
                }
            if(input && !f.previous)f.strike(t);
            f.previous=input;f.lit=input || t<f.until;f.severity=input?1:0;
            return;
        }
        var d=f.group.desk(f);
        boolean fromPost=d!=null && d.live && !d.jam && d.mode!=2 && d.mode!=3 &&
            d.lit && (f.mode!=2 || d.severity==2);
        // A button or standalone detector starts a timed cycle. A connected
        // desk supplies its own timer, so acknowledging it stops all horns.
        boolean contact=input || d==null && hits(f)>=(f.mode==2?2:1);
        // An adjacent post may power a neighbouring block at the same
        // instant. Do not start a second, uncancellable local timer.
        if(contact && !fromPost && !f.previous)f.alarmUntil=t+20L*f.alarmSeconds();
        f.previous=contact;
        boolean active=fromPost || t<f.alarmUntil;
        boolean drill=!active && d!=null && d.live && !d.jam && d.testUntil>t && !d.lit;
        if(!active && !drill || f.jam){
            // The audible tail is strictly cosmetic. It cannot extend the
            // desk timer, restore power or resume after manual cancellation.
            if(f.lit)f.normalTail=!f.jam && !f.acknowledged && f.mode!=1 &&
                f.hornDeadline>0 && t>=f.hornDeadline && (f.severity==1 || f.severity==2);
            f.hornDeadline=0;
            // A standalone horn has no desk to sound the all-clear.
            // A silenced head and a broken line must remain quiet.
            if(!f.jam && f.severity==1 && f.lit && !f.acknowledged && f.mode!=1)f.n.sound(WATCH_CLEAR);
            f.lit=false;f.severity=0;f.acknowledged=false;f.strokeCount=0;
            f.lastRing=f.ringingUntil=0;return;
        }
        f.normalTail=false;
        f.hornDeadline=drill?0:Math.max(f.alarmUntil,fromPost?d.alarmUntil:0);
        if(drill){
            if(f.severity!=4 && f.mode!=1)f.n.sound(DRILL_CALL);
            f.lit=true;f.severity=4;f.strokeCount=0;f.lastRing=t+40;
            return;
        }
        boolean fresh=!f.lit || f.severity==4 || f.severity==5;
        if(fresh){f.acknowledged=false;f.strokeCount=0;f.lastRing=t;}
        f.lit=true;f.severity=fromPost?2:1;
        if(f.mode==1 || f.acknowledged || t<f.lastRing)return;
        // Two calls followed by a longer breathing space. A renewed
        // sensor edge may extend the desk timer but never stacks voices.
        boolean answer=(f.strokeCount&1)!=0;
        long remaining=f.hornDeadline-t;
        // Never start half a phrase at the falling edge. A fresh edge
        // extending the clock during this gap may still fit a full call.
        if(remaining<(answer?42:36))return;
        f.strokeCount++;
        f.ringingUntil=t+(answer && f.n.series()==EquipmentSeries.DESPICABLE?40:
            answer?27:35);
        f.n.sound(answer?WATCH_ANSWER:WATCH_ALARM);
        f.lastRing=t+(answer?51:41);
    }
}
