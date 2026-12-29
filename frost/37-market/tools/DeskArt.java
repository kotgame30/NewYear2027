import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Random;
import javax.imageio.ImageIO;

/** Master pixels, no external textures or fonts. Run java tools/DeskArt.java in the module. */
public final class DeskArt {
    static BufferedImage img;
    static Graphics2D g;
    static Random seed;
    static final int E=0x21161c,LIP=0xffd686,LIGHT=0xffefc9,LEATHER=0x572e28,STITCH=0xbe7644;
    static void canvas(int w,int h,int id){
        img=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        seed=new Random(id);g=img.createGraphics();
    }
    static void save(String name)throws Exception{
        g.dispose();
        ImageIO.write(img,"png",Path.of("resources/assets/frostmarket/textures/gui/"+name+".png").toFile());
    }
    static void r(int x,int y,int w,int h,int k){g.setColor(new Color(k));g.fillRect(x,y,w,h);}
    static void c(int x,int y,int w,int h,int color){
        r(x+2,y,w-4,h,color);r(x,y+2,w,h-4,color);r(x+1,y+1,w-2,h-2,color);
    }
    static void line(int x,int y,int a,int b,int color){
        g.setColor(new Color(color));g.drawLine(x,y,a,b);
    }
    static void stud(int x,int y){
        c(x,y,7,7,E);c(x+1,y+1,5,5,0xa35d30);r(x+2,y+2,3,3,0xe29b45);
        r(x+2,y+2,2,1,LIGHT);r(x+2,y+1,3,1,LIP);r(x+1,y+2,1,3,LIP);
    }
    static void stitch(int x,int y,int w,int h,int color){
        for(int i=x+3;i<x+w-3;i+=5)for(int a:new int[]{y,y+h-1}){
            r(i,a,3,2,0x331e22);r(i,a,2,1,color);
        }
        for(int i=y+3;i<y+h-3;i+=5)for(int a:new int[]{x,x+w-1}){
            r(a,i,2,3,0x331e22);r(a,i,1,2,color);
        }
    }
    static void leather(int x,int y,int w,int h,int edge,int tone,int shade,int thread){
        c(x+1,y+2,w,h,E);c(x,y,w,h,E);c(x+1,y+1,w-2,h-2,shade);
        c(x+1,y+1,w-3,h-4,edge);c(x+2,y+3,w-5,h-7,tone);
        for(int i=0;i<w*h/360;i++){
            int u=x+6+seed.nextInt(w-16),v=y+6+seed.nextInt(h-15);
            r(u,v,2,1,tone+0x050403);
            if(i%3==0)r(u+1,v+2,1,1,tone-0x050403);
        }
        stitch(x+4,y+5,w-10,h-11,thread);
    }
    static void vellum(int x,int y,int w,int h,int color){
        r(x+2,y+3,w,h,0x3a2421);r(x-1,y+1,w,h,0x995c35);r(x,y,w,h,color);
        r(x,y,w,1,LIGHT);r(x,y+1,1,h-2,0xf3cb98);r(x+w-1,y+1,1,h-1,0xc38961);
        for(int i=0;i<w*h/85;i++){
            int u=x+1+seed.nextInt(w-5),v=y+1+seed.nextInt(h-4);
            r(u,v,1+i%3,1,color-(i%2==0?0x030605:0x050a0d));
        }
    }
    static void wallet()throws Exception{
        canvas(334,202,827);
        c(4,8,329,190,E);c(6,9,326,187,0x9a532f);
        leather(1,4,147,193,0xb66039,LEATHER,0x351e21,STITCH);
        leather(140,4,191,193,0x995032,0x4d3025,0x301f1f,STITCH);
        for(int x=133;x<149;x++){
            int k=new int[]{0x3a2323,0x341e1c,0x2a181b,0x321f1f,0x482623,0x5e3328,0x7d4630,0x683824}[Math.abs(141-x)%8];
            r(x,10,1,181,k);
        }
        for(int y:new int[]{16,164}){
            c(131,y+2,21,19,0x301e1f);c(131,y,21,19,0x78442b);
            stud(138,y+6);r(132,y+1,19,1,0xac6439);
        }
        c(11,14,114,48,0x241d21);c(12,15,112,46,0xca8b4e);
        c(13,16,110,44,0x153b3e);r(16,18,104,1,0x2b5553);
        r(20,66,98,1,0x3b2420);r(20,67,98,1,0x995030);
        r(16,135,107,48,0x251517);
        vellum(154,13,165,171,0xe3b983);
        vellum(156,11,164,173,0xefd6a8);
        for(int y:new int[]{36,114,163})for(int x=161;x<315;x+=5)r(x,y,3,1,0xc08661);
        r(155,164,164,21,0x472722);r(155,164,164,1,0xaf6942);
        for(int x=163;x<313;x+=4)r(x,184,2,1,STITCH);
        save("coin_fold");
        canvas(334,202,496);
        for(int i=0;i<118;i++){
            int x=10+i,y=138+Math.min(i,117-i)/3;
            r(x,y,1,47-y+138,LEATHER);r(x,y,1,3,0x9b5434);r(x,y,1,1,0xda9356);
            if(i%4<2)r(x,y+5,1,1,0xca7544);
        }
        c(57,148,23,30,0x321e21);c(58,147,21,28,0xb46836);c(59,148,19,25,0x77362a);
        c(61,155,15,14,0x462831);c(62,156,13,11,0xc28242);stud(65,158);
        stud(15,172);stud(114,172);
        save("coin_flap");
    }
    static void plank(int x,int y,int w,int h,int k){
        r(x,y,w,h,0x231a20);r(x,y+1,w,h-3,k);r(x,y+1,w,1,k+0x25150e);
        for(int i=0;i<w*h/150;i++){
            int u=x+2+seed.nextInt(w-20),v=y+2+seed.nextInt(h-6);
            int len=3+seed.nextInt(Math.min(x+w-4-u,48));
            int tone=k+(i%3==0?0x0b0704:-0x090604);
            r(u,v,len,1,tone);
            if(i%11==0)r(u+3,v+1,len/2,1,tone);
        }
        for(int i=0;i<w/140;i++){
            int u=x+8+seed.nextInt(w-36),v=y+4+seed.nextInt(h-15);
            c(u,v,17,7,k-0x0c0907);r(u+2,v+2,12,3,k);r(u+4,v+3,7,1,k-0x150f0a);
            r(u+12,v+6,10,1,k-0x0d0805);
        }
    }
    static void pinboard()throws Exception{
        canvas(400,246,7944);
        c(2,7,397,238,E);c(1,6,396,237,0x855336);
        c(3,8,392,233,0x39211d);
        for(int i=0;i<6;i++)plank(7,28+27*i,385,27,new int[]{0x603828,0x553023,0x573327}[i%3]);
        for(int x:new int[]{4,384}){
            r(x,13,10,217,0x281a1b);r(x,18,8,206,0x73432a);r(x,20,2,200,0x9b6240);
            r(x+6,20,1,190,0x512818);
            for(int y:new int[]{39,116,181})stud(x+1,y);
        }
        for(int y:new int[]{7,189}){
            plank(3,y,393,y<10?31:50,0x563325);
            r(6,y+2,386,2,0xa76539);
            r(6,y+3,386,1,0x7d492e);
        }
        // A little frost on the lintel. Exposed wood under the overhang.
        int last=1;
        for(int x=5;x<392;x+=4){
            last=Math.clamp(last+seed.nextInt(5)-2,1,6);
            r(x,10-last,4,last+2,0x929fa5);r(x,9-last,4,last+1,0xbecfd4);
            r(x,8-last,4,Math.min(last+2,3),0xf0f6f1);
        }
        for(int x=18;x<382;x+=12){
            int d=(int)(7*Math.sin((x-18)/361.*Math.PI));
            line(x,38+d,x+12,39+d,0x301c1d);
            line(x,38+d,x+12,38+d,0xd3985f);
        }
        for(int x:new int[]{17,376}){stud(x,36);stud(x,221);}
        c(34,220,331,17,0x3c2220);
        save("yard_board");
    }
    static void mat(int x,int y,int edge,int tone,int thread){
        leather(x,y,188,126,edge,tone,0x211d20,thread);
        vellum(x+5,y+22,176,77,0xebd2a4);
        for(int i=1;i<=3;i++)for(int a=x+11;a<x+171;a+=6)r(a,y+22+i*19,3,1,0xd7b782);
        r(x+6,y+100,176,20,0xffe6b7);
        r(x+6,y+99,176,1,0x884530);
    }
    static void exchange()throws Exception{
        canvas(400,246,72851);
        c(2,2,397,243,E);c(1,1,396,241,0x9a5c38);
        for(int i=0;i<6;i++)plank(5,4+39*i,388,39,0x57352b+i%2*0x0b0704);
        leather(9,6,382,32,0xad6d3e,0x34252a,0x201620,0x985e3c);
        mat(11,37,0xf29454,0x672c24,0xab5532);
        mat(201,37,0x68b69e,0x203e3f,0x468a74);
        c(11,188,377,29,0x331e22);
        c(15,220,370,17,0x2a1c1d);
        for(int y:new int[]{50,84,118,152}){
            line(195,y-1,204,y+2,0x26171b);line(195,y-2,204,y+1,LIP);
            line(195,y+2,204,y-2,LIP);
        }
        // Opposing copper and oxidised brass arrows punched into the top bar.
        for(int i=0;i<2;i++){
            int y=17+i*9,k=i==0?0xffba70:0x84e3c1;
            r(21,y-1,16,2,k);
            for(int j=0;j<4;j++)r(i==0?34+j:23-j,y-4+j,1,8-2*j,k);
        }
        for(int x:new int[]{7,386})stud(x,224);
        save("barter_mats");
    }
    static void contract()throws Exception{
        canvas(400,246,913);
        leather(3,1,393,242,0xb06840,0x502e24,0x322022,0xd59851);
        vellum(16,16,369,207,0xd5a26f);
        vellum(13,10,373,209,0xf9e8bf);
        r(17,11,166,23,0x26554b);r(183,11,4,23,0x494134);
        for(int x=20;x<380;x+=4)for(int y:new int[]{69,135,182})r(x,y,2,1,0xc0885d);
        r(186,74,1,56,0xbe8f65);
        r(24,128,144,1,0x295449);
        for(int x:new int[]{26,370})r(x,35,3,2,0x935731);
        for(int x:new int[]{198,342}){
            c(x-1,7,10,14,0x673927);c(x,7,8,12,0xd69247);r(x+1,7,6,7,LIP);
            stud(x,12);
        }
        save("way_contract");
    }
    public static void main(String[] args)throws Exception{wallet();pinboard();exchange();contract();}
}
