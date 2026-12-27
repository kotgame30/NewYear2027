package fw.witchvisual;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public final class WitchCrystalRender extends EntityRenderer<WitchCrystal>{
    public WitchCrystalRender(EntityRendererProvider.Context c){super(c);shadowRadius=0;}
    @Override public ResourceLocation getTextureLocation(WitchCrystal c){return WitchRender.ATLAS;}
    @Override public void render(WitchCrystal c,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        WitchMob owner=c.owner();if(owner==null||!c.active()||owner.phase()!=2||(owner.destroyedMask()&(1<<c.index()))!=0)return;
        try{
            WitchBank bank=WitchStreaming.get();
            // Physical crystals and the copies' inline crystals use identical room lighting.
            light=WitchRender.witchLight(light);
            var sample=WitchCrystalTracks.pose(owner,c.index(),partial);var clip=bank.clip(owner.clip(),2);
            float alpha=owner.silhouette(owner.frame(partial),partial);
            if(alpha<=.005f)return;
            pose.pushPose();try{
                pose.translate(0,WitchCrystal.HALF_HEIGHT,0);pose.mulPose(Axis.YP.rotationDegrees(-sample.yaw()));
                clip.renderCrystal(buffers.getBuffer(alpha<1?RenderType.entityTranslucent(WitchRender.ATLAS):RenderType.entityCutoutNoCull(WitchRender.ATLAS)),pose.last(),sample.matrix(),c.index(),light,false,alpha);
                clip.renderCrystal(buffers.getBuffer(RenderType.entityTranslucent(WitchRender.ATLAS)),pose.last(),sample.matrix(),c.index(),light,true,alpha);
                if (alpha>.6f && (owner.clip()==17 || c.getHealth()<WitchCrystal.MAX_HP)) {
                    WitchEffects.crystal(WitchFrost.open(pose,buffers),net.minecraft.world.phys.Vec3.ZERO,
                        c.index(),owner.clip()==17?owner.frame(partial):-32,c.getHealth()/WitchCrystal.MAX_HP);
                }
            }finally{pose.popPose();}
        }catch(Exception e){WitchRender.LOG.error("Frost Witch crystal render failed",e);}
        super.render(c,yaw,partial,pose,buffers,light);
    }
}
