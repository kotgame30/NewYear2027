package frostbases.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Insets keep the book corners, staple and hinge geometry on whole pixels at all GUI scales. */
final class Folio {
    private static final ResourceLocation PAPER=Dials.graphic("folio");
    private Folio(){}
    private static void part(GuiGraphics g,int x,int y,int w,int h,int u,int v,int sw,int sh){
        if(w>0 && h>0)g.blit(PAPER,x,y,w,h,(float)u,(float)v,sw,sh,256,256);
    }
    private static void strip(GuiGraphics g,int x,int y,int w,int h,int u,int v,int sw,int sh,int left,int right){
        part(g,x,y,left,h,u,v,left,sh);
        part(g,x+left,y,w-left-right,h,u+left,v,sw-left-right,sh);
        part(g,x+w-right,y,right,h,u+sw-right,v,right,sh);
    }
    static void binding(GuiGraphics g,int x,int y,int w,int h){
        g.fill(x+4,y+2,x+w,y+h+1,0x6a090d10);
        strip(g,x,y,w,34,0,0,256,34,13,14);
        strip(g,x,y+34,w,h-63,0,34,256,63,13,14);
        strip(g,x,y+h-29,w,29,0,97,256,29,13,14);
        for(int i=47;i<h-40;i+=37)part(g,x+1,y+i,15,10,69,208,15,10);
    }
    static void ribbon(GuiGraphics g,int x,int y,boolean hot){part(g,x,y,20,24,hot?91:69,179,20,24);}
    static void tab(GuiGraphics g,int x,int y,int w,int h,boolean hot){
        strip(g,x,y,w,h,0,hot?201:179,64,20,6,6);
    }
    static void slip(GuiGraphics g,int x,int y,int w,int h,boolean hot){
        int u=hot?100:0;
        strip(g,x,y,w,6,u,128,96,6,25,9);
        strip(g,x,y+6,w,h-15,u,134,96,33,25,9);
        strip(g,x,y+h-9,w,9,u,167,96,9,25,9);
    }
    static void badge(GuiGraphics g,int x,int y,int size,boolean hot,boolean output){
        part(g,x,y,size,size,hot?142:output?166:118,180,22,22);
    }
    static void impression(GuiGraphics g,int x,int y){part(g,x,y,75,21,125,206,75,21);}
    static void board(GuiGraphics g,int x,int y,int w,int h){
        strip(g,x,y,w,5,0,228,254,5,6,6);
        for(int t=5;t<h-5;t+=16){
            int span=Math.min(16,h-5-t);
            strip(g,x,y+t,w,span,0,233,254,span,6,6);
        }
        strip(g,x,y+h-5,w,5,0,250,254,5,6,6);
    }
}
