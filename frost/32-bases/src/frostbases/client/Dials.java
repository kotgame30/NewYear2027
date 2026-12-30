package frostbases.client;

import frostbases.EquipmentSeries;
import frostbases.FrostBases;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Physical parts shared by the panels. All dimensions are native GUI pixels.
 * No menu state or device data is cached here. Positions come from the menu. */
final class Dials {
    static final int OFF=0, GREEN=1, AMBER=2, RED=3, AQUA=4, LILAC=5;
    static final int LIGHT=0xffffeed0, FAINT=0xffadb6b4, OK=0xffbdec9b, WARN=0xffffa27c;
    private static final Dials[] SETS=new Dials[EquipmentSeries.values().length];
    static {
        for(var s:EquipmentSeries.values())SETS[s.ordinal()]=new Dials(s);
    }
    static Dials of(EquipmentSeries series){return SETS[series.ordinal()];}
    final EquipmentSeries series;
    final int edge,highlight,shade;
    private final ResourceLocation atlas;
    private Dials(EquipmentSeries series){
        this.series=series;
        edge=switch(series){case STANDARD->0xffc7b994;case DESPICABLE->0xffaac0cf;case PHINEAS->0xffcd9873;};
        highlight=switch(series){case STANDARD->0xffffcc74;case DESPICABLE->0xffffcf56;case PHINEAS->0xff87eee0;};
        shade=switch(series){case STANDARD->0xff1a2526;case DESPICABLE->0xff131e2a;case PHINEAS->0xff251d2c;};
        atlas=art("parts");
    }
    static ResourceLocation graphic(String name){
        return ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"textures/gui/dials/"+name+".png");
    }
    ResourceLocation art(String group){return graphic(group+"_"+series.getSerializedName());}
    static void back(GuiGraphics g,ResourceLocation id,int x,int y,int w,int h){
        g.fill(x+8,y+7,x+w-2,y+h+2,0x6a090d10);
        g.fill(x+5,y+9,x+w+1,y+h-5,0x4c090d10);
        g.blit(id,x,y,0f,0f,w,h,w,h);
    }
    private void part(GuiGraphics g,int x,int y,int w,int h,int u,int v,int sw,int sh){
        if(w>0 && h>0)g.blit(atlas,x,y,w,h,(float)u,(float)v,sw,sh,256,256);
    }
    void part(GuiGraphics g,int x,int y,int u,int v,int w,int h){part(g,x,y,w,h,u,v,w,h);}

    /** One line in a stamped window. Keep cap height and preserve whole words.
     * Exceptional long names also have an unscaled reading under the pointer. */
    static void line(GuiGraphics g,Font f,String text,int x,int y,int w,int color,boolean middle){
        if(text==null || text.isEmpty() || w<1)return;
        int n=f.width(text);
        if(n<=w){
            g.drawString(f,text,middle?x+(w-n)/2:x,y,color,false);
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale((float)w/n,1,1);
        g.drawString(f,text,0,0,color,false);
        g.pose().popPose();
    }
    /** Prefer reflow to condensation. y points at the top of the text area. */
    static void rows(GuiGraphics g,Font f,String text,int x,int y,int w,int h,int color,boolean middle){
        if(text==null || text.isBlank() || w<1 || h<1)return;
        int max=Math.max(1,h/f.lineHeight);
        // A lever legend is a whole word. Minecraft's text splitter
        // otherwise leaves just 'ь' or 'ю' dangling below the button.
        if(max==1 || text.indexOf('\n')<0 && (text.indexOf(' ')<0 || f.width(text)*9<=w*10)){
            line(g,f,text.replace('\n',' '),x,y+(h-8)/2,w,color,middle);
            return;
        }
        Component s=Component.literal(text);
        int room=w;
        for(int i=0,start=0;i<=text.length();i++){
            if(i==text.length() || Character.isWhitespace(text.charAt(i))){
                if(i>start)room=Math.max(room,f.width(text.substring(start,i)));
                start=i+1;
            }
        }
        var list=f.split(s,room);
        for(int pass=0;list.size()>max && pass<5;pass++){
            room=Math.max(room+8,Math.max(f.width(text)/max+6,(int)Math.ceil(room*1.12)));
            list=f.split(s,room);
        }
        if(list.size()>max){
            line(g,f,text.replace('\n',' '),x,y+(h-8)/2,w,color,middle);
            return;
        }
        int yy=y+(h+1-list.size()*f.lineHeight)/2;
        for(var row:list){
            int n=f.width(row);
            if(n<=w)g.drawString(f,row,middle?x+(w-n)/2:x,yy,color,false);
            else{
                g.pose().pushPose();
                g.pose().translate(x,yy,0);g.pose().scale((float)w/n,1,1);
                g.drawString(f,row,0,0,color,false);
                g.pose().popPose();
            }
            yy+=f.lineHeight;
        }
    }

    /** Stamped key with unscaled end caps. A finger press is local feedback.
     * The latched position and indicator always use the acknowledged state. */
    int key(GuiGraphics g,int x,int y,int w,int h,boolean enabled,boolean hot,boolean latched,boolean danger){
        boolean held=enabled && hot && Minecraft.getInstance().mouseHandler.isLeftPressed();
        int n=latched?(hot?7:3):!enabled?2:danger?(hot?5:4):held?6:hot?1:0;
        int cap=Math.min(8,w/2),top=24*n;
        part(g,x,y,cap,h,0,top,cap,24);
        part(g,x+cap,y,w-2*cap,h,8,top,48,24);
        part(g,x+w-cap,y,cap,h,64-cap,top,cap,24);
        if(hot && enabled){
            g.fill(x+cap,y+1,x+w-cap,y+2,danger?WARN:highlight);
            if(held)g.fill(x+cap,y+2,x+w-cap,y+4,0x69000000);
        }
        return held || !enabled && !latched?1:0;
    }
    void bulb(GuiGraphics g,int cx,int cy,int state){
        part(g,cx-4,cy-4,72+10*Math.clamp(state,0,5),0,9,9);
    }
    void digit(GuiGraphics g,Font f,int n,int x,int y,boolean enabled,boolean hot){
        boolean held=enabled && hot && Minecraft.getInstance().mouseHandler.isLeftPressed();
        int top=y+(held?1:0);
        part(g,x,top,220,!enabled?52:hot?27:2,35,23);
        line(g,f,Integer.toString(n),x+6,top+6,23,enabled?0xff172025:0xffced7d5,true);
    }
    void toggle(GuiGraphics g,int x,int y,boolean on){
        part(g,x,y,72+(on?26:0),12,22,21);
    }
    void slider(GuiGraphics g,int x,int y,boolean on){
        part(g,x,y,72+(on?38:0),37,36,15);
    }
    void rotary(GuiGraphics g,int cx,int cy,double value,boolean live){
        part(g,cx-9,cy-9,72+(live?21:0),55,19,19);
        double a=4.5*Math.clamp(value,0,1)-2.25;
        stroke(g,cx,cy,cx+(int)Math.round(6*Math.sin(a)),cy-(int)Math.round(6*Math.cos(a)),live?LIGHT:FAINT);
    }
    void wheel(GuiGraphics g,int cx,int cy){part(g,cx-26,cy-26,164,4,53,54);}
    void slot(GuiGraphics g,int x,int y,int w,int h,int state){
        part(g,x,y,w,h,101+21*Math.clamp(state,0,3),149,20,20);
    }
    void slip(GuiGraphics g,int x,int y,int w,int h){
        // Keep the square edge of the card and the small folded corner.
        part(g,x,y,w,h,0,192,254,62);
    }
    static double ratio(long n,long total){return total<=0?0:Math.clamp((double)n/total,0,1);}
    void bar(GuiGraphics g,int x,int y,int w,int h,long n,long total,int ink){
        if(w<6 || h<4)return;
        part(g,x,y,w,h,72,118,160,11);
        int base=x+3,span=w-6;
        int pixels=(int)Math.round(span*ratio(n,total));
        if(pixels>0){
            g.fill(base,y+2,base+pixels,y+h-2,ink);
            g.fill(base,y+2,base+pixels,y+3,0x62ffffff);
            g.fill(base,y+h-3,base+pixels,y+h-2,0x54000000);
        }
        int steps=w>=130?20:w>=55?10:4;
        for(int k=1;k<steps;k++){
            int u=base+span*k/steps;
            g.fill(u,y+2,u+1,y+(k%(steps/2)==0?h-2:Math.min(5,h-2)),0xbc151d1d);
        }
        if(pixels>0 && pixels<span){
            int u=base+pixels;
            g.fill(u,y+1,u+1,y+h-1,LIGHT);
            g.fill(u-1,y+1,u+2,y+2,LIGHT);
        }
    }
    void glass(GuiGraphics g,int x,int y,int w,int h,double level,int color){
        int value=(int)Math.round(Math.clamp(level,0,1)*h);
        g.fill(x,y,x+w,y+h,0xff121e22);
        if(value>0){
            g.fill(x,y+h-value,x+w,y+h,color);
            g.fill(x,y+h-value,x+w,y+h-value+1,0x9fffffff);
        }
        g.fill(x+1,y+2,x+2,y+h-2,0x78ffffff);
        g.fill(x+w-2,y,x+w,y+h,0x56000000);
        for(int k=1;k<8;k++){
            int v=y+h*k/8;
            g.fill(x+w-(k%2==0?6:4),v,x+w-1,v+1,0xb5e1e4ce);
        }
    }
    static void stroke(GuiGraphics g,int x,int y,int u,int v,int color){
        int dx=u-x,dy=v-y,len=Math.max(1,Math.max(Math.abs(dx),Math.abs(dy)));
        for(int k=0;k<=len;k++){
            int a=x+Math.round((float)(k*dx)/len),b=y+Math.round((float)(k*dy)/len);
            g.fill(a,b,a+1,b+1,color);
        }
    }
    void needle(GuiGraphics g,int cx,int cy,int length,double amount){
        double a=(Math.clamp(amount,0,1)-.5)*Math.PI*.78;
        int x=cx+(int)Math.round(length*Math.sin(a)), y=cy-(int)Math.round(length*Math.cos(a));
        stroke(g,cx,cy,x,y,0xff322c22);
        stroke(g,x,y,(2*x+cx)/3,(2*y+cy)/3,0xffb23924);
        g.fill(cx-1,cy-1,cx+2,cy+2,0xff262826);
        g.fill(cx,cy-1,cx+1,cy,0xffb79e75);
    }
    void gauge(GuiGraphics g,int x,int y,int size,double amount){
        int w=size==0?24:size==1?48:63;
        int h=size==0?24:size==1?30:33;
        part(g,x,y,size==0?72:size==1?100:151,80,w,h);
        needle(g,x+w/2,y+(size==0?12:h-5),size==0?7:h-12,amount);
    }
    void counter(GuiGraphics g,Font f,String s,int x,int y,int w,boolean red){
        int step=Math.clamp(w/Math.max(1,s.length()),6,12);
        int xx=x+(w-step*s.length())/2;
        for(int j=0;j<s.length();j++){
            String c=s.substring(j,j+1);
            if(!c.isBlank())part(g,xx,y,step,16,red?86:73,149,12,16);
            line(g,f,c,xx,y+4,step,red?0xffffd6be:0xfff0e2bc,true);
            xx+=step;
        }
    }
    /** Opening a panel usually leaves the cursor on its centre. Let the player
     * see the instruments until they point to a specific reading and dwell. */
    static final class Reading {
        private int anchorX,anchorY;
        private boolean seen,pointed;
        private long after;
        void reset(){seen=pointed=false;}
        boolean ready(int x,int y){
            long now=Util.getMillis();
            if(!seen || Math.abs(anchorX-x)+Math.abs(anchorY-y)>2){
                anchorX=x;anchorY=y;pointed=seen;seen=true;after=now+370;
            }
            return pointed && now>=after;
        }
    }
    /** Needle damping between received values. A still instrument rests. */
    static final class Hand {
        private double shown;
        private long stamp;
        double read(double amount){
            long now=Util.getMillis();
            long elapsed=now-stamp;
            if(stamp==0 || elapsed<0 || elapsed>450)shown=amount;
            else if(elapsed!=0){
                shown+=(amount-shown)*(1-Math.exp(-elapsed/74.0));
                if(Math.abs(shown-amount)<.001)shown=amount;
            }
            stamp=now;
            return shown;
        }
    }
}
