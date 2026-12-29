import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;
import java.util.Random;

/** Hand-cut reversing die. No system font or external image needed. Run from frost/37-market. */
public class RejectArt {
    private static final String[] glyphs={
        "11111.10000.10000.11110.10001.10001.11110",
        "11110.10001.10001.11110.10000.10000.10000",
        "01110.10001.10001.11111.10001.10001.10001",
        "10001.10010.10100.11000.10100.10010.10001"};
    public static void main(String[] args)throws Exception{
        BufferedImage im=new BufferedImage(64,32,BufferedImage.TYPE_INT_ARGB);
        Random r=new Random(249);
        for(int y=0;y<32;y++)for(int x=0;x<64;x++){
            int u=Math.min(x,63-x),v=Math.min(y,31-y),edge=Math.min(u,v);
            if(edge<1||u+v<5)continue;
            int k=(x-7)/13,i=(x-7)%13;
            boolean text=y>=9&&y<=22&&i>=0&&i<10&&k<4&&glyphs[k].charAt(((y-9)/2)*6+i/2)=='1';
            boolean border=edge==3||edge==4||u+v==8;
            int c=(text||border)?(r.nextInt(7)==0?0xffab2715:0xff7f1f16):edge==1?0xff531e19:0xfffcd799;
            if((edge<=4&&r.nextInt(17)==0)||r.nextInt(173)==0)c=0x44e87243;
            im.setRGB(x,y,c);
        }
        var file=new File("resources/assets/frostmarket/textures/entity/rejected.png");
        file.getParentFile().mkdirs();
        ImageIO.write(im,"png",file);
    }
}
