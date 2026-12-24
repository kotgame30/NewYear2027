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
    private static long end;
    public static void show(FieldPing ping){
        scene=Minecraft.getInstance().level;
        if(scene!=null){sample=ping;end=scene.getGameTime()+21;}
    }
    private static final int PAPER=0xffffd990,TEAL=0xff8ae4bd,DARK=0xff101b20;
    private static void label(GuiGraphics g,String value,int x,int y,int color){
        var font=Minecraft.getInstance().font;
        String t=font.width(value)<=145?value:font.plainSubstrByWidth(value,136)+"…";
        g.drawString(font,t,x,y,color,false);
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(sample==null)return;
        if(mc.player==null || mc.level!=scene || scene.getGameTime()>end ||
            !(mc.player.getUseItem().getItem() instanceof Finder)){
            sample=null;scene=null;return;
        }
        if(mc.options.hideGui || mc.screen!=null)return;
        var g=event.getGuiGraphics();
        int x=(g.guiWidth()-201)/2,y=g.guiHeight()-94;
        g.fill(x-1,y+1,x+204,y+40,0x73202424);
        g.fill(x,y,x+202,y+38,0xff3f4846);
        g.fill(x+1,y+1,x+201,y+37,0xffbb834b);
        g.fill(x+2,y+2,x+200,y+36,DARK);
        for(int i=0;i<8;i++){
            int u=x+21+(int)Math.round(12*Math.sin(i*Math.PI/4)),v=y+19-(int)Math.round(12*Math.cos(i*Math.PI/4));
            g.fill(u-2,v-2,u+2,v+2,sample.sector()==i?PAPER:i==0?0xff667b78:0xff344749);
        }
        int dir=sample.sector();
        double a=dir*Math.PI/4;
        if(dir>=0 && dir<8 && sample.bars()>0)for(int j=2;j<12;j++){
            int u=x+21+(int)Math.round(j*Math.sin(a)),v=y+19-(int)Math.round(j*Math.cos(a));
            g.fill(u-1,v-1,u+1,v+1,TEAL);
        }
        g.fill(x+19,y+17,x+23,y+21,dir==8 && sample.bars()>0?PAPER:TEAL);
        g.fill(x+40,y+6,x+41,y+32,0xff614b3b);
        label(g,sample.band(),x+47,y+7,PAPER);
        String text=sample.text();
        if(text.startsWith("item.minecraft.")){
            int space=text.indexOf(' ');
            text=net.minecraft.network.chat.Component.translatable(space<0?text:text.substring(0,space)).getString()+(space<0?"":text.substring(space));
        }
        label(g,text,x+47,y+21,sample.bars()==0?0xffa4afaa:TEAL);
        for(int i=0;i<4;i++)g.fill(x+164+i*8,y+12-i*2,x+170+i*8,y+15,sample.bars()>i?TEAL:0xff3b4645);
    }
}
