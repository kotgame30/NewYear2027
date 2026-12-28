package frostbases.client;

import frostbases.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class FieldDial {
    private static ClientLevel scene;
    private static FieldPing sample;
    private static FieldPing alert;
    private static long end,bellEnd;
    public static void show(FieldPing ping){
        scene=Minecraft.getInstance().level;
        if(scene==null)return;
        if("ТРЕВОГА".equals(ping.band())){alert=ping;bellEnd=scene.getGameTime()+66;}
        else{sample=ping;end=scene.getGameTime()+21;FieldKitRenderer.sample(ping);}
    }
    private static final int PAPER=0xffffdfa5,TEAL=0xff87e3c5,BRASS=0xffb47740,DARK=0xff15242a;
    private static final String[] BEARING={"Впереди","Справа впереди","Справа","Справа сзади",
        "Сзади","Слева сзади","Слева","Слева впереди","Совсем рядом"};
    /** Park the reading over the free hand. The small alert, the crosshair and
     * the unfocused chat reserve their space even at a 320 x 240 UI resolution. */
    static int readoutX(Minecraft mc,int screen,int width){
        if(!mc.options.getCameraType().isFirstPerson())return (screen-width)/2;
        return mc.player.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?
            8:Math.max(8,screen-width-8);
    }
    static int readoutY(Minecraft mc,int x,int screen,int height,int fallback){
        if(!mc.options.getCameraType().isFirstPerson())return fallback;
        int top=Math.min(56,screen/2-height-17);
        var chat=mc.gui.getChat();
        if(x<chat.getWidth()+7){
            int space=screen-48-height-(int)Math.ceil(chat.getHeight()*chat.getScale());
            top=Math.min(top,Math.max(alert==null?8:46,space));
        }
        return Math.max(6,top);
    }
    private static void label(GuiGraphics g,String value,int x,int y,int width,int color){
        var font=Minecraft.getInstance().font;
        String t=font.width(value)<=width?value:font.plainSubstrByWidth(value,width-font.width("…"))+"…";
        g.drawString(font,t,x,y,color,false);
    }
    private static void housing(GuiGraphics g,int x,int y,int w,int h,int r,int color){
        g.fill(x+r,y,x+w-r,y+h,color);
        g.fill(x+1,y+1,x+w-1,y+h-1,color);
        g.fill(x,y+r,x+w,y+h-r,color);
    }
    private static void dial(GuiGraphics g,int x,int y,int direction){
        for(int i=-17;i<=17;i++){
            int edge=(int)Math.sqrt(17*17-i*i);
            g.fill(x-edge,y+i,x+edge+1,y+i+1,BRASS);
            if(Math.abs(i)<16){
                int inner=(int)Math.sqrt(15*15-i*i);
                g.fill(x-inner,y+i,x+inner+1,y+i+1,0xff0c1519);
            }
        }
        for(int i=0;i<8;i++){
            double a=i*Math.PI/4;
            int dx=(int)Math.round(12*Math.sin(a)),dy=-(int)Math.round(12*Math.cos(a));
            int c=i==direction?TEAL:i==0?PAPER:0xff546967;
            g.fill(x+dx-1,y+dy-1,x+dx+2,y+dy+2,c);
        }
        if(direction>=0 && direction<8){
            double a=direction*Math.PI/4;
            for(int j=-6;j<=12;j++){
                int dx=(int)Math.round(j*Math.sin(a)),dy=-(int)Math.round(j*Math.cos(a));
                g.fill(x+dx-1,y+dy-1,x+dx+1,y+dy+1,j<0?0xffba6846:TEAL);
            }
        }
        g.fill(x-2,y-2,x+2,y+2,direction==8?TEAL:BRASS);
        g.fill(x-1,y-1,x+1,y+1,PAPER);
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.level!=scene || scene==null){
            sample=alert=null;scene=null;return;
        }
        if(alert!=null && scene.getGameTime()>bellEnd)alert=null;
        if(sample!=null && (scene.getGameTime()>end || !(mc.player.getMainHandItem().getItem() instanceof Finder)))sample=null;
        if(mc.options.hideGui || mc.screen!=null)return;
        var g=event.getGuiGraphics();
        if(alert!=null){
            int right=g.guiWidth()-9;
            housing(g,right-168,11,168,30,4,0xffae5f38);
            housing(g,right-166,13,164,26,3,DARK);
            label(g,"ВЫЗОВ С ПОСТА",right-161,16,154,0xffffa56a);
            label(g,alert.text(),right-161,27,154,PAPER);
        }
        if(sample==null)return;
        int w=224,x=readoutX(mc,g.guiWidth(),w);
        int y=readoutY(mc,x,g.guiHeight(),46,g.guiHeight()-108);
        housing(g,x-1,y+1,w+2,46,5,0x76201a17);
        housing(g,x,y,w,45,5,0xff38251e);
        housing(g,x+1,y+1,w-2,43,4,BRASS);
        housing(g,x+3,y+3,w-6,39,3,DARK);
        boolean reception=sample.bars()>0;
        int dir=reception?sample.sector():-1;
        dial(g,x+24,y+22,dir);
        g.fill(x+45,y+6,x+46,y+39,0xff694c34);
        label(g,sample.band(),x+52,y+7,127,PAPER);
        for(int i=0;i<4;i++)g.fill(x+184+i*7,y+11-i*2,x+189+i*7,y+15,sample.bars()>i?TEAL:0xff39494a);
        String text=sample.text();
        if(text.startsWith("item.minecraft.")){
            int space=text.indexOf(' ');
            text=net.minecraft.network.chat.Component.translatable(space<0?text:text.substring(0,space)).getString()+(space<0?"":text.substring(space));
        }
        label(g,text,x+52,y+19,163,reception?TEAL:0xffbec4b8);
        String direction=dir>=0 && dir<BEARING.length?BEARING[dir]:
            reception?"Радиосвязь без пеленга":"Смени место или волну";
        label(g,direction,x+52,y+30,163,reception?PAPER:0xff8c9f9b);
    }
}
