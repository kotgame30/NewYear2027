package northatlas;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import northatlas.mixin.ForestProgress;

/** Personal achievement plate in the original Northern Atlas, also works when opened before discovery. */
final class ForestPage {
    private static final int PAPER=0xfff0dfb8, INK=0xff463025, TEAL=0xff214452, NIGHT=0xff202941;
    private static final int GOLD=0xffc48d46, IVORY=0xffffedc5, ICE=0xffb3f4fd, BRASS=0xff91603c;
    private static final ResourceLocation[] KEYS=new ResourceLocation[ForestRecord.IDS.length];
    private static final String[][] SEALS={
        {"...#...","..###..",".#####.","...#...",".#####.","#######","...#..."},
        {"###.###","#..#..#","#..#..#","#..#..#","#..#..#","###.###","...#..."},
        {"...#...","..#.#..","...#...","#.....#","#.....#",".#####.","..###.."},
        {"#.....#","#.#.#.#","###.###","..#.#..",".#####.","..###..","...#..."},
        {"...#...","..###..",".#.#.#.","#..#..#",".#.#.#.","..###..","...#..."},
        {"...#...","#.###.#","##.#.##","#..#..#","#..#..#","#..#..#","#######"},
        {".##.##.","###.###","#.#.#.#",".#.#.#.",".##.##.","..###..","...#..."}
    };
    static {
        for(int i=0;i<KEYS.length;i++)KEYS[i]=ResourceLocation.fromNamespaceAndPath("snowroot","forest/"+ForestRecord.IDS[i]);
    }
    private static int status(){
        var connection=Minecraft.getInstance().getConnection();
        if(connection==null)return 0;
        var list=connection.getAdvancements();
        var progress=((ForestProgress)(Object)list).forest$progress();
        int flags=0;
        for(int i=0;i<KEYS.length;i++){
            var item=list.get(KEYS[i]);
            if(item==null)continue;
            var p=progress.get(item);
            if(p!=null&&p.isDone())flags|=1<<i;
        }
        return flags;
    }
    static int count(){return Integer.bitCount(status());}
    private int bx,by,bw;
    boolean link(double x,double y){return x>=bx&&x<bx+bw&&y>=by&&y<by+16;}

    static void fit(GuiGraphics g,Font f,String text,int x,int y,int w,int color,boolean center){
        int width=f.width(text);
        if(w<=0||width==0)return;
        float scale=Math.min(1f,(float)w/width);
        var p=g.pose();
        p.pushPose();
        p.translate(x+(center?Math.round((w-width*scale)/2):0),y+Math.round(4-4*scale),0);
        p.scale(scale,scale,1);
        g.drawString(f,text,0,0,color,false);
        p.popPose();
    }
    // Minecraft places a tooltip beside the pointer. Fit it to the larger half
    // including the border, even when the pointer sits in the middle of the book.
    static void tip(GuiGraphics g,Font f,List<Component> text,int px,int py){
        int space=Math.max(80,Math.min(220,Math.max(px,g.guiWidth()-px)-28));
        var lines=new ArrayList<net.minecraft.util.FormattedCharSequence>();
        for(var part:text)lines.addAll(f.split(part,space));
        g.renderTooltip(f,lines,px,py);
    }
    private static void rune(GuiGraphics g,int i,int x,int y,int color){
        for(int a=0;a<7;a++)for(int b=0;b<7;b++)
            if(SEALS[i][a].charAt(b)=='#')g.fill(x+b,y+a,x+b+1,y+a+1,color);
    }

    // Hand-drawn pixel crest. The split in the mask is also the route mark on the tree.
    private static final int[] PALETTE={0,0xff0c172d,0xff162740,0xff213651,0xff345274,
        0xff547493,0xff8babbf,0xffb7cfda,0xffe6f4f4,0xffcca05b,0xff49c8de,0xffccffff};
    private static final String[] FACE={
        "...........44444554.............",
        ".........445566666444...........",
        ".......4455444444455544.........",
        "......454443333333344554........",
        ".....45433322222233333454.......",
        "....4543322111111122233454......",
        "...454332116777a88776122354.....",
        "...543321178888b888876122354....",
        "..4543211788888a888777612254....",
        "..5432117888888ba877777612354...",
        "..5432178888887ab877767611254...",
        ".45431188888876a8776117711254...",
        ".45431781178876b8761177711254...",
        ".5432178111177ab7111177611254...",
        ".5432178811117bab111777611254...",
        ".5432178887117ab7617777611254...",
        ".4532178888776ba7777776612254...",
        "..543116887777a77777766112354...",
        "..453216887777ba777766612354....",
        "..4532117877776b777666112354....",
        "...543211777777a77666112254.....",
        "...453217167777b76661762254.....",
        "..6453218816677a6661876123546...",
        ".66445318881166b61188761235466..",
        "..6454337888711a1788776233456...",
        "...4544337888877777776334544....",
        "..554455433777777766334555454...",
        ".44333445544333333344554433454..",
        "5443323334555544555554333233454.",
        "443222233334495a5944333222223544",
        "33222222233349aba943332222222354",
        "222211222233349a9433332221122233",
        "21112222333333595333333222211122",
        "112222333444332a2334443332222112"
    };
    private static void portrait(GuiGraphics g,int cx,int top,int size,boolean complete){
        var pose=g.pose();pose.pushPose();
        pose.translate(cx-size/2f,top,0);pose.scale(size/32f,size/32f,1);
        for(int y=0;y<FACE.length;y++){
            String line=FACE[y];
            for(int x=0;x<line.length();){
                char c=line.charAt(x);int end=x+1;
                while(end<line.length()&&line.charAt(end)==c)end++;
                if(c!='.'){
                    int index=Character.digit(c,16);
                    int col=PALETTE[index];
                    if(!complete&&index==10)col=0xff69abc4;
                    if(!complete&&index==11)col=0xff96cbe0;
                    g.fill(x,y,end,y+1,col);
                }
                x=end;
            }
        }
        pose.popPose();
    }
    void draw(GuiGraphics g,Font f,int x,int y,int width,int height,int px,int py){
        int flags=status(),done=Integer.bitCount(flags),total=KEYS.length;
        int split=x+Math.min(148,width*36/100);
        int right=x+width, bot=y+height, center=(x+split)/2, side=split-x;
        QuestPage.frame(g,x,y,split,bot,BRASS,NIGHT);
        g.fill(x+2,y+2,split-2,bot-2,0xff24354b);
        g.fill(x+3,y+3,split-3,y+22,0xff18273e);
        fit(g,f,"БЕЛЫЙ ЛЕС",x+5,y+9,side-10,IVORY,true);
        int base=bot-62;
        int size=Math.min(side-14,(base-y-33)*32/34);
        int portraitTop=y+26+(base-y-26-size*34/32)/2;
        for(int i=0;i<51;i++){
            int u=x+6+(i*47+i*i*31)%(side-12),v=y+27+(i*37+i*i*13)%Math.max(1,base-y-32);
            int c=i%4==0?0xff88a7b6:0xff4a667e;
            g.fill(u,v,u+1,v+1,c);
            if(i%11==0){
                g.fill(u-1,v,u+2,v+1,c);g.fill(u,v-2,u+1,v+3,c);
            }
        }
        portrait(g,center,portraitTop,Math.max(18,size),(flags&64)!=0);
        g.fill(x+3,base,split-3,bot-3,0xff18273e);
        g.fill(x+6,base,split-6,base+1,0xffbb975c);
        fit(g,f,"Морозная ведьма",x+5,base+7,side-10,IVORY,true);
        fit(g,f,"Выполнено  "+done+" / "+total,x+6,base+21,side-12,ICE,true);
        bx=x+9;by=bot-24;bw=side-18;
        QuestPage.frame(g,bx,by,bx+bw,by+16,GOLD,link(px,py)?0xff41677a:TEAL);
        fit(g,f,"К входу",bx+2,by+4,bw-4,IVORY,true);
        QuestPage.corners(g,x,y,split,bot);
        int l=split+8;
        QuestPage.frame(g,l,y,right,y+20,BRASS,NIGHT);
        fit(g,f,"Путь к Хозяйке леса",l+8,y+6,right-l-16,IVORY,false);
        int start=y+22,hover=-1;
        for(int i=0;i<total;i++){
            int t=start+i*(height-22)/total,b=start+(i+1)*(height-22)/total-2;
            boolean hot=px>=l&&px<right&&py>=t&&py<b,won=(flags&(1<<i))!=0;
            if(hot)hover=i;
            int c=(t+b)/2;
            QuestPage.frame(g,l,t,right,b,hot?0xffa06526:won?0xff58776d:0xffc49d68,
                    hot?0xffffedc2:won?0xffd5ddbf:PAPER);
            int r=Math.min(10,(b-t-3)/2);
            QuestPage.frame(g,l+13-r,c-r,l+13+r,c+r,won?0xffd19b54:0xffb6976e,won?TEAL:0xff766351);
            rune(g,i,l+9,c-4,won?ICE:0xffede0bf);
            boolean description=b-t>=28;
            fit(g,f,ForestRecord.LABEL[i],l+28,c-(description?10:4),right-l-49,won?0xff184842:INK,false);
            if(description){
                String sub=won?"Выполнено":(i==1||i==3)?"Боковой путь":i==6?"Хозяйка леса":"Испытание";
                fit(g,f,sub,l+28,c+2,right-l-48,won?0xff426253:0xff82634a,false);
            }
            int u=right-13;
            if(won){
                for(int j=0;j<4;j++)g.fill(u-5+j,c-1+j,u-3+j,c+1+j,TEAL);
                for(int j=0;j<7;j++)g.fill(u-2+j,c+2-j,u+j,c+4-j,TEAL);
            }else{
                g.fill(u-4,c-1,u+4,c+5,0xff997853);
                g.fill(u-3,c-4,u+3,c,0xff997853);
                g.fill(u-2,c-3,u+2,c-1,PAPER);
                g.fill(u-1,c+1,u+1,c+3,PAPER);
            }
        }
        if(hover>=0){
            List<Component> text=new ArrayList<>();
            text.add(Component.literal("§6"+ForestRecord.LABEL[hover]));
            text.add(Component.literal(ForestRecord.GOAL[hover]));
            if((flags&(1<<hover))!=0)text.add(Component.literal("§aВыполнено"));
            else if(hover==3||hover==4||hover==6)text.add(Component.literal("§7Участвуй в бою и будь рядом при победе."));
            tip(g,f,text,px,py);
        }else if(link(px,py)){
            int[] p=ForestRecord.ENTRY;
            tip(g,f,List.of(Component.literal("Показать на карте  §b"+p[0]+"  "+p[1]+"  "+p[2])),px,py);
        }
    }
}
