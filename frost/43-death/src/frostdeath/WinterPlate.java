package frostdeath;

import net.minecraft.client.gui.GuiGraphics;

/** Riveted enamel, brass and unbleached paper, all drawn at GUI resolution. */
final class WinterPlate {
    private WinterPlate(){}
    static final int SHADE=0xff0a131a, NIGHT=0xff13232c, WELL=0xff0c1a21, IRON=0xff314b53,
        LIP=0xff56717a, RIM=0xff88a2a3, SNOW=0xfff0f7f2, MUTE=0xffb3cccd, BRASS=0xffac713e,
        GOLD=0xffffd18a, ICE=0xff92d0ea, MINT=0xff96eac8, PINE=0xff26554e, RUST=0xff833d2e,
        BAD=0xffff9a7f, PAPER=0xffffe8b9, INK=0xff26282a, NOTE=0xff62482d, TEAL=0xff14534d;

    static void tile(GuiGraphics g,int x,int y,int w,int h,int fill,int edge){
        g.fill(x,y,x+w,y+h,edge);g.fill(x+1,y+1,x+w-1,y+h-1,fill);
    }
    static void screw(GuiGraphics g,int x,int y){
        g.fill(x-1,y,x+2,y+2,SHADE);
        g.fill(x,y-1,x+1,y+2,0xffbb8753);
        g.fill(x-1,y,x+2,y+1,GOLD);
        g.fill(x-1,y-1,x,y,0xffffda8e);
    }
    static void chassis(GuiGraphics g,int x,int y,int w,int h){
        g.fill(x+2,y+4,x+w+3,y+h+4,0x9905090c);
        tile(g,x,y,w,h,IRON,SHADE);
        g.fill(x+1,y+1,x+w-1,y+2,RIM);
        g.fill(x+1,y+2,x+2,y+h-1,LIP);
        g.fill(x+2,y+h-3,x+w-1,y+h-1,0xff22353d);
        tile(g,x+4,y+4,w-8,h-8,NIGHT,SHADE);
        g.fillGradient(x+5,y+5,x+w-5,y+26,0xff35535b,0xff243b45);
        g.fill(x+5,y+26,x+w-5,y+27,SHADE);
        g.fill(x+5,y+27,x+w-5,y+28,LIP);
        g.fill(x+6,y+26,x+30,y+27,GOLD);
        g.fill(x+6,y+27,x+30,y+28,BRASS);
        for(int i=0;i<4;i++)g.fill(x+32+3*i,y+26,x+34+3*i,y+27,BRASS);
        for(int a:new int[]{x+3,x+w-4})for(int b:new int[]{y+3,y+h-4})screw(g,a,b);
    }

    static void ticket(GuiGraphics g,int x,int y,int w,int h){
        Kit.note(g,x,y,w,h,false);
        for(int i=7;i<w-10;i+=4)g.fill(x+i,y+29,x+i+2,y+30,0xffbfa477);
        for(int side:new int[]{x,x+w-2})g.fill(side,y+27,side+2,y+32,NIGHT);
    }
    static void pips(GuiGraphics g,int x,int y,int amount,int cap){
        for(int i=0;i<Math.min(cap,8);i++){
            int left=x+i*8;
            g.fill(left,y,left+6,y+7,SHADE);
            g.fill(left+1,y+1,left+5,y+6,i<amount?BRASS:IRON);
            g.fill(left+1,y+1,left+5,y+4,i<amount?GOLD:LIP);
        }
    }
    static void blink(GuiGraphics g,int x,int y,int tone){
        g.fill(x-2,y-2,x+3,y+3,SHADE);
        g.fill(x-1,y-1,x+2,y+2,tone);g.fill(x-1,y-1,x,y,SNOW);
    }
    static void buckle(GuiGraphics g,int x,int y){
        g.fill(x-4,y,x+4,y+4,0xff522d22);g.fill(x-3,y-2,x+3,y+5,0xff8e352b);
        g.fill(x-4,y-1,x+4,y+3,0xffa34236);g.fill(x-2,y-2,x+2,y-1,0xffdb6443);
        g.fill(x-2,y+1,x+2,y+2,GOLD);g.fill(x-1,y,x+1,y+3,GOLD);
    }
    static void pack(GuiGraphics g,int x,int y,int s){
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(s,s,1);
        tile(g,5,0,6,6,BRASS,SHADE);g.fill(6,2,10,5,NIGHT);
        tile(g,0,5,16,8,0xff842821,SHADE);
        tile(g,1,3,14,12,0xffb53c2b,SHADE);
        g.fill(2,7,14,13,0xffb9402c);
        tile(g,1,2,14,6,0xffd75232,0xff511e1a);
        g.fill(2,3,14,4,0xffed8351);g.fill(2,6,14,7,0xff84261f);
        g.fill(7,4,9,6,GOLD);
        for(int i:new int[]{3,11}){
            g.fill(i,3,i+2,14,0xff553321);g.fill(i,3,i+1,13,0xff885637);
            g.fill(i,8,i+2,10,GOLD);g.fill(i,10,i+2,11,BRASS);
        }
        g.fill(6,10,8,13,PAPER);g.fill(9,10,10,12,PAPER);
        g.fill(5,7,11,10,BRASS);g.fill(6,6,10,11,BRASS);
        g.fill(6,7,10,10,PINE);g.fill(7,8,9,9,GOLD);
        g.pose().popPose();
    }
    static void lantern(GuiGraphics g,int x,int y){
        g.pose().pushPose();g.pose().translate(x,y,0);
        tile(g,5,0,6,5,GOLD,SHADE);g.fill(6,2,10,5,NIGHT);
        tile(g,3,3,10,10,0xff843727,SHADE);
        tile(g,1,4,14,3,BRASS,SHADE);
        g.fill(4,3,12,4,SNOW);g.fill(2,4,7,5,ICE);
        g.fill(4,6,12,11,0xffe9943a);g.fill(5,7,11,11,0xffffbf54);
        g.fill(7,6,9,11,PAPER);g.fill(6,8,9,10,SNOW);g.fill(7,10,9,11,GOLD);
        tile(g,2,11,12,3,BRASS,SHADE);
        g.fill(1,14,15,16,IRON);g.fill(1,13,6,15,ICE);
        g.fill(6,13,8,16,0xffc2462c);g.fill(9,13,10,15,0xff972f27);
        g.fill(11,14,14,15,SNOW);g.pose().popPose();
    }
    static void body(GuiGraphics g,int x,int y){
        // A padded parka on a coat stand. The silhouette stays clear when all its slots are empty.
        int d=0xff344f5c,m=0xff5d7d83,l=0xff93adab;
        g.fill(x-9,y+49,x+9,y+51,0xff172832);
        tile(g,x-6,y+1,12,12,m,d);g.fill(x-5,y,x+5,y+2,l);
        g.fill(x-4,y+4,x+4,y+11,d);g.fill(x-3,y+6,x+3,y+8,0xffb99165);
        for(int side:new int[]{-1,1}){
            int a=x+(side<0?-10:6),b=x+(side<0?-6:1);
            tile(g,a,y+15,4,17,m,d);g.fill(a,y+27,a+4,y+29,l);
            g.fill(b,y+31,b+5,y+46,m);g.fill(b,y+42,b+5,y+44,d);
            g.fill(b-(side<0?1:0),y+46,b+5+(side>0?1:0),y+49,l);
        }
        tile(g,x-7,y+13,14,21,m,d);
        g.fill(x-7,y+13,x+7,y+16,l);g.fill(x-4,y+15,x+4,y+17,l);
        g.fill(x,y+17,x+1,y+32,d);g.fill(x-6,y+26,x+6,y+29,d);
        g.fill(x-1,y+26,x+2,y+28,GOLD);
        for(int i:new int[]{-5,3})g.fill(x+i,y+17,x+i+2,y+24,0xffa07349);
    }
}
