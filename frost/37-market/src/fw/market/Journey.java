package fw.market;

import java.io.IOException;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import static fw.market.Course.Risk.*;

/** One route clock per market, independent of the number of people tracking the entity.
 * Only the presentation is unloaded. No tickets or chunk-generation calls along the route. */
final class Journey {
    enum Phase { PARKED, NOTICE, BOARDING, ROAD, SETTLE, TRANSFER }
    record District(String key,String name,String first,String second,boolean ice,Course path,Course alternate,boolean ferry){
        String title(int i){
            if(!ferry)return i==0?first:second;
            // Another move of a workshop need not interrupt the drive in progress.
            return i==0?landmark(path,0,"yeti","Баня Йети",first)
                       :landmark(path,1,"walrus","Пристань Моржа",second);
        }
    }
    private static final List<District> districts=new ArrayList<>();
    private int district,legs;
    private long idleAt;
    private boolean urgent;
    // Not persisted. Occupants and their consent only exist for this live car.
    private long lastCall;
    private boolean sealing;
    private double pullIn=-1;
    private long paused,haltUntil;
    private boolean hailed;
    private boolean rollingIn,braked;
    private boolean starting;
    private UUID caller;
    private static void register(String id,String name,String a,String b,boolean ice)throws IOException{
        var book=SiteBook.current;
        var path=book==null?Course.read(id):book.road("foma."+id);
        if(path==null)return;
        var f=SiteBook.moved("foma."+id);
        // Keep the original shoulder wherever the exact surveyed route was moved.
        var passing=path.bypass();
        if(f!=null){
            passing=f.design().equals(SitePlan.VERSION)?book.paths.get(f.id()).bypass():null;
            if(passing!=null)passing=passing.place(f);
        }
        boolean ferry=f!=null&&(f.design().equals("inlet")||f.design().equals("file-inlet"));
        if(ferry){
            name="Ледовая переправа";ice=true;
            a="Западный мыс";b="Ледяная коса";
        }
        int link=RoadLine.index(f);
        if(link>=0){
            name=RoadLine.TRIPS.get(link);ice=false;
            a=RoadLine.NAMES.get(link);b=RoadLine.NAMES.get(link+1);
        }
        districts.add(new District(id,name,a,b,ice,path,passing,ferry));
    }
    private static String landmark(Course path,int i,String role,String label,String fallback){
        var site=SiteBook.moved(role);
        return site!=null&&site.anchor().closerThan(path.stops.get(i).pos(),74)?label:fallback;
    }
    private void use(int index){
        district=index;
        var area=districts.get(index);
        course=area.path;bypass=area.alternate;
        Parking.sites.clear();Parking.sites.addAll(course.stops);
    }
    static boolean iceStop(Parking.Site site){
        // On moved routes SiteCheck surveyed the ice and the water below.
        // Recheck both at arrival, independently of the district speed profile.
        return enabled()&&course.stops.contains(site)&&(run.area().ice||SiteBook.moved("foma."+run.area().key)!=null);
    }
    // Each neighbouring pair shares the same physical stop and yaw. A turn
    // changes only the next centreline. The wheels still have to cover it all.
    private final LineCalls calls=new LineCalls();
    private boolean linked;
    static boolean linked(){return run!=null&&run.linked;}
    static int origin(){return run.district+run.stop;}
    static int nextBay(){return run.district+1-run.stop;}
    static Parking.Site bay(int n){
        if(!linked()||n<0||n>RoadLine.LAST)return null;
        return districts.get(Math.min(n,RoadLine.LAST-1)).path.stops.get(n==RoadLine.LAST?1:0);
    }
    private boolean committed(Foma f){
        return phase!=Phase.PARKED||urgent||f!=null&&(f.ridePass.booked()||f.guard.evacuating());
    }
    private boolean fixed(Foma f){
        return committed(f)||calls.priority(origin(),now())&&calls.first(origin(),now())!=origin();
    }
    private void face(Foma f,int node,int direction){
        if(node==0)direction=1;
        if(node==RoadLine.LAST)direction=-1;
        int section=direction>0?node:node-1;
        int at=direction>0?0:1;
        if(district==section&&stop==at)return;
        var shared=course.stops.get(stop);
        if(!shared.equals(districts.get(section).path.stops.get(at)))
            throw new IllegalStateException("Attempt to change sections away from the shared stop");
        use(section);stop=at;
        road=course;distance=road.start(stop);
        if(f!=null)f.align(shared);
    }
    static boolean choose(Foma f,int from,int end){
        if(!linked()||f!=Foma.live||from!=origin()||end<0||end>RoadLine.LAST||end==from||!accepting())return false;
        int dir=Integer.signum(end-from);
        if(dir!=nextBay()-from){
            if(run.fixed(f))return false;
            run.face(f,from,dir);
            run.record();Ledger.background();
        }
        f.itinerary(from,nextBay(),true,run.calls.first(origin(),run.now())>=0);
        return true;
    }
    private boolean readyHere(Foma f){
        return f!=null&&phase==Phase.PARKED&&!f.dispute.down&&!Dispute.closed()&&
            !f.guard.unsafe()&&!f.guard.evacuating()&&doorsAvailable();
    }
    private long exchange;
    private static int places(Foma f){
        var car=Gelik.cabin(f);
        int n=0;
        if(car!=null)for(int slot=1;slot<=3;slot++)if(car.freeSeat(slot))n++;
        return n;
    }
    private void dispatch(ServerLevel w,Foma f){
        int at=origin();
        boolean wait=calls.pending(at,now())&&readyHere(f);
        if(wait&&places(f)==0){
            var car=Gelik.cabin(f);
            if(car!=null&&f.ridePass.unready(car)&&!car.enteringPassenger()){
                if(exchange==0)exchange=now()+120;
                exchange=Math.max(exchange,f.ridePass.answerBy());
                if(now()>=exchange)f.ridePass.makeRoom(car);
            }else exchange=0;
        }else exchange=0;
        if(wait&&places(f)>0){
            exchange=0;
            calls.arrived(at,now());
            long hold=now()+calls.hold(now());
            idleAt=Math.max(idleAt,hold);
            until=Math.max(until,hold);
            Dispatch.docked(w,at);
            record();Ledger.background();
        }
        int first=calls.first(origin(),now());
        if(!committed(f)){
            int desired=first>=0&&first!=at?Integer.signum(first-at):nextBay()-at;
            face(f,at,calls.free(at,desired,now()));
        }
    }
    private void settle(Foma f,int at,boolean failed){
        int step=stop==0?1:-1;
        int node=district+at;
        legs++;start(at);
        if(failed)until=now()+Math.min(1500,stopTicks);
        if(f!=null){
            if(!linked||failed)f.ridePass.clear();else f.ridePass.arrived(node);
        }
        if(linked){
            calls.travel(district,failed,now());
            int first=calls.first(node,now());
            if(failed)step=-step;
            if(first>=0&&first!=node&&!failed&&(f==null||!f.ridePass.booked()))
                step=Integer.signum(first-node);
            if(f==null||!f.ridePass.booked())step=calls.free(node,step,now());
            face(null,node,step);
        }
        if(f!=null){
            f.guard.reset();f.rideState(12,failed);f.dock(course.stops.get(stop));f.voice.dock(f);Gelik.offerExit(f);
        }
        record();Ledger.background();
    }
    record Call(boolean waiting,boolean here,boolean boarding,boolean trade,boolean riders,
                boolean delay,boolean danger,int seats,int next,int seconds){}
    static Call request(ServerLevel w,int node,boolean push){
        if(!linked()||node<0||node>RoadLine.LAST)return null;
        Foma f=Foma.live;
        int seats=places(f);
        boolean docked=origin()==node&&run.readyHere(f);
        boolean boarding=!docked&&origin()==node&&f!=null&&newEntry()&&!f.guard.unsafe()&&
            (run.phase==Phase.NOTICE||run.phase==Phase.BOARDING);
        boolean danger=Dispute.closed()||f!=null&&(f.dispute.down||f.guard.evacuating()||f.guard.unsafe());
        boolean sale=f!=null&&f.trunk.busy();
        boolean riders=f!=null&&f.ridePass.booked();
        boolean delay=run.blocked>=35||run.reverse||run.calls.delayed(origin(),node,run.now())||
            !docked&&run.phase==Phase.PARKED&&origin()==node&&f==null;
        if(push&&(!(docked||boarding)||seats==0)&&run.calls.ring(node,run.now())){
            if(run.phase==Phase.PARKED)run.dispatch(w,f);
            Dispatch.answered(w,node);
            run.record();Ledger.background();
        }
        boolean waiting=run.calls.pending(node,run.now());
        int eta=docked||boarding?0:run.estimate(node,f);
        return new Call(waiting,docked,boarding,sale,riders,delay,danger,seats,nextBay(),eta);
    }

    /** Project only public running and dwell times. Recompute from the current
     * odometer and actual commitments on inspection. No chunk reads or tracking. */
    private int estimate(int goal,Foma f){
        LineCalls plan=calls.copy();
        plan.ring(goal,now());
        int at=origin(),step=nextBay()-at;
        int passenger=f==null?at:f.ridePass.farthest(at);
        long time=0;
        if(phase==Phase.ROAD||phase==Phase.SETTLE){
            if(phase==Phase.ROAD){
                time+=Math.max(0,haltUntil-now());
                int drive=duration(road,distance,reverse?road.start(stop):road.end(stop));
                time+=f!=null&&f.whiteout()?(long)Math.ceil(drive/.68):drive;
            }
            if(reverse)passenger=at;
            else at+=step;
            time+=20;
        }else{
            if(phase==Phase.BOARDING)time+=Math.max(30,until-now());
            else if(phase==Phase.NOTICE)time+=Math.max(0,until-now())+70;
            else{
                time+=Math.max(0,Math.max(calls.hold(now()),since+180-now()));
                // When trading, the display explicitly estimates from checkout.
                time+=passenger!=at?174:215;
                int first=plan.first(at,now());
                if(first>=0&&first!=at&&!committed(f))step=Integer.signum(first-at);
            }
        }
        boolean moving=phase==Phase.ROAD||phase==Phase.SETTLE;
        if(moving&&passenger==origin())passenger=at;
        int dir=passenger==at?0:Integer.signum(passenger-at);
        for(int hops=0;hops<24;hops++){
            if(at==goal&&(hops>0||moving||phase==Phase.PARKED))break;
            if(hops>0||moving){
                boolean visit=plan.pending(at,now());
                plan.arrived(at,now());
                if(at==passenger)dir=0;
                int first=plan.first(at,now());
                if(dir!=0)step=dir;
                else if(first>=0)step=Integer.signum(first-at);
                time+=(visit?620:dir==0?180:135)+(dir==0?215:174);
            }
            if(at==0)step=1;
            if(at==RoadLine.LAST)step=-1;
            Course c=districts.get(step==1?at:at-1).path;
            int k=step==1?0:1;
            time+=duration(c,c.start(k),c.end(k))+20;
            at+=step;
        }
        return Math.clamp((time+19)/20,1,3600);
    }
    private static int duration(Course c,double start,double end){
        if(start>end)return (int)Math.ceil((start-end)/.165);
        double total=66;
        for(double m=start;m<end;m+=2)total+=Math.min(2,end-m)/Math.max(.09,c.cornerSpeed(m));
        return (int)Math.ceil(total);
    }
    private final Semaphore signals=new Semaphore();
    static Semaphore lamps(){return run.signals;}
    private static int ferry(){
        for(int i=0;i<districts.size();i++){
            var d=districts.get(i);
            if(d.ferry&&SiteBook.visible("foma."+d.key)&&Semaphore.paired(d.path))return i;
        }
        return -1;
    }
    static Course crossing(){
        if(run==null)return null;
        int n=ferry();return n<0?null:districts.get(n).path;
    }
    static boolean onIceLine(){return run!=null&&run.area().ferry;}
    static int stopLamp(int i){
        if(!enabled()||Dispute.closed())return Semaphore.CLOSED;
        if(!onIceLine())return Semaphore.LOW;
        var f=Foma.live;
        if(run.stop==i&&f!=null&&run.phase==Phase.PARKED&&!f.dispute.down){
            if(f.guard.evacuating()||f.guard.unsafe())return Semaphore.CLOSED;
            if(doorsAvailable())return Semaphore.DOCKED;
        }
        if((run.phase==Phase.ROAD||run.phase==Phase.SETTLE)&&(run.reverse?run.stop:1-run.stop)==i
            &&run.blocked<55)return Semaphore.COMING;
        return Semaphore.LOW;
    }
    private boolean divert(Course.Point here){
        // No visible cut, no moving another driver's booking, no pulling a car
        // out of combat or trading. Only change the NEXT unobserved district.
        if(Foma.live!=null||unseen<40||districts.size()<2||area().ferry||Dispute.closed()
            ||urgent||reverse||Semaphore.wanted()<0||Semaphore.cooling())return false;
        int next=ferry();
        if(next<0||phase!=Phase.PARKED&&phase!=Phase.ROAD)return false;
        if(phase==Phase.PARKED&&now()-since<360)return false;
        var lane=districts.get(next);
        int k=1-Semaphore.wanted();
        double entry=Math.max(lane.path.start(k),lane.path.end(k)-184);
        int ticks=(int)Math.clamp(Math.round(here.pos().distanceTo(lane.path.at(entry).pos())*4.4),500,20*170);
        use(next);start(k);legs=0;unseen=0;
        Semaphore.departed();
        stage(Phase.TRANSFER,ticks);
        return true;
    }
    private boolean approachCall(ServerLevel w){
        if(!area().ferry||Semaphore.wanted()<0||crossing()==null||Dispute.closed())return false;
        int k=1-Semaphore.wanted();
        // This is a new arrival from beyond tracking range. The last part of
        // the approach is the same surveyed ice road as any other journey.
        for(double d=course.end(k)-184;d>course.start(k)+8;d-=16){
            var p=course.at(d);
            if(w.players().stream().anyMatch(a->a.distanceToSqr(p.pos())<128*128))continue;
            if(Course.loaded(w,p)&&Course.safety(w,p,null,true)!=CLEAR)continue;
            start(k);distance=d;planned=d>=Course.FORK-1;number++;
            stage(Phase.ROAD,0);return true;
        }
        return false;
    }
    // Only the deliberate, completely stationary roadside stop admits a
    // new rider. Congestion, reversing and the final roll are still driving.
    private boolean pickingUp(){
        return phase==Phase.ROAD&&paused>0&&!sealing&&now()<haltUntil&&
            velocity==0&&!urgent&&!reverse;
    }
    static boolean accepting(){
        return enabled()&&!run.sealing&&
            (run.phase==Phase.PARKED||run.phase==Phase.NOTICE||run.phase==Phase.BOARDING||run.pickingUp());
    }
    static boolean doorsAvailable(){
        return !enabled()||accepting()&&(run.lastCall==0||run.now()<run.lastCall);
    }
    /** Separate the last new door stroke from the time to finish choosing.
     * Six ticks to swing open, then a full decision window after sitting. */
    static boolean newEntry(){
        if(!enabled())return true;
        if(!doorsAvailable())return false;
        long last=run.lastCall;
        if(run.paused>0)last=run.paused+720-RidePass.THINK;
        return last==0||run.now()+10<last;
    }
    private int countdown(Foma f){
        long end=pickingUp()?haltUntil:phase==Phase.NOTICE?until:exchange;
        if(phase==Phase.BOARDING&&!sealing&&Gelik.cabin(f)!=null&&f.ridePass.deciding(Gelik.cabin(f)))
            end=f.ridePass.answerBy();
        return Math.clamp((end-now()+19)/20,0,36);
    }
    static boolean warning(){return enabled()&&run.phase==Phase.NOTICE;}
    // The usual countdown lets a buyer finish until the actual last call.
    // An emergency or a departed car must never accept a click from a previous stop.
    static boolean trading(){
        if(!enabled())return true;
        return switch(run.phase){
            case PARKED -> true;
            case NOTICE -> !run.urgent&&run.now()<run.until;
            case ROAD -> run.paused>0&&run.now()<run.haltUntil;
            default -> false;
        };
    }
    private District area(){return districts.get(district);}
    static Course course;
    private static Course bypass;
    private static Journey run;
    private static final String KEY="fomaJourney";
    private final int stopTicks;
    private Phase phase=Phase.PARKED;
    private int stop,number,blocked,obstructed,unseen;
    private Course road;
    private boolean reverse,planned,retryAtFork,retried,brakeForRetry;
    private double distance,velocity;
    // Keep the position of the original obstruction, not just the gearbox.
    private double turnaround=-1;
    private long since,until,quietUntil;
    private int lastSignals;
    private long now(){return Ledger.now();}
    private Journey(int seconds){stopTicks=seconds*20;}
    static String currentSite(){return run==null?"":"foma."+run.area().key;}
    private static long placement(){
        var frame=SiteBook.here(currentSite());return frame==null?0:frame.revision();
    }
    static void changeSites(Set<String> ids,ServerLevel world)throws IOException{
        if(ids.stream().noneMatch(k->k.startsWith("foma.")))return;
        var old=run;
        String active=currentSite();int last=old==null?0:old.stop;
        // A joined line is rebuilt only while empty and stationary. A station
        // edited on a different section can also change the current section's
        // index or make a previously non-contiguous route whole.
        boolean repark=ids.contains(active)||old==null||SiteBook.current!=null&&SiteBook.current.roma31;
        if(repark)Foma.stop();
        if(old!=null)old.record();
        configure(Parking.routesEnabled(),Parking.duration());
        if(run==null)return;
        if(repark){
            if(ids.contains(active)&&currentSite().equals(active))run.start(last);
            else for(int i=0;i<districts.size();i++)if(ids.contains("foma."+districts.get(i).key)){
                run.use(i);run.start(0);break;
            }
            run.record();Ledger.checkpoint();
        }else{
            // Editing a different district must not interrupt a witnessed drive.
            old.district=run.district;old.linked=run.linked;run=old;
            var alternate=old.road!=null&&old.road!=course&&old.road.stops.equals(course.stops)
                &&Math.abs(old.road.length-course.length)>.001;
            old.road=alternate&&bypass!=null?bypass:course;
        }
    }
    // Optional direction reuses normal steering, clearances, braking, door
    // delays and the existing call for passengers. No instant position changes.
    private double pullOver(){return distance+Math.max(5.4,velocity*velocity/(linked?.027:.017)+2.25);}
    static boolean cruising(){
        var r=run;
        return r!=null&&r.phase==Phase.ROAD&&!r.urgent&&!r.hailed&&!r.reverse&&!r.retryAtFork&&
            r.blocked==0&&r.paused==0&&r.velocity>.12&&r.pullIn<=0&&r.target()-r.distance>65;
    }
    static boolean canHalt(Foma f){
        var r=run;
        if(r==null||r.phase!=Phase.ROAD||!f.travelling()||r.urgent||r.hailed||r.reverse||r.blocked>0||
            r.retryAtFork||r.paused>0||r.pullIn>0||r.distance-r.road.start(r.stop)<2.5||
            r.pullOver()>r.road.end(r.stop)-7||r.velocity<.04)return false;
        if(!r.planned&&r.stop==0&&bypass!=null&&r.pullOver()>=Course.FORK-1)return false;
        return r.road.sweep((ServerLevel)f.level(),f,r.distance,r.pullOver())==CLEAR;
    }
    static void haltAtNextBay(Foma f,ServerPlayer who){
        run.hailed=true;run.caller=who.getUUID();run.pullIn=run.pullOver();
        run.record();
    }
    static void normalDeparture(Foma f){run.notice(f,false);run.record();}
    static void cancelSignal(Foma f,String signal){
        var r=run;
        if(r==null||r.urgent||f.trunk.busy()||Dispute.closed())return;
        if(signal.equals("LEAVE")&&r.phase==Phase.NOTICE){
            r.idleAt=r.now()+400;
            r.stage(Phase.PARKED,Math.min(r.stopTicks,720));
            f.announce(0);r.record();
        }
        if(signal.equals("HALT")&&r.phase==Phase.ROAD&&r.pullIn>0){
            if(r.paused>0)r.haltUntil=r.now();
            else {r.pullIn=-1;r.caller=null;r.hailed=false;}
            r.record();
        }
    }

    static boolean enabled(){return run!=null;}
    /** Read-only operator query. Do not warm chunks or create the actor. */
    static String location(){
        if(run==null)return Parking.location();
        var area=run.area();
        String phase=switch(run.phase){
            case PARKED->"стоянка";case NOTICE->"сбор";case BOARDING->"посадка";
            case ROAD->"в пути";case SETTLE->"паркуется";case TRANSFER->"смена района";
        };
        if(run.phase==Phase.TRANSFER)return area.name+" · "+phase;
        var point=run.phase==Phase.ROAD||run.phase==Phase.SETTLE?run.road.at(run.distance):course.at(course.start(run.stop));
        return area.name+" · "+phase+" · "+point.stop().pos().toShortString()+" · остановки  "+
            course.stops.getFirst().pos().toShortString()+"   /   "+course.stops.getLast().pos().toShortString();
    }
    static boolean leaving(){return run!=null&&run.phase!=Phase.PARKED;}
    static void configure(boolean on,int seconds)throws IOException{
        run=null;course=bypass=null;districts.clear();
        if(!on||Shops.catalog.lists().entrySet().stream().noneMatch(e->e.getKey().face.equals("foma")&&!e.getValue().isEmpty()))return;
        register("route","Лесная петля","Еловая поляна","Старая просека",false);
        register("north","Северный зимник","Еловая заводь","Каштановый берег",true);
        register("east","Восточный зимник","Сосновая излучина","Восточный плёс",true);
        register("meadow","Снежная равнина","Западный сугроб","Восточная гряда",false);
        if(districts.isEmpty()){Parking.sites.clear();return;}
        boolean complete=RoadLine.connected(districts);
        if(!complete&&SiteBook.current!=null&&SiteBook.current.roma31){
            // The import limit is 128 chunks per batch. Do not dispatch the
            // old fallback or the ice crossing between two operator batches.
            System.err.println("[Foma] Public line not connected. Finish checking all four surveys.");
            districts.clear();Parking.sites.clear();return;
        }
        run=new Journey(seconds);run.linked=complete;
        var r=Ledger.data().getCompound(KEY);
        // Old saves may still be halfway through the forest journey.
        int home=0;
        if(!run.linked&&!r.contains("stamp"))for(int i=0;i<districts.size();i++)if(districts.get(i).key.equals("east"))home=i;
        for(int i=0;i<districts.size();i++)if(districts.get(i).key.equals(r.getString("district")))home=i;
        if(run.linked&&!r.getBoolean("joined"))home=0;
        run.use(home);run.start(0);
        boolean matches=run.area().key.equals(r.getString("district"))||!r.contains("district");
        if(matches&&run.linked==r.getBoolean("joined")&&r.contains("stamp")&&r.getInt("stamp")==course.stops.hashCode()&&
           r.getLong("placement")==placement()){
            run.stop=Math.clamp(r.getInt("stop"),0,1);
            run.number=r.getInt("number");
            run.legs=Math.clamp(r.getInt("legs"),0,100);
            run.urgent=r.getBoolean("urgent");run.hailed=r.getBoolean("hailed");
            try{run.phase=Phase.valueOf(r.getString("phase"));}catch(IllegalArgumentException ex){run.start(run.stop);}
            run.since=r.getLong("since");run.until=r.getLong("until");
            run.idleAt=r.contains("idle")?r.getLong("idle"):run.since+20*90;
            boolean driving=run.phase==Phase.ROAD||run.phase==Phase.SETTLE;
            if(driving&&run.stop==0&&bypass!=null&&r.getBoolean("bypass"))run.road=bypass;
            run.distance=Math.clamp(r.getDouble("metres"),run.road.start(run.stop),run.road.end(run.stop));
            run.reverse=r.getBoolean("reverse");
            if(run.reverse||run.linked&&r.getBoolean("retried")){
                double limit=r.contains("turnaround")?r.getDouble("turnaround"):run.distance;
                if(Double.isFinite(limit)&&Double.isFinite(run.distance))
                    run.turnaround=Math.clamp(limit,run.reverse?run.distance:run.road.start(run.stop),run.road.end(run.stop));
            }
            run.velocity=Math.clamp(r.getDouble("speed"),0,run.linked?.62:.33);
            run.planned=r.getBoolean("planned")||run.road==bypass;
            run.retried=r.getBoolean("retried");
            run.retryAtFork=r.getBoolean("retryAtFork")&&run.phase==Phase.ROAD&&run.reverse&&
                run.stop==0&&bypass!=null&&run.distance>=Course.FORK-1;
            run.blocked=Math.clamp(r.getInt("blocked"),0,400);
            run.obstructed=Math.clamp(r.getInt("obstructed"),0,run.blocked);
            run.lastSignals=r.getInt("lights")&14;
            if(run.linked){
                if(run.phase==Phase.TRANSFER)run.start(run.stop);
                run.calls.read(r,run.now());
            }
            if(!Double.isFinite(run.distance)||!Double.isFinite(run.velocity))run.start(0);
        }
        run.record();
    }
    private void start(int at){
        exchange=lastCall=0;sealing=false;
        road=course;planned=retryAtFork=retried=brakeForRetry=false;
        pullIn=-1;paused=haltUntil=0;caller=null;hailed=urgent=false;
        idleAt=linked?now()+Math.min(stopTicks,20*(38+Math.floorMod(number*13+district*19+at*29,23))):
            now()+Math.min(stopTicks,20*(65+Math.floorMod(number*13+district*19+at*29,40)));
        turnaround=-1;stop=at;distance=course.start(stop);velocity=0;blocked=obstructed=0;lastSignals=0;
        starting=reverse=rollingIn=braked=false;since=now();until=now()+stopTicks;phase=Phase.PARKED;
    }
    private void record(){
        var root=Ledger.data();if(root==null)return;
        var r=root.getCompound(KEY);
        r.putLong("placement",placement());
        r.putBoolean("joined",linked);
        if(linked)calls.save(r);
        r.putString("district",area().key);r.putInt("legs",legs);r.putLong("idle",idleAt);
        r.putBoolean("urgent",urgent);r.putBoolean("hailed",hailed);
        r.putInt("stamp",course.stops.hashCode());r.putString("phase",phase.name());r.putInt("stop",stop);
        r.putInt("number",number);r.putLong("since",since);r.putLong("until",until);
        r.putDouble("metres",distance);r.putDouble("speed",velocity);r.putInt("blocked",blocked);r.putInt("obstructed",obstructed);
        r.putBoolean("bypass",road==bypass);r.putBoolean("planned",planned);
        r.putBoolean("retryAtFork",retryAtFork);r.putBoolean("retried",retried);
        r.putDouble("turnaround",turnaround);
        r.putBoolean("reverse",reverse);r.putInt("lights",lastSignals);root.put(KEY,r);
    }
    private void stage(Phase next,long ticks){
        phase=next;since=now();until=since+ticks;
        record();Ledger.background();
    }
    static void shutdown(){if(run!=null)run.record();run=null;course=bypass=null;}
    static void tick(ServerLevel w,int delay){
        run.advance(w,delay);
        if(Ledger.now()%20==0)run.signals.tick(w,crossing());
        if(Foma.live!=null){
            var f=Foma.live;
            boolean pickup=run.pickingUp();
            f.rideState(11,run.exchange>0);
            f.announce(run.countdown(f));
            if(run.linked)f.itinerary(origin(),nextBay(),run.fixed(f),run.calls.first(origin(),run.now())>=0);
            else f.itinerary(-1,-1,false,false);
            f.rideState(4,accepting()&&!f.dispute.down);
            f.rideState(5,pickup);
            f.rideState(6,!f.travelling()&&!f.dispute.down&&(f.guard.unsafe()||
                run.urgent&&(run.phase==Phase.NOTICE||run.phase==Phase.BOARDING)));
            f.rideState(7,run.phase==Phase.NOTICE||run.phase==Phase.BOARDING);
            f.rideState(9,(run.phase==Phase.PARKED||pickup)&&f.trunk.busy());
            f.rideState(10,run.phase==Phase.ROAD&&run.velocity<.001&&run.blocked>=35);
            f.rideState(13,run.blocked>=35&&run.obstructed==0);
            if(f.destination().isEmpty()||run.phase!=Phase.ROAD||Ledger.now()%5==0){
                boolean back=run.reverse&&!run.retryAtFork;
                double goal=back?run.road.start(run.stop):run.road.end(run.stop);
                f.destination(run.area().title(back?run.stop:1-run.stop),(int)Math.round(Math.abs(goal-run.distance)));
            }
        }
        if(run.phase!=Phase.PARKED||Ledger.now()%20==0)run.record();
        if(run.phase==Phase.ROAD&&run.velocity>0&&Ledger.now()%80==0)Ledger.background();
    }
    static void withdraw(Foma f){
        if(!enabled()||f!=Foma.live)return;
        if(run.phase==Phase.PARKED||run.phase==Phase.NOTICE)run.notice(f,true);
        else if(run.phase==Phase.BOARDING){run.urgent=true;run.since=run.now();}
    }
    private void notice(Foma f,boolean urgent){
        this.urgent=urgent;
        exchange=lastCall=0;sealing=false;
        // A waiting passenger can call an idle vehicle. Never cut into a sale.
        boolean requested=f!=null&&f.ridePass.booked()&&!f.trunk.busy();
        stage(Phase.NOTICE,urgent?120:requested?104:
            linked&&calls.first(origin(),now())>=0&&(f==null||!f.trunk.busy())?136:240);
        if(f!=null&&urgent){
            f.trunk.close();f.voice.stereo(f,0);
            Gelik.vacateDriver(f);
        }
        // Guard already announced the emergency. Leave room for that line to finish.
        if(f!=null&&!urgent)f.voice.react(f,null,"leave");
    }
    private void advance(ServerLevel w,int delay){
        Foma f=Foma.live;
        if(f!=null&&f.dispute.down){f.dispute.recover();return;}
        if(f!=null)f.dispute.reopen();
        if(phase==Phase.TRANSFER){if(now()>=until)enterDistrict(w);return;}
        boolean driving=phase==Phase.ROAD||phase==Phase.SETTLE;
        var site=course.stops.get(stop);
        var here=driving?road.at(distance):course.at(course.start(stop));
        double nearest=Double.MAX_VALUE;
        for(var p:w.players())if(!p.isSpectator())nearest=Math.min(nearest,p.distanceToSqr(here.pos()));
        unseen=nearest>112*112?unseen+1:0;
        if(f!=null&&(!f.intact()||unseen>=40&&!Gelik.occupied(f)&&!f.trunk.busy())){
            Foma.stop();f=null;
        }
        if(!linked&&f==null&&unseen>=40&&divert(here))return;
        // Only switch districts after a full circuit and a departure out of sight.
        if(!linked&&f==null&&unseen>=40&&phase==Phase.ROAD&&!reverse&&legs>=2&&districts.size()>1&&
            distance-course.start(stop)>9&&(!area().ferry||Semaphore.wanted()<0)){
            transfer(w,here);return;
        }
        if(f==null&&nearest<=90*90&&now()>=quietUntil&&Course.loaded(w,here)){
            var risk=Course.safety(w,here,null,true);
            if(risk==CLEAR&&(driving||Parking.check(w,site)==null)&&
                (driving||w.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                  net.minecraft.world.phys.AABB.ofSize(here.local(-1.61,-1.50).add(0,1,0),.74,2,.74)).isEmpty())){
                f=Foma.spawn(w,site,Shops.active(),driving?here:null);
                if(f!=null&&driving)f.ride(here,-distance,velocity,steering(),lastSignals);
            }else quietUntil=now()+10;
        }
        if(f!=null&&f.shift()!=Shops.active())f.restock(Shops.active());
        switch(phase){
            case PARKED->{
                if(Dispute.closed()){
                    if(f!=null)f.dispute.rest();
                    // The ninety seconds are still a real loss of service. Skipping
                    // them here would bring trade and a full magazine straight back.
                    idleAt=Math.max(idleAt,now()+340);until=Math.max(until,now()+450);
                    return;
                }
                if(f!=null){
                    f.direct(w,delay);
                    if(f.dispute.down)return;
                    if(f.guard.evacuating()){notice(f,true);return;}
                    if(f.trunk.busy())idleAt=Math.min(until,Math.max(idleAt,now()+900));
                    else if(w.players().stream().anyMatch(p->!p.isPassenger()&&Market.active(p)&&
                        p.distanceToSqr(here.pos())<36))
                        idleAt=Math.max(idleAt,Math.min(Math.min(until,since+2400),now()+400));
                    if(f.ridePass.waiting()&&!f.trunk.busy()&&now()-since>65&&!f.guard.danger()
                        &&!f.voice.apologizing())idleAt=now();
                    if(now()>=until&&now()-until<500&&(f.guard.danger()||f.voice.apologizing()))return;
                }
                if(linked){
                    dispatch(w,f);
                    int waiting=calls.first(origin(),now());
                    if(waiting!=-1&&waiting!=origin())
                        idleAt=Math.min(idleAt,since+180);
                    // A bought ticket cannot steal the platform before the
                    // caller has had a chance to walk round to a free door.
                    idleAt=Math.max(Math.max(idleAt,exchange),now()+calls.hold(now()));
                    if(!committed(f)){
                        long after=calls.retry(origin(),nextBay());
                        if(after>now()){
                            idleAt=Math.max(idleAt,after);until=Math.max(until,after);
                        }
                    }
                }
                if(f==null&&area().ferry&&unseen>=40&&Semaphore.wanted()==1-stop)idleAt=now();
                if(now()>=until||now()>=idleAt&&(f==null||!f.guard.danger()&&!f.voice.apologizing()&&!f.trunk.busy()))notice(f,false);
            }
            case NOTICE->{
                if(f!=null){
                    f.direct(w,delay);
                    if(f.dispute.down)return;
                    if(!urgent&&f.guard.evacuating()){notice(f,true);return;}
                    if(!urgent&&f.guard.unsafe()){
                        // Don't abandon a fight just because the ordinary timetable expired.
                        if(now()-since>400){f.guard.flee();notice(f,true);}
                        else until=Math.max(until,now()+60);
                        return;
                    }
                    if(urgent&&now()-since==60)Gelik.invitePassenger(f);
                }
                if(now()<until)return;
                // All settlement actions are synchronous on this server thread. Only pending
                // offers expire. A held screen or a passenger cannot reserve the next shift.
                if(f!=null){
                    f.trunk.close();Gelik.vacateDriver(f);
                    f.guard.reset();
                }
                stage(Phase.BOARDING,100);
            }
            case BOARDING->{
                if(f!=null){
                    if(!f.routine.depart()){
                        if(now()-since>400){
                            f.ridePass.clear();start(stop);until=now()+600;record();
                        }
                        return;
                    }
                    // Finish any door stroke already requested. Give the last passenger
                    // time for an explicit answer, bounded even if people swap seats.
                    var car=Gelik.cabin(f);
                    if(lastCall==0)lastCall=now()+150;
                    if(!sealing&&(now()<lastCall&&car.enteringPassenger()||
                        now()<lastCall+RidePass.THINK&&f.ridePass.deciding(car)))return;
                    sealing=true;
                    f.ridePass.unloadOthers();
                    Gelik.closeDoors(f);
                    if(!Gelik.sealed(f))return;
                    f.guard.reset();Gelik.cabin(f).headlights(true);
                }else if(now()<until)return;
                if(linked)calls.left();
                distance=course.start(stop);blocked=obstructed=0;reverse=false;velocity=0;
                lastSignals=2;number++;
                stage(Phase.ROAD,0);
                if(f!=null){
                    f.rideState(12,false);
                    f.ride(course.at(distance),-distance,0,0,2);
                    starting=true;
                }
            }
            case ROAD->travel(w,f,nearest);
            case SETTLE->{
                if(now()<until)return;
                settle(f,reverse?stop:1-stop,reverse);
            }
        }
    }
    private void transfer(ServerLevel w,Course.Point from){
        int next=(district+1)%districts.size();
        // The distant snowfield is beyond the usual spawn circuit. Don't spend
        // most of a short session crossing an empty map for a deserted market.
        if(districts.get(next).key.equals("meadow")){
            var meadow=districts.get(next).path;
            if(w.players().stream().noneMatch(p->!p.isSpectator()&&
                (p.distanceToSqr(meadow.at(0).pos())<768*768||p.distanceToSqr(meadow.at(meadow.second).pos())<768*768)))
                next=(next+1)%districts.size();
        }
        use(next);start(0);legs=0;unseen=0;
        stage(Phase.TRANSFER,Math.max(500,Math.round(from.pos().distanceTo(course.at(0).pos())*4.4)));
    }
    private void enterDistrict(ServerLevel w){
        if(approachCall(w))return;
        for(int k=0;k<2;k++){
            var point=course.at(course.start(k));
            if(w.players().stream().anyMatch(p->p.distanceToSqr(point.pos())<112*112))continue;
            if(Course.loaded(w,point)&&Course.safety(w,point,null,true)!=CLEAR)continue;
            start(k);number++;stage(Phase.ROAD,0);return;
        }
        // Two queues at distant stops used to keep the car away forever. Join the
        // surveyed leg out of sight and actually drive up to one of the queues.
        for(int i=0;i<2;i++){
            int k=(i+number)&1;
            double end=course.end(k);
            for(double d=end-132;d>course.start(k)+12;d-=16){
                var p=course.at(d);
                if(w.players().stream().anyMatch(a->a.distanceToSqr(p.pos())<112*112))continue;
                if(Course.loaded(w,p)&&Course.safety(w,p,null,true)!=CLEAR)continue;
                start(k);distance=d;planned=d>=Course.FORK-1;number++;
                stage(Phase.ROAD,0);return;
            }
        }
        transfer(w,course.at(0));
    }
    private double target(){return retryAtFork?Course.FORK-1:reverse?road.start(stop):pullIn>0?pullIn:road.end(stop);}
    private double ahead(double offset){return reverse?Math.max(target(),distance-offset):Math.min(target(),distance+offset);}
    // Let an idle wild animal react to the horn with its own navigation. Never push,
    // teleport or retarget someone else's pet, a passenger, a villager or a hostile.
    private void horn(ServerLevel w,Foma f){
        var nose=road.at(ahead(1.05));
        var hull=new Course.Hull(nose);
        var p=w.players().stream().filter(e->!e.isPassenger()&&!e.isSpectator()&&
            hull.touches(e.getBoundingBox().inflate(.45))).findFirst().orElse(null);
        if(obstructed>12||!f.voice.blocked(f,p))Gelik.cabin(f).toot();
        for(var e:w.getEntitiesOfClass(Animal.class,hull.bounds.inflate(.3))){
            // Naturalist birds can perch directly in the ruts on this map.
            // Only a wild bird may respond. Let its own flight AI choose the path.
            var type=e.getType().builtInRegistryHolder().key().location();
            boolean bird=linked&&type.getNamespace().equals("naturalist")&&type.getPath().equals("bird");
            if(!bird&&!type.getNamespace().equals("minecraft"))continue;
            if(e.isNoAi()||e.isPassenger()||e.isVehicle()||e.isLeashed()||e.hasCustomName()
                ||e.isInLove()||e instanceof TamableAnimal tame&&tame.isTame()
                ||e instanceof net.minecraft.world.entity.OwnableEntity own&&own.getOwnerUUID()!=null
                ||e instanceof net.minecraft.world.entity.animal.horse.AbstractHorse horse&&horse.isTamed()
                ||e.getTarget()!=null
                ||!hull.touches(e.getBoundingBox().inflate(.2)))continue;
            if(linked){
                // Only request local paths in an already loaded neighbourhood.
                var base=e.blockPosition();
                if(!w.hasChunksAt(base.offset(-40,0,-40),base.offset(40,0,40)))continue;
                if(stepAside(w,f,e)||bird)continue;
            }
            var space=LandRandomPos.getPosAway(e,6,2,f.position());
            if(space!=null&&space.distanceToSqr(nose.pos())>10)e.getNavigation().moveTo(space.x,space.y,space.z,1.14);
        }
        f.routine.scold();
    }
    // A sheep startled straight ahead along the tracks can hold a busier
    // road for minutes. Ask its own navigator for a short sideways walk first.
    // The chosen cell must be dry and genuinely standable. No impulse or damage.
    private boolean stepAside(ServerLevel w,Foma f,Animal animal){
        var at=f.relative(animal.position());
        double side=Math.copySign(1,at.x);
        for(int i=0;i<4;i++){
            double flank=i==3?-side:side;
            var point=f.local(flank*(i==0?2.75:3.35),0,at.z+(i==1?1.35:i==2?-1.35:0));
            var cell=net.minecraft.core.BlockPos.containing(point.x,animal.getY(),point.z);
            if(!w.hasChunkAt(cell))continue;
            for(int j=0;j<3;j++){
                var foot=j==0?cell:j==1?cell.above():cell.below();
                var ground=foot.below();
                var state=w.getBlockState(ground);
                if(!state.isFaceSturdy(w,ground,net.minecraft.core.Direction.UP)||
                    !state.getFluidState().isEmpty()||state.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK))continue;
                var floor=net.minecraft.world.phys.Vec3.atBottomCenterOf(foot);
                var body=animal.getBoundingBox().move(floor.subtract(animal.position()));
                if(w.containsAnyLiquid(body)||!w.noCollision(animal,body))continue;
                var nav=animal.getNavigation();
                var path=nav.createPath(foot,0);
                if(path!=null&&path.canReach()&&nav.moveTo(path,1.14))return true;
                break;
            }
        }
        return false;
    }
    // Both lanes share their first seven metres. Make the choice there, while the
    // car still has time to signal, brake and take the bend without snapping sideways.
    private Course chooseRoad(ServerLevel w,Foma f){
        double end=Course.MERGE+1.5;
        var risk=course.sweep(w,f,distance,end);
        if(risk==CLEAR)return course;
        if(risk!=OBJECT)return null;
        double extra=bypass.second-course.second;
        return bypass.sweep(w,f,distance,end+extra)==CLEAR?bypass:null;
    }
    private void shift(Foma f,boolean back){
        pullIn=-1;reverse=back;brakeForRetry=false;blocked=obstructed=0;velocity=0;
        // Keep the blocked position on a retry. Once we really pass it, an
        // unrelated incident farther along the same road gets its own chance.
        if(back)turnaround=distance;
        else if(!linked)turnaround=-1;
        lastSignals=2|8|(back?4:0);
        if(f!=null)f.ride(road.at(distance),-distance,0,steering(),lastSignals);
        stage(Phase.ROAD,14);
    }
    // Someone on the shoulder can flag down the driver. Look ahead along the
    // bend instead of testing a straight ray through the inside of a corner.
    private void hail(ServerLevel w,Foma f){
        for(var p:w.players()){
            if(!Market.ready(p)||!p.isShiftKeyDown()||p.isPassenger()||f.dispute.banned(p)||
                linked&&!Dispatch.permitted(p)||
                !p.getMainHandItem().isEmpty()||p.distanceToSqr(f)>(linked?26*26:20*20)||!p.hasLineOfSight(f))continue;
            var gaze=f.getEyePosition().subtract(p.getEyePosition()).normalize();
            if(gaze.dot(p.getLookAngle())<.85)continue;
            double best=Double.MAX_VALUE,place=0;
            for(double d=distance;d<=Math.min(road.end(stop),distance+(linked?26:20));d+=.25){
                double near=p.distanceToSqr(road.at(d).pos());
                if(near<best){best=near;place=d;}
            }
            if(best<1.85*1.85||best>3.9*3.9||place>road.end(stop)-7||
                place-distance<Math.max(4,velocity*velocity/(linked?.027:.018)+1.6))continue;
            if(road.sweep(w,f,distance,place)!=CLEAR)continue;
            caller=p.getUUID();hailed=true;pullIn=place;
            Gelik.cabin(f).toot();record();return;
        }
    }
    // At 20 Hz the first step is the full chosen speed. Invert the discrete
    // braking distance v + (v-a) + ... rather than overshooting on the last tick.
    private static double stopSpeed(double metres,double decel){
        if(metres<=0)return 0;
        double steps=Math.max(1,Math.ceil(Math.sqrt(.25+2*metres/decel)-.5));
        return metres/steps+.5*decel*(steps-1);
    }
    private double steering(){
        // Ease the front wheels into the first bend and straighten while parking.
        // Keep the actual steering angle during a roadside stop or a gear change.
        double ramp=Math.min(1,Math.min((distance-road.start(stop))/.67,(road.end(stop)-distance)/.95));
        return road.steer(distance)*Math.max(0,ramp);
    }
    // The driver is no longer a reachable melee target behind closed doors.
    // A mob pressed against the body can pin the vehicle even on an empty road.
    // Apply a low lateral impulse into clear space; never skip the next sweep,
    // move a player or damage a mob. Stop normally if there is nowhere to go.
    private void unpin(ServerLevel w,Foma f){
        if(obstructed!=1&&now()%10!=0)return;
        // A hostile next to a closed door can remain in the swept envelope
        // in BOTH directions, especially when it keeps tracking a passenger.
        // Leave named/tamed mobs, players and actual roadblocks alone.
        var hull=new Course.Hull(road.at(ahead(.46)),.30);
        for(var mob:w.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class,hull.bounds.inflate(.28))){
            if(!Guard.roadsideMob(mob)||!hull.touches(mob.getBoundingBox().inflate(.10)))continue;
            f.guard.loseSight(mob);
            if(!mob.onGround()||obstructed<8||mob.getDeltaMovement().horizontalDistanceSqr()>.05)continue;
            var target=mob.getTarget();
            if(target!=null&&target!=f&&target.getVehicle()!=Gelik.cabin(f))continue;
            var at=f.relative(mob.position());
            double side=Math.copySign(1,at.x);
            var dir=f.local(side,0,0).subtract(f.local(0,0,0));
            // Test the whole step. On ice use a smaller impulse and a longer
            // envelope so the mob cannot slide into a buyer, lava or open water.
            var sideStep=dir.scale(area().ice?2.16:1.55);
            var corridor=mob.getBoundingBox().expandTowards(sideStep).deflate(.025,.01,.025);
            if(!w.getEntities(mob,corridor.inflate(.18),e->e instanceof net.minecraft.world.entity.LivingEntity
                &&e!=f&&!e.isSpectator()&&e.getVehicle()!=Gelik.cabin(f)).isEmpty())continue;
            boolean safe=true;
            for(int i=1;i<=5;i++){
                var moved=mob.getBoundingBox().move(sideStep.scale(i*.2)).deflate(.025,.01,.025);
                if(!w.noCollision(mob,moved)||w.containsAnyLiquid(moved)){safe=false;break;}
                var ground=net.minecraft.core.BlockPos.containing(moved.getCenter().x,moved.minY-.09,moved.getCenter().z);
                var base=w.getBlockState(ground);
                if(!base.isFaceSturdy(w,ground,net.minecraft.core.Direction.UP)||!base.getFluidState().isEmpty()||
                    base.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)){safe=false;break;}
            }
            if(!safe)continue;
            if(target==f)mob.setTarget(null);
            mob.getNavigation().stop();
            double amount=area().ice?.24:.37;
            mob.push(dir.x*amount,.062,dir.z*amount);
        }
    }
    // Never demand that every chunk all the way to a distant dock be loaded
    // before recovering from a temporary obstruction. Recheck the obstruction
    // and one stopping distance beyond. Every subsequent cm is still swept.
    private boolean forwardClear(ServerLevel w,Foma f){
        double dock=road.end(stop);
        double checkTo=Math.min(dock,Math.max(distance+10,Math.min(distance+(linked?37:18),turnaround+7)));
        return road.sweep(w,f,distance,checkTo)==CLEAR&&
            (checkTo<dock||Parking.check(w,course.stops.get(1-stop))==null);
    }
    private void travel(ServerLevel w,Foma f,double nearest){
        if(now()<until)return;
        if(paused>0){
            if(f!=null&&!sealing){
                var car=Gelik.cabin(f);
                if(f.trunk.busy())haltUntil=Math.min(paused+720,Math.max(haltUntil,now()+160));
                // No last-second ejection during a door stroke or while a
                // passenger reads the buckle. Rotating friends cannot hold us.
                long answer=f.ridePass.deciding(car)?f.ridePass.answerBy():0;
                if(car.enteringPassenger())answer=Math.max(answer,now()+12);
                haltUntil=Math.max(haltUntil,Math.min(paused+720,answer));
            }
            if(now()<haltUntil){
                if(f!=null){
                    f.ride(road.at(distance),-distance,0,steering(),10);
                    var guest=caller==null?null:w.getServer().getPlayerList().getPlayer(caller);
                    if(guest!=null&&!guest.isPassenger()&&guest.distanceToSqr(f)<64)f.lookAside(guest);
                }
                return;
            }
            if(f!=null){
                if(!sealing){
                    sealing=true;f.trunk.close();f.rideState(5,false);
                    Gelik.cabin(f).toot();
                }
                f.ridePass.unloadOthers();Gelik.closeDoors(f);
                if(!Gelik.sealed(f))return;
            }
            paused=haltUntil=0;pullIn=-1;lastSignals=2;caller=null;
            stage(Phase.ROAD,18);return;
        }
        // A crossing animal or a slow buyer need not cause 200 m in reverse.
        if(linked&&!reverse&&retried&&turnaround>=0&&distance>turnaround+5){
            retried=false;turnaround=-1;
        }
        // Check the original obstruction, not just the free road we've already
        // traversed backwards. Probe less often as the sweep gets longer.
        if(reverse&&!retryAtFork&&!retried&&!brakeForRetry&&turnaround>=distance+1.6&&
            turnaround<distance+(linked?31:7)&&now()%(turnaround-distance<13?12:30)==0&&
            forwardClear(w,f))brakeForRetry=true;
        // Keep sweeping the rear during the stop. Recheck the open lane after
        // braking, before changing gear, in case the same pedestrian steps back.
        if(brakeForRetry&&velocity<.001){
            brakeForRetry=false;
            if(forwardClear(w,f)){retried=true;shift(f,false);return;}
        }
        if(!planned&&!reverse&&stop==0&&bypass!=null&&distance>=Course.FORK-1&&distance<=Course.FORK){
            var choice=chooseRoad(w,f);
            if(choice!=null)road=choice;
            planned=true;record();
            if(road==bypass)Ledger.background();
        }
        if(f!=null&&!hailed&&!reverse&&!urgent&&!Dispute.closed()&&now()%4==0&&distance-course.start(stop)>7)hail(w,f);
        // A spider can climb onto the roof rather than approach a bumper.
        // Leave it atop the moving vehicle until it steps off or slides behind.
        if(f!=null&&now()%8==0){
            var box=new Course.Hull(road.at(distance),.24).bounds.inflate(.15,.55,.15);
            for(var mob:w.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class,box))
                f.guard.loseSight(mob);
        }
        double remaining=Math.abs(target()-distance);
        double limit=reverse?(linked?.165:.112):road.cornerSpeed(distance);
        if(road==bypass&&distance<Course.MERGE+road.second-course.second)limit=Math.min(limit,.19);
        if(f!=null&&f.life.snowstorm(w))limit*=.68;
        double decel=linked?.021:area().ice?.009:.013;
        double wish=brakeForRetry?0:Math.min(limit,stopSpeed(remaining,linked?.014:area().ice?.0055:.007));
        double brakeDistance=velocity*velocity/(2*decel)+.8;
        Course.Risk obstacle=CLEAR;
        boolean loaded=Course.loaded(w,road.at(distance));
        Course.Scan view=f!=null||loaded?new Course.Scan(w,f):null;
        // Don't consult unloaded chunks for a virtual journey. Every loaded obstacle
        // is checked before motion and the visible vehicle never jumps an obstruction.
        if(f!=null||loaded){
            for(double d=.19;d<brakeDistance+1.4;d+=.42){
                double scan=ahead(d);
                var p=road.at(scan);
                var risk=view.clearance(p);
                if(risk==UNLOADED&&f==null)break;
                if(risk==CLEAR&&pullIn<0&&!retryAtFork&&scan==target()&&Parking.check(w,course.stops.get(reverse?stop:1-stop))!=null)
                    risk=OBJECT;
                if(risk!=CLEAR){
                    wish=Math.min(wish,stopSpeed(d-.93,decel));
                    obstacle=risk;
                    break;
                }
                if(scan==target())break;
            }
        }
        // Take up the drive gently and feather the throttle near cruise speed.
        // Never delay braking or bypass the swept clearance check below.
        double throttle=Math.min(linked?.0105:.007,.0018+velocity*.15);
        double speed=wish>velocity?velocity+Math.min(throttle,(wish-velocity)*.4):Math.max(wish,velocity-decel);
        speed=Math.min(remaining,speed);
        if(speed>0){
            double next=ahead(speed);
            boolean virtual=f==null;
            var risk=virtual&&!Course.loaded(w,road.at(next))?CLEAR:
                virtual&&!loaded?Course.safety(w,road.at(next),f,true):road.sweep(view,distance,next);
            if(risk!=CLEAR){speed=0;obstacle=risk;}
        }
        if(obstacle!=CLEAR&&speed<.001){
            // The hazards reflect total delay. A person first seen once terrain
            // arrives must get the full warning interval before we reverse.
            blocked=Math.min(400,blocked+1);
            obstructed=obstacle==UNLOADED?0:Math.min(400,obstructed+1);
            if(f!=null&&obstacle==PERSON)unpin(w,f);
            if(f!=null&&(obstructed==12||obstructed==110))horn(w,f);
            // A late obstruction can appear after the fork. Back up along the actual
            // wheel tracks before considering a different lane, and only try it once.
            // A late chunk is not an obstruction. In particular, never
            // reverse half a kilometre while the passenger's view is loading.
            if(obstructed>=180&&!reverse){
                retryAtFork=!retried&&obstacle==OBJECT&&stop==0&&bypass!=null&&distance>Course.FORK&&
                    distance<Course.MERGE+road.second-course.second;
                shift(f,true);return;
            }
            // A second obstruction behind us. A short forward recovery is
            // preferable to a permanent lock between two moving parties.
            if(reverse&&obstructed>=60&&now()%40==0&&forwardClear(w,f)){
                retried=true;retryAtFork=false;shift(f,false);return;
            }
        }else blocked=obstructed=0;
        boolean braking=speed<velocity-.002||speed<.01||remaining<1.6;
        if(f!=null&&!braked&&obstacle!=CLEAR&&obstacle!=UNLOADED&&velocity>.205&&speed<velocity-.008){
            braked=true;f.voice.cue(f,"braking");
        }
        if(f!=null&&!rollingIn&&!reverse&&pullIn<0&&obstacle==CLEAR&&speed>.10&&
            remaining>4&&remaining<Math.min(15,4+speed*40)){
            rollingIn=true;f.voice.cue(f,"roll_up");
        }
        lastSignals=(braking?2:0)|(reverse?4:0)|(blocked>=18||reverse||pullIn>0?8:0);
        velocity=speed;distance=ahead(speed);
        if(f!=null){
            f.ride(road.at(distance),-distance,velocity,steering(),lastSignals);
            if(starting&&speed>.035&&!reverse){
                starting=false;f.voice.depart(f);
                f.voice.cue(f,district==0&&!Gelik.occupied(f)?"leave":area().ice?"drive":"pull_out");
            }
            // Look towards the person at the kerb during the final slow roll.
            if(caller!=null&&pullIn>0&&remaining<3&&speed<.16){
                var guest=w.getServer().getPlayerList().getPlayer(caller);
                if(guest!=null&&guest.level()==w&&guest.distanceToSqr(f)<49)f.lookAside(guest);
            }
        }
        if(Math.abs(target()-distance)<.0001){
            distance=target();velocity=0;
            if(pullIn>0&&!reverse){
                paused=now();haltUntil=now()+240;lastSignals=10;sealing=false;lastCall=0;
                if(f!=null)f.ride(road.at(distance),-distance,0,steering(),lastSignals);
                return;
            }
            if(retryAtFork){
                retryAtFork=false;retried=planned=true;
                var choice=chooseRoad(w,f);
                if(choice!=null){road=choice;shift(f,false);}
                else shift(f,true);
                return;
            }
            lastSignals=2;
            if(f!=null)f.ride(road.at(distance),-distance,0,0,lastSignals);
            stage(Phase.SETTLE,19);
        }
    }
}
