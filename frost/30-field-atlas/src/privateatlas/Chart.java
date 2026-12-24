package privateatlas;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import static privateatlas.Folio.*;
import static privateatlas.Stationery.*;

/** The same transform is used for painting ink, picking cells, the ruler and pointer-centred zoom. */
final class Chart {
    static final double[] LAND={.0625,.125,.1875,.25,.375,.5,.625,.875,1,1.25,1.5,1.875,2.25,2.75,3.5,4.5,6};
    static final double[] CAVE={.5,.75,1,1.25,1.5,1.75,2,2.25,2.5,2.75,3,3.5,4,4.5,5,6,7,8,10,12,15,18,22,26,32};
    final boolean cave;
    int x,y,w,h,level;
    double cx,cz,scale;
    Chart(boolean cave){this.cave=cave;scale=cave?14:2.25;}
    void frame(int a,int b,int width,int height){x=a;y=b;w=width;h=height;}
    int sx(double value){return x+w/2+(int)Math.round((value-cx)*scale);}
    int sy(double value){return y+h/2+(int)Math.round((value-cz)*scale);}
    double worldX(double v){return cx+(v-x-w/2)/scale;}
    double worldZ(double v){return cz+(v-y-h/2)/scale;}
    int blockX(double v){return (int)Math.floor(worldX(v));}
    int blockZ(double v){return (int)Math.floor(worldZ(v));}
    boolean contains(double a,double b){return a>=x&&a<x+w&&b>=y&&b<y+h;}
    void center(double a,double b){cx=Math.clamp(a,-29999990,29999990);cz=Math.clamp(b,-29999990,29999990);}
    void zoom(int dir,double mx,double my){
        double a=worldX(mx),b=worldZ(my);
        var choices=cave?CAVE:LAND;
        if(dir>0){for(double d:choices)if(d>scale+.0001){scale=d;break;}}
        else for(int i=choices.length-1;i>=0;i--)if(choices[i]<scale-.0001){scale=choices[i];break;}
        center(cx+a-worldX(mx),cz+b-worldZ(my));
    }
    void fit(double ax,double az,double bx,double bz){
        center((ax+bx)/2,(az+bz)/2);
        // Include the needle and the ink at both ends of a vertical gallery.
        int margins=cave?Math.clamp(h/4,36,68):24;
        double n=Math.min((w-34)/Math.max(1,bx-ax),(h-margins)/Math.max(1,bz-az));
        var vals=cave?CAVE:LAND;scale=vals[0];
        for(double v:vals)if(v<=n)scale=v;
    }
    void fitSurvey(Survey map,int floor){
        level=floor;
        if(map==null)return;
        int a=Integer.MAX_VALUE,b=Integer.MAX_VALUE,c=Integer.MIN_VALUE,d=Integer.MIN_VALUE;
        for(var p:map.view().drawing.cells.keySet())if(p.getY()==floor){
            a=Math.min(a,p.getX());b=Math.min(b,p.getZ());c=Math.max(c,p.getX()+1);d=Math.max(d,p.getZ()+1);
        }
        if(a<c&&b<d){
            fit(a-.5,b-.5,c+.5,d+.5);
            // A single continuous drawing has no floor selector occupying the top edge.
            if(map.view().floors.size()==1){
                double room=Math.min((w-42.0)/(c-a+1),(h-32.0)/(d-b+1));
                for(double v:CAVE)if(v<=room)scale=v;
            }
        }
    }
    /** Leave the four paper corners readable beside the compass and the vertical tools.
     * On narrow pages a square sheet may fit below the tools at full scale. */
    void fitArea(Bounds b,double limit){
        double mx=16.0*b.x()+8.0*b.w(),mz=16.0*b.z()+8.0*b.h();
        for(int i=LAND.length-1;i>=0;i--){
            double v=LAND[i];if(v>limit)continue;
            int dx=(int)Math.ceil(8*b.w()*v),dz=(int)Math.ceil(8*b.h()*v);
            if(2*dx>w-18||2*dz>h-24)continue;
            int top=h/2-dz,left=w>=202&&top<56?44:9,right=top<71?32:9;
            int u=w/2,k=h/2;
            if(2*dx+left+right<=w)u=Math.clamp(u,dx+left,w-dx-right);
            else if(2*dz+71+10<=h)k=71+dz;
            else continue;
            center(mx+(w/2-u)/v,mz+(h/2-k)/v);scale=v;return;
        }
        center(mx,mz);scale=LAND[0];
    }
    void fitPaper(Page p){
        if(p.bounds!=null){fitArea(p.bounds,Double.POSITIVE_INFINITY);return;}
        if(p.routes.size()==1&&p.pins.isEmpty()){
            var r=p.routes.values().iterator().next();
            if(r.exact()&&!r.done()){GuideInk.fit(this,r.course(),0,r.course().last(),0,0,0);return;}
        }
        int a=Integer.MAX_VALUE,b=Integer.MAX_VALUE,c=Integer.MIN_VALUE,d=Integer.MIN_VALUE;
        for(var v:p.pins.values()){
            a=Math.min(a,v.x());b=Math.min(b,v.z());c=Math.max(c,v.x());d=Math.max(d,v.z());
        }
        for(var r:p.routes.values())for(var v:r.points()){
            a=Math.min(a,v.x());b=Math.min(b,v.z());c=Math.max(c,v.x());d=Math.max(d,v.z());
        }
        if(a<=c&&b<=d)fit(a-36,b-36,c+36,d+36);
    }
    final TerrainMesh terrain=new TerrainMesh();
    /** The outer corners and the inner rule frame the issued area, including blanks. */
    void impression(GuiGraphics g,Bounds b){
        int l=sx(b.x()*16),r=sx((b.x()+b.w())*16),t=sy(b.z()*16),bottom=sy((b.z()+b.h())*16);
        if(l>=x+w||t>=y+h||r<x||bottom<y)return;
        outline(g,l-1,t-1,r-l+2,bottom-t+2,0xad6e674f);
        outline(g,l-3,t-3,r-l+6,bottom-t+6,0x68756346);
        int n=Math.min(12,Math.min(r-l,bottom-t)/3);
        for(int dx:new int[]{-1,1})for(int dz:new int[]{-1,1}){
            int a=dx>0?l-4:r+3,v=dz>0?t-4:bottom+3;
            g.fill(a,v,a+dx*n,v+1,TEAL);g.fill(a,v,a+1,v+dz*n,TEAL);
            g.fill(a-1,v-1,a+2,v+2,TEAL);g.fill(a,v,a+1,v+1,GOLD);
        }
    }
    void box(GuiGraphics g,Bounds b,boolean limit){
        int a=sx(b.x()*16),c=sx((b.x()+b.w())*16),u=sy(b.z()*16),v=sy((b.z()+b.h())*16);
        g.fill(a,u,c,v,limit?0x419F3927:0x28245c56);
        int col=limit?RED:TEAL;
        outline(g,a,u,c-a,v-u,col);outline(g,a-1,u-1,c-a+2,v-u+2,WHITE);
        for(int i:new int[]{a,c})for(int j:new int[]{u,v}){g.fill(i-3,j-3,i+4,j+4,col);g.fill(i-1,j-1,i+2,j+2,WHITE);}
    }
    void legs(GuiGraphics g,List<Stop> path,boolean current){
        if(path.isEmpty())return;
        Stop old=null;
        for(var v:path){
            if(old!=null)dash(g,sx(old.x()+.5),sy(old.z()+.5),sx(v.x()+.5),sy(v.z()+.5),current?0xff963a25:BLUE);
            old=v;
        }
    }
    void waypoints(GuiGraphics g,List<Callouts.Dot> path,boolean current,boolean numbered){
        var f=Minecraft.getInstance().font;
        int n=0;
        for(var v:path){
            int a=v.x,b=v.y;n++;
            if(!contains(a,b))continue;
            circle(g,a,b,numbered?8:4,WHITE);circle(g,a,b,numbered?7:3,current?RED:BLUE);
            if(numbered)Stationery.center(g,f,""+n,a+1,b-3,WHITE);
        }
    }
    // Clip first. Distance between two deliberately distant notes must never drive an unbounded draw loop.
    void dash(GuiGraphics g,int ax,int az,int bx,int bz,int col){
        double dx=(double)bx-ax,dz=(double)bz-az;double length=Math.hypot(dx,dz);
        if(length<.1)return;
        double lo=0,hi=1;
        if(dx!=0){
            double s=(x-ax)/dx,t=(x+w-ax)/dx;lo=Math.max(lo,Math.min(s,t));hi=Math.min(hi,Math.max(s,t));
        }
        if(dz!=0){
            double s=(y-az)/dz,t=(y+h-az)/dz;lo=Math.max(lo,Math.min(s,t));hi=Math.min(hi,Math.max(s,t));
        }
        for(double i=lo*length;i<hi*length;i+=8){
            double start=i/length,end=Math.min(hi,(i+5)/length);
            line(g,ax+dx*start,az+dz*start,ax+dx*end,az+dz*end,3.6f,WHITE);
            line(g,ax+dx*start,az+dz*start,ax+dx*end,az+dz*end,1.7f,col);
        }
    }
    void ruler(GuiGraphics g,int left,int top,int ink){
        int n=1;
        for(int a:new int[]{1,2,4,8,16,32,64,128,256,512,1024,2048})if(a*scale<=66)n=a;
        int len=(int)Math.round(n*scale);
        for(int i=0;i<4;i++){
            int u=left+len*i/4,v=left+len*(i+1)/4;
            if(i%2==0)g.fill(u,top+3,v,top+6,ink);
            else g.fill(u,top+5,v,top+6,ink);
        }
        for(int u:new int[]{left,left+len})g.fill(u,top+1,u+1,top+7,ink);
        text(g,Minecraft.getInstance().font,n+" бл.",left+len+5,top,ink);
    }
    static void compass(GuiGraphics g,int x,int y){
        BookArt.compass(g,x,y);
        cut(g,x-6,y-27,13,11,0xff532e20);
        cut(g,x-5,y-26,11,10,0xffefd6a2);
        Stationery.center(g,Minecraft.getInstance().font,"С",x,y-25,RED);
    }
    int readableX(int a,int b){
        if(!contains(a,b))return a;
        if(a>x+w-36&&b<y+109)return x+w-40;
        if(a<x+50&&b<y+59&&w>=202)return x+53;
        return Math.clamp(a,x+12,x+w-13);
    }
    int readableY(int a,int b){
        if(!contains(a,b))return b;
        int pad=cave&&(w<180||Math.abs(a-x-w/2)<72)?37:12;
        return Math.clamp(b,y+pad,y+h-13);
    }
    void self(GuiGraphics g){
        var p=Minecraft.getInstance().player;int u=sx(p.getX()),v=sy(p.getZ());
        if(!contains(u,v))return;
        int a=readableX(u,v),b=readableY(u,v);
        if(u!=a||v!=b){
            line(g,u,v,a,b,3f,DARK);line(g,u,v,a,b,1.3f,0xff51dccc);
            circle(g,u,v,2,WHITE);circle(g,u,v,1,TEAL);
        }
        circle(g,a,b,11,0x55ffefb6);circle(g,a,b,9,0xc0fff8d5);
        arrow(g,a,b,Math.toRadians(p.getYRot()+180),1.25f,WHITE,WHITE);
        arrow(g,a,b,Math.toRadians(p.getYRot()+180),1.02f,DARK,0xff51dccc);
    }
    void course(GuiGraphics g,Stop point){
        var p=Minecraft.getInstance().player;
        int a=sx(p.getX()),b=sy(p.getZ());
        if(contains(a,b))dash(g,a,b,sx(point.x()+.5),sy(point.z()+.5),RED);
    }

    /** Keep the ink inside the window even when a bearing points under a map tool. */
    private int[] edge(int a,int b,int px,int py,int margin){
        int l=x+margin,r=x+w-margin,t=y+margin,d=y+h-margin;
        if(b<y+109&&a>=x+w-34)r-=22;
        if(b<y+56&&a<=x+46&&w>=202)l+=31;
        int ox=Math.clamp(px,l+1,r-1),oy=Math.clamp(py,t+1,d-1);
        double dx=(double)a-ox,dy=(double)b-oy;
        double f=Math.min(dx==0?1:((dx>0?r:l)-ox)/dx,dy==0?1:((dy>0?d:t)-oy)/dy);
        int u=ox+(int)Math.round(dx*f),v=oy+(int)Math.round(dy*f);
        if(v<y+109)u=Math.min(u,x+w-margin-22);
        if(v<y+56&&w>=202)u=Math.max(u,x+margin+31);
        return new int[]{u,v};
    }
    void goal(GuiGraphics g,Stop point,boolean seal,boolean symbol){
        int a=sx(point.x()+.5),b=sy(point.z()+.5);
        var p=Minecraft.getInstance().player;
        int px=sx(p.getX()),py=sy(p.getZ());
        boolean here=contains(px,py);
        if(a<x+14||a>x+w-14||b<y+14||b>y+h-14||b<y+109&&a>x+w-32){
            int ox=here?px:x+w/2,oy=here?py:y+h/2;
            var at=edge(a,b,ox,oy,14);
            var angle=Math.atan2(a-ox,oy-b);
            arrow(g,at[0],at[1],angle,1.2f,WHITE,WHITE);arrow(g,at[0],at[1],angle,1,RED,GOLD);return;
        }
        if(seal)return;
        // A hollow sight keeps the chosen pin or step number legible within the destination.
        for(int i=0;i<4;i++){
            int u=i==0?1:i==2?-1:0,v=i==1?1:i==3?-1:0;
            for(int j:new int[]{-1,1}){
                line(g,a+u*14,b+v*14,a+u*8+j*v*6,b+v*8+j*u*6,4f,WHITE);
                line(g,a+u*14,b+v*14,a+u*8+j*v*6,b+v*8+j*u*6,2.1f,RED);
            }
            circle(g,a+u*14,b+v*14,1,GOLD);
        }
        if(!symbol){circle(g,a,b,6,RED);circle(g,a,b,4,GOLD);circle(g,a,b,2,RED);}
    }
    void offscreen(GuiGraphics g,Stop goal){
        var p=Minecraft.getInstance().player;
        int a=sx(p.getX()),b=sy(p.getZ());
        if(contains(a,b))return;
        int ox=x+w/2,oy=y+h/2;
        var at=edge(a,b,ox,oy,12);
        if(cave){
            // Leave room for the floor switcher and the bottom actions.
            if(at[1]<y+34&&Math.abs(at[0]-ox)<68)at[1]=y+36;
            if(at[1]>y+h-34&&h>130)at[1]=y+h-35;
        }
        if(goal!=null){
            int gx=sx(goal.x()+.5),gy=sy(goal.z()+.5);
            int[] pt=contains(gx,gy)?new int[]{gx,gy}:edge(gx,gy,ox,oy,14);
            if(Math.hypot(pt[0]-at[0],pt[1]-at[1])<22){
                if(at[1]==y+12||at[1]==y+h-12)at[0]+=at[0]>ox?-24:24;
                else at[1]+=at[1]>oy?-24:24;
            }
        }
        double dir=Math.atan2(a-ox,oy-b);
        circle(g,at[0],at[1],9,0xc0fff8d5);
        arrow(g,at[0],at[1],dir,1f,WHITE,WHITE);
        arrow(g,at[0],at[1],dir,.79f,DARK,0xff51dccc);
    }
}
