import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Random;
import javax.imageio.ImageIO;

/** Hoist at the third level. The timber arch is also the route survey.
 * Render the plate and movable controls at twice the logical size. */
public final class HoistArt {
    static final Random random=new Random(19071);
    static final BufferedImage paper=new BufferedImage(800,800,BufferedImage.TYPE_INT_ARGB);
    static Graphics2D g=paper.createGraphics();
    static final int SHADE=0x14191c, TIN=0x48585c, WOOD=0x754028, DARK=0x251916, BRASS=0xb57237,
        GILT=0xe6b365, LAMP=0xffe6a3, FROST=0xb7d2cb, TEAL=0x295054, PINE=0x13292d;
    static void color(int c){g.setColor(new Color(c));}
    static void line(int c,int x,int y,int X,int Y){color(c);g.drawLine(x,y,X,Y);}
    static void box(int x,int y,int w,int h,int radius,int a,int b){
        g.setPaint(new GradientPaint(x,y,new Color(a),x,y+h,new Color(b)));
        g.fillRoundRect(x,y,w,h,radius,radius);
    }
    static void fill(int x,int y,int w,int h,int c){color(c);g.fillRect(x,y,w,h);}
    static void circle(int x,int y,int r,int c){color(c);g.fillOval(x-r,y-r,2*r,2*r);}
    static void poly(int c,int... xy){
        Polygon p=new Polygon();
        for(int i=0;i<xy.length;i+=2)p.addPoint(xy[i],xy[i+1]);
        color(c);g.fill(p);
    }
    static void glow(int x,int y,int r,int c){
        g.setPaint(new RadialGradientPaint(x,y,r,new float[]{0,.28f,1},new Color[]{new Color(c|0xc4000000,true),new Color(c|0x63000000,true),new Color(c,true)}));
        g.fillOval(x-r,y-r,2*r,2*r);
    }
    static void bolt(int x,int y){
        circle(x,y,2,SHADE);circle(x,y-1,2,0x51311d);circle(x,y-1,1,GILT);
    }
    static void plank(int x,int y,int w,int h){
        box(x,y,w,h,4,0xa7643f,0x52311e);
        for(int j=0;j<h*4;j++){
            int u=random.nextInt(w-5)+2;
            int v=random.nextInt(h-3)+1;
            g.setColor(new Color(random.nextBoolean()?0x27080000:0x17ffc684,true));
            g.drawLine(x+u,y+v,x+Math.min(w-2,u+random.nextInt(23)),y+v);
        }
        line(0xca8350,x+2,y+1,x+w-2,y+1);line(0x291e17,x+2,y+h-1,x+w-2,y+h-1);
        bolt(x+6,y+h/2);bolt(x+w-6,y+h/2);
    }
    static void gear(int x,int y,int r,int teeth){
        var mat=g.getTransform();g.translate(x,y);
        for(int i=0;i<teeth;i++){
            box(-3,-r-3,6,6,2,TIN,SHADE);g.rotate(2*Math.PI/teeth);
        }
        circle(0,0,r,SHADE);circle(0,-1,r-2,BRASS);circle(0,0,r-4,SHADE);
        for(int i=0;i<6;i++){
            fill(-2,-r+4,4,r-3,TIN);
            fill(-1,-r+4,1,r-3,0x778686);
            g.rotate(Math.PI/3);
        }
        circle(0,0,r/3,WOOD);circle(0,0,r/3-2,GILT);circle(0,0,r/4-2,DARK);g.setTransform(mat);
    }
    static void chain(int x,int y,int h){
        for(int i=0;i<h;i+=6){
            box(x-2,y+i,5,7,5,0xa8a496,0x453e37);
            box(x-1,y+i+1,3,5,3,SHADE,0x272324);
            fill(x,y+i+4,1,6,GILT);
        }
    }
    static void lamp(int x,int y){
        line(0x583d23,x,y-14,x,y-4);
        glow(x,y,24,0xff983d);
        box(x-3,y-6,7,13,3,0xff8c32,0xffcb53);
        box(x-2,y-5,4,10,3,LAMP,0xffefb7);
        fill(x-4,y-8,9,3,0x2a2923);fill(x-4,y+5,9,3,0x322c25);
        fill(x-2,y-10,5,2,0x4b514c);
        glow(x,y,13,0xffcb51);
    }
    static void mainPlate(){
        gear(42,40,31,18);gear(339,36,23,16);
        chain(29,19,196);chain(369,21,195);
        poly(DARK,17,44,106,14,291,14,383,44,376,175,348,215,48,215,22,191);
        poly(0x452a20,16,43,110,15,289,15,384,43,376,51,290,25,112,25,22,55);
        poly(0x955632,18,42,110,12,289,12,382,42,381,45,286,17,108,17,19,46);
        for(int i=0;i<3;i++){
            int x=85+115*i;
            box(x-49,42,98,86,44,0x915332,0x39211b);
            box(x-46,45,92,81,39,0x243b3e,0x0d1a1e);
            box(x-43,47,86,81,36,0x0b1417,0x16323a);
            for(int j=-1;j<=1;j+=2){
                for(int k=1;k<=5;k++){
                    int p=44-k*7;
                    poly(k%2==0?0x141c20:0x19262a,x+j*p,49+k*6,x+j*(p+5),47+k*6,x+j*(p+4),119,x+j*p,118);
                }
                line(0x574737,x+j*7,74,x+j*25,119);line(0x344247,x+j*5,74,x+j*21,119);
                fill(x+j*48-3,60,7,61,WOOD);fill(x+j*47,60,2,61,BRASS);
                for(int y=65;y<=98;y+=29)fill(x+j*48-4,y,9,4,TIN);
            }
            for(int k=0;k<6;k++){
                int w=7+k*5;line(0x3e3228,x-w,81+k*7,x+w,81+k*7);
            }
            lamp(x-34,65);
        }
        for(int i=0;i<12;i++){
            int x=35+i*29;
            int h=random.nextInt(10)+4;
            poly(FROST,x,43,x+6,43,x+2,43+h);
        }
        plank(20,33,358,13);
        bar(54,10,292,32,14,TEAL);
        for(int s=0;s<2;s++){
            var mat=g.getTransform();
            int x=s==0?22:379;
            g.translate(x,94);g.rotate(s==0?-1.60:-1.55);
            plank(-48,-7,98,14);g.setTransform(mat);
            for(int y:new int[]{55,114}){
                box(x-9,y,18,7,3,0x778783,0x2f3739);bolt(x,y+4);
            }
            lamp(x,73);
        }
        // Riveted common ore body with sloping sides.
        poly(SHADE,20,109,380,109,375,180,368,208,38,208,25,191);
        for(int j=0;j<3;j++)plank(26,107+j*9,348,10);
        box(21,122,358,81,11,0x6a8c81,0x1b2a2a);
        box(23,124,354,77,8,0x22484a,0x121f25);
        for(int i=0;i<3;i++){
            int x=85+i*115;
            for(int s=-1;s<=1;s+=2){
                box(x+s*53-2,95,5,31,2,0x828b7d,0x3c4748);bolt(x+s*53,112);
            }
            box(x-53,103,106,19,4,0x53402b,0x211c17);
            box(x-52,103,104,17,3,0xffd49a,0xd39859);
        }
        box(13,126,374,6,3,0x9ba599,0x303d42);
        for(int x:new int[]{24,60,124,184,215,276,340,376})bolt(x,129);
        for(int x:new int[]{53,346})gear(x,212,25,14);
        plank(12,197,376,31);
        box(8,225,384,8,3,0xa6a198,0x314145);
        box(13,232,374,4,2,TIN,SHADE);
        box(369,12,20,21,10,DARK,0x170e0a);
        box(370,12,18,19,8,0xb45939,0x772a23);
        for(int x:new int[]{16,384})bolt(x,230);
    }
    static void bar(int x,int y,int w,int h,int r,int color){
        box(x,y+2,w,h,r,SHADE,DARK);
        box(x,y,w,h,r,GILT,0x845231);
        box(x+1,y+1,w-2,h-2,r-2,0xae7747,0x442d1c);
        box(x+2,y+2,w-4,h-4,r-3,color,PINE);
        for(int side:new int[]{x+7,x+w-7})bolt(side,y+h/2);
    }
    static void sheet(){
        mainPlate();
        // Sliced keys: forged blue, high-pressure red and stamped oxidised brass.
        for(int i=0;i<3;i++){
            int y=246+38*i;
            box(0,y+3,250,33,10,SHADE,0x0a1012);
            int top=i==0?0x426064:i==1?0x9c3827:0x876646;
            int base=i==0?0x203438:i==1?0x642820:0x483120;
            box(0,y,250,32,11,i==0?0x91b3a5:0xeda86b,0x423629);
            box(1,y+2,248,29,9,top,base);
            for(int x:new int[]{6,243})bolt(x,y+16);
        }
        // Hand wheel, clutch and indicator.
        gear(277,266,16,12);
        box(306,252,11,29,5,TIN,SHADE);box(307,251,9,18,4,0xea6450,0x6e261b);
        glow(342,268,16,0xffbf4b);lamp(342,270);
        for(int i=0;i<155000;i++){
            int x=random.nextInt(800),y=random.nextInt(760);
            int argb=paper.getRGB(x,y);
            if((argb>>>24)<247)continue;
            int a=random.nextInt(18)-8,colour=0xff000000;
            for(int j=0;j<24;j+=8)colour|=Math.clamp((argb>>j&255)+a,0,255)<<j;
            paper.setRGB(x,y,colour);
        }
    }
    public static void main(String[] args)throws Exception{
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(2,2);sheet();g.dispose();
        ImageIO.write(paper,"png",Path.of("resources/assets/frostmarket/textures/gui/lift.png").toFile());
    }
}
