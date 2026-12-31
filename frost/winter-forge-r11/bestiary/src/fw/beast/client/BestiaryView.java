package fw.beast.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import fw.beast.Bestiary;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.io.IOException;
import java.util.*;

@EventBusSubscriber(modid=Bestiary.ID,value=Dist.CLIENT)
public final class BestiaryView {
    private static final String[] KEYS=("aurora bear blizzard candle crystal drift keeper mimic "+
            "raven rimewolf snowman soldier whaler witch").split(" ");
    private static Map<String,BeastMesh> models=Map.of();
    private static final Map<LivingEntity,BeastPose> poses=new WeakHashMap<>();
    private static View labels;

    @EventBusSubscriber(modid=Bestiary.ID,value=Dist.CLIENT)
    public static final class Bootstrap {
        @SubscribeEvent
        public static void register(EntityRenderersEvent.RegisterRenderers event){
            event.<LivingEntity>registerEntityRenderer(Bestiary.CANDLE.get(),View::new);
        }

        @SubscribeEvent
        public static void load(RegisterClientReloadListenersEvent event){
            event.registerReloadListener(new SimplePreparableReloadListener<Map<String,BeastMesh>>(){
                @Override
                protected Map<String,BeastMesh> prepare(ResourceManager manager,ProfilerFiller profiler){
                    var data=new HashMap<String,BeastMesh>();
                    for(String key:KEYS){
                        try{
                            data.put(key,new BeastMesh(manager,key));
                        }catch(IOException|RuntimeException ex){
                            LogUtils.getLogger().error("Cannot load winter model {}",key,ex);
                        }
                    }
                    return Map.copyOf(data);
                }
                @Override
                protected void apply(Map<String,BeastMesh> data,ResourceManager manager,ProfilerFiller profiler){
                    models=data;
                    poses.clear();
                    LogUtils.getLogger().info("Loaded {} winter models with {} actions",data.size(),
                        data.values().stream().mapToInt(m->m.clips.size()).sum());
                }
            });
        }
    }

    private static boolean draw(String id,LivingEntity entity,float pt,PoseStack ps,MultiBufferSource src,int light){
        if(id==null||entity.isInvisible())return false;
        BeastMesh model=models.get(id);
        if(model==null)return false;
        BeastPose pose=poses.get(entity);
        if(pose==null||pose.mesh!=model)poses.put(entity,pose=new BeastPose(model));
        pose.draw(entity,pt,ps,src,light);
        return true;
    }

    // Only the base model and layers are replaced. Keep dispatcher shadows,
    // fire and outlines, as well as EntityRenderer's leashes and name events.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void replace(RenderLivingEvent.Pre<?,?> event){
        LivingEntity e=event.getEntity();
        if(labels==null||!draw(Bestiary.kind(e),e,event.getPartialTick(),event.getPoseStack(),
                event.getMultiBufferSource(),event.getPackedLight()))return;
        labels.extras(e,e.getYRot(),event.getPartialTick(),event.getPoseStack(),
                event.getMultiBufferSource(),event.getPackedLight());
        event.setCanceled(true);
    }

    private static final class View extends EntityRenderer<LivingEntity> {
        private static final ResourceLocation TEXTURE=Bestiary.id("textures/entity/candle.png");
        View(EntityRendererProvider.Context context){
            super(context);
            shadowRadius=.24f;
            labels=this;
        }
        @Override public ResourceLocation getTextureLocation(LivingEntity e){return TEXTURE;}
        @Override protected boolean shouldShowName(LivingEntity e){
            return Minecraft.renderNames()&&!e.isInvisible()&&
                (e.shouldShowName()||e.hasCustomName()&&e==entityRenderDispatcher.crosshairPickEntity);
        }
        @Override public void render(LivingEntity e,float yaw,float pt,PoseStack ps,MultiBufferSource src,int light){
            draw("candle",e,pt,ps,src,light);
            extras(e,yaw,pt,ps,src,light);
        }
        void extras(LivingEntity e,float yaw,float pt,PoseStack ps,MultiBufferSource src,int light){
            super.render(e,yaw,pt,ps,src,light);
        }
    }
}
