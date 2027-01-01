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

/** A jewellery case doubles as a consignment desk. No client-side row includes
 * the unpublished route, seller, serial, or another player's inventory. */
final class PressPanel extends ServicePanel {
    private static final ResourceLocation ART=MarketScreen.art("press");
    private static final int CREAM=0xffffeed6,BRASS=0xffffce72,RED=0xff952d29,INK=0xff371d19,
        MINT=0xffafeed9,ROSE=0xffffb395,LILAC=0xffdfc5fc;
    private final String state,title,sub;
    private final JsonObject data;
    private final Font font=Minecraft.getInstance().font;
    private final Map<String,ItemStack> icons=new HashMap<>();
    private final long began=Util.getMillis();
    private double t;
    PressPanel(String title,String sub,JsonObject data){
        this.title=title;this.sub=sub;this.data=data;state=txt("mode");
    }
    private int num(String k){return data.has(k)?data.get(k).getAsInt():0;}
    private String txt(String k){return data.has(k)?data.get(k).getAsString():"";}
    private boolean flag(String k){return data.has(k)&&data.get(k).getAsBoolean();}
    private void centre(GuiGraphics g,String s,int x,int y,int room,int c){
        if(font.width(s)>room)s=font.plainSubstrByWidth(s,room-7)+"…";
        g.drawString(font,s,x-font.width(s)/2,y,c,false);
    }
    private void blit(GuiGraphics g,int x,int y,int w,int h,int u,int v,int tw,int th){
        g.blit(ART,x,y,w,h,2f*u,2f*v,tw*2,th*2,800,1120);
    }
    private void icon(GuiGraphics g,String key,int x,int y,int size){
        var item=icons.computeIfAbsent(key,id->new ItemStack(BuiltInRegistries.ITEM
            .getOptional(ResourceLocation.parse(id)).orElse(Items.PAPER)));
        var pose=g.pose();pose.pushPose();pose.translate(x-size*.5,y-size*.5,12);pose.scale(size/16f,size/16f,1);
        g.renderItem(item,0,0);pose.popPose();
    }
    private void crow(GuiGraphics g,int x,int y,int w,int mx,int my){
        int h=w*142/179;
        blit(g,x-w/2,y-h/2,w,h,136,380,179,142);
        if(w>=74){
            double eyeX=x+15*w/179.,eyeY=y-18*h/142.;
            double dx=mx-eyeX,dy=my-eyeY,dist=Math.max(50,Math.hypot(dx,dy));
            int u=(int)(eyeX+dx*4/dist),v=(int)(eyeY+dy*4/dist);
            g.fill(u-1,v-1,u+1,v+1,0xfffffbcc);
        }
    }
    private void compass(GuiGraphics g,int x,int y,int w,double degrees){
        var pose=g.pose();pose.pushPose();pose.translate(x,y,0);
        pose.mulPose(Axis.ZP.rotationDegrees((float)degrees));
        blit(g,-w/2,-w/2,w,w,314,389,84,84);pose.popPose();
    }
    private void seal(GuiGraphics g,int x,int y,int size){
        blit(g,x-size/2,y-size/2,size,size,340,246,60,61);
    }
    private void notice(GuiGraphics g,String note,int y,int color){
        int w=337;
        if(font.width(note)<=w){centre(g,note,200,y,w,color);return;}
        var rows=font.split(net.minecraft.network.chat.Component.literal(note),w);
        for(int i=0;i<Math.min(2,rows.size());i++)
            g.drawString(font,rows.get(i),200-font.width(rows.get(i))/2,y-5+i*10,color,false);
        hover=note;
    }
    @Override void render(GuiGraphics g,int x,int y,boolean close){
        hover="";t=(Util.getMillis()-began)/1000.;
        blit(g,0,0,400,246,0,0,400,246);
        centre(g,title,200,16,161,BRASS);
        switch(state){
            case "desk"->desk(g,x,y);
            case "prize"->prize(g,x,y);
            case "index"->list(g,x,y);
            case "compose"->compose(g);
            case "preview"->preview(g,x,y);
            default->read(g);
        }
        if(close)seal(g,379,22,22);
        centre(g,"×",379,18,14,CREAM);
    }
    private void desk(GuiGraphics g,int x,int y){
        int have=num("cash"),price=num("price"),left=num("left");
        String held=txt("input");int wait=Math.max(0,num("cooldown")-(int)t);
        centre(g,"Поводки",102,42,110,BRASS);
        icon(g,"minecraft:amethyst_shard",57,68,24);
        centre(g,"× "+price,83,64,28,CREAM);
        centre(g,"→",102,64,14,BRASS);
        icon(g,"minecraft:lead",121,68,26);
        centre(g,"× "+num("quantity"),147,64,36,CREAM);
        centre(g,"Связок осталось "+left,102,88,145,left>0?MINT:ROSE);
        g.fill(190,44,191,99,0xff926547);g.fill(189,68,192,72,BRASS);
        centre(g,"Как клюнет",289,42,137,LILAC);
        if(held.isEmpty()){
            icon(g,"minecraft:lapis_lazuli",233,67,18);
            icon(g,"minecraft:gold_ingot",255,67,19);
            icon(g,"minecraft:amethyst_shard",277,67,19);
        }else icon(g,held,251,68,26);
        centre(g,"→",296,63,14,BRASS);
        crow(g,333,68,47,x,y);
        centre(g,wait>0?"Снова через "+wait+" с":"Взамен — сюрприз",291,88,164,CREAM);
        centre(g,"Осколков с собой "+have,102,131,156,have>=price?MINT:ROSE);
        centre(g,"До смены · "+txt("time"),290,131,165,BRASS);
        notice(g,sub.isBlank()?flag("noteInHand")?"Цена твоя. Срок прежний.":num("due")>0?
            "Выручка · "+num("due")+" мон.":"Чужие наводки могут привести в засаду.":sub,179,sub.isBlank()?LILAC:CREAM);
    }
    private void list(GuiGraphics g,int x,int y){
        if(num("count")==0){
            crow(g,101,96,98,x,y);
            centre(g,"Есть что рассказать?",225,62,165,BRASS);
            centre(g,"Слух или маршрут",225,86,165,CREAM);
            centre(g,"за лист бумаги",225,99,165,LILAC);
        }
        centre(g,num("at")+" / "+num("last"),347,88,47,BRASS);
        centre(g,num("count")>0?"Записи игроков · "+num("count"):"Без имени автора",111,152,168,CREAM);
        centre(g,"При себе · "+num("cash")+" мон.",289,152,162,MINT);
        notice(g,sub,178,BRASS);
    }
    private void compose(GuiGraphics g){
        boolean resale=flag("resale");
        if(resale){
            centre(g,"Повторный тираж",111,54,151,LILAC);
            centre(g,txt("line"),201,91,325,BRASS);
            centre(g,txt("detail"),201,113,325,CREAM);
            centre(g,"Старая запись",201,148,308,LILAC);
        }else{
            if(!flag("rumour"))centre(g,"→",198,87,18,BRASS);
            else centre(g,"Без подписи",291,87,155,LILAC);
            String summary=flag("rumour")?txt("line"):txt("line")+"   /   "+txt("detail");
            centre(g,summary,200,148,343,CREAM);
        }
        notice(g,sub,178,BRASS);
    }
    private String valid(){return num("life")>1?"До конца следующей смены":"До конца этой смены";}
    private void preview(GuiGraphics g,int x,int y){
        compass(g,99,99,95,num("origin")*60+17*Math.sin(t*.43));
        seal(g,108,118,48);
        centre(g,"Цена · "+num("price")+" мон.",265,60,194,BRASS);
        centre(g,"При себе · "+num("cash")+" мон.",265,80,194,num("cash")>=num("price")?MINT:ROSE);
        centre(g,flag("own")?"Вернётся без оплаты":"Вскрытие при покупке",265,112,192,CREAM);
        centre(g,valid(),265,133,192,LILAC);
        notice(g,sub,179,ROSE);
    }
    private void read(GuiGraphics g){
        int drop=(int)Math.round(9*Math.exp(-t*14));
        blit(g,31,38+drop,338,128,0,244,338,128);
        if(data.has("line")){
            centre(g,txt("line"),200,75+drop,284,INK);
            centre(g,txt("detail"),200,95+drop,268,RED);
            centre(g,valid(),172,121+drop,202,INK);
        }else centre(g,"Оттиск погас",189,93+drop,236,RED);
        notice(g,sub,178,CREAM);
    }
    private void prize(GuiGraphics g,int x,int y){
        var item=data.getAsJsonArray("items").get(0).getAsJsonObject();
        crow(g,98,102,131,x,y);
        compass(g,263,88,79,-22+21*Math.exp(-t*3));
        icon(g,item.get("item").getAsString(),263,88,34+(int)Math.round(4*Math.sin(t*7)*Math.exp(-t*3)));
        centre(g,WinchPanel.label(item)+" × "+item.get("count").getAsInt(),263,141,203,MINT);
        notice(g,sub,179,BRASS);
    }
    @Override void button(GuiGraphics g,Part p,boolean hot,boolean disabled){
        int x=p.x(),y=p.y(),w=p.w(),h=p.h();
        boolean sheet=state.equals("index")&&w>225,lead=state.equals("desk")&&w>270;
        int k=disabled?3:hot?2:sheet?4:lead||p.kind().equals("primary")?1:0;
        int v=378+34*k;
        blit(g,x,y,14,h,0,v,14,30);
        blit(g,x+14,y,w-28,h,14,v,102,30);
        blit(g,x+w-14,y,14,h,116,v,14,30);
        if(sheet||lead)icon(g,"frostmarket:ink_leaf",x+27,y+h/2,18);
        if(lead)seal(g,x+w-30,y+h/2-1,24);
        if(sheet)centre(g,"›",x+w-26,y+8,15,k==4?RED:CREAM);
        int room=w-(lead||sheet?81:w<=74?20:26);
        centre(g,p.text(),x+w/2,y+(h-9)/2,room,disabled?0xffbec0c9:k==4?INK:CREAM);
        if(hot&&!p.tip().isBlank())hover=p.tip();
        else if(hot&&font.width(p.text())>room)hover=p.text();
    }
}
