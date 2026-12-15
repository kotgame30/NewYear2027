
package northatlas;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** An original full-colour engraved chart; no tiles or code borrowed from other mods. */
final class MapArt implements AutoCloseable {
    private static final int GRID=AtlasData.FINE, C=3, EDGE=GRID*C;
    private static final int[] TONE={0,0x6799b3,0x9bc4d1,0x749681,0xdbe7e4,0xa7aeb7,0xb28459,0xb4c7b5};
    private static final int[] OLD={0,0x90b5c5,0xa5bcac,0xd7e3de,0xc0c9d2};
    private final ResourceLocation texture;
    MapArt(AtlasPackets.View view){
        NativeImage picture=new NativeImage(EDGE,EDGE,false);
        byte[] detail=view.detail(),cells=view.cells();
        for(int z=0;z<GRID;z++)for(int x=0;x<GRID;x++){
            int i=(z*GRID+x)*2, kind=detail[i]&255, h=detail[i+1]&255, coarse=(cells[z/4*AtlasData.SIZE+x/4]&255)/8;
            boolean fog=kind==0&&coarse==0;
            int color;
            int seed=(x*73428767)^(z*912931);seed^=seed>>>13;
            if(fog)color=0x465466;
            else if(kind==0||kind>=TONE.length)color=OLD[Math.clamp(coarse,1,4)];
            else {
                int w=height(detail,x-1,z,h), n=height(detail,x,z-1,h);
                int terrain=kind==1||kind==2?0:Math.clamp((h-w)*2+(h-n)*2,-27,23);
                int contour=(kind!=1&&kind!=2&&h>=107&&(h/9!=n/9||h/9!=w/9)&&Math.max(Math.abs(h-n),Math.abs(h-w))>=2)?-14:0;
                color=tone(TONE[kind],terrain+contour+(seed&3)-1);
            }
            boolean edge=fog&&(shown(detail,cells,x+1,z)||shown(detail,cells,x-1,z)||shown(detail,cells,x,z+1)||shown(detail,cells,x,z-1));
            for(int j=0;j<C;j++)for(int k=0;k<C;k++){
                int a=x*C+k,b=z*C+j, shade=((seed>>>((j+k)%13))&3)-1;
                if(fog)shade+=(a+b)%15==0?6:((a+b+1)%15==0?3:0);
                if(edge)shade-=12;
                if(kind==1||kind==2){if((seed&7)==1&&j==2&&k<3)shade+=kind==1?24:12;}
                if(kind==6&&j==1&&k==2)shade+=15;
                plot(picture,a,b,tone(color,shade));
            }
        }
        // Tree stamps and hachures follow observed canopy and slopes; only mark already surveyed ground.
        for(int z=2;z<GRID-2;z++)for(int x=2;x<GRID-2;x++){
            int i=(z*GRID+x)*2, k=detail[i]&255,h=detail[i+1]&255;
            int hash=Integer.rotateLeft(x*0x27d4eb2d,11)^(z*0x19660d);hash^=hash>>>15;
            int a=x*C+2,b=z*C+2;
            if(k==3&&(hash&7)<=2 && detail[i-GRID*2]!=0){
                stamp(picture,a,b-3,0x518372,new String[]{"..x..",".xxx.","..x..","xxxxx",".xxx.","..x.."});
                stamp(picture,a,b-3,0x96bba8,new String[]{"..x..",".x...",".....","x...."});
            }else if((k==4||k==5)&&h>=133&&Math.abs(h-height(detail,x,z-1,h))>=3&&(hash&15)==3&&detail[i-GRID*2]!=0){
                stamp(picture,a,b-2,0x838e9f,new String[]{"...x...","..x.x..",".x...x.","x.....x","..x.x.."});
                stamp(picture,a,b-2,0xf6f5eb,new String[]{"...x...","..xx...","..x...."});
            }
        }
        var dyn=new DynamicTexture(picture);dyn.setFilter(false,false);
        texture=Minecraft.getInstance().getTextureManager().register("northern_atlas_chart",dyn);
    }
    private static boolean shown(byte[] d,byte[] old,int x,int z){
        return x>=0&&z>=0&&x<GRID&&z<GRID&&(d[(z*GRID+x)*2]!=0||old[z/4*AtlasData.SIZE+x/4]!=0);
    }
    private static int height(byte[] d,int x,int z,int other){
        if(x<0||z<0||x>=GRID||z>=GRID)return other;
        int i=(z*GRID+x)*2;return d[i]==0?other:d[i+1]&255;
    }
    static int tone(int rgb,int n){
        return (Math.clamp((rgb>>16&255)+n,0,255)<<16)|(Math.clamp((rgb>>8&255)+n,0,255)<<8)|Math.clamp((rgb&255)+n,0,255);
    }
    private static void plot(NativeImage img,int x,int y,int c){
        if(x>=0&&y>=0&&x<EDGE&&y<EDGE)img.setPixelRGBA(x,y,0xff000000|(c&255)<<16|(c&0xff00)|c>>16);
    }
    private static void stamp(NativeImage im,int x,int z,int c,String[] art){
        for(int j=0;j<art.length;j++)for(int i=0;i<art[j].length();i++)if(art[j].charAt(i)=='x')plot(im,x+i-art[j].length()/2,z+j,c);
    }
    void render(GuiGraphics g,int x,int y,int size,double ux,double uz,double span){
        g.blit(texture,x,y,size,size,(float)(ux*(4*C)),(float)(uz*(4*C)),(int)(span*(4*C)),(int)(span*(4*C)),EDGE,EDGE);
    }
    @Override public void close(){Minecraft.getInstance().getTextureManager().release(texture);}
}
