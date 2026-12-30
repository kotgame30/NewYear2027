package fw.aware;

import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import static fw.aware.SteelPaint.*;
import static fw.aware.Chapters.*;
import static fw.aware.ChapterFX.*;
import static fw.aware.ChapterView.*;
import static java.lang.Math.*;

/** Compact contextual readouts. Gauges disappear when the related reserve is empty.
 * Preview glyphs don't assert a hit; all values are from addressed server cues. */
final class ChapterHud {
    static void render(GuiGraphics g,int owner,double time){
        int w=g.guiWidth(),h=g.guiHeight(),x=w/2,y=h/2,row=0;
        var mc=Minecraft.getInstance();
        for(var c:cues){
            var f=c.f;int id=f.skill(),n=f.value(),k=f.phase();
            if(f.actor()!=owner||time>=c.until)continue;
            double power=c.a(time,min(2,f.duration()*.19),min(6,f.duration()*.42));
            int color=tone(id);
            if(k==GAUGE){
                if(n<=0)continue;
                double amount=switch(id){case RAGE->n/100.;case RETURN->n/3.;case CADENCE->n/6.;case CUP->n/80.;case PULSE->(n&63)/40.;default->0;};
                String title=switch(id){
                    case CUP->"+"+dec(n);
                    case PULSE->dec(n>>6)+" / "+dec(n&63);
                    case CADENCE->n+" / 6";case RETURN->n+" / 3";
                    default->Integer.toString(n);
                };
                int edge=x>=186?x-142:x-49;
                int base=h-(x>=186?35:67)-(row++)*16;
                meter(g,edge,base,id,title,amount,power,color);continue;
            }
            if(k==SCOPE&&mc.options.getCameraType().isFirstPerson()){
                int range=n&1023,delta=n>>>13&65535;
                boolean gold=(n&2048)!=0,rest=(n&1024)!=0,breath=(n&4096)!=0;
                int rgb=gold?GOLD:breath?0xa9fafa:IVORY;
                if(range>0){
                    String value=dec(range)+" бл.";
                    int x1=x+17,y1=y-22;
                    g.fill(x1-3,y1-2,x1+mc.font.width(value)+3,y1+9,tint(0x0b1628,.65*power));
                    label(g,x1,y1,value,rgb,power);
                }
                if((n&(1<<29))!=0){
                    int dot=y+(int)round(clamp(h*.5*lens*delta/100000.,0.,h*.39));
                    g.fill(x-4,dot-1,x+5,dot+2,tint(INK,.7*power));
                    g.fill(x-4,dot,x+5,dot+1,tint(rgb,power));
                    g.fill(x,dot,x+1,dot+2,tint(WHITE,power));
                }
                if(rest)for(int side:new int[]{1,-1}){
                    g.fill(x+side*9,y+8,x+side*9+1,y+13,tint(rgb,power));
                    int left=x+(side<0?-9:5);g.fill(left,y+12,left+5,y+13,tint(rgb,power));
                }
                if(gold)for(int side:new int[]{1,-1})SteelHud.spark(g,x+side*13,y,GOLD,power);
                continue;
            }
            if(k==SIGHT&&id==INSIGHT){
                String[] types={"Мороз","Руны","Духи","Пламя","Тьма","Свет","Чары"};
                var name=types[min(6,n>>>16)];
                int l=x-mc.font.width(name)/2;
                label(g,l,y-39,name,color,power);
                bar(g,x,y-28,41,(n&255)/(double)max(1,(n>>8)&255),color,power);
                continue;
            }
            if(k==LINK&&(id==WRAP||id==RESCUE)||k==BUILD&&(id==CANVAS||id==SALVAGE||id==HONE||id==RIVET||id==ZERO||id==SETTING||id==MASTERWORK)){
                bar(g,x,y+21,45,c.u(time),color,power);continue;
            }
            if(k==STANCE&&id==BREATH){bar(g,x,y+28,31,1-c.u(time),color,power);continue;}
            if(k==HINT&&id==SPIRAL||k==HINT&&id==ELBOW||k==HINT&&id==RELOAD||k==HINT&&id==FOCUS||
               k==HINT&&id==PRESSURE||id==ADVANCE&&k==STANCE||id==CROSS&&k==GUARD){
                int dx=(int)round(12+4*(1-power));int edge=id==PRESSURE?0xff6142:color;
                if(id==RELOAD||id==ADVANCE){bar(g,x,y+17,21,1-c.u(time),color,power);continue;}
                for(int sign:new int[]{-1,1})for(int j=-3;j<=3;j++){
                    int u=x+sign*(dx+abs(j));
                    g.fill(u-1,y+j,u+2,y+j+1,tint(INK,.82*power));
                    g.fill(u,y+j,u+1,y+j+1,tint(edge,power));
                }
            }
        }
    }
    static String dec(int n){return n%10==0?Integer.toString(n/10):n/10+","+(n%10);}
    static void label(GuiGraphics g,int x,int y,String text,int rgb,double fade){
        if(fade>.06)g.drawString(Minecraft.getInstance().font,text,x,y,tint(rgb,fade),true);
    }
    static void bar(GuiGraphics g,int x,int y,int span,double pct,int rgb,double fade){
        int start=x-span/2,right=start+span;
        g.fill(start-1,y-1,right+1,y+2,tint(0x090d1c,.89*fade));
        g.fill(start,y,right,y+1,tint(0x435979,.85*fade));
        int end=start+(int)round(span*sat(pct));
        if(end>start)g.fill(start,y,end,y+1,tint(rgb,fade));
        SteelHud.spark(g,end-1,y,IVORY,fade*.79);
    }
    static void meter(GuiGraphics g,int x,int y,int id,String label,double charge,double a,int color){
        if(a<.03)return;
        int w=max(35,Minecraft.getInstance().font.width(label)+4);
        g.fill(x-9,y-7,x+w+11,y+7,tint(0x0b1528,.78*a));
        g.fill(x-10,y-4,x-9,y+4,tint(color,.87*a));
        g.setColor(1,1,1,(float)a);SkillBook.icon(g,id,x-2,y,13);g.setColor(1,1,1,1);
        label(g,x+9,y-5,label,color,a);
        int start=x+8,end=start+(int)(w*sat(charge));
        g.fill(start,y+4,start+w,y+5,tint(low(id),.7*a));
        g.fill(start,y+4,end,y+5,tint(color,a));
        if(charge>=1)SteelHud.spark(g,end-1,y+4,IVORY,a*.87);
    }
}
