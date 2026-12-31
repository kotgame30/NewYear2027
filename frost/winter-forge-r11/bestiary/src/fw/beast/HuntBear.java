package fw.beast;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/** Defends a den. The two heavy swings have a visible wind-up and can miss. */
final class HuntBear {
    private final Hunt h;
    private final ServerLevel l;
    private final PolarBear mob;
    private final BlockPos home;
    private int warn,angry,impact,rest,victim,combo;
    private BlockPos barrier;
    HuntBear(Hunt hunt){
        h=hunt;l=h.level;mob=(PolarBear)h.mob;
        if(!h.data.contains("den"))h.data.putLong("den",mob.blockPosition().asLong());
        home=BlockPos.of(h.data.getLong("den"));
    }
    void reset(){warn=impact=rest=0;barrier=null;}
    private BlockPos obstacle(ServerPlayer p){
        if(!l.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))return null;
        Vec3 face=p.position().subtract(mob.position()).multiply(1,0,1).normalize();
        for(double dist:new double[]{.92,1.52,2.01})for(double y:new double[]{.39,1.33}){
            BlockPos at=BlockPos.containing(mob.position().add(face.scale(dist)).add(0,y,0));
            if(!l.hasChunkAt(at))continue;
            var state=l.getBlockState(at);
            if(HuntLandmarks.weak(l,at,state)&&!Bestiary.protectedAt(l,at))return at;
            if(!state.getCollisionShape(l,at).isEmpty())return null;
        }
        return null;
    }
    private void smash(){
        BlockPos pos=barrier;barrier=null;
        if(pos==null||!l.hasChunkAt(pos)||!pos.closerToCenterThan(mob.position(),3.17)||
            !l.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)||!EventHooks.canEntityGrief(l,mob)||
            Bestiary.protectedAt(l,pos)||Bestiary.protectedAt(l,mob.blockPosition()))return;
        var state=l.getBlockState(pos);
        if(HuntLandmarks.weak(l,pos,state)&&state.canEntityDestroy(l,pos,mob)&&
            EventHooks.onEntityDestroyBlock(mob,pos,state)&&l.getBlockState(pos)==state&&l.destroyBlock(pos,true,mob)){
            HuntLandmarks.retire(l,pos);
            h.fx(ParticleTypes.SNOWFLAKE,Vec3.atCenterOf(pos),13,.49,.092);
            h.sound(SoundEvents.WOOD_BREAK,1.15f,.64f);
        }
    }
    void tick(ServerPlayer p){
        int now=mob.tickCount;
        if(mob.isBaby())return;
        if(mob.getLastHurtByMob()==p&&mob.hurtTime>0)angry=now+120;
        boolean inside=home.closerToCenterThan(p.position(),10);
        if(!inside&&angry<now || !home.closerToCenterThan(mob.position(),17)){
            reset();
            if(now%20==0&&l.hasChunkAt(home))h.move(Vec3.atBottomCenterOf(home),.96);
            return;
        }
        h.face(p);
        if(impact>0 && now>=impact){
            impact=0;
            if(barrier!=null)smash();
            else if(p.getId()==victim&&h.hit(p,3.04)){
                if(combo%2==1)p.knockback(.61,mob.getX()-p.getX(),mob.getZ()-p.getZ());
                h.fx(ParticleTypes.SNOWFLAKE,p.getBoundingBox().getCenter(),6,.27,.036);
            }
        }
        if(now<rest)return;
        if(warn==0&&angry<=now){
            h.halt();
            h.play("warn",40);warn=now+36;
            h.sound(SoundEvents.POLAR_BEAR_WARNING,1.18f,.81f);
            h.fx(ParticleTypes.CLOUD,mob.getEyePosition(),4,.166,.021);
            return;
        }
        if(now<warn&&angry<=now)return;
        if(now%5==0&&(mob.horizontalCollision || mob.getNavigation().isDone() || !mob.hasLineOfSight(p)))
            barrier=obstacle(p);
        if(barrier!=null){
            h.halt();h.play("smash",48);impact=now+26;rest=now+48;
            h.sound(SoundEvents.CHAIN_HIT,1.1f,.58f);
        }else if(mob.distanceToSqr(p)<6.65&&mob.hasLineOfSight(p)){
            h.halt();victim=p.getId();
            boolean swipe=++combo%2==1;
            impact=now+(swipe?19:11);
            rest=now+(swipe?42:27);
            h.play(swipe?"swipe":"bite",swipe?40:24);
            h.sound(swipe?SoundEvents.CHAIN_HIT:SoundEvents.POLAR_BEAR_WARNING,.84f,.72f);
        }else{
            if(now%7==0)h.move(p.position(),1.19);
            h.loop("run",20);
        }
    }
}
