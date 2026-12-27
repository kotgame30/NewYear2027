package fw.snowroot;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** Keep the trial rules local to the carved chambers, including on a server with mob griefing. */
@EventBusSubscriber(modid=Snowroot.ID)
public final class Sanctuary {
    @SubscribeEvent public static void natural(MobSpawnEvent.PositionCheck e){
        switch(e.getSpawnType()){
            case NATURAL, PATROL, SPAWNER, REINFORCEMENT, CHUNK_GENERATION -> {
                if(e.getLevel() instanceof ServerLevel l && Site.here(l,e.getEntity().blockPosition()))
                    e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
            }
            default -> {}
        }
    }
    @SubscribeEvent public static void explosion(ExplosionEvent.Detonate e){
        if(e.getLevel().dimension()==Level.OVERWORLD)e.getAffectedBlocks().removeIf(b->Site.here(e.getLevel(),b));
    }
    @SubscribeEvent public static void fluid(BlockEvent.FluidPlaceBlockEvent e){
        if(e.getLevel() instanceof Level l && Site.here(l,e.getPos()))e.setCanceled(true);
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent.RightClickBlock e){
        if(e.getEntity().isCreative()||e.getEntity().isSpectator())return;
        var stack=e.getItemStack();
        if(!(stack.getItem() instanceof BucketItem||stack.is(Items.FLINT_AND_STEEL)||stack.is(Items.FIRE_CHARGE)))return;
        if(e.getLevel().getBlockState(e.getPos()).is(Snowroot.of("mount")))return;
        if(Site.here(e.getLevel(),e.getPos())||Site.here(e.getLevel(),e.getPos().relative(e.getHitVec().getDirection())))
            e.setCanceled(true);
    }
    @SubscribeEvent public static void teleport(EntityTeleportEvent e){
        if(!(e instanceof EntityTeleportEvent.EnderPearl || e instanceof EntityTeleportEvent.ChorusFruit))return;
        var who=e.getEntity();
        if(who.isSpectator()||who instanceof net.minecraft.world.entity.player.Player p && p.isCreative())return;
        if(Site.here(who.level(),BlockPos.containing(e.getTarget())))e.setCanceled(true);
    }
    private Sanctuary(){}
}
