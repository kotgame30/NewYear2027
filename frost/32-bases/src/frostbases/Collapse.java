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
    // One short window per exposed player. A loose fitting at the edge cannot
    // use up the hit before the ceiling reaches the same spot. Moving behind
    // intact cover before the impact works, including in the last half second.
    private record Contact(int entity,Vec3 shock,double score,long due){}
    private final Map<UUID,Contact> near=new HashMap<>();
    private static final double REACH=5.5;
    void reset(){near.clear();}
    void sample(ShelterService service,Base home,Set<UUID> spent,BlockPos pos){
        var w=service.world();
        if(Rules.SEAL_IMPACT.get()==0 || service.store.at(pos)!=home || !home.contains(pos) ||
            service.reserved(pos) || service.paused())return;
        if(!(w.getPlayerByUUID(home.owner()) instanceof ServerPlayer player))return;
        var shock=Vec3.atCenterOf(pos).add(0,.35,0);
        for(var p:w.players()){
            var eye=p.getEyePosition();
            double d=shock.distanceTo(eye);
            if(d>REACH || spent.contains(p.getUUID()) || !vulnerable(service,home,player,p) ||
                !home.contains(BlockPos.containing(eye)) || !clear(w,p,shock))continue;
            var old=near.get(p.getUUID());
            long until=w.getGameTime()+12;
            if(old!=null && old.entity==p.getId()){
                if(old.score<=d)continue;
                until=old.due;
            }
            near.put(p.getUUID(),new Contact(p.getId(),shock,d,until));
        }
    }
    // Crouching, leaving the footprint, an intact wall, armour and shields
    // remain useful. Never bypass vanilla damage immunity or a PvP veto.
    private static float force(int cap,double distance,boolean crouching){
        double fringe=Math.clamp((distance-1.6)/(REACH-1.6),0,1);
        return (float)(cap*(1-.65*fringe*fringe)*(crouching?.70:1));
    }
    void resolve(ShelterService service,Base home,UUID operation,UUID device,Set<UUID> spent,int limit,boolean last){
        if(near.isEmpty())return;
        var w=service.world();
        int cap=Math.min(limit,Rules.SEAL_IMPACT.get());
        if(cap<=0 || service.paused() || !(w.getPlayerByUUID(home.owner()) instanceof ServerPlayer player)){
            reset();return;
        }
        for(var entry:List.copyOf(near.entrySet())){
            var point=entry.getValue();
            if(!last && point.due>w.getGameTime())continue;
            var id=entry.getKey();
            near.remove(id);
            if(spent.contains(id) || !(w.getPlayerByUUID(id) instanceof ServerPlayer p) || point.entity!=p.getId())continue;
            Vec3 shock=point.shock;
            var at=BlockPos.containing(shock);
            if(service.store.at(at)!=home || !home.contains(at) || service.reserved(at) || RaidPolicy.held(w,at) ||
                !vulnerable(service,home,player,p) || !home.contains(BlockPos.containing(p.getEyePosition())) ||
                shock.distanceTo(p.getEyePosition())>REACH || !clear(w,p,shock))continue;
            var cause=ShelterEvents.Hazard.COLLAPSE;
            var before=new ShelterEvents.Defence(operation,home.owner(),home.id(),device,id,cause,false);
            spent.add(id);
            if(NeoForge.EVENT_BUS.post(before).isCanceled() || service.paused() || service.store.at(at)!=home ||
                !vulnerable(service,home,player,p) || !home.contains(BlockPos.containing(p.getEyePosition())) ||
                shock.distanceTo(p.getEyePosition())>REACH || !clear(w,p,shock))continue;
            // Do not get a stronger hit by stepping *into* an old cloud of dust.
            float amount=force(cap,Math.max(point.score,shock.distanceTo(p.getEyePosition())),p.isCrouching());
            var kind=w.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(IMPACT);
            DamageSource source=p==player?new DamageSource(kind,shock):new DamageSource(kind,null,player,shock);
            if(p.hurt(source,amount))NeoForge.EVENT_BUS.post(new ShelterEvents.Defence(
                operation,home.owner(),home.id(),device,id,cause,true));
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
