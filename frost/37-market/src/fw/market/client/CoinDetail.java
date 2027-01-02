package fw.market.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.datafixers.util.Either;
import com.mojang.math.Axis;
import fw.market.Cash;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Presentation only. Never change the custom name or data stored on real money. */
@EventBusSubscriber(modid="frostmarket",value=Dist.CLIENT)
public final class CoinDetail {
    @SubscribeEvent public static void register(RegisterClientTooltipComponentFactoriesEvent event){
        event.register(Inspection.class,component->component);
    }

    @SubscribeEvent public static void name(ItemTooltipEvent event){
        var stack=event.getItemStack();
        if(!stack.is(Items.GOLD_NUGGET))return;
        var lines=event.getToolTip();
        boolean named=stack.has(DataComponents.CUSTOM_NAME)&&"Монета удачи".equals(stack.getHoverName().getString());
        if(!Cash.isCoin(stack)){
            if(named)lines.add(Math.min(1,lines.size()),Component.translatable("tooltip.frostmarket.imitation").withColor(0xff8874));
            return;
        }
        var title=Component.translatable("item.frostmarket.lucky_coin").withStyle(s->s.withColor(0xffd16a).withBold(true).withItalic(false));
        if(named&&!lines.isEmpty())lines.set(0,title);
        else lines.add(Math.min(1,lines.size()),title);
    }

    @SubscribeEvent public static void inspect(RenderTooltipEvent.GatherComponents event){
        var stack=event.getItemStack();
        if(!Cash.isCoin(stack))return;
        var lines=event.getTooltipElements();
        int at=Math.min(1,lines.size());
        int side=Math.min(106,Math.min(event.getScreenWidth()/3,event.getScreenHeight()-lines.size()*10-34));
        if(Screen.hasShiftDown()&&side>=52){
            lines.add(at,Either.right(new Inspection(stack,side)));
        }else if(side>=52){
            lines.add(at,Either.left(Component.translatable("tooltip.frostmarket.inspect").withColor(0x87d6d6)));
        }
    }

    // Pause on each face, then ease through the turn. Reopening the case always starts on the snowflake.
    private static long opened,last;
    private static float turn(){
        long now=Util.getMillis();
        if(now-last>320)opened=now;
        last=now;
        float phase=(now-opened)%5600/2800f;
        float t=Math.clamp((phase%1-.52f)/.48f,0f,1f);
        return (int)phase*180+180*t*t*(3-2*t)-9;
    }

    private record Inspection(ItemStack stack,int side) implements TooltipComponent,ClientTooltipComponent {
        @Override public int getHeight(){return side+4;}
        @Override public int getWidth(Font font){return side;}
        @Override public void renderImage(Font font,int x,int y,GuiGraphics g){
            int end=x+side,base=y+side;
            g.fillGradient(x,y,end,base,0xff0a2432,0xff07101c);
            for(int i=0;i<2;i++)for(int j=0;j<2;j++){
                int a=i==0?x:end-1,b=j==0?y:base-1;
                g.fill(a-5*i,b,a+6-5*i,b+1,0xffc28a48);
                g.fill(a,b-5*j,a+1,b+6-5*j,0xffc28a48);
                g.fill(a,b,a+1,b+1,0xffffdf93);
            }
            var mc=Minecraft.getInstance();
            var renderer=mc.getItemRenderer();
            var model=renderer.getModel(stack,mc.level,mc.player,0);
            var pose=g.pose();
            g.flush();
            pose.pushPose();
            try {
                float scale=side-10;
                pose.translate(x+side/2f,y+side/2f,60);
                pose.scale(scale,-scale,scale);
                pose.mulPose(Axis.XP.rotationDegrees(6));
                pose.mulPose(Axis.YP.rotationDegrees(turn()));
                Lighting.setupForFlatItems();
                renderer.render(stack,ItemDisplayContext.NONE,false,pose,g.bufferSource(),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,model);
                g.flush();
            }finally{
                Lighting.setupFor3DItems();
                pose.popPose();
            }
        }
    }
}
