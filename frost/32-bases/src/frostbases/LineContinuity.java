package frostbases;

import java.lang.ref.WeakReference;
import java.util.ArrayList;

/** Dialogue remembers a working route, not a count that survived a save.
 * The actual siren, line journal, authority, relay and radio range are
 * owned by SignalLine. A missing chunk or deliberate switch is silent. */
final class LineContinuity {
    private final ArrayList<WeakReference<Station>> known=new ArrayList<>();
    private long checked,cutAt=-1,from;
    private int stable,back;
    private Station lost;
    private boolean reported;
    void reset(){
        known.clear();stable=back=0;cutAt=-1;reported=false;lost=null;
    }
    // Called at the physical cut, before rebuilding electrical components.
    static void severed(PowerNode wire){
        if(wire.circuit==null || wire.owner()==null)return;
        for(var f:wire.circuit.line.posts)
            if(f.continuity!=null && f.live && f.enabled && f.mode!=3 &&
               wire.owner().equals(f.n.owner()) && f.continuity.stable>=40)
                f.continuity.cutAt=f.level().getGameTime();
    }
    private static boolean same(Station d,Station r){
        return r!=null && !r.n.isRemoved() && d.n.getLevel()==r.n.getLevel() &&
            d.here(r.at) && r.n.active && r.channel==d.channel && r.enabled && r.n.owner()!=null &&
            r.n.owner().equals(d.n.owner()) && !d.service().reserved(r.at);
    }
    private boolean broken(Station d,Station r,long now){
        if(!same(d,r))return false;
        if(r.sabotaged())return true;
        if(r.wireless())return r.live && r.radio.status()==LocalRadio.NO_CARRIER;
        return cutAt>=0 && now>=cutAt && now-cutAt<=50 && !d.linked(r);
    }
    void update(Station d,long t,int good){
        if(t!=checked+1)reset();
        checked=t;
        if(d.mode==3 || d.expected==0 || d.jam || !d.live ||
           d.n.series()==EquipmentSeries.STANDARD || d.testUntil>t){
            reset();return;
        }
        if(lost!=null){
            if(!same(d,lost) || t-from>600){reset();return;}
            if(good>=d.expected && d.linked(lost) && lost.live && !lost.fault()){
                if(++back>=4){
                    if(reported && !d.lit)WorkshopBeat.operator(d,WorkshopBeat.Moment.FOUND);
                    reset();
                }
            }else{
                back=0;
                if(!reported && t-from>=23 && d.faultTicks>=24 && !d.lit && broken(d,lost,t)){
                    WorkshopBeat.operator(d,WorkshopBeat.Moment.LOST);
                    reported=true;
                }
            }
            return;
        }
        if(good<d.expected){
            if(stable>=40)for(var reference:known){
                var r=reference.get();
                if(r!=null && broken(d,r,t)){lost=r;from=t;break;}
            }
            stable=0;known.clear();return;
        }
        if(stable<40 && ++stable==40){
            for(var r:d.group.detectors){
                if(known.size()==64)break;
                if(d.linked(r) && r.live && r.enabled && !r.fault())known.add(new WeakReference<>(r));
            }
        }
    }
}
