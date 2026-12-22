package privateatlas;

import java.util.*;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import static privateatlas.Stationery.*;
import static privateatlas.Survey.*;

/** White chalk for measured walls, dotted edges for the limit of sight. */
final class Blueprint {
    static final int WALL=0xffffeabe, PATH=0xfff9cd72, WATER_INK=0xff409ab1, ROCK=0xff132e3b;
    private static final int[] DX={0,1,0,-1},DZ={-1,0,1,0};
    // Draw the floor as one textured mesh. UVs are attached to the measured block, not
    // the screen, and a sample never reaches across the boundary of known ground.
    private static void wash(GuiGraphics g,Chart c,Survey plan,int left,int top,int right,int bottom){
        var art=BookArt.planTexture();
        g.flush();
        var pose=g.pose().last().pose();
        var q=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
        for(var e:plan.cells.entrySet()){
            var p=e.getKey();
            int x=p.getX(),z=p.getZ();
            if(p.getY()!=c.level||x<left||x>right||z<top||z>bottom)continue;
            int a=c.sx(x),b=c.sy(z),r=c.sx(x+1),d=c.sy(z+1),ink=e.getValue();
            if(c.scale<13&&(ink&240)!=0)continue;
            int tile=BookArt.stoneIndex(x,z,ink);
            float u=(224+(tile%8)*16)/512f,v=(128+tile/8*16)/512f;
            float u1=u+1/32f,v1=v+1/32f;
            // A soft edge on the inside of a measured wall. Open rims stay unshaded.
            int nw=(ink&9)!=0?211:255,sw=(ink&12)!=0?229:255;
            int ne=(ink&3)!=0?222:255,se=(ink&6)!=0?241:255;
            q.addVertex(pose,a,b,0).setUv(u,v).setColor(nw,nw,nw,255);
            q.addVertex(pose,a,d,0).setUv(u,v1).setColor(sw,sw,sw,255);
            q.addVertex(pose,r,d,0).setUv(u1,v1).setColor(se,se,se,255);
            q.addVertex(pose,r,b,0).setUv(u1,v).setColor(ne,ne,ne,255);
        }
        var mesh=q.build();if(mesh==null)return;
        RenderSystem.setShaderTexture(0,art);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        BufferUploader.drawWithShader(mesh);
    }
    static void draw(GuiGraphics g,Chart c,Survey plan,FolioClient client,boolean live,BlockPos highlight){
        double inc=c.scale>=7?4:c.scale>=3?8:16;
        int left=c.blockX(c.x)-1,top=c.blockZ(c.y)-1,right=c.blockX(c.x+c.w)+1,bottom=c.blockZ(c.y+c.h)+1;
        for(double x=Math.floor(left/inc)*inc;x<right;x+=inc){
            int a=c.sx(x);g.fill(a,c.y,a+1,c.y+c.h,0x126badb4);
        }
        for(double z=Math.floor(top/inc)*inc;z<bottom;z+=inc){
            int a=c.sy(z);g.fill(c.x,a,c.x+c.w,a+1,0x126badb4);
        }
        if(plan==null)return;
        int n=Math.max(1,(int)c.scale),r=n/2;
        if(live)adjacent(g,c,plan,client.steps);
        if(n>=5)wash(g,c,plan,left,top,right,bottom);
        if(n<13)for(var e:plan.cells.entrySet()){
            var p=e.getKey();
            if(p.getY()!=c.level||p.getX()<left||p.getX()>right||p.getZ()<top||p.getZ()>bottom)continue;
            int a=c.sx(p.getX()),b=c.sy(p.getZ()),ink=e.getValue();
            if(n>=5&&(ink&240)==0)continue;
            int col=(ink&WATER)!=0?0xff278dae:(ink&LAVA)!=0?0xffcb603f:(ink&DROP)!=0?(n<8?0xffa45b40:ROCK):
                (ink&STEP)!=0?0xff557d79:0xff4c7879;
            // Project shared cell edges instead of flooring the zoom. At small scales an
            // occupied cell always receives at least one pixel and no false corridor appears.
            g.fill(a,b,Math.max(a+1,c.sx(p.getX()+1)),Math.max(b+1,c.sy(p.getZ()+1)),col);
            if(n>=8&&(ink&(WATER|LAVA|DROP|STEP))!=0){
                if((ink&DROP)!=0){
                    line(g,a+2,b+n-2,a+n-2,b+2,1.3f,0xffe98b67);
                    line(g,a+2,b+2,a+n-2,b+n-2,1.3f,0xffe98b67);
                }else if((ink&STEP)!=0){
                    if(n>=11)for(int i=1;i<=3;i++)g.fill(a+r-i-1,b+n*i/4,a+r+i+2,b+n*i/4+1,0xff91b2a7);
                }else{
                    int color=(ink&LAVA)!=0?GOLD:0xff8ce6eb;
                    for(int y=b+3;y<b+n-1;y+=5){g.fill(a+1,y,a+r,y+1,color);g.fill(a+r,y-1,a+n-1,y,color);}
                }
            }
        }
        if(c.scale>=1.5)for(var e:plan.cells.entrySet()){
            var p=e.getKey();
            if(p.getY()!=c.level||p.getX()<left||p.getX()>right||p.getZ()<top||p.getZ()>bottom)continue;
            int a=c.sx(p.getX()),b=c.sy(p.getZ());
            int width=c.sx(p.getX()+1)-a,height=c.sy(p.getZ()+1)-b;
            for(int i=0;i<4;i++){
                boolean wall=(e.getValue()&1<<i)!=0;
                var neighbor=plan.cells.get(p.offset(DX[i],0,DZ[i]));
                if(!wall&&neighbor!=null)continue;
                int u=a+(i==1?width:0),v=b+(i==2?height:0);
                boolean horizontal=i==0||i==2;
                int len=horizontal?width:height;
                if(wall){
                    if(n>=9&&neighbor==null){
                        for(int j=2;j<n;j+=4){
                            int xx=u+(horizontal?j:0),yy=v+(horizontal?0:j);
                            line(g,xx,yy,xx+DX[i]*4+DZ[i]*3,yy+DZ[i]*4+DX[i]*3,1,0xff8ba292);
                        }
                    }
                    if(n<8)g.fill(u,v,u+(horizontal?len+1:1),v+(horizontal?1:len+1),n<3?0xffb1bdae:WALL);
                    else g.fill(u-1,v-1,u+(horizontal?n:0)+1,v+(horizontal?0:n)+1,WALL);
                }else{
                    for(int j=0;j<len;j+=4)g.fill(u+(horizontal?j:0),v+(horizontal?0:j),
                        u+(horizontal?Math.min(j+2,len):1),v+(horizontal?1:Math.min(j+2,len)),0xff94bab4);
                }
            }
        }
        if(live){
            // Isolated chalk strokes on old ground must never bridge a break in the route.
            for(int i=0;i<client.faded.size();i++){
                var p=client.faded.get(i);if(floor(p.getY())!=c.level)continue;
                int u=c.sx(p.getX()+.5),v=c.sy(p.getZ()+.5);if(!c.contains(u,v))continue;
                if(i==client.faded.size()-1){circle(g,u,v,5,DARK);icon(g,15,u-4,v-4,0xffd0bbb2);}
                else if(n>=4||i%2==0){
                    g.fill(u-1,v-1,u+2,v+2,0xbe293f49);
                    g.fill(u-1,v-1,u+1,v+1,0xffb6beb7);
                }
            }
            BlockPos old=null;
            for(var pt:client.steps){
                if(floor(pt.getY())!=c.level){old=null;continue;}
                int px=c.sx(pt.getX()+.5),py=c.sy(pt.getZ()+.5);
                if(c.contains(px,py)){
                    if(old!=null){
                        int ax=c.sx(old.getX()+.5),ay=c.sy(old.getZ()+.5);
                        if(px!=ax||py!=ay){
                            if(n>=2)line(g,ax,ay,px,py,n<5?2.45f:4,0xff243d45);
                            line(g,ax,ay,px,py,n<5?1.27f:2,PATH);
                        }
                    }
                    if(old==null){circle(g,px,py,4,DARK);circle(g,px,py,3,PATH);circle(g,px,py,1,DARK);}
                    else if(n>=5)circle(g,px,py,1,PATH);
                }
                old=pt;
            }
        }
        for(var p:plan.notes.keySet())if(p.getY()==c.level){
            int u=c.sx(p.getX()+.5),v=c.sy(p.getZ()+.5);
            circle(g,u,v,6,RED);icon(g,9,u-4,v-4,WHITE);
        }
        if(highlight!=null&&highlight.getY()==c.level)outline(g,c.sx(highlight.getX())-1,c.sy(highlight.getZ())-1,n+2,n+2,GOLD);
    }
    /** Only a contiguous trail touching a real link may cast faint dots on the adjacent page.
     * Draw before the floor wash so overlapping passages never merge into this floor. */
    private static void adjacent(GuiGraphics g,Chart c,Survey plan,List<BlockPos> steps){
        if(plan.links.isEmpty())return;
        for(int i=0;i<steps.size();){
            int start=i,band=floor(steps.get(i++).getY());
            while(i<steps.size()&&floor(steps.get(i).getY())==band)i++;
            if(Math.abs(band-c.level)!=1)continue;
            boolean entered=start>0&&connected(plan,c.level,steps.get(start-1),steps.get(start));
            boolean exited=i<steps.size()&&connected(plan,c.level,steps.get(i),steps.get(i-1));
            if(!entered&&!exited)continue;
            int color=band>c.level?0xffaac5c4:0xff80a4ad;
            for(int j=start;j<i;j++){
                var p=steps.get(j);
                int x=c.sx(p.getX()+.5),y=c.sy(p.getZ()+.5);
                if(!c.contains(x,y))continue;
                if(c.scale<3&&j%2!=0)continue;
                circle(g,x,y,c.scale>=8?2:1,color);
                if(c.scale>=12&&j>start){
                    var q=steps.get(j-1);
                    circle(g,(x+c.sx(q.getX()+.5))/2,(y+c.sy(q.getZ()+.5))/2,1,color);
                }
            }
        }
    }
    private static boolean connected(Survey plan,int current,BlockPos a,BlockPos b){
        var from=band(a);var to=band(b);
        return from.getY()==current&&plan.links.contains(from.getY()<to.getY()?new Link(from,to):new Link(to,from));
    }
    static void legend(GuiGraphics g,int x,int y){
        var font=net.minecraft.client.Minecraft.getInstance().font;
        BookArt.plate(g,x,y,193,17,0xf21e3944);
        for(int i=0;i<2;i++){
            int u=x+6,v=y+6+i*4;
            g.fill(u,v,u+5,v+1,0xff85deeb);g.fill(u+5,v-1,u+10,v,0xff85deeb);
        }
        text(g,font,"Вода",x+19,y+5,WHITE);
        icon(g,15,x+50,y+4,0xffff996f);text(g,font,"Обрыв",x+62,y+5,WHITE);
        icon(g,16,x+99,y+4,0xff95dfaf);text(g,font,"Ярус",x+111,y+5,WHITE);
        g.fill(x+143,y+8,x+154,y+10,PATH);text(g,font,"След",x+158,y+5,WHITE);
    }
    static void bearing(GuiGraphics g,Chart c,FolioClient client){
        var p=net.minecraft.client.Minecraft.getInstance().player;
        var next=client.next();
        if(next==null)return;
        int x=c.sx(p.getX()),y=c.sy(p.getZ());
        if(!c.contains(x,y))return;
        int color=client.clear?PATH:0xffff8266;
        if(floor(next.getY())!=c.level){
            circle(g,x,y-21,8,DARK);
            icon(g,next.getY()>p.getY()?16:17,x-4,y-25,color);
            return;
        }
        double angle=Math.atan2(next.getX()+.5-p.getX(),-(next.getZ()+.5-p.getZ()));
        int a=x+(int)(Math.sin(angle)*20),b=y-(int)(Math.cos(angle)*20);
        arrow(g,a,b,angle,.95f,DARK,DARK);arrow(g,a,b,angle,.75f,color,color);
    }
    private Blueprint(){}
}
