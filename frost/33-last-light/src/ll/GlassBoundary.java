package fw.ll;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.PistonEvent;

/** Keep W11's build footprint intact. A piston standing *outside* the boundary
 * can otherwise detach a lantern from the approach and push its base onto a stair.
 * React before the server moves any blocks. No block writes, rollback or item drops.
 */
@EventBusSubscriber(modid=Nocturne.ID)
public final class GlassBoundary {
    private GlassBoundary() {}

    // Called only at a natural placement/flow decision, not on general level edits.
    // Reject by position before asking for a scoreboard. Match the authored slope,
    // piers and gate only, never the main building or a different dimension.
    public static boolean stair(BlockGetter source,BlockPos p) {
        return p.getX()>=2160 && p.getX()<=2176 && p.getZ()>=-2770 && p.getZ()<=-2674
            && Zone.approach(p) && source instanceof ServerLevel w && w.dimension()==Level.OVERWORLD
            && Nocturne.get(w,"llglass","nocturne")==1;
    }

    @SubscribeEvent
    public static void liquid(BlockEvent.FluidPlaceBlockEvent event) {
        if (stair(event.getLevel(),event.getPos())) event.setCanceled(true);
    }

    // Conservative box around Zone plus piston head, sticky contact and push chain.
    private static boolean near(BlockPos p) {
        return p.getX()>=2071 && p.getX()<=2311 && p.getZ()>=-2895 && p.getZ()<=-2658
            && p.getY()>=29 && p.getY()<=198;
    }

    @SubscribeEvent
    public static void piston(PistonEvent.Pre move) {
        if (!(move.getLevel() instanceof ServerLevel world) || world.dimension()!=Level.OVERWORLD) return;
        var origin=move.getPos();
        if (!near(origin) || Zone.in(origin) || Nocturne.get(world,"llglass","nocturne")!=1) return;
        boolean extending=move.getPistonMoveType().isExtend;
        boolean sticky=world.getBlockState(origin).is(Blocks.STICKY_PISTON);
        if (!extending && !sticky) return;

        var head=move.getFaceOffsetPos();
        if (extending && Zone.in(head)) {
            move.setCanceled(true);
            return;
        }
        // Prevent a sticky piston from extending up against protected masonry
        // only to be stuck in that position when it tries to pull it back.
        var grab=head.relative(move.getDirection());
        if (sticky && Zone.in(grab) && !world.getBlockState(grab).isAir()) {
            move.setCanceled(true);
            return;
        }

        // Include remote loads, attachments to slime or honey and fragile blocks.
        // Leave an ordinary mechanism next to the stairs completely functional.
        var structure=move.getStructureHelper();
        if (structure==null || !structure.resolve()) return;
        for (var p:structure.getToPush()) {
            if (Zone.in(p) || Zone.in(p.relative(structure.getPushDirection()))) {
                move.setCanceled(true);
                return;
            }
        }
        for (var p:structure.getToDestroy()) {
            if (Zone.in(p)) {
                move.setCanceled(true);
                return;
            }
        }
    }
}
