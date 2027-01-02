package fw.market.client;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** An ink transfer on a visible monster, never a marker over its head.
 * The object identity disambiguates reused entity numbers across world changes. */
@EventBusSubscriber(modid="frostmarket",value=Dist.CLIENT)
public final class Inspection {
    private static final RenderType INK=RenderType.entityTranslucent(
        ResourceLocation.fromNamespaceAndPath("frostmarket","textures/entity/rejected.png"));
    private static final WeakHashMap<LivingEntity,Integer> wet=new WeakHashMap<>();
    @SubscribeEvent
    public static void hands(RegisterClientExtensionsEvent e){
        e.registerItem(new Press(),BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("frostmarket","claim_stamp")));
    }
    private static final class Press implements IClientItemExtensions {
        private java.lang.ref.WeakReference<LocalPlayer> actor=new java.lang.ref.WeakReference<>(null);
        private int last=-1000;
        private float height;
        @Override public boolean applyForgeHandTransform(PoseStack pose,LocalPlayer p,HumanoidArm arm,ItemStack item,
                float partial,float equipped,float swing){
            if(arm!=p.getMainArm())return false;
            if(actor.get()!=p){actor=new java.lang.ref.WeakReference<>(p);last=-1000;height=0;}
            boolean lifting=p.isUsingItem()&&p.getUsedItemHand()==InteractionHand.MAIN_HAND&&p.getUseItem().is(item.getItem());
            float exertion=0;
            if(lifting){
                float a=Mth.clamp((p.getTicksUsingItem()+partial)/14f,0,1);
                height=a*a*(3-2*a);last=p.tickCount;
            }
            float elapsed=p.tickCount-last+partial;
            if(!lifting&&(elapsed>8||elapsed<0))return false;
            float lift=lifting?height:height*(1-Mth.clamp(elapsed/3,0,1));
            if(!lifting&&height>.94f)exertion=Mth.sin(Mth.clamp(elapsed/8,0,1)*Mth.PI);
            float sign=arm==HumanoidArm.RIGHT?1:-1;
            pose.translate(sign*(.56+.06*lift-.29*exertion),-.52-.6*equipped+.30*lift+.034*exertion,
                -.72+.043*lift-.22*exertion);
            pose.mulPose(Axis.ZP.rotationDegrees(sign*(19*lift-22*exertion)));
            pose.mulPose(Axis.XP.rotationDegrees(-14*lift+26*exertion));
            return true;
        }
    }
    public static void apply(JsonObject message){
        var level=Minecraft.getInstance().level;
        if(level!=null&&level.getEntity(message.get("stamp").getAsInt()) instanceof LivingEntity mob&&
           mob.getUUID().equals(UUID.fromString(message.get("target").getAsString()))){
            wet.put(mob,mob.tickCount);
        }
    }
    private static void point(VertexConsumer out,PoseStack.Pose pose,float x,float y,float u,float v,int light,int alpha){
        out.addVertex(pose,x,y,0).setColor(255,255,255,alpha).setUv(u,v)
           .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,0,0,1);
    }
    @SubscribeEvent
    public static void render(RenderLivingEvent.Post<?,?> e){
        if(wet.isEmpty())return;
        LivingEntity mob=e.getEntity();
        Integer start=wet.get(mob);
        if(start==null)return;
        float age=mob.tickCount-start+e.getPartialTick();
        if(age<0||age>=17){wet.remove(mob);return;}
        var mc=Minecraft.getInstance();var observer=mc.player;
        if(observer==null||mob.isInvisibleTo(observer)||observer.distanceToSqr(mob)>18*18||
            !observer.hasLineOfSight(mob))return;
        float width=mob.getBbWidth(),h=mob.getBbHeight();
        var p=e.getPoseStack();
        p.pushPose();
        p.translate(0,h*.615,0);
        p.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        p.translate(0,0,Math.min(.63,width*.565));
        p.mulPose(Axis.ZP.rotationDegrees(12.5f));
        float w=Mth.clamp(width*.398f,.15f,.355f)*(1.0f+.18f*Mth.cos(age*1.52f)*(1-Math.min(1,age/4)));
        p.scale(w,w*.493f,1);
        var out=e.getMultiBufferSource().getBuffer(INK);
        int color=LightTexture.pack(Math.max(11,LightTexture.block(e.getPackedLight())),LightTexture.sky(e.getPackedLight()));
        int alpha=(int)(255*Mth.clamp((17-age)/6,0,1));
        point(out,p.last(),-1,-1,0,1,color,alpha);
        point(out,p.last(),1,-1,1,1,color,alpha);
        point(out,p.last(),1,1,1,0,color,alpha);
        point(out,p.last(),-1,1,0,0,color,alpha);
        p.popPose();
    }
}
