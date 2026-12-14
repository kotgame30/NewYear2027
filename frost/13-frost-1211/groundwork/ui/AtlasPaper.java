package groundwork;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Local ink and paper texture made from only the cells sent to this reader. */
final class AtlasPaper implements AutoCloseable {
    private static final int SCALE=8, SIZE=128*SCALE;
    private static final int[] COLOURS={0xe0c895,0xb7bd78,0x829e64,0x609da3,0xbaaa8b,
        0xdce0cc,0xe3c178,0x799778,0xa0b29c};
    private final ResourceLocation texture;

    AtlasPaper(byte[] cells) {
        var paper = new NativeImage(SIZE,SIZE,false);
        for(int y=0;y<SIZE;y++)for(int x=0;x<SIZE;x++){
            int h=noise(x,y);
            int i=cell(cells,x,y);
            int value=COLOURS[i];
            int shade=(h&7)-4 + ((noise(x/6,y/5)&7)-4)/2;
            if(i==0){
                if(x%32==0 || y%32==0)shade-=12;
                if((x%32==0 && (y+2)%32<5) || (y%32==0 && (x+2)%32<5))shade-=22;
                if((h&255)==0)shade-=20;
            }else{
                int a=cell(cells,x-1,y), b=cell(cells,x,y-1);
                int c=cell(cells,x+1,y), d=cell(cells,x,y+1);
                if(a==0 || b==0 || c==0 || d==0) value=0x9c7951;
                else if((i==3)!=(a==3) || (i==3)!=(b==3))value=0x47787d;
                else if(i!=a || i!=b)shade-=9;
                else if((h&31)==0)shade-=12;
            }
            dot(paper,x,y,value+shade*0x010101);
        }
        // Sparse woodcut symbols leave paths and the coloured pin heads legible.
        for(int z=0;z<128;z++)for(int x=0;x<128;x++){
            int kind=cells[z*128+x];
            if(kind==0)continue;
            int h=noise(x+11,z+31);
            int px=x*SCALE+3+((h>>>3)&1), py=z*SCALE+3+((h>>>7)&1);
            switch(kind){
                case 2,8 -> {
                    if((h&3)!=0)tree(paper,px,py,kind==8);
                }
                case 3 -> {
                    if((h&1)==0)line(paper,px-2,py,4,0xb0d4c9);
                    line(paper,px+1,py+1,2,0x55858d);
                }
                case 4 -> {
                    for(int j=0;j<4;j++){
                        line(paper,px-j,py-2+j,j*2+1,0x766e5b);
                        if(j>=1)line(paper,px-j+1,py-2+j,j,0xd4c59f);
                    }
                    line(paper,px-1,py-1,3,0xf7eccb);
                }
                case 1,5,7 -> {
                    if((h&3)==0) {
                        int ink=kind==1?0x809750:kind==5?0x9baea6:0x516e4c;
                        line(paper,px-1,py,2,ink);
                        dot(paper,px+1,py-1,ink);
                    }
                }
            }
        }
        texture=Minecraft.getInstance().getTextureManager().register("frost_atlas",new DynamicTexture(paper));
    }

    private static int noise(int x,int y) {
        int n=(x*1274126177)^(y*1103515245);
        n=(n^(n>>>16))*0x7feb352d;
        return n^(n>>>15);
    }
    private static int cell(byte[] cells,int x,int y) {
        // Slightly irregular tile edges. A missing cell never samples undiscovered biome data.
        int u=x+((noise(x/3,y/4)&3)-1), v=y+((noise(y/3,x/4)&3)-1);
        return cells[(Math.clamp(v,0,SIZE-1)/SCALE)*128+Math.clamp(u,0,SIZE-1)/SCALE];
    }
    private static void tree(NativeImage img,int x,int y,boolean pine) {
        int ink=pine?0x304f49:0x3e613b;
        int light=pine?0x638976:0x648551;
        dot(img,x,y+2,0x594734);
        dot(img,x,y-3,ink);
        line(img,x-1,y-2,3,ink);
        line(img,x-1,y-1,3,ink);
        line(img,x-2,y,5,ink);
        line(img,x-2,y+1,5,ink);
        line(img,x-1,y-1,2,light);
        line(img,x-1,y,2,light);
        if(pine)dot(img,x,y-2,0xdce0cc);
    }
    private static void line(NativeImage img,int x,int y,int length,int rgb){
        for(int i=0;i<length;i++)dot(img,x+i,y,rgb);
    }
    private static void dot(NativeImage img,int x,int y,int rgb) {
        img.setPixelRGBA(x,y,0xff000000|(rgb&255)<<16|(rgb&0xff00)|rgb>>16);
    }
    void render(GuiGraphics g,int x,int y,int pixels,int startX,int startZ,int cells) {
        g.blit(texture,x,y,pixels,pixels,(float)(startX*SCALE),(float)(startZ*SCALE),
            cells*SCALE,cells*SCALE,SIZE,SIZE);
    }
    public void close() { Minecraft.getInstance().getTextureManager().release(texture); }
}
