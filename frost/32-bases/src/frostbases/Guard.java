package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.*;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import frostbases.api.ShelterEvents;
import frostbases.api.ShelterEvents.Hazard;
import static frostbases.PowerType.*;
import static frostbases.EquipmentSeries.Signal.*;

/** Shared safety and local counterplay. Never installs an artificial player, awards XP,
 * writes to an inventory or sends an attack to a chunk outside the loaded footprint. */
final class Guard {
    private static final int MOBS=0, CONFIRMED=1, INTRUSION=2, PRACTICE=3;
    private static final Map<LivingEntity,Long> RESPITE=new WeakHashMap<>();
    private final Station f;
    private final boolean plate;
    private UUID claim;
    private long cool;
    private final TurretLead lead=new TurretLead();
    static void freshRun(ServerPlayer p){RESPITE.remove(p);AirContact.freshRun(p);}
    private int id=-1;
    private int lastTick=-1;
    private boolean awaitingPower,turning;
    private static final EquipmentSeries.Signal[] COLD={FREEZE_SHOT_1,FREEZE_SHOT_2,FREEZE_SHOT_3};
    /** Scoped to one running world. Keep only the next take at recent
     * emplacements: the range rebuilds the launcher after each target,
     * and a loaded gun may also be heard after a chunk round-trip. */
    static final class SnowTakes {
        private final LinkedHashMap<Long,Integer> next=new LinkedHashMap<>();
        EquipmentSeries.Signal fire(BlockPos at){
            long key=at.asLong();
            int take=next.getOrDefault(key,Math.floorMod(at.hashCode(),COLD.length));
            next.putLast(key,(take+1)%COLD.length);
            if(next.size()>256)next.pollFirstEntry();
            return COLD[take];
        }
        void clear(){next.clear();}
    }
    private long retryAt, shortageEnd;
    // Load is settled before selection. On the first tick reserve the full
    // aiming draw. Do not ring the warning on every attempt with a weak feed.
    void supplied(boolean paid){
        if(!plate && f.enabled && f.live && !paid && f.started>=0 && flight==null){
            retryAt=f.clock()+40;
            shortageEnd=f.clock()+120;
        }
    }
    boolean shortOfPower(){return shortageEnd>0 && f.enabled && shortageEnd>f.clock();}
    String shortage(){return "На залп нужно "+f.type.operatingDraw(true)+" FE/т · разгрузи линию";}
    // Once fired, only a finite arc remains. No projectile entity, ticket,
    // target position history or resumption of shots across a save boundary.
    private record Flight(Vec3 start,Vec3 end,long launched,int ticks,UUID op,UUID target) {
        Vec3 point(int step){
            double x=Math.clamp(step,0,ticks)/(double)ticks;
            double rise=Math.min(.46,ticks*.042);
            return start.lerp(end,x).add(0,4*x*(1-x)*rise,0);
        }
    }
    private Flight flight;
    Guard(Station line){f=line;plate=f.type==SNARE;}
    int capacity(){return plate?Rules.NET_SEATS.get():Rules.GUARD_SEATS.get();}
    private int waitTicks(){return plate?Rules.NET_WARNING.get():Rules.GUARD_WARNING.get();}
    private boolean people(){return f.mode==CONFIRMED || f.mode==INTRUSION;}
    boolean arm(ServerPlayer p){
        if(!f.owner(p))return false;
        if(f.charge<=0){f.hint(p,plate?"Нужна нить":"Загрузите снежки");return false;}
        var b=PracticeBench.range(f,f.at);
        if(people() && (b==null || !b.owner().equals(p.getUUID()) || b.detached())){
            f.hint(p,"Для охраны от игроков зарегистрируйте своё убежище");return false;
        }
        claim=people()?b.id():null;return true;
    }
    boolean refill(ServerPlayer p,ItemStack item){
        if(!item.is(plate?Items.STRING:Items.SNOWBALL))return false;
        if(!item.getComponentsPatch().isEmpty()){f.hint(p,"Нужен обычный боеприпас без меток");return true;}
        if(f.charge>=capacity()){f.hint(p,"Кассета заполнена");return true;}
        if(f.started>=0){f.hint(p,"Сначала остановите механизм");return true;}
        int supplied=Math.min(item.getCount(),capacity()-f.charge);
        item.consume(supplied,p);f.charge+=supplied;
        f.revokeOrder();
        f.n.persist();f.n.sound(RELOAD);
        if(f.n.series()==EquipmentSeries.DESPICABLE)WorkshopBeat.tell(f.n,p,WorkshopBeat.Moment.FED);
        if(f.owner(p))f.hint(p,stock());
        return true;
    }
    boolean unload(ServerPlayer p){
        if(!f.owner(p) || f.enabled || f.charge<=0 || f.started>=0 || flight!=null)return false;
        int n=f.charge;f.charge=0;f.revokeOrder();f.n.persist();f.n.sound(RELOAD);
        Fittings.give(p,new ItemStack(plate?Items.STRING:Items.SNOWBALL,n));return true;
    }
    String stock(){return (plate?"Петли · ":"Снежки · ")+f.charge+" / "+capacity();}
    String status(){
        if(flight!=null)return "Снежок в полёте";
        if(f.charge<=0)return plate?"Нужна нить":"Нет снежков";
        if(f.started>=0)return plate?"Зацеп":"Захват цели";
        if(f.clock()<cool)return "Возврат · "+((cool-f.clock()+19)/20)+" с";
        return f.mode==CONFIRMED?"Жду два сигнала":"Под охраной";
    }
    void save(CompoundTag tag){
        if(claim!=null)tag.putUUID("bound",claim);
        tag.putLong("ready",cool);
    }
    void load(CompoundTag tag){
        claim=tag.hasUUID("bound")?tag.getUUID("bound"):null;
        f.charge=Math.min(f.charge,capacity());cool=tag.getLong("ready");
        if(people() && claim==null)f.enabled=false;
    }
    static boolean boundary(Station f,Base home,LivingEntity target,boolean friend){
        return boundary(f,home,target,friend,false);
    }
    /** Only gas already carried out of the nozzle can outlast the motor.
     * The distributor still has to be present in a live, authorised area. */
    static boolean mistBoundary(Station f,Base home,LivingEntity target,boolean friend){
        return (f.air!=null || f.still!=null) && boundary(f,home,target,friend,true);
    }
    private static boolean boundary(Station f,Base home,LivingEntity target,boolean friend,boolean released){
        var service=f.service();
        if(!released && (!f.live || f.jam) || !f.n.active || !f.n.livePort() || service==null || service.paused() ||
            service.reserved(f.at) || !Sensors.valid(f,target) || f.n.owner()==null || target.isInvulnerable())return false;
        if((home==null?service.store.at(target.blockPosition()):PracticeBench.range(f,target.blockPosition()))!=home || home!=null &&
            (home.detached() || !home.owner().equals(f.n.owner()) || !service.online(home)))return false;
        if(target instanceof ServerPlayer p){
            // Alchemy may be tried on yourself outside a registered shelter.
            // No other player can be affected there, even when the owner is online.
            if(home==null && (!friend || !f.n.owner().equals(p.getUUID())) || p.isCreative() || !p.isAlive() || !p.getServer().isPvpAllowed() ||
                service.protectedPlayer(p) || p.isInvulnerable() || p.getAbilities().invulnerable)return false;
            var master=p.getServer().getPlayerList().getPlayer(f.n.owner());
            if(master==null || service.protectedPlayer(master))return false;
            // VIEW reads one dial. A delivery, door key, vault right or matching
            // label cannot immunise anybody. White mist already in the room
            // still blocks the route optically, including for its owner.
            if((!friend || f.still!=null && f.still.mix()!=Still.WHITE) && Combat.passage(f,p))return false;
            if(!friend){
                if(YardPractice.owns(p,f.n.owner()))return false;
                // Preserve the advertised legacy read exemption of THIS
                // snare or snow thrower, never the rest of the line.
                if(f.guard!=null && f.guestRole==GuestRole.VIEW && p.getUUID().equals(f.guest) &&
                    f.guestEnd>f.clock())return false;
                boolean localDrill=master==p && YardPractice.raiding(p);
                if(!localDrill && (!master.canHarmPlayer(p) || !p.canHarmPlayer(master) ||
                    master.isAlliedTo(p) || p.isAlliedTo(master)))return false;
            }
        }
        return true;
    }
    static boolean allowed(Station f,LivingEntity e,Hazard cause,UUID op,boolean applied){
        var b=PracticeBench.range(f,f.at);
        return !NeoForge.EVENT_BUS.post(new ShelterEvents.Defence(op,f.n.owner(),b==null?null:b.id(),
            f.serial,e.getUUID(),cause,applied)).isCanceled();
    }
    static boolean resting(Station f,LivingEntity e){
        return RESPITE.getOrDefault(e,0L)>f.clock();
    }
    static void protect(Station f,LivingEntity e){
        RESPITE.put(e,f.service().store.until(Rules.GAP.get()));
    }
    private boolean playerGate(Base home){
        if(!people())return true;
        if(home==null || !home.id().equals(claim) || !home.owner().equals(f.n.owner()) || home.detached())return false;
        if(f.mode!=CONFIRMED)return true;
        var desk=f.group.desk(f);
        return desk==null?SignalLine.hits(f)>=2:desk.live && desk.lit && desk.severity==2;
    }
    private boolean candidate(LivingEntity e,Base home){
        if(f.mode==PRACTICE?!(e instanceof ArmorStand):f.mode==MOBS?!(e instanceof Enemy):!(e instanceof ServerPlayer))return false;
        if(resting(f,e) || !boundary(f,home,e,false))return false;
        if(plate)return e.onGround() && e.getBoundingBox().intersects(
            new AABB(f.at).deflate(.08,0,.08).setMaxY(f.at.getY()+.31));
        if(e.isInvisible() || !Sensors.sector(f,e,Rules.GUARD_RANGE.get(),.76))return false;
        var aim=e.getBoundingBox().getCenter().subtract(Sensors.origin(f));
        return Math.abs(aim.y)<=aim.horizontalDistance()*.55;
    }
    private boolean smaller(Entity e,LivingEntity old) {
        return old==null || e.position().distanceToSqr(f.at.getCenter())<old.position().distanceToSqr(f.at.getCenter());
    }
    private LivingEntity select(Base home){
        int r=Rules.GUARD_RANGE.get();
        var area=plate?new AABB(f.at).inflate(.12):new AABB(f.at).inflate(r);
        LivingEntity best=null;
        if(people()){
            for(var p:f.level().players())
                if(area.intersects(p.getBoundingBox()) && smaller(p,best) && candidate(p,home))best=p;
            return best;
        }
        var list=new ArrayList<LivingEntity>(12);
        f.level().getEntities(EntityTypeTest.forClass(LivingEntity.class),area,e->candidate(e,home),list,12);
        for(var e:list)if(smaller(e,best))best=e;
        return best;
    }
    void clear(){
        awaitingPower=false;
        if(!f.enabled){shortageEnd=0;retryAt=0;}
        lead.clear();flight=null;f.started=-1;id=-1;f.angle=12;f.pitch=6;f.lit=false;f.severity=0;
    }
    void survey(ServerPlayer p){
        if(plate){Sensors.ring(f,p,1);return;}
        var dir=Sensors.front(f);
        var right=new Vec3(-dir.z,0,dir.x);
        for(int i=1;i<=Rules.GUARD_RANGE.get();i++)for(int j=-1;j<=1;j++){
            var point=Sensors.origin(f).add(dir.scale(i)).add(right.scale(j*.85*i));
            if(point.distanceToSqr(Sensors.origin(f))<=Math.pow(Rules.GUARD_RANGE.get(),2) &&
                Sensors.clear(f,Sensors.origin(f),point))Sensors.mark(f,p,point);
        }
    }
    private void aim(LivingEntity target) {
        if(plate)return;
        int yaw=f.angle,pitch=f.pitch;
        var dir=Sensors.front(f);var offset=target.getBoundingBox().getCenter().subtract(Sensors.origin(f));
        double phi=Math.atan2(offset.dot(new Vec3(-dir.z,0,dir.x)),offset.dot(dir));
        f.angle=12+(int)Math.round(Math.toDegrees(phi)/3);
        f.pitch=6+(int)Math.round(Math.toDegrees(Math.atan2(-offset.y,offset.horizontalDistance()))/5);
        if(!turning && (yaw!=f.angle || pitch!=f.pitch)){
            turning=true;
            TurretShot.sound(f,Sensors.origin(f),AIM,.68f,1f);
        }
    }
    private void fire(LivingEntity e,long t,Base home){
        UUID op=UUID.randomUUID();
        var cause=plate?Hazard.SNARE:Hazard.SNOW;
        if(!allowed(f,e,cause,op,false) || !candidate(e,home) || !playerGate(home) || f.charge==0 || !f.enabled){
            clear();return;
        }
        f.charge--;cool=f.service().store.until(plate?Rules.NET_COOL.get():Rules.GUARD_COOL.get());
        if(f.mode!=PRACTICE)f.leaveMark(false);
        else f.n.persist();
        if(plate)f.n.sound(NOOSE_DRAW);
        SignalLine.report(f,plate?"Сработала петля":"Снежный залп");
        if(plate){impact(e,t,op);return;}
        aim(e);
        var start=Sensors.origin(f);
        var end=e.getBoundingBox().getCenter();
        // Use the last two visible positions. Snow is still an arc,
        // never a homing missile. A turn after launch avoids the hit.
        var delta=end.subtract(start);
        double speed=Rules.SNOW_SPEED.get()/20.;
        double ahead=lead.ticks(delta.x,delta.y,delta.z,e.getBbWidth()*.5,0,0,speed);
        var aim=delta.add(lead.vx*ahead,0,lead.vz*ahead);
        if(aim.dot(delta)>0){
            if(aim.length()>Rules.GUARD_RANGE.get())aim=aim.normalize().scale(Rules.GUARD_RANGE.get());
            end=start.add(aim);
        }
        int ticks=Math.clamp((int)Math.ceil(start.distanceTo(end)/speed),2,28);
        flight=new Flight(start,end,t,ticks,op,e.getUUID());
        ShotVisual.flash(f,ShotVisual.Form.MUZZLE,start,flight.point(1).subtract(start),3);
        TurretShot.sound(f,start,f.service().snowTakes.fire(f.at),.81f,1f);
        f.severity=3;f.lit=true;
    }
    private void ice(Vec3 from,Vec3 to,ShotVisual.End end){
        ShotVisual.sweep(f,ShotVisual.Form.ICE,from,to,end,0);
    }
    private void recoil(long t){
        clear();f.until=t+8;f.lit=true;f.severity=2;
    }
    private void travel(long t){
        var s=flight;
        int age=(int)(t-s.launched);
        var home=PracticeBench.range(f,f.at);
        var desk=f.group.desk(f);
        if(age<1 || age>s.ticks || !f.enabled || !playerGate(home) || desk!=null && (!desk.live || desk.mode==3)
            || !(f.level().getEntity(id) instanceof LivingEntity e) || !s.target.equals(e.getUUID())
            || !boundary(f,home,e,false)){clear();return;}
        var a=s.point(age-1);var b=s.point(age);
        var cell=BlockPos.containing(b);
        if(!f.here(cell) || f.service().reserved(cell) || PracticeBench.range(f,cell)!=home){
            ice(a,a,ShotVisual.End.FADE);recoil(t);return;
        }
        if(!Sensors.clear(f,a,b)){
            // Smoke can end a line of sight without being a solid impact.
            // The target did not take a hit. Snow crumbles on the
            // obstacle without a fake hit confirmation from the muzzle.
            ice(a,a,ShotVisual.End.FADE);recoil(t);return;
        }
        // A body across the line absorbs snow without becoming another target.
        var area=new AABB(a,b).inflate(.09);
        var screen=new ArrayList<LivingEntity>(1);
        f.level().getEntities(EntityTypeTest.forClass(LivingEntity.class),area,
            q->q!=e && !q.isSpectator() && q.isAlive() &&
                touches(q,a,b),screen,1);
        if(!screen.isEmpty()){
            var point=screen.getFirst().getBoundingBox().inflate(.09).clip(a,b).orElse(a);
            ice(a,point,ShotVisual.End.STOP);recoil(t);return;
        }
        if(touches(e,a,b) && candidate(e,home)){
            var point=e.getBoundingBox().inflate(.09).clip(a,b).orElse(a);
            boolean shield=f.mode!=PRACTICE && e.isBlocking() &&
                e.getLookAngle().dot(Sensors.origin(f).subtract(e.getBoundingBox().getCenter()).normalize())>.3;
            ice(a,point,shield?ShotVisual.End.GUARD:ShotVisual.End.CONTACT);
            if(f.mode!=PRACTICE && !shield)TurretShot.sound(f,point,FREEZE_HIT,.74f,1f);
            impact(e,t,s.op);return;
        }
        ice(a,b,age==s.ticks?ShotVisual.End.FADE:ShotVisual.End.AIR);
        if(age==s.ticks)recoil(t);
    }
    private static boolean touches(LivingEntity target,Vec3 a,Vec3 b){
        var shape=target.getBoundingBox().inflate(.09);
        return shape.contains(a) || shape.contains(b) || shape.clip(a,b).isPresent();
    }
    private void impact(LivingEntity e,long t,UUID op){
        var point=e.getBoundingBox().getCenter();
        var origin=Sensors.origin(f);
        if(plate)f.level().sendParticles(ParticleTypes.POOF,point.x,e.getY()+.18,point.z,10,.19,.16,.19,.06);
        if(f.mode!=PRACTICE){
            boolean shield=!plate && e.isBlocking() && e.getLookAngle().dot(origin.subtract(point).normalize())>.3;
            if(shield){
                TurretShot.sound(f,point,SHIELD,.71f,1f);
                if(e instanceof ServerPlayer p)PracticeBench.scored(f,p,PracticeBench.Result.BRACED);
            }else{
                protect(f,e);
                boolean slowed=e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                    plate?Rules.NET_SLOW.get():Rules.GUARD_SLOW.get(),plate?3:2,false,true));
                if(slowed && e instanceof ServerPlayer p){
                    PracticeBench.scored(f,p,PracticeBench.Result.SLOWED);
                    if(plate)WorkshopBeat.tell(f.n,p,WorkshopBeat.Moment.TAKEN);
                }
                if(!plate && e instanceof Enemy && Rules.GUARD_MOB.get()>0)
                    e.hurt(f.level().damageSources().freeze(),Rules.GUARD_MOB.get());
            }
        }
        allowed(f,e,plate?Hazard.SNARE:Hazard.SNOW,op,true);
        recoil(t);
    }
    void step(long t) {
        if(!f.live || f.jam){clear();f.until=0;return;}
        // No recovery of half-completed aim after a gap in the ticking set.
        if(lastTick+1!=(int)t)clear();
        lastTick=(int)t;
        if(flight!=null){travel(t);return;}
        if(f.until>t){f.lit=true;return;}
        if(f.charge<=0 || f.clock()<cool || f.clock()<retryAt) {clear();return;}
        if(!plate && f.started<0 && Math.floorMod(t+f.at.hashCode(),2)!=0)return;
        var home=PracticeBench.range(f,f.at);
        var desk=f.group.desk(f);
        if(desk!=null && (!desk.live || desk.mode==3) || !playerGate(home)){clear();return;}
        if(id==-1) {
            var e=select(home);
            if(e==null)return;
            f.started=t;id=e.getId();awaitingPower=true;
            if(!plate)return;
        }
        if(!(f.level().getEntity(id) instanceof LivingEntity e) || !candidate(e,home)){
            clear();return;
        }
        if(awaitingPower){
            awaitingPower=false;turning=false;shortageEnd=retryAt=0;f.started=t;
            f.lit=true;f.severity=1;f.n.sound(TRIP_WARNING);
        }
        if(!plate)lead.sample(t,e.getX(),e.getZ(),Rules.TURRET_LEAD.get()/100.);
        if((t-f.started)%3==0)aim(e);
        if(!plate && t-f.started==waitTicks()-5)TurretShot.sound(f,Sensors.origin(f),FIX,.69f,1f);
        if((t-f.started)%6==0){
            Vec3 q=plate?Vec3.atBottomCenterOf(f.at).add(0,.35,0):Sensors.origin(f);
            if(plate)f.level().sendParticles(ParticleTypes.ELECTRIC_SPARK,q.x,q.y,q.z,4,.06,.09,.06,.045);
            else ShotVisual.flash(f,ShotVisual.Form.LATCH,q,Sensors.front(f),3);
        }
        if(t-f.started>=waitTicks())fire(e,t,home);
    }
}
