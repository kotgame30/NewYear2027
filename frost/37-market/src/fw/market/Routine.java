package fw.market;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import static fw.market.Foma.Act.*;
import static fw.market.Foma.ease;

/** Small, checked parking footprint. All steps are physical moves. Only crossing the
 * driver's sill uses a kinematic track so neither door can jam on a passenger. */
final class Routine {
    private final Foma f;
    private long lastGuest,focusUntil,change,scoldUntil,called,request;
    private int beat,stage,corner;
    private long blockedSince,afterAlarm,parkedAt,busyUntil;
    private boolean checkedTyres,cleaned;
    private long nextWave,nextMeal,jobBegan;
    private ServerPlayer focus;
    private final Set<UUID> browsing=new HashSet<>();
    private double facing;
    private boolean inspecting,closing;
    private enum Job { WATCH, BONNET, PHONE, DRIVER, STOCK, SALES, ROUND, LEANING, LOOKOUT, TYRES, FOOD, TEA, WIPE }
    private Job job=Job.WATCH;
    Routine(Foma actor){f=actor;}
    private long now(){return Ledger.now();}
    void place(boolean rear){
        leaveSeat();browsing.clear();
        f.setPos(rear?f.local(1.59,0,3.04):f.local(-1.61,0,-1.50));
        f.setYRot((float)(-f.angle()+(rear?23:110)));f.setYHeadRot(f.getYRot());
        f.feet.cancel();parkedAt=now();blockedSince=afterAlarm=busyUntil=0;
        f.act(WAIT);beat=f.spot()*2;
        job=rear?Job.SALES:Job.WATCH;
        stage=rear?3:0;lastGuest=now();change=now()+86;focus=null;request=0;inspecting=closing=false;called=0;corner=0;
        halt();
    }
    void notice(ServerPlayer p){focus=p;focusUntil=now()+96;}
    void scold(){scoldUntil=now()+29;}
    void guest(ServerPlayer p){notice(p);lastGuest=now();request=now()+134;}
    private double toward(){
        if(focus!=null&&focus.isAlive()&&focus.level()==f.level()&&now()<focusUntil){
            var v=focus.position().subtract(f.position());
            return Math.toDegrees(Math.atan2(v.x,v.z))-f.angle();
        }
        return facing+26*Math.sin(now()*.037)+9*Math.sin(now()*.062);
    }
    void halt(){f.setDeltaMovement(0,f.getDeltaMovement().y,0);}
    private void waitAt(Foma.Act act,double yaw){
        facing=yaw;halt();f.act(act);f.face(yaw,toward());
    }
    void allClear(){
        afterAlarm=now()+180;change=now()+66;
        if(stage==0&&!f.opening()){job=Job.LOOKOUT;corner=0;}
        else if(f.opening()){stage=3;lastGuest=now();job=Job.SALES;}
    }
    void evacuate(){
        corner=0;
        if(!f.opening()&&f.door()==0)stage=0;
        if(f.action()==SIT){seat(1);return;}
        if(f.action()==ENTER||f.action()==EXIT){drive(false);return;}
        if(stage>0||f.opening()){close();return;}
        // A passenger choosing a ride must not leave the driver exposed outside.
        drive(false);
    }
    private boolean step(double x,double z){
        var at=f.local(x,0,z);
        var result=f.feet.walk(at,Journey.leaving());
        if(result==Footwork.Result.THERE){blockedSince=0;return true;}
        if(result==Footwork.Result.BLOCKED){
            if(blockedSince==0)blockedSince=now();
            waitAt(WAIT,facing);
            if(now()-blockedSince>=29){
                f.feet.cancel();blockedSince=0;corner=0;inspecting=false;change=now()+60;
                if(!Journey.leaving()){
                    job=Job.WATCH;busyUntil=now()+30;
                    stage=f.opening()?3:0;
                }
            }
            return false;
        }
        blockedSince=0;
        var d=f.getDeltaMovement();
        facing=Math.toDegrees(Math.atan2(d.x,d.z))-f.angle();
        f.face(facing,toward());f.act(STEP);
        return false;
    }
    boolean crossing(){
        return f.action()==ENTER||f.action()==EXIT||f.action()==SIT;
    }
    private void seat(double t){
        f.noPhysics=true;f.setNoGravity(true);
        f.setPose(t>.4?Pose.SITTING:Pose.STANDING);
        f.setDeltaMovement(Vec3.ZERO);
        f.setPos(f.local(-1.62+1.219*t,.63*t,-.25+.085*Math.sin(Math.PI*t)));
        facing=90+90*t;f.face(facing,toward());
    }
    void arriving(){
        if(!Gelik.reserveDriver(f,true))return;
        f.act(SIT);seat(1);change=now()+46;
        f.setYRot(180-f.angle());f.setYHeadRot(f.getYRot());
    }
    void parked(){change=now()+26;}
    boolean depart(){
        if(closing&&f.door()<=.22){closing=false;f.voice.cue(f,"door_heavy",4);}
        if(crossing()){
            if(f.action()==SIT)return f.age(0)>=30;
            drive(false);return false;
        }
        if(corner>0){round();return false;}
        if(stage>0||f.opening()){close();return false;}
        job=Job.DRIVER;drive(false);return false;
    }
    private void round(){
        switch(corner){
            case 0->{if(step(-1.62,-2.98))corner=1;}
            case 1->{if(step(1.62,-2.98))corner=2;}
            case 2->{if(step(1.62,3.35))corner=3;}
            default->{
                if(!step(.43,3.05))return;
                corner=0;stage=2;waitAt(LATCH,180);
                job=Job.STOCK;change=now()+95;
            }
        }
    }
    void leaveSeat(){
        if(crossing()||f.noPhysics)seat(0);
        f.noPhysics=false;f.setNoGravity(false);f.setPose(Pose.STANDING);
        Gelik.reserveDriver(f,false);
    }
    void finishTrip(){
        stage=corner=0;job=Job.DRIVER;focus=null;scoldUntil=request=0;inspecting=closing=false;
        f.feet.cancel();parkedAt=lastGuest=now();checkedTyres=cleaned=false;jobBegan=0;blockedSince=busyUntil=0;
        f.act(WAIT);
        f.act(SIT);seat(1);change=now()+23;
    }
    void drive(boolean interrupted){
        double t=f.age(0);
        switch(f.action()){
            case ENTER->{
                seat(ease(11,28,t));
                if(t>=31){Gelik.driverDoor(f,false);f.act(SIT);change=now()+(f.life.cold()?420:110)+f.getRandom().nextInt(95);}
            }
            case SIT->{
                seat(1);
                if((interrupted&&t>=10)||now()>=change){Gelik.driverDoor(f,true);f.act(EXIT);}
            }
            case EXIT->{
                seat(1-ease(10,26,t));
                if(t>=30){
                    leaveSeat();Gelik.driverDoor(f,false);
                    job=Job.WATCH;change=now()+50;waitAt(WAIT,-90);
                }
            }
            default->{
                if(!step(-1.62,-.25))return;
                if(!Gelik.reserveDriver(f,true)){job=Job.WATCH;change=now()+52;return;}
                Gelik.driverDoor(f,true);
                f.act(ENTER);seat(0);
            }
        }
    }
    private boolean free(double x,double z){
        var spot=f.local(x,1,z);
        var box=net.minecraft.world.phys.AABB.ofSize(spot,.75,1.9,.75);
        return f.level().getEntities(f,box,e->e instanceof net.minecraft.world.entity.LivingEntity
            &&!e.isSpectator()&&e.isAlive()&&!e.isPassenger()).isEmpty();
    }
    // Work around the customer at the spare wheel. Keep the final interaction
    // within arm's reach, and don't try to walk to a blocked pixel every tick.
    private boolean reachLatch(){
        // The spare tyre reaches z=2.702, plus the 0.338 walking radius.
        if(free(.43,3.12))return step(.43,3.12);
        if(free(1.17,3.09))return step(1.17,3.09);
        if(free(-.32,3.12))return step(-.32,3.12);
        waitAt(WAIT,toward());return false;
    }
    private void serve(){
        switch(stage){
            case 0->{if(!free(-1.64,3.27)||step(-1.64,3.27))stage=1;}
            case 1->{
                if(!reachLatch())return;
                stage=2;waitAt(LATCH,latchYaw());
            }
            case 2->{
                if(f.opening()&&f.door()>.38){
                    stage=3;
                }else{
                    waitAt(LATCH,latchYaw());
                    if(f.age(0)>=13&&!f.opening()&&f.door()==0)f.latch(true);
                }
            }
            default->{
                if(!(free(1.59,3.04)?step(1.59,3.04):step(1.67,2.19)))return;
                if(job==Job.STOCK){waitAt(CHECK,-127);inspecting=true;}
                else{
                    facing=-42;
                    double yaw=focus==null?-42:toward();
                    waitAt(scoldUntil>now()?WARN:!f.voice.apologizing()&&now()%340>=294?SHADES:WAIT,yaw);
                }
            }
        }
    }
    private double latchYaw(){
        return 180+Math.toDegrees(Math.atan2(f.relative(f.position()).x-.43,.89));
    }
    private void close(){
        if(f.opening()){
            if(f.door()<1){halt();return;}
            // Stand outside the sweep. The free edge is on the left when the door is wide open.
            if(!(free(-.40,4.0)?step(-.40,4.0):step(-.11,4.18)))return;
            waitAt(LATCH,-109);
            if(f.age(0)>=12){f.latch(false);closing=true;}
            return;
        }
        if(f.door()>0){waitAt(WAIT,-130);return;}
        if(free(-1.64,3.27)&&!step(-1.64,3.27))return;
        stage=0;inspecting=false;job=Job.WATCH;change=now()+84;
    }
    private void choose(){
        // Settle in after a trip, check a wheel, then alternate longer errands
        // with quiet intervals. A recent scare takes precedence over a call.
        Job previous=job;
        int n=f.getRandom().nextInt(100);
        beat++;
        if(now()<afterAlarm)job=Job.LOOKOUT;
        else if(f.life.cold()&&!Gelik.occupied(f)&&previous!=Job.DRIVER&&n<80)job=Job.DRIVER;
        else if(!checkedTyres&&now()-parkedAt>80){checkedTyres=true;job=Job.TYRES;}
        else if(!cleaned&&!Gelik.occupied(f)&&now()-parkedAt>330&&(n<56||f.level().isRaining()))job=Job.WIPE;
        else if(now()>=nextMeal&&now()-parkedAt>190&&n<35&&!f.voice.speaking()){
            long hour=f.level().getDayTime()%24000;
            job=f.life.dark()||f.level().isRaining()||hour>8000&&hour<11800?Job.TEA:Job.FOOD;
        }
        else if(n<15)job=Job.ROUND;
        else if(n<28)job=Job.STOCK;
        else if(n<44)job=Job.DRIVER;
        else if(n<59&&now()>=called)job=Job.PHONE;
        else if(n<76)job=f.life.dark()?Job.BONNET:Job.LEANING;
        else if(n<87)job=Job.LOOKOUT;
        else job=Job.WATCH;
        if(job==previous)job=previous==Job.WATCH?Job.LEANING:Job.WATCH;
        if((job==Job.LEANING||job==Job.DRIVER)&&Gelik.occupied(f))job=Job.LOOKOUT;
        jobBegan=0;
        change=now()+switch(job){
            case FOOD,TEA,WIPE->184;
            case STOCK->208;
            case PHONE->155;
            case LOOKOUT->83;
            case TYRES->98;
            case LEANING->147+f.getRandom().nextInt(97);
            default->102+f.getRandom().nextInt(98);
        };
    }
    private void pause(Foma.Act act,int ticks,double x,double z,double yaw){
        if(!step(x,z))return;
        if(jobBegan==0){
            if(f.voice.speaking()||act==CLEAN&&Gelik.cabin(f).doorOpen(0)){
                job=Job.WATCH;change=now()+42;return;
            }
            jobBegan=now();change=jobBegan+ticks;
            if(act==CLEAN)cleaned=true;
            else nextMeal=now()+20*130;
        }
        waitAt(act,yaw);
        long age=now()-jobBegan;
        if(act==EAT&&(age==40||age==51))f.playSound(net.minecraft.sounds.SoundEvents.GENERIC_EAT,.28f,.84f);
        if(act==DRINK&&age==39)f.playSound(net.minecraft.sounds.SoundEvents.GENERIC_DRINK,.27f,.76f);
        if(act==CLEAN&&(age==27||age==55))f.playSound(net.minecraft.sounds.SoundEvents.WOOL_STEP,.33f,1.24f);
    }
    private boolean clearDoor(ServerPlayer p){
        if(p==null||stage>0||f.opening()||f.trunk.busy()||now()<request||corner!=0)return false;
        Vec3 at=f.relative(p.position());
        if(Math.abs(at.x)<1.17||Math.abs(at.x)>3.15||at.z< -1.32||at.z>1.45)return false;
        if(p.getLookAngle().dot(f.local(Math.copySign(.92,at.x),1.1,Math.clamp(at.z,-.74,.94))
            .subtract(p.getEyePosition()).normalize())<.68)return false;
        // Don't walk across the clicked door. Wait by the front wing.
        job=Job.WATCH;change=now()+65;
        if(step(-1.62,-1.76))waitAt(WAIT,toward());
        return true;
    }
    boolean freeFor(String action){
        if(now()<scoldUntil||now()<afterAlarm||now()<busyUntil||crossing()||closing||stage==1||stage==2)return false;
        if(f.action()!=WAIT&&f.action()!=SCAN&&f.action()!=SHADES&&f.action()!=CUFF)return false;
        return !action.equals("TRUNK")||!f.opening()&&f.door()==0;
    }
    void releaseTrunk(){if(!f.trunk.busy())request=now();}
    boolean perform(String action,ServerPlayer p){
        if(crossing()||closing||f.dispute.reacting()||f.trunk.busy()||now()<scoldUntil||now()<afterAlarm)return false;
        Foma.Act pose=switch(action){
            case "LOOK","PAUSE" -> WAIT;
            case "WAVE" -> WAVE;
            case "SHADES" -> SHADES;
            case "CUFF" -> CUFF;
            default -> action.startsWith("voice/")?(VoiceClip.phone(action.substring(6))?CALL:WAIT):null;
        };
        if(pose==null)return false;
        if(!"PAUSE".equals(action))notice(p);
        waitAt(pose,"PAUSE".equals(action)?facing:toward());
        change=Math.max(change,now()+8);
        return true;
    }

    // Walking around the car must not move the shop's activation circle.
    // Previously a bystander by the front wing would repeatedly "arrive"
    // as the merchant walked forward after closing the tailgate.
    private boolean atShop(ServerPlayer p){
        UUID id=p.getUUID();
        if(p.isPassenger()||p.isInvisible()||f.dispute.banned(p)){
            browsing.remove(id);return false;
        }
        boolean stay=browsing.contains(id);
        var centre=f.local(0,0,0);
        var rear=f.local(0,0,2.38);
        // Hysteresis follows each player independently, and both reference
        // points rotate with the parked vehicle, not its driver.
        boolean near=p.distanceToSqr(centre)<(stay?33.64:20.25)||
            p.distanceToSqr(rear)<(stay?23.04:12.96);
        if(near){
            var from=p.getEyePosition();
            var to=p.distanceToSqr(centre)<p.distanceToSqr(rear)?centre:rear;
            near=f.level().clip(new net.minecraft.world.level.ClipContext(from,to.add(0,1.31,0),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,p)).getType()==net.minecraft.world.phys.HitResult.Type.MISS;
        }
        if(near)browsing.add(id);else browsing.remove(id);
        return near;
    }
    // A guest waiting out the storm is neither a browser nor a booking.
    // Sales and fights still take precedence. Walking to the driver's seat
    // starts the engine normally, without changing the timetable or the belt.
    private boolean shelter(){
        if(!f.whiteout()||Journey.leaving()||f.trunk.busy()||now()<request||
            now()<afterAlarm||f.dispute.reacting())return false;
        var car=Gelik.cabin(f);
        if(car==null||!crossing()&&car.occupiedSeat(0))return false;
        for(var e:car.getPassengers())
            if(e instanceof ServerPlayer p&&car.seat(p)>0&&Market.active(p)&&!f.dispute.banned(p))return true;
        return false;
    }
    void tick(List<ServerPlayer> here,int delay){
        if(closing&&f.door()<=.22){closing=false;f.voice.cue(f,"door_heavy",4);}
        if(!browsing.isEmpty())browsing.removeIf(id->here.stream().noneMatch(p->p.getUUID().equals(id)));
        var visitor=here.stream().filter(this::atShop)
            .min(Comparator.comparingDouble(p->p.distanceToSqr(f)-(f.voice.regular(p)?4:0))).orElse(null);
        if(focus!=null&&(now()>focusUntil||focus.hasDisconnected()||focus.level()!=f.level()))focus=null;
        if(visitor!=null&&focus==null)notice(visitor);
        if(visitor==null&&focus==null&&now()%20==0){
            for(var p:here)if(f.voice.regular(p)&&p.distanceToSqr(f)<85&&p.hasLineOfSight(f)){
                notice(p);break;
            }
        }
        boolean active=visitor!=null||f.trunk.busy()||now()<request;
        if(active)lastGuest=now();
        // At an intermediate stop keep the wheel while people change seats.
        // A passer-by at the wing is not a request to unload the wares. An actual
        // customer (the attendant or the boot), danger or a dispute still wins.
        if(f.action()==SIT&&(Journey.leaving()||
            Journey.linked()&&f.ridePass.booked()&&!f.trunk.busy()&&now()>=request&&!f.dispute.reacting())){
            seat(1);return;
        }
        boolean warm=shelter();
        if(warm&&f.action()==SIT){
            seat(1);change=now()+72;
            return;
        }
        if(crossing()){drive(!warm&&(active||f.dispute.reacting()));return;}
        if(!Journey.leaving()&&clearDoor(visitor))return;
        if(MarketDirection.pose(f))return;
        if(warm&&now()>=busyUntil){
            corner=0;
            if(stage>0||f.opening()||f.door()>.04){close();return;}
            job=Job.DRIVER;drive(false);return;
        }
        if(!active&&stage==0&&!Journey.leaving()&&now()>=afterAlarm){
            if(f.action()==WAVE&&f.age(0)<33){waitAt(WAVE,toward());return;}
            if(now()>=nextWave&&now()-parkedAt>42&&f.action()==WAIT&&!f.voice.speaking()){
                for(var passer:here){
                    double range=passer.distanceToSqr(f);
                    if(range>36&&range<169&&f.voice.regular(passer)&&!passer.isPassenger()&&
                       !f.dispute.banned(passer)&&passer.hasLineOfSight(f)){
                        notice(passer);nextWave=now()+20*110;change=now()+55;waitAt(WAVE,toward());return;
                    }
                }
            }
        }
        if(now()<busyUntil&&!Journey.leaving()){waitAt(WAIT,toward());return;}
        if(corner>0&&!active){round();return;}
        if(active&&corner>0){stage=1;corner=0;}
        if(active&&stage==3&&!f.opening()){stage=1;inspecting=false;}
        if(active&&f.opening())closing=false;
        boolean linger=stage>0&&now()-lastGuest<delay;
        if(active||linger){
            if(job!=Job.SALES&&now()>=request&&!f.trunk.busy()&&
                (f.phone()&&(visitor==null||!f.voice.regular(visitor))||now()<scoldUntil)){waitAt(f.phone()?CALL:WARN,toward());return;}
            job=Job.SALES;serve();return;
        }
        if(job==Job.STOCK&&(!inspecting||now()<change)){serve();return;}
        if(stage>0||f.opening()){close();return;}
        if(Journey.leaving()){job=Job.WATCH;change=now()+64;}
        else if(now()>=change||job==Job.SALES)choose();
        switch(job){
            case FOOD->pause(EAT,92,-1.68,-1.46,-120);
            case TEA->pause(DRINK,82,-1.68,-1.46,-120);
            case WIPE->{
                if(Gelik.cabin(f).doorOpen(0)||Gelik.occupied(f)){
                    job=Job.WATCH;change=now()+46;waitAt(WAIT,-100);
                }else pause(CLEAN,104,-1.52,-.535,90);
            }
            case DRIVER->drive(false);
            case ROUND->round();
            case LEANING->{
                var car=Gelik.cabin(f);
                if(car==null||Gelik.occupied(f)||car.doorOpen(0)||f.life.cold()){
                    job=Job.WATCH;change=now()+62;waitAt(WAIT,toward());
                }else if(step(-1.54,-.25))waitAt(LEAN,180);
            }
            case LOOKOUT->{
                if(step(-1.68,-.93))waitAt(SCAN,now()<afterAlarm?facing:-139);
            }
            case TYRES->{
                if(step(-1.62,-1.47))waitAt(CHECK,87);
            }
            case STOCK->serve();
            case BONNET->{if(step(-1.48,-2.36))waitAt(CHECK,66);}
            case PHONE->{
                if(!step(-1.62,-1.54))return;
                waitAt(CALL,-114);
                if(called<=now()){called=now()+390;f.voice.call(f);}
            }
            default->{
                if(!step(-1.62,-1.52))return;
                if(scoldUntil>now())waitAt(WARN,toward());
                else if(change-now()<46&&!f.voice.apologizing())waitAt(beat%2==0?CUFF:SHADES,-78);
                else waitAt(WAIT,-109);
            }
        }
    }
}
