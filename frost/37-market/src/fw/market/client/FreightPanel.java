package fw.market.client;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import fw.market.CatalogIcon;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import static fw.market.client.MarketScreen.Part;

/** An inspector's field case. Show the real object, the material that can be
 * recovered and the payee together. The seal is applied only on the receipt. */
final class FreightPanel extends ServicePanel {
    private static final ResourceLocation ART=MarketScreen.art("freight");
    private static final ResourceLocation BADGES=MarketScreen.art("supply_slips");
    private static final List<String> FACES=List.of("crow","beaver","walrus","yeti","sable","grinch");
    private static final String[] DIRECTIONS={"Север","Северо-восток","Восток","Юго-восток","Юг","Юго-запад","Запад","Северо-запад"};
    private static final int PAPER=0xffffedc6,BRASS=0xffffcd78,INK=0xff412218,RUST=0xff932420,JADE=0xff08403c;
    private final Minecraft mc=Minecraft.getInstance();
    private final Font font=mc.font;
    private final JsonObject data;
    private final String state;
    private final ItemStack model,raw,coin;
    private final long began=Util.getMillis();
    FreightPanel(JsonObject data){
        this.data=data;state=txt("mode");
        model=CatalogIcon.stack("frostmarket:bale_"+txt("from"));
        raw=CatalogIcon.stack(txt("goods"));coin=CatalogIcon.stack("frostmarket:coin");
    }
    private int num(String k){return data.has(k)?data.get(k).getAsInt():0;}
    private String txt(String k){return data.has(k)?data.get(k).getAsString():"";}
    private void label(GuiGraphics g,String text,int x,int y,int room,int c){
        float scale=Math.min(1,room/(float)Math.max(1,font.width(text)));
        if(scale<.76f){
            text=font.plainSubstrByWidth(text,(int)(room/.76)-font.width("…"))+"…";scale=.76f;
        }
        var pose=g.pose();pose.pushPose();
        pose.translate(Math.round(x-font.width(text)*scale*.5f),y+Math.round(4*(1-scale)),0);
        pose.scale(scale,scale,1);g.drawString(font,text,0,0,c,false);pose.popPose();
    }
    private static void blit(GuiGraphics g,int x,int y,int w,int h,int u,int v,int tw,int th){
        g.blit(ART,x,y,w,h,2f*u,2f*v,tw*2,th*2,800,688);
    }
    private void badge(GuiGraphics g,String key,int x){
        int at=FACES.indexOf(key);if(at>=0)g.blit(BADGES,x,55,21,21,13f,144f*at+3,39,39,308,1008);
    }
    private void inspect(GuiGraphics g,int x,int y,float t){
        if(model.isEmpty())return;
        g.flush();
        var buffers=mc.renderBuffers().bufferSource();var pose=g.pose();
        pose.pushPose();Lighting.setupForEntityInInventory();
        try{
            pose.translate(96,98-12*Math.pow(1-Math.min(1,t/.36),3),95);
            pose.scale(117,-117,117);
            pose.mulPose(Axis.XP.rotationDegrees((float)(17+Math.clamp((96-y)*.04,-6.,6.))));
            pose.mulPose(Axis.YP.rotationDegrees((float)(-21+Math.clamp((x-96)*.16,-21.,42.))));
            mc.getItemRenderer().renderStatic(model,ItemDisplayContext.NONE,LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,pose,buffers,mc.level,0);
            buffers.endBatch();
        }finally{Lighting.setupFor3DItems();pose.popPose();}
    }
    @Override void render(GuiGraphics g,int x,int y,boolean close){
        hover="";blit(g,0,0,400,226,0,0,400,226);
        boolean send=state.equals("send"),paid=state.equals("paid"),sealed=state.equals("sealed");
        String title=switch(state){
            case "send"->"Сбор груза";case "paid"->"Доставлено";case "sealed"->"Опломбировано";
            case "arrive"->"Приём груза";default->"Накладная";
        };
        label(g,title,96,42,120,paid?0xff94ffca:PAPER);
        float age=(Util.getMillis()-began)/1000f;
        inspect(g,x,y,age);
        label(g,model.getHoverName().getString(),96,154,120,BRASS);
        String heading=data.has("notch")&&!paid&&!state.equals("arrive")?
            DIRECTIONS[((num("notch")+4)/8)&7]+"  ·  около "+(num("pace")*100)+" м":"Рейс мастерской";
        label(g,heading,278,37,175,RUST);
        badge(g,"from",189);badge(g,"to",288);
        label(g,txt("sender"),239,62,54,INK);label(g,txt("receiver"),338,62,56,INK);
        label(g,"→",278,61,13,JADE);
        g.renderItem(raw,195,97);g.renderItem(coin,285,97);
        label(g,"× "+num("qty"),243,99,51,INK);label(g,"+ "+num("pay")+" мон.",339,99,58,JADE);
        label(g,send?"Есть "+num("held"):"Внутри",229,120,82,send&&num("held")<num("qty")?RUST:INK);
        label(g,paid?"Получено":"При сдаче",326,120,79,JADE);
        var lines=font.split(Component.literal(txt("text")),175);
        for(int i=0;i<lines.size();i++){
            var row=lines.get(i);
            g.drawString(font,row,277-font.width(row)/2,138+i*10,data.get("error").getAsBoolean()?RUST:INK,false);
        }
        if(paid||sealed){
            int w=39+(int)(25*Math.pow(1-Math.min(1,age/.35),3));
            var pose=g.pose();pose.pushPose();pose.translate(144,125,179);
            pose.mulPose(Axis.ZP.rotationDegrees(-14));
            blit(g,-w/2,-w/2,w,w,paid?244:172,234,60,60);pose.popPose();
        }
        if(x>=182&&x<374&&y>26&&y<52&&data.has("notch"))hover="По прямой от места отправки";
        if(x>180&&x<279&&y>82&&y<131)hover=raw.getHoverName().getString()+" × "+num("qty");
        if(x>279&&x<372&&y>82&&y<131)hover=paid?"Уже у тебя":"Получит тот, кто доставит тюк";
        if(x>25&&x<170&&y>48&&y<172)hover=model.getHoverName().getString()+" · "+txt("sender")+" → "+txt("receiver");
        label(g,"×",379,17,14,close?0xffff6948:PAPER);
    }
    @Override void button(GuiGraphics g,Part p,boolean hot,boolean disabled){
        int k=disabled?3:hot?2:p.kind().equals("primary")?1:0;
        int x=p.x(),y=p.y(),w=p.w(),h=p.h(),v=229+k*28;
        blit(g,x,y,16,h,5,v,16,26);blit(g,x+16,y,w-32,h,21,v,133,26);blit(g,x+w-16,y,16,h,154,v,16,26);
        label(g,p.text(),x+w/2,y+(h-8)/2,w-28,disabled?0xffc7baad:hot?0xffffdf8b:PAPER);
        if(hot)hover=p.tip();
    }
}
