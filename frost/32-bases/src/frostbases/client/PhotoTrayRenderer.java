package frostbases.client;

import com.mojang.math.Axis;
import frostbases.PowerNode;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Only the blank public model is rendered. The sheet key and the actual
 * image stay entirely on the server until somebody takes and opens it. */
final class PhotoTrayRenderer {
    private PhotoTrayRenderer(){}
    private static final ItemStack SAMPLE=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostbases:impression")));
    private static final WeakHashMap<PowerNode,Feed> FEED=new WeakHashMap<>();
    private static final class Feed {
        long first,last;
        float slide(long now){
            if(last==0 || now<last || now-last>25)first=now;
            last=now;
            return Math.clamp((now-first)/8f,0f,1f);
        }
    }
    static void draw(PowerRenderer.Draw r){
        var pose=r.pose();
        float slide=FEED.computeIfAbsent(r.n(),k->new Feed()).slide(r.n().getLevel().getGameTime());
        pose.pushPose();
        pose.translate(.515,.256-.081*slide,.19-.186*slide);
        pose.mulPose(Axis.XP.rotationDegrees(43f));
        pose.mulPose(Axis.ZP.rotationDegrees(-4f));
        pose.scale(.418f,.303f,.418f);
        Minecraft.getInstance().getItemRenderer().renderStatic(SAMPLE,ItemDisplayContext.NONE,
            r.light(),r.overlay(),pose,r.buffer(),r.n().getLevel(),0);
        pose.popPose();
    }
}
