package frostbases;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import frostbases.api.ShelterEvents;

/** The visible shock and the damage use the point of an actual, authorized
 * failure. No radial block edits, entities, fire, chunk tickets or item forces. */
final class Collapse {
    private static final ResourceKey<DamageType> IMPACT=ResourceKey.create(Registries.DAMAGE_TYPE,FrostBases.key("collapse"));
    private Collapse(){}
    private static boolean vulnerable(ShelterService service,Base home,ServerPlayer owner,ServerPlayer p){
        if(owner==null || !service.player(owner) || !service.player(p) || p.isCreative() || p.getAbilities().invulnerable ||
            p.isInvulnerable() || service.protectedPlayer(p) || service.protectedPlayer(owner) ||
            !service.world().getServer().isPvpAllowed() || !service.online(home) ||
            service.store.at(p.blockPosition())!=home || !home.contains(p.blockPosition()) || home.detached() ||
            service.reserved(p.blockPosition()) || RaidPolicy.held(service.world(),p.blockPosition()))return false;
        return p==owner || owner.canHarmPlayer(p) && p.canHarmPlayer(owner) && !owner.isAlliedTo(p);
    }
    private static boolean clear(ServerLevel w,ServerPlayer p,Vec3 at){
        var from=p.getEyePosition();
        // Keep the entire check within the loaded, registered volume.
        return w.clip(new ClipContext(from,at,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    static void strike(ShelterService service,Base home,UUID operation,UUID device,Set<UUID> spent,BlockPos pos){
        var w=service.world();
        int cap=Rules.SEAL_IMPACT.get();
        if(cap==0 || service.store.at(pos)!=home || !home.contains(pos) || service.reserved(pos) || service.paused())return;
        var owner=w.getPlayerByUUID(home.owner());
        if(!(owner instanceof ServerPlayer player))return;
        var shock=Vec3.atCenterOf(pos).add(0,.35,0);
        for(var p:List.copyOf(w.players())){
            double distance=shock.distanceTo(p.getEyePosition());
            if(distance>5.5 || spent.contains(p.getUUID()) || !vulnerable(service,home,player,p) ||
                    !home.contains(BlockPos.containing(p.getEyePosition())) || !clear(w,p,shock))continue;
            var cause=ShelterEvents.Hazard.COLLAPSE;
            var before=new ShelterEvents.Defence(operation,home.owner(),home.id(),device,p.getUUID(),cause,false);
            // Veto, invulnerability frames or a shield count as an escape. Never
            // retry the same player at the next cell, even across a server restart.
            spent.add(p.getUUID());
            if(NeoForge.EVENT_BUS.post(before).isCanceled() || !vulnerable(service,home,player,p) ||
                shock.distanceToSqr(p.getEyePosition())>30.25 || !clear(w,p,shock))continue;
            float amount=(float)Math.clamp(cap*(1-distance*.115)*(p.isCrouching()?.65:1),1,cap);
            var kind=w.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(IMPACT);
            // The impact originates in the collapsing structure. The owner is the
            // responsible player for PvP, never a fake entity or an invented weapon.
            DamageSource source=p==player?new DamageSource(kind,shock):new DamageSource(kind,null,player,shock);
            if(p.hurt(source,amount))NeoForge.EVENT_BUS.post(new ShelterEvents.Defence(
                operation,home.owner(),home.id(),device,p.getUUID(),cause,true));
        }
    }
    static void dust(ServerLevel w,BlockPos pos,BlockState old,boolean burst){
        double x=pos.getX()+.5,y=pos.getY()+.65,z=pos.getZ()+.5;
        BlockState mat=old.getBlock() instanceof PowerBlock?Blocks.IRON_BLOCK.defaultBlockState():old;
        w.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,mat),x,y,z,burst?21:6,.32,.28,.32,.135);
        if(!burst)return;
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(w,null,x,y,z,30,new Shock(pos,Rubble.material(old)));
        w.sendParticles(ParticleTypes.EXPLOSION,x,y+.24,z,1,0,0,0,0);
        w.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,x,y,z,7,.47,.23,.47,.036);
        w.sendParticles(ParticleTypes.CLOUD,x,y,z,14,.36,.33,.36,.123);
        w.sendParticles(ParticleTypes.LARGE_SMOKE,x,y+.31,z,9,.48,.18,.48,.097);
        if(old.getBlock() instanceof PowerBlock)w.sendParticles(ParticleTypes.ELECTRIC_SPARK,x,y,z,14,.22,.21,.23,.16);
        else w.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST,mat),x,y,z,10,.63,.4,.63,.04);
        var tone=old.getBlock() instanceof PowerBlock?SoundEvents.IRON_GOLEM_DAMAGE:
            old.getSoundType().getBreakSound();
        w.playSound(null,pos,tone,SoundSource.BLOCKS,1.12f,.71f+w.random.nextFloat()*.37f);
    }
    static void onset(ServerLevel w,BlockPos at){
        w.playSound(null,at,SoundEvents.GENERIC_EXPLODE.value(),SoundSource.BLOCKS,1.8f,.78f);
        w.playSound(null,at,SoundEvents.ANVIL_LAND,SoundSource.BLOCKS,.74f,.57f);
        w.sendParticles(ParticleTypes.EXPLOSION_EMITTER,at.getX()+.5,at.getY()+.9,at.getZ()+.5,1,0,0,0,0);
        w.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,at.getX()+.5,at.getY()+1,at.getZ()+.5,18,.5,.5,.5,.035);
    }
}
