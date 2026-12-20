package groundwork;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** An inked chart generated solely from this book's surveyed cells. */
final class AtlasPaper implements AutoCloseable {
    private static final int[] WASHES = {
        0xe9d2a3,0xbec589,0x93af7e,0x619caa,0xc0ad91,0xe4e9dc,0xe0bb76,0x8ca78f,0xa0bca7
    };
    private static final int MAX_PIXELS = 1024;
    private static final byte[] GRAIN = grain();
    private final byte[] terrain,original;
    private final int side;
    private ResourceLocation texture;
    private int left, top, extent, scale;

    AtlasPaper(byte[] cells) { this(cells,null); }

    AtlasPaper(byte[] cells,byte[] before) {
        original=before;
        terrain = cells;
        side = (int)Math.sqrt(cells.length);
        if (side == 0 || side * side != cells.length) throw new IllegalArgumentException("Invalid chart size");
    }

    // One cached sheet, with a margin so ordinary panning only changes blit coordinates.
    void render(GuiGraphics g, int x, int y, int pixels, int startX, int startZ, int cells) {
        int resolution = Math.clamp(Math.min(704, pixels * 2) / cells, 2, 64);
        if (texture == null || scale != resolution || startX < left || startZ < top
                || startX + cells > left + extent || startZ + cells > top + extent) {
            close();
            scale = resolution;
            extent = Math.min(side, Math.min(MAX_PIXELS / scale, cells + cells / 2));
            left = Math.clamp(startX - (extent - cells) / 2, 0, side - extent);
            top = Math.clamp(startZ - (extent - cells) / 2, 0, side - extent);
            var sheet = new DynamicTexture(drawSheet());
            texture = Minecraft.getInstance().getTextureManager().register("frost_atlas", sheet);
        }
        g.blit(texture, x, y, pixels, pixels, (float)((startX-left)*scale), (float)((startZ-top)*scale),
                cells*scale, cells*scale, extent*scale, extent*scale);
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

    private byte symbol(int u, int v) {
        int width=side*scale;
        if (u<0 || v<0 || u>=width || v>=width) return 0;
        if (scale<6) return terrain[(v/scale)*side+u/scale];
        // Jitter stays local. Only the book is sampled, never client chunks or a different atlas.
        int x=Math.clamp(u+stain(u,v)*scale/256,0,width-1);
        int y=Math.clamp(v+stain(v+71,u)*scale/256,0,width-1);
        int dx=2*(x%scale)+1-scale, dy=2*(y%scale)+1-scale;
        int n=(y/scale)*side+x/scale;
        if (Math.abs(dx)+Math.abs(dy)>scale*3/2) {
            int a=n+Integer.signum(dx), b=n+Integer.signum(dy)*side;
            if (a>=0 && a<terrain.length && b>=0 && b<terrain.length && a/side==n/side
                    && terrain[a]==terrain[b]) return terrain[a];
        }
        return terrain[n];
    }

    private NativeImage drawSheet() {
        int size=extent*scale, halo=Math.max(2,scale/7), stride=size+2*halo;
        int x0=left*scale, y0=top*scale;
        byte[] ink=new byte[stride*stride];
        for (int i=0,y=-halo;y<size+halo;y++) for (int x=-halo;x<size+halo;x++)
            ink[i++]=symbol(x+x0,y+y0);
        var sheet=new NativeImage(size,size,false);
        int grid=scale;
        while (grid<56) grid*=2;
        for (int y=0;y<size;y++) for (int x=0;x<size;x++) {
            int u=x0+x, v=y0+y, h=hash(u,v), i=(y+halo)*stride+x+halo;
            int k=ink[i], rgb=WASHES[k];
            int shade=stain(u,v)/5+(h&7)-4;
            if (k==0) {
                // The sheet is normally sampled at half size. Single-pixel rules can disappear entirely.
                int dx=(u+grid/2)%grid-grid/2, dy=(v+grid/2)%grid-grid/2;
                dx=dx<0 ? -dx-1 : dx;
                dy=dy<0 ? -dy-1 : dy;
                if (dx==0 || dy==0) shade-=Math.max(dx,dy)<6 ? 34 : 13;
                if ((dx==2 || dx==3) && (dy==2 || dy==3)) shade-=22;
                if ((h&511)==0) shade-=21;
                if (ink[i-halo]!=0 || ink[i+halo]!=0 || ink[i-halo*stride]!=0 || ink[i+halo*stride]!=0)
                    rgb=0xceb17b;
            } else {
                int l=ink[i-1], r=ink[i+1], t=ink[i-stride], b=ink[i+stride];
                if (l==0 || r==0 || t==0 || b==0) rgb=0x775332;
                else if (k==3) {
                    if (l!=k || r!=k || t!=k || b!=k) rgb=0x2d6271;
                    else if (ink[i-halo]!=k || ink[i+halo]!=k || ink[i-halo*stride]!=k || ink[i+halo*stride]!=k)
                        rgb=0xa9d0ca;
                } else if (l!=k || t!=k) shade-=17;
            }
            if(original!=null && k!=0){
                int cell=(v/scale)*side+u/scale;
                if(original[cell]==0 && terrain[cell]!=0){
                    // Turquoise crosshatching on tracing paper belongs to the preview only.
                    if(scale<=4 || (u+v)%10<3)rgb=0x218f87;
                    else rgb=((rgb & 0xfefefe)>>>1)+0x4c766b;
                }
            }
            dot(sheet,x,y,rgb+shade*0x010101);
        }
        if (scale>=8) {
            for (int y=0;y<extent;y++) for (int x=0;x<extent;x++) {
                int kind=terrain[(y+top)*side+x+left];
                if (kind!=0) decorate(sheet,x,y,kind,hash(x+left+11,y+top+31));
            }
        }
        return sheet;
    }

    // Small blocks of hand-cut ink. Digits index the individual woodcut's palette.
    private record Stamp(int[] palette, String... rows) {}
    private static final Stamp PINE = new Stamp(new int[]{0,0x254942,0x4d7862,0xedf2df,0x704831},
            "     1     ",
            "    31     ",
            "    321    ",
            "   33211   ",
            "  3322111  ",
            "    121    ",
            "   33211   ",
            "  3322211  ",
            "  22111111 ",
            "   32211   ",
            "  3322211  ",
            " 332221111 ",
            "22111111111",
            "     4     ",
            "    44     ");
    private static final Stamp TREE = new Stamp(new int[]{0,0x354f33,0x6a8c4c,0xbbc883,0x664635},
            "   111   ",
            "  13321  ",
            " 1333221 ",
            " 1322221 ",
            "133222211",
            "132222121",
            "122424211",
            " 1124411 ",
            "   141   ",
            "    4    ",
            "   441   ");
    private static final Stamp PEAK = new Stamp(new int[]{0,0x554539,0xd3be95,0xfff9df,0x80695d},
            "        1        ",
            "       131       ",
            "      13341      ",
            "     133341      ",
            "     1333441     ",
            "    133233441    ",
            "   1322234441    ",
            "  132212414441   ",
            "  1221244414141  ",
            " 122124144141411 ",
            "12122441414444441");
    private static final Stamp WAVES = new Stamp(new int[]{0,0xbde2da,0x407b86},
            "  11      11 ", "11  11  11  1", "      11     ", "   22   22   ");
    private static final Stamp GRASS = new Stamp(new int[]{0,0x647740,0xe5df96,0x9ca85f},
            "      2    ",
            "     21    ",
            " 2  31   2 ",
            " 31 11  13 ",
            "  1311 13  ",
            "   1111  33",
            "33         ");
    private static final Stamp REEDS = new Stamp(new int[]{0,0x44583e,0x77583e,0xc0d0a6},
            "    2      ",
            "    2  2   ",
            "    1  2   ",
            " 1  1  1   ",
            "  1 1 11 1 ",
            "   1111 1  ",
            "    1111   ",
            "3333    333",
            "    333    ");
    private static final Stamp DUNE = new Stamp(new int[]{0,0xb08757},
            "   111  ", "111   11");
    private static final Stamp DRIFT = new Stamp(new int[]{0,0x94ada6,0xfffdf1},
            "  22222  ", " 1111  22");

    private void decorate(NativeImage img,int cx,int cy,int kind,int h) {
        Stamp mark=switch(kind) {
            case 2 -> TREE;
            case 3 -> WAVES;
            case 4 -> PEAK;
            case 5 -> DRIFT;
            case 6 -> DUNE;
            case 7 -> REEDS;
            case 8 -> PINE;
            default -> GRASS;
        };
        int frequency=switch(kind) { case 2,8 -> 6; case 4 -> 5; default -> 3; };
        if ((h&7)>=frequency) return;
        int w=mark.rows[0].length(), height=mark.rows.length;
        int length=Math.max(5,scale*(16+((h>>>5)&7))/28);
        int widthPx=Math.max(1,w*length/Math.max(w,height));
        int heightPx=Math.max(1,height*length/Math.max(w,height));
        int x0=cx*scale+((scale-widthPx)*(4+((h>>>12)&7)))/14;
        int y0=cy*scale+((scale-heightPx)*(4+((h>>>24)&7)))/14;
        for (int y=0;y<heightPx;y++) for (int x=0;x<widthPx;x++) {
            int i=mark.rows[(y*height+height/2)/heightPx].charAt((x*w+w/2)/widthPx)-'0';
            if (i>0) dot(img,x0+x,y0+y,mark.palette[i]);
        }
    }

    private static void dot(NativeImage img,int x,int y,int rgb) {
        img.setPixelRGBA(x,y,0xff000000|(rgb&255)<<16|(rgb&0xff00)|rgb>>16);
    }
}
