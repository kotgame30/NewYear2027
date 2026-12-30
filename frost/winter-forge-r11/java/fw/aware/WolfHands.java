package fw.aware;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import static fw.aware.NorthArms.*;

@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class WolfHands extends RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>>{
    WolfHands(PlayerRenderer renderer){super(renderer);}
    @SubscribeEvent public static void register(EntityRenderersEvent.AddLayers e){
        for(var skin:e.getSkins())if(e.getSkin(skin) instanceof PlayerRenderer r)r.addLayer(new WolfHands(r));
    }
    static boolean active(AbstractClientPlayer p){
        if(p==null||p.isInvisible()||!p.getOffhandItem().isEmpty()||id(p.getMainHandItem())!=16)return false;
        var d=AuroraArms.status(p.getId(),16);return d!=null&&d.value()==1;
    }
    static void echo(AbstractClientPlayer p,PoseStack pose,MultiBufferSource source,int light,float act){
        IronDance.mesh(16,pose,source.getBuffer(IronDance.CUT),light,OverlayTexture.NO_OVERLAY,IronDance.clock(),
            awake(p.getMainHandItem()),1,0,0,act,false,false);
    }
    @Override public void render(PoseStack pose,MultiBufferSource source,int light,AbstractClientPlayer p,
            float walk,float gait,float dt,float time,float head,float pitch){
        if(!active(p))return;
        HumanoidArm arm=p.getMainArm().getOpposite();
        float s=arm==HumanoidArm.RIGHT?1:-1;
        pose.pushPose();
        getParentModel().translateToHand(arm,pose);
        pose.translate(-s*.055,.52,-.17);
        IronDance.turn(pose,-90,180,0);
        pose.scale(.047f,.047f,.047f);
        echo(p,pose,source,light,AuroraArms.gesture(p.getId(),16));
        pose.popPose();
    }
    // First person is handled at the pair level to keep both wrists aligned.
}
