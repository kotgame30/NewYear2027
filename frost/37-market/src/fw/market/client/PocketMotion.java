package fw.market.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Keep drinking and the third-person horn pose native. Hands mirror for left-handed players. */
@EventBusSubscriber(modid="frostmarket",value=Dist.CLIENT)
public final class PocketMotion {
    @SubscribeEvent public static void hands(RegisterClientExtensionsEvent event){
        for(String name:new String[]{"rainy_pack","cigarette"}){
            event.registerItem(new Lift(name.equals("rainy_pack")),
                    BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("frostmarket",name)));
        }
    }
    private static float smooth(float f){
        f=Mth.clamp(f,0,1);return f*f*(3-2*f);
    }
    private record Lift(boolean packet) implements IClientItemExtensions {
        @Override public boolean applyForgeHandTransform(PoseStack pose,LocalPlayer p,HumanoidArm arm,ItemStack item,
                float partial,float equipped,float swing){
            var hand=p.getMainArm()==arm?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND;
            if(!p.isUsingItem()||p.getUsedItemHand()!=hand||!p.getUseItem().is(item.getItem()))return false;
            float age=Math.max(0,p.getTicksUsingItem()+partial),sign=arm==HumanoidArm.RIGHT?1:-1;
            float a=smooth(age/(packet?6f:10f))*smooth((item.getUseDuration(p)-age)/(packet?4.5f:10f));
            float tap=packet?Mth.sin(Mth.clamp((age-7)/6f,0,1)*Mth.PI):smooth((age-12)/9f)*smooth((33-age)/9f);
            float x=packet?.248f:.43f,y=packet?.193f:.106f,z=packet?.06f:.37f;
            pose.translate(sign*(.56-x*a),-.52-.6*equipped+a*(y+.032*tap),-.72+z*a);
            pose.mulPose(Axis.ZP.rotationDegrees(sign*(packet?(17-23*tap):18)*a));
            pose.mulPose(Axis.YP.rotationDegrees(sign*(packet?21:8)*a));
            pose.mulPose(Axis.XP.rotationDegrees((packet?-13-9*tap:-66-6*tap)*a));
            return true;
        }
    }
}
