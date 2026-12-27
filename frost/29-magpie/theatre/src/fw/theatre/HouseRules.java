package fw.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.*;
import static fw.theatre.SnowPlay.inside;

/** Only the authored cells of the installed theatre. No changes to gamerules, travel
 * commands, neighbouring caves, ordinary combat, custom controls or loot access. */
final class HouseRules {
    private HouseRules(){}
    static void register(IEventBus bus){
        bus.addListener(HouseRules::teleport);
        bus.addListener(HouseRules::grief);
        bus.addListener(HouseRules::fluid);
        bus.addListener(HouseRules::modify);
        bus.addListener(HouseRules::multi);
        bus.addListener(HouseRules::portal);
        bus.addListener(HouseRules::piston);
        bus.addListener(EventPriority.LOW,HouseRules::onFace);
        bus.addListener(HouseRules::inAir);
    }
    private static void teleport(EntityTeleportEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p.level()!=Theatre.world||p.isSpectator())return;
        if(!(e instanceof EntityTeleportEvent.EnderPearl || e instanceof EntityTeleportEvent.ChorusFruit))return;
        BlockPos target=BlockPos.containing(e.getTarget());
        if(inside(target)||inside(target.above())||inside(p.blockPosition())&&p.getY()<59)e.setCanceled(true);
    }
    private static void grief(EntityMobGriefingEvent e){
        var entity=e.getEntity();
        if(entity!=null && entity.level()==Theatre.world && inside(entity.blockPosition()))e.setCanGrief(false);
    }
    private static void portal(BlockEvent.PortalSpawnEvent e){
        if(e.getLevel()==Theatre.world&&inside(e.getPos()))e.setCanceled(true);
    }
    private static void fluid(BlockEvent.FluidPlaceBlockEvent e){
        if(e.getLevel()==Theatre.world&&inside(e.getPos()))e.setCanceled(true);
    }
    private static void modify(BlockEvent.BlockToolModificationEvent e){
        if(e.getLevel()==Theatre.world&&inside(e.getPos()))e.setCanceled(true);
    }
    private static void multi(BlockEvent.EntityMultiPlaceEvent e){
        if(e.getLevel()!=Theatre.world)return;
        for(var block:e.getReplacedBlockSnapshots())if(inside(block.getPos())){e.setCanceled(true);return;}
    }
    private static void piston(PistonEvent.Pre e){
        if(e.getLevel()!=Theatre.world)return;
        if(inside(e.getPos())||inside(e.getFaceOffsetPos())){e.setCanceled(true);return;}
        BlockPos p=e.getPos(),a=SnowPlay.BASE;
        if(Math.abs(p.getX()-a.getX()-53)>92||Math.abs(p.getZ()-a.getZ()+27)>90||p.getY()>99||p.getY()< -62)return;
        var blocks=e.getStructureHelper();
        if(blocks==null||!blocks.resolve())return;
        for(var pos:blocks.getToDestroy())if(inside(pos)){e.setCanceled(true);return;}
        for(var pos:blocks.getToPush()){
            if(inside(pos)||inside(pos.relative(blocks.getPushDirection()))){e.setCanceled(true);return;}
        }
    }
    private static boolean builds(Item item){
        return item instanceof BlockItem||item instanceof BucketItem||item instanceof BoatItem||
            item instanceof MinecartItem||item instanceof SpawnEggItem||item instanceof HangingEntityItem||
            item==Items.ARMOR_STAND||item==Items.FIRE_CHARGE||item==Items.FLINT_AND_STEEL||
            item==Items.END_CRYSTAL||item==Items.BONE_MEAL||item==Items.HONEYCOMB;
    }
    private static boolean covered(BlockHitResult hit){
        return inside(hit.getBlockPos())||inside(hit.getBlockPos().relative(hit.getDirection()));
    }
    private static void onFace(PlayerInteractEvent.RightClickBlock e){
        if(e.getLevel()!=Theatre.world||!builds(e.getItemStack().getItem())||!covered(e.getHitVec()))return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
    }
    private static void inAir(PlayerInteractEvent.RightClickItem e){
        if(e.getLevel()!=Theatre.world||!(e.getEntity() instanceof ServerPlayer p))return;
        var item=e.getItemStack().getItem();
        if(item==Items.ENDER_PEARL){
            if(!inside(p.blockPosition())||p.getY()>58)return;
        }else if(item instanceof BucketItem||item instanceof BoatItem){
            var eye=p.getEyePosition();
            var end=eye.add(p.getLookAngle().scale(p.blockInteractionRange()));
            var hit=e.getLevel().clip(new ClipContext(eye,end,ClipContext.Block.OUTLINE,
                item==Items.BUCKET?ClipContext.Fluid.SOURCE_ONLY:ClipContext.Fluid.NONE,p));
            if(hit.getType()!=HitResult.Type.BLOCK||!covered(hit))return;
        }else return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
    }
}
