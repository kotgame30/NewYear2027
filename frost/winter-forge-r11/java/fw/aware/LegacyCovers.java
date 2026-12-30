package fw.aware;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import java.util.HashMap;

@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class LegacyCovers {
    // Rebuild on every resource reload. Only old, tagged specialization books receive a new cover.
    @SubscribeEvent public static void onBake(ModelEvent.ModifyBakingResult e){
        var models=e.getModels();
        var key=new ModelResourceLocation(ResourceLocation.withDefaultNamespace("book"),"inventory");
        var base=models.get(key);
        if(base==null)return;
        var covers=new HashMap<Integer,BakedModel>();
        for(var entry:Bindings.volumes.entrySet()){
            var cover=models.get(new ModelResourceLocation(entry.getValue().getId(),"inventory"));
            if(cover!=null)covers.put(entry.getKey(),cover);
        }
        var overrides=new ItemOverrides(){
            @Override public BakedModel resolve(BakedModel model,ItemStack stack,ClientLevel level,LivingEntity entity,int seed){
                var legacy=covers.get(Codex.volumeId(stack));
                return legacy!=null?legacy:base.getOverrides().resolve(base,stack,level,entity,seed);
            }
        };
        models.put(key,new BakedModelWrapper<BakedModel>(base){
            @Override public ItemOverrides getOverrides(){return overrides;}
        });
    }
}
