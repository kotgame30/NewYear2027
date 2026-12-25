package frostbases;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import static frostbases.PowerType.*;

/** Short range point-to-point data only. An installed board selects a
 * particular dispatch serial. No block addresses are stored or sent, no
 * FE, inventories, guest rights or redstone power cross the radio link. */
final class LocalRadio {
    static final int EMPTY=0,UNBOUND=1,MISSING=2,NO_POWER=3,NO_CARRIER=4,ACTIVE=5,AT_LIMIT=6;
    private final Station endpoint;
    private UUID selected;
    private Station hub;
    private int state;
    private boolean clear;
    private long review;
    LocalRadio(Station endpoint){this.endpoint=endpoint;}
    boolean fitted(){return state!=EMPTY;}
    int status(){return state;}
    // An engraving helps tell two nearby dispatches apart. Never used as
    // an address or permission. Selection and validation use the full UUID.
    static int plate(UUID id){return id==null?0:1000+Math.floorMod(id.hashCode(),9000);}
    int plate(){return plate(selected);}
    int distance(){return hub==null?0:(int)Math.ceil(Math.sqrt(endpoint.at.distSqr(hub.at)));}
    boolean ready(){return state==ACTIVE && hub!=null && hub.live && hub.n.active && !hub.jam &&
        !endpoint.jam && endpoint.live && hub.group==endpoint.group && hub.serial.equals(selected) &&
        hub.n.grid!=null && hub.n.grid==endpoint.n.grid && hub.n.grid.current() && !hub.n.isRemoved();}
    static int radius(Station hub){return Rules.LOCAL_RANGE.get()+(hub.n.mast()?Rules.LOCAL_BOOST.get():0);}
    // A unit outside the perimeter may watch the approach. This never grants
    // a radio shortcut into a different player's protected region.
    private static boolean site(Station f){
        var service=f.service();
        if(service==null || !f.n.active || f.n.isRemoved() || f.n.circuit==null || f.n.circuit.oversize ||
            f.n.owner()==null || service.reserved(f.at) || !f.n.livePort())return false;
        var home=service.store.at(f.at);
        return home==null || !home.detached() && home.owner().equals(f.n.owner());
    }
    private boolean owns(Station tower){
        return tower!=null && tower.type==DISPATCH && tower.channel==endpoint.channel &&
            endpoint.n.owner()!=null && endpoint.n.owner().equals(tower.n.owner()) &&
            tower.n.grid==endpoint.n.grid && endpoint.at.closerThan(tower.at,radius(tower)+.01);
    }
    // A deliberate press cycles through matching hubs in a stable order.
    // Once selected, losing power cannot cause a takeover by a different hub.
    boolean tune(){
        var n=endpoint.n;
        if(!fitted() || n.grid==null || !site(endpoint))return false;
        List<Station> available=new ArrayList<>();
        n.grid.local(endpoint.at,Rules.LOCAL_RANGE.get()+Rules.LOCAL_BOOST.get(),512,other->{
            if(other.type()==DISPATCH && owns(other.station) && site(other.station))available.add(other.station);
        });
        if(available.isEmpty())return false;
        available.sort(Comparator.comparingDouble((Station f)->endpoint.at.distSqr(f.at)).thenComparing(f->f.at));
        int next=0;
        for(int i=0;i<available.size();i++)if(available.get(i).serial.equals(selected))next=(i+1)%available.size();
        selected=available.get(next).serial;invalidate();return true;
    }
    void install(){state=UNBOUND;if(!tune())invalidate();}
    void remove(){state=EMPTY;selected=null;invalidate();}
    private void invalidate(){
        hub=null;endpoint.group=null;clear=false;review=0;
        if(fitted())state=selected==null?UNBOUND:MISSING;
        if(endpoint.n.grid!=null)endpoint.n.grid.dirty();
        endpoint.n.persist();
    }
    void save(CompoundTag t){
        if(!fitted())return;
        t.putBoolean("radioCard",true);
        if(selected!=null)t.putUUID("stationLink",selected);
    }
    void load(CompoundTag t){
        selected=t.hasUUID("stationLink")?t.getUUID("stationLink"):null;
        state=t.getBoolean("radioCard")?(selected==null?UNBOUND:MISSING):EMPTY;
        hub=null;clear=false;review=0;
    }
    static void link(List<PowerCircuit> circuits){
        Map<UUID,Station> bySerial=new HashMap<>();
        Set<UUID> duplicate=new HashSet<>();
        List<LocalRadio> cards=new ArrayList<>();
        for(var c:circuits)for(var f:c.line.posts){
            if(f.type==DISPATCH){
                f.subscribers=0;
                if(!c.oversize && f.group!=null && bySerial.putIfAbsent(f.serial,f)!=null)duplicate.add(f.serial);
            }
            if(f.wireless()){
                var card=f.radio;
                card.hub=null;card.clear=false;card.review=0;
                card.state=card.selected==null?UNBOUND:MISSING;
                if(!c.oversize && card.selected!=null)cards.add(card);
            }
        }
        cards.sort(Comparator.comparing(card->card.endpoint.at));
        for(var card:cards){
            var hub=bySerial.get(card.selected);
            if(duplicate.contains(card.selected) || !card.owns(hub))continue;
            if(hub.subscribers>=Rules.LOCAL_PORTS.get()){card.state=AT_LIMIT;continue;}
            card.hub=hub;hub.subscribers++;
            hub.group.add(card.endpoint);
        }
    }

    /** All FE allocations finish before any signal is sampled. Re-check
     * the two actual radios before issuing a pulse, image or horn request. */
    void sample(long time){
        if(!fitted() || hub==null)return;
        if(!owns(hub) || !site(endpoint) || !site(hub)){state=MISSING;return;}
        if(!hub.live || !endpoint.live){state=NO_POWER;return;}
        if(time>=review || time+12<review){
            review=time+10;
            int range=radius(hub);
            clear=Radio.path(endpoint.level(),Vec3.atCenterOf(hub.at),Vec3.atCenterOf(endpoint.at),range)<=range;
        }
        state=clear && !hub.jam && !endpoint.jam?ACTIVE:NO_CARRIER;
    }
    static boolean linked(Station a,Station b){
        if(!a.wireless())return b.wireless() && linked(b,a);
        var left=a.radio;
        if(!left.ready())return false;
        Station receiver=b;
        if(b.wireless()){
            if(!b.radio.ready())return false;
            receiver=b.radio.hub;
        }
        return left.hub.n.circuit==receiver.n.circuit && left.hub.at.closerThan(receiver.at,Rules.LINK.get()+.01);
    }
    static int emergency(Station horn){
        var link=horn.radio;
        return link!=null && link.ready()?link.hub.n.circuit.line.alarm(horn.n):0;
    }
}
