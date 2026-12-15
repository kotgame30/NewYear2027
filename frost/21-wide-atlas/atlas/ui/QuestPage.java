package northatlas;
import java.util.ArrayList;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class QuestPage {
    static final int NAVY=0xff252b40, PAPER=0xffeed9af, INK=0xff38261d, GOLD=0xffbd9251, BROWN=0xff735138,
        TEAL=0xff285260, GREEN=0xff3d6244, FADED=0xff78665b;
    private static final String[] HEAD={"Готовы к сдаче","В процессе","Выполненные"};
    private static final int[] ACCENT={GREEN,TEAL,FADED};
    private int x,y,w,h,offset,maxOffset,foldY=-1;
    private boolean expanded=true;

    void render(GuiGraphics g,Font f,int x,int y,int w,int h,int mouseX,int mouseY){
        this.x=x;this.y=y;this.w=w;this.h=h;
        int content=0,count=0;
        for(int s=2;s<=3;s++)for(int q=0;q<QuestDef.ALL.length;q++)if(QuestPackets.status(q)==s)count++;
        for(int q=0;q<QuestDef.ALL.length;q++)if(QuestPackets.status(q)==1)count++;
        int[] states={2,1,3};
        for(int i=0;i<3;i++){content+=23;for(int q=0;q<QuestDef.ALL.length;q++)if(QuestPackets.status(q)==states[i]&&(i!=2||expanded))content+=i==2?35:53;}
        maxOffset=Math.max(0,content-h);offset=Math.clamp(offset,0,maxOffset);
        foldY=-1;int by=y-offset, hovered=-1;
        g.enableScissor(x,y,x+w-7,y+h);
        try{
            for(int i=0;i<3;i++){
                if(i==2)foldY=by;
                g.fill(x+4,by+9,x+w-11,by+10,ACCENT[i]);
                String label=HEAD[i]+(i==2?(expanded?"  −":"  +"):"");
                frame(g,x+11,by+1,x+26+f.width(label),by+18,GOLD,ACCENT[i]);
                g.drawString(f,label,x+18,by+5,0xffffefce,false);
                by+=23;
                if(i==2&&!expanded)continue;
                for(int q=0;q<QuestDef.ALL.length;q++){
                    if(QuestPackets.status(q)!=states[i])continue;
                    int rh=i==2?30:48; int right=x+w-12;
                    if(by+rh>y&&by<y+h)card(g,f,q,states[i],x+4,by,right,rh);
                    if(hit(mouseX,mouseY,x+4,Math.max(by,y),right,Math.min(by+rh,y+h)))hovered=q;
                    by+=rh+5;
                }
            }
            if(count==0)g.drawString(f,"Заданий пока нет. Поговори с НПС.",x+15,by+1,FADED,false);
        }finally{g.disableScissor();}
        if(maxOffset>0){
            int rail=x+w-5, thumb=Math.max(13,h*h/(h+maxOffset));
            g.fill(rail,y,rail+2,y+h,0xffd0b181);
            int yy=y+(h-thumb)*offset/maxOffset;g.fill(rail-1,yy,rail+3,yy+thumb,BROWN);
        }
        if(hovered>=0)help(g,f,hovered,mouseX,mouseY);
    }
    private void help(GuiGraphics g,Font f,int q,int mx,int my){
        var d=QuestDef.ALL[q];int state=QuestPackets.status(q),tw=Math.min(w-8,238);
        if(tw<36)return;
        String progress=state==2?"Сдать: "+QuestDef.npcName(d.npc()):state==3?"Награда получена":d.goal();
        var body=f.split(Component.literal(progress),tw-20);
        var reward=f.split(Component.literal("Награда: "+d.reward()),tw-20);
        int height=20+11*(body.size()+reward.size());
        int tx=Math.clamp(mx+10,x+4,x+w-tw-4),ty=my+13;
        if(ty+height>y+h)ty=Math.max(y+1,my-height-6);
        g.pose().pushPose();g.pose().translate(0,0,350);
        frame(g,tx,ty,tx+tw,ty+height,GOLD,NAVY);
        g.drawString(f,d.name(),tx+10,ty+6,0xffffefce,false);
        int yy=ty+18;
        for(var line:body){g.drawString(f,line,tx+10,yy,0xffeee0c1,false);yy+=11;}
        for(var line:reward){g.drawString(f,line,tx+10,yy,0xffd8b576,false);yy+=11;}
        g.pose().popPose();
    }
    private void card(GuiGraphics g,Font f,int q,int status,int a,int b,int c,int rh){
        var d=QuestDef.ALL[q]; boolean done=status==3;
        frame(g,a,b,c,b+rh,done?0xffa38563:BROWN,done?0xffe6cfa8:PAPER);
        int icon=done?22:36, ix=a+6, iy=b+(rh-icon)/2;
        frame(g,ix-1,iy-1,ix+icon+1,iy+icon+1,BROWN,NAVY);
        QuestArt.quest(g,q,ix,iy,icon,icon);
        int left=ix+icon+9;
        g.fill(left-4,b+5,left-3,b+rh-5,GOLD);
        int rewardX=Math.max(left+75,c-Math.min(118,(c-a)/3));
        g.drawString(f,f.plainSubstrByWidth(d.name(),Math.max(1,rewardX-left-8)),left,b+(done?10:7),done?FADED:INK,false);
        if(!done){
            String goal=status==2?"Сдать: "+QuestDef.npcName(d.npc()):d.goal();
            g.drawString(f,f.plainSubstrByWidth(goal,Math.max(1,rewardX-left-8)),left,b+19,FADED,false);
            if(status==1){
                int max=Math.max(1,d.target()),p=Math.clamp(QuestPackets.progress(q),0,max),bw=Math.min(80,Math.max(12,rewardX-left-18));
                g.fill(left,b+33,left+bw,b+38,0xffbb9e77);
                if(p>0)g.fill(left,b+33,left+bw*p/max,b+38,TEAL);
                g.drawString(f,p+"/"+max,left+bw+4,b+31,FADED,false);
            }
        }
        g.fill(rewardX-4,b+5,rewardX-3,b+rh-5,GOLD);
        if(done){
            g.drawString(f,"✓",rewardX,b+10,GREEN,false);
            g.drawString(f,f.plainSubstrByWidth("Награда получена",Math.max(1,c-rewardX-16)),rewardX+12,b+10,FADED,false);
        }else{
            var item=switch(q){
                case QuestDef.DINNER->Items.GOLDEN_APPLE;
                case QuestDef.CROW_TRADE->Items.SPYGLASS;
                case QuestDef.PIER->Items.FISHING_ROD;
                default->null;
            };
            if(item==null)gem(g,rewardX+2,b+10);else g.renderItem(new ItemStack(item),rewardX,b+7);
            lines(g,f,d.reward(),rewardX+19,b+9,Math.max(1,c-rewardX-24),INK,3);
        }
    }
    boolean click(double px,double py,int button){
        if(button!=0||!hit(px,py,x,y,x+w,y+h)||foldY<y-17||py<foldY||py>=foldY+19)return false;
        expanded=!expanded;return true;
    }
    boolean scroll(double px,double py,double dy){
        if(dy==0||!hit(px,py,x,y,x+w,y+h))return false;
        offset=Math.clamp(offset+(dy>0?-27:27),0,maxOffset);return true;
    }
    static boolean hit(double px,double py,int a,int b,int c,int d){return px>=a&&px<c&&py>=b&&py<d;}
    static void frame(GuiGraphics g,int x,int y,int r,int b,int rim,int fill){
        if(r-x<8||b-y<8)return;
        g.fill(x+3,y,r-3,b,rim);g.fill(x,y+3,r,b-3,rim);g.fill(x+1,y+1,r-1,b-1,rim);
        g.fill(x+2,y+2,r-2,b-2,fill);g.fill(x+3,y+2,r-3,y+3,GOLD);
    }
    static void lines(GuiGraphics g,Font f,String text,int x,int y,int width,int c,int max){
        int i=0;for(var line:f.split(Component.literal(text),width)){if(i>=max)break;g.drawString(f,line,x,y+11*i++,c,false);}
    }
    static void gem(GuiGraphics g,int x,int y){
        g.fill(x+2,y,x+8,y+12,GOLD);g.fill(x,y+3,x+10,y+9,GOLD);g.fill(x+2,y+3,x+8,y+9,TEAL);g.fill(x+4,y+4,x+6,y+8,0xff79d0bd);
    }
    static void corners(GuiGraphics g,int x,int y,int r,int b){
        for(int p:new int[]{x,r-7})for(int q:new int[]{y,b-7}){
            g.fill(p,q,p+7,q+7,BROWN);
            g.fill(p+1,q+1,p+6,q+6,GOLD);
            g.fill(p+2,q+2,p+5,q+3,0xffedc27a);
            g.fill(p+3,q+3,p+5,q+5,0xff795034);
        }
    }
    static void fit(GuiGraphics g,Font f,String text,int x,int y,int w,int h,int color){
        if(w<6||h<5)return;
        var body=Component.literal(text);
        float scale=1f;
        var rows=f.split(body,w);
        while(rows.size()*11*scale>h&&scale>.72f){
            scale-=.07f;
            rows=f.split(body,(int)(w/scale));
        }
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(scale,scale,1);
        for(int i=0;i<rows.size()&&i*11*scale+8*scale<=h;i++)g.drawString(f,rows.get(i),0,11*i,color,false);
        g.pose().popPose();
    }
}
