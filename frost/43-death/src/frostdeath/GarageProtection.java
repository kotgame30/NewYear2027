package frostdeath;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

final class GarageProtection {
    private GarageProtection(){}
    static boolean held(Object level,BlockPos pos){
        var game=FrostDeath.current;
        return game!=null&&level instanceof ServerLevel s&&game.shipping.move.protectedAt(s,pos);
    }
    static void install(IEventBus events){
        events.addListener((BlockEvent.BreakEvent e)->{if(held(e.getLevel(),e.getPos()))e.setCanceled(true);});
        events.addListener((BlockEvent.EntityPlaceEvent e)->{if(held(e.getLevel(),e.getPos()))e.setCanceled(true);});
        events.addListener((BlockEvent.FluidPlaceBlockEvent e)->{if(held(e.getLevel(),e.getPos()))e.setCanceled(true);});
        events.addListener((BlockEvent.BlockToolModificationEvent e)->{if(held(e.getLevel(),e.getPos()))e.setCanceled(true);});
        events.addListener((PistonEvent.Pre e)->{
            BlockPos p=e.getPos();
            for(int i=-1;i<=13;i++)if(held(e.getLevel(),p.relative(e.getDirection(),i))){e.setCanceled(true);break;}
        });
        events.addListener((ExplosionEvent.Detonate e)->e.getAffectedBlocks().removeIf(pos->held(e.getLevel(),pos)));
        events.addListener((PlayerInteractEvent.RightClickBlock e)->{
            if(held(e.getLevel(),e.getPos())&&!e.getLevel().getBlockState(e.getPos()).is(FrostDeath.CAIRN.get())&&
                !(e.getLevel().getBlockState(e.getPos()).is(net.minecraft.world.level.block.Blocks.SPRUCE_FENCE)
                    &&e.getItemStack().is(net.minecraft.world.item.Items.LEAD))&&
                !FrostDeath.current.shipping.desk(e.getPos())&&!FrostDeath.current.shipping.workshop.isTool(e.getPos()))e.setCanceled(true);
        });
    }
}
