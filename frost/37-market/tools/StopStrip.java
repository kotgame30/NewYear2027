import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** FrostMarket. Destination drum and two sprung, knurled keys below the radio.
 * java tools/StopStrip.java resources/assets/frostmarket/textures/gui/stops.png */
class StopStrip {
    final BufferedImage image=new BufferedImage(600,56,BufferedImage.TYPE_INT_ARGB);
    final Graphics2D g=image.createGraphics();
    void tone(int rgb){g.setColor(new Color(rgb));}
    void round(int x,int y,int w,int h,int d,int top,int bottom){
        g.setPaint(new GradientPaint(x,y,new Color(top),x,y+h,new Color(bottom)));
        g.fillRoundRect(x,y,w,h,d,d);
    }
    void bar(int x,int y,int w,int h,int rgb){tone(rgb);g.fillRect(x,y,w,h);}
    void button(int x){
        round(x-22,7,44,41,9,0x15161a,0x484848);
        round(x-21,8,42,37,8,0x94948c,0x1b1b1b);
        round(x-20,10,40,33,7,0x474e51,0x22262a);
        for(int i=-15;i<=15;i+=30)
            for(int j=13;j<=39;j+=4){
                bar(x+i,j,2,2,0x242527);
                bar(x+i,j,2,1,0x55595a);
            }
    }
    void draw(){
        round(18,1,564,54,23,0x171719,0x0d0e0f);
        round(20,2,560,50,21,0x7d7e78,0x24252a);
        round(22,4,556,45,19,0x282e31,0x181a1b);
        round(80,7,440,40,10,0x0d0e0c,0x55504a);
        round(82,9,436,35,8,0x131111,0x181516);
        round(84,11,432,26,6,0x3e3022,0x1c1513);
        for(int x=88;x<515;x+=4)for(int y=12;y<36;y+=4)
            bar(x,y,1,1,0x59402a);
        for(int x:new int[]{26,570}){
            round(x-3,23,10,10,8,0x9a8b7b,0x3c3934);
            bar(x-1,27,6,2,0x1c1c1b);
        }
        button(54);button(544);
        for(int start:new int[]{99,371})for(int x=0;x<131;x+=8)
            bar(start+x,39,4,1,0x89654a);
        g.dispose();
    }
    public static void main(String[] args)throws Exception{
        var a=new StopStrip();
        a.draw();
        ImageIO.write(a.image,"png",new File(args[0]));
    }
}
