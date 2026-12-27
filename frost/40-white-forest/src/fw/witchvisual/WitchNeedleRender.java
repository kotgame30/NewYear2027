package fw.witchvisual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draw the original authored projectile meshes on the independently tracked needle entity. */
public final class WitchNeedleRender extends EntityRenderer<WitchNeedle>{
    public WitchNeedleRender(EntityRendererProvider.Context context){super(context);shadowRadius=0;}
    @Override public ResourceLocation getTextureLocation(WitchNeedle p){return WitchRender.ATLAS;}
    @Override public void render(WitchNeedle p,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        try{
            WitchBank bank=WitchStreaming.get();
            var layout=p.layout();
            float f=p.frame(partial);
            // Interpolate AFTER retargeting. The server sweeps between these two endpoints,
            // and the fan's stretch threshold is discontinuous between authored samples.
            int a=Math.min(p.lastFlightFrame()-1,(int)f), b=a+1;
            Vec3 start=p.localAt(a), end=p.localAt(b);
            Vec3 center=start.lerp(end,f-a), world=layout.world(center);
            var hit=p.level().clip(new ClipContext(layout.world(start),world,
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            if (hit.getType()!=HitResult.Type.MISS) return;
            var source=WitchHitTracks.sample(p.clip(),p.phase(),p.index(),b)
                .subtract(WitchHitTracks.sample(p.clip(),p.phase(),p.index(),a));
            var aimed=end.subtract(start);
            Quaternionf rotation=null;
            if(source.lengthSqr()>1e-8&&aimed.lengthSqr()>1e-8)rotation=new Quaternionf().rotationTo(
                new Vector3f((float)source.x,(float)source.y,(float)source.z).normalize(),
                new Vector3f((float)aimed.x,(float)aimed.y,(float)aimed.z).normalize());
            pose.pushPose();try{
                pose.translate(world.x-Mth.lerp(partial,p.xo,p.getX()),world.y-Mth.lerp(partial,p.yo,p.getY()),world.z-Mth.lerp(partial,p.zo,p.getZ()));
                pose.mulPose(Axis.YP.rotationDegrees(-layout.yaw));
                var c=bank.clip(p.clip(),p.phase());
                c.renderNeedle(buffers.getBuffer(RenderType.entityCutoutNoCull(WitchRender.ATLAS)),pose.last(),f,light,false,p.index(),rotation);
                c.renderNeedle(buffers.getBuffer(RenderType.entityTranslucent(WitchRender.ATLAS)),pose.last(),f,light,true,p.index(),rotation);
                // Short segmented trail, never the original full cast's target-space streak.
                Vec3 previous=p.localAt(Math.max(a-1,p.firstFrame()));
                Vec3 tail=previous.lerp(start,f-a).subtract(center);
                WitchEffects.wake(WitchFrost.open(pose,buffers),start.subtract(center),tail);
            }finally{pose.popPose();}
        }catch(Exception ex){WitchRender.LOG.error("Frost Witch independent projectile render failed",ex);}
        super.render(p,yaw,partial,pose,buffers,light);
    }
}
