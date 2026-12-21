package groundwork;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** An inked chart generated solely from this book's surveyed cells. */
final class AtlasPaper implements AutoCloseable {
    private static final int[] CONTRAST_WASHES = {
        0x303030,0xebebeb,0xdedede,0xc0c0c0,0xd1d1d1,0xf6f6f6,0xe3e3e3,0xcdcdcd,0xd5d5d5,0xf1f1f1
    };
    private static final int MAX_PIXELS = 1152;
    private static final byte[] GRAIN = grain();
    private final byte[] terrain,original,relief;
    private final int side;
    private final boolean highContrast;
    private ResourceLocation texture;
    private int left, top, extent, scale, detail;

    private static double smooth(double t){return t*t*(3-2*t);}
    private static float lift(float fraction){return fraction*(.78f+.44f*fraction);}
    private double height(int x,int z,double a,double b){
        int i=x+(a<0?-1:0),j=z+(b<0?-1:0);
        int q=heightCell(x,z,0);
        if(q==0)return 0;
        double u=a<0?a+1:a,v=b<0?b+1:b;
        int nw=heightFrom(x,z,i,j,q),ne=heightFrom(x,z,i+1,j,q);
        int sw=heightFrom(x,z,i,j+1,q),se=heightFrom(x,z,i+1,j+1,q);
        // Keep derivative interpolation inside the measured range. No exterior height or fake summits.
        double n=nw+(ne-nw)*u,t=sw+(se-sw)*u;
        return (n+(t-n)*v)*2-66;
    }

    private int heightFrom(int x,int z,int col,int row,int fallback){
        if(col!=x && row!=z && (cell(col,z)==0 || cell(x,row)==0))return fallback;
        return heightCell(col,row,fallback);
    }

    AtlasPaper(byte[] cells) { this(cells,null,false); }

    AtlasPaper(byte[] cells,byte[] before) { this(cells,before,false); }

    AtlasPaper(byte[] cells,boolean highContrast) { this(cells,null,highContrast); }

    AtlasPaper(byte[] cells,byte[] before,boolean highContrast) { this(cells,before,null,highContrast); }

    AtlasPaper(byte[] cells,byte[] before,byte[] heights,boolean highContrast) {
        original=before;
        relief=heights!=null && heights.length==cells.length?heights:null;
        terrain = cells;
        side = (int)Math.sqrt(cells.length);
        if (side == 0 || side * side != cells.length || (before!=null && before.length!=cells.length))
            throw new IllegalArgumentException("Invalid chart size");
        this.highContrast=highContrast;
    }

    // One cached sheet, with a margin so ordinary panning only changes blit coordinates.
    void render(GuiGraphics g, int x, int y, int pixels, int startX, int startZ, int cells) {
        renderWindow(g,x,y,pixels,pixels,startX,startZ,cells,cells);
    }

    void renderWindow(GuiGraphics g,int x,int y,int width,int height,int startX,int startZ,int cellsX,int cellsZ){
        int cells=Math.max(cellsX,cellsZ);
        int resolution=Math.clamp(Math.clamp(Math.max(width,height)*5/2,360,900)/cells,2,Math.min(96,MAX_PIXELS/cells));
        int band=cellsZ<=16?2:cellsZ<=64?1:0;
        if (texture == null || scale != resolution || detail!=band || startX < left || startZ < top
                || startX + cellsX > left + extent || startZ + cellsZ > top + extent) {
            close();
            scale=resolution;detail=band;
            extent = Math.min(side, Math.min(MAX_PIXELS / scale, cells + cells * 3 / 4));
            left = Math.clamp(startX - (extent - cellsX) / 2, 0, side - extent);
            top = Math.clamp(startZ - (extent - cellsZ) / 2, 0, side - extent);
            var sheet = new DynamicTexture(drawSheet());
            texture=Minecraft.getInstance().getTextureManager().register("frost_atlas",sheet);
            sheet.setFilter(!highContrast,false);
        }
        g.blit(texture,x,y,width,height,(float)((startX-left)*scale),(float)((startZ-top)*scale),
                cellsX*scale,cellsZ*scale,extent*scale,extent*scale);
    }

    @Override public void close() {
        if (texture != null) {
            Minecraft.getInstance().getTextureManager().release(texture);
            texture = null;
        }
    }

    private static int hash(int x, int y) {
        int n=(x*1274126177) ^ (y*1103515245);
        n=(n^(n>>>16))*0x7feb352d;
        return n^(n>>>15);
    }

    // Seamless low-frequency pigment, also used to soften the square edges of the survey grid.
    private static byte[] grain() {
        byte[] grain = new byte[256*256];
        for (int y=0;y<256;y++) for (int x=0;x<256;x++) {
            int v=0;
            for (int s=4;s<=64;s*=4) {
                int i=x/s, j=y/s, u=x%s, w=y%s, mask=256/s-1;
                int a=(hash(i,j)&63)*(s-u)+(hash((i+1)&mask,j)&63)*u;
                int b=(hash(i,(j+1)&mask)&63)*(s-u)+(hash((i+1)&mask,(j+1)&mask)&63)*u;
                v+=(a*(s-w)+b*w)/(s*s)-31;
            }
            grain[y*256+x]=(byte)v;
        }
        return grain;
    }

    private static int stain(int u, int v) {
        return GRAIN[(v&255)*256+(u&255)];
    }

    // All coordinates are sheet-space. Decorative randomness is anchored to the book grid.
    private static final int PAPER=0xe8dfce, INK=0x465b5c, WATER=0x628f9d, SURF=0xb6ccc5;
    private static final int[] PIGMENT={PAPER,0xd4c59c,0x8e9f71,WATER,0xb7ad98,
        0xeeebdb,0xd1ad76,0x9aa788,0x76927c,0xc7d9d4};
    private int known(int x,int z,int fallback){
        int k=cell(x,z); return k>0&&k<PIGMENT.length?k:fallback;
    }
    private int heightCell(int x,int z,int fallback){
        if(relief==null || cell(x,z)==0 || wet(cell(x,z)))return fallback;
        int n=Byte.toUnsignedInt(relief[z*side+x]);return n==0?fallback:n;
    }
    private int wetHeight(int x,int z,int fallback){
        if(relief==null || !wet(cell(x,z)))return fallback;
        int n=Byte.toUnsignedInt(relief[z*side+x]);return n==0?fallback:n;
    }
    private static boolean wet(int k){ return k==3||k==9; }
    private static boolean wood(int k){ return k==2||k==8; }

    /** Paint only from cells in this physical book. Unknown neighbours never vote on contours. */
    private NativeImage drawSheet() {
        if(highContrast)return drawHighContrast(left,top,extent,scale);
        int size=extent*scale, gx=left*scale, gz=top*scale;
        NativeImage out=new NativeImage(size,size,false);
        for(int y=0;y<size;y++) for(int x=0;x<size;x++){
            int u=gx+x,v=gz+y,cx=u/scale,cz=v/scale,k=cell(cx,cz);
            float fx=(u%scale+.5f)/scale, fz=(v%scale+.5f)/scale;
            int gr=stain(u,v), dust=(hash(u,v)&15)-8;
            double nudgeX=scale>3?stain(u*12/scale+51,v*12/scale)/320.0:0;
            double nudgeZ=scale>3?stain(u*12/scale,v*12/scale+57)/320.0:0;
            // Dust and impressed fibers, not a tiling asset. Fine paper survives without a texture pack.
            int wx=u*16/scale,wz=v*16/scale;
            int tint=gr/11+dust/4;
            if(k<=0 || k>=PIGMENT.length){
                boolean ruling=(cx%8==0 && u%scale==0 || cz%8==0 && v%scale==0) && (u+v)%5<2;
                boolean tick=(Math.floorMod(wx,128)<=2 && Math.floorMod(wz,128)<13) ||
                    (Math.floorMod(wz,128)<=2 && Math.floorMod(wx,128)<13);
                dot(out,x,y,shade(PAPER,tint-(tick?19:ruling?11:0)));
                continue;
            }
            // Cut the engraved edge INSIDE the known footprint. Nothing draws in an unknown cell.
            float boundary=1;
            if(cell(cx-1,cz)==0)boundary=Math.min(boundary,fx);
            if(cell(cx+1,cz)==0)boundary=Math.min(boundary,1-fx);
            if(cell(cx,cz-1)==0)boundary=Math.min(boundary,fz);
            if(cell(cx,cz+1)==0)boundary=Math.min(boundary,1-fz);
            // Round outward grid corners inward without exposing unsigned cells.
            boolean west=cell(cx-1,cz)==0,east=cell(cx+1,cz)==0,north=cell(cx,cz-1)==0,south=cell(cx,cz+1)==0;
            float edgeX=west&&fx<.5f?fx:east&&fx>.5f?1-fx:1;
            float edgeZ=north&&fz<.5f?fz:south&&fz>.5f?1-fz:1;
            double radius=.23;
            if(edgeX<radius&&edgeZ<radius)
                boundary=(float)Math.min(boundary,radius-Math.hypot(radius-edgeX,radius-edgeZ));
            double cut=.037+stain(u*12/scale+11,v*12/scale+33)/1024.0;
            if(scale>7&&boundary<cut){dot(out,x,y,shade(PAPER,tint));continue;}
            double a=fx+nudgeX-.5,b=fz+nudgeZ-.5;
            int dx=a<0?-1:1,dz=b<0?-1:1;
            float ax=lift(Math.min(.64f,(float)Math.abs(a))),az=lift(Math.min(.64f,(float)Math.abs(b)));
            int h=known(cx+dx,cz,k),j=known(cx,cz+dz,k),m=known(cx+dx,cz+dz,k);
            // Do not blend through a diagonal if it is completely cut off by unknown.
            if(cell(cx+dx,cz)==0&&cell(cx,cz+dz)==0)m=k;
            float w0=(1-ax)*(1-az),w1=ax*(1-az),w2=(1-ax)*az,w3=ax*az;
            float wet=(wet(k)?w0:0)+(wet(h)?w1:0)+(wet(j)?w2:0)+(wet(m)?w3:0);
            float trees=(wood(k)?w0:0)+(wood(h)?w1:0)+(wood(j)?w2:0)+(wood(m)?w3:0);
            float ice=(k==9?w0:0)+(h==9?w1:0)+(j==9?w2:0)+(m==9?w3:0);
            int land=weighted(k,h,j,m,w0,w1,w2,w3);
            // Frozen samples share the water outline, but fracture instead of carrying wave glyphs.
            if(wet>.5f){
                int wave=v+stain(u/3+33,v/6)/12;
                boolean rim=wet<.64f,shoal=wet<.80f;
                int centre=wetHeight(cx,cz,0);
                int bed=Math.round(centre*w0+wetHeight(cx+dx,cz,centre)*w1+wetHeight(cx,cz+dz,centre)*w2+
                    wetHeight(cx+dx,cz+dz,centre)*w3);
                int deep=bed==0?WATER:blend(WATER,0x284f65,Math.clamp((63-(bed*2-66))*5,0,127));
                // No bed-depth shading at a grid boundary: transition wash comes from the coastline.
                land=blend(deep,SURF,rim?192:shoal?108:0);
                if(scale>=4 && wet>.60f && wet<.69f)land=blend(land,0xe0ddc3,120);
                if(ice>.13f){
                    land=blend(land,0xe1e9e3,Math.min(222,(int)(ice*270)));
                    if(detail>0 && ice>.6f && scale>=5 && (Math.floorMod(wx+stain(wx/4,wz/8)/4,27)<2 ||
                            Math.floorMod(wz+stain(wx/6,wz/3)/8,40)==0))
                        land=blend(land,0x79999d,55);
                    if(scale>=6 && Math.floorMod(u+2*v+gr/9,19)==0 && Math.floorMod(v+u/5,33)<12)
                        land=blend(land,0x426369,109);
                }
                if(rim && wet<.56f)land=blend(land,0x36545a,171);
                int pitch=scale<=5?10:Math.clamp(scale/2,11,23);
                if(ice<.24f&&scale>=4&&Math.floorMod(wave,pitch)==0
                    && Math.floorMod(u+v/3+stain(v,u)/3,29)<13)land=blend(land,shoal?0x476d71:0xb6c1af,115);
            }else{
                if(wet>.39f)land=blend(land,0xddc796,133);
                if(wet>.45f)land=blend(land,0x53695d,103);
                int q=heightCell(cx,cz,0);
                if(q!=0){
                    double offsetX=fx-.5,offsetZ=fz-.5;
                    double alt=height(cx,cz,offsetX,offsetZ);
                    double ex=height(cx,cz,offsetX+.26,offsetZ)-height(cx,cz,offsetX-.26,offsetZ);
                    double ez=height(cx,cz,offsetX,offsetZ+.26)-height(cx,cz,offsetX,offsetZ-.26);
                    double slope=Math.hypot(ex,ez);
                    double exposure=(ex*.70+ez*.54)/(9+slope);
                    int shadow=Math.clamp((int)Math.round(Math.max(0,exposure)*157),0,100);
                    int light=Math.clamp((int)Math.round(Math.max(0,-exposure)*152),0,100);
                    // Cool lee slopes, warm illuminated slopes. Heights alone drive the shadow.
                    land=blend(land,0x586371,shadow);
                    land=blend(land,0xf5ebd6,light);
                    if(k==4 && alt>82)land=blend(land,0xdfdcd1,Math.clamp((int)((alt-82)*4),0,90));
                    if(detail>0 && exposure>.28 && slope>4 && Math.floorMod(wx+2*wz+gr/6,13)<2)
                        land=blend(land,0x52535b,71);
                    int interval=detail==0?32:detail==1?16:8;
                    int level=(int)Math.round(alt/interval);
                    double line=Math.abs(alt-level*interval);
                    if(slope>1.3 && line<Math.clamp(slope/Math.max(3,scale)*1.24,.21,1.9)){
                        boolean major=Math.floorMod(level,4)==0;
                        land=blend(land,major?0x675341:0x71694e,major?149:86);
                    }
                }
                if(trees>.26f){
                    // Two broad washes and sparse speckle bind tree groups into a single forest mass.
                    int grove=stain(u*10/scale+73,v*10/scale+9);
                    int canopy=grove>4?0x426b56:0x94a077;
                    land=blend(land,canopy,Math.clamp((int)(trees*(57+Math.abs(grove))),0,152));
                    if(detail>0 && trees>.46f && (hash(wx/2,wz/2)&31)<3)
                        land=blend(land,grove>0?0x445d4e:0xb4bb91,57);
                    if(scale>=5 && (hash(u/2,v/3)&63)==0)tint-=14;
                }
            }
            if(scale>=5&&boundary<cut+.09)land=blend(land,INK,scale<9?111:170);
            if(original!=null&&original[cz*side+cx]==0){
                land=scale<=4||(u+v)%10<2?0x32786b:blend(land,0x8bb49b,135);
            }
            dot(out,x,y,shade(land,tint));
        }
        // Two orders of marks: chains read at regional zoom; individual canopies emerge close up.
        if(scale>=5)illustrate(out);
        return out;
    }

    private static int weighted(int a,int b,int c,int d,float wa,float wb,float wc,float wd){
        int p=PIGMENT[a],q=PIGMENT[b],r=PIGMENT[c],s=PIGMENT[d];
        // Recolour water samples to the inky beach wash for the land-side interpolation.
        if(wet(a))p=0xd4c09c;if(wet(b))q=0xd4c09c;if(wet(c))r=0xd4c09c;if(wet(d))s=0xd4c09c;
        int red=Math.round((p>>16)*wa+(q>>16)*wb+(r>>16)*wc+(s>>16)*wd);
        int green=Math.round(((p>>8)&255)*wa+((q>>8)&255)*wb+((r>>8)&255)*wc+((s>>8)&255)*wd);
        int blue=Math.round((p&255)*wa+(q&255)*wb+(r&255)*wc+(s&255)*wd);
        return red<<16|green<<8|blue;
    }

    private void illustrate(NativeImage img){
        for(int z=Math.max(0,top-2);z<Math.min(side,top+extent+2);z++)
            for(int x=Math.max(0,left-2);x<Math.min(side,left+extent+2);x++){
                int k=cell(x,z),seed=hash(x+151,z+79);
                int u=(x-left)*scale+scale/3+Math.floorMod(seed>>>9,Math.max(1,scale/3));
                int v=(z-top)*scale+scale*3/4+Math.floorMod(seed>>>19,Math.max(1,scale/4));
                if(wood(k)){
                    int count=(wood(cell(x-1,z))?1:0)+(wood(cell(x+1,z))?1:0)
                        +(wood(cell(x,z-1))?1:0)+(wood(cell(x,z+1))?1:0);
                    // Openings stay open; clear peripheral glades have a gentler tree line.
                    int density=stain(x*7+69,z*7+11)+count*8;
                    int group=hash(x/2+41,z/2+82);
                    boolean anchor=x%2==(group&1)&&z%2==((group>>>1)&1);
                    boolean elder=anchor && count>=2 && density>17;
                    boolean young=scale>=13 && (seed&31)<(count>=3?4:2) && density>15;
                    if(elder||young){
                        int q=Math.max(3,Math.min(31,scale*((elder?10:6)+(seed&3))/15));
                        u+=(seed&3)*scale/9-scale/6;
                        v+=((seed>>>4)&3)*scale/8-scale/6;
                        if(elder && scale>=10){
                            tree(img,u-q/2,v-q/8,Math.max(3,q*3/4),k,seed>>>5,0x637052);
                            tree(img,u+q*7/15,v-q/5,Math.max(3,q*3/4),k,seed>>>11,0x525f45);
                        }
                        tree(img,u,v,q,k,seed,0x304c39);
                        if(elder&&scale>=17 && (seed&4)!=0)
                            tree(img,u+q/4,v+q/3,Math.max(3,q*4/7),k,seed>>>13,0x485c43);
                    }
                }
                int peak=heightCell(x,z,0);
                if(k!=0&&!wet(k)&&peak>=72){
                    int nx=heightCell(x-1,z,peak),ex=heightCell(x+1,z,peak),nz=heightCell(x,z-1,peak),ez=heightCell(x,z+1,peak);
                    boolean alongX=peak-Math.max(nz,ez)>=2 && Math.abs(ex-nx)<6;
                    boolean alongZ=peak-Math.max(nx,ex)>=2 && Math.abs(ez-nz)<6;
                    boolean brow=k==4 && peak>=Math.min(Math.max(nx,ex),Math.max(nz,ez))+1;
                    if((alongX||alongZ||brow)&&(!wood(k)||peak>91)&&(seed&3)!=(scale<10?0:3)){
                        int q=Math.max(3,Math.min(31,scale*(8+(seed&3))/13));
                        int t=alongX||brow?q:Math.max(3,q*2/3);
                        stroke(img,u-t,v,u-q/4,v-q*2/3,0x4d574b,false);
                        stroke(img,u-q/4,v-q*2/3,u+1,v-q,0x4d574b,false);
                        stroke(img,u+1,v-q,u+t,v,0x4d574b,false);
                        for(int i=2;i<t;i+=Math.max(2,q/6))
                            stroke(img,u+i/3,v-q+i,u+i,v-i/3,0x707460,false);
                        if(scale>=11){
                            stroke(img,u-q/4,v-q*2/3,u-1,v-q+2,0xece0bd,false);
                            stroke(img,u+q/4,v-q/7,u+t+q/3,v+q/6,0x88816a,false);
                        }
                    }
                }
                if(k==7 && scale>=13 && (seed&7)<2){
                    stroke(img,u-2,v,u-3,v-4,0x607960,false);
                    stroke(img,u,v,u+2,v-5,0x607960,false);
                    stroke(img,u+2,v,u+4,v-3,0x607960,false);
                }
            }
    }

    private void tree(NativeImage img,int x,int y,int q,int kind,int seed,int colour){
        stroke(img,x,y,x,y-q,colour,true);
        if(kind==2 && (seed&1)==0){
            stroke(img,x-q/3,y-q/3,x-q/4,y-q*3/4,colour,true);
            stroke(img,x-q/4,y-q*3/4,x,y-q,colour,true);
            stroke(img,x,y-q,x+q/3,y-q*3/4,colour,true);
            stroke(img,x+q/3,y-q*3/4,x+q/4,y-q/3,colour,true);
            stroke(img,x+q/4,y-q/3,x-q/3,y-q/3,colour,true);
            return;
        }
        for(int n=Math.max(1,q/4);n<q;n+=Math.max(2,q/4)){
            int a=Math.max(1,n/((seed&2)==0?3:4)), b=Math.max(1,n/((seed&4)==0?3:4));
            stroke(img,x,y-q+n-2,x-a,y-q+n+1,colour,true);
            stroke(img,x,y-q+n-2,x+b,y-q+n,colour,true);
            if(q>11)stroke(img,x-1,y-q+n-3,x-a,y-q+n-1,0xd6d0a6,true);
        }
    }

    // Unlike the UI stroke, a paper stroke may never enter an unowned/incorrect map tile.
    private void stroke(NativeImage img,int x,int z,int tx,int tz,int c,boolean tree){
        int dx=Math.abs(tx-x),dz=-Math.abs(tz-z),sx=x<tx?1:-1,sz=z<tz?1:-1,e=dx+dz;
        while(true){
            if(x>=0&&z>=0&&x<img.getWidth()&&z<img.getHeight()){
                int k=cell(left+x/scale,top+z/scale);
                if(tree?wood(k):k!=0&&!wet(k))dot(img,x,z,c);
            }
            if(x==tx&&z==tz)return;
            int p=e*2;
            if(p>=dz){e+=dz;x+=sx;}
            if(p<=dx){e+=dx;z+=sz;}
        }
    }

    private static int blend(int base,int tint,int ratio){
        int iq=255-ratio;
        return (((base>>16)*iq+(tint>>16)*ratio)/255)<<16 |
            ((((base>>8)&255)*iq+((tint>>8)&255)*ratio)/255)<<8 |
            (((base&255)*iq+(tint&255)*ratio)/255);
    }

    /** Same surveyed cells, but with crisp edges and texture cues instead of pigment. */
    NativeImage drawHighContrast(int startX,int startZ,int span,int density){
        if(span<=0 || span>side || startX<0 || startZ<0 || startX>side-span || startZ>side-span
                || density<=0 || density>MAX_PIXELS/span)
            throw new IllegalArgumentException("Invalid chart viewport");
        int size=span*density;
        var image=new NativeImage(size,size,false);
        for(int y=0;y<size;y++)for(int x=0;x<size;x++)
            dot(image,x,y,contrastInk(startX*density+x,startZ*density+y,density));
        return image;
    }

    private int cell(int x,int z){
        return x<0 || z<0 || x>=side || z>=side?0:terrain[z*side+x];
    }

    private boolean added(int x,int z){
        return original!=null && x>=0 && z>=0 && x<side && z<side
            && terrain[z*side+x]!=0 && original[z*side+x]==0;
    }

    private int contrastInk(int u,int v,int density){
        int x=u/density,z=v/density,k=cell(x,z);
        // Unknowns are a muted, dark, reverse hatch. It remains visible at whole-sheet zoom.
        if(k==0)return Math.floorMod(u-v,10)<2?0x4d4d4d:0x303030;
        int dx=u%density,dz=v%density;
        int l=cell(x-1,z),r=cell(x+1,z),t=cell(x,z-1),b=cell(x,z+1);
        int stroke=density>=8?2:1;
        boolean west=dx<stroke,east=dx>=density-stroke,north=dz<stroke,south=dz>=density-stroke;
        boolean margin=west && l==0 || east && r==0 || north && t==0 || south && b==0;
        if(margin && density>2)return 0x6a6a6a;
        if(added(x,z)){
            // Dark paired forward strokes on pale paper: distinguish new trace content
            // from both solid known land and the darker, opposite unknown hatch in grayscale.
            int phase=Math.floorMod(u+v,12);
            if(phase<2 || phase==4)return 0x424242;
            if(density>=4 && (west && !added(x-1,z) || east && !added(x+1,z)
                    || north && !added(x,z-1) || south && !added(x,z+1)))return 0x737373;
            return 0xf3f3f3;
        }
        // Draw ordinary terrain contours on one side of the border, not twice.
        if(density>=4 && (west && l!=k || north && t!=k))return 0x888888;
        int rgb=CONTRAST_WASHES[k];
        if(density<8)return rgb;
        int x12=u%12,z12=v%12;
        boolean texture=switch(k){
            case 2 -> x12<=1 && z12<=4; // deciduous: vertical ticks
            case 3 -> z12<=1 && (u+6*(v/12))%12<8; // water: broken horizontal lines
            case 4 -> (u+v)%13<=1; // ridge: longer diagonal
            case 5 -> x12==6 && z12==6; // snow: single flecks
            case 6 -> x12<4 && z12==4; // sand: short dashes
            case 7 -> (x12==5 && z12>=3 && z12<=7) || (z12==5 && x12>=3 && x12<=7); // wetland: crosses
            case 8 -> (x12==4 || x12==6) && z12<=3; // conifers: paired strokes
            case 9 -> Math.abs(x12-z12)==1 && z12<=5; // ice: short diagonal fracture
            default -> false;
        };
        return texture?shade(rgb,-45):rgb;
    }

    private static int shade(int colour,int amount){
        int r=Math.clamp((colour>>>16)+amount,0,255);
        int g=Math.clamp(((colour>>>8)&255)+amount,0,255);
        int b=Math.clamp((colour&255)+amount,0,255);
        return (r<<16)|(g<<8)|b;
    }

    private static void dot(NativeImage img,int x,int y,int rgb) {
        img.setPixelRGBA(x,y,0xff000000|(rgb&255)<<16|(rgb&0xff00)|rgb>>16);
    }
}
