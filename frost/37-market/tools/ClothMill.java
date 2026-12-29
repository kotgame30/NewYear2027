import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Random;
import javax.imageio.ImageIO;

/** Greyscale material samples for coloured wooden miniatures. Four tiles per row.
 * Local face UVs travel with each limb. Run in the 37-market directory. */
public final class ClothMill {
    static final Random r=new Random(231229L);
    static final BufferedImage sheet=new BufferedImage(256,128,BufferedImage.TYPE_INT_ARGB);
    static int tile;
    static void dot(int x,int y,int c){
        c=Math.clamp(c,0,255);
        sheet.setRGB((tile%4)*64+(x&63),(tile/4)*64+(y&63),0xff000000|c*0x010101);
    }
    static void wash(int id,int base,int span){
        tile=id;
        for(int y=0;y<64;y++)for(int x=0;x<64;x++)dot(x,y,base+r.nextInt(span));
    }
    static int pick(){return r.nextInt(64);}
    static void twill(){
        wash(1,235,16);
        for(int y=0;y<64;y++)for(int x=0;x<64;x++){
            int stitch=(y+((x/8)%2==0?x:7-x))&7;
            if(stitch==2)dot(x,y,217+r.nextInt(16));
            else if(stitch==4)dot(x,y,244+r.nextInt(12));
        }
    }
    static void fur(){
        wash(2,234,14);
        for(int i=0;i<227;i++){
            int x=pick(),y=pick(),n=r.nextInt(2,7);
            int tone=r.nextInt(4)==0?255:r.nextInt(197,235);
            for(int j=0;j<n;j++){
                dot(x,y+j,tone+j*2);
                if(n>=4&&j<n/2)dot(x-1,y+j,Math.min(255,tone+8));
                if(j==3&&x%2==0)x++;
            }
        }
    }
    static void leather(){
        wash(3,235,16);
        for(int i=0;i<97;i++){
            int x=pick(),y=pick();
            dot(x,y,206);dot(x,y-1,252);
            if(i%4==0)for(int j=0;j<r.nextInt(2,6);j++)dot(x+j,y-(j/2),217+j*7);
        }
    }
    static void steel(){
        wash(4,239,14);
        for(int i=0;i<72;i++){
            int x=pick(),y=pick(),n=r.nextInt(2,15);
            for(int j=0;j<n;j++)dot(x+j,y,(i&1)==0?255:226);
        }
        for(int i=0;i<19;i++){
            int x=pick(),y=pick();
            dot(x,y,196);dot(x,y+1,254);
            if(i%5==1)for(int j=1;j<5;j++)dot(x+j,y-j/2,217);
        }
    }
    static void wool(){
        wash(5,234,16);
        for(int y=0;y<64;y++)for(int x=0;x<64;x+=4){
            dot(x,y,211+r.nextInt(15));
            dot(x+(y%3==0?1:2),y,255);
        }
    }
    static void grain(){
        wash(6,231,20);
        for(int i=0;i<108;i++){
            int x=pick(),y=pick(),n=r.nextInt(8,41);
            for(int j=0;j<n;j++){
                if(j%8==0&&r.nextBoolean())y++;
                dot(x+j,y,i%3==0?253:211+(int)(15*Math.cos(j*.281)));
            }
        }
    }
    static void linen(){
        wash(7,244,12);
        for(int j=1;j<64;j+=3)for(int i=0;i<64;i++){
            dot(j,i,235+r.nextInt(14));if((i&1)==0)dot(i,j,235+r.nextInt(15));
        }
    }
    public static void main(String[] args)throws Exception{
        wash(0,255,1);twill();fur();leather();steel();wool();grain();linen();
        var p=Path.of("resources/assets/frostmarket/textures/entity/workshop.png");
        Files.createDirectories(p.getParent());ImageIO.write(sheet,"png",p.toFile());
    }
}
