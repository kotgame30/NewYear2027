package frostbases;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.WeakHashMap;
import frostbases.ShotVisual.Form;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static frostbases.CombatRay.*;
import static frostbases.CombatSafety.Verdict.DENY;
import static frostbases.EquipmentSeries.Signal.*;
import static frostbases.PowerType.*;

/** Finite traverse, visible lock and a committed firing cycle. Only step()
 * advances a mechanism. Clicks carry neither a direction nor a victim. */
final class TurretDrive {
    private static final int REST=0,SEEK=1,FIXED=2,SHOT=3,CROSS=4,RETURN=5,SHOW=6,SPRING_BACK=7;
    private static final WeakHashMap<ServerPlayer,WeakReference<TurretDrive>> POSTS=new WeakHashMap<>();
    private final Combat c;
    private final Station f;
    int phase;
    double yaw,pitch=-12;
    boolean second;
    private boolean pulse,winding,manualClick,pending,paired,discharged,handWound;
    private long last=-1,phaseAt,readyAt,lockUntil,shotAt,secondAt;
    private final TurretLead lead=new TurretLead();
    private ServerPlayer operator;
    private LivingEntity target;
    private CombatSafety.Operation op;
    private TurretShot shot;
    private TurretJet jet;

    TurretDrive(Combat combat){c=combat;f=c.f;}
    boolean active(){return phase!=REST || last!=-1 || pending || operator!=null;}
    boolean fullPower(){return phase==FIXED || f.type==RAILGUN && phase==SEEK ||
        f.type==TORCHJET && phase==SHOT && jet!=null && last-shotAt<jet.duration-1;}
    int railProgress(){
        if(phase!=SEEK && phase!=FIXED || !f.live || f.jam)return 0;
        // The visible pass always starts over. Retained FE is shown
        // separately on the service dial, never a saved firing solution.
        int ticks=(int)Math.clamp(last-f.started,0L,c.wind());
        int paced=1+ticks*6/(c.wind()-1);
        int paid=(c.railFE()*7+c.railCapacity()-1)/c.railCapacity();
        return Math.min(paced,paid);
    }
    boolean discharging(){return discharged && phase==SHOT && !c.practice();}
    boolean handShow(){return phase==SHOW && handWound;}
    boolean tracking(){return phase==SEEK || phase==CROSS || phase==SHOT || phase==RETURN || operator!=null;}
    boolean manned(){return operator!=null;}
    private void state(int next,long time){
        phase=next;phaseAt=time;
        f.lit=next!=REST;
        f.severity=next==SEEK?1:next==FIXED?2:next==SHOT?3:0;
    }
    private void release(){
        if(jet!=null){
            var old=jet;jet=null;
            old.finish();
        }
        if(target!=null)CombatSafety.release(f,target);
        target=null;
        lead.clear();
        if(op!=null){
            var old=op;op=null;
            old.finish(false);
        }
        f.started=-1;
        shot=null;
        manualClick=paired=discharged=false;
    }
    private void reset(long t){
        boolean fired=discharged;
        if(!fired && f.type==RAILGUN)c.discharge();
        if(operator!=null && !fired && phase==FIXED)f.hint(operator,"Захват сброшен · заряд на месте");
        release();
        if(fired && c.empty())f.n.sound(EMPTY_FEED);
        else if(fired && c.cooling())f.n.sound(COOL);
        second=false;
        state(RETURN,t);
    }
    void clear(){
        if(operator!=null)POSTS.remove(operator);
        operator=null;
        release();
        pending=pulse=winding=second=handWound=false;
        last=-1;
        state(REST,0);
        yaw=0;pitch=-12;
    }

    private boolean operating(ServerPlayer p){
        return p!=null && p.level()==f.n.getLevel() && !p.isCreative() && c.manual() && f.enabled && f.live && !f.jam &&
            Part.SPANNER.is(p.getMainHandItem()) && !p.isPassenger() && p.distanceToSqr(f.at.getCenter())<7.3 &&
            f.owner(p) && f.n.livePort() && c.behind(p) && !f.service().protectedPlayer(p);
    }
    private String obstruction(ServerPlayer p){
        if(!c.manual())return "Выбери ручной пост";
        if(c.empty())return f.enabled?"Сними охрану и пополни лоток с тыла":"Подай заряды в правый лоток с тыла";
        if(!f.enabled)return "Взведи установку и подойди сзади с монтажным ключом";
        if(!f.live || f.jam || !c.ready() || !c.bound(PracticeBench.range(f,f.at)))return c.status();
        if(f.group==null)return "Дождись подключения к линии";
        var desk=f.group.desk(f);
        if(desk!=null && (!desk.live || desk.jam || desk.mode==3))return "Восстанови связь с постом и заверши сервис";
        if(!Part.SPANNER.is(p.getMainHandItem()))return "Возьми монтажный ключ в основную руку и открой панель сзади";
        if(p.isPassenger() || p.distanceToSqr(f.at.getCenter())>=7.3 || !c.behind(p))
            return "Встань за тумбой в одном или двух шагах от лотка";
        return operating(p)?"":"Нужен хозяин без личной защиты";
    }
    String controls(ServerPlayer p){
        String stop=obstruction(p);
        return stop.isEmpty()?"За рычаги → держи чужого на прицеле до щелчка → ПКМ. Смена предмета — выход.":stop;
    }
    boolean operate(ServerPlayer p){
        String stop=obstruction(p);
        if(!stop.isEmpty()){f.hint(p,stop);return false;}
        var previous=POSTS.get(p);
        var old=previous==null?null:previous.get();
        if(old!=null)old.clear();
        operator=p;
        POSTS.put(p,new WeakReference<>(this));
        p.closeContainer();
        f.hint(p,"Держи чужого на прицеле до щелчка · ПКМ пуск · смени предмет для выхода");
        return true;
    }
    static boolean trigger(ServerPlayer p){
        var ref=POSTS.get(p);
        if(ref==null)return false;
        var d=ref.get();
        if(d==null || d.operator!=p || p.containerMenu!=p.inventoryMenu || !d.operating(p)){
            POSTS.remove(p);return false;
        }
        if(d.phase==FIXED && d.target!=null && !d.discharged)d.manualClick=true;
        else d.f.hint(p,d.c.ready()?"Удерживай цель до щелчка":d.c.status());
        return true;
    }
    boolean request(ServerPlayer p){
        if(!f.live || f.jam || !c.ready() || phase!=REST || pending ||
            !c.practice() && !c.purge() && f.type!=DUMMY){
            f.hint(p,"Проверь режим, питание и возврат механизма");return false;
        }
        pending=true;
        f.hint(p,c.practice()?c.drillNote():f.type==DUMMY?"Взвод пружины":"Продувка · только дым");
        return true;
    }
    private static double approach(double old,double goal,double rate){
        return old+Math.clamp(goal-old,-rate,rate);
    }
    private boolean turn(double goalYaw,double goalPitch){
        double speed=switch(f.type){
            case RAILGUN->1.65;
            case TORCHJET->5.5;
            case RATCHET->6.4;
            case LANCER->4.1;
            case SQUALL->3.9;
            default->3.2;
        };
        double a=Math.clamp(goalYaw,-c.arc(),c.arc()),b=Math.clamp(goalPitch,CombatRay.LOW,HIGH);
        yaw=approach(yaw,a,speed);
        pitch=approach(pitch,b,speed*.85);
        return Math.abs(a-yaw)<.03 && Math.abs(b-pitch)<.03;
    }
    private boolean aim(Vec3 v){
        double angle=CombatRay.yaw(f,v);
        if(f.type==RATCHET && target!=null){
            double s=(second?2.5:-2.5)/16.;
            angle-=Math.toDegrees(Math.asin(Math.clamp(s/v.horizontalDistance(),-1.,1.)));
        }
        return turn(angle,CombatRay.pitch(v));
    }
    private Vec3 axis(){return unit(f,yaw,pitch);}
    private int fixedTicks(){
        if(second)return 3;
        return switch(f.type){
            case RAILGUN -> Rules.RAIL_LOCK.get();
            case RATCHET -> 4;
            case SQUALL -> 6;
            default -> 5;
        };
    }
    private void sample(long t){
        if(operator==null && target!=null && !c.practice()){
            var point=target.getBoundingBox().getCenter();
            lead.sample(t,point.x,point.z,Rules.TURRET_LEAD.get()/100.);
        }
    }
    private boolean intercept(){
        Vec3 delta=target.getBoundingBox().getCenter().subtract(pivot(f));
        if(c.practice())return aim(delta);
        double speed=f.type==LANCER || f.type==RATCHET?TurretShot.speed(f.type):0;
        double ahead=lead.ticks(delta.x,delta.y,delta.z,target.getBbWidth()*.5,
            fixedTicks(),f.type==LANCER?.5:7./16,speed);
        Vec3 future=delta.add(lead.vx*ahead,0,lead.vz*ahead);
        // Never swing round the foot when a close runner crosses underneath.
        if(future.dot(delta)<=0)return false;
        return aim(future) && Math.abs(CombatRay.yaw(f,future))<=c.arc() &&
            future.horizontalDistance()>=c.dead()*.85;
    }
    private void warn(boolean lock){
        var cap=muzzle(f,axis(),second);
        TurretShot.sound(f,cap,lock?FIX:f.type==TORCHJET && !c.practice()?JET_VALVE:AIM,
            .95f,second?1.18f:1f);
        if(target instanceof ServerPlayer p){
            var toward=p.getBoundingBox().getCenter().subtract(cap).normalize();
            var point=p.getEyePosition().subtract(toward.scale(.94));
            ShotVisual.caution(f,p,point.add(0,-.16,0),toward,lock);
            if(!second)f.hint(p,switch(f.type){
                case TORCHJET -> lock?"Сопло открыто · уйди за угол!":"Клапан огнемёта · укройся или в воду";
                case RAILGUN -> lock?"Рельсотрон · сейчас в сторону!":"Рельсотрон заряжается · спрячься за опорой";
                case SQUALL -> "Раскрутка · присядь за щитом";
                default -> lock?"Щелчок · щит или в сторону!":"Под прицелом · уйди за укрытие";
            });
        }
    }

    private boolean eligible(Base b,LivingEntity e,boolean sight){
        return CombatSafety.decide(c,b,e,discharged,sight)!=DENY;
    }
    private LivingEntity choose(Base b){
        var bounds=new AABB(f.at).inflate(c.range());
        var mount=pivot(f);
        LivingEntity best=null;
        double limit=Double.MAX_VALUE;
        if(!c.practice() && !c.monsters()){
            // In a player-only lane do not walk every mob section in a
            // large sphere. Keep the same cone, visibility and safety
            // tests, including the re-check at the moment of firing.
            for(var p:f.level().players()){
                if(!bounds.intersects(p.getBoundingBox()) || p.isSpectator() || !p.isAlive())continue;
                double d=p.distanceToSqr(mount);
                if(d<limit && c.inside(p) && eligible(b,p,true)){best=p;limit=d;}
            }
            return best;
        }
        var entities=new ArrayList<LivingEntity>(12);
        f.level().getEntities(EntityTypeTest.forClass(LivingEntity.class),bounds,
            e->(c.practice()?e instanceof ArmorStand:e instanceof Enemy) &&
                !e.isSpectator() && e.isAlive() && c.inside(e),entities,16);
        for(var e:entities){
            double d=e.distanceToSqr(mount);
            if(d<limit && eligible(b,e,true)){best=e;limit=d;}
        }
        return best;
    }
    private Hit sight(Base home){
        Vec3 eye=operator.getEyePosition();
        return scan(f,home,eye,eye.add(operator.getLookAngle().scale(c.range()+3.)),true,true,operator);
    }
    private boolean direct(Base home){
        if(operator==null)return true;
        var aim=sight(home);
        if(!aim.sees(target))return false;
        // Correct only for the difference between the rear sight and the
        // actual guide. The operator must keep the crosshair on a real body.
        var eye=operator.getEyePosition();
        var axis=operator.getLookAngle();
        var delta=target.getBoundingBox().getCenter().subtract(eye);
        return aim(eye.add(axis.scale(delta.dot(axis))).subtract(pivot(f)));
    }
    private void begin(LivingEntity e,long time){
        target=e;
        lead.clear();
        sample(time);
        c.detected(e,time);
        if(e!=null && !c.practice())CombatSafety.follow(f,e);
        f.started=time;
        state(SEEK,time);
        warn(false);
    }
    private void idle(long t,Base b){
        if(!c.ready() || c.empty() || t<readyAt){turn(0,c.empty()?-12:0);return;}
        if(pending){pending=false;begin(null,t);return;}
        if(c.purge()){turn(0,0);return;}
        if(c.manual()){
            if(operator==null){turn(0,-6);return;}
            var h=sight(b);
            Vec3 v=h.at().subtract(pivot(f));
            if(v.lengthSqr()>.2)aim(v);
            if(h.entity() instanceof LivingEntity e && eligible(b,e,true))begin(e,t);
            return;
        }
        if(Math.floorMod(t+f.at.hashCode(),f.type==RAILGUN?4:2)!=0)return;
        var selected=choose(b);
        if(selected!=null){begin(selected,t);return;}
        // Unattributed activity can only take the slack out of the drive.
        // The small search movement cannot authorise a shot or expose a name.
        if(!c.practice() && SignalLine.hits(f)>0)turn(Math.sin(t*.09)*Math.min(c.arc(),12),4);
        else turn(0,0);
    }
    private void charging(long t,Base b){
        c.chargeRails();
        if(c.practice())return;
        long age=t-f.started;
        Vec3 mouth=muzzle(f,axis(),false);
        if(age<=c.wind() && (age-1)%6==0)
            TurretShot.sound(f,mouth,RAIL_CHARGE,1f,.84f+.42f*age/c.wind());
        if(phase!=FIXED || t>=lockUntil || (t-phaseAt)%3!=0)return;
        var end=mouth.add(axis().scale(c.range()-7./16));
        var ray=scan(f,b,mouth,end,true,true);
        // Same locked axis as the discharge. Never put a sight marker
        // behind a wall or on a player who has dodged out of the way.
        ShotVisual.sweep(f,Form.SIGHT,mouth,ray.at(),ShotVisual.End.AIR,0);
    }
    private void track(long t,Base b){
        boolean railLock=phase==FIXED && f.type==RAILGUN && !c.practice();
        if(target!=null && !(railLock?CombatSafety.committed(c,b,target):eligible(b,target,true))){
            reset(t);
            return;
        }
        if(target!=null && !c.practice() && !discharged)CombatSafety.follow(f,target);
        if(f.type==RAILGUN)charging(t,b);
        if(!railLock)sample(t);
        if(phase==FIXED){
            if(operator!=null){
                if(!sight(b).sees(target) || t>phaseAt+44){reset(t);return;}
                if(!manualClick)return;
            }
            if(t>=lockUntil)launch(t,b);
            return;
        }
        boolean on;
        if(operator!=null){
            if(!sight(b).sees(target)){reset(t);return;}
            on=direct(b);
        }else on=target==null?turn(0,0):intercept();
        if((t-f.started)%5==0){
            Vec3 point=muzzle(f,axis(),second);
            ShotVisual.flash(f,Form.LATCH,point,axis(),second?1:0);
        }
        int lag=fixedTicks();
        long fireAt=second?secondAt:f.started+c.wind();
        if(t>fireAt+(second?0:12)){reset(t);return;}
        if(on && t>=fireAt-lag){
            state(FIXED,t);
            lockUntil=t+lag;
            if(second && lockUntil>secondAt+3){reset(t);return;}
            warn(true);
            if(operator!=null)f.hint(operator,"Прицел зафиксирован · ПКМ для выстрела");
        }
    }

    private boolean mayLaunch(Base b){
        if(!f.n.active || !f.n.livePort() || !f.enabled || !f.live || f.jam || f.sabotaged() || phase!=FIXED ||
            !c.poweredToFire() || !c.bound(b) || f.n.grid==null || !f.n.grid.current() ||
            PracticeBench.range(f,f.at)!=b || f.service().reserved(f.at) || !second && (!c.ready() || c.empty()))return false;
        if(operator!=null && (!operating(operator) || !sight(b).sees(target)))return false;
        if(target==null)return c.practice() || c.purge();
        if(f.type==RAILGUN && !c.practice()){
            if(!CombatSafety.committed(c,b,target))return false;
        }else if(!eligible(b,target,true))return false;
        var origin=muzzle(f,axis(),second);
        var end=origin.add(axis().scale(c.range()-(f.type==LANCER?.5:7./16)));
        var projected=f.type==TORCHJET && !c.practice()?spray(f,b,origin,end,true):scan(f,b,origin,end,true,true);
        // A dodge after the click still spends a shot. An intervening body
        // does not. It cannot inherit the original target's authorisation.
        if(projected.kind()==Kind.BODY && projected.entity()!=target)return false;
        if(projected.kind()==Kind.VEIL || projected.at().distanceToSqr(origin)<.02)return false;
        // The nozzle is a fan, not a bullet. A clean central ray can
        // pass beside a runner while the same swept sector still reaches
        // them. puff() checks the true mouth-to-body route separately.
        return true;
    }
    private void launch(long t,Base b){
        if(!mayLaunch(b)){reset(t);return;}
        if(!second){
            if(!c.practice() && !c.purge()){
                var approved=target;
                var candidate=new CombatSafety.Operation(f,b,approved);
                if(!candidate.start() || target!=approved || !mayLaunch(b) || !candidate.who.equals(approved.getUUID())){
                    candidate.finish(false);
                    reset(t);
                    return;
                }
                op=candidate;
                CombatSafety.control(f,target);
            }
            c.paid();
            discharged=true;
            paired=f.type==RATCHET;
            if(paired)secondAt=t+Rules.RATCHET_PAIR.get();
            if(!c.practice()){
                c.trace(Combat.USED,null);
                if(!c.purge())SignalLine.report(f,switch(f.type){
                    case RATCHET -> "Сработала пара";
                    case SQUALL -> "Воздушный толчок";
                    case TORCHJET -> "Открыт огненный клапан";
                    case RAILGUN -> "Разряд рельсотрона";
                    default -> "Одиночный выстрел";
                });
            }
        }
        state(SHOT,t);
        shotAt=t;
        var axis=axis();
        var mouth=muzzle(f,axis,second);
        c.fired(target);
        if(f.type==TORCHJET && !c.practice()){
            jet=new TurretJet(c,axis,target,op);
            jet.step(b,0);
            return;
        }
        var sound=switch(f.type){
            // The second round has a distinct event, not a second sound.
            // A dry run and a barrel purge can never claim a real volley.
            case RATCHET -> c.practice()?CONTACT:second && !c.purge() && target!=null?BURST_FOLLOW:BURST;
            case LANCER -> FIRE;
            case RAILGUN -> c.practice()?CONTACT:RAIL_SHOT;
            case TORCHJET -> CONTACT;
            default -> GUST;
        };
        TurretShot.sound(f,mouth,sound,c.practice()?.56f:1f,second?1.12f:1f);
        if(f.type==SQUALL)TurretGust.puff(c,b,axis,target,op);
        else if(c.practice())ShotVisual.flash(f,Form.BLANK,mouth,axis,1);
        else if(f.type==RAILGUN)new TurretShot(c,axis,false,op).step(target,b,true);
        else shot=new TurretShot(c,axis,second,op);
    }
    private void travel(long t,Base b){
        if(jet!=null){
            if(t-shotAt>=jet.duration){
                var cap=muzzle(f,axis(),false);
                ShotVisual.flash(f,Form.VENT,cap,axis(),0);
                reset(t);
            }else if(f.n.allocated<Combat.draw(f.type,true))reset(t);
            else jet.step(b,(int)(t-shotAt));
            return;
        }
        if(f.type==RAILGUN){
            if(t-shotAt>=4)reset(t);
            return;
        }
        if(target!=null && !eligible(b,target,false)){reset(t);return;}
        boolean sees=target==null || eligible(b,target,true);
        if(!sees)paired=false;
        if(paired && !second)sample(t);
        var flight=shot;
        if(flight!=null && flight.step(target,b,sees)){
            // Flight time varies with range. Leave ten ticks after a real
            // impact before firing again, not just between muzzle flashes.
            if(paired && !second && flight.contacted)secondAt=Math.max(secondAt,t+10);
            shot=null;
        }
        if(t-shotAt<4)return;
        if(paired && !second){
            if(shot!=null)return;
            second=true;
            state(CROSS,t);
            track(t,b);
        }else if(shot==null)reset(t);
    }
    private void show(long t){
        boolean input=f.input() || SignalLine.hits(f)>0;
        // A live beam can report a real crossing on the very tick the
        // spring wakes up, or a second visitor during its 48-tick hold.
        // Keep one fresh contact through winding, never through an outage,
        // disconnection, jam or a shot. An old high level is not a contact.
        if(!input || phase!=REST)winding=false;
        else if(!pulse || SignalLine.freshBeam(f,t))winding=true;
        pulse=input;
        if(phase==REST && (pending || winding && t>=readyAt)){
            winding=false;
            handWound=pending;
            pending=false;
            state(SHOW,t);
            f.n.sound(CONTACT);
        }else if(phase==SHOW){
            long elapsed=t-phaseAt;
            // A blank is mechanical. No target, projectile, ammo or damage path.
            // The spare twin-barrel bit is the striker, so a client looking
            // round the corner late never replays the sound or muzzle flash.
            second=elapsed>=4 && elapsed<7;
            turn(elapsed<12?14:7,second?11:4);
            if(elapsed==4){
                var tip=muzzle(f,unit(f,yaw,pitch),false);
                f.n.sound(FIRE);
                c.blank();
                // The flag stays visible. A blank never gains a flight.
                ShotVisual.flash(f,Form.BLANK,tip,unit(f,yaw,pitch),0);
            }
            if(elapsed>=27){state(SPRING_BACK,t);f.n.sound(SPRING);}
        }else if(phase==SPRING_BACK){
            turn(0,0);
            if(t-phaseAt>=9){state(REST,t);readyAt=t+7;}
        }else turn(0,0);
    }
    void step(long t){
        if(last<0 || t!=last+1){
            if(last>=0)clear();
            readyAt=t+5;
            if(f.type==DUMMY)pulse=true; // Suppress a pre-existing redstone level.
        }
        last=t;
        Base b=PracticeBench.range(f,f.at);
        if(!c.bound(b) || !f.n.active || f.n.grid==null || !f.n.grid.current() || !f.n.livePort() || f.service().reserved(f.at)){
            clear();return;
        }
        if(f.type==DUMMY){show(t);return;}
        if(operator!=null && (!operating(operator) || operator.containerMenu!=operator.inventoryMenu || c.empty() && phase!=SHOT)){
            if(f.owner(operator))f.hint(operator,c.empty()?"Лоток пуст · сними охрану и пополни заряды с тыла":"Рычаги отпущены");
            clear();return;
        }
        if(c.manual() && operator==null && phase!=REST){clear();return;}
        var desk=f.group.desk(f);
        if(!c.practice() && !c.purge() && desk!=null && (!desk.live || desk.jam || desk.mode==3)){
            clear();return;
        }
        switch(phase){
            case REST -> idle(t,b);
            case SEEK,FIXED,CROSS -> track(t,b);
            case SHOT -> travel(t,b);
            case RETURN -> {
                boolean ended=turn(0,c.empty()?-12:0);
                if(ended && t-phaseAt>=5)state(REST,t);
            }
            default -> clear();
        }
    }
}
