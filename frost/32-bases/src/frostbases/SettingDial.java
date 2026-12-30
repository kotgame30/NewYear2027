package frostbases;

import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import static frostbases.PowerType.*;

/** Direct positions on the three existing dials. A draft lives only in the
 * screen. Nothing changes until the owner commits one bounded button ID. */
public final class SettingDial {
    public static final int FUNCTION=50, LINE=62, SECONDS=70, END=76;
    private static final int[] TIMES={1,2,3,5,8,15}, ALERT={6,12,18,30,45,60};
    private static boolean alarm(PowerType type){return type==HORN || type==PATROL;}
    private SettingDial(){}
    public static int size(PowerType type,int selector){
        if(!type.station() || type.airway() || type==LAST_SEAL || type==NOTICES || type==MOTH)return 0;
        return switch(selector){
            case FUNCTION -> Station.choices(type).length;
            case LINE -> Station.ZONES.length;
            case SECONDS -> alarm(type)?ALERT.length:type==ESCAPE?4:type==SEQUENCER?TIMES.length:0;
            default -> 0;
        };
    }
    public static String label(PowerType type,int selector,int i){
        if(i<0 || i>=size(type,selector))return "";
        return switch(selector){
            case FUNCTION -> Station.choices(type)[i];
            case LINE -> (i+1)+" · "+Station.ZONES[i];
            case SECONDS -> alarm(type)?ALERT[i]+" с":type==ESCAPE?Escape.CUT[i+1]:TIMES[i]+" с";
            default -> "";
        };
    }
    static int index(PowerType type,int delay){
        if(type==ESCAPE)return delay-1;
        int[] values=alarm(type)?ALERT:TIMES;
        for(int i=0;i<values.length;i++)if(values[i]==delay)return i;
        return -1;
    }
    private static void count(byte[] meters,Station peer){
        int k=4*peer.channel;
        if(meters[k]<127)meters[k]++;
        int j=peer.type.detector()?1:peer.type==PATROL?2:peer.type.camera()?3:0;
        if(j>0 && meters[k+j]<127)meters[k+j]++;
    }
    static boolean labelable(PowerType type){
        return type!=LAST_SEAL && type!=NOTICES && type!=MOTH && type!=VIEWER && !type.hydraulic() && !type.airway();
    }
    /** Count the private wire segment, plus radio peers actually reaching
     * this channel. Never scan nearby homes or advertise their feed names. */
    static void survey(Station f,CompoundTag out){
        out.putInt("dialLine",f.channel);
        out.putInt("dialTime",index(f.type,alarm(f.type)?f.alarmSeconds():f.delay));
        if(labelable(f.type))out.putString("plate",f.label);
        var bus=f.n.circuit;
        if(bus==null || !bus.readable(f.n) || f.n.grid==null || !f.n.grid.current() || !f.n.active)return;
        byte[] meters=new byte[32];
        if(!f.wireless())for(var peer:bus.line.posts){
            if(peer==f || peer.group==null || !peer.n.active || peer.wireless() || !f.wired(peer) ||
                !Objects.equals(f.n.owner(),peer.n.owner()))continue;
            count(meters,peer);
        }
        // A named area is a convenient selection on a video console, never
        // a credential. Use at most four distinct presets from live links.
        int pairs=0,peers=0;
        var names=new java.util.TreeMap<String,Double>(String.CASE_INSENSITIVE_ORDER);
        if(f.group!=null)for(var peer:f.group.posts){
            if(peer==f || !f.linked(peer))continue;
            if(f.wireless() || peer.wireless())count(meters,peer);
            if(!peer.live || peer.jam ||
                !(f.type.camera() && peer.type.detector() || f.type.detector() && peer.type.camera()))continue;
            peers++;
            if(f.live && !f.jam && (f.type.camera()?SignalLine.paired(peer,f):SignalLine.paired(f,peer)))pairs++;
            if(peer.label.isBlank())continue;
            names.merge(peer.label,f.at.distSqr(peer.at),Math::min);
        }
        if(f.type.detector() || f.type.camera()){out.putInt("routes",pairs);out.putInt("partners",peers);}
        // Prefer the nearest detector, then a stable alphabetical tie-breaker.
        var closest=names.entrySet().stream().sorted(java.util.Map.Entry.comparingByValue())
            .limit(4).map(java.util.Map.Entry::getKey).toList();
        for(int i=0;i<closest.size();i++)out.putString("match"+i,closest.get(i));
        if(f.wireless())out.putString("rf",f.radio.ready()?"Радиосвязь с постом":"Нет связи с постом");
        var hint=PatrolPlan.feedback(f,meters);
        if(!hint.isBlank())out.putString("lineHint",hint);
        out.putByteArray("dialPeers",meters);
    }
    // Called only after StationMenu has rechecked owner, reach and active view.
    static boolean commit(Station f,int action){
        int kind=action<LINE?FUNCTION:action<SECONDS?LINE:SECONDS;
        int idx=action-kind;
        if(idx<0 || idx>=size(f.type,kind) || f.sluice!=null && f.sluice.busy())return false;
        switch(kind){
            case FUNCTION -> {
                if(idx==f.mode || size(f.type,FUNCTION)<=1)return false;
                f.mode(idx);
            }
            case LINE -> {
                if(idx==f.channel)return false;
                f.changeChannel(idx);
                f.n.sound(EquipmentSeries.Signal.CONTACT);
            }
            case SECONDS -> {
                if(alarm(f.type)){
                    var clock=f.alarmClock();
                    if(f.alarmSeconds()==ALERT[idx] || clock!=f && (!f.linked(clock) ||
                        !f.wired(clock) || !clock.n.livePort() || clock.service().reserved(clock.at)))return false;
                    clock.alarmSpan=ALERT[idx];
                    clock.n.persist();
                    f.n.sound(EquipmentSeries.Signal.CONTACT);
                    return true;
                }
                if(idx==index(f.type,f.delay))return false;
                if(f.escape!=null)f.delay=idx+1;
                else{
                    if(f.logic==null || !(f.logic.passage() || f.mode==Logic.HOLD || f.mode==Logic.TIMER))return false;
                    if(f.logic.passage())f.logic.clear();
                    f.delay=TIMES[idx];
                }
                f.n.sound(EquipmentSeries.Signal.CONTACT);
            }
            default -> {return false;}
        }
        return true;
    }
}
