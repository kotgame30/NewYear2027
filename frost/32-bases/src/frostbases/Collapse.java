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
    // Only the already-committed structural wave is independent of the operator's
    // body. The connected account still owns it. A victim, even that owner after
    // respawn, always needs a living, unprotected body in the current level.
    private static boolean vulnerable(ShelterService service,Base home,ServerPlayer owner,ServerPlayer p,boolean waves){
        if(owner==null || service.world().getServer().getPlayerList().getPlayer(home.owner())!=owner ||
            !waves && (!service.player(owner) || service.protectedPlayer(owner)) ||
            !service.player(p) || p.isCreative() || p.getAbilities().invulnerable ||
            p.isInvulnerable() || service.protectedPlayer(p) ||
            !service.world().getServer().isPvpAllowed() || !service.online(home) ||
            service.store.at(p.blockPosition())!=home || !home.contains(p.blockPosition()) || home.detached() ||
            service.reserved(p.blockPosition()) || RaidPolicy.held(service.world(),p.blockPosition()))return false;
        return p==owner || owner.canHarmPlayer(p) && p.canHarmPlayer(owner) && !owner.isAlliedTo(p) && !p.isAlliedTo(owner);
    }
    private static boolean clear(ServerLevel w,ServerPlayer p,Vec3 at,boolean structural){
        var from=p.getEyePosition();
        var hit=w.clip(new ClipContext(from,at,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        // A charge seat or a fresh stump is itself the source, not a shield.
        return hit.getType()==HitResult.Type.MISS || structural && hit.getBlockPos().equals(BlockPos.containing(at));
    }

    /** Legacy jobs have one capped contact. Current jobs accumulate the actual
     * debris within a short window, then give a survivor a chance to move.
     * Closer, heavier impacts win. Cosmetic trim cannot equal a collapsing roof. */
    private record Contact(int entity,Vec3 shock,double score,long due,double mass,double strongest,boolean ignition){}
    private final Map<UUID,Contact> near=new HashMap<>();
    private final Map<UUID,Long> rest=new HashMap<>();
    private static final double REACH=5.5,BLAST=8.5;
    void reset(){near.clear();rest.clear();}
    static double mass(Block block){
        if(Dissolve.trim(block))return .06;
        if(block instanceof PowerBlock b){
            if(b.type==PowerType.CABLE || b.type==PowerType.LAMP)return .08;
            if(b.type==PowerType.LAST_SEAL)return .28;
            return b.type.paired()?1.6:b.type.wall()?.38:.84;
        }
        if(block instanceof SlabBlock || block instanceof IronBarsBlock || block instanceof FenceBlock)return .46;
        return 1;
    }
    void sample(ShelterService service,Base home,Set<UUID> spent,BlockPos pos,double mass,boolean waves,boolean ignition){
        var w=service.world();
        if(Rules.SEAL_IMPACT.get()==0 || service.store.at(pos)!=home || !home.contains(pos) ||
            service.reserved(pos) || service.paused() || RaidPolicy.held(w,pos) || !Dissolve.loaded(w,pos))return;
        var player=w.getServer().getPlayerList().getPlayer(home.owner());
        var shock=Vec3.atCenterOf(pos).add(0,ignition?.11:.35,0);
        long now=w.getGameTime();
        double range=ignition?BLAST:REACH;
        for(var p:w.players()){
            var eye=p.getEyePosition();
            double d=shock.distanceTo(eye);
            if(d>range || spent.contains(p.getUUID()) || rest.getOrDefault(p.getUUID(),0L)>now ||
                !vulnerable(service,home,player,p,waves) || !home.contains(BlockPos.containing(eye)) || !clear(w,p,shock,waves))continue;
            var old=near.get(p.getUUID());
            long until=now+(ignition?0:waves?9:12);
            double contribution=waves?mass*(1-.64*d/range):0;
            double total=contribution;
            if(old!=null && old.entity==p.getId()){
                if(!waves && old.score<=d)continue;
                until=Math.min(until,old.due);
                total+=old.mass;
                if(waves && !ignition && old.strongest>=contribution){
                    near.put(p.getUUID(),new Contact(old.entity,old.shock,old.score,until,total,old.strongest,old.ignition));
                    continue;
                }
            }
            near.put(p.getUUID(),new Contact(p.getId(),shock,d,until,total,contribution,ignition));
        }
    }

    private static float force(int cap,double distance,boolean crouching,Contact c,boolean waves){
        if(!waves){
            double fringe=Math.clamp((distance-1.6)/(REACH-1.6),0,1);
            return (float)(cap*(1-.65*fringe*fringe)*(crouching?.70:1));
        }
        if(c.ignition){
            double fringe=Math.clamp((distance-2.2)/(BLAST-2.2),0,1);
            return (float)(cap*(1-.93*fringe*fringe)*(crouching?.89:1));
        }
        double falloff=Math.clamp(1.14-distance/6.8,.12,1);
        double load=Math.min(1,.34*Math.min(1,c.strongest*2)+c.mass*.21);
        return (float)(cap*load*falloff*(crouching?.78:1));
    }
    void resolve(ShelterService service,Base home,UUID operation,UUID device,Set<UUID> spent,int limit,boolean last,boolean waves){
        if(near.isEmpty())return;
        var w=service.world();
        int cap=Math.min(limit,Rules.SEAL_IMPACT.get());
        var player=w.getServer().getPlayerList().getPlayer(home.owner());
        if(cap<=0 || service.paused() || player==null || !service.online(home)){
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
            double range=point.ignition?BLAST:REACH;
            if(!Dissolve.loaded(w,at) || service.store.at(at)!=home || !home.contains(at) || service.reserved(at) || RaidPolicy.held(w,at) ||
                !vulnerable(service,home,player,p,waves) || !home.contains(BlockPos.containing(p.getEyePosition())) ||
                shock.distanceTo(p.getEyePosition())>range || !clear(w,p,shock,waves))continue;
            var cause=ShelterEvents.Hazard.COLLAPSE;
            var before=new ShelterEvents.Defence(operation,home.owner(),home.id(),device,id,cause,false);
            if(!waves)spent.add(id);
            if(NeoForge.EVENT_BUS.post(before).isCanceled()){
                // A protection plugin's decision covers this entire operation.
                spent.add(id);continue;
            }
            if(service.paused() || !Dissolve.loaded(w,at) || service.store.at(at)!=home ||
                service.reserved(at) || RaidPolicy.held(w,at) || p.getId()!=point.entity ||
                !vulnerable(service,home,player,p,waves) || !home.contains(BlockPos.containing(p.getEyePosition())) ||
                shock.distanceTo(p.getEyePosition())>range || !clear(w,p,shock,waves))continue;
            float amount=force(cap,Math.max(point.score,shock.distanceTo(p.getEyePosition())),p.isCrouching(),point,waves);
            if(amount<.5f)continue;
            var kind=w.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(IMPACT);
            DamageSource source=p==player?new DamageSource(kind,shock):new DamageSource(kind,null,player,shock);
            if(waves)rest.put(id,w.getGameTime()+15);
            if(p.hurt(source,amount))NeoForge.EVENT_BUS.post(new ShelterEvents.Defence(
                operation,home.owner(),home.id(),device,id,cause,true));
            if(!p.isAlive())spent.add(id);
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
        // A small local material cue under the recorded collapse, never a
        // second explosion at each damaged block.
        w.playSound(null,pos,tone,SoundSource.BLOCKS,.16f,.71f+w.random.nextFloat()*.37f);
    }
    static void onset(ServerLevel w,BlockPos at,EquipmentSeries series){
        w.playSound(null,at,DeviceSound.event(series,EquipmentSeries.Signal.CORE_BLAST),SoundSource.BLOCKS,.95f,1f);
        w.sendParticles(ParticleTypes.EXPLOSION_EMITTER,at.getX()+.5,at.getY()+.9,at.getZ()+.5,1,0,0,0,0);
        w.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,at.getX()+.5,at.getY()+1,at.getZ()+.5,18,.5,.5,.5,.035);
    }
}
