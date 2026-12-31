package fw.wander.client;

import fw.wander.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;

@SuppressWarnings("removal")
@EventBusSubscriber(modid="frostwanderers",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class WanderView {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        for(var k:Kind.ALL)e.registerEntityRenderer(Wanderers.MOBS.get(k).get(),ctx->new Body(ctx,k));
        e.registerEntityRenderer(Wanderers.ECHO.get(),ctx->new Body(ctx,Kind.WIDOW));
        e.registerEntityRenderer(Wanderers.BOLT.get(),Flight::new);
    }
    static final class Body extends MobRenderer<Walker,Puppet>{
        Body(EntityRendererProvider.Context context,Kind k){
            super(context,new Puppet(k),k==Kind.WIDOW?.33f:k.width*.57f);addLayer(new Glass(this));
        }
        @Override public void render(Walker e,float yaw,float part,PoseStack ps,MultiBufferSource out,int light){
            super.render(e,yaw,part,ps,out,light);
            Signs.cast(e,part,ps,out,model.rig);
        }
        // Custom death poses replace the default sideways tumble.
        @Override protected float getFlipDegrees(Walker e){return 0;}
        @Override public ResourceLocation getTextureLocation(Walker e){return model.rig.texture;}
    }
    static final class Puppet extends EntityModel<Walker> {
        final Rig rig;boolean far;
        Puppet(Kind k){rig=new Rig(k.key);}
        @Override public void setupAnim(Walker entity,float walk,float amount,float age,float yaw,float pitch){
            float partial=Mth.clamp(age-entity.tickCount,0,1);
            rig.reset();
            far=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(entity.position())>26*26;
            Performance.pose(rig,entity,partial,age,yaw,pitch);
        }
        void draw(PoseStack stack,VertexConsumer b,int light,int overlay,int color,boolean alpha){
            // LivingEntityRenderer uses a 24/16 downward skeleton. Our rest origin is at the soles.
            stack.pushPose();stack.translate(0,1.501,0);stack.mulPose(Axis.XP.rotationDegrees(180));
            rig.draw(stack,b,light,overlay,color,alpha,far);stack.popPose();
        }
        @Override public void renderToBuffer(PoseStack stack,VertexConsumer b,int light,int overlay,int color){
            draw(stack,b,light,overlay,color,false);
        }
    }
    static final class Glass extends RenderLayer<Walker,Puppet> {
        Glass(Body parent){super(parent);}
        @Override public void render(PoseStack ps,MultiBufferSource src,int light,Walker e,float walk,float speed,float partial,float age,float yaw,float pitch){
            if(!e.isInvisible()){
                var m=getParentModel();
                m.draw(ps,src.getBuffer(RenderType.entityTranslucent(m.rig.texture)),light,LivingEntityRenderer.getOverlayCoords(e,0),-1,true);
            }
        }
    }
    static final class Flight extends EntityRenderer<Comet> {
        final Rig[] rigs={new Rig("arrow"),new Rig("round"),new Rig("sword")};
        Flight(EntityRendererProvider.Context ctx){super(ctx);shadowRadius=0;}
        @Override public ResourceLocation getTextureLocation(Comet e){return rigs[e.form()].texture;}
        @Override public void render(Comet e,float yaw,float partial,PoseStack ps,MultiBufferSource out,int light){
            var v=e.getDeltaMovement();
            ps.pushPose();
            ps.mulPose(Axis.YP.rotation((float)Math.atan2(v.x,v.z)));
            ps.mulPose(Axis.XP.rotation((float)-Math.atan2(v.y,v.horizontalDistance())));
            ps.mulPose(Axis.ZP.rotationDegrees((e.tickCount+partial)*(e.form()==Comet.BLADE?22:14)));
            var rig=rigs[e.form()];
            rig.draw(ps,out.getBuffer(RenderType.entityCutoutNoCull(rig.texture)),light,OverlayTexture.NO_OVERLAY,-1,false,false);
            rig.draw(ps,out.getBuffer(RenderType.entityTranslucent(rig.texture)),light,OverlayTexture.NO_OVERLAY,-1,true,false);
            ps.popPose();Signs.tracer(e,partial,ps,out);super.render(e,yaw,partial,ps,out,light);
        }
    }
}
