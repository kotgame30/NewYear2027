package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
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
    private int id=-1;
    private int lastTick=-1;
    Guard(Station line){f=line;plate=f.type==SNARE;}
    int capacity(){return plate?Rules.NET_SEATS.get():Rules.GUARD_SEATS.get();}
    private int waitTicks(){return plate?Rules.NET_WARNING.get():Rules.GUARD_WARNING.get();}
    private boolean people(){return f.mode==CONFIRMED || f.mode==INTRUSION;}
    boolean arm(ServerPlayer p){
        if(!f.owner(p))return false;
        if(f.charge<=0){f.hint(p,plate?"Нужна нить":"Загрузите снежки");return false;}
        var b=f.service().store.at(f.at);
        if(people() && (b==null || !b.owner().equals(p.getUUID()) || b.detached())){
            f.hint(p,"Для охраны от игроков зарегистрируйте своё убежище");return false;
        }
        claim=people()?b.id():null;return true;
    }
    boolean refill(ServerPlayer p,ItemStack item){
        if(!item.is(plate?Items.STRING:Items.SNOWBALL))return false;
        if(f.charge>=capacity()){f.hint(p,"Кассета заполнена");return true;}
        if(f.started>=0){f.hint(p,"Сначала остановите механизм");return true;}
        int supplied=Math.min(item.getCount(),capacity()-f.charge);
        item.consume(supplied,p);f.charge+=supplied;
        f.revokeOrder();
        f.n.persist();f.n.sound(RELOAD);f.hint(p,stock());return true;
    }
    String stock(){return (plate?"Петли · ":"Снежки · ")+f.charge+" / "+capacity();}
    String status(){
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
        var service=f.service();
        if(!f.live || f.jam || !f.n.active || !f.n.livePort() || service==null || service.paused() ||
            service.reserved(f.at) || !Sensors.valid(f,target) || f.n.owner()==null || target.isInvulnerable())return false;
        if(service.store.at(target.blockPosition())!=home || home!=null &&
            (home.detached() || !home.owner().equals(f.n.owner()) || !service.online(home)))return false;
        if(target instanceof ServerPlayer p){
            if(home==null || p.isCreative() || !p.isAlive() || !p.getServer().isPvpAllowed() ||
                service.protectedPlayer(p) || p.isInvulnerable() || p.getAbilities().invulnerable)return false;
            var master=p.getServer().getPlayerList().getPlayer(f.n.owner());
            if(master==null || service.protectedPlayer(master) || !friend &&
                (Sensors.trusted(f,p) || !master.canHarmPlayer(p) || master.isAlliedTo(p)))return false;
        }
        return true;
    }
    static boolean allowed(Station f,LivingEntity e,Hazard cause,UUID op,boolean applied){
        var b=f.service().store.at(f.at);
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
        if(e.isInvisible() || !Sensors.sector(f,e,Rules.GUARD_RANGE.get(),.822))return false;
        var aim=e.getBoundingBox().getCenter().subtract(Sensors.origin(f));
        return Math.abs(aim.y)<=aim.horizontalDistance()*.55;
    }
    private boolean smaller(Entity e,LivingEntity old) {
        return old==null || e.position().distanceToSqr(f.at.getCenter())<old.position().distanceToSqr(f.at.getCenter());
    }
    private LivingEntity select(Base home){
        int r=Rules.GUARD_RANGE.get();
        var area=plate?new AABB(f.at).inflate(.12):new AABB(f.at).inflate(r);
        var list=new ArrayList<LivingEntity>(12);
        f.level().getEntities(EntityTypeTest.forClass(LivingEntity.class),area,e->candidate(e,home),list,12);
        LivingEntity best=null;
        for(var e:list)if(smaller(e,best))best=e;
        return best;
    }
    void clear(){
        f.started=-1;id=-1;f.angle=12;f.pitch=6;f.lit=false;f.severity=0;
    }
    void survey(ServerPlayer p){
        if(plate){Sensors.ring(f,p,1);return;}
        var dir=Sensors.front(f);
        var right=new Vec3(-dir.z,0,dir.x);
        for(int i=1;i<=Rules.GUARD_RANGE.get();i++)for(int j=-1;j<=1;j++){
            var point=Sensors.origin(f).add(dir.scale(i)).add(right.scale(j*.68*i));
            if(point.distanceToSqr(Sensors.origin(f))<=Math.pow(Rules.GUARD_RANGE.get(),2) &&
                Sensors.clear(f,Sensors.origin(f),point))Sensors.mark(f,p,point);
        }
    }
    private void aim(LivingEntity target) {
        if(plate)return;
        var dir=Sensors.front(f);var offset=target.getBoundingBox().getCenter().subtract(Sensors.origin(f));
        double phi=Math.atan2(offset.dot(new Vec3(-dir.z,0,dir.x)),offset.dot(dir));
        f.angle=12+(int)Math.round(Math.toDegrees(phi)/3);
        f.pitch=6+(int)Math.round(Math.toDegrees(Math.atan2(-offset.y,offset.horizontalDistance()))/5);
    }
    private void fire(LivingEntity e,long t,Base home){
        UUID op=UUID.randomUUID();
        var cause=plate?Hazard.SNARE:Hazard.SNOW;
        if(!allowed(f,e,cause,op,false) || !candidate(e,home) || !playerGate(home) || f.charge==0 || !f.enabled){
            clear();return;
        }
        f.charge--;cool=f.service().store.until(plate?Rules.NET_COOL.get():Rules.GUARD_COOL.get());
        f.n.persist();protect(f,e);
        Vec3 point=e.getBoundingBox().getCenter();
        var origin=Sensors.origin(f);
        if(!plate)for(int i=1;i<13;i++){
            var v=origin.lerp(point,i/12d);
            f.level().sendParticles(ParticleTypes.SNOWFLAKE,v.x,v.y,v.z,2,.022,.022,.022,.01);
        }
        f.level().playSound(null,f.at,plate?SoundEvents.TRIPWIRE_ATTACH:SoundEvents.SNOW_GOLEM_SHOOT,SoundSource.BLOCKS,.74f,.85f);
        f.level().sendParticles(plate?ParticleTypes.POOF:ParticleTypes.ITEM_SNOWBALL,point.x,plate?e.getY()+.18:point.y,point.z,
            11,.29,.2,.29,.07);
        if(f.mode!=PRACTICE){
            boolean shield=!plate && e.isBlocking() && e.getLookAngle().dot(origin.subtract(point).normalize())>.3;
            if(!shield){
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                    plate?Rules.NET_SLOW.get():Rules.GUARD_SLOW.get(),plate?2:1,false,true));
                if(!plate && e instanceof Enemy && Rules.GUARD_MOB.get()>0)
                    e.hurt(f.level().damageSources().freeze(),Rules.GUARD_MOB.get());
            }
        }
        allowed(f,e,cause,op,true);
        SignalLine.report(f,plate?"Сработала петля":"Снежный залп");
        clear();f.until=t+12;f.lit=true;f.severity=2;
    }
    void step(long t) {
        if(!f.live || f.jam){clear();f.until=0;return;}
        // No recovery of half-completed aim after a gap in the ticking set.
        if(lastTick+1!=(int)t)clear();
        lastTick=(int)t;
        if(f.until>t){f.lit=true;return;}
        if(f.charge<=0 || f.clock()<cool) {clear();return;}
        if(f.started<0 && Math.floorMod(t+f.at.hashCode(),plate?2:5)!=0)return;
        var home=f.service().store.at(f.at);
        var desk=f.group.desk(f);
        if(desk!=null && (!desk.live || desk.mode==3) || !playerGate(home)){clear();return;}
        if(id==-1) {
            var e=select(home);
            if(e==null)return;
            f.started=t;id=e.getId();f.lit=true;f.severity=1;
            f.n.sound(TRIP_WARNING);
        }
        if(!(f.level().getEntity(id) instanceof LivingEntity e) || !candidate(e,home)){
            clear();return;
        }
        if((t-f.started)%3==0)aim(e);
        if((t-f.started)%6==0){
            Vec3 q=plate?Vec3.atBottomCenterOf(f.at).add(0,.35,0):Sensors.origin(f);
            f.level().sendParticles(ParticleTypes.ELECTRIC_SPARK,q.x,q.y,q.z,4,.06,.09,.06,.045);
        }
        if(t-f.started>=waitTicks())fire(e,t,home);
    }
}
