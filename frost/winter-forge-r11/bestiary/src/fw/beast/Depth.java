package fw.beast;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.CaveSpider;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobSplitEvent;

import java.util.EnumSet;
import java.util.Map;
import java.util.WeakHashMap;

/** The original mobs own their equipment, targeting, death, loot and splitting.
 * Special attacks only claim movement while a particular move is in progress. */
final class Depth {
    private static final Map<Mob,Boolean> installed = new WeakHashMap<>();

    static void register() {
        NeoForge.EVENT_BUS.addListener(Depth::scatter);
        NeoForge.EVENT_BUS.addListener(DepthWitch::impact);
        NeoForge.EVENT_BUS.addListener(DepthWitch::flight);
    }

    static void tick(ServerLevel level, Mob mob, String kind, CompoundTag state) {
        if (kind.equals("aurora")) {
            phantom(level, (Phantom)mob, state);
            return;
        }
        // Per object, not per UUID. A reloaded mob receives a new selector.
        if (installed.putIfAbsent(mob, Boolean.TRUE) != null) return;
        Goal goal = switch (kind) {
            case "witch" -> new DepthWitch((Witch)mob);
            case "drift" -> new DepthSlam((Slime)mob);
            case "whaler" -> new DepthWhaler((Drowned)mob);
            case "crystal" -> new DepthCrystal((CaveSpider)mob);
            default -> null;
        };
        if (goal != null) mob.goalSelector.addGoal(-1, goal);
    }

    static void sound(Entity at, SoundEvent sound, float volume, float pitch) {
        Voices.cue(at,sound,volume,pitch);
    }

    static void ring(ServerLevel world, Vec3 centre, double radius, ParticleOptions dust, int count) {
        for(int i=0;i<count;i++){
            double a=2*Math.PI*i/count;
            world.sendParticles(dust,centre.x+Math.cos(a)*radius,centre.y,centre.z+Math.sin(a)*radius,1,0,0,0,0);
        }
    }

    static boolean clear(ServerLevel level, Entity from, Vec3 a, Vec3 b) {
        return level.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,from)).getType()==HitResult.Type.MISS;
    }

    /** 1.21.1's Phantom.registerGoals installs SweepAttack at priority 2 with MOVE,
     * CircleAroundAnchor at 3. Observe it so cats, roof collisions, disrupted dives,
     * insomnia and vanilla target acquisition all still work. */
    private static void phantom(ServerLevel level, Phantom ghost, CompoundTag state) {
        long now=level.getGameTime();
        boolean swoop=false;
        LivingEntity target=ghost.getTarget();
        if (target!=null && target.isAlive()) {
            for (WrappedGoal g:ghost.goalSelector.getAvailableGoals()) {
                if (g.getPriority()==2 && g.isRunning() && g.getFlags().contains(Goal.Flag.MOVE)) {
                    swoop=true;
                    break;
                }
            }
        }
        if (swoop) {
            if (!state.contains("DiveStart")) {
                state.putLong("DiveStart",now);
                Bestiary.play(ghost,"tuck",9);
                sound(ghost,SoundEvents.AMETHYST_BLOCK_CHIME,.76f,.73f);
            } else if (now-state.getLong("DiveStart")>=9 && !"dive".equals(Bestiary.clip(ghost))) {
                Bestiary.play(ghost,"dive",29);
            }
            if ((ghost.tickCount&1)==0) {
                Vec3 back=ghost.position().subtract(ghost.getDeltaMovement().scale(1.7));
                level.sendParticles(ParticleTypes.SNOWFLAKE,back.x,back.y+.15,back.z,4,.34,.075,.34,.019);
                // Only players crossing the wake get a brief chill, not anyone behind a wall.
                for (ServerPlayer p:level.getEntitiesOfClass(ServerPlayer.class,ghost.getBoundingBox().inflate(1.16,.83,1.16))){
                    if (Bestiary.valid(p) && ghost.canAttack(p) && !p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                            && p.distanceToSqr(back)<2.95 && ghost.hasLineOfSight(p))
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,24,0,false,false,true),ghost);
                }
            }
        } else if (state.contains("DiveStart")) {
            state.remove("DiveStart");
            state.putLong("SkimUntil",now+12);
            Bestiary.play(ghost,"skim",12);
            level.sendParticles(ParticleTypes.SNOWFLAKE,ghost.getX(),ghost.getY(),ghost.getZ(),13,.63,.11,.63,.045);
        } else if (state.contains("SkimUntil") && now>=state.getLong("SkimUntil")) {
            if (now-state.getLong("SkimUntil")<4) Bestiary.play(ghost,"soar",27);
            state.remove("SkimUntil");
        }
    }

    // Vanilla creates and sizes the exact offspring list once, including any
    // modifications by other mods. Change only velocities, never the list.
    private static void scatter(MobSplitEvent event) {
        if (!(event.getParent() instanceof Slime source) || !(source.level() instanceof ServerLevel level)
                || !"drift".equals(Bestiary.kind(source))) return;
        var children=event.getChildren();
        for(int i=0;i<children.size();i++){
            Mob child=children.get(i);
            if(child.getType()!=source.getType() || child.isNoAi())continue;
            double a=source.getYRot()*Math.PI/180+Math.PI*2*i/children.size();
            child.setDeltaMovement(Math.cos(a)*.22,.29,Math.sin(a)*.22);
            child.hasImpulse=true;
        }
        level.sendParticles(ParticleTypes.SNOWFLAKE,source.getX(),source.getY()+.43,source.getZ(),21,.55,.31,.55,.077);
        sound(source,SoundEvents.SNOW_GOLEM_SHOOT,.82f,.91f);
    }

    abstract static class Attack<T extends Mob> extends Goal {
        final T actor;
        final String key;
        ServerPlayer victim;
        int age, rest;
        boolean finished;
        Attack(T actor,String key){
            this.actor=actor;
            this.key=key;
            setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK,Flag.JUMP));
        }
        ServerLevel world(){return (ServerLevel)actor.level();}
        boolean active(){
            return !actor.isNoAi() && actor.isAlive() && !actor.isPassenger() && key.equals(Bestiary.kind(actor));
        }
        boolean ready(){return actor.tickCount>=rest && active();}
        boolean valid(ServerPlayer p,double distance){
            return p!=null && p.level()==actor.level() && Bestiary.valid(p) && actor.canAttack(p)
                && actor.distanceToSqr(p)<=distance*distance;
        }
        ServerPlayer target(double range){
            ServerPlayer p=actor.getTarget() instanceof ServerPlayer current ? current : Bestiary.nearest(actor,range);
            return valid(p,range) && actor.hasLineOfSight(p) ? p : null;
        }
        void face(){
            actor.lookAt(victim,35f,28f);
            actor.getLookControl().setLookAt(victim,35f,28f);
            actor.setYBodyRot(actor.getYHeadRot());
        }
        void play(String clip,int duration){Bestiary.play(actor,clip,duration);}
        @Override public boolean requiresUpdateEveryTick(){return true;}
        @Override public void start(){
            finished=false;
            age=0;
            actor.getNavigation().stop();
        }
        @Override public boolean canContinueToUse(){return !finished && active();}
        @Override public void stop(){
            if(!finished && actor.isAlive())Bestiary.stop(actor);
            victim=null;
        }
    }
}
