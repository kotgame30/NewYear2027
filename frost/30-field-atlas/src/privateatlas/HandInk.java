package privateatlas;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import hunternif.mc.impl.atlas.AntiqueAtlas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import org.joml.Matrix4f;
import static privateatlas.Survey.*;

/** Ink on the actual first-person model. The frame, paper and surface projection belong to Antique Atlas. */
public final class HandInk {
    private static final float X=232,Y=163,LEFT=18,TOP=18,RIGHT=447,BOTTOM=309;
    private static final int CREAM=0xfffff1cc,DARK=0xff162d39,CYAN=0xff49e4ce,GOLD=0xffffbc45,RED=0xff94372b;
    private final VertexConsumer ink;
    private final Matrix4f pose;
    private final int light;
    private float z;
    private HandInk(MultiBufferSource batch,PoseStack stack,int light){
        this.pose=stack.last().pose();
        // Keep the chalk and bearings legible in a dark tunnel. Only the ink has
        // a light floor. No light source, world brightness or vision effect.
        int torch=LightTexture.block(light),sky=LightTexture.sky(light);
        int floor=Math.max(0,13-(torch*torch+8)/17);
        this.light=LightTexture.pack(torch,Math.max(floor,sky));
        ink=batch.getBuffer(RenderType.text(BookArt.planTexture()));
    }
    public static boolean cave(){
        var v=FolioClient.current;
        return v!=null&&!v.sheet&&!v.archive&&!v.preferSurface&&(v.automatic||v.manual)&&v.live!=null;
    }
    public static void draw(MultiBufferSource batch,PoseStack stack,int light){
        var v=FolioClient.current;
        var p=Minecraft.getInstance().player;
        if(v==null||p==null||!FolioClient.held())return;
        var brush=new HandInk(batch,stack,light);
        if(cave())brush.plan(v,p);else brush.surface(v,p);
        if(v.following()!=null)brush.guide(v,p,cave()?GRID:1.9f*AntiqueAtlas.CONFIG.tileSize/16f);
        brush.north();
        double theta=Math.toRadians(p.getYRot());
        brush.arrow(X,Y,(float)-Math.sin(theta),(float)Math.cos(theta),16,CREAM);
        brush.arrow(X,Y,(float)-Math.sin(theta),(float)Math.cos(theta),13,DARK);
        brush.arrow(X,Y,(float)-Math.sin(theta),(float)Math.cos(theta),9,CYAN);
    }
    private void vertex(float x,float y,int color){
        ink.addVertex(pose,x,y,z).setColor(color).setUv(370f/512,190f/512).setLight(light);
    }
    private void rect(float a,float b,float c,float d,int color){
        a=Math.max(LEFT,a);b=Math.max(TOP,b);c=Math.min(RIGHT,c);d=Math.min(BOTTOM,d);
        if(a>=c||b>=d)return;
        vertex(a,d,color);vertex(c,d,color);vertex(c,b,color);vertex(a,b,color);
    }
    private void stroke(float x,float y,float a,float b,int w,int color){
        float dx=a-x,dy=b-y;
        if(dx==0||dy==0){
            rect(Math.min(x,a)-w,Math.min(y,b)-w,Math.max(x,a)+w,Math.max(y,b)+w,color);
            return;
        }
        int n=(int)Math.ceil(Math.max(Math.abs(dx),Math.abs(dy))/Math.max(1,w/2));
        for(int i=0;i<=n;i++){
            float r=n==0?0:(float)i/n,u=x+dx*r,v=y+dy*r;
            rect(u-w,v-w,u+w,v+w,color);
        }
    }
    private void mark(float x,float y,int size,int color){
        z-=.003f;
        vertex(x-size,y,color);vertex(x,y+size,color);vertex(x+size,y,color);vertex(x,y-size,color);
    }
    private void arrow(float x,float y,float dx,float dy,int r,int color){
        z-=.003f;
        vertex(x+dx*r,y+dy*r,color);
        vertex(x+(-.78f*dx+.67f*dy)*r,y+(-.78f*dy-.67f*dx)*r,color);
        vertex(x-dx*r*.42f,y-dy*r*.42f,color);
        vertex(x+(-.78f*dx-.67f*dy)*r,y+(-.78f*dy+.67f*dx)*r,color);
    }
    private void sample(float x,float y,float u,float v){
        ink.addVertex(pose,x,y,z).setColor(0xffffffff).setUv(u/512,v/512).setLight(light);
    }
    private void image(float a,float b,float w,float h,float u,float v,float width,float height){
        float x=Math.max(LEFT,a),y=Math.max(TOP,b),r=Math.min(RIGHT,a+w),d=Math.min(BOTTOM,b+h);
        if(x>=r||y>=d)return;
        float u0=u+(x-a)*width/w,u1=u+(r-a)*width/w;
        float v0=v+(y-b)*height/h,v1=v+(d-b)*height/h;
        sample(x,d,u0,v1);sample(r,d,u1,v1);sample(r,y,u1,v0);sample(x,y,u0,v0);
    }
    private void north(){
        z=-.032f;
        image(22,22,44,44,112,98,37,37);
    }
    private void surface(FolioClient v,LocalPlayer p){
        float scale=1.9f*AntiqueAtlas.CONFIG.tileSize/16f;
        if(!v.sheet&&!v.archive&&v.preferSurface&&v.live!=null){
            // Same projection as the pins. Keep the survey in sight after turning the page.
            for(int pad=1;pad>=0;pad--){
                z=pad==1?.001f:-.002f;
                for(var row:v.live.footprint().strips()){
                    float b=Y+(float)(row.z()-p.getZ())*scale;
                    if(b>BOTTOM+1||b+scale<TOP-1)continue;
                    float a=X+(float)(row.left()-p.getX())*scale;
                    float c=X+(float)(row.right()-p.getX())*scale;
                    rect(a-pad,b-pad,c+pad,b+scale+pad,pad==1?0xff533e2b:0xffdbbf8d);
                }
            }
            z=-.004f;
            var streets=v.page.content.streets;
            int rx=(int)(215/scale+15),rz=(int)(149/scale+15);
            for(int cx=(p.getBlockX()-rx)>>4;cx<=(p.getBlockX()+rx)>>4;cx++)
                for(int cz=(p.getBlockZ()-rz)>>4;cz<=(p.getBlockZ()+rz)>>4;cz++)
                    for(var m:streets.sector(cx,cz)){
                        float a=X+(float)(m.pos().getX()-p.getX())*scale;
                        float b=Y+(float)(m.pos().getZ()-p.getZ())*scale;
                        if(a<LEFT||b<TOP||a>RIGHT||b>BOTTOM||m.kind()==Streets.ROAD)continue;
                        int dye=switch(m.kind()){
                            case Streets.GATE,Streets.ROOF -> RED;
                            case Streets.BRIDGE,Streets.WOOD -> 0xffb9804c;
                            case Streets.COPPER,Streets.WINDOW -> 0xff327377;
                            default -> 0xff55443a;
                        };
                        rect(a,b,a+Math.max(1,scale),b+Math.max(1,scale),dye);
                    }
            z=-.005f;
            if(v.following()==null)for(var step:v.steps){
                float a=X+(float)(step.getX()+.5-p.getX())*scale;
                float b=Y+(float)(step.getZ()+.5-p.getZ())*scale;
                rect(a-1,b-1,a+1,b+1,0xffffd777);
            }
        }
        for(var pin:v.page.content.pins.values()){
            if(!pin.star()||pin.id().equals(v.guide))continue;
            float a=X+(float)(pin.x()+.5-p.getX())*scale,b=Y+(float)(pin.z()+.5-p.getZ())*scale;
            if(a>LEFT+8&&b>TOP+8&&a<RIGHT-8&&b<BOTTOM-8&&Math.hypot(a-X,b-Y)>23){
                z=-.006f;mark(a,b,7,CREAM);mark(a,b,5,DARK);mark(a,b,3,GOLD);
            }
        }
        if(v.following()!=null)return;
        var target=v.goal();if(target==null)return;
        float dx=(float)(target.x()+.5-p.getX())*scale,dy=(float)(target.z()+.5-p.getZ())*scale;
        float length=(float)Math.hypot(dx,dy);if(length<.1f)return;
        float factor=Math.min(1,Math.min(190f/Math.abs(dx),121f/Math.abs(dy)));
        float a=X+dx*factor,b=Y+dy*factor;
        z=-.010f;
        for(int n=22;n<length*factor-13;n+=13){
            float x=X+(dx*n)/length,y=Y+(dy*n)/length;
            z=-.010f;rect(x-3,y-3,x+3,y+3,CREAM);z=-.013f;rect(x-2,y-2,x+2,y+2,RED);
        }
        if(factor<1||length<21){
            if(factor==1){a=X+dx*28/length;b=Y+dy*28/length;}
            arrow(a,b,dx/length,dy/length,15,CREAM);
            arrow(a,b,dx/length,dy/length,13,RED);
            arrow(a,b,dx/length,dy/length,8,GOLD);
        }else{
            mark(a,b,13,CREAM);mark(a,b,10,RED);mark(a,b,5,GOLD);mark(a,b,2,RED);
        }
    }
    private void guide(FolioClient v,LocalPlayer p,float scale){
        var path=v.following();int dir=v.heading();
        var floor=cave()?v.live.view():null;
        int level=floor==null?0:floor.level(v.liveBand(p).getY());
        for(int i=Math.max(1,v.step-50);i<=Math.min(path.last(),v.step+50);i++){
            int distance=(i-v.step)*dir;
            if(distance< -6)continue;
            var a=path.point(i-1);var b=path.point(i);var s=path.steps.get(i);
            if(s.edge()==Trail.BREAK||floor!=null&&(floor.footLevel(a)!=level||floor.footLevel(b)!=level))continue;
            float ax=X+(float)(a.getX()+.5-p.getX())*scale,ay=Y+(float)(a.getZ()+.5-p.getZ())*scale;
            float bx=X+(float)(b.getX()+.5-p.getX())*scale,by=Y+(float)(b.getZ()+.5-p.getZ())*scale;
            if(bx<LEFT-12||bx>RIGHT+12||by<TOP-12||by>BOTTOM+12||Math.abs(ax-bx)+Math.abs(ay-by)>8*scale)continue;
            z=-.022f;stroke(ax,ay,bx,by,3,floor==null?CREAM:DARK);
            z=-.025f;stroke(ax,ay,bx,by,2,distance<0?0xff829791:s.uncertain()?0xffeb733b:floor==null?RED:GOLD);
            if(path.signs.containsKey(i)&&bx>LEFT+8&&bx<RIGHT-8&&by>TOP+8&&by<BOTTOM-8){
                mark(bx,by,7,CREAM);mark(bx,by,5,RED);
            }
        }
        var q=path.point(v.step);
        float dx=(float)(q.getX()+.5-p.getX()),dy=(float)(q.getZ()+.5-p.getZ()),n=(float)Math.hypot(dx,dy);
        if(n<.6&&q.getY()!=p.getBlockY()){dx=0;dy=q.getY()>p.getBlockY()?-1:1;n=1;}
        if(n<.01)return;
        float a=X+dx*31/n,b=Y+dy*31/n;
        z=-.034f;arrow(a,b,dx/n,dy/n,12,DARK);arrow(a,b,dx/n,dy/n,9,GOLD);
    }
    private static final float GRID=8;
    private float x(LocalPlayer p,BlockPos a){return X+(float)(a.getX()+.5-p.getX())*GRID;}
    private float y(LocalPlayer p,BlockPos a){return Y+(float)(a.getZ()+.5-p.getZ())*GRID;}
    private void plan(FolioClient v,LocalPlayer player){
        var view=v.live.view();
        int level=view.level(v.liveBand(player).getY());
        z=.012f;rect(LEFT,TOP,RIGHT,BOTTOM,DARK);
        for(var e:view.drawing.cells.entrySet()){
            var point=e.getKey();
            if(point.getY()!=level)continue;
            float a=x(player,point)-GRID/2,b=y(player,point)-GRID/2;
            if(a>=RIGHT||a+GRID<=LEFT||b>=BOTTOM||b+GRID<=TOP)continue;
            int flags=e.getValue();
            int tile=BookArt.stoneIndex(point.getX(),point.getZ(),flags);
            z=.002f;
            image(a,b,GRID,GRID,224+(tile%8)*16,128+tile/8*16,16,16);
            int shade=view.shade(point);
            if(shade<255){
                z=0;
                rect(a,b,a+GRID,b+GRID,((255-shade)<<24)|0x071e35);
            }
            z=-.004f;
            if((flags&1)!=0)rect(a,b,a+GRID,b+2,CREAM);
            if((flags&2)!=0)rect(a+GRID-2,b,a+GRID,b+GRID,CREAM);
            if((flags&4)!=0)rect(a,b+GRID-2,a+GRID,b+GRID,CREAM);
            if((flags&8)!=0)rect(a,b,a+2,b+GRID,CREAM);
            if((flags&STEP)!=0)rect(a+1,b+3,a+7,b+5,0xffa5c5ae);
            if((flags&DROP)!=0)for(int j=1;j<=5;j+=2){
                rect(a+j,b+j,a+j+2,b+j+2,0xffff9862);
                rect(a+6-j,b+j,a+8-j,b+j+2,0xffff9862);
            }
        }
        z=-.005f;
        for(var point:v.explored)if(view.footLevel(point)==level){
            float a=x(player,point),b=y(player,point);
            rect(a-1.5f,b-1.5f,a+1.5f,b+1.5f,0xffabf1d4);
        }
        z=-.006f;
        for(var point:v.faded)if(view.footLevel(point)==level){
            float a=x(player,point),b=y(player,point);
            rect(a-1.5f,b-1.5f,a+1.5f,b+1.5f,0xffadc0bf);
        }
        z=-.009f;BlockPos prev=null;
        if(v.following()==null)for(var step:v.steps){
            if(view.footLevel(step)!=level){prev=null;continue;}
            if(prev!=null&&Math.abs(x(player,step)-X)<230&&Math.abs(y(player,step)-Y)<160){
                float ax=x(player,prev),ay=y(player,prev),bx=x(player,step),by=y(player,step);
                z=-.008f;stroke(ax,ay,bx,by,3,DARK);
                z=-.011f;stroke(ax,ay,bx,by,2,v.back?GOLD:0xffffda7b);
            }
            prev=step;
        }
        if(v.following()==null&&v.steps.size()>2&&view.footLevel(v.steps.getFirst())==level){
            float a=x(player,v.steps.getFirst()),b=y(player,v.steps.getFirst());
            if(a>=LEFT+6&&a<RIGHT-6&&b>=TOP+6&&b<BOTTOM-6){
                mark(a,b,6,DARK);mark(a,b,4,GOLD);
            }
        }
        for(var link:view.drawing.links){
            boolean rise=link.from().getY()==level;
            var at=rise?link.from():link.to();
            if(at.getY()!=level)continue;
            float a=x(player,at),b=y(player,at);
            if(a<LEFT+9||b<TOP+9||a>RIGHT-9||b>BOTTOM-9)continue;
            z=-.014f;arrow(a,b,0,rise?-1:1,8,DARK);arrow(a,b,0,rise?-1:1,6,0xff8effbc);
        }
        var next=v.next();
        if(next!=null){
            float dx=x(player,next)-X,dy=y(player,next)-Y;
            float n=(float)Math.hypot(dx,dy);
            if(n<1||view.footLevel(next)!=level){dx=0;dy=next.getY()>player.getBlockY()?-1:1;n=1;}
            z=-.023f;
            arrow(X+dx*28/n,Y+dy*28/n,dx/n,dy/n,11,DARK);
            arrow(X+dx*28/n,Y+dy*28/n,dx/n,dy/n,8,v.clear?GOLD:0xffff8860);
        }
    }
}
