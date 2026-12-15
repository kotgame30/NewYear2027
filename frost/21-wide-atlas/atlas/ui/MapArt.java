package northatlas;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** An inked chart of surveyed terrain. Stamps, hatching and contours cannot reveal unsurveyed ground. */
final class MapArt {
    private static final int GRID=AtlasData.FINE, C=3, EDGE=GRID*C;
    private static final int[] TONE={0,0x569aae,0xa7ccd9,0xc0d3bd,0xeee9d9,0xd4d8d1,0xc5ac86,0xe3e1cb,0xab7250,0x897d8f};
    private static final int[] OLD={0,0x85b7c8,0xc0d3bd,0xe6e5d6,0xc8d3d5};
    private static final int[] INK={0,0x34564f,0x558477,0x305b50,0x7daca0,0xdfebe1,0x796149,0x91a78c};
    private static final String[] FIR={
        "....1....","...151...","...153...","..15031..",".1554331.",
        "...243...","..154331.",".15443321","155443321","..77777..",
        "....6....","...767..."};
    private static final int PATCH=112, PIXELS=PATCH*C, SIDE=(GRID+PATCH-1)/PATCH;
    private static final java.util.concurrent.Executor WORKER=java.util.concurrent.Executors.newSingleThreadExecutor(job->{
        Thread t=new Thread(job,"Northern Atlas cartography");t.setDaemon(true);return t;
    });
    private static ChartCache session;
    private final ChartCache cache;

    MapArt(AtlasPackets.View view){
        var level=Minecraft.getInstance().level;
        if(session==null||session.level!=level){
            resetSession();
            session=new ChartCache(level);
        }
        cache=session;
        cache.request(new Input(view.detail(),view.cells()));
    }

    static void resetSession(){
        if(session!=null){session.dispose();session=null;}
    }

    private record Input(byte[] detail,byte[] cells){}
    private record Patch(int id,NativeImage image){}
    private record Update(Input input,NativeImage fog,java.util.List<Patch> patches){}
    private static final class ChartCache {
        final net.minecraft.client.multiplayer.ClientLevel level;
        final ResourceLocation[] textures=new ResourceLocation[SIDE*SIDE];
        ResourceLocation fog;
        Input baked, pending, uploading, requested;
        final java.util.ArrayDeque<Patch> patches=new java.util.ArrayDeque<>();
        boolean busy, closed;
        ChartCache(net.minecraft.client.multiplayer.ClientLevel level){this.level=level;}
        void request(Input snapshot){
            // Received arrays are immutable snapshots. A marks-only or position-only
            // reopen reuses the same pair, even while the previous paint is pending.
            if(snapshot.equals(requested))return;
            requested=snapshot;pending=snapshot;next();
        }
        void next(){
            if(closed||busy||uploading!=null||pending==null)return;
            Input wanted=pending,previous=baked;
            boolean paintFog=fog==null;
            pending=null;busy=true;
            WORKER.execute(()->{
                try{
                    Update update=prepare(wanted,previous,paintFog);
                    Minecraft.getInstance().execute(()->ready(update));
                }catch(RuntimeException failure){
                    com.mojang.logging.LogUtils.getLogger().warn("Failed to paint atlas",failure);
                    Minecraft.getInstance().execute(()->{busy=false;if(requested==wanted)requested=null;next();});
                }
            });
        }
        void ready(Update update){
            busy=false;
            if(closed){free(update.fog());for(Patch p:update.patches())free(p.image());return;}
            if(update.fog()!=null)fog=upload(update.fog());
            patches.addAll(update.patches());
            uploading=update.input();
            finish();
        }
        void finish(){
            if(uploading!=null&&patches.isEmpty()){
                baked=uploading;uploading=null;next();
            }
        }
        void uploadSome(){
            // Cap render work: at most two sub-megabyte texture uploads in a frame.
            for(int i=0;i<2&&!patches.isEmpty();i++){
                Patch patch=patches.removeFirst();
                var old=textures[patch.id()];
                textures[patch.id()]=patch.image()==null?null:upload(patch.image());
                release(old);
            }
            finish();
        }
        void dispose(){
            closed=true;requested=null;pending=null;baked=null;uploading=null;
            release(fog);fog=null;
            for(var texture:textures)release(texture);
            java.util.Arrays.fill(textures,null);
            for(Patch patch:patches)free(patch.image());
            patches.clear();
        }
    }

    private static void free(NativeImage img){if(img!=null)img.close();}
    private static void release(ResourceLocation id){
        if(id!=null)Minecraft.getInstance().getTextureManager().release(id);
    }
    private static ResourceLocation upload(NativeImage img){
        var dyn=new DynamicTexture(img);
        dyn.setFilter(false,false);
        return Minecraft.getInstance().getTextureManager().register("northern_atlas_patch",dyn);
    }
    private static Update prepare(Input wanted,Input previous,boolean paintFog){
        Input current=new Input(wanted.detail(),fallbackCells(wanted.detail(),wanted.cells()));
        var patches=new java.util.ArrayList<Patch>();
        NativeImage fog=null;
        try{
            if(paintFog)fog=paint(new Input(new byte[AtlasData.DETAIL_LEN],new byte[AtlasData.SIZE*AtlasData.SIZE]),0,0,PATCH,PATCH);
            for(int bz=0;bz<SIDE;bz++)for(int bx=0;bx<SIDE;bx++){
                int x=bx*PATCH,z=bz*PATCH,r=Math.min(GRID,x+PATCH),b=Math.min(GRID,z+PATCH);
                boolean known=observed(current,x,z,r,b);
                if(previous==null?!known:!changed(current,previous,x,z,r,b))continue;
                patches.add(new Patch(bz*SIDE+bx,known?paint(current,x,z,r,b):null));
            }
            return new Update(current,fog,patches);
        }catch(RuntimeException failure){
            free(fog);for(Patch patch:patches)free(patch.image());throw failure;
        }
    }
    private static boolean observed(Input in,int x,int z,int r,int b){
        for(int j=z/4;j<(b+3)/4;j++)for(int i=x/4;i<(r+3)/4;i++)
            if(in.cells()[j*AtlasData.SIZE+i]!=0)return true;
        for(int j=z;j<b;j++)for(int i=(j*GRID+x)*2,end=(j*GRID+r)*2;i<end;i+=2)
            if(in.detail()[i]!=0)return true;
        return false;
    }
    private static boolean changed(Input a,Input b,int x,int z,int r,int bottom){
        // Halo covers contour neighbours plus jitter and width of a fir stamp across a tile border.
        int left=Math.max(0,x-5),top=Math.max(0,z-5),right=Math.min(GRID,r+5),end=Math.min(GRID,bottom+5);
        for(int j=top;j<end;j++){
            int i=(j*GRID+left)*2,k=(j*GRID+right)*2;
            if(java.util.Arrays.mismatch(a.detail(),i,k,b.detail(),i,k)>=0)return true;
        }
        for(int j=z/4;j<(bottom+3)/4;j++){
            int i=j*AtlasData.SIZE+x/4,k=j*AtlasData.SIZE+(r+3)/4;
            if(java.util.Arrays.mismatch(a.cells(),i,k,b.cells(),i,k)>=0)return true;
        }
        return false;
    }

    private static NativeImage paint(Input in,int left,int top,int right,int bottom){
        NativeImage picture=new NativeImage((right-left)*C,(bottom-top)*C,false);
        int px0=left*C,pz0=top*C;
        byte[] detail=in.detail(),cells=in.cells();
        for(int z=top;z<bottom;z++)for(int x=left;x<right;x++){
            int kind=kindAt(detail,x,z);
            int coarse=(cells[z/4*AtlasData.SIZE+x/4]&255)/8;
            int roll=hash(x,z);
            if(kind==0||kind>=TONE.length){
                boolean known=coarse>0;
                for(int j=0;j<C;j++)for(int k=0;k<C;k++){
                    int a=x*C+k,b=z*C+j;
                    int grain=(hash(a,b)&3)-1;
                    if(!known){
                        int fx=a%24,fz=b%24;
                        if(fx==12&&Math.abs(fz-12)<=2||fz==12&&Math.abs(fx-12)<=2)grain+=11;
                    }
                    plot(picture,a-px0,b-pz0,tone(known?OLD[Math.clamp(coarse,1,4)]:0x222e43,grain));
                }
                continue;
            }

            boolean wet=water(kind);
            int h=height(detail,x,z,0);
            int w=heightOn(detail,x-1,z,h,wet),e=heightOn(detail,x+1,z,h,wet);
            int n=heightOn(detail,x,z-1,h,wet),s=heightOn(detail,x,z+1,h,wet);
            int relief=wet?0:Math.clamp((e-w)+(s-n),-17,12);
            int kw=kindAt(detail,x-1,z),ke=kindAt(detail,x+1,z),kn=kindAt(detail,x,z-1),ks=kindAt(detail,x,z+1);
            for(int j=0;j<C;j++)for(int k=0;k<C;k++){
                int a=x*C+k,b=z*C+j,grain=(hash(a,b)&3)-1;
                int ix=k-1,iz=j-1,hk=ix<0?kw:ke,vk=iz<0?kn:ks;
                int color=TONE[kind];
                // Feather the pigment between compatible observed surfaces, never across shore or fog.
                int mx=soft(kind,hk)?Math.abs(ix):0,mz=soft(kind,vk)?Math.abs(iz):0;
                if(mx!=0)color=mix(color,TONE[hk],mx*68);
                if(mz!=0)color=mix(color,TONE[vk],mz*68);
                if(!wet&&!structure(kind)){
                    int hm=h*6+(ix==0?0:2*((ix<0?w:e)-h))+(iz==0?0:2*((iz<0?n:s)-h));
                    if(Math.abs(e-w)+Math.abs(s-n)>=4&&hm>=98*6){
                        int dist=Math.floorMod(hm+30,60)-30;
                        int band=Math.min(9,Math.max(3,Math.max(Math.abs(e-w),Math.abs(s-n))));
                        if(Math.abs(dist)<=band)color=mix(color,0x7f847a,kind==5?114:69);
                    }
                }
                if(wet){
                    boolean brink=k==0&&land(kw)||k==2&&land(ke)||j==0&&land(kn)||j==2&&land(ks);
                    boolean near=k==1&&(land(kw)||land(ke))||j==1&&(land(kn)||land(ks));
                    if(brink)color=kind==1?0x527985:0x72939c;
                    else if(near)color=kind==1?0x86bdca:0xc2dce4;
                    else if(((roll>>>9)&3)<=1&&j==2&&k<2)color=mix(color,0xe4f0e9,kind==1?65:104);
                } else if(structure(kind)){
                    boolean border=k==0&&kw!=kind||k==2&&ke!=kind||j==0&&kn!=kind||j==2&&ks!=kind;
                    color=tone(color,border?-26:j==0?16:j==2?-8:7);
                } else if (k==0&&water(kw)||k==2&&water(ke)||j==0&&water(kn)||j==2&&water(ks)){
                    color=mix(color,0x968d6e,118);
                } else if(kind==5&&(roll&7)<3&&k==j){
                    color=mix(color,0x777e7a,105);
                }
                plot(picture,a-px0,b-pz0,tone(color,relief+grain));
            }
        }
        // Paint repeatable but staggered trees at cartographic scale, not a dot per sampled block.
        int startZ=1+3*Math.max(0,Math.floorDiv(top-6,3)),startX=1+3*Math.max(0,Math.floorDiv(left-6,3));
        for(int z=startZ;z<Math.min(GRID-1,bottom+5);z+=3)for(int x=startX;x<Math.min(GRID-1,right+5);x+=3){
            int seed=hash(x,z);
            int tx=x+Math.floorMod(seed,3)-1,tz=z+Math.floorMod(seed>>>11,3)-1;
            if(kindAt(detail,tx,tz)!=3){
                tx=x;tz=z;if(kindAt(detail,tx,tz)!=3)continue;
            }
            int baseX=tx*C+1-4,baseZ=tz*C+1-7;
            for(int j=0;j<FIR.length;j++)for(int k=0;k<FIR[j].length();k++){
                char c=FIR[j].charAt((seed&8)==0?k:8-k);if(c=='.')continue;
                int a=baseX+k,b=baseZ+j;
                if(a<px0||b<pz0||a>=right*C||b>=bottom*C)continue;
                int surface=kindAt(detail,a/C,b/C);
                if(surface!=3&&surface!=4&&surface!=7)continue;
                plot(picture,a-px0,b-pz0,tone(INK[c-'0'],(seed&7)-3));
            }
        }
        return picture;
    }
    private static int hash(int x,int z){
        int n=(x*73428767)^(z*912931);n^=n>>>13;return (n*0x85ebca6b)^(n>>>9);
    }
    static byte[] fallbackCells(byte[] fine,byte[] old){
        byte[] fallback=old.clone();
        int n=AtlasData.SIZE;
        for(int z=0;z<GRID;z++)for(int x=0;x<GRID;x++){
            int index=z/4*n+x/4;
            if(fallback[index]!=0&&fine[(z*GRID+x)*2]!=0)fallback[index]=0;
        }
        return fallback;
    }
    private static boolean land(int kind){return kind>=3&&kind<TONE.length;}
    private static boolean structure(int kind){return kind==AtlasData.TIMBER||kind==AtlasData.MASONRY;}
    private static boolean water(int kind){return kind==1||kind==2;}
    private static boolean soft(int kind,int other){
        return water(kind)?water(other):land(other)&&kind!=6&&other!=6&&!structure(kind)&&!structure(other);
    }
    private static int kindAt(byte[] d,int x,int z){
        return x>=0&&z>=0&&x<GRID&&z<GRID?d[(z*GRID+x)*2]&255:0;
    }
    private static int height(byte[] d,int x,int z,int other){
        return kindAt(d,x,z)==0?other:d[(z*GRID+x)*2+1]&255;
    }
    private static int heightOn(byte[] d,int x,int z,int fallback,boolean wet){
        int kind=kindAt(d,x,z);
        return (wet?water(kind):land(kind))?height(d,x,z,fallback):fallback;
    }
    private static int mix(int a,int b,int t){
        int u=256-t;
        return ((((a>>16)*u+(b>>16)*t)>>8)<<16)
                |((((a>>8&255)*u+(b>>8&255)*t)>>8)<<8)
                |(((a&255)*u+(b&255)*t)>>8);
    }
    static int tone(int rgb,int n){
        return (Math.clamp((rgb>>16&255)+n,0,255)<<16)|(Math.clamp((rgb>>8&255)+n,0,255)<<8)|Math.clamp((rgb&255)+n,0,255);
    }
    private static void plot(NativeImage img,int x,int y,int c){
        img.setPixelRGBA(x,y,0xff000000|(c&255)<<16|(c&0xff00)|c>>16);
    }
    void render(GuiGraphics g,int x,int y,int size,double ux,double uz,double span){
        if(cache.closed)return;
        cache.uploadSome();
        g.fill(x,y,x+size,y+size,0xff222e43);
        float startX=(float)(ux*4*C),startZ=(float)(uz*4*C),extent=(float)(span*4*C);
        float scale=size/extent;
        int fromX=Math.max(0,(int)(startX/PIXELS)),fromZ=Math.max(0,(int)(startZ/PIXELS));
        int toX=Math.min(SIDE,(int)Math.ceil((startX+extent)/PIXELS)),toZ=Math.min(SIDE,(int)Math.ceil((startZ+extent)/PIXELS));
        g.pose().pushPose();
        g.pose().translate(x-startX*scale,y-startZ*scale,0);
        g.pose().scale(scale,scale,1);
        for(int j=fromZ;j<toZ;j++)for(int i=fromX;i<toX;i++){
            int px=i*PIXELS,pz=j*PIXELS,w=Math.min(PIXELS,EDGE-px),h=Math.min(PIXELS,EDGE-pz);
            var texture=cache.textures[j*SIDE+i];
            if(texture!=null)g.blit(texture,px,pz,0f,0f,w,h,w,h);
            else if(cache.fog!=null)g.blit(cache.fog,px,pz,0f,0f,w,h,PIXELS,PIXELS);
        }
        g.pose().popPose();
    }
}
