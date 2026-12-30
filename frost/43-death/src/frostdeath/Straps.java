package frostdeath;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import static frostdeath.Metal.*;

/** Anchored to the actual body bone. Only the buckles and load sway. The harness
 * stays put on the shoulders during walking, crouching and riding. */
final class Straps extends RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>> {
    Straps(PlayerRenderer parent){super(parent);}
    static void register(EntityRenderersEvent.AddLayers event){
        for(var skin:event.getSkins())if(event.getSkin(skin) instanceof PlayerRenderer player)player.addLayer(new Straps(player));
    }
    private static final int HIDE=0x5c3626,BRASS=0xb9874a,IRON=0x303636;
    // In a player layer +Y is down and +Z is behind the shoulders.
    private static final Metal WEBBING=cast(b->{
        b.mat(LEATHER);
        for(int i:new int[]{-1,1}){
            b.box(HIDE,.166*i,.045,0,.062,.060,.299);
            b.box(0x744429,.165*i,.204,-.134,.063,.361,.034);
            b.bar(0x5c3a29,.166*i,.374,-.134,.217*i,.576,-.126,.055,.036);
            b.box(HIDE,.164*i,.328,.137,.063,.59,.041);
            b.box(0xbd8b52,.164*i,.177,-.154,.071,.074,.021);
            b.box(0x3e2d25,.164*i,.178,-.167,.043,.037,.011);
        }
        b.box(HIDE,0,.568,.003,.521,.063,.288);
        b.box(BRASS,0,.565,-.15,.087,.067,.028);
        b.box(0x382a1d,0,.564,-.167,.052,.038,.012);
    });
    private static Metal carrier(boolean overPack){
        return cast(b->{
            double z=overPack?.514:.181;
            b.mat(STEEL);
            for(int i:new int[]{-1,1}){
                if(overPack){
                    b.box(IRON,.153*i,.346,z-.111,.046,.362,.258);
                    b.box(0x543b24,.155*i,.566,z-.114,.061,.071,.285);
                    b.box(0x7d542e,.166*i,.275,z-.077,.063,.099,.206);
                    b.box(0xaf8142,.171*i,.253,z+.018,.062,.041,.045);
                }
                b.box(IRON,.148*i,.431,z-.012,.048,.565,.059);
            }
            b.box(0x33231f,0,.33,z+.001,.409,.075,.058);
            b.box(0x7a5136,0,.55,z+.003,.421,.064,.057);
            b.box(0x58402f,0,.606,z-.007,.323,.056,.053);
            for(int i:new int[]{-1,1})b.box(BRASS,.204*i,.546,z+.006,.022,.053,.054);
        });
    }
    private static final Metal PANEL=carrier(false),ADAPTER=carrier(true);
    private static void rail(PoseStack pose,MultiBufferSource buffers,int light,Metal metal){
        var m=pose.last();
        var out=buffers.getBuffer(RenderType.entityCutoutNoCull(ShopView.SURFACES));
        for(var side:metal.faces()){
            float[] a=side.v();
            for(int n=0;n<20;n+=5)out.addVertex(m,a[n],a[n+1],a[n+2])
                .setColor(side.color()).setUv(a[n+3],a[n+4])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(m,side.x(),side.y(),side.z());
        }
    }
    @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,AbstractClientPlayer p,
                               float stride,float speed,float partial,float time,float yaw,float pitch){
        int count=Client.count(p.getId());
        if(count==0||p.isInvisible()||p.isSpectator()||p.isSleeping())return;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        boolean pack=Outfit.travel()&&TravelBags.visible(p);
        var chest=p.getItemBySlot(EquipmentSlot.CHEST);
        boolean wings=chest.is(Items.ELYTRA);
        double behind=pack?.516:wings?.302:chest.isEmpty()?.175:.214;
        if(!pack){
            pose.pushPose();
            if(!chest.isEmpty()&&!wings)pose.scale(1.196f,1,1.43f);
            rail(pose,buffers,light,WEBBING);pose.popPose();
            pose.pushPose();
            if(wings)pose.scale(1,1,1.65f);
            else pose.translate(0,0,behind-.181);
            rail(pose,buffers,light,PANEL);pose.popPose();
        }else rail(pose,buffers,light,ADAPTER);
        // A rigid cross-member is still attached when three packs are tied to the frame.
        // Settle the most recent bag into its cradle with a short cloth movement.
        for(int i=0;i<count;i++){
            boolean bottom=i==2,multi=count>1;
            double x=multi&&!bottom?(i==0?-.204:.204):0;
            double y=bottom?.631:count==3?.296:multi?.474:pack?.492:.409;
            float sx=bottom?.658f:multi?.517f:pack?.805f:.906f;
            float sy=bottom?.381f:count==3?.428f:multi?.514f:pack?.659f:.853f;
            float sz=multi?.609f:.79f;
            if(p.isPassenger())y-=.039;
            float gait=Math.min(speed,.64f);
            double beat=Math.sin(stride*1.6f+i)*gait;
            double lift=i==count-1?Client.lift(p,partial):0;
            pose.pushPose();
            pose.translate(x,y+.017*beat-.096*lift,behind+.014*lift);
            pose.mulPose(Axis.ZP.rotationDegrees((float)((x==0?0:Math.signum(x)*3.1)+beat*3/count+lift*6)));
            pose.scale(-sx,-sy,sz);
            pose.translate(-.5,-.4,0);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                FrostDeath.COUNTER.get().defaultBlockState().setValue(Counter.PREVIEW,true),
                pose,buffers,light,OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
    }
}
