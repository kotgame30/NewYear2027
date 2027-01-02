import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/** The enamel strip in the call box. Drawn at two pixels per GUI point.
 * java tools/WinterLine.java resources/assets/frostmarket/textures/gui/winter_line.png */
class WinterLine {
    final BufferedImage plate=new BufferedImage(700,152,BufferedImage.TYPE_INT_ARGB);
    final Graphics2D g=plate.createGraphics();
    final Random r=new Random(104);
    static final int sky=0x203050,ink=0x142334,iron=0x35465a,gold=0xf5a961,
        bulb=0xffefb4,frost=0xd4e7e4,light=0xfff5dc,ice=0x7dabb8,
        pine=0x22414c,wood=0x562e2e,red=0x9f4333,copper=0xc6703d;
    void box(int x,int y,int w,int h,int c){g.setColor(new Color(c));g.fillRect(x,y,w,h);}
    void line(int x,int y,int u,int v,int c){g.setColor(new Color(c));g.drawLine(x,y,u,v);}
    void tri(int x,int y,int u,int v,int a,int b,int c){
        g.setColor(new Color(c));g.fillPolygon(new int[]{x,u,a},new int[]{y,v,b},3);
    }
    void circle(int x,int y,int d,int c){g.setColor(new Color(c));g.fillOval(x-d,y-d,2*d,2*d);}
    void glow(int x,int y,int d,int c){
        for(int i=4;i>=1;i--){
            g.setColor(new Color(c|((i==1?98:35)<<24),true));
            int a=d*i/3;g.fillOval(x-a,y-a,2*a,2*a);
        }
    }
    void pine(int x,int y,int h,int c,boolean snow){
        box(x-1,y-h,3,h,c);
        for(int i=0;i<5;i++){
            int top=y-h+h*i/7,bottom=top+h/3,w=h*(i+4)/34;
            tri(x,top,x-w,bottom,x+w+1,bottom,c);
            if(!snow)continue;
            line(x,top+1,x-w+1,bottom-1,ice);
            if(i%2==0){
                line(x-1,top+2,x-w+1,bottom-3,frost);
                line(x,top+2,x+w/2,top+h/8,ice);
            }
            box(x+w/3,bottom-4,2,2,ice);
        }
    }
    void panes(int x,int y,int w,int h){
        box(x-2,y-2,w+4,h+4,ink);box(x,y,w,h,gold);
        box(x+1,y+1,w-2,h-4,bulb);
        box(x+w/2,y,1,h,wood);box(x,y+h/2,w,1,wood);
        box(x-2,y+h+1,w+4,1,frost);glow(x+w/2,y+h/2,w/2,gold);
    }
    void lantern(int x,int y,int h){
        box(x-1,y-h,3,h,ink);box(x-3,y-3,7,3,iron);
        y-=h;
        box(x-4,y-8,9,10,ink);box(x-2,y-6,5,6,gold);
        box(x-1,y-6,3,5,light);box(x-5,y-9,11,2,iron);
        box(x-4,y-11,9,2,frost);
        glow(x,y-3,13,gold);
    }
    void back(){
        for(int i=0;i<17;i++)box(0,i*5,700,5,sky+0x040505*i);
        for(int i=0;i<146;i++)box(r.nextInt(700),r.nextInt(46),r.nextInt(4)==0?2:1,1,r.nextBoolean()?ice:light);
        for(int x:new int[]{108,304,538}){
            box(x-2,14,5,1,frost);box(x,11,1,7,light);
        }
        glow(434,24,24,0xfae3b4);circle(434,24,14,bulb);circle(437,21,12,0x3c5067);
        for(int x=-44;x<770;x+=38+r.nextInt(36)){
            int top=20+r.nextInt(26),b=44+top;
            tri(x-b,84,x,top,x+b,84,0x50687c);
            tri(x,top,x-12,53,x+b,84,0x334a60);
            tri(x,top,x-22,top+19,x-7,top+14,frost);
            tri(x,top,x-8,top+22,x+1,top+13,ice);
            tri(x,top,x+15,top+16,x+4,top+8,ice);
        }
        box(0,69,700,56,ice);
        for(int x=0;x<700;x+=3)pine(x,72,8+r.nextInt(18),0x395566,false);
        for(int x=0;x<700;x+=7)pine(x,77,12+r.nextInt(22),pine,false);
        box(0,76,700,39,frost);
        for(int i=0;i<104;i++)box(r.nextInt(700),r.nextInt(25)+77,4+r.nextInt(14),1,r.nextBoolean()?ice:light);
        for(int x:new int[]{0,14,25,114,129,140,151,262,271,283,408,417,561,574,678,693})
            pine(x,92-r.nextInt(8),45+r.nextInt(42),ink,true);
    }
    void gates(){
        for(int x:new int[]{44,89}){
            box(x-5,43,20,47,ink);
            box(x-3,44,16,44,wood);box(x,46,3,42,copper);
            for(int y=52;y<=84;y+=13)box(x-4,y,18,3,iron);
            box(x-5,63,20,2,ice);box(x-5,84,20,2,ice);
        }
        box(36,37,71,16,ink);box(37,39,69,10,red);
        box(39,42,66,2,copper);
        for(int i=0;i<7;i++){
            int x=38+11*i,y=(int)(54-Math.pow(i-3,2)*.5);
            box(x,y,3,4,i%2==0?0xf9cd73:0x9ae5aa);glow(x,y,7,gold);
        }
        for(int y=0;y<8;y++)box(32+y*4,36-y,80-8*y,3,y>5?light:y>3?ice:wood);
        circle(71,37,9,pine);circle(71,37,5,red);
        box(70,30,3,14,gold);box(64,36,14,3,bulb);
        lantern(34,90,17);lantern(111,90,17);
    }
    void hut(){
        pine(180,88,68,pine,true);pine(240,88,44,pine,true);
        box(181,57,57,30,ink);box(184,58,51,27,wood);
        for(int i=0;i<8;i++)box(184,56+4*i,51,1,0x925034);
        box(221,36,7,20,iron);box(219,35,11,3,frost);
        tri(171,59,208,34,247,59,ink);tri(179,58,208,38,239,58,0x70342e);
        for(int i=0;i<=37;i++){
            int y=33+i*2/3;
            box(208+i,y,3,5,ice);box(207-i,y,3,5,frost);
        }
        box(204,66,12,21,ink);box(206,66,9,20,red);box(212,76,2,2,bulb);
        panes(189,66,9,12);panes(221,66,9,12);panes(204,46,8,7);
        box(201,85,18,3,ice);box(199,88,22,2,iron);
        lantern(248,90,22);
    }
    void garage(){
        box(305,46,87,42,ink);box(308,49,81,36,0x936047);
        box(313,55,43,33,ink);
        for(int i=0;i<8;i++)box(315,57+4*i,39,3,i==1?gold:iron);
        for(int i=0;i<10;i++)box(316+4*i,61,1,3,sky);
        box(362,69,11,18,ink);box(364,71,7,5,gold);
        panes(362,56,22,8);
        box(302,41,94,12,ink);
        for(int i=0;i<10;i++)for(int k=0;k<8;k++)box(311+i*9-k,44+k,5,1,0xf5ae43);
        box(300,39,98,4,frost);box(301,42,96,1,ice);
        box(329,27,42,15,ink);box(331,29,38,10,red);
        for(int i=0;i<4;i++){box(335+i*8,33,6,2,gold);box(337+i*8,31,2,6,bulb);}
        for(int i=0;i<3;i++){box(379,74+i*5,14,5,ink);box(380,74+i*5,12,1,iron);}
        box(320,86,33,3,0x152637);
        lantern(301,89,25);lantern(397,89,18);
    }
    void bridge(){
        box(428,79,130,17,0x52859e);
        for(int i=0;i<28;i++)box(428+r.nextInt(122),79+r.nextInt(15),6+r.nextInt(5),1,r.nextBoolean()?ice:frost);
        for(int x=436;x<552;x+=27){
            box(x,69,5,22,wood);box(x,71,2,17,copper);
            if(x<531){
                line(x,89,x+27,72,ink);line(x,90,x+27,73,ink);line(x,72,x+27,89,wood);
            }
            box(x-2,91,9,1,ice);
        }
        box(430,68,124,5,wood);box(430,67,124,2,frost);
        box(430,58,124,2,wood);box(430,56,124,2,frost);
        for(int x=432;x<555;x+=10)box(x,58,2,10,wood);
        lantern(437,68,17);lantern(491,68,36);lantern(544,68,17);
        line(437,42,469,45,ink);line(469,45,491,24,ink);
        line(491,24,513,45,ink);line(513,45,544,42,ink);
        for(int x=0;x<=26;x+=5){
            box(x+439,44+x/10,2,3,gold);box(542-x,44+x/10,2,3,bulb);
        }
    }
    void mine(){
        tri(578,87,626,57,683,87,iron);
        tri(583,83,619,56,627,64,ice);
        for(int i=0;i<4;i++){
            line(611+i,88,622+i,39,ink);line(649+i,88,638+i,39,ink);
            line(616+i,54,660+i,86,wood);
        }
        for(int i=0;i<4;i++){
            int y=43+i*11;
            line(622-i*2,y,641+i*2,y+11,ink);line(640+i*2,y,620-i*2,y+11,wood);
            box(618-i*2,y,26+i*4,2,ink);
        }
        box(614,25,34,19,ink);box(616,27,30,14,red);box(611,24,40,4,frost);
        panes(619,30,24,9);
        circle(639,20,7,ink);circle(639,20,5,iron);circle(639,20,2,gold);
        line(639,13,677,63,ink);line(638,13,676,63,ink);
        box(581,66,34,20,wood);box(578,64,40,3,frost);
        box(589,70,19,17,ink);box(586,69,25,2,copper);
        for(int x=0;x<2;x++)line(595+x*9,85,590+x*19,93,ink);
        lantern(583,88,23);lantern(665,88,16);
    }
    void draw(){
        back();gates();hut();garage();bridge();mine();
        for(int x=0;x<700;x++){
            int y=(int)(95+1.6*Math.sin(x*.078)+1.2*Math.sin(x*.034));
            box(x,y,1,6,frost);box(x,y+3,1,5,ice);box(x,y+5,1,52,0x0d2937);
        }
        box(65,109,570,2,0xbd8e5e);
        for(int x=70;x<700;x+=140){
            circle(x,110,8,ink);circle(x,110,7,0xb88c55);circle(x,110,6,0x263e48);
            box(x-56,146,112,1,0x274551);
        }
        for(int i=0;i<80;i++)box(r.nextInt(695),125+r.nextInt(26),2,1,0x16323f);
        for(int i=0;i<14;i++){
            int w=13-(int)Math.round(Math.sqrt(13*13-(13-i)*(13-i)));
            for(int j=0;j<w;j++)for(int x:new int[]{j,699-j})for(int y:new int[]{i,151-i})
                plate.setRGB(x,y,0);
        }
        g.dispose();
    }
    public static void main(String[] args)throws Exception{
        var a=new WinterLine();
        a.draw();
        ImageIO.write(a.plate,"png",new File(args[0]));
    }
}
