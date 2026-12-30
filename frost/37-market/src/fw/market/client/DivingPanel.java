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

/** Wheelhouse / diving bell. At the bottom the only continuously changing
 * number is real air from the player, never a new service timer. */
final class DivingPanel extends ServicePanel {
    private static final ResourceLocation ART=MarketScreen.art("diving_case");
    private static final int CREAM=0xffffeed6,BRASS=0xffffce72,RED=0xfffd7450,INK=0xff112c34,
        MINT=0xffafeed9,ROSE=0xffffb395,OCEAN=0xff88cfda;
    private final String state,title,sub;
    private final JsonObject data;
    private final Font font=Minecraft.getInstance().font;
    private final Map<String,ItemStack> icons=new HashMap<>();
    private final long began=Util.getMillis();
    private double t;
    DivingPanel(String title,String sub,JsonObject data){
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
        g.blit(ART,x,y,w,h,2f*u,2f*v,tw*2,th*2,800,1040);
    }
    private void icon(GuiGraphics g,String key,int x,int y,int size){
        var item=icons.computeIfAbsent(key,id->new ItemStack(BuiltInRegistries.ITEM
            .getOptional(ResourceLocation.parse(id)).orElse(Items.PAPER)));
        var pose=g.pose();pose.pushPose();pose.translate(x-size*.5,y-size*.5,12);pose.scale(size/16f,size/16f,1);
        g.renderItem(item,0,0);pose.popPose();
    }
    private JsonObject item(int index){return data.getAsJsonArray("items").get(index).getAsJsonObject();}
    private int count(int i){return item(i).get("count").getAsInt();}
    private String itemName(int i){return WinchPanel.label(item(i));}
    private String full(int i){return itemName(i)+(count(i)>1?" × "+count(i):"");}
    private void item(GuiGraphics g,int i,int x,int y,int size){
        icon(g,item(i).get("item").getAsString(),x,y,size);
    }
    private void buoy(GuiGraphics g,int x,int y,int w,float angle){
        var m=g.pose();m.pushPose();m.translate(x,y,0);
        m.mulPose(Axis.ZP.rotationDegrees(angle));
        blit(g,-w/2,-w, w,2*w,166,247,34,72);m.popPose();
    }
    private void port(GuiGraphics g,int x,int y,int diameter){
        int sz=diameter;
        blit(g,x-sz/2,y-sz/2,sz,sz,207,249,104,104);
    }
    private void bubbles(GuiGraphics g,int x,int y,int n){
        for(int i=1;i<=n;i++){
            double a=t*(.61+.16*(i%3))+1.36*i;
            int k=(int)(a*33%46);
            int u=x+(int)(9*Math.cos(a+i)),v=y-k;
            g.fill(u-1,v-1,u+1,v+1,0x8252ced9);
            g.fill(u,v-1,u+1,v,0xffa4efef);
        }
    }
    private void feedback(GuiGraphics g,String msg,int y,int col){
        if(font.width(msg)<=330){centre(g,msg,200,y,330,col);return;}
        var rows=font.split(net.minecraft.network.chat.Component.literal(msg),330);
        for(int i=0;i<Math.min(2,rows.size());i++)
            g.drawString(font,rows.get(i),200-font.width(rows.get(i))/2,y-6+10*i,col,false);
    }
    @Override void render(GuiGraphics g,int x,int y,boolean close){
        hover="";t=(Util.getMillis()-began)/1000.;
        blit(g,0,0,400,240,0,0,400,240);
        centre(g,title,201,14,174,CREAM);
        if(close)blit(g,366,11,25,24,266,446,40,40);
        centre(g,"×",376,18,14,CREAM);
        switch(state){
            case "pier","reel"->pier(g,x,y);
            case "land","tied"->trophy(g);
            case "dive"->{
                air(g);
                centre(g,flag("old")?"Что взять из сундука?":"На один крюк",200,42,158,BRASS);
                feedback(g,sub,161,flag("payable")?CREAM:ROSE);
            }
        }
    }
    private void air(GuiGraphics g){
        var p=Minecraft.getInstance().player;if(p==null)return;
        int air=Math.max(0,p.getAirSupply()),max=Math.max(1,p.getMaxAirSupply());
        int lit=Math.clamp((int)Math.ceil(air*10./max),0,10);
        centre(g,"Воздух",77,41,57,air<132?RED:OCEAN);
        for(int i=0;i<10;i++){
            int u=276+i*9;
            g.fill(u-3,40,u+3,47,INK);
            if(i<lit){
                g.fill(u-2,41,u+2,46,air<132?RED:OCEAN);
                g.fill(u-1,41,u+1,43,CREAM);
            }
        }
    }
    private void pier(GuiGraphics g,int x,int y){
        blit(g,21,34,144,140,0,244,154,150);
        bubbles(g,103,135,4);
        buoy(g,104,79+(int)Math.round(1.34*Math.sin(2*t)),14,(float)(11*Math.sin(t*1.52)));
        if(state.equals("reel")){
            centre(g,"На другом конце",265,43,195,BRASS);
            port(g,265,87,56);
            item(g,0,265,87,29);
            centre(g,full(0),265,118,205,MINT);
            feedback(g,sub.isBlank()?"Место на крюке одно. Тюк твой.":sub,166,sub.isBlank()?OCEAN:ROSE);
            return;
        }
        boolean key=flag("key"),sent=flag("done")&&!key;
        centre(g,sent?"Отлив · "+txt("time"):key?"Старый сундук":"Что зацепишь?",265,43,192,BRASS);
        for(int i=0;i<3;i++){
            int cx=207+i*58;
            boolean taken=(num("mask")&(1<<i))!=0;
            port(g,cx,77,44);
            if(!taken){
                item(g,i,cx,77,21);
                if(count(i)>1)centre(g,"×"+count(i),cx+12,90,25,CREAM);
            }else centre(g,"×",cx,74,16,OCEAN);
            if(Math.hypot(x-cx,y-77)<22)hover=taken?"Уже поднято":full(i);
        }
        String cost=key?(flag("open")?"Осталось поднять "+(3-num("sent")):"Береги ключ до дна"):
            sent?"Следом пойдёт другой груз":"Две нити и слиток меди";
        centre(g,cost,265,103,194,key||flag("supply")||sent?MINT:ROSE);
        centre(g,"За спуск — одна вещь",265,117,185,CREAM);
        String note=sent?"Ключ клюёт на удочку у пирса.":"Под буйком сундук. Тюк тяни с причала.";
        feedback(g,sub.isEmpty()?note:sub,166,sub.isEmpty()?OCEAN:CREAM);
    }
    private void trophy(GuiGraphics g){
        boolean diving=state.equals("tied");
        if(diving)air(g);
        int fall=(int)Math.round(Math.exp(-5*t)*5),y=100+fall;
        bubbles(g,127,131,5);bubbles(g,267,125,4);
        blit(g,51,83,56,31,179,410,73,43);
        blit(g,292,105,54,30,179,452,74,43);
        port(g,200,y,89);
        item(g,0,200,y,42);
        centre(g,full(0),200,148,292,BRASS);
        feedback(g,sub,165,MINT);
    }
    @Override void button(GuiGraphics g,Part p,boolean hot,boolean disabled){
        int x=p.x(),y=p.y(),w=p.w(),h=p.h();
        if(state.equals("dive")&&y==57){
            int i=(x-27)/118,cx=x+w/2;
            boolean gone=(num("mask")&1<<i)!=0;
            port(g,cx,y+32,hot&&!disabled?67:59);
            if(!gone)item(g,i,cx,y+32,hot?32:27);
            else centre(g,"×",cx,y+29,20,OCEAN);
            centre(g,gone?"Пусто":full(i),cx,y+65,w,gone?OCEAN:CREAM);
            centre(g,gone?"Поднято":disabled?"Закрыто":hot?"Зацепить":"Выбрать",cx,y+79,w,disabled?OCEAN:hot?BRASS:MINT);
            if(hot)hover=gone?"Эту вещь ты поднял":full(i)+" · "+p.tip();
            return;
        }
        int k=disabled?3:hot?2:p.kind().equals("primary")?1:0;
        int v=397+30*k;
        blit(g,x,y,15,h,2,v,15,28);
        blit(g,x+15,y,w-30,h,17,v,114,28);
        blit(g,x+w-15,y,15,h,131,v,15,28);
        centre(g,p.text(),x+w/2,y+(h-9)/2,w-27,disabled?OCEAN:CREAM);
        if(hot&&font.width(p.text())>w-27)hover=p.text();
    }
}
