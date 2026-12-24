package privateatlas;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import static privateatlas.Folio.*;
import static privateatlas.Stationery.*;

/** Ink for an issued bearing. Only a permitted stop is needed, including on an otherwise blank sheet. */
final class Bearing {
    private Bearing(){}
    private static void ray(GuiGraphics g,int x,int y,double a,double r,double s,float w,int ink){
        double u=Math.sin(a),v=-Math.cos(a);
        line(g,x+u*r,y+v*r,x+u*s,y+v*s,w,ink);
    }
    private static void ring(GuiGraphics g,int x,int y,int r,int n,int color){
        for(int i=0;i<n;i++){
            double a=2*Math.PI*i/n,b=2*Math.PI*(i+1)/n;
            line(g,x+r*Math.cos(a),y+r*Math.sin(a),x+r*Math.cos(b),y+r*Math.sin(b),.8f,color);
        }
    }
    // A compass printed on a blank bearing sheet, deliberately not a terrain layer.
    static void compass(GuiGraphics g,Chart c,Stop pole,boolean sealed,java.util.List<int[]> labels){
        int x=c.sx(pole.x()+.5),y=c.sy(pole.z()+.5);
        int r=Math.min(108,Math.min(c.w-76,c.h-56)/2);
        if(r<37||!c.contains(x,y))return;
        int ink=sealed?0x75683324:0x81305650,faint=0x4659543d;
        ring(g,x,y,r,64,ink);ring(g,x,y,r-3,64,faint);ring(g,x,y,r*3/4,56,faint);
        for(int i=0;i<64;i++){
            double a=i*Math.PI/32;
            ray(g,x,y,a,r-3,r-3-(i%8==0?9:i%4==0?6:3),i%8==0?1.4f:.8f,ink);
            if(i%4!=0)continue;
            double s=r*(i%16==0?.93:i%8==0?.77:.52),d=r*(i%8==0?.078:.034);
            double u=Math.sin(a),v=-Math.cos(a);
            ray(g,x,y,a,r*.13,s,1f,ink);
            for(int j:new int[]{-1,1}){
                double k=x+u*r*.225-j*v*d,l=y+v*r*.225+j*u*d;
                line(g,k,l,x+u*s,y+v*s,.9f,ink);
                line(g,k,l,x+u*r*.13,y+v*r*.13,.8f,faint);
                if(j>0)for(int m=0;m<3;m++)line(g,k,l,x+u*s*(.42+.18*m),y+v*s*(.42+.18*m),.7f,faint);
            }
        }
        ring(g,x,y,Math.max(6,(int)(r*.13)),32,ink);
        var font=Minecraft.getInstance().font;
        center(g,font,"С",x,y-r-14,RED);center(g,font,"Ю",x,y+r+6,BLUE);
        center(g,font,"З",x-r-10,y-4,BLUE);center(g,font,"В",x+r+10,y-4,BLUE);
        // Long cartouches can sit above or below the mark. Leave all four bearings legible.
        labels.add(new int[]{x-5,y-r-16,x+5,y-r-4});
        labels.add(new int[]{x-5,y+r+4,x+5,y+r+16});
        labels.add(new int[]{x-r-15,y-6,x-r-5,y+6});
        labels.add(new int[]{x+r+5,y-6,x+r+15,y+6});
    }
    static void seal(GuiGraphics g,Chart c,Route route,boolean active){
        var v=route.visible();if(v==null)return;
        int x=c.sx(v.x()+.5),y=c.sy(v.z()+.5);
        int ax=c.sx((v.x()>>4)*16),az=c.sy((v.z()>>4)*16),n=(int)Math.round(16*c.scale);
        if(n>=25){
            g.fill(ax,az,ax+n,az+n,0x1ba33320);
            outline(g,ax,az,n,n,0xa7a2422c);
            for(int i=0;i<4;i++){
                int a=(i&1)==0?ax:ax+n-1,b=i<2?az:az+n-1;
                line(g,a,b,a+((i&1)==0?5:-5),b,1.8f,RED);
                line(g,a,b,a,b+(i<2?5:-5),1.8f,RED);
            }
        }
        if(!c.contains(x,y))return;
        wax(g,x,y,route.stage()+1,active);
    }
    static void wax(GuiGraphics g,int x,int y,int n,boolean active){
        for(int i:new int[]{-1,1}){
            line(g,x+i*4,y+5,x+i*7,y+16,6.6f,0xff682823);
            line(g,x+i*4,y+5,x+i*7,y+15,4,0xffaa472d);
            line(g,x+i*5,y+5,x+i*7,y+14,1,GOLD);
        }
        circle(g,x,y+1,12,0x5d331c1c);
        circle(g,x,y,12,active?0xffffe39a:WHITE);
        circle(g,x,y,11,0xff742a25);
        circle(g,x-1,y-1,10,0xffc9633e);
        circle(g,x,y,9,0xff842b20);
        circle(g,x,y,8,0xffb74529);
        if(n>0)center(g,Minecraft.getInstance().font,Integer.toString(n),x+1,y-3,WHITE);
        else{line(g,x-5,y,x-1,y+4,2,WHITE);line(g,x-1,y+4,x+5,y-4,2,WHITE);}
        g.fill(x-4,y-10,x,y-9,0xfff09058);
    }
    static void progress(FolioScreen ui,Route route){
        int n=route.total();
        if(n<2)return;
        if(!ui.lineVisible(16)){ui.iy+=16;return;}
        var g=ui.g;int a=ui.left()+6,b=a+ui.inner-12,y=ui.iy+7;
        if(n>(b-a)/5){
            int done=a+Math.round((float)(b-a)*route.stage()/n);
            g.fill(a,y-1,b,y+2,RULE);g.fill(a,y-1,done,y+2,TEAL);
            circle(g,done,y,4,RED);circle(g,done,y,2,GOLD);ui.iy+=16;return;
        }
        int size=Math.min(3,Math.max(1,(b-a)/n/3));
        g.fill(a,y,b,y+1,RULE);
        for(int i=0;i<n;i++){
            int x=a+Math.round((float)(b-a)*i/(n-1));
            if(i==route.stage()){
                circle(g,x,y,size+2,RED);circle(g,x,y,size,GOLD);
            }else if(i<route.stage())circle(g,x,y,size,TEAL);
            else{circle(g,x,y,size,RULE);circle(g,x,y,size-1,PAPER);}
        }
        ui.iy+=16;
    }
}
