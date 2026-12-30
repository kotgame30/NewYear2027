package fw.aware;

import java.util.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Target selection for the horn. The custom dungeon brains do not all use Mob#getTarget. */
@EventBusSubscriber(modid="frosteye")
public final class DefenseTargets {
    // Implemented by the existing optional mixins. Respect encounter ownership
    // and restore each scripted AI's own focus field when the call expires.
    public interface Scripted {
        default boolean frosteye$canHear(ServerPlayer p){return true;}
        ServerPlayer frosteye$target();
        void frosteye$face(ServerPlayer p);
    }
    /** White Forest creatures store their preferred player on a separate Brain.
     * Bind directly to it, including on restore. No global entity references. */
    public interface ForestLink extends Scripted,DefenseDamage.Splash {
        void frosteye$brain(Scripted brain);
        void frosteye$ground(boolean on);
    }
    record Challenge(ServerPlayer owner,UUID previous,long end,boolean brain){}
    record Shove(ServerPlayer owner,long start,Vec3 direction){}
    static final Map<Mob,Challenge> calls=new IdentityHashMap<>();
    static final Map<LivingEntity,Shove> pushes=new IdentityHashMap<>();

    static LivingEntity focus(Mob m){
        if(m instanceof Scripted ai)return ai.frosteye$target();
        if(m.getTarget()!=null)return m.getTarget();
        if(m.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET))
            return m.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        return null;
    }
    static boolean boss(LivingEntity x){
        return Melee.dungeonBoss(x)||x.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)||
            x.getType()==EntityType.WARDEN||x.getType()==EntityType.ELDER_GUARDIAN||
            x.getType()==EntityType.ENDER_DRAGON||x.getType()==EntityType.WITHER||
            x.getTags().contains("fw_control_immune");
    }
    static boolean ambient(Mob m){
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(m.getType());
        return switch(id.getNamespace()){
            case "rimewild"->switch(id.getPath()){case "snowhare","whitehart","pupil"->true;default->false;};
            // Performers are puppets positioned by the boss timeline. Ordinary
            // room enemies (the *_trial actors) remain fully eligible.
            case "frosttheatre"->switch(id.getPath()){case "jumper","warden","knot"->true;default->false;};
            case "frostwitchvisual"->true;
            default->false;
        };
    }
    static boolean enemy(ServerPlayer p,LivingEntity x){
        if(x==p||!Aim.live(p,x)||boss(x)||x.isInvulnerable()||Aim.allied(p,x)||x instanceof Eidolon)return false;
        if(x instanceof Player)return Aim.enemy(p,x);
        if(!(x instanceof Mob m)||ambient(m)||m instanceof OwnableEntity pet&&pet.getOwner()!=null&&Aim.friend(p,pet.getOwner()))return false;
        return Aim.enemy(p,x)||Aim.friend(p,focus(m));
    }
    static boolean visible(ServerPlayer p,LivingEntity x){
        return !Smoke.blocked(x,p)&&(Melee.clear(p,p.getEyePosition(),x.getEyePosition())||Melee.clear(p,p.getEyePosition(),x.getBoundingBox().getCenter()));
    }
    static boolean engaged(ServerPlayer p,Mob mob){
        if(calls.containsKey(mob)||mob.isNoAi()||boss(mob)||ambient(mob)||mob instanceof Scripted ai&&!ai.frosteye$canHear(p))return false;
        LivingEntity x=focus(mob);
        return x instanceof ServerPlayer&&Aim.friend(p,x);
    }
    static List<LivingEntity> candidates(ServerPlayer p,boolean horn){
        double r=horn?6:3;
        var list=p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(r),x->
            x.distanceToSqr(p)<=r*r+.0001&&enemy(p,x)&&(!horn||x instanceof Mob m&&engaged(p,m))&&
            (horn?visible(p,x):!Crush.fixed(x)&&Aim.clearTo(p,p.getEyePosition(),x)));
        list.sort(Comparator.comparingDouble((LivingEntity x)->p.distanceToSqr(x)).thenComparingInt(Entity::getId));
        return list;
    }
    static boolean push(ServerPlayer p,LivingEntity x){
        if(Crush.fixed(x)||boss(x))return false;
        Vec3 axis=x.position().subtract(p.position()).multiply(1,0,1);
        axis=axis.lengthSqr()<.0001?Steel.face(p):axis.normalize();
        if(x instanceof ServerPlayer target){
            // Preserve the victim's normal client prediction. No teleport or position snap.
            Vec3 v=target.getDeltaMovement();
            target.setDeltaMovement(axis.scale(.824).add(0,Math.max(v.y,.14),0));target.hurtMarked=true;
        }else{
            if(x instanceof Mob m)m.getNavigation().stop();
            pushes.put(x,new Shove(p,Melee.now(p),axis));
        }
        return true;
    }
    // A six-tick ease-out, in collision-resolved steps. Room boundaries, doors,
    // small ledges and normal gravity remain authoritative. No noclip or setPos.
    static void move(LivingEntity x,Shove s,int step){
        double a=1-step/6.,b=1-(step+1)/6.;
        x.move(MoverType.SELF,s.direction.scale(3*(a*a-b*b)));
    }
    static boolean claim(ServerPlayer p,Mob m,int ticks){
        if(!engaged(p,m)||!visible(p,m)||!enemy(p,m))return false;
        var target=focus(m);
        boolean brain=m.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET);
        var c=new Challenge(p,target.getUUID(),Melee.now(p)+ticks,brain);
        calls.put(m,c);
        if(m instanceof Scripted ai)ai.frosteye$face(p);
        else if(m.getTarget()!=p)m.setTarget(p);
        if(brain)m.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET,p);
        if(focus(m)!=p){calls.remove(m);restore(m,c);return false;}
        m.getNavigation().stop();
        PacketDistributor.sendToPlayersTrackingEntity(m,mark(m,ticks));return true;
    }
    // The target id, not a stale impact position, anchors the small gold rune.
    // Send it once on acquisition, then only to new viewers or on release.
    static Steel mark(Mob m,int ticks){
        return new Steel(m.getId(),northatlas.DefenseSkills.HORN,-3-ticks,m.getBoundingBox().getCenter(),Vec3.ZERO);
    }
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking e){
        if(calls.isEmpty()||!(e.getEntity() instanceof ServerPlayer viewer)||!(e.getTarget() instanceof Mob mob))return;
        Challenge c=calls.get(mob);
        if(c!=null&&live(mob,c))PacketDistributor.sendToPlayer(viewer,mark(mob,(int)(c.end-Melee.now(c.owner))));
    }
    static boolean live(Mob m,Challenge c){
        var p=c.owner;
        return Melee.now(p)<c.end&&Defense.valid(p)&&Aim.live(p,m)&&!Aim.allied(p,m)&&!boss(m)&&
            p.distanceToSqr(m)<=144&&visible(p,m)&&!p.isInvisible()&&!m.isNoAi()&&
            (!(m instanceof Scripted ai)||ai.frosteye$canHear(p));
    }
    /** Called only by the server AI hooks. A wall, smoke or loss of aggro breaks the lure. */
    public static ServerPlayer caller(Mob m){
        Challenge c=calls.get(m);return c!=null&&live(m,c)?c.owner:null;
    }
    static boolean covers(ServerPlayer p,Entity attacker){
        return attacker instanceof Mob mob&&caller(mob)==p;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void target(LivingChangeTargetEvent event){
        if(calls.isEmpty()||!(event.getEntity() instanceof Mob mob))return;
        var p=caller(mob);
        if(p!=null)event.setNewAboutToBeSetTarget(p);
    }
    static void restore(Mob m,Challenge c){
        if(!m.isAlive()||m.isRemoved())return;
        PacketDistributor.sendToPlayersTrackingEntity(m,mark(m,0));
        var prior=m.level().getPlayerByUUID(c.previous);
        if(!(prior instanceof ServerPlayer q)||!Aim.live(q,m)||!Defense.valid(q)||q.distanceToSqr(m)>256||
            !visible(q,m)||q.isInvisible()||q.isCreative()||q.isAlliedTo(m))prior=null;
        if(m instanceof Scripted ai){
            if(ai.frosteye$target()==c.owner)ai.frosteye$face(prior instanceof ServerPlayer v&&ai.frosteye$canHear(v)?v:null);
        }else if(m.getTarget()==c.owner&&prior!=c.owner)m.setTarget(prior);
        if(c.brain&&m.getBrain().isMemoryValue(MemoryModuleType.ATTACK_TARGET,c.owner)){
            if(prior!=null)m.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET,prior);
            else m.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        }
    }
    static void tick(){
        if(!pushes.isEmpty())pushes.entrySet().removeIf(x->{
            var s=x.getValue();var e=x.getKey();int k=(int)(Melee.now(s.owner)-s.start);
            if(!Aim.live(s.owner,e)||!Defense.valid(s.owner)||k>=6||k<0||boss(e))return true;
            move(e,s,k);return k==5;
        });
        if(!calls.isEmpty())for(var m:new ArrayList<>(calls.keySet())){
            var c=calls.get(m);if(c==null)continue;
            if(!live(m,c)){calls.remove(m);restore(m,c);continue;}
            if(!(m instanceof Scripted)&&m.getTarget()!=c.owner)m.setTarget(c.owner);
            if(c.brain&&!m.getBrain().isMemoryValue(MemoryModuleType.ATTACK_TARGET,c.owner))m.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET,c.owner);
        }
    }
    static void clean(ServerPlayer p){
        pushes.values().removeIf(x->x.owner==p);
        for(var m:new ArrayList<>(calls.keySet())){
            Challenge c=calls.get(m);if(c!=null&&c.owner==p){calls.remove(m);restore(m,c);}
        }
    }
    static void reset(){pushes.clear();calls.clear();}
}
