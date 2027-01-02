import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Random;
import javax.imageio.ImageIO;

/** Carved ash, cold bakelite and the lap belt. Run from frost/37-market with JDK 21. */
public final class ConsoleArt {
    static final int W=600,H=400;
    static final BufferedImage page=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
    static final Graphics2D g=page.createGraphics();
    static final Random r=new Random(463);
    static final int ink=0x090e12,chrome=0x8c949a;
    static Color c(int i){return new Color(i);}
    static void colour(int i){g.setColor(c(i));}
    static void shade(int a,int b,int y,int h){g.setPaint(new GradientPaint(0,y,c(a),0,y+h,c(b)));}
    static void box(int x,int y,int w,int h,int radius){g.fillRoundRect(x,y,w,h,radius,radius);}
    static void flat(int x,int y,int w,int h,int radius,int a){colour(a);box(x,y,w,h,radius);}
    static void bar(int x,int y,int w,int h,int radius,int a,int b){shade(a,b,y,h);box(x,y,w,h,radius);}
    static void line(int... p){for(int i=2;i<p.length;i+=2)g.drawLine(p[i-2],p[i-1],p[i],p[i+1]);}
    static void dot(int x,int y,int size,int a,int b){
        shade(a,b,y-size,2*size);g.fillOval(x-size,y-size,size*2,size*2);
    }
    static void grain(int x,int y,int w,int h,int n,int strength){
        for(int i=0;i<n;i++){
            int xx=x+r.nextInt(w),yy=y+r.nextInt(h);
            if(page.getRGB(2*xx,2*yy)>>>24!=255)continue;
            int k=r.nextBoolean()?255:0;
            g.setColor(new Color(k,k,k,1+r.nextInt(strength)));g.fillRect(xx,yy,1,1);
        }
    }
    static void inlay(){
        g.setClip(new RoundRectangle2D.Double(10,6,280,65,21,21));
        bar(10,6,280,65,21,0x956041,0x42281f);
        for(int j=0;j<148;j++){
            boolean light=r.nextBoolean();int start=r.nextInt(280)-53,length=21+r.nextInt(200);
            int y=r.nextInt(64)+7;
            for(int i=0;i<length;i++){
                double x=start+i;
                int a=(int)Math.round(Math.sin(Math.PI*i/length)*(light?20:47));
                g.setColor(light?new Color(245,179,93,a):new Color(23,9,8,a));
                int yy=(int)(y+2*Math.sin(.049*x+.33*y)+1.4*Math.cos(x*.17+y*.45));
                g.fillRect((int)x,yy,1,1);
            }
        }
        g.setClip(null);
    }
    static void screw(int x,int y,int angle){
        dot(x,y,3,0x090d10,0x959694);dot(x,y,2,0xa7a699,0x2a2a27);
        colour(0x171b1c);line(x-1,y-angle,x+1,y+angle);
    }
    static void panel(){
        bar(2,5,296,70,25,0x111215,0x05070a);
        bar(3,2,294,69,24,0xb1b5b3,0x202730);
        bar(4,3,292,67,22,0x4b5359,0x12171e);
        inlay();
        for(int s=0;s<2;s++){
            int x=s==0?1:284;
            bar(x,15,15,46,9,0x434b53,0x1d2126);
            flat(x+2,18,11,41,5,0x191d20);
            for(int i=0;i<5;i++)bar(x+3,28+5*i,9,4,2,0x55595a,0x17181c);
            screw(x+7,22,1-2*s);screw(x+7,55,2*s-1);
        }
        bar(19,7,262,23,9,0x18110f,0xbe9063);
        bar(20,8,260,21,8,0x141820,0x2e3332);
        bar(21,9,258,19,7,0x272d2c,0x171b1e);
        flat(118,10,1,17,0,0x775939);
        // Amber vacuum fluorescent display behind glass, two serrated disks.
        flat(123,10,132,17,4,0x101212);
        bar(124,11,130,15,4,0x17100b,0x281e17);
        for(int x=125;x<253;x+=3)flat(x,12,1,13,0,0x291e16);
        for(int x=257;x<=275;x+=3)flat(x,13,1,4,0,0x0b1115);
        dot(267,18,9,0x797a73,0x080a0b);dot(267,18,8,0x080b0f,0x5d6368);
        dot(267,18,6,0x585956,0x11151a);
        bar(19,31,262,32,8,0x16161b,0x86634a);
        flat(20,31,260,31,6,0x080c10);
        bar(29,66,242,14,9,0x1f282d,0x0a0e10);
        flat(33,67,234,11,6,0x111619);
        grain(0,0,300,78,9800,11);
        // Sewn belt. Its loose tail continues out of the side of the panel.
        bar(26,79,248,27,6,0x686b62,0x181b1c);
        flat(27,80,246,25,4,0x2f3431);
        for(int x=30;x<269;x+=2){
            colour((x&2)>0?0x464944:0x202420);line(x,81,x-2,104);
        }
        for(int x=31;x<267;x+=4)for(int y:new int[]{81,103})flat(x,y,2,1,0,0xa08c68);
        bar(9,81,39,23,8,0x090a0d,0x141820);
        bar(10,80,37,22,8,0x818583,0x545353);
        bar(11,81,35,20,7,0x313438,0x111417);
        bar(41,84,219,17,4,0x161b1f,0x0c1012);
        bar(249,79,42,27,10,0x101219,0x06080a);
        bar(250,79,40,25,10,0x545d62,0x1f2329);
        bar(253,82,34,19,5,0x9c3224,0x511818);
        flat(254,83,32,1,0,0xfb8660);
        flat(249,86,7,12,1,0x090a0d);
        grain(0,79,300,27,2950,10);
    }
    static void graphic(int i,int colour){
        g.setStroke(new BasicStroke(1.25f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));colour(colour);
        switch(i){
            case 0->{line(-5,-1,-2,-1,2,-4,2,4,-2,1,-5,1,-5,-1);line(4,0,6,0);line(4,-2,5,-3);line(4,2,5,3);}
            case 1->{g.drawRoundRect(-6,-3,12,7,2,2);line(-4,-3,3,-6);g.drawOval(0,-1,4,4);line(-4,-1,-2,-1);line(-4,1,-2,1);}
            case 2->{g.drawArc(-6,-4,10,8,90,180);line(-1,-4,-1,4);for(int y=-2;y<=3;y+=2)line(1,y,6,y+1);}
            case 3->{line(-6,0,-3,-4,3,-4,6,0,-6,0);line(0,2,0,4);line(-3,2,-5,4);line(3,2,5,4);}
            case 4->{line(-5,4,-5,-4,0,-5,5,-2,5,3,0,4,0,-5);line(-5,-1,0,-1);line(2,0,3,0);}
            case 5->{line(0,-4,-4,-4,-4,4,0,4);line(-1,0,6,0);line(3,-3,6,0,3,3);}
        }
    }
    static void keys(){
        for(int i=0;i<6;i++)for(int state=0;state<3;state++){
            var origin=g.getTransform();
            g.translate(i*43,108+state*30);
            boolean off=state==0,hot=state==2;
            bar(1,2,41,28,5,0x292f33,0x050608);
            bar(1,1,41,26,5,hot?0xc19460:off?0x44484a:0x7d8388,0x111820);
            bar(2,2,39,24,4,hot?0x67533d:off?0x292c30:0x464c51,off?0x1c2023:0x252b30);
            flat(4,25,35,1,0,off?0x23272a:0x42484a);
            flat(31,8,7,3,2,0x111519);
            g.translate(21,10);graphic(i,off?0x6c7072:hot?0xffdda7:0xd9dedb);
            g.setTransform(origin);
        }
    }
    public static void main(String[] args)throws Exception{
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(2,2);panel();keys();g.dispose();
        ImageIO.write(page,"png",Path.of("resources/assets/frostmarket/textures/gui/cabin.png").toFile());
    }
}
