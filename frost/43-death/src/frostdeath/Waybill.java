package frostdeath;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;
import static frostdeath.WinterPlate.*;

/** Quantity-only receipt. No price selector after the player has signed the bag. */
final class Waybill {
    private final TrailScreen s;
    private int first,per=1;
    private boolean dropping;
    private Wire.Page page;
    Waybill(TrailScreen s){this.s=s;}
    boolean handles(){return s.mode()==Wire.OPENED||ParcelPage.accepts(s.mode())&&s.mode()!=Wire.FOLD;}
    void update(){first=0;dropping=false;page=s.page;}
    void turn(int by){first=Math.clamp(first+by*per,0,Math.max(0,(page.lines().size()-1)/per*per));}
    boolean key(int key){
        if(key==GLFW.GLFW_KEY_ESCAPE&&dropping){dropping=false;return true;}
        if(key==GLFW.GLFW_KEY_PAGE_DOWN||key==GLFW.GLFW_KEY_PAGE_UP){turn(key==GLFW.GLFW_KEY_PAGE_DOWN?1:-1);return true;}
        return false;
    }
    private int group(Wire.Line r){
        return r.has(Wire.REST)?2:r.has(Wire.SOLD)||r.has(Wire.PARKED)?1:0;
    }
    private void sheet(int x,int y,int w,int h){
        var g=s.g;
        boolean owner=s.mode()==Wire.DEED,receipt=s.mode()==Wire.OPENED;
        boolean parked=page.lines().stream().anyMatch(a->a.has(Wire.PARKED));
        String[] bins=owner?new String[]{"Вернуть","Унесено","Под залогом"}:
            receipt?(parked?new String[]{"В инвентаре","На стойке"}:new String[]{"В инвентаре"}):
            new String[]{s.mode()==Wire.UNSEAL?"Получишь сейчас":page.action().equals("Вернуть своё")?"Вернётся тебе":"В гараже"};
        int n=bins.length;
        int lineH=23,rows=Math.max(1,(h-31)/lineH);
        int part=(w-4*(n-1))/n;
        boolean cards=n>1;
        int cols=cards?Math.max(1,(part-8)/24):w>342?2:1;
        per=rows*cols;
        int length=page.lines().size();
        for(int i=0;i<n;i++){
            int k=i,xx=x+i*(part+4);
            var view=page.lines().stream().filter(r->n==1||group(r)==k).toList();
            int color=i==0?MINT:i==1?GOLD:ICE;
            tile(g,xx,y,part,h,WELL,0xff41524e);
            g.fill(xx+1,y+1,xx+part-1,y+19,i==0?0xff20433e:i==1?0xff4c3223:0xff2a3c48);
            s.center(bins[k],xx+part/2,y+6,color);
            if(view.isEmpty()){
                s.center("—",xx+part/2,y+29,MUTE);
                s.help(xx,y+19,part,h-19,"В этой части ничего нет.");
                continue;
            }
            boolean named=view.size()<=rows||!cards;
            int width=named?(part-8)/(view.size()<=rows?1:cols):24;
            int visibleCols=named&&view.size()<=rows?1:cols;
            if(first>=view.size()){
                s.center("· · ·",xx+part/2,y+30,MUTE);continue;
            }
            for(int j=first;j<Math.min(first+per,view.size());j++){
                var r=view.get(j);
                int local=j-first,a=xx+5+local%visibleCols*width,b=y+24+local/visibleCols*lineH;
                if(named&&view.size()==1&&n==1&&width>205){
                    int len=Math.min(s.len(s.name(r)),width-62)+62;
                    a+=Math.max(0,(width-len)/2);
                }
                boolean over=s.over(a,b,width-2,lineH-1);
                int extent=Math.min(width-2,xx+part-a-2);
                if(over)g.fill(a,b,a+extent,b+21,0xff304342);
                tile(g,a,b,21,21,0xff223531,over?GOLD:0xff536258);
                ParcelRoll.stack(s,r,r.count(),a+2,b+2);
                if(named){
                    String title=s.name(r)+(r.count()>1?" ×"+r.count():"");
                    s.label(title,a+25,b+6,extent-26,r.has(Wire.COIN)?GOLD:SNOW);
                }
                if(over)s.explain(s.name(r)+" ×"+r.count()+"\n"+r.detail());
            }
        }
        if(cards){
            length=0;
            for(int i=0;i<n;i++){int k=i;length=Math.max(length,(int)page.lines().stream().filter(r->group(r)==k).count());}
        }
        first=Math.min(first,Math.max(0,(length-1)/per*per));
        if(length>per){
            s.button("prev",x,y+h+3,18,16,"‹",false,first>0,()->turn(-1));
            s.button("next",x+w-18,y+h+3,18,16,"›",false,first+per<length,()->turn(1));
            s.center((1+first/per)+" / "+((length+per-1)/per),x+w/2,y+h+7,SNOW);
        }
    }
    void render(GuiGraphics g,int mx,int my){
        s.prepare(g,mx,my);
        int n=page.lines().size();
        boolean shortList=n<=2&&s.mode()!=Wire.DEED;
        int w=s.w=Math.min(s.width-10,s.mode()==Wire.DEED?437:shortList?312:380);
        int h=s.h=Math.min(s.height-10,shortList?204:246);
        int x=s.x=(s.width-w)/2,y=s.y=(s.height-h)/2;
        int a=x+11,b=y+34,foot=y+h-31,body=w-22;
        g.fillGradient(0,0,s.width,s.height,0x65121f25,0xa7091719);
        chassis(g,x,y,w,h);
        s.caption(page.title(),"",s.ticks,s::onClose,"До возврата хозяину. Часы идут только в выживании.");
        int blurb=y+h-62;
        sheet(a,b,body,blurb-b-21);
        if(dropping){
            s.wrap("Мешок останется на земле. Любой, кто его найдёт, сможет забрать всё внутри.",a,blurb,body,2,BAD);
            int half=(body-5)/2;
            s.button("back",a,foot,half,22,"Оставить при себе",false,true,()->dropping=false);
            s.button("drop",a+half+5,foot,body-half-5,22,"Снять и спрятать",true,true,()->s.send(Wire.DROP,0,0));
            return;
        }
        s.wrap(page.hint(),a,blurb,body,2,page.feedback()==Wire.Page.ATTENTION?BAD:MUTE);
        switch(s.mode()){
            case Wire.DEED -> {
                if(page.allowed()==0)s.button("done",a,foot,body,22,"Готово",true,true,s::onClose);
                else{
                    int half=(body-5)/2;
                    s.button("detail",a,foot,half,22,"По отдельности",false,true,()->s.send(Wire.OPEN,0,0));
                    s.button("returnAll",a+half+5,foot,body-half-5,22,"Вернуть всё",true,true,()->s.send(Wire.ALL,0,0));
                }
            }
            case Wire.UNSEAL -> {
                int small=Math.min(116,body/3);
                s.button("list",a,foot,small,22,"К списку",false,true,()->s.send(Wire.BACK,0,0));
                s.button("collect",a+small+6,foot,body-small-6,22,"Забрать",true,true,()->s.send(Wire.ACCEPT,0,0));
            }
            case Wire.BAG -> {
                int w3=(body-10)/3;
                s.button("stash",a,foot,w3,22,"Спрятать",false,true,()->dropping=true);
                s.button("pass",a+w3+5,foot,w3,22,"Передать",false,true,()->s.send(Wire.GIVE,0,0));
                s.button("closeBag",a+2*w3+10,foot,body-2*w3-10,22,"Готово",true,true,s::onClose);
            }
            case Wire.FOUND -> s.button("pickup",a,foot,body,22,page.action(),true,true,()->s.send(Wire.SEND,0,1));
            default -> s.button("done",a,foot,body,22,"Готово",true,true,s::onClose);
        }
    }
}
