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
    private static void wash(GuiGraphics g,Chart c,PlanView view,int left,int top,int right,int bottom){
        var plan=view.drawing;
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
            int light=view.shade(p);
            int nw=(ink&9)!=0?light*83/100:light,sw=(ink&12)!=0?light*90/100:light;
            int ne=(ink&3)!=0?light*87/100:light,se=(ink&6)!=0?light*95/100:light;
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
    static void draw(GuiGraphics g,Chart c,Survey source,FolioClient client,boolean live,BlockPos highlight){
        double inc=c.scale>=7?4:c.scale>=3?8:16;
        int left=c.blockX(c.x)-1,top=c.blockZ(c.y)-1,right=c.blockX(c.x+c.w)+1,bottom=c.blockZ(c.y+c.h)+1;
        for(double x=Math.floor(left/inc)*inc;x<right;x+=inc){
            int a=c.sx(x);g.fill(a,c.y,a+1,c.y+c.h,0x126badb4);
        }
        for(double z=Math.floor(top/inc)*inc;z<bottom;z+=inc){
            int a=c.sy(z);g.fill(c.x,a,c.x+c.w,a+1,0x126badb4);
        }
        if(source==null)return;
        var view=source.view();
        var plan=view.drawing;
        if(highlight!=null)highlight=view.project(highlight);
        int n=Math.max(1,(int)c.scale),r=n/2;
        if(view.floors.size()>1){
            shadows(g,c,view);
            if(live)adjacent(g,c,view,client.steps);
        }
        if(n>=5)wash(g,c,view,left,top,right,bottom);
        if(n<13)for(var e:plan.cells.entrySet()){
            var p=e.getKey();
            if(p.getY()!=c.level||p.getX()<left||p.getX()>right||p.getZ()<top||p.getZ()>bottom)continue;
            int a=c.sx(p.getX()),b=c.sy(p.getZ()),ink=e.getValue();
            if(n>=5&&(ink&240)==0)continue;
            int col=(ink&WATER)!=0?0xff278dae:(ink&LAVA)!=0?0xffcb603f:(ink&DROP)!=0?(n<8?0xffa45b40:ROCK):
                (ink&STEP)!=0?0xff71938a:0xff4c7879;
            if(n<5&&(ink&(WATER|DROP|LAVA))==0){
                int shade=view.shade(p);
                col=0xff000000|(76*shade/255<<16)|(132*shade/255<<8)|(129*shade/255);
            }
            // Project shared cell edges instead of flooring the zoom. At small scales an
            // occupied cell always receives at least one pixel and no false corridor appears.
            g.fill(a,b,Math.max(a+1,c.sx(p.getX()+1)),Math.max(b+1,c.sy(p.getZ()+1)),col);
            if(n>=2&&n<8&&(ink&STEP)!=0){
                int end=Math.max(a+1,c.sx(p.getX()+1)-1);
                g.fill(a,b+r,end,b+r+1,0xffabd1b5);
            }
            if(n>=8&&(ink&(WATER|LAVA|DROP|STEP))!=0){
                if((ink&DROP)!=0){
                    line(g,a+2,b+n-2,a+n-2,b+2,1.3f,0xffe98b67);
                    line(g,a+2,b+2,a+n-2,b+n-2,1.3f,0xffe98b67);
                }else if((ink&STEP)!=0){
                    for(int i=1;i<=2;i++)g.fill(a+1,b+n*i/3,a+n-1,b+n*i/3+1,0xffb0c8ae);
                }else{
                    int color=(ink&LAVA)!=0?GOLD:0xff8ce6eb;
                    for(int y=b+3;y<b+n-1;y+=5){g.fill(a+1,y,a+r,y+1,color);g.fill(a+r,y-1,a+n-1,y,color);}
                }
            }
        }
        if(n>=3)finishes(g,c,plan,n);
        if(c.scale>=1.5)for(var e:plan.cells.entrySet()){
            var p=e.getKey();
            if(p.getY()!=c.level||p.getX()<left||p.getX()>right||p.getZ()<top||p.getZ()>bottom)continue;
            int a=c.sx(p.getX()),b=c.sy(p.getZ());
            int width=c.sx(p.getX()+1)-a,height=c.sy(p.getZ()+1)-b;
            int trim=Byte.toUnsignedInt(plan.features.getOrDefault(p,(byte)0));
            for(int i=0;i<4;i++){
                boolean wall=(e.getValue()&1<<i)!=0;
                var neighbor=plan.cells.get(p.offset(DX[i],0,DZ[i]));
                if(!wall&&neighbor!=null&&(trim&1<<i)==0)continue;
                int u=a+(i==1?width:0),v=b+(i==2?height:0);
                boolean horizontal=i==0||i==2;
                int len=horizontal?width:height;
                if((trim&1<<i)!=0&&n>=4){
                    int mx=u+(horizontal?len/2:0),my=v+(horizontal?0:len/2);
                    g.fill(mx-(horizontal?r:1),my-(horizontal?1:r),mx+(horizontal?r:2),my+(horizontal?2:r),0xffbb724c);
                    if(n>=8){
                        g.fill(u-1,v-1,u+2,v+2,WALL);
                        g.fill(u+(horizontal?len:0)-1,v+(horizontal?0:len)-1,
                            u+(horizontal?len:0)+2,v+(horizontal?0:len)+2,WALL);
                        circle(g,mx,my,1,GOLD);
                    }
                }else if(wall){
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
        if(live&&client.following()==null){
            for(var p:client.explored)if(view.footLevel(p)==c.level){
                int u=c.sx(p.getX()+.5),v=c.sy(p.getZ()+.5);
                if(!c.contains(u,v))continue;
                int radius=n>=9?2:n>=4?1:0;
                if(radius>0)circle(g,u,v,radius+1,0xb4254f59);
                g.fill(u-radius,v-radius,u+radius+1,v+radius+1,0xffabf1d4);
            }
            // Isolated chalk strokes on old ground must never bridge a break in the route.
            for(int i=0;i<client.faded.size();i++){
                var p=client.faded.get(i);if(view.footLevel(p)!=c.level)continue;
                int u=c.sx(p.getX()+.5),v=c.sy(p.getZ()+.5);if(!c.contains(u,v))continue;
                if(n>=4||i%2==0){
                    int radius=n>=8?2:1;
                    circle(g,u,v,radius,0xce233d44);
                    g.fill(u-1,v-1,u+1,v+1,0xffc7ccc7);
                }
            }
            BlockPos old=null;
            for(var pt:client.steps){
                if(view.footLevel(pt)!=c.level){old=null;continue;}
                int px=c.sx(pt.getX()+.5),py=c.sy(pt.getZ()+.5);
                if(px>=c.x-n&&px<c.x+c.w+n&&py>=c.y-n&&py<c.y+c.h+n){
                    if(old!=null){
                        int ax=c.sx(old.getX()+.5),ay=c.sy(old.getZ()+.5);
                        if(px!=ax||py!=ay){
                            if(n>=2)line(g,ax,ay,px,py,n<5?2.45f:4,0xff243d45);
                            line(g,ax,ay,px,py,n<5?1.27f:2,PATH);
                        }
                    }
                    if(n>=5)circle(g,px,py,1,PATH);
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
    /** Hatching on a neighbouring drawing stops at this floor's outline. Only show
     * a connected floor and only at actual measured locations outside this footprint. */
    private static void shadows(GuiGraphics g,Chart c,PlanView view){
        var plan=view.drawing;int here=c.level;
        var linked=new java.util.HashSet<Integer>();
        for(var link:plan.links){
            if(link.from().getY()==here)linked.add(link.to().getY());
            if(link.to().getY()==here)linked.add(link.from().getY());
        }
        if(linked.isEmpty())return;
        for(var p:plan.cells.keySet()){
            if(!linked.contains(p.getY()))continue;
            int x=c.sx(p.getX()),y=c.sy(p.getZ());
            if(x<c.x-32||y<c.y-32||x>=c.x+c.w||y>=c.y+c.h||
                plan.cells.containsKey(new BlockPos(p.getX(),here,p.getZ())))continue;
            int u=Math.max(x+1,c.sx(p.getX()+1)),v=Math.max(y+1,c.sy(p.getZ()+1));
            g.fill(x,y,u,v,p.getY()>here?0x26e6ca91:0x275ba8c4);
            if(c.scale>=5)line(g,x+1,v-1,u-1,y+1,1,0x526f969a);
        }
    }
    private static void finishes(GuiGraphics g,Chart c,Survey survey,int n){
        for(var e:survey.features.entrySet()){
            var p=e.getKey();if(p.getY()!=c.level)continue;
            int decor=Byte.toUnsignedInt(e.getValue())>>4;
            if(decor==0)continue;
            int a=c.sx(p.getX()),b=c.sy(p.getZ()),u=c.sx(p.getX()+1),v=c.sy(p.getZ()+1);
            if(u<c.x||v<c.y||a>=c.x+c.w||b>=c.y+c.h)continue;
            int x=(a+u)/2,y=(b+v)/2,seed=(p.getX()*31+p.getZ()*13)&7;
            if(decor>=1&&decor<=4){
                int k=decor-1,dx=DX[k],dz=DZ[k];
                g.fill(a,b,u,v,0xc78e835c);
                int span=Math.max(1,n/2-1);
                for(int i=-span;i<=span;i+=Math.max(2,n/4)){
                    int ax=x+dx*i,ay=y+dz*i;
                    line(g,ax+dz*span,ay-dx*span,ax-dz*span,ay+dx*span,1,0xffe5cd97);
                }
                // One small chevron on a flight, never a label on every tread.
                if(n>=7&&((dx==0?p.getX():p.getZ())&2)==0&&((dx==0?p.getZ():p.getX())&1)==0){
                    int r=Math.min(5,n/2);
                    for(int side:new int[]{-1,1})line(g,x+dx*r,y+dz*r,x+side*dz*(r-1),y-side*dx*(r-1),1.7f,0xff423322);
                }
            }else if(decor==LADDER){
                g.fill(a+1,b,a+2,v,GOLD);g.fill(u-2,b,u-1,v,GOLD);
                for(int z=b+1;z<v;z+=3)g.fill(a+1,z,u-1,z+1,GOLD);
            }else if(decor==TIMBER){
                g.fill(a,b,u,v,0xb98b5938);g.fill(a,b,u,b+1,0xffc1956b);
                if(n>6){g.fill(a,b+1,a+1,v,0xa4413022);g.fill(a+2,y,u-1,y+1,0x78d3a473);}
            }else if(decor==COURT){
                g.fill(a,b,u,v,0x44ddcb7f);
                if(n>=6&&seed<3)g.fill(a+1,b+2,a+Math.max(2,n/3),b+3,0x6edde2b0);
            }else if(decor==PAVING&&n>=6){
                g.fill(a,b,u,b+1,0x44273738);
                int at=(p.getZ()&1)==1?x:a;g.fill(at,b,at+1,v,0x40263738);
            }
        }
    }
    /** Only a contiguous trail touching a real link may cast faint dots on the adjacent page.
     * Draw before the floor wash so overlapping passages never merge into this floor. */
    private static void adjacent(GuiGraphics g,Chart c,PlanView view,List<BlockPos> steps){
        if(view.drawing.links.isEmpty())return;
        for(int i=0;i<steps.size();){
            int start=i,band=view.footLevel(steps.get(i++));
            while(i<steps.size()&&view.footLevel(steps.get(i))==band)i++;
            if(band==c.level)continue;
            boolean entered=start>0&&connected(view,c.level,steps.get(start-1),steps.get(start));
            boolean exited=i<steps.size()&&connected(view,c.level,steps.get(i),steps.get(i-1));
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
    private static boolean connected(PlanView view,int current,BlockPos a,BlockPos b){
        var from=view.project(band(a));var to=view.project(band(b));
        return from.getY()==current&&view.drawing.links.contains(from.getY()<to.getY()?new Link(from,to):new Link(to,from));
    }
    static void legend(GuiGraphics g,int x,int y,boolean stacked){
        var font=net.minecraft.client.Minecraft.getInstance().font;
        BookArt.plate(g,x,y,263,17,0xf21e3944);
        for(int i=0;i<2;i++){
            int u=x+6,v=y+6+i*4;
            g.fill(u,v,u+5,v+1,0xff85deeb);g.fill(u+5,v-1,u+10,v,0xff85deeb);
        }
        text(g,font,"Вода",x+19,y+5,WHITE);
        icon(g,15,x+50,y+4,0xffff996f);text(g,font,"Обрыв",x+62,y+5,WHITE);
        if(stacked){
            icon(g,16,x+99,y+4,0xff95dfaf);text(g,font,"Вверх",x+111,y+5,WHITE);
        }else{
            for(int i=0;i<3;i++)g.fill(x+98+i*3,y+11-i*3,x+102+i*3,y+13-i*3,0xffabd1b5);
            text(g,font,"Вверх",x+109,y+5,WHITE);
        }
        icon(g,FLAG,x+144,y+4,PATH);text(g,font,"Начало",x+156,y+5,WHITE);
        g.fill(x+204,y+8,x+216,y+10,PATH);
        text(g,font,"Путь",x+220,y+5,WHITE);
    }
    static void bearing(GuiGraphics g,Chart c,FolioClient client){
        var p=net.minecraft.client.Minecraft.getInstance().player;
        var next=client.next();
        if(next==null)return;
        int x=c.sx(p.getX()),y=c.sy(p.getZ());
        if(!c.contains(x,y))return;
        int color=client.clear?PATH:0xffff8266;
        if(client.live.view().footLevel(next)!=c.level){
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
