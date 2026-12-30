package fw.market.client;

import com.google.gson.*;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import static fw.market.client.MarketScreen.Part;

/** One kettle, one dial. The fire, pressure and timing belong to the
 * server. The dial eases to the current reading instead of simulating heat. */
final class StovePanel extends ServicePanel {
    private static final ResourceLocation ART=MarketScreen.art("bathhouse");
    private static final int CREAM=0xffffeed6,BRASS=0xffffce72,RED=0xff952d29,INK=0xff371d19,
        MINT=0xffafeed9,ROSE=0xffffb395,HERB=0xff245541;
    private final String title,sub;
    private final long at;
    private final int stage;
    private final JsonObject data;
    private final Font font=Minecraft.getInstance().font;
    private final Map<String,ItemStack> icons=new HashMap<>();
    private final long began=Util.getMillis();
    private double t;
    StovePanel(String title,String sub,JsonObject data){
        this.title=title;this.sub=sub;this.data=data;stage=num("stage");at=clock();
    }
    private int num(String k){return data.has(k)?data.get(k).getAsInt():0;}
    private boolean flag(String k){return data.has(k)&&data.get(k).getAsBoolean();}
    private void centre(GuiGraphics g,String s,int x,int y,int room,int c){
        if(font.width(s)>room)s=font.plainSubstrByWidth(s,room-7)+"…";
        g.drawString(font,s,x-font.width(s)/2,y,c,false);
    }
    private void blit(GuiGraphics g,int x,int y,int w,int h,int u,int v,int tw,int th){
        g.blit(ART,x,y,w,h,2f*u,2f*v,tw*2,th*2,816,992);
    }
    private void icon(GuiGraphics g,String key,int x,int y,int size){
        var item=icons.computeIfAbsent(key,id->new ItemStack(BuiltInRegistries.ITEM
            .getOptional(ResourceLocation.parse(id)).orElse(Items.PAPER)));
        var pose=g.pose();pose.pushPose();pose.translate(x-size*.5,y-size*.5,12);pose.scale(size/16f,size/16f,1);
        g.renderItem(item,0,0);pose.popPose();
    }
    private long clock(){
        var w=Minecraft.getInstance().level;
        return w==null?0:w.getGameTime();
    }
    private void pipe(GuiGraphics g){
        blit(g,26,31,128,121,136*stage,241,136,127);
        int x=89,y=69;
        double pressure=(stage==0?0:stage==1?.5:.84);
        double rest=pressure*(1-Math.exp(-7*t));
        var m=g.pose();m.pushPose();
        m.translate(x,y,0);
        m.mulPose(Axis.ZP.rotationDegrees((float)(-96+203*rest+Math.sin(7*t)*pressure*2)));
        g.fill(-1,-12,1,1,RED);g.fill(-1,-2,2,2,INK);
        m.popPose();
        if(stage==0)return;
        for(int i=0;i<5;i++){
            int u=73+8*i,v=112+(int)(2*Math.sin(10*t+i*.88));
            g.fill(u,v,u+2,v+2,0xffffc556);
        }
        if(stage==2)for(int i=0;i<6;i++){
            double a=t*1.1+i*.82,v=a%1;
            int k=(int)Math.round(2+v*3),u=115+(int)(7*Math.sin(3*a)),y1=51-(int)(18*v);
            int alpha=(int)(171*(1-v));
            g.fill(u-k,y1-k/2,u+k,y1+k/2,(alpha<<24)|0xd7e9dd);
        }
    }
    @Override void render(GuiGraphics g,int x,int y,boolean close){
        hover="";t=(Util.getMillis()-began)/1000.;
        blit(g,0,0,400,240,0,0,400,240);
        centre(g,title,201,14,219,CREAM);
        centre(g,"×",377,18,14,close?BRASS:CREAM);
        pipe(g);
        long left=Math.clamp(num("seconds")-(clock()-at)/20,0L,180L);
        if(stage>0){
            String stamp=(left/60)+":"+(left%60<10?"0":"")+(left%60);
            centre(g,stamp,89,145,67,stage==1&&left<20?ROSE:BRASS);
        }
        String note;
        if(stage==0){
            boolean paid=flag("voucher");
            centre(g,paid?"Дрова приняты":"Чем топим?",263,51,195,RED);
            icon(g,paid?"minecraft:coal":"minecraft:charcoal",226,78,26);
            centre(g,paid?"+":"или",263,75,27,INK);
            icon(g,"minecraft:spruce_log",302,78,26);
            centre(g,paid?"С первой топки Йети":"Всего две штуки",263,97,195,INK);
            centre(g,paid?"Без доплаты":"У тебя · "+num("fuel"),263,113,193,paid||num("fuel")>=2?HERB:RED);
            note="Вдвоём дешевле. Следом — ягоды или мёд.";
        }else if(stage==1){
            boolean alone=flag("alone"),honey=flag("honey");
            int n=alone?2:1;
            centre(g,alone?"Сам за двоих":"Ты второй",263,52,190,RED);
            String fruit=honey?"minecraft:honey_bottle":"minecraft:sweet_berries";
            icon(g,fruit,alone?206:242,78,25);
            centre(g,"× "+n,alone?235:274,73,28,INK);
            if(alone){
                centre(g,"+",262,74,14,RED);
                icon(g,num("coal")>0?"minecraft:charcoal":"minecraft:spruce_log",290,79,24);
                centre(g,"× 1",319,73,28,INK);
            }
            centre(g,honey?"Мёд. Тару верну.":"Сладкие ягоды",263,96,185,INK);
            centre(g,alone?"Ель или древесный уголь":"Больше дров не нужно",263,111,200,
                num("fruit")>=n&&(!alone||num("fuel")>=1)?HERB:RED);
            note=alone?"Позови друга. От него хватит одной порции.":"Растопили до тебя. Пар достанется обоим.";
        }else{
            boolean honey=flag("honey"),party=flag("pair");
            centre(g,party?"Пар на двоих":"С лёгким паром",263,51,193,RED);
            icon(g,honey?"minecraft:honey_bottle":"minecraft:sweet_berries",263,79,26);
            centre(g,"Быстрее оттаешь у печи.",263,97,197,INK);
            centre(g,"На полке можно подлечиться.",263,112,201,HERB);
            note=flag("own")&&left>90?"После топки ещё "+(left-90)+" с тепла в дороге.":"В бане жарко, пока идёт пар.";
        }
        if(!sub.isBlank())note=sub;
        centre(g,note,200,169,322,CREAM);
        if(x>167&&x<361&&y>65&&y<128){
            if(stage==0)hover=flag("voucher")?"Дрова уже отданы у очага":"Древесный уголь или еловые брёвна";
            if(stage==1)hover=(flag("honey")?"Бутылочек мёда":"Сладких ягод")+" с собой · "+num("fruit");
        }
    }
    @Override void button(GuiGraphics g,Part p,boolean hot,boolean disabled){
        int x=p.x(),y=p.y(),w=p.w(),h=p.h();
        int k=disabled?3:hot?2:p.kind().equals("primary")?1:0,v=369+31*k;
        blit(g,x,y,14,h,0,v,14,28);
        blit(g,x+14,y,w-28,h,14,v,116,28);
        blit(g,x+w-14,y,14,h,130,v,14,28);
        centre(g,p.text(),x+w/2,y+(h-9)/2,w-24,disabled?0xffcbc1b2:CREAM);
        if(hot&&!p.tip().isBlank())hover=p.tip();
        else if(hot&&font.width(p.text())>w-24)hover=p.text();
    }
}
