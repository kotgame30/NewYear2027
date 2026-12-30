package frostbases;

import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class WorkshopClient {
    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(()->{
            BenchNotes.expanded=Screen::hasShiftDown;
            BenchNotes.guideKey=frostbases.client.Handbook::shortcut;
            net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(FrostBases.FLOW.get(),
                net.minecraft.client.renderer.RenderType.translucent());
            if(net.neoforged.fml.ModList.get().isLoaded("ponder"))installLessons();
        });
    }
    private static void installLessons() {
        try {
            Class.forName("frostbases.WorkshopLessons").getMethod("install").invoke(null);
        } catch (ClassNotFoundException absent) {
            // A standalone build deliberately omits the optional bridge.
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            com.mojang.logging.LogUtils.getLogger().warn("FrostBases: Ponder lessons unavailable",incompatible);
        }
    }
}
