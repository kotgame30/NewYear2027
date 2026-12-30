import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Random;
import javax.imageio.ImageIO;

/** Draw the original changeable shelf and folded waybill over the existing road frame. */
public class CounterArt {
    static BufferedImage img=new BufferedImage(400,246,BufferedImage.TYPE_INT_ARGB);
    static Graphics2D g=img.createGraphics();
    static Random grain=new Random(2812);
    static void rect(int x,int y,int w,int h,int color){
        g.setColor(new Color(color));g.fillRect(x,y,w,h);
    }
    static void bevel(int x,int y,int w,int h,int face,int hi,int lo){
        rect(x,y,w,h,lo);rect(x,y,w-1,h-1,hi);rect(x+1,y+1,w-2,h-2,face);
    }
    static void hinge(int x,int y){
        bevel(x,y,11,5,0x3c4651,0x959b99,0x161b21);
        rect(x+2,y+2,1,1,0xe3cb9c);rect(x+8,y+2,1,1,0xe3cb9c);
    }
    static void lamp(int x,int y){
        bevel(x,y,7,23,0xcb3628,0x4a2a27,0x120e13);rect(x+1,y+1,5,5,0xe69438);rect(x+1,y+16,5,4,0xd3cdb3);
        for(int i=1;i<20;i+=2)rect(x+1,y+i,5,1,i<6?0xffdb72:i<16?0xff7450:0xf9ead5);
        rect(x+2,y+2,1,12,0xffbb75);rect(x+1,y+14,5,1,0x4d2826);
    }
    public static void main(String[] args)throws Exception{
        rect(12,39,376,177,0x221f23);
        bevel(13,40,374,174,0x39393b,0x706858,0x130f12);
        // Struts and a rear window, then a rubber-lined bed with a pair of ratchet straps.
        bevel(17,41,147,138,0x141920,0x88877b,0x101018);
        bevel(20,43,141,56,0x324a52,0x070e14,0x75634d);
        for(int row=0;row<7;row++)rect(22,52+row*6,137,1,0x3e555a);
        for(int x=24;x<157;x+=6){
            int h=grain.nextInt(9)+6;
            for(int y=0;y<h;y++)rect(x-y/4,95-h+y,1+(y/4)*2,1,y%5==1?0x536667:0x21343c);
        }
        for(int k=0;k<41;k++)rect(24+grain.nextInt(130),60+grain.nextInt(26),1,1,0x94b1b5);
        rect(21,45,138,12,0x172933);
        for(int x:new int[]{21,149}){
            bevel(x,61,10,37,0x2b3038,0x565960,0x0d1219);
            bevel(x+2,65,6,24,0x70462c,0x906749,0x231d1c);
            rect(x+3,67,4,20,0xd99e51);rect(x+4,67,2,20,0xffe6a1);
        }
        rect(32,98,118,3,0x6d4c38);
        rect(30,99,120,1,0xce9661);rect(69,99,40,1,0xffda8d);
        for(int j=0;j<2;j++){
            bevel(19,103+j*36,142,36,0x3a2925,0x94684a,0x0e1219);
            for(int k=0;k<3;k++){
                int x=22+46*k, y=104+j*36;
                bevel(x,y,44,34,0x2b2426,0xc3a17a,0x241919);
                bevel(x+2,y+1,40,32,0x4e3f36,0x241918,0xad8150);
            }
            rect(18,138+j*36,145,2,0x613927);
        }
        bevel(15,178,150,33,0x22272d,0x726f63,0x10141b);
        for(int x=21;x<160;x+=4)rect(x,181,1,27,0x383c40);
        lamp(14,183);lamp(158,183);
        for(int x:new int[]{41,123})hinge(x,207);
        // Fold-down worktop, rim, brass rivets and a single tear-off leaf.
        bevel(166,40,220,174,0x64442d,0x978e7e,0x11151c);
        for(int y=43;y<212;y+=4)rect(168,y,216,1,0x835738);
        for(int y=48;y<211;y+=35)hinge(163,y);
        bevel(178,45,206,168,0xa37e50,0x201e1c,0x251e1a);
        rect(177,43,205,169,0xffe6b7);
        for(int i=0;i<1800;i++)rect(178+grain.nextInt(202),44+grain.nextInt(167),1,1,i%3==0?0xf9dfae:0xffeac3);
        rect(179,46,1,162,0xe0b57c);
        for(int y:new int[]{75,98,152,188})for(int x=184;x<378;x+=4)rect(x,y,2,1,0xd8b37c);
        for(int x=181;x<381;x+=6)rect(x,211,2,2,0x8c6441);
        for(int x:new int[]{206,338})bevel(x,40,18,6,0xa27743,0xe9c687,0x563e31);
        Path p=Path.of("resources/assets/frostmarket/textures/gui/tailgate.png");
        ImageIO.write(img,"PNG",p.toFile());
    }
}
