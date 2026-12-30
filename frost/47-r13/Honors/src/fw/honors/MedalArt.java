package fw.honors;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphics;

/** Original pixel art for the northern sky and compass, generated once per layout. */
final class MedalArt {
    private static final int GOLD=0xffEDC97E, SHADE=0xff77502F, DEEP=0xff151F34;
    private static final int[] NIGHT={0xff121D37,0xff152643,0xff193352,0xff23435D,0xff2D546A,0xff427083,0xff628D9A,0xff95B4BB};
    private static final int[] SKY={0xff20485F,0xff216275,0xff258084,0xff3CAC97,0xff60CAAC};
    private static final int[] PEAKS={0,6,9,15,12,17,28,21,24,16,19,10,7,9,2,0};
    private static final int[] RANGE={13,18,24,19,16,23,13,16,7,12,16,24,17,23,32,28,20,17};
    private record Run(int x,int y,int length,int color){}
    private final List<Run> runs=new ArrayList<>();
    private int width,height;
    private int[] sky;

    static void frame(GuiGraphics g,int x,int y,int w,int h,int fill,int edge,int shadow){
        int r=x+w,b=y+h;
        g.fill(x+1,y,r-1,b,shadow);
        g.fill(x,y+1,r,b-1,shadow);
        g.fill(x+1,y+1,r-1,b-1,edge);
        g.fill(x+2,y+2,r-2,b-2,fill);
    }
    static void diamond(GuiGraphics g,int x,int y,int s,int color){
        for(int i=-s;i<=s;i++)g.fill(x-s+Math.abs(i),y+i,x+s-Math.abs(i)+1,y+i+1,color);
    }
    static void check(GuiGraphics g,int cx,int cy,int color){
        for(int i=0;i<3;i++)g.fill(cx-4+i,cy+i,cx-2+i,cy+i+2,color);
        for(int i=0;i<6;i++)g.fill(cx-2+i,cy+2-i,cx+i,cy+4-i,color);
    }
    static void lock(GuiGraphics g,int x,int y,int ink,int light){
        g.fill(x-2,y-4,x+3,y-3,ink);
        g.fill(x-3,y-3,x-1,y,ink);
        g.fill(x+2,y-3,x+4,y,ink);
        g.fill(x-4,y-1,x+5,y+5,ink);
        g.fill(x,y,x+1,y+3,light);
    }
    static void bar(GuiGraphics g,int x,int y,int w,int value,int max,int track,int ink){
        g.fill(x,y,x+w,y+2,track);
        if(value>0)g.fill(x,y,x+Math.max(1,w*value/max),y+2,ink);
    }
    private void dot(int x,int y,int c) {
        if(x>=0&&x<width&&y>=0&&y<height)sky[y*width+x]=c;
    }
    private void fir(int x,int foot,int h,int c,boolean snow){
        for(int j=0;j<h;j++){
            int y=foot-h+j;
            int a=j*7/10-(j%Math.max(3,h/5))*2/3;
            int k=Math.max(0,Math.min(j,a)/3);
            for(int i=-k;i<=k;i++)dot(x+i,y,snow&&i==-k&&j%3!=1?0xff6095A4:c);
        }
        dot(x,foot,c);
    }
    private int ridge(int[] table,int x){
        double at=(double)x*(table.length-1)/width;
        int n=(int)at;
        return (int)Math.round((table[n]+(table[n+1]-table[n])*(at-n))*height/65.0);
    }
    private void rose(int cx,int cy,int radius,int rank){
        int r=radius;
        for(int y=-r-1;y<=r+1;y++)for(int x=-r-1;x<=r+1;x++){
            int ax=Math.abs(x),ay=Math.abs(y);
            double distance=Math.max(ax,ay)+0.42*Math.min(ax,ay);
            if(distance>r+0.9)continue;
            int c=distance>r-0.1?DEEP:distance>r-1.6?(y>x?0xffB0793C:GOLD):distance>r-2.7?SHADE:0xff152C45;
            if(distance<=r-3.2&&distance>r-4.3&&(x%3==0||y%3==0))c=0xff508695;
            if(ax+ay<=r-2 && Math.abs(ax-ay)<=1)c=0xff84C9CB;
            if(Math.max(ax,ay)+Math.min(ax,ay)*3.2<=r-1)
                c=(x>=0)==(y>=0)?0xffF8CA68:0xffFFF2BE;
            if(ay+ax<=3)c=0xff854D24;
            if(ay+ax<=2)c=rank>=6?0xffFFEEAC:0xff43D5CA;
            if(ay+ax==0)c=0xffF9FFE2;
            dot(cx+x,cy+y,c);
        }
        for(int i=-1;i<=1;i++) {
            dot(cx,cy-r+i,0xffFFF1B6);
            dot(cx,cy+r+i,GOLD);
            dot(cx-r+i,cy,GOLD);
            dot(cx+r+i,cy,GOLD);
        }
    }
    private int lastRank=-1;
    private void build(int w,int h,int rank){
        width=w;height=h;lastRank=rank;runs.clear();sky=new int[w*h];
        var random=new Random(478291L);
        for(int x=0;x<w;x++){
            int a=(int)(h*(.27+.11*Math.sin(6.9*x/w)+.05*Math.cos(14.2*x/w)));
            int rise=h/9+random.nextInt(1+Math.max(1,h/10));
            for(int y=0;y<h;y++){
                int c=NIGHT[Math.min(7,y*10/h)];
                if(y>=a-rise&&y<=a)c=SKY[Math.min(SKY.length-1,(y-a+rise)*5/(rise+1))];
                if(y==a&&x%3!=0)c=0xff84E7C3;
                if(y==a+1)c=0xff286773;
                if(y<h/2&&random.nextInt(91)==0)c=0xffD1F5EC;
                dot(x,y,c);
            }
            int top=h-ridge(RANGE,x);
            int next=h-ridge(RANGE,x+1==w?x:x+1);
            boolean west=top>=next;
            for(int y=top;y<h;y++){
                int c=west?0xff3F6583:0xff264367;
                if(y-top<(1+((x*7+(x/4)*3)%4)+Math.max(0,(h*2/3-top)/2))) c=west?0xffE2F2EA:0xff91BECE;
                dot(x,y,c);
            }
            int near=h-ridge(PEAKS,x)*3/4;
            for(int y=near;y<h;y++)dot(x,y,y==near?0xff7AA8BA:0xff233957);
        }
        for(int i=0;i<3;i++){
            int cx=(i==0?w/5:i==1?w*4/5:w/3),cy=i==0?h/7:i==1?h/5:h/3;
            for(int d=-1;d<=1;d++){dot(cx,cy+d,0xffF9EAB9);dot(cx+d,cy,0xffF9EAB9);}
        }
        for(int x=1;x<w;x+=3)fir(x,h-2,3+random.nextInt(Math.max(2,h/6)),0xff1C4953,false);
        for(int x=0;x<w;x+=6){
            double t=Math.abs((x-w/2.0)/(w/2.0));
            int size=(int)(h*(.07+.35*t*t))+random.nextInt(4);
            fir(x,h-1,size,0xff0C2637,true);
        }
        for(int i=0;i<2;i++)fir(i==0?6:w-7,h-1,Math.min(h-2,h*3/5),0xff0B1E2D,false);
        rose(w/2,h/2,Math.min(21,Math.max(9,(h-7)*2/5)),rank);
        for(int y=0;y<h;y++){
            for(int x=0;x<w;){
                int left=x,c=sky[y*w+x++];
                while(x<w&&sky[y*w+x]==c)x++;
                runs.add(new Run(left,y,x-left,c));
            }
        }
        sky=null;
    }
    @SuppressWarnings("deprecation") void scene(GuiGraphics g,int x,int y,int w,int h,int rank){
        if(w!=width||h!=height||lastRank!=rank)build(w,h,rank);
        g.drawManaged(()->{
            for(var run:runs)g.fill(x+run.x,y+run.y,x+run.x+run.length,y+run.y+1,run.color);
        });
    }
}
