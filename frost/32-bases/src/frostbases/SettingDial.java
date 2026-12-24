package frostbases;

import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import static frostbases.PowerType.*;

/** Direct positions on the three existing dials. A draft lives only in the
 * screen. Nothing changes until the owner commits one bounded button ID. */
public final class SettingDial {
    public static final int FUNCTION=50, LINE=62, SECONDS=70, END=76;
    private static final int[] TIMES={1,2,3,5,8,15};
    private SettingDial(){}
    public static int size(PowerType type,int selector){
        if(!type.station() || type==LAST_SEAL || type==NOTICES || type==MOTH)return 0;
        return switch(selector){
            case FUNCTION -> Station.choices(type).length;
            case LINE -> Station.ZONES.length;
            case SECONDS -> type==ESCAPE?4:type==SEQUENCER?TIMES.length:0;
            default -> 0;
        };
    }
    public static String label(PowerType type,int selector,int i){
        if(i<0 || i>=size(type,selector))return "";
        return switch(selector){
            case FUNCTION -> Station.choices(type)[i];
            case LINE -> (i+1)+" · "+Station.ZONES[i];
            case SECONDS -> type==ESCAPE?Escape.CUT[i+1]:TIMES[i]+" с";
            default -> "";
        };
    }
    static int index(PowerType type,int delay){
        if(type==ESCAPE)return delay-1;
        for(int i=0;i<TIMES.length;i++)if(TIMES[i]==delay)return i;
        return -1;
    }
    /** Count only installed peers the owner could already reach on this
     * private segment. Skip unreadable, stale, mixed or over-limit grids.
     * No ownership data, names, inventories or coordinates leave the server. */
    static void survey(Station f,CompoundTag out){
        out.putInt("dialLine",f.channel);
        out.putInt("dialTime",index(f.type,f.delay));
        var bus=f.n.circuit;
        if(bus==null || !bus.readable(f.n) || f.n.grid==null || !f.n.grid.current() || !f.n.active)return;
        byte[] meters=new byte[32];
        for(var peer:bus.line.posts){
            if(peer==f || peer.group==null || !peer.n.active || peer.n.circuit!=bus ||
               !Objects.equals(f.n.owner(),peer.n.owner()) || !f.at.closerThan(peer.at,Rules.LINK.get()+.01))continue;
            int k=4*peer.channel;
            if(meters[k]<127)meters[k]++;
            int j=peer.type.detector()?1:peer.type==PATROL?2:peer.type.camera()?3:0;
            if(j>0 && meters[k+j]<127)meters[k+j]++;
        }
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
