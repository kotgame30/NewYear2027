package fw.aware;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

final class ShadowRunner extends HumanoidMobRenderer<Eidolon,HumanoidModel<Eidolon>> {
    ShadowRunner(EntityRendererProvider.Context c){
        super(c,new HumanoidModel<>(c.bakeLayer(ModelLayers.PLAYER)),0);
        addLayer(new HumanoidArmorLayer<>(this,new HumanoidModel<>(c.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(c.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),c.getModelManager()));
    }
    @Override public ResourceLocation getTextureLocation(Eidolon e){
        return e.owner() instanceof AbstractClientPlayer p?p.getSkin().texture():InventoryMenu.BLOCK_ATLAS;
    }
    @Override public void render(Eidolon e,float yaw,float dt,PoseStack pose,MultiBufferSource src,int light){
        if(e.kind()!=Chapters.COPY||!(e.owner() instanceof AbstractClientPlayer))return;
        pose.pushPose();
        try{
            float k=Math.min(1,Math.min((e.tickCount+dt)/3,(e.remaining()-dt)/5));
            if(k<=0)return;
            pose.scale(.9f+.1f*k,.97f+.03f*k,.9f+.1f*k);
            super.render(e,yaw,dt,pose,src,light);
        }finally{pose.popPose();}
    }
}
