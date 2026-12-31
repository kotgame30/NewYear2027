package fw.beast;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A telegraphed harpoon. The existing model animates the shaft and rope.
 * The server extends the line to the actual hit, never teleports a player. */
final class DepthWhaler extends Depth.Attack<Drowned> {
    private Vec3 end;
    private boolean hooked,reeling;
    DepthWhaler(Drowned actor){super(actor,"whaler");}
    @Override public boolean canUse(){
        if(!ready() || !actor.isInWater())return false;
        victim=target(9.5);
        return victim!=null && !victim.isPassenger() && actor.distanceToSqr(victim)>3;
    }
    @Override public void start(){
        super.start();
        hooked=reeling=false;
        end=null;
        play("aim",24);
        Depth.sound(actor,SoundEvents.CHAIN_HIT,.81f,.81f);
    }
    private void recover(){
        reeling=true;
        age=0;
        play("recover",26);
        Depth.sound(actor,SoundEvents.TRIDENT_RETURN,.74f,.79f);
    }
    private void rope(Vec3 start,Vec3 point){
        int n=Math.max(2,(int)(start.distanceTo(point)*1.62));
        for(int i=1;i<=n;i++){
            Vec3 q=start.lerp(point,(double)i/n);
            world().sendParticles(ParticleTypes.ELECTRIC_SPARK,q.x,q.y,q.z,1,.009,.009,.009,0);
        }
    }
    @Override public void tick(){
        int t=age++;
        if(reeling){
            if(t>=26){finished=true;rest=actor.tickCount+73;}
            return;
        }
        if(!valid(victim,11.5) || !actor.isInWater() || victim.isPassenger() || !actor.hasLineOfSight(victim)){
            recover();
            return;
        }
        Vec3 hand=actor.getEyePosition().add(0,-.31,0);
        Vec3 chest=victim.getBoundingBox().getCenter();
        if(!Depth.clear(world(),actor,hand,chest)){
            recover();
            return;
        }
        if(t<=32)face();
        if(t==24)play("cast",30);
        // Release and strike match .268 and .660 in the authored cast.
        if(t==32){
            end=chest;
            Depth.sound(actor,SoundEvents.DROWNED_SHOOT,1.04f,.78f);
        }
        if(t>=32 && t<44){
            Vec3 tip=hand.lerp(end,(t-32)/12.);
            world().sendParticles(ParticleTypes.BUBBLE,tip.x,tip.y,tip.z,4,.075,.075,.075,.02);
            if(t%3==0)rope(hand,tip);
        }
        if(t==44){
            AABB target=victim.getBoundingBox().inflate(.227);
            if(!Depth.clear(world(),actor,hand,end) || (!target.contains(end) && target.clip(hand,end).isEmpty())
                    || !victim.hurt(world().damageSources().mobAttack(actor),3.5f)){
                recover();
                return;
            }
            hooked=true;
            Depth.sound(victim,SoundEvents.TRIDENT_HIT,.81f,1.27f);
        }
        if(t==54){
            play("haul",36);
            Depth.sound(actor,SoundEvents.CHAIN_PLACE,.96f,.66f);
        }
        if(hooked){
            face();
            if(t%3==0)rope(hand,chest);
            if(t>=90 || hand.distanceToSqr(chest)<2.57 || victim.isBlocking() || actor.hurtTime>0){
                recover();
                return;
            }
            if(t>=58 && t%3==1){
                Vec3 toward=actor.position().add(0,.26,0).subtract(chest).normalize();
                double speed=toward.dot(victim.getDeltaMovement());
                double force=Math.min(.181, Math.max(0,.318-speed));
                if(force>0){
                    victim.push(toward.scale(force));
                    victim.hurtMarked=true;
                }
                world().sendParticles(ParticleTypes.SPLASH,chest.x,chest.y,chest.z,4,.22,.18,.22,.034);
            }
        }
    }
}
