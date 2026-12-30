package fw.market;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import static fw.market.Foma.Act.*;

/** Protect the forecourt, not a follower. All decisions use the parked vehicle as origin.
 * Movement and line-of-fire decisions are independent of weapon animation. */
@EventBusSubscriber(modid="frostmarket")
public final class Guard {
    private static final String BELT="fomaBelt";
    private static final int RANGE=11, CUSTOMER=6, RELOAD_TICKS=38, REST=20*180;
    private final Foma f;
    private Mob threat,injurer;
    private LivingEntity facing,punch;
    private Vec3 sound,post;
    private long scan,alertUntil,emergency,warning,release,lastInjury,nextSound;
    private long disengage;
    private long windup,nextAttack,animation,reloading,returnUntil,settle;
    private boolean fight,drawn,guns,bound;
    private int most;
    private boolean casualty,finished;
    private UUID helper;
    private boolean reckless;
    private final Map<UUID,Integer> weapons=new HashMap<>();
    private final Map<UUID,Long> warnings=new HashMap<>();
    private final Map<UUID,UUID> defenders=new HashMap<>();
    private long lastBrawl;
    private int loaded=5,spare=17,effort=12;
    private long refill;

    Guard(Foma actor){f=actor;}
    private static long now(){return Ledger.now();}
    private Vec3 center(){return f.local(0,0,0);}
    boolean inRange(LivingEntity e){
        if(!e.isAlive()||e.isRemoved()||e.level()!=f.level())return false;
        Vec3 d=e.position().subtract(center());
        return Math.abs(d.y)<=3.5&&d.horizontalDistanceSqr()<=RANGE*RANGE;
    }
    private boolean present(){
        return f==Foma.live&&!f.isRemoved()&&!f.dispute.down&&!Dispute.closed()&&!f.travelling()&&!f.parking.busy();
    }
    boolean danger(){return fight||now()<emergency||now()<alertUntil||f.dispute.reacting();}
    boolean evacuating(){return now()<emergency;}
    void flee(){
        if(!Journey.enabled()||Journey.leaving()&&!Journey.warning()||evacuating())return;
        emergency=now()+180;
        f.voice.react(f,null,"flee");
    }
    void reset(){
        holster();
        if(f.action()==HOLSTER)f.act(WAIT);
        threat=injurer=null;facing=punch=null;post=sound=null;fight=false;
        release=alertUntil=emergency=scan=animation=outOfAmmo=0;
        ignored.clear();f.feet.cancel();finishAction=retreat=0;
        nextAttack=returnUntil=settle=disengage=0;combo=0;closeStyle=false;
        defenders.clear();weapons.clear();warnings.clear();
    }
    private void bind(){
        bound=true;
        var saved=Ledger.data().getCompound(BELT);
        if(saved.contains("rest")){
            loaded=Math.clamp(saved.getInt("loaded"),0,17);
            spare=Math.clamp(saved.getInt("spare"),0,17);
            effort=Math.clamp(saved.getInt("effort"),0,12);
            refill=saved.getLong("rest");
        }
        guns=ModList.get().isLoaded("tacz");
        if(guns)try{GuardGlock.listen();}catch(RuntimeException|LinkageError bad){fallback(bad);}
    }
    // A non-tradable NPC loadout. Like the trip clock, checkpoint it with the active
    // ledger. Unloading the site, reloading the world or circling the car buys no ammo.
    private void spent(){
        refill=now()+REST;
        var r=new CompoundTag();
        r.putInt("loaded",loaded);r.putInt("spare",spare);
        r.putInt("effort",effort);r.putLong("rest",refill);
        Ledger.data().put(BELT,r);
    }
    private void fallback(Throwable bad){
        guns=false;
        f.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        System.err.println("[FrostMarket] Foma using single-target sidearm: "+bad);
    }
    private void draw(){
        if(drawn)return;
        drawn=true;
        if(guns)try{GuardGlock.draw(f,loaded);}catch(RuntimeException|LinkageError bad){fallback(bad);}
    }
    private void syncAmmo(){
        if(guns&&drawn)try{GuardGlock.setAmmo(f,loaded);}catch(RuntimeException|LinkageError bad){fallback(bad);}
    }
    private void holster(){
        if(drawn)f.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        drawn=false;reloading=0;
    }
    private boolean reload(){
        if(reloading==0){
            if(loaded>0||spare==0)return false;
            draw();
            reloading=now()+RELOAD_TICKS;
            f.act(RELOAD);f.voice.react(f,null,"reload");
            if(guns)try{GuardGlock.reload(f);}catch(RuntimeException|LinkageError bad){fallback(bad);}
            if(!guns)f.playSound(SoundEvents.CROSSBOW_LOADING_START.value(),.8f,1.35f);
        }
        if(now()<reloading)return true;
        loaded=spare;spare=0;reloading=0;spent();syncAmmo();
        windup=now()+8;
        return false;
    }

    @SubscribeEvent public static void blast(ExplosionEvent.Detonate event){
        var f=Foma.live;
        if(f==null||event.getLevel()!=f.level()||!f.guard.present())return;
        var at=event.getExplosion().center();
        if(at.distanceToSqr(f.position())<=24*24)f.guard.hear(at,null,"blast");
    }
    // Close pursuit ends when a common hostile reaches the sealed body.
    // Its last position is still useful to the mob. Do not recall it from
    // other targets, including a player who has just left the vehicle.
    private final Map<Mob,Long> screened=new WeakHashMap<>();
    static boolean roadsideMob(Mob m){
        return (m instanceof Zombie||m instanceof AbstractSkeleton||m instanceof Spider)&&
            !m.isNoAi()&&m.isAlive()&&!m.isPassenger()&&!m.isVehicle()&&!m.isLeashed()&&
            !m.hasCustomName()&&m.getMaxHealth()<=80;
    }
    private boolean behindGlass(LivingEntity target){
        if(!f.travelling()||target==null)return false;
        if(target==f)return true;
        return target instanceof ServerPlayer p&&p.getVehicle() instanceof Gelik car&&car.foma()==f&&car.enclosed(p);
    }
    void loseSight(Mob mob){
        if(!roadsideMob(mob)||!behindGlass(mob.getTarget()))return;
        screened.put(mob,now()+72);
        mob.setTarget(null);
        mob.getNavigation().stop();
    }
    @SubscribeEvent public static void glass(LivingChangeTargetEvent event){
        var f=Foma.live;
        if(f==null||!(event.getEntity() instanceof Mob mob)||mob.level()!=f.level()||
            !f.guard.behindGlass(event.getNewAboutToBeSetTarget()))return;
        var until=f.guard.screened.get(mob);
        if(until!=null&&until>f.guard.now())event.setNewAboutToBeSetTarget(null);
    }
    // A closed passenger door blocks a zombie's melee reach during departure.
    // The parked vehicle is not a permanent shelter. Explosions still hurt.
    @SubscribeEvent public static void cabin(LivingIncomingDamageEvent event){
        if(!(event.getEntity() instanceof ServerPlayer p)||!(p.getVehicle() instanceof Gelik car)||
            !(event.getSource().getDirectEntity() instanceof Enemy)||
            !event.getSource().is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK))return;
        var actor=car.foma();
        if(actor!=null&&actor==Foma.live&&(actor.departing()||actor.travelling())&&car.enclosed(p))
            event.setCanceled(true);
    }
    @SubscribeEvent public static void hurt(LivingDamageEvent.Post event){
        var f=Foma.live;
        if(f==null||event.getNewDamage()<=0||!(event.getEntity() instanceof ServerPlayer victim)
            ||victim.level()!=f.level()||!f.guard.present())return;
        if(event.getSource().getEntity() instanceof ServerPlayer attacker)f.guard.retaliate(attacker,victim);
        if(event.getSource().getEntity() instanceof Mob mob&&mob!=f&&f.guard.customer(victim))f.guard.injured(mob);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void spare(LivingDamageEvent.Pre event){
        // Hard difficulty can amplify mobAttack after the initial non-lethal calculation.
        if(event.getEntity() instanceof ServerPlayer p&&event.getSource().getEntity() instanceof Foma){
            float cap=Math.max(0,p.getHealth()-2);
            if(event.getNewDamage()>cap)event.setNewDamage(cap);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void kill(LivingDeathEvent event){
        if(event.getSource().getEntity() instanceof Foma&&event.getEntity() instanceof Mob mob)
            mob.skipDropExperience();
        var actor=Foma.live;
        if(actor==null||!actor.guard.fight||event.getEntity().level()!=actor.level()||
            event.getEntity().position().distanceToSqr(actor.guard.center())>RANGE*RANGE)return;
        var g=actor.guard;
        if(event.getEntity() instanceof ServerPlayer){g.casualty=true;return;}
        if(!(event.getEntity() instanceof Mob mob)||!(mob instanceof Enemy)||
            !(mob==g.threat||mob.getTarget()==actor||mob.getTarget() instanceof ServerPlayer))return;
        g.finished=event.getSource().getEntity()==actor;
        if(event.getSource().getEntity() instanceof ServerPlayer p&&g.customer(p)&&g.perceived(p))g.helper=p.getUUID();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void loot(LivingDropsEvent event){
        if(event.getSource().getEntity() instanceof Foma&&event.getEntity() instanceof Mob)
            event.setCanceled(true);
    }
    private boolean customer(ServerPlayer p){
        return p.level()==f.level()&&p.distanceToSqr(center())<=CUSTOMER*CUSTOMER&&
            Market.active(p)&&!f.dispute.banned(p)&&!p.isPassenger();
    }
    void retaliate(ServerPlayer attacker,ServerPlayer victim){
        if(!present()||attacker==victim||!Market.active(attacker)||!inRange(attacker)
            ||!customer(victim)||!visible(attacker)||!visible(victim))return;
        if(now()>lastBrawl+160)defenders.clear();
        // Witnessing a customer defend themselves is not a second offence.
        if(victim.getUUID().equals(defenders.get(attacker.getUUID())))return;
        defenders.put(victim.getUUID(),attacker.getUUID());lastBrawl=now();
        f.dispute.hit(attacker,true);
    }
    void injured(Mob mob){
        if(!(mob instanceof Enemy)||!inRange(mob))return;
        injurer=mob;lastInjury=now();scan=0;
    }
    void alert(ServerPlayer p,String reason){
        if(!present()||p==null||p.level()!=f.level()||p.distanceToSqr(center())>22*22||!Market.active(p))return;
        hear(p.getEyePosition(),p,reason);
    }
    private void hear(Vec3 at,ServerPlayer p,String reason){
        if(fight||f.dispute.reacting()||now()<nextSound)return;
        sound=at;alertUntil=now()+(reason.equals("aimed")?34:20);nextSound=now()+55;
        if(p!=null)f.routine.notice(p);
        f.voice.react(f,p,reason);
    }
    private void watch(List<ServerPlayer> here){
        if(now()%5!=0)return;
        for(var p:here){
            if(!inRange(p)||p.isPassenger()){weapons.remove(p.getUUID());continue;}
            var item=p.getMainHandItem().getItem();
            boolean armed=item instanceof ProjectileWeaponItem||item instanceof SwordItem||item instanceof TridentItem;
            boolean aiming=armed&&p.isUsingItem();
            if(guns)try{
                if(GuardGlock.armed(p)){armed=true;aiming=GuardGlock.aiming(p);}
            }catch(RuntimeException|LinkageError bad){fallback(bad);}
            if(!armed||!visible(p)){weapons.remove(p.getUUID());continue;}
            Vec3 to=f.getEyePosition().add(0,-.45,0).subtract(p.getEyePosition());
            boolean pointed=aiming&&to.normalize().dot(p.getLookAngle())>.97;
            int state=pointed?2:1,prior=weapons.getOrDefault(p.getUUID(),0);
            weapons.put(p.getUUID(),state);
            if(prior>=state||fight||f.dispute.reacting())continue;
            boolean wary=f.dispute.attitude(p)<0||f.life.patience(p)<0;
            if(pointed&&warnings.getOrDefault(p.getUUID(),0L)<=now()){
                f.routine.scold();
                warnings.put(p.getUUID(),now()+180);
                nextSound=0;alert(p,"aimed");
            }else if(!pointed&&p.distanceToSqr(f)<49){
                f.routine.notice(p);
                if(wary)f.routine.scold();
                f.voice.react(f,p,"armed");
            }
        }
        if(now()%200==0){
            warnings.values().removeIf(t->t<=now());
            weapons.keySet().removeIf(id->here.stream().noneMatch(p->id.equals(p.getUUID())));
        }
    }

    private boolean blocks(Vec3 from,Vec3 to){
        return f.level().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,f))
            .getType()!=HitResult.Type.MISS;
    }
    private boolean visible(LivingEntity target){
        return !target.isInvisible()&&clear(f.getEyePosition(),target.getEyePosition(),target);
    }
    private static Vec3 chest(LivingEntity e){return e.position().add(0,e.getBbHeight()*.59,0);}
    private Vec3 hand(){return f.getEyePosition().add(0,-.25,0);}
    private static boolean cuts(AABB box,Vec3 a,Vec3 b){
        return box.contains(a)||box.contains(b)||box.clip(a,b).isPresent();
    }
    private static AABB cover(Entity other){
        return other.getBoundingBox().inflate(other instanceof ServerPlayer?.16:.06);
    }
    private List<Entity> obstacles(AABB area,LivingEntity target){
        return f.level().getEntities(f,area.inflate(.16),e->e!=target&&!(e instanceof Gelik)&&!e.isSpectator()&&
            !(e instanceof net.minecraft.world.entity.projectile.Projectile)&&
            (e instanceof LivingEntity||e.isPickable()||e.canBeCollidedWith()));
    }
    private static AABB shield(Gelik part,double roof){
        var box=part.getBoundingBox().inflate(.075);
        return box.maxY<roof?box.setMaxY(roof):box;
    }
    boolean clear(Vec3 a,Vec3 b,LivingEntity target){
        return clear(a,b,target,null);
    }
    // Both rays share one entity query, including the complete vertical span
    // between muzzle and eyes. Neither ray may touch a bystander.
    private boolean clear(Vec3 a,Vec3 b,LivingEntity target,Vec3 eyes){
        // Test the whole vehicle, including the gate and spare, independently of
        // entity indexing at the hinge. Do not shoot across the bonnet either.
        double roof=center().y+2.03;
        for(var part:f.frames)if(part.obstacle()){
            var box=shield(part,roof);
            if(cuts(box,a,b)||eyes!=null&&cuts(box,eyes,b))return false;
        }
        if(blocks(a,b)||eyes!=null&&blocks(eyes,b))return false;
        var area=new AABB(a,b);
        if(eyes!=null)area=area.minmax(new AABB(eyes,b));
        for(var other:obstacles(area,target)){
            var box=cover(other);
            if(cuts(box,a,b)||eyes!=null&&cuts(box,eyes,b))return false;
        }
        return true;
    }
    // Snapshot for one synchronous path search only. Every actual strike, shot
    // and segment of a flying TaCZ round still checks the live world.
    FiringPositions firingPositions(AABB area,LivingEntity target){return new FiringPositions(area,target);}
    final class FiringPositions {
        private final Vec3 aim;
        private final List<AABB> boxes=new ArrayList<>();
        FiringPositions(AABB area,LivingEntity target){
            aim=chest(target);
            double roof=center().y+2.03;
            for(var part:f.frames)if(part.obstacle())boxes.add(shield(part,roof));
            for(var other:obstacles(area.minmax(target.getBoundingBox()),target))boxes.add(cover(other));
        }
        boolean usable(Vec3 feet){
            var muzzle=feet.add(0,1.46,0);
            if(Math.abs(pitch(muzzle,aim))>38)return false;
            var eyes=feet.add(0,1.71,0);
            for(var box:boxes)if(cuts(box,muzzle,aim)||cuts(box,eyes,aim))return false;
            return !blocks(muzzle,aim)&&!blocks(eyes,aim);
        }
    }
    private static double pitch(Vec3 from,Vec3 to){
        var dir=to.subtract(from);
        return Math.toDegrees(Math.atan2(dir.y,dir.horizontalDistance()));
    }
    boolean permitted(Mob mob){
        return present()&&mob instanceof Enemy&&inRange(mob)&&!mob.isAlliedTo(f)&&
            !mob.isInvulnerable()&&!mob.isNoAi()&&mob.getMaxHealth()<=80;
    }
    boolean unsafe(){return fight||evacuating()||f.dispute.reacting()||drawn;}
    private final Map<Integer,Long> ignored=new HashMap<>();
    private boolean closeStyle;
    private int combo,rounds;
    private long locked,styleUntil,noLane,retreat,approachUntil,aimed,finishAction,outOfAmmo;
    private Vec3 victimAt;

    // Seeing or hearing a threat and actually having a shot are separate decisions.
    // Nearby attackers can be heard behind the car, but are never fired on blindly.
    boolean perceived(LivingEntity e){
        if(!inRange(e)||e.isInvisible()||!e.isAlive())return false;
        return !blocks(f.getEyePosition(),e.getEyePosition())||!blocks(hand(),chest(e))
            ||e==injurer&&now()<lastInjury+40;
    }
    private boolean lineFrom(Vec3 feet,LivingEntity target){
        return clear(feet.add(0,1.46,0),chest(target),target,feet.add(0,1.71,0));
    }
    private static boolean fuse(Mob mob){
        return mob instanceof Creeper c&&(c.isIgnited()||c.getSwellDir()>0);
    }
    private void scan(ServerLevel world,List<ServerPlayer> here){
        scan=now()+4;
        if(injurer!=null&&(now()>lastInjury+90||!inRange(injurer)))injurer=null;
        ignored.values().removeIf(t->t<=now());
        var origin=center();
        var area=new AABB(origin,origin).inflate(RANGE,3.5,RANGE);
        var nearby=world.getEntitiesOfClass(Mob.class,area,e->e instanceof Enemy);
        if(nearby.isEmpty()&&threat==null)return;
        var buyers=here.stream().filter(this::customer).toList();
        double best=-Double.MAX_VALUE;
        Mob chosen=null;
        int attackers=0;
        boolean critical=false,chosenLane=false;
        for(var mob:nearby){
            if(!permitted(mob))continue;
            double self=mob.distanceTo(f);
            double buyer=Double.POSITIVE_INFINITY;
            for(var p:buyers)buyer=Math.min(buyer,mob.distanceTo(p));
            double near=Math.min(self,buyer);
            var target=mob.getTarget();
            boolean onGuest=target instanceof ServerPlayer p&&buyers.contains(p);
            boolean direct=target==f||onGuest||mob==injurer;
            boolean burning=fuse(mob);
            if(!direct&&!burning&&(!(mob instanceof Zombie||mob instanceof AbstractSkeleton||mob instanceof Creeper)
                ||mob instanceof NeutralMob||near>6))continue;
            boolean deferred=!burning&&ignored.containsKey(mob.getId());
            if(near>10||deferred&&near>=2.6||!perceived(mob))continue;
            boolean lane=lineFrom(f.position(),mob);
            if(!lane&&!direct&&!burning&&near>4)continue;
            if(deferred&&!lane)continue;
            if(near<6.4)attackers++;
            if(burning&&near<4.2)critical=true;
            // Direct contact overrides the current lock. Ties favour finishing a
            // committed action instead of flipping between two equally close heads.
            double score=(10-near)*4+(10-self)*1.6+(lane?14:0)+(direct?7:0)
                +(onGuest?9:0)+(buyer<2.45?39:0)+(self<2.38?60:0)
                +(mob==injurer&&now()-lastInjury<44?15:0)+(burning?95:0)
                +(mob==threat?(now()<locked?17:7):0);
            if(score>best){best=score;chosen=mob;chosenLane=lane;}
        }
        if(chosen!=threat){
            threat=chosen;locked=now()+28;noLane=0;aimed=0;
            f.feet.cancel();
        }
        if(threat==null)return;
        if(!fight){
            fight=true;
            most=0;casualty=finished=reckless=false;helper=null;
            var client=buyers.stream().filter(p->Page.busy(p)&&f.trunk.busy())
                .min(Comparator.comparingDouble(p->p.distanceToSqr(threat))).orElse(null);
            f.trunk.close();
            f.voice.danger(f,client,attackers,critical||attackers>=4);
        }
        most=Math.max(most,attackers);
        if(!reckless&&threat.getTarget() instanceof ServerPlayer p&&p.getHealth()<8&&
            customer(p)&&p.swinging&&p.distanceToSqr(threat)<10&&!f.voice.speaking()){
            f.voice.react(f,p,"reckless");reckless=true;
        }
        if(attackers>=4||f.getHealth()<12||critical&&loaded<2||loaded+spare==0&&effort<4)flee();
        release=now()+25;
        if(threat.getTarget() instanceof ServerPlayer p&&buyers.contains(p)&&
            threat.distanceToSqr(p)<16&&threat.canAttack(f)&&!(threat instanceof Creeper)
            &&threat.distanceToSqr(f)<49&&now()>=warning&&chosenLane){
            threat.setTarget(f);warning=now()+40;
        }
    }

    private double heading(Vec3 at){
        var d=at.subtract(f.position());
        return Math.toDegrees(Math.atan2(d.x,d.z))-f.angle();
    }
    private double turn(Vec3 at){
        double yaw=heading(at);
        f.face(yaw,yaw);
        return Math.abs(Mth.wrapDegrees(f.getYRot()+yaw+f.angle()));
    }
    private void faceMotion(){
        var v=f.getDeltaMovement();
        if(v.horizontalDistanceSqr()>.0001)turn(f.position().add(v));
    }
    private boolean takeCover(LivingEntity target,boolean space){
        var move=f.feet.flank(target,space);
        if(move==Footwork.Result.MOVING){
            if(!space)f.face(heading(f.position().add(f.getDeltaMovement())),heading(chest(target)));
            return true;
        }
        return false;
    }
    private boolean returnToPost(){
        if(post==null)return false;
        if(returnUntil==0)returnUntil=now()+132;
        if(now()<returnUntil&&f.feet.walk(post,true)==Footwork.Result.MOVING){
            f.act(STEP);faceMotion();return true;
        }
        f.routine.halt();post=null;returnUntil=0;f.feet.cancel();
        return false;
    }
    private void strike(LivingEntity target,boolean shove){
        punch=target;animation=now()+10;
        if(shove){nextAttack=now()+17;retreat=now()+17;combo=0;f.act(SHOVE);}
        else{
            boolean first=++combo%2==1;
            f.act(first?JAB:STRIKE);
            nextAttack=now()+(first?13:22);
        }
    }
    private void contact(){
        boolean shove=f.action()==SHOVE;
        if(punch==null||now()<animation-(shove?6:7))return;
        var target=punch;punch=null;
        // The wind-up lasts several ticks. Someone can pass behind the
        // shoulder or the actor can turn to a different attacker during it.
        if(!shove&&f.action()!=STRIKE&&f.action()!=JAB||target!=facing||!inRange(target)||
            target.distanceToSqr(f)>5.15||!withinReach(target)||
            Math.abs(Mth.wrapDegrees(f.getYRot()+heading(target.position())+f.angle()))>65||
            !lineFrom(f.position(),target))return;
        if(target instanceof Mob mob&&!permitted(mob))return;
        if(target instanceof ServerPlayer p&&(!Market.active(p)||!f.dispute.reacting()))return;
        var d=target.position().subtract(f.position());
        f.playSound(SoundEvents.PLAYER_ATTACK_STRONG,.82f,shove?.82f:1.04f);
        if(target instanceof Mob){effort=Math.max(0,effort-1);spent();}
        float damage=shove?2:4;
        if(target instanceof ServerPlayer p){
            if(p.getHealth()<=2){
                // Stop an actual swing without converting the non-lethal rule into
                // damage via a ledge, liquid, a doorway or a launched player.
                parry(p,d);
                return;
            }
            damage=Math.min(damage,target.getHealth()-2);
        }
        if(damage>0&&target.hurt(f.damageSources().mobAttack(f),damage)){
            // A successful vanilla hit has already imparted knockback. A jab
            // should leave room for a follow-up, not launch a small mob away.
            if(shove||combo%2==0)target.knockback(shove?.34:.17,-d.x,-d.z);
            if(!shove)styleUntil=Math.max(styleUntil,now()+35);
        }
    }
    private void parry(ServerPlayer p,Vec3 d){
        retreat=now()+16;
        if(!p.onGround()||p.isPassenger()||p.isBlocking()||d.horizontalDistanceSqr()<.004||
            p.getDeltaMovement().horizontalDistanceSqr()>.0225)return;
        var back=new Vec3(d.x,0,d.z).normalize();
        for(double dist=.20;dist<=1.21;dist+=.20){
            var box=p.getBoundingBox().move(back.scale(dist));
            if(!p.level().noCollision(p,box)||p.level().containsAnyLiquid(box))return;
            for(double x:new double[]{box.minX,box.maxX})for(double z:new double[]{box.minZ,box.maxZ}){
                var floor=net.minecraft.core.BlockPos.containing(x,box.minY-.03,z);
                var state=p.level().getBlockState(floor);
                if(!state.isFaceSturdy(p.level(),floor,net.minecraft.core.Direction.UP)||
                    state.getFriction(p.level(),floor,p)>.70f||state.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)||!state.getFluidState().isEmpty())return;
            }
        }
        p.push(back.x*.14,0,back.z*.14);p.hurtMarked=true;
    }
    private void disengage(ServerPlayer attacker,Vec3 goal,double distance,int severity){
        aimed=0;
        double error=turn(goal);
        if(drawn){lower();return;}
        if(disengage==0&&severity>=3)disengage=now()+34;
        if(disengage!=0&&now()>=disengage&&Journey.enabled()){
            flee();
            return;
        }
        if(severity>=2&&distance<2.1&&now()>=retreat&&now()>=Math.max(windup,nextAttack)&&
           error<25&&withinReach(attacker)&&lineFrom(f.position(),attacker)){
            combo=0;strike(attacker,false);return;
        }
        boolean backing=now()<retreat&&distance<3.6&&takeCover(attacker,true);
        f.act(backing?STEP:distance<3?BRACE:WARN);
    }
    private boolean withinReach(LivingEntity target){
        return target.getBoundingBox().maxY>f.getY()&&target.getY()<f.getBoundingBox().maxY;
    }
    private void shoot(LivingEntity target){
        var goal=chest(target);
        var muzzle=hand().add(goal.subtract(hand()).normalize().scale(.63));
        f.act(FIRE);animation=now()+5;nextAttack=now()+(target instanceof Mob?(++rounds%3==0?19:12):38);aimed=0;
        loaded--;spent();
        // The short flash is modelled on the moving slide. A long-lived fire
        // particle at the server's firing point would hang below his wrist.
        var world=(ServerLevel)f.level();
        var plume=muzzle.add(goal.subtract(muzzle).normalize().scale(.32));
        world.sendParticles(ParticleTypes.SMOKE,plume.x,plume.y+.06,plume.z,2,.013,.008,.013,.005);
        if(guns)try{GuardGlock.shot(f);}catch(RuntimeException|LinkageError bad){fallback(bad);}
        if(!guns)f.playSound(SoundEvents.FIREWORK_ROCKET_BLAST,1.3f,.82f);
        if(target instanceof Mob mob&&guns){
            try{
                GuardGlock.shoot(f,mob,muzzle,goal);
                syncAmmo();
                return;
            }catch(RuntimeException|LinkageError bad){fallback(bad);}
        }
        // Visitors get a bounded, single-target warning. A real TaCZ projectile can
        // multiply damage, so the protected-player branch never fires one at a human.
        float damage=target instanceof ServerPlayer?Math.min(6,target.getHealth()-2):6;
        if(damage>0)target.hurt(f.damageSources().mobAttack(f),damage);
        syncAmmo();
    }
    private void lower(){
        if(!drawn)return;
        if(f.action()!=HOLSTER){
            f.act(HOLSTER);finishAction=now()+12;
        }else if(now()>=finishAction){
            holster();f.act(WAIT);
        }
    }
    private void raise(){
        draw();f.act(DRAW);finishAction=now()+12;
        aimed=0;styleUntil=now()+58;rounds=0;
    }
    private boolean committed(){
        if(f.action()==HOLSTER){
            lower();return true;
        }
        if(f.action()==DRAW){
            if(now()<finishAction)return true;
            f.act(LOW);
        }
        return now()<animation;
    }
    private void lost(LivingEntity target){
        if(noLane==0){noLane=now();victimAt=f.position();}
        if(victimAt.distanceToSqr(f.position())>.36){noLane=now();victimAt=f.position();}
        if(now()-noLane>33||now()>approachUntil){
            if(target==threat){
                ignored.put(target.getId(),now()+130);threat=null;
                scan=0;release=now()+10;
            }
            noLane=0;f.feet.cancel();
        }
    }
    void respond(LivingEntity target,int severity){
        if(post==null)post=f.position();
        returnUntil=0;
        f.routine.halt();
        boolean player=target instanceof ServerPlayer;
        boolean creeper=target instanceof Creeper;
        if(player&&severity>=2&&f.getHealth()<11)flee();
        Vec3 goal=chest(target);
        double dist=target.distanceTo(f);
        if(target!=facing){
            facing=target;combo=0;settle=0;disengage=0;
            windup=now()+(player?15:7);
            approachUntil=now()+126;aimed=noLane=0;
            if(!drawn){
                closeStyle=!creeper&&dist<=3.05;
                styleUntil=now()+(closeStyle?40:20);
            }
        }
        boolean close=dist<2.08;
        if(committed()){
            turn(goal);
            if(creeper&&dist<4.2)takeCover(target,true);
            return;
        }
        if(severity>1&&target instanceof ServerPlayer p&&p.getHealth()<=2){
            disengage(p,goal,dist,severity);return;
        }
        if(severity==1||severity==2&&!close){
            turn(goal);
            if(drawn)lower();else f.act(WARN);
            return;
        }
        if(reloading!=0&&reload()){
            turn(goal);
            if(!player&&dist<5)takeCover(target,true);
            return;
        }
        if(creeper||!drawn&&closeStyle&&dist>3.75&&now()>=styleUntil||effort==0)closeStyle=false;
        if(!creeper&&!drawn&&!closeStyle&&close&&effort>0){
            closeStyle=true;styleUntil=now()+39;
        }
        // A baby zombie at arm's length can be below the pistol's pitch
        // limit. That limit does not apply to a punch or a shove.
        boolean melee=close&&!creeper&&(player||effort>0)&&withinReach(target);
        double angle=pitch(hand(),goal);
        if((!melee&&Math.abs(angle)>38)||!lineFrom(f.position(),target)){
            aimed=0;settle=now()+5;
            boolean stepping=!player&&takeCover(target,false);
            if(!stepping)turn(goal);
            f.act(drawn?LOW:stepping?STEP:WARN);
            if(!player)lost(target);
            return;
        }
        // A fleeting view past the moving edge of the gate is not a firing
        // position. Finish the sidestep before lifting the weapon again.
        if(!player&&!close&&now()<settle){
            boolean advancing=f.feet.finishingFlank(target);
            if(!advancing)turn(goal);
            else faceMotion();
            f.act(drawn?LOW:advancing?STEP:WARN);
            lost(target);
            return;
        }
        double error=turn(goal);
        noLane=0;approachUntil=now()+126;
        // A short shove keeps the pistol in the other hand. Committing to the
        // close stance never causes an instant draw after the knockback.
        if(melee){
            outOfAmmo=0;
            f.act(drawn?LOW:BRACE);aimed=0;
            if(error<23&&now()>=Math.max(windup,nextAttack))strike(target,drawn);
            else if(!player&&drawn&&now()<retreat)takeCover(target,true);
            return;
        }
        if(player&&severity<3){if(drawn)lower();else f.act(WARN);return;}
        if(!drawn&&closeStyle){
            f.act(BRACE);
            // Give an approaching attacker a beat. Do not chase knockback.
            if(now()>=styleUntil&&now()>nextAttack+12){
                // Don't start drawing into an oncoming attacker. A stationary
                // target outside punching range will still prompt a draw.
                double closing=target.getDeltaMovement().dot(f.position().subtract(target.position()));
                if(closing<=.035||dist>3.6)closeStyle=false;
            }
            return;
        }
        if(loaded+spare==0){
            if(drawn&&now()>=styleUntil)lower();
            else f.act(drawn?LOW:WARN);
            if(!player){
                if(outOfAmmo==0)outOfAmmo=now();
                if(dist<4)takeCover(target,true);
                if(effort<4||creeper||now()-outOfAmmo>=24){
                    flee();
                    if(!evacuating()){
                        ignored.put(target.getId(),now()+180);threat=null;
                        scan=0;release=now()+10;f.feet.cancel();
                    }
                }
            }
            return;
        }
        outOfAmmo=0;
        if(!drawn){
            raise();
            if(creeper&&dist<4.2)takeCover(target,true);
            return;
        }
        if(reload()){
            if(!player&&dist<5)takeCover(target,true);
            return;
        }
        if(!player&&(now()<retreat||creeper&&dist<4.2))takeCover(target,true);
        f.act(AIM);f.sight(angle);
        if(error>13){aimed=0;return;}
        if(aimed==0)aimed=now();
        if(now()-aimed>=5&&now()>=Math.max(windup,nextAttack)&&lineFrom(f.position(),target))shoot(target);
    }

    private boolean withdraw(){
        f.routine.halt();
        if(committed())return true;
        if(drawn){lower();return true;}
        f.routine.evacuate();
        return true;
    }
    boolean tick(ServerLevel world,List<ServerPlayer> here){
        if(!bound)bind();
        contact();
        if(refill>0&&now()>=refill&&!fight&&!f.dispute.reacting()){
            loaded=5;spare=17;effort=12;refill=0;Ledger.data().remove(BELT);
        }
        if(evacuating())return withdraw();
        if(threat!=null&&!permitted(threat)){threat=null;scan=0;}
        if(now()>=scan)scan(world,here);
        watch(here);
        if(evacuating())return withdraw();
        boolean hostile=threat!=null||f.dispute.reacting();
        if(hostile&&f.routine.crossing()){
            f.routine.drive(true);return true;
        }
        if(threat!=null){
            respond(threat,3);return true;
        }
        if(f.dispute.defend())return true;
        if(facing!=null){
            f.routine.halt();
            if(committed())return true;
            if(reloading!=0&&reload())return true;
            if(drawn){
                if(now()<release){f.act(LOW);return true;}
                lower();return true;
            }
            facing=null;punch=null;combo=0;outOfAmmo=0;f.act(WAIT);
        }
        if(fight){
            if(now()<release){f.routine.halt();return true;}
            fight=false;
            f.voice.resolved(f,most,finished,helper==null?null:world.getServer().getPlayerList().getPlayer(helper),casualty);
            f.routine.allClear();
        }
        if(returnToPost())return true;
        if(sound!=null&&now()<alertUntil&&!f.routine.crossing()){
            f.routine.halt();turn(sound);f.act(WARN);return true;
        }
        return false;
    }
}
