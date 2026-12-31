package northatlas;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import northatlas.mixin.ForestProgress;
import static northatlas.ForestPage.fit;
import static northatlas.ForestPage.tip;

/** Four chapters inside the tab strip. Keep the witch's original plate and runes. */
public final class TripPage {
    public interface PersonalPage {
        void index();
        void render(GuiGraphics g,Font f,int x,int y,int w,int h,int px,int py);
        boolean click(double a,double b,int button);
        boolean key(int key);
        boolean scroll(double a,double b,double delta);
    }
    private PersonalPage personal;
    public void attach(PersonalPage page){personal=java.util.Objects.requireNonNull(page);}
    public boolean scroll(double a,double b,double delta){return route==4&&personal!=null&&personal.scroll(a,b,delta);}
    private int count(){return personal==null?4:5;}
    static final int[] MAP={1,0,2,3};
    private final ForestPage white=new ForestPage();
    private static final int PAPER=0xfff0dfb8,INK=0xff463025,TEAL=0xff214452,NIGHT=0xff202941;
    private static final int GOLD=0xffc48d46,IVORY=0xffffedc5,BRASS=0xff91603c;
    int route=0,bx,by,bw;
    int mapIndex(){return MAP[route];}
    boolean link(double px,double py){return route==3?white.link(px,py):px>=bx&&px<bx+bw&&py>=by&&py<by+16;}
    private static int status(int site){
        var connection=Minecraft.getInstance().getConnection();if(connection==null)return 0;
        var list=connection.getAdvancements();var progress=((ForestProgress)(Object)list).forest$progress();
        int flags=0,i=0;
        for(var id:TripData.KEYS[site]){
            var holder=list.get(id);
            if(holder!=null){var mark=progress.get(holder);if(mark!=null&&mark.isDone())flags|=1<<i;}
            i++;
        }
        return flags;
    }
    static int countOnMap(int dungeon){
        return dungeon==3?ForestPage.count():Integer.bitCount(status(MAP[dungeon]));
    }
    private void select(int next){
        if(next==4&&personal!=null)personal.index(); if(route==next)return;
        route=next;bw=0;
        var mc=Minecraft.getInstance();
        if(mc.player!=null)mc.player.playSound(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,.35f,1.03f);
    }
    boolean key(int k){
        if(route==4&&personal.key(k))return true; switch(k){
            case 262,264 -> select((route+1)%count());
            case 263,265 -> select((route+count()-1)%count());
            default -> {return false;}
        }
        return true;
    }
    boolean click(double a,double b,int button,int x,int y,int w){
        if(button!=0||b<y+3||b>=y+19)return route==4&&personal.click(a,b,button);
        int n=w-42;
        for(int i=0;i<count();i++)if(a>=x+30+i*n/count()&&a<x+30+(i+1)*n/count()){select(i);return true;}
        return false;
    }
    void tabs(GuiGraphics g,Font f,int x,int y,int w,int px,int py){
        int n=w-42;
        for(int i=0;i<count();i++){
            int a=x+30+i*n/count(),b=x+30+(i+1)*n/count();
            boolean selected=i==route,hot=px>=a&&py>=y+3&&px<b&&py<y+19;
            int accent=i>=3?0xffb3f4fd:TripData.ICE[i];
            g.fill(a+1,y+3,b-1,y+19,selected?(i>=3?0xff284961:TripData.INK[i]):hot?0xff625242:0xff453628);
            if(selected)g.fill(a+1,y+18,b-1,y+19,accent);
            fit(g,f,i==4?"Личные":i==3?"Ведьма":TripData.BOSS[i],a+3,y+7,b-a-6,selected?0xffffda8f:0xfff0dfc7,true);
        }
    }
    void draw(GuiGraphics g,Font f,int x,int y,int width,int height,int px,int py){
        if(route==4){personal.render(g,f,x,y,width,height,px,py);return;}
        if(route==3){white.draw(g,f,x,y,width,height,px,py);return;}
        int flags=status(route),total=TripData.KEYS[route].length,done=Integer.bitCount(flags),ice=TripData.ICE[route];
        int split=x+Math.min(148,width*36/100),right=x+width,bot=y+height,center=(x+split)/2,side=split-x;
        QuestPage.frame(g,x,y,split,bot,BRASS,NIGHT);
        g.fill(x+2,y+2,split-2,bot-2,TripData.SKY[route]);
        g.fill(x+3,y+3,split-3,y+22,0xff18273e);
        fit(g,f,TripData.TITLE[route],x+5,y+9,side-10,IVORY,true);
        int base=bot-62;
        for(int i=0;i<51;i++){
            int u=x+6+(i*47+i*i*31)%(side-12),v=y+27+(i*37+i*i*13)%Math.max(1,base-y-32);
            int c=(ice&0xffffff)|(i%4==0?0x99000000:0x45000000);
            g.fill(u,v,u+1,v+1,c);
            if(i%11==0){g.fill(u-1,v,u+2,v+1,c);g.fill(u,v-2,u+1,v+3,c);}
        }
        int unit=Math.clamp(Math.min((side-10)/20,(base-y-27)/20),1,6),size=unit*20;
        int x0=center-size/2,y0=y+24+(base-y-24-size)/2;
        g.blit(TripData.FACE[route],x0,y0,size,size,0,0,20,20,20,20);
        g.fill(x+3,base,split-3,bot-3,0xff18273e);
        g.fill(x+6,base,split-6,base+1,0xffbb975c);
        fit(g,f,TripData.BOSS[route],x+5,base+7,side-10,IVORY,true);
        fit(g,f,"Выполнено  "+done+" / "+total,x+6,base+21,side-12,ice,true);
        QuestPage.corners(g,x,y,split,bot);
        int l=split+8;
        QuestPage.frame(g,l,y,right,y+20,BRASS,NIGHT);
        fit(g,f,TripData.ROUTE[route],l+8,y+6,right-l-16,IVORY,false);
        int start=y+22,hover=-1;
        for(int i=0;i<total;i++){
            int t=start+i*(height-22)/total,b=start+(i+1)*(height-22)/total-2;
            boolean hot=px>=l&&px<right&&py>=t&&py<b,won=(flags&(1<<i))!=0;
            if(hot)hover=i;
            int c=(t+b)/2;
            QuestPage.frame(g,l,t,right,b,hot?0xffa06526:won?0xff58776d:0xffc49d68,hot?0xffffedc2:won?0xffd5ddbf:PAPER);
            int r=Math.min(10,(b-t-2)/2);
            QuestPage.frame(g,l+13-r,c-r,l+13+r,c+r,won?0xffd19b54:0xffb6976e,won?TEAL:0xff443b3c);
            float scale=Math.min(1f,(r-1)/8f);
            var pose=g.pose();pose.pushPose();pose.translate(l+13-8*scale,c-8*scale,0);pose.scale(scale,scale,1);
            g.renderItem(TripData.ICON[route][i],0,0);pose.popPose();
            boolean description=b-t>=28;
            fit(g,f,TripData.LABEL[route][i],l+28,c-(description?10:4),right-l-49,won?0xff184842:INK,false);
            if(description)fit(g,f,won?"Выполнено":TripData.PLACE[route][i],l+28,c+2,right-l-48,won?0xff426253:0xff82634a,false);
            int u=right-13;
            if(won){
                for(int j=0;j<4;j++)g.fill(u-5+j,c-1+j,u-3+j,c+1+j,TEAL);
                for(int j=0;j<7;j++)g.fill(u-2+j,c+2-j,u+j,c+4-j,TEAL);
            }else{
                g.fill(u-4,c-1,u+4,c+5,0xff997853);g.fill(u-3,c-4,u+3,c,0xff997853);
                g.fill(u-2,c-3,u+2,c-1,PAPER);g.fill(u-1,c+1,u+1,c+3,PAPER);
            }
        }
        if(hover>=0){
            var text=new ArrayList<Component>();
            text.add(Component.literal("§6"+TripData.LABEL[route][hover]));
            text.add(Component.literal(TripData.GOAL[route][hover]));
            text.add(Component.literal((flags&(1<<hover))!=0?"§aВыполнено":"§7"+TripData.PLACE[route][hover]));
            tip(g,f,text,px,py);
        }else if(px>=x&&px<split&&py>=y&&py<base){
            tip(g,f,List.of(Component.literal("§6Журнал походов · /dungeons"),Component.literal("Таймеры, награды и повторные заходы")),px,py);
        }
    }
}
