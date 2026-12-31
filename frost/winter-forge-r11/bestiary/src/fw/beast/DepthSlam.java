package fw.beast;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.phys.Vec3;

/** Keep all contact damage in Slime.playerTouch. A landing adds only a
 * short snow shockwave so a size-one offspring never becomes a damage source. */
final class DepthSlam extends Depth.Attack<Slime> {
    private boolean landed;
    DepthSlam(Slime actor){super(actor,"drift");}
    @Override public boolean canUse(){
        return ready() && actor.getSize()>1 && actor.onGround() && !actor.isInWater()
                && (victim=target(5.9))!=null;
    }
    @Override public void start(){
        super.start();
        play("slam",34);
        landed=false;
        Depth.sound(actor,SoundEvents.SNOW_BREAK,.73f,.72f);
    }
    @Override public void tick(){
        int t=age++;
        if(t<=10){
            // A just-spawned stationary slime can report one tick without
            // floor contact before gravity takes over. Check at takeoff.
            if(!valid(victim,7.6) || !actor.hasLineOfSight(victim) || actor.isInWater()
                    || (t==10 && !actor.onGround())){
                finished=true;
                rest=actor.tickCount+18;
                Bestiary.stop(actor);
                return;
            }
            face();
            if(t==10){
                Vec3 jump=victim.position().subtract(actor.position()).multiply(1,0,1);
                actor.setDeltaMovement(jump.normalize().scale(Math.min(.615,jump.length()*.118)).add(0,.558,0));
                actor.hasImpulse=true;
                Depth.sound(actor,SoundEvents.SNOW_GOLEM_SHOOT,.82f,.67f);
            }
        }else if(!landed && t>12 && actor.onGround()){
            landed=true;
            splash();
        }
        if(t>=33){
            rest=actor.tickCount+74;
            finished=true;
        }
    }
    private void splash(){
        double r=1.44+Math.min(1.48,actor.getSize()*.32);
        Depth.ring(world(),actor.position().add(0,.116,0),r,ParticleTypes.SNOWFLAKE,18);
        world().sendParticles(ParticleTypes.SNOWFLAKE,actor.getX(),actor.getY()+.143,actor.getZ(),23,.58,.127,.58,.079);
        Depth.sound(actor,SoundEvents.POWDER_SNOW_BREAK,1.04f,.74f);
        for(ServerPlayer p:world().getEntitiesOfClass(ServerPlayer.class,actor.getBoundingBox().inflate(r,.46,r))){
            if(!Bestiary.valid(p) || !actor.canAttack(p) || !p.onGround() || p.distanceToSqr(actor)>r*r
                    || !actor.hasLineOfSight(p) || p.isBlocking())continue;
            p.knockback(.276,actor.getX()-p.getX(),actor.getZ()-p.getZ());
            p.hurtMarked=true;
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,25,0,false,false,true),actor);
        }
    }
}
