package frostbases.client;

import frostbases.FrostBases;
import frostbases.Respirator;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Same replaceable insert on the worn, held and inventory meshes. */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class MaskModel {
    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(()->{
            var mask=BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"respirator"));
            var property=ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"filter_life");
            ItemProperties.register(mask,property,(stack,level,wearer,seed)->{
                int left=Respirator.left(stack);
                return left<=0 ? 0f : left<=Respirator.CAPACITY/4 ? .5f : 1f;
            });
        });
    }

    private MaskModel() {}
}
