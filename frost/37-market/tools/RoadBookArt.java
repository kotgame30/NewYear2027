import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Random;
import javax.imageio.ImageIO;

/** Master pixels for the driver's ticket book, paper cargo labels and work surface.
 * java tools/RoadBookArt.java from the module root. No installed fonts or game files. */
public class RoadBookArt {
    static BufferedImage img;
    static Graphics2D g;
    static final Random grain=new Random(110077);
    static final int EDGE=0x1c1517,RUST=0x914936,INK=0x402931,METAL=0x655343,
        GLINT=0xffdb8d,PARCHMENT=0xf5dfb8,MARGIN=0xc68a6e;
    static void canvas(int w,int h){
        img=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        g=img.createGraphics();
    }
    static void save(String name)throws Exception{
        g.dispose();
        ImageIO.write(img,"png",Path.of("resources/assets/frostmarket/textures/gui/"+name+".png").toFile());
    }
    static void r(int x,int y,int w,int h,int color){
        g.setColor(new Color(color));g.fillRect(x,y,w,h);
    }
    static void c(int x,int y,int w,int h,int color){
        r(x+2,y,w-4,h,color);r(x,y+2,w,h-4,color);r(x+1,y+1,w-2,h-2,color);
    }
    static void line(int x,int y,int a,int b,int color){
        g.setColor(new Color(color));g.drawLine(x,y,a,b);
    }
    static void stud(int x,int y){
        c(x,y,6,6,EDGE);r(x+1,y+1,4,4,0x805038);
        r(x+1,y+1,3,3,0xdc9c4e);r(x+1,y+1,2,1,GLINT);r(x+2,y+2,2,1,METAL);
    }
    static void paper(int x,int y,int w,int h){
        r(x,y,w,h,PARCHMENT);r(x,y,w,1,0xffefcf);
        for(int i=0;i<w*h/42;i++)r(x+grain.nextInt(w-1),y+grain.nextInt(h),1+i%2,1,
            new int[]{0xeed6aa,0xf6e2c0,0xf4dbb1,0xf9e4c4}[i%4]);
        for(int i=x;i<x+w;i+=5)r(i,y+h-1,2,1,0xa26b49);
        r(x,y,1,h-1,0xe1b692);r(x+w-1,y,1,h-1,0xe6bf91);
    }
    static void binding(int x,int y,int w,int h){
        c(x+2,y+3,w,h,0x241413);c(x,y,w,h,EDGE);
        c(x+1,y+1,w-2,h-2,0xa26039);c(x+2,y+2,w-4,h-4,0x4a2d28);
        for(int i=y+6;i<y+h-6;i+=5){
            for(int j:new int[]{x+3,x+w-5}){r(j,i,1,3,0x261815);r(j,i+1,1,2,0xc28355);}
        }
        for(int i=x+6;i<x+w-6;i+=5)for(int j:new int[]{y+3,y+h-5})r(i,j,3,1,0xce935c);
        for(int i:new int[]{x+1,x+w-7})for(int j:new int[]{y+1,y+h-7})stud(i,j);
    }
    static void jeep(int u,int v,int ink,int glass){
        g.translate(u,v);
        r(3,2,18,8,ink);r(0,7,26,6,ink);r(1,5,3,3,ink);
        r(4,1,17,1,ink);r(2,0,20,1,0xa66b3c);
        r(5,3,4,4,glass);r(10,3,5,4,glass);r(16,3,3,4,glass);r(19,5,1,2,glass);
        r(3,9,20,1,0xb27645);r(25,8,1,2,0xffdea1);r(0,8,1,2,0xc77948);
        r(26,11,1,2,ink);r(1,13,24,1,ink);
        for(int x:new int[]{4,17}){
            c(x,10,6,6,ink);r(x+2,12,2,2,glass);
        }
        g.translate(-u,-v);
    }
    static void clip(int x,int y){
        c(x,y+4,42,8,EDGE);c(x+1,y+5,40,6,0x8a5d38);
        r(x+3,y+5,36,3,0xdd9c4d);r(x+4,y+5,34,1,GLINT);
        c(x+11,y,20,8,0x3c2b21);r(x+12,y+1,18,5,0xa47442);r(x+13,y+1,16,1,GLINT);
        r(x+17,y+2,8,3,0x3c2b21);r(x+16,y+5,10,1,0xffdc86);
        for(int i:new int[]{x+3,x+33})stud(i,y+6);
    }
    static void parcel(int x,int y){
        g.translate(x,y);
        r(1,4,29,15,0x352021);r(3,2,26,16,0x593226);r(2,3,26,13,0xb97543);
        r(2,3,26,1,0xf3b665);r(3,4,24,4,0xd99050);
        r(11,2,3,16,0x75392d);r(11,3,2,15,0xf8d389);r(2,9,26,2,0xe9b86c);
        r(6,1,6,2,0xffd878);r(7,3,4,2,0x874325);r(14,1,5,3,0xffd878);
        r(20,8,8,10,0x67342a);r(19,7,8,10,0xffe6a8);r(21,8,2,2,0x733727);
        r(21,12,4,1,0xa15a3b);r(21,14,2,1,0xa15a3b);
        g.translate(-x,-y);
    }
    static void folio()throws Exception{
        canvas(196,244);binding(0,3,193,237);
        c(6,8,181,54,0x1c2026);r(9,10,177,1,0x886145);
        jeep(11,12,0xffcc79,0x24242c);
        for(int k=0;k<6;k++){
            int x=9+k*30;
            c(x,32,28,28,0x76604a);c(x,32,28,27,0x0d1117);
            r(x+2,34,24,23,0x312c2c);r(x+2,54,24,2,0x453731);
        }
        // Three carbon sheets and an uneven lower perforation.
        r(7,64,179,145,0x92633d);r(10,65,177,142,0xdba564);
        paper(8,63,177,142);r(12,65,1,136,0xe3b38f);
        for(int y:new int[]{102,126,150,169,193})for(int x=17;x<179;x+=4)r(x,y,2,1,0xcfa77a);
        for(int x=16;x<177;x+=5)r(x,196,2,1,0xe4c89d);
        r(16,76,164,1,0xab7d54);r(16,77,164,1,0xffebc6);
        for(int i:new int[]{9,177})r(i,60,8,5,0x9b6b34);
        r(9,60,8,2,0xf1ba67);r(177,60,8,2,0xf1ba67);
        clip(75,0);
        r(6,211,181,1,0x2a1817);
        parcel(10,213);save("road_book");
    }
    static void slip()throws Exception{
        canvas(196,244);binding(0,3,193,237);
        c(6,8,181,54,0x1c2026);r(9,10,177,1,0x886145);
        parcel(9,11);clip(75,0);
        r(7,33,179,176,0x92633d);r(10,33,177,174,0xdba564);
        paper(8,31,177,174);r(12,33,1,168,0xe3b38f);
        for(int y:new int[]{51,179})for(int x=17;x<179;x+=4)r(x,y,2,1,0xd9b481);
        for(int i:new int[]{8,177}){
            r(i,29,8,5,0x9b6b34);r(i,29,8,2,0xf1ba67);
        }
        r(6,211,181,1,0x2a1817);
        save("waybill");
    }
    public static void main(String[] args)throws Exception{folio();slip();}
}
