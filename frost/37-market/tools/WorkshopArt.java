import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.geom.*;
import java.awt.BasicStroke;
import java.nio.file.*;
import java.util.Random;
import javax.imageio.ImageIO;

/** Hand-placed components, composed in GUI units. Opaque native pixels at 2x.
 * art origin left=-32 top=-32, bottom=278. Run in 37-market. */
public final class WorkshopArt {
    static final Path folder=Path.of("resources/assets/frostmarket/textures/gui/workshop");
    static final int PAPER=0xf2deb3,TOP=0xffefc9,AGING=0xc89b61,COPPER=0xa46335,PALE=0xf6d68d,
        WOOD=0x613326,IRON=0x393339,INK=0x1e1a20,DARK=0x0e1e27,SNOW=0xfcf1d3,
        GOLD=0xd6913a,FRAME=0x5b4b37,FIRE=0xffad39,DEEP=0x173344,STEEL=0x506075;
    static final Random grain=new Random(29);
    static BufferedImage img;
    static Graphics2D g;
    static void start(){
        img=new BufferedImage(928,620,BufferedImage.TYPE_INT_ARGB);
        g=img.createGraphics();g.scale(2,2);g.translate(32,32);
    }
    static void save(String name)throws Exception{
        Files.createDirectories(folder);g.dispose();
        ImageIO.write(img,"png",folder.resolve(name+".png").toFile());
    }
    static void fill(int c){g.setColor(new Color(c));}
    static void f(int c,double x,double y,double w,double h){fill(c);g.fill(new Rectangle2D.Double(x,y,w,h));}
    static void l(int c,double weight,double... a){
        fill(c);var p=new Path2D.Double();p.moveTo(a[0],a[1]);
        for(int i=2;i<a.length;i+=2)p.lineTo(a[i],a[i+1]);
        g.setStroke(new BasicStroke((float)weight,BasicStroke.CAP_SQUARE,BasicStroke.JOIN_BEVEL));g.draw(p);
    }
    static void p(int c,double... a){
        fill(c);var path=new Path2D.Double();path.moveTo(a[0],a[1]);
        for(int i=2;i<a.length;i+=2)path.lineTo(a[i],a[i+1]);
        path.closePath();g.fill(path);
    }
    static void plate(int c,int x,int y,int w,int h,int q){
        p(c,x+q,y,x+w-q,y,x+w,y+q,x+w,y+h-q,x+w-q,y+h,x+q,y+h,x,y+h-q,x,y+q);
    }
    static void disc(int c,int x,int y,int r){fill(c);g.fillOval(x-r,y-r,2*r,2*r);}
    static void arc(int c,int x,int y,int radius,int a,int b,int width){
        fill(c);g.setStroke(new BasicStroke(width));g.drawArc(x-radius,y-radius,radius*2,radius*2,a,b);
    }
    static void stud(int x,int y,int radius,boolean warm){
        int shade=warm?COPPER:0x51616a,shine=warm?0xffdda1:0xa9bbc0;
        disc(INK,x,y+1,radius+1);disc(shade,x,y,radius);disc(shine,x,y-1,radius-1);
        l(INK,.8,x-1,y+1,x+1,y-1);
    }
    static void leader(int c,int x,int y,int dx,int dy,int n){
        for(int i=0;i<n;i++)l(c,.67,x+dx*i,y+dy*i,x+dx*i+dx*.5,y+dy*i+dy*.5);
    }
    static void wheel(int x,int y,int radius,int n,int tint){
        var old=g.getTransform();g.translate(x,y);
        for(int i=0;i<n;i++){
            int b=radius*3/n;
            f(INK,-b*.5-1,-radius-1,b+2,radius*.32+2);
            f(tint,-b*.5,-radius,b,radius*.34);
            f(PALE,-b*.5,-radius,b,.61);
            g.rotate(2*Math.PI/n);
        }
        disc(INK,0,0,radius-2);
        disc(tint,0,0,radius-3);arc(PALE,0,0,radius-4,17,142,1);
        disc(FRAME,0,0,radius-6);disc(DARK,0,0,radius-7);
        for(int i=0;i<5;i++){
            f(tint,-1.5,-radius+5,3,radius-4);f(PALE,-1.5,-radius+6,.69,radius-7);
            g.rotate(2*Math.PI/5);
        }
        disc(COPPER,0,0,radius/3);stud(0,0,Math.max(3,radius/4),true);
        g.setTransform(old);
    }
    static void ledger(int x,int y,int w,int h,int base,boolean ruler){
        // Fibres follow the deckle. The regions under text remain quiet.
        plate(0x604129,x-1,y+1,w+2,h+2,3);
        plate(base,x,y,w,h,2);
        for(int j=0;j<h-4;j+=3){
            int span=grain.nextInt(1,6);
            f(0xe4c591,x+1,y+j+2,span,1);f(0xe0c18c,x+w-span-1,y+j+2,span,1);
        }
        f(TOP,x+3,y+1,w-5,.72);f(AGING,x+2,y+h-2,w-5,.91);
        if(ruler){
            for(int i=0;i<w-9;i+=3)f(i%15==0?0x9d7751:0xcdab7d,x+i+4,y+h-(i%15==0?4:2.5),.64,i%15==0?3:2);
        }
    }
    static void pressure(int x,int y){
        disc(INK,x,y,18);
        disc(COPPER,x,y,16);arc(GOLD,x,y,15,12,168,2);
        disc(DARK,x,y,13);disc(0xeace8f,x,y,12);
        arc(0xad3629,x,y,10,3,44,2);
        var old=g.getTransform();g.translate(x,y);
        for(int j=0;j<13;j++){
            f(FRAME,8+(j%3==0?0:1),-.5,j%3==0?3:2,.96);g.rotate(-Math.PI/12);
        }
        l(0x952b1f,1.35,-1,2,4.5,-8);
        disc(INK,0,0,2);f(0xe8c275,-1,-1,1,1);f(0x9c6632,-4,5,8,2);
        g.setTransform(old);
    }
    static void pipe(int x,int y,int height){
        f(INK,x-1,y,8,height);f(0x74412f,x,y,6,height);
        f(0xc67638,x+1,y,4,height);f(0xf4b263,x+2,y,1,height);
        for(int d:new int[]{0,6,height-6,height-11}){
            plate(INK,x-2,y+d,10,5,1);f(COPPER,x-1,y+d+1,8,3);f(PALE,x+1,y+d+1,3,2);
        }
    }
    static void mechanic(boolean list)throws Exception{
        start();
        int enamel=0x235653,light=0x48827a,shadow=0x11232a;
        // A pipe curves behind the top yoke. Exposed flywheels sit under the brass handwheel.
        l(INK,9,-12,158,-12,23,-2,8,105,8,119,-8,277,-8,292,5,398,5,411,21,411,163);
        l(COPPER,6,-12,158,-12,23,-2,8,105,8,119,-8,277,-8,292,5,398,5,411,21,411,163);
        l(0xffcb76,1,-14,149,-14,22,-2,6,104,6,118,-10,277,-10,292,3,400,3,413,19,413,78);
        pipe(-15,45,95);pipe(408,87,83);
        wheel(393,193,23,12,0xc17b35);wheel(390,234,19,11,STEEL);
        wheel(4,48,20,11,0xc18438);
        plate(0x11161c,4,36,394,206,11);
        for(int x:new int[]{-1,378}){
            plate(INK,x,226,28,30,4);f(STEEL,x+2,229,24,24);
            plate(DARK,x-3,248,34,11,3);f(0x475a5b,x+1,249,26,3);
            f(0xad7742,x-1,253,30,1);
        }
        p(0x13181c,1,33,8,0,116,0,127,-6,268,-6,283,3,386,3,397,15,397,233,386,245,8,245,-3,233,-3,49);
        plate(0x5a4a3e,0,7,395,237,10);
        plate(light,1,3,393,239,9);
        plate(enamel,2,5,391,236,8);
        plate(0x112a2e,6,8,383,228,7);
        plate(shadow,8,36,379,190,4);
        // Rolled tickets on the keeper's desk. The same rail can carry one continuous drawing.
        ledger(11,list?64:39,378,list?151:176,PAPER,false);
        if(list){
            f(0xe7c895,13,65,374,14);
            f(0xb88a59,13,79,374,.8);
            for(int y:new int[]{114,149,184})f(0xbd9562,16,y,368,.55);
            f(0xd0ae79,230,81,.68,103);f(0xd6b17d,289,81,.71,103);
            for(int y:new int[]{97,132,167}){disc(0xc89c62,33,y,13);disc(0xe0bc81,33,y,12);}
            for(int i=0;i<5;i++){
                int x=15+75*i;
                f(0x354241,x,40,74,2);f(0x526561,x,61,72,1);
            }
        }
        plate(INK,6,4,388,33,5);plate(0x315e59,7,3,386,32,5);
        f(0x64998b,16,5,366,1);f(0x193839,46,31,309,1);
        pressure(24,18);
        for(int y:new int[]{65,189,213}){
            plate(INK,2,y-1,9,10,2);stud(6,y+3,3,false);
            plate(INK,388,y-1,9,10,2);stud(392,y+3,3,false);
        }
        for(int x:new int[]{104,276}){plate(DARK,x,-12,12,17,2);f(STEEL,x+2,-11,8,14);f(0x90a7a4,x+4,-11,2,14);}
        for(int i=0;i<8;i++){
            l(INK,3,305+i*6,13,302+i*6,22);
            l(0x618b83,.75,307+i*6,13,304+i*6,22);
        }
        plate(0x391a16,366,9,23,22,4);plate(0x923e26,367,9,21,20,3);
        f(0xd56636,370,10,15,2);
        // A bottom roller and the black enamel stock legend.
        plate(0x081919,12,217,373,22,5);plate(0x13292d,13,218,371,20,4);
        for(int x:new int[]{22,376})stud(x,227,3,true);
        for(int i=0;i<5;i++)l(0x345f59,1.5,340+i*5,221,336+i*5,233);
        for(int i=0;i<9;i++){
            int x=40+grain.nextInt(302);
            f(0x163031,x,239,grain.nextInt(8,19),.5);
        }
        save(list?"beaver_rack":"beaver_sheet");
    }
    static void shears(int x,int y,int angle,double scale){
        var old=g.getTransform();g.translate(x,y);g.rotate(angle*Math.PI/180);g.scale(scale,scale);
        for(int s:new int[]{-1,1}){
            g.scale(s,1);
            disc(INK,7,-11,7);disc(GOLD,7,-11,6);
            disc(0x56352a,7,-11,4);disc(0x24243a,7,-12,3);
            l(INK,4,4,-7,-2,2);
            l(COPPER,2,4,-7,-2,2);
            p(INK,1,1,-1,6,-7,26,-9,24,-3,0);
            p(0x839697,0,1,-7,24,-3,0);
            l(0xe4ddbd,.9,-2,1,-7,23);
            g.scale(s,1);
        }
        stud(0,0,3,true);g.setTransform(old);
    }
    static void reel(int x,int y,int angle,int base,int mid,int top){
        var old=g.getTransform();g.translate(x,y);g.rotate(angle*Math.PI/180);
        plate(INK,-10,-15,20,30,3);plate(base,-9,-14,18,28,2);
        for(int j=-10;j<=11;j+=2){
            l(mid,1.21,-8,j,7,j-1);
            l(top,1.21,-6,j,-3,j);
        }
        for(int t:new int[]{-13,13}){
            plate(INK,-12,t-2,24,5,1);
            f(0xa0663d,-11,t-1,22,3);f(0xe2ad6c,-11,t-1,22,1);
            f(PALE,-8,t-1,6,2);
        }
        g.setTransform(old);
    }
    static void chalk(int x,int y,int tint){
        p(0x532c36,x,y,x+12,y-2,x+18,y+10,x+6,y+13,x-2,y+5);
        p(tint,x,y-1,x+12,y-3,x+18,y+8,x+6,y+11,x-2,y+3);
        l(0xffebc3,1,x+1,y,x+10,y-2,x+13,y+1);
    }
    static void tailor(boolean list)throws Exception{
        start();
        int outside=0x291e2b,navy=0x293954,edge=0x59688a,berry=0x87343d,brown=0x663425;
        // An asymmetric roll of indigo wool, bias binding and a clipped paper pattern.
        p(outside,9,7,310,6,342,-7,396,1,406,226,392,244,99,242,73,253,-7,242,-6,32);
        p(navy,11,8,309,8,342,-5,395,3,404,226,390,242,98,240,73,251,-5,240,-4,33);
        leader(0x928b8e,1,231,3,0,126);
        p(outside,35,0,306,-4,385,4,376,25,11,34,10,9);
        p(0x542a34,35,2,306,-2,380,5,378,23,14,32,12,10);
        plate(outside,-12,14,33,226,9);plate(edge,-10,14,29,226,7);
        f(0x465573,-7,16,19,220);
        for(int y=15;y<238;y+=4)l(0x344560,.6,-8,y,-1,y+4,5,y);
        leader(0xc8ab78,-3,24,0,4,49);
        plate(outside,2,13,394,217,5);
        plate(0xf4deaf,3,10,391,217,3);
        ledger(8,list?61:31,382,list?157:187,0xf9e8c1,false);
        for(int k=0;k<8;k++)p(0xc5a782,8,41+k*21,11,45+k*21,8,49+k*21);
        if(list){
            for(int y:new int[]{114,149,184})leader(0xb38863,19,y,4,0,90);
            f(0xe0b57c,19,79,360,.61);
            for(int y:new int[]{97,132,167}){
                p(0xd7b47c,18,y-9,43,y-12,47,y+9,21,y+12);
                p(0xdec99d,19,y-11,44,y-9,44,y+10,18,y+10);
                f(0xf4dfb1,20,y-9,24,18);
                f(0xc59b63,224,y-9,.74,18);
            }
            f(0x2a2331,9,39,383,24);f(navy,10,39,381,22);
        }
        // Layered label seamed to a ribbon with forked ends.
        p(0x491d2d,-8,6,388,6,412,0,407,20,414,36,397,35,386,39,-6,38,1,20);
        p(berry,-8,5,388,5,412,-1,406,18,414,35,397,33,386,37,-6,36,1,19);
        p(0x5d2739,340,7,390,7,401,15,401,26,390,35,340,35);
        leader(0xe4b48a,11,7,4,0,94);leader(0xdba57a,11,34,4,0,94);
        shears(23,18,43,.71);
        plate(0x2b1f30,367,9,22,23,4);plate(0x753041,368,10,20,21,3);
        f(0xad5956,373,11,10,.88);
        // Embroidered cuffs, bobbins and a flexible tape with real metric divisions.
        p(0x172238,5,219,393,216,401,243,382,249,93,246,86,249,3,243);
        p(0x293955,5,218,393,215,397,241,382,247,93,244,86,247,3,241);
        leader(0xa99177,8,218,4,0,95);leader(0xb9956e,8,239,4,0,94);
        var old=g.getTransform();g.translate(224,248);g.rotate(-.021);
        f(INK,-60,-5,227,13);f(0xe4a24e,-60,-6,228,11);
        f(0xf4c667,-60,-5,228,8);
        for(int i=1;i<110;i++)f(WOOD,-60+i*2,-5,.61,i%5==0?6:i%2==0?4:2);
        f(COPPER,160,-6,9,11);stud(164,-1,2,true);g.setTransform(old);
        l(0x8c4641,1,125,240,112,251,73,250,57,258,37,254,13,242);
        reel(14,235,-14,0x67283b,0xc05b51,0xef9482);
        reel(406,74,14,0x27483f,0x589d87,0x93d1a1);
        reel(403,105,-6,0x968b68,0xdbc390,0xffefbf);
        for(int i=0;i<5;i++){
            int y=i*13+129;
            p(i%2==0?0xaf654a:0x638577,396,y,412,y-2,410,y+3,413,y+10,396,y+12);
            f(0xd9bf84,396,y,9,.7);stud(400,y+4,2,true);
        }
        l(0x377461,1.77,402,90,399,123,404,137,400,165,417,193,416,205);
        shears(394,214,11,1.13);
        chalk(319,2,0xf09f8f);
        save(list?"sable_rack":"sable_sheet");
    }
    static void driveGear()throws Exception{
        img=new BufferedImage(192,192,BufferedImage.TYPE_INT_ARGB);g=img.createGraphics();g.translate(96,96);g.scale(2,2);
        // Wide tooth addendum, a cast shadow on the bottom face and a painted timing mark.
        for(int i=0;i<12;i++){
            p(INK,-7,-37,-5,-47,5,-47,7,-37,8,-33,-8,-33);
            p(0x9b5931,-6,-36,-4,-46,4,-46,6,-36,7,-34,-7,-34);
            p(0xd99747,-6,-36,-4,-45,3,-45,4,-36);
            l(0xffdf8a,.8,-5.5,-37,-4,-45,3,-45);
            g.rotate(Math.PI/6);
        }
        disc(INK,0,0,37);disc(0xc7823d,0,0,36);arc(0xfed981,0,0,35,0,360,1);
        disc(0x72442c,0,0,32);disc(0x25363b,0,0,30);
        for(int j=0;j<6;j++){
            p(0x87532e,-5,-29,-3,-9,4,-8,6,-30);
            p(0xd18c3e,-4,-30,-3,-9,2,-9,4,-30);
            l(0xf8c569,.7,-5,-30,-3,-10);
            disc(0xa06231,0,-28,3);stud(0,-26,2,true);
            g.rotate(Math.PI/3);
        }
        disc(0x743c26,0,0,15);disc(0xffd686,0,0,13);disc(0xb4692a,0,0,12);
        disc(INK,0,0,9);disc(0x819591,0,0,7);plate(DEEP,-4,-4,8,8,1);
        f(0xfdf4c8,-2,-44,4,10);f(0xe56f39,-2,-38,4,4);
        save("drive_gear");
    }
    static void gearTable()throws Exception{
        img=new BufferedImage(720,196,BufferedImage.TYPE_INT_ARGB);g=img.createGraphics();g.scale(2,2);
        plate(0x201e1c,0,0,360,98,5);plate(0x5f6254,1,1,358,96,5);
        plate(0x13343e,2,2,356,94,5);
        for(int i=10;i<355;i+=10)f(i%50==0?0x254652:0x1c404a,i,5,.65,88);
        for(int i=10;i<96;i+=10)f(i%50==0?0x254652:0x1c404a,5,i,349,.65);
        for(int x:new int[]{7,353})for(int y:new int[]{7,91})stud(x,y,3,false);
        for(int x:new int[]{117,243}){
            disc(0x284852,x,49,41);disc(0x152f39,x,49,38);
            arc(0x6a949a,x,49,39,65,215,1);
        }
        for(int x=109;x<260;x+=3)f(0x98b1a5,x,46,.71,6);
        save("lathe");
    }
    static void patterns()throws Exception{
        img=new BufferedImage(720,231,BufferedImage.TYPE_INT_ARGB);g=img.createGraphics();g.scale(2,2);
        plate(0x664238,0,0,359,113,5);
        plate(0x553139,1,1,357,110,4);
        for(int i=0;i<9;i++){
            int y=i*12+3;
            f((i&1)==1?0x63373c:0x693c41,5,y,349,12);
            f(0x75463b,5,y,349,.5);
            for(int j=0;j<11;j++)f(0x613337,6+grain.nextInt(300),y+grain.nextInt(9),grain.nextInt(12,40),.61);
        }
        // Unrolled bolt with a cream selvedge.
        plate(0x342535,3,7,231,100,4);f(0x273753,4,5,226,99);
        for(int j=0;j<3;j++)for(int x=6;x<224;x+=9){
            l(0x425576,.61,x,9+j*2,x+4,10+j*2,x+8,9+j*2);
            l(0x425576,.61,x,96+j*2,x+4,97+j*2,x+8,96+j*2);
        }
        leader(0x9d987c,7,16,5,0,44);leader(0x9d987c,7,92,5,0,44);
        for(int x:new int[]{10,124}){
            l(0x758199,.74,x+7,27,x+2,37,x+9,77,x+91,78,x+97,35,x+91,27);
            leader(0x7d8ba0,x+14,30,4,0,18);
        }
        f(0xd2a14e,233,7,6,98);for(int y=10;y<102;y+=2)f(0x62402d,233,y,y%10==0?4:2,.62);
        p(0xe0bd85,244,12,351,7,355,105,242,104);
        p(0xffe6b2,242,7,354,12,349,102,246,106);
        for(int y=18;y<100;y+=6)f(0xe7bd85,248,y,99,.63);
        stud(298,8,3,true);save("fitting");
    }
    static void surround(boolean press)throws Exception{
        img=new BufferedImage(330,452,BufferedImage.TYPE_INT_ARGB);g=img.createGraphics();g.scale(2,2);
        // Rolled display pediment, a dedicated pool of light behind each worker.
        if(press){
            var old=g.getTransform();g.translate(82,103);
            for(int j=0;j<20;j++){
                f(0x151c24,-6,-81,12,12);
                f(0x603e2a,-5,-80,10,9);
                f(0xb4753e,-4,-79,8,7);
                f(0xffcf72,-4,-79,8,1);
                g.rotate(2*Math.PI/20);
            }
            g.setTransform(old);
            disc(INK,82,103,74);disc(0x955635,82,103,72);
            arc(0xf1ad52,82,103,70,25,175,2);
            disc(0x593426,82,103,68);disc(0x20404b,82,103,67);
            for(int i=0;i<6;i++)disc(0x244550+i*0x050404,82,103,61-i*5);
            for(int j=0;j<19;j++){
                double a=(j*20)*Math.PI/180;
                f(0xc9b384,81+Math.cos(a)*63,102+Math.sin(a)*63,2,2);
            }
            plate(DARK,26,168,113,24,5);plate(0x637370,28,169,109,18,4);
            f(0xd8bc80,32,171,101,2);f(0x303b40,29,176,107,9);
            for(int x:new int[]{21,55,96,132})stud(x,175,3,true);
        }else{
            int rim=0x291e2b,berry=0x89343d,cord=0xe0b074;
            p(rim,15,34,144,34,152,145,140,188,30,192,9,167);
            p(berry,18,25,141,25,148,149,139,185,29,186,13,170);
            p(0x3c465e,20,28,139,28,144,151,134,182,32,182,17,168);
            p(0x404f69,24,29,136,29,138,154,125,179,35,179,22,166);
            for(int j=0;j<6;j++){
                int c=0x46556c+0x040405*j;
                disc(c,80,92,55-j*5);
            }
            for(int x:new int[]{23,136})leader(0xdcaf8c,x,34,0,4,34);
            for(int x:new int[]{15,144}){
                disc(rim,x,24,6);disc(cord,x,24,5);disc(0x865126,x,24,2);
            }
            l(INK,5,14,24,143,24);l(0x995527,3,14,23,143,23);l(0xe1b786,1,14,22,143,22);
            for(int x:new int[]{21,116}){plate(INK,x,19,21,21,2);plate(berry,x+1,19,19,19,2);stud(x+10,31,3,true);}
            p(0x221f2b,14,176,89,173,153,176,144,186,145,193,23,193);
            p(0xb48454,15,173,89,170,152,173,144,184,144,190,23,190);
            f(0xe5b579,23,174,121,3);f(0x58372d,24,180,118,8);
            for(int x=20;x<140;x+=4)f(0x693b29,x,173,1,x%12==0?4:2);
            reel(139,166,-14,0x41452e,0x679470,0x95c1a9);
        }
        save(press?"beaver_mount":"sable_mount");
    }
    static final int PLUM=0x342740,PURPLE=0x493756,AMBER=0xe0aa51,VERDIGRIS=0x34716e;
    static void glass(int x,int y,int r,boolean magic){
        disc(INK,x,y,r);disc(0x925021,x,y,r-1);
        arc(0xf8ce77,x,y,r-2,30,193,2);
        disc(DARK,x,y,r-4);disc(0x396769,x,y,r-6);
        if(magic){
            disc(0x78a9a0,x,y,r-8);disc(0x9bc7b6,x,y,r-12);
            disc(0xc9dcb6,x,y,r-15);disc(0xe4e6bc,x,y,r-19);
            int k=0;
            var old=g.getTransform();g.translate(x,y);
            for(;k<60;k++){f(0x69402c,r-4,-.5,k%5==0?4:1.55,1);g.rotate(Math.PI/30);}
            g.setTransform(old);
        }
        arc(SNOW,x,y,r-7,95,160,1);
        arc(0x5d9c9b,x,y,r-8,231,275,1);
    }
    static void pen(int x,int y,int angle,double scale){
        var old=g.getTransform();g.translate(x,y);g.rotate(Math.toRadians(angle));g.scale(scale,scale);
        p(0x18152b,0,0,-8,-22,-9,-41,4,-66,10,-54,8,-41,4,-36,10,-39,8,-23,6,-18);
        p(0x3c5965,-1,-7,-6,-22,-6,-39,3,-61,-1,-28);
        p(0x387a81,1,-9,4,-54,7,-46,3,-34,7,-36,6,-23);
        l(0x99a3ae,1.3,1,7,0,-5,2,-44);
        l(0xe6b660,1.34,0,7,-.5,-4);
        for(int k=0;k<4;k++)l(0x827498,1.1,2,-16-5*k,7,-20-5*k);
        g.setTransform(old);
    }
    static void archive(boolean list)throws Exception{
        start();
        int walnut=0x563027,leather=0x744139;
        // A walnut catalogue drawer with thumb holes and hand-cut dividers.
        p(INK,-12,4,162,4,168,-15,222,-15,231,-7,371,-7,405,13,408,231,395,247,13,247,-13,231);
        plate(walnut,-10,5,416,239,9);
        plate(0x925641,-9,6,412,230,8);
        for(int x=0;x<402;x+=5){
            int h=grain.nextInt(13,50);l(0x773c2a,.8,x,6,x+2,h,x,64);
            l(0x67302c,.6,x,216,x-2,230,x,240);
        }
        plate(0x231e2b,-5,8,404,217,5);
        for(int j=0;j<4;j++){
            int top=-9+j%3*3,left=30+87*j;
            int c=j==0?0x9f4e3d:j==1?0x5e8081:j==2?0xc68a44:0x9e7957;
            p(INK,left-7,23,left,top,left+63,top,left+73,19);
            p(c,left-6,23,left+2,top+1,left+62,top+1,left+71,19);
            l(0xe7be8c,.7,left+5,top+3,left+58,top+3);
            f(0xf1dfb6,left+10,top+5,40,9);
            leader(0xa08c68,left+13,top+8,3,0,10);
        }
        // Filing tabs on the short side. Brass reinforcing strips at the corners.
        for(int j=0;j<4;j++){
            int y=43+j*39,x=383+j%2*4;
            plate(INK,x,y,32,31,5);plate(j%2==0?VERDIGRIS:0xc4834b,x+1,y+1,30,29,4);
            f(0xf9dfaa,x+20,y+4,6,21);stud(x+22,y+7,2,false);
        }
        ledger(4,26,388,193,0xf5dfb9,false);
        if(list){
            f(PLUM,5,39,386,24);
            f(0xc89752,7,61,382,1);
            f(0xe6c79c,9,64,378,15);
            for(int y:new int[]{80,115,150}){
                p(0xb68762,11,y,384,y,384,y+32,11,y+34);
                p(0xffedcc,11,y,384,y,384,y+30,11,y+32);
                f(0xe0bf8a,45,y+1,1,29);
                f(0xd0a374,223,y+5,.67,22);
                f(0xd0a374,292,y+5,.64,22);
                l(0x896142,1,13,y+15,13,y+19);
                disc(0x614539,14,y+15,2);
            }
            f(0xebd2a8,9,186,378,30);
        }
        // The brass index on a sorrel ribbon, backed by an old ink bottle.
        p(0x1b1826,-4,2,339,2,360,7,390,5,395,13,389,37,8,37,-9,29);
        p(PURPLE,-3,3,338,3,358,8,388,7,393,13,387,35,8,35,-7,28);
        f(0xab7441,38,5,286,1);f(0xce9b56,41,33,256,1);
        glass(19,18,14,false);disc(0xc58929,19,18,6);disc(INK,19,18,4);
        disc(SNOW,17,16,2);l(AMBER,3,29,27,36,32);
        plate(INK,364,4,28,26,5);plate(0x915237,366,5,24,24,4);
        l(0xe0a14b,1,368,7,388,7);
        p(INK,0,216,392,216,402,228,398,243,4,243,-8,237,-8,225);
        p(PLUM,2,217,391,217,400,228,397,241,5,241,-7,235,-7,225);
        l(0xb7864a,.85,22,239,365,239);
        for(int x:new int[]{-6,391}){f(COPPER,x,47,5,39);stud(x+2,50,2,true);stud(x+2,82,2,true);}
        plate(0x351b21,357,216,40,30,9);
        disc(0x6d2532,377,230,15);disc(0xa34042,377,228,14);
        disc(0x682b36,377,228,11);disc(0x973638,377,228,9);
        p(0xf2bc72,370,230,378,221,384,226,377,227,376,235);
        p(INK,-16,212,-9,204,8,204,16,213,15,234,-15,234);
        p(0x25535d,-14,214,-7,206,7,206,14,214,11,232,-12,232);
        f(0xc78952,-8,221,16,7);f(0x512d35,-6,224,11,1);
        l(0x71a1ae,1,-11,217,-11,229);
        f(DARK,-10,209,19,4);f(AMBER,-8,209,15,1);
        pen(0,206,-13,.83);
        save(list?"crow_rack":"crow_sheet");
    }
    static void caseglass()throws Exception{
        img=new BufferedImage(330,452,BufferedImage.TYPE_INT_ARGB);g=img.createGraphics();g.scale(2,2);
        // High lancet window, narrow shelves and an oculus over the archivist.
        p(INK,9,179,9,60,26,31,57,11,82,3,108,11,142,36,155,66,155,182);
        p(0x765040,12,177,12,61,28,35,58,14,82,6,107,14,139,37,152,67,152,179);
        p(0x241e36,17,176,17,64,31,39,59,18,82,11,104,18,135,40,148,65,148,176);
        disc(0x75564c,82,87,63);disc(0xaa8058,82,87,61);
        disc(0x364952,82,87,59);disc(0x63767b,82,87,54);
        disc(0x879293,82,87,46);
        for(int x:new int[]{17,128})for(int y=86;y<=165;y+=15){
            plate(INK,x,y,20,14,2);plate(PURPLE,x+1,y+1,18,12,1);
            f(0xdfb66f,x+4,y+6,10,3);f(0x855634,x+5,y+7,8,1);
        }
        plate(INK,3,166,156,18,3);plate(0x603322,4,168,154,14,3);
        plate(0x926044,9,171,143,5,1);
        for(int x:new int[]{15,144})stud(x,175,3,true);
        glass(82,17,11,false);disc(0xffde96,82,17,4);pen(131,171,18,.89);
        save("crow_mount");
        img=new BufferedImage(720,224,BufferedImage.TYPE_INT_ARGB);g=img.createGraphics();g.scale(2,2);
        // The lens is mounted on the table. The icon in it comes from the live offer.
        p(0x97644c,1,1,110,1,114,8,360,8,359,107,2,107);
        plate(PLUM,2,2,114,104,9);
        ledger(108,5,248,99,0xf9eac5,false);
        f(0xd5a561,115,32,234,1);
        f(0xd5a561,115,80,234,1);
        f(0xe7b267,323,0,20,17);f(0x773248,325,1,16,15);
        l(INK,11,69,75,97,96);
        l(COPPER,7,69,75,97,96);l(GOLD,2,72,76,96,94);
        glass(46,55,43,true);
        for(int y:new int[]{9,101})stud(8,y,3,true);
        save("optics");
    }
    // Tinned enamel with a handmade rolled copper heating loop.
    static int SOOT=0x20232b,OXIDE=0x84381e,BURN=0xa44924,CLAY=0xc36738,TEA=0x572d25;
    static void copper(double...path){
        l(INK,10,path);l(0x743121,8,path);l(0xb55229,6,path);l(0xee9550,3,path);l(0xffcc79,.75,path);
    }
    static void firebox(int x,int y,int w,int h){
        plate(INK,x-2,y-2,w+4,h+5,4);plate(0x692f2d,x,y,w,h,4);
        plate(0xbf4621,x+1,y+1,w-2,h-2,3);
        for(int i=1;i<w-1;i+=2){
            int k=grain.nextInt(2,h);
            f(0xf37c23,x+i,y+h-k,2,k-1);
            if(k>4)f(0xffcd46,x+i,y+h-k/2,2,k/2-1);
        }
        for(int i=1;i<w;i+=5){
            f(INK,x+i,y-1,2.4,h+2);
            f(0x7f5a41,x+i,y+1,.75,h-2);
        }
        f(0x9c6131,x,y+h,w,1);
    }
    static void boilerSurround()throws Exception{
        img=new BufferedImage(330,452,BufferedImage.TYPE_INT_ARGB);g=img.createGraphics();g.scale(2,2);
        copper(13,165,13,43,34,22,82,22,82,10,109,10,109,22,130,22,151,43,151,165);
        disc(INK,82,79,67);disc(BURN,82,79,65);disc(0x632b22,82,79,62);disc(SOOT,82,79,58);
        f(INK,15,76,134,91);f(BURN,18,76,128,90);f(0x682f23,22,76,120,88);
        f(SOOT,24,76,116,88);
        for(int i=1;i<=21;i++){
            int r=58-i*2;
            disc(0x39242a+i*0x050301,82,97,r);f(0x39242a+i*0x050301,82-r,98,r*2,53);
        }
        arc(0xf99249,82,79,62,20,161,1);
        for(int x:new int[]{7,145}){
            for(int j=0;j<3;j++){
                f(INK,x,51+33*j,13,6);f(0xe69757,x+1,52+33*j,11,3);f(0xffc36a,x+3,52+33*j,2,4);
            }
            stud(x+6,150,4,true);
        }
        for(int i=0;i<5;i++){
            int y=50+22*i;
            f(SOOT,26,y,112,3);f(0x784132,27,y,110,1);
        }
        plate(INK,7,158,150,27,6);plate(0x673c32,9,159,146,21,6);
        f(0xed9650,13,160,136,2);
        f(INK,15,164,132,13);
        firebox(21,168,122,6);
        stud(14,170,3,false);stud(149,170,3,false);
        save("yeti_mount");
    }
    static void bathStamp(int x,int y){
        disc(INK,x,y,15);disc(0x783520,x,y,13);disc(0xc7662e,x,y,12);disc(TEA,x,y,10);
        p(0xff9033,x-1,y+8,x-7,y+3,x-7,y-3,x-4,y,x-1,y-9,x+5,y-2,x+7,y-3,x+6,y+5,x+2,y+8);
        p(0xffdf7e,x-2,y+7,x-3,y+3,x+1,y-3,x+4,y+3,x+2,y+7);
    }
    static void boiler(boolean list)throws Exception{
        start();
        // Architectural crown, expansion tube, ashpan and insulated iron feet.
        plate(INK,-12,9,417,235,14);plate(TEA,-9,10,413,231,13);
        plate(CLAY,-7,11,409,226,11);plate(INK,-3,14,400,220,10);
        copper(-5,183,-15,183,-15,72,-5,72);
        copper(294,8,294,-12,377,-12,391,2,391,43,410,62,410,148,394,164);
        copper(251,10,251,-9,263,-19,296,-19,306,-10,306,6);
        for(int x:new int[]{270,276,361}){plate(INK,x,-20,6,16,2);f(GOLD,x+1,-19,4,13);}
        for(int x:new int[]{-21,404})for(int y:new int[]{85,123}){
            plate(INK,x,y,13,8,2);f(0x9e5431,x+1,y+1,11,6);f(0xffb264,x+2,y+2,9,2);
        }
        p(INK,-11,28,-6,9,13,-4,73,-4,83,-12,160,-12,172,-3,325,-3,346,5,392,5,403,20,392,40,4,41);
        p(BURN,-8,26,-4,11,14,-2,74,-2,86,-10,158,-10,169,-1,324,-1,345,7,391,7,400,20,390,38,5,38);
        p(0xf19a49,-4,12,15,-1,74,-1,86,-9,158,-9,169,0,323,0,337,6,171,4,147,-5,88,-5,75,2,16,2);
        plate(0x653422,1,4,367,32,8);plate(0x303036,4,6,362,28,8);
        for(int k=0;k<4;k++){f(0x291e22,307+11*k,11,6,18);f(0x855033,308+11*k,12,2,16);}
        bathStamp(21,19);
        plate(INK,363,6,30,27,6);plate(0x954129,365,7,26,24,5);
        f(0xe88838,369,8,17,1);
        ledger(4,38,389,183,0xf5dfb3,false);
        if(list){
            plate(0x33262b,4,36,389,29,4);
            f(0xd07f44,17,62,363,1);
            f(0xe4c49b,9,65,380,14);
            for(int y:new int[]{80,115,150}){
                p(0xaa6745,8,y+7,16,y,383,y,390,y+8,390,y+32,8,y+32);
                p(0xf9eac7,8,y+7,16,y,383,y,390,y+8,390,y+29,8,y+29);
                f(0xe1b386,44,y+2,1,24);
                f(0xdeb27b,221,y+1,.75,27);f(0xdea977,292,y+2,.75,25);
                f(OXIDE,10,y+9,3,12);f(0xd79255,10,y+11,1,9);
            }
            f(0xe4c290,12,185,375,30);
        }
        // Water level sight glass to the right of the removable enamel slate.
        plate(INK,393,148,15,80,5);plate(COPPER,395,150,11,75,3);
        f(0x223638,396,158,9,57);f(0x4e9a98,396,189,9,26);
        f(0x9edbba,396,189,9,2);f(0xecdcb3,397,159,1,54);
        for(int j=0;j<8;j++)f(0xdbc38a,402,161+7*j,3,1);
        plate(INK,-14,205,20,39,4);plate(OXIDE,-12,207,16,35,3);
        plate(INK,-4,216,401,30,7);plate(SOOT,-3,218,396,24,6);
        f(COPPER,5,241,373,1);
        firebox(335,222,51,13);
        plate(INK,5,242,42,11,3);plate(INK,344,242,43,11,3);
        f(COPPER,11,244,23,2);f(COPPER,349,244,23,2);
        for(int x:new int[]{-5,397})for(int y:new int[]{50,107,196})
            if(x<0||y<115)stud(x,y,3,true);
        save(list?"yeti_rack":"yeti_sheet");
    }
    static void instrument()throws Exception{
        img=new BufferedImage(300,234,BufferedImage.TYPE_INT_ARGB);g=img.createGraphics();g.scale(2,2);
        copper(7,94,7,43,57,43,57,24,123,24,123,88,142,88);
        plate(INK,2,37,146,75,9);plate(TEA,4,38,142,71,8);
        plate(COPPER,6,40,138,67,6);plate(SOOT,8,42,134,61,6);
        int x=74,y=60;
        disc(INK,x,y,58);disc(0x753722,x,y,56);
        disc(CLAY,x,y,54);arc(0xf5b961,x,y,53,25,156,3);
        disc(0x362329,x,y,50);disc(INK,x,y,48);disc(TOP,x,y,45);
        arc(0xd3a973,x,y,43,-35,257,2);
        arc(0x6499a0,x,y,39,109,82,4);
        arc(0x367254,x,y,39,75,30,5);
        arc(0xb24428,x,y,39,-11,82,4);
        for(int i=-12;i<=12;i++){
            var old=g.getTransform();g.translate(x,y);g.rotate(i*Math.PI/22.5);
            int h=i%4==0?8:4;
            f(0x44332f,i%4==0?-1:-.5,-36,i%4==0?2:1,h);g.setTransform(old);
        }
        p(0x367254,69,34,79,34,74,40);
        plate(0xa98658,51,72,48,18,4);plate(INK,52,73,46,16,3);
        for(int j:new int[]{12,136})for(int k:new int[]{50,94})stud(j,k,3,true);
        save("flue");
    }
    static final int MARINA=0x164150,REEF=0x316568,SEA=0x78ae9f,MOSS=0x5c6637,
        BONE=0xf5ebca,BALTIC=0x194358,CANVAS=0xefe3bb,CLIP=0x9c5033,BUOY=0xca502a;
    static void rope(int x,int y,int length,boolean upright){
        var old=g.getTransform();g.translate(x,y);
        if(upright)g.rotate(Math.PI*.5);
        plate(DARK,-4,-5,length+8,11,4);
        f(0xa06639,-1,-3,length+3,7);
        for(int i=1;i<length-3;i+=6){
            p(0x664532,i+2,-4,i+7,-4,i+3,5,i-2,5);
            p(0xd8a961,i+2,-4,i+6,-4,i+2,4,i-2,4);
            p(BONE,i+2,-3,i+5,-3,i+3,0,i,0);
        }
        g.setTransform(old);
    }
    static void hook(int x,int y){
        disc(DARK,x,y,16);disc(0x9e6031,x,y,14);disc(0xe4b55c,x,y,13);disc(MARINA,x,y,11);
        disc(INK,x,y-6,3);disc(TOP,x,y-6,2);disc(MARINA,x,y-6,1);
        l(COPPER,3,x,y-4,x,y+7);
        l(GOLD,2,x-7,y+3,x,y+8,x+7,y+3);
        l(SNOW,1.4,x-7,y+2,x,y+7,x+7,y+2);
        l(PALE,1.5,x-7,y+1,x-7,y+4);l(PALE,1.5,x+7,y+1,x+7,y+4);
        l(SNOW,1.5,x,y-4,x,y+6);l(TOP,1.5,x-4,y-2,x+4,y-2);
    }
    static void porthole()throws Exception{
        img=new BufferedImage(330,452,BufferedImage.TYPE_INT_ARGB);g=img.createGraphics();g.scale(2,2);
        int x=83,y=85;
        plate(DARK,8,76,151,108,13);plate(0x8a4729,10,78,147,104,11);
        plate(BALTIC,13,80,141,100,10);disc(DARK,x,y,81);
        disc(COPPER,x,y,79);disc(GOLD,x,y,76);disc(0xc78143,x,y,73);
        arc(PALE,x,y,75,31,121,3);disc(INK,x,y,65);disc(0x305458,x,y,63);
        disc(BALTIC,x,y+3,60);
        for(int i=0;i<8;i++){
            int u=x+(int)(70*Math.cos(Math.PI*i/4)),v=y+(int)(70*Math.sin(Math.PI*i/4));
            stud(u,v,4,true);
        }
        for(int i=0;i<8;i++){
            int yy=47+i*8;
            f(0x28586a+i*0x050703,28+Math.max(3,12-i*5),yy,109-Math.max(6,24-i*10),7);
        }
        p(0xc5dac3,24,93,43,78,57,85,83,60,107,74,128,88,139,92,139,98,24,98);
        p(0x375667,27,98,42,82,39,89,52,84,53,88,62,86,75,95,124,91,136,97);
        for(int i=0;i<13;i++)f(BONE,30+grain.nextInt(91),102+grain.nextInt(15),6,1);
        rope(14,150,136,false);
        for(int i=0;i<2;i++){
            int u=12+i*132;plate(DARK,u,122,11,47,3);
            f(0xac4928,u+2,123,7,43);f(0xffe6bc,u+2,137,7,11);f(0xe89c41,u+4,124,1,39);
        }
        plate(DARK,18,161,128,18,5);plate(0x225557,19,162,126,14,4);
        f(GOLD,35,173,92,1);save("walrus_mount");
    }
    static void harbour(boolean list)throws Exception{
        start();
        // An unfolded canvas manifest strapped to a green tide board.
        p(DARK,-12,28,8,10,42,10,58,-6,121,-6,128,1,292,1,306,-10,
            390,-10,408,8,408,153,420,163,420,226,394,247,11,247,-12,227);
        p(0x2a545a,-9,29,9,13,43,13,61,-4,120,-4,126,3,294,3,308,-8,
            388,-8,405,9,405,154,417,164,417,225,393,244,12,244,-9,226);
        plate(0x498885,-5,9,406,226,10);plate(DEEP,-3,11,402,222,10);
        rope(-6,86,91,true);rope(403,19,126,true);
        rope(48,4,272,false);
        for(int x:new int[]{74,180,286}){
            plate(DARK,x,-9,18,33,5);f(0xab6438,x+2,-8,14,26);
            f(PALE,x+2,-6,14,2);f(0xd49356,x+7,-5,4,20);stud(x+9,-3,3,true);
        }
        plate(DARK,-5,2,404,36,9);plate(MARINA,-3,4,400,31,8);
        f(SEA,41,6,245,1);f(0xb6894f,30,33,330,1);
        hook(21,19);
        plate(INK,362,6,31,27,5);plate(CLIP,364,7,27,24,4);f(0xe69946,369,8,16,1);
        // Nautical pennants and the folded corner of the chart.
        for(int j=0;j<4;j++){
            int xx=304+j*11;
            p(j%2==0?BONE:BUOY,xx,10,xx+9,10,xx+8,23,xx+4,19,xx,23);
        }
        ledger(4,36,391,186,CANVAS,false);
        for(int i=0;i<17;i++){
            f(0xbab892,10,46+10*i,3,1);f(0xbab892,386,46+10*i,3,1);
        }
        if(list){
            plate(0x142f3c,4,37,390,28,4);f(SEA,12,62,370,1);
            f(0xe0d5aa,9,65,382,14);
            for(int y:new int[]{80,115,150}){
                p(0xb49b6a,11,y+2,381,y+2,388,y+16,382,y+31,11,y+31);
                p(0xffefc9,11,y,381,y,388,y+14,382,y+29,11,y+29);
                f(REEF,11,y+1,3,27);f(0xb5c3a7,15,y+2,2,25);
                f(0xc6b58c,44,y+2,1,24);f(0xb9c2a8,221,y+1,.75,27);f(0xb9c2a8,292,y+2,.75,25);
            }
            f(0xe3cc97,12,185,375,30);
        }
        // The right-hand cork and milk-glass float hang from a real braid.
        f(DARK,401,144,5,80);f(PALE,402,144,2,80);
        plate(INK,396,158,17,53,8);plate(BUOY,398,159,13,50,6);
        f(BONE,398,173,13,20);f(0xffb452,400,167,2,33);
        plate(INK,399,209,11,21,3);f(0xa65730,401,210,7,15);
        plate(INK,1,216,395,26,6);plate(MARINA,3,218,390,20,5);f(SEA,7,219,380,1);
        for(int x:new int[]{2,392})for(int y:new int[]{52,202,230})stud(x,y,3,true);
        save(list?"walrus_rack":"walrus_sheet");
    }
    static void smoker()throws Exception{
        img=new BufferedImage(752,148,BufferedImage.TYPE_INT_ARGB);
        g=img.createGraphics();g.scale(2,2);
        p(0x997149,0,9,11,1,355,1,375,17,375,66,286,73,4,71);
        p(BONE,1,10,13,2,355,2,374,19,374,64,286,70,4,69);
        plate(0x264654,15,12,59,48,9);plate(REEF,17,14,55,44,7);
        plate(BALTIC,21,16,47,40,5);plate(0xf7dfaa,26,18,37,36,4);
        for(int i=0;i<3;i++){
            int x=162+i*10;
            p(i>0?0x4a7473:0x93af9c,x,30,x+7,36,x,42,x+4,42,x+11,36,x+4,30);
        }
        disc(0x916334,233,36,33);disc(0xdc9853,233,36,31);disc(0x72442b,233,36,27);
        disc(0xe1b572,233,36,25);disc(0xf8e2b1,233,36,23);
        for(int i=0;i<4;i++){var old=g.getTransform();g.translate(233,36);g.rotate(i*Math.PI/2);
            stud(0,29,2,true);g.setTransform(old);}
        save("smoker");
    }
    static final int CEDAR=0x28493e,NEEDLE=0x142e2c,JADE=0x40745c,
        OXBLOOD=0x742235,RIBBON=0xb33629,SEAL=0x90231e;
    static void parcel(int x,int y,int w,int h,int paper,int colour){
        plate(INK,x-1,y-1,w+2,h+2,1);f(paper,x,y,w,h);
        f(colour,x+w*.4,y,w*.18,h);f(colour,x,y+h*.38,w,h*.16);
        f(TOP,x+1,y+1,w*.26,.7);f(DARK,x+1,y+h-1,w-2,.67);
        f(colour,x-1,y+h*.34,w+2,1.33);
        f(PALE,x+w*.41,y+h*.41,w*.14,h*.12);
    }
    static void string(int c,double x,double y,double X,double Y,double knot){
        l(0x563920,3,x,y,X,Y);l(c,2,x,y,X,Y);
        int n=(int)(Math.hypot(X-x,Y-y)/5);
        for(int i=1;i<n;i++){
            double t=(double)i/n;
            f(PALE,x+(X-x)*t-.5,y+(Y-y)*t-.5,1.33,1.33);
        }
        if(knot>0){
            disc(INK,(int)X,(int)Y,(int)knot);
            disc(c,(int)X,(int)Y,(int)knot-1);
        }
    }
    static void dispatchHatch()throws Exception{
        img=new BufferedImage(330,452,BufferedImage.TYPE_INT_ARGB);g=img.createGraphics();g.scale(2,2);
        // Snapshot inside a travelling van. Mail sacks and frosted scrolled eaves.
        plate(DARK,10,20,145,162,20);
        for(int j=0;j<12;j++)f(j%2==0?0x49302a:0x583929,17+j*11,41,10,100);
        for(int j=0;j<3;j++){
            int y=53+40*j;
            for(int x:new int[]{21,107}){
                parcel(x,y-17,19,17,j%2==0?JADE:0xb0753f,AGING);
                parcel(x+22,y-25,17,25,0xad814d,j%2==0?RIBBON:CEDAR);
                f(WOOD,x,y,39,3);f(AGING,x,y,40,1);
            }
        }
        for(int s=0;s<2;s++){
            int x=9+135*s;
            plate(INK,x-3,26,17,148,5);plate(CEDAR,x,26,11,147,4);
            f(0x6a764b,x+1,36,1,122);
            for(int y:new int[]{48,149}){
                plate(COPPER,x-1,y,13,9,2);f(PALE,x,y+1,10,1);stud(x+5,y+5,2,true);
            }
        }
        p(INK,0,43,9,26,43,12,71,6,104,7,149,25,163,40,163,48,1,48);
        p(CEDAR,3,41,9,30,51,13,80,10,102,11,146,27,161,40,161,45,3,45);
        for(int i=0;i<8;i++){
            int x=5+i*19;
            plate(i%2==0?OXBLOOD:0xc79552,x,33,19,13,4);
            f(i%2==0?RIBBON:PAPER,x+1,30,17,11);
        }
        p(SNOW,3,29,30,22,44,13,78,6,120,14,145,22,162,31,162,36,129,32,118,36,
            98,32,38,34,32,37,8,36,3,40);
        for(int x:new int[]{15,22,138,143})f(0xd0e4db,x,32,x%2==0?3:2,7+x%6);
        for(int i=0;i<2;i++){
            int x=29+i*106;
            disc(INK,x,164,14);disc(AGING,x,164,10);disc(WOOD,x,164,8);
            for(int k=-1;k<=1;k++)l(COPPER,1,x-5,164+k*5,x+5,164-k*5);
            stud(x,164,4,true);
        }
        plate(INK,6,150,152,20,6);plate(CEDAR,8,152,148,15,5);
        f(GOLD,13,155,138,1);f(GOLD,13,164,138,1);
        for(int x:new int[]{14,147})stud(x,160,3,true);
        save("grinch_mount");
    }
    static void sendPanel(boolean list)throws Exception{
        start();
        // An unfolded paper envelope in a travelling postal case.
        p(INK,-13,15,2,-2,118,-2,123,-12,263,-12,278,-1,386,-1,414,21,414,203,390,248,14,248,-13,225);
        p(0x714225,-10,16,5,0,119,1,125,-9,262,-9,275,2,386,2,410,23,410,202,387,244,14,244,-10,224);
        plate(0xb27b43,-6,9,413,226,11);
        for(int i=0;i<58;i++){
            int y=19+grain.nextInt(196);
            f(0xa3673c,398,y,6,1);f(0xd49b53,-6,y+1,6,1);
        }
        plate(OXBLOOD,145,-11,53,24,3);plate(RIBBON,149,-11,45,24,3);
        plate(0xa66431,153,-11,11,18,3);stud(158,-5,4,true);
        plate(INK,-3,1,404,39,9);plate(CEDAR,-1,3,400,35,7);
        f(JADE,10,5,371,1);f(0xbb8b55,11,34,370,1);
        parcel(13,10,22,18,AGING,OXBLOOD);
        for(int i=0;i<4;i++){
            double x=302+i*12;
            p(i%2==0?RIBBON:PAPER,x+5,9,x+13,9,x+7,27,x-1,27);
        }
        plate(INK,362,6,31,26,6);plate(OXBLOOD,364,8,27,22,5);f(RIBBON,367,9,21,2);
        ledger(4,36,389,186,0xf5dfb3,false);
        for(int i=0;i<11;i++){
            int y=39+i*16, c=i%2==0?JADE:RIBBON;
            p(c,6,y+4,11,y,11,y+9,6,y+13);p(c,386,y+4,391,y,391,y+9,386,y+13);
        }
        f(0xcca166,13,185,372,1);f(0xffedc4,13,186,372,1);
        if(list){
            plate(NEEDLE,9,37,381,28,5);
            f(0xe4c89e,13,65,371,13);
            for(int y:new int[]{80,115,150}){
                p(0xb68b60,11,y+1,366,y+1,387,y+15,366,y+31,11,y+31);
                p(0xffedbe,11,y,367,y,386,y+14,366,y+29,11,y+29);
                f(0xc5ac78,45,y+3,.83,24);f(0xb99763,220,y+4,.91,23);
                for(int x=0;x<8;x++)f(0xc9a268,293,y+x*4,.88,2);
                for(int x=0;x<4;x++)f(0xbd8856,12,y+4+x*6,2,3);
            }
        }
        // Twine and two greased brass closure buttons off the writing area.
        for(int x:new int[]{-3,401}){
            int d=x<0?-1:1;
            string(AGING,x,52,x+2*d,195,5);
            string(GOLD,x+2*d,195,x+9*d,147,3);
            for(int y:new int[]{52,194}){
                disc(INK,x,y,8);disc(COPPER,x,y,7);disc(PALE,x,y,5);stud(x,y,3,true);
            }
            f(DARK,x-3,94,6,31);f(OXBLOOD,x-2,95,4,29);
        }
        plate(INK,1,216,395,27,6);plate(CEDAR,3,218,390,20,5);f(JADE,7,219,380,1);
        for(int x:new int[]{12,384})stud(x,230,4,true);
        save(list?"grinch_rack":"grinch_sheet");
    }
    static void packingList()throws Exception{
        img=new BufferedImage(740,262,BufferedImage.TYPE_INT_ARGB);
        g=img.createGraphics();g.scale(2,2);
        ledger(1,2,200,125,0xffefc9,false);
        for(int i=0;i<5;i++){
            f(0xc6ac76,7,23+i*24,189,.65);
            if(i<4)disc(0xb59757,4,34+i*24,2);
        }
        for(int i=0;i<7;i++)f(0xddb77b,203,8+i*18,3,8);
        p(0x9f6534,206,11,221,2,358,5,367,12,367,129,206,129);
        p(0xffecb9,205,10,220,1,357,2,365,10,365,126,205,126);
        f(0xd9c38b,210,35,149,1);f(0xc99952,210,110,149,1);
        f(0xf0cd88,210,111,149,12);
        disc(COPPER,215,16,5);disc(DARK,215,16,3);
        string(AGING,202,0,214,16,0);
        f(0xcdb775,213,39,1,67);
        for(int y=40;y<=103;y+=18)f(0xb6844a,211,y,4,1);
        for(int i=0;i<8;i++){
            int x=282+i*8;
            p(i%2==0?RIBBON:JADE,x+4,5,x+9,5,x+6,10,x+1,10);
        }
        save("packing_list");
        img=new BufferedImage(84,84,BufferedImage.TYPE_INT_ARGB);
        g=img.createGraphics();g.scale(2,2);
        // Post horn pressed into the wax.
        disc(0x985031,22,22,16);disc(0x75192b,21,21,17);
        for(int i=0;i<12;i++){
            double t=i*Math.PI/6;
            disc(0x8e2222,21+(int)(15*Math.cos(t)),21+(int)(15*Math.sin(t)),4);
        }
        disc(RIBBON,20,20,15);disc(0x7d1928,20,20,13);disc(0xa32a24,20,20,12);
        arc(0xff9154,18,22,6,0,359,2);l(0xff9154,2,10,15,23,19,29,12);
        l(0xff9154,2,26,11,31,15);f(PALE,12,14,2,2);f(0xce5941,18,8,6,1);
        save("wax");
    }
    public static void main(String[] args)throws Exception{
        driveGear();gearTable();patterns();surround(true);surround(false);
        for(boolean list:new boolean[]{true,false}){mechanic(list);tailor(list);}
        caseglass();archive(true);archive(false);
        instrument();boilerSurround();boiler(true);boiler(false);
        porthole();harbour(true);harbour(false);smoker();
        dispatchHatch();sendPanel(true);sendPanel(false);packingList();
    }
}
