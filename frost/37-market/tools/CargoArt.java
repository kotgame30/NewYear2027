import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;

/** Portable item sculpts with a separate readable 16px inventory cut. Run from 37-market. */
public final class CargoArt {
    static final Path FILES=Path.of("resources/assets/frostmarket");
    static final Path MODELS=FILES.resolve("models/item");
    static final Path TEXTURES=FILES.resolve("textures/item");
    static final List<String> cubes=new ArrayList<>();
    static final List<Integer> palette=new ArrayList<>();
    static BufferedImage sheet;
    static Graphics2D g;
    static final int PAPER=0xf5dfb6,INK=0x291e27,STAMP=0xa63431,TIN=0x93aaad,
        FOIL=0xffefcf,BRASS=0xb17332,GLINT=0xffcc67,OX=0x7d1f2c,EDGE=0x451b28,
        WINE=0x9d2932,SEA=0x236461,DEEP=0x13363f,JADE=0x539f91;
    static String num(double n){return n==(int)n?Integer.toString((int)n):Double.toString(Math.round(n*1000)/1000d);}
    static String vector(double a,double b,double c){return "["+num(a)+","+num(b)+","+num(c)+"]";}
    static void canvas(){
        cubes.clear();palette.clear();
        sheet=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
        g=sheet.createGraphics();r(0,0,64,64,INK);
    }
    static void r(int x,int y,int w,int h,int color){g.setColor(new Color(color));g.fillRect(x,y,w,h);}
    static String uv(int x,int y,int w,int h){
        return "["+num(x/4d)+","+num(y/4d)+","+num((x+w)/4d)+","+num((y+h)/4d)+"]";
    }
    static String mat(int color){
        if(!palette.contains(color))palette.add(color);
        int i=palette.indexOf(color);
        if(i>=32)throw new IllegalArgumentException("swatches");
        int x=i%16*4,y=56+i/16*4;
        r(x,y,4,4,color);
        return uv(x+1,y+1,2,2);
    }
    static void box(double a,double b,double c,double d,double e,double f,int color){
        prism(a,b,c,d,e,f,mat(color),mat(color),mat(color),mat(color),mat(color));
    }
    static void prism(double a,double b,double c,double d,double e,double f,String front,String rear,String wall,String top,String bottom){
        var faces=new ArrayList<String>();
        var uvs=List.of(front,rear,wall,wall,top,bottom);int i=0;
        for(var face:List.of("south","north","west","east","up","down"))
            faces.add("\""+face+"\":{\"uv\":"+uvs.get(i++)+",\"texture\":\"#coat\"}");
        cubes.add("    {\"from\":"+vector(a,b,c)+",\"to\":"+vector(d,e,f)+",\"faces\":{"+String.join(",",faces)+"}}");
    }
    static void save(String id,double size)throws Exception{
        g.dispose();
        ImageIO.write(sheet,"png",TEXTURES.resolve(id+"_body.png").toFile());
        Files.writeString(MODELS.resolve(id+"_icon.json"),"""
            {
              "parent": "minecraft:item/generated",
              "textures": { "layer0": "frostmarket:item/%s" }
            }
            """.formatted(id));
        String model="""
            {
              "gui_light": "front",
              "ambientocclusion": false,
              "textures": { "particle": "frostmarket:item/%s", "coat": "frostmarket:item/%s_body" },
              "display": {
                "firstperson_righthand": { "rotation": [0,-19,-10], "translation": [-0.55,3.8,-1.7], "scale": [%s,%s,%s] },
                "firstperson_lefthand": { "rotation": [0,-19,-10], "translation": [-0.55,3.8,-1.7], "scale": [%s,%s,%s] },
                "thirdperson_righthand": { "rotation": [10,0,0], "translation": [0,3,1], "scale": [0.68,0.68,0.68] },
                "thirdperson_lefthand": { "rotation": [10,0,0], "translation": [0,3,1], "scale": [0.68,0.68,0.68] },
                "head": { "translation":[0,11,0], "scale": [0.65,0.65,0.65] },
                "ground": { "translation":[0,3,0], "scale": [0.55,0.55,0.55] },
                "fixed": { "rotation": [0,-12,0], "translation": [0,0,0], "scale":[1,1,1] },
                "gui": { "rotation": [12,25,0], "scale":[0.92,0.92,0.92] }
              },
              "elements": [
            %s
              ]
            }
            """.formatted(id,id,num(size),num(size),num(size),num(size),num(size),num(size),String.join(",\n",cubes));
        Files.writeString(MODELS.resolve(id+".json"),model);
    }
    static void seal(int x,int y){
        g.translate(x,y);
        r(1,0,7,9,0x84232b);r(0,1,9,7,0x9c202a);r(1,1,6,6,0xc64133);
        r(2,2,1,4,GLINT);r(3,1,3,1,GLINT);r(6,2,1,4,BRASS);r(3,6,3,1,BRASS);
        r(4,2,1,3,GLINT);
        g.translate(-x,-y);
    }
    static void key(int x,int y,int light,int dark){
        g.translate(x,y);
        r(2,0,5,2,light);r(2,7,5,2,dark);
        r(0,2,2,5,light);r(7,2,2,5,dark);
        r(1,1,2,2,light);r(6,1,2,2,light);r(1,6,2,2,dark);r(6,6,2,2,dark);
        r(8,3,11,3,dark);r(8,3,11,1,light);
        r(14,5,2,3,light);r(17,5,2,2,dark);
        g.translate(-x,-y);
    }
    static void pack()throws Exception{
        canvas();
        // Oxblood lacquer, worn foil along the seam, one raised brass key.
        r(0,0,48,36,OX);
        r(0,0,24,36,WINE);r(0,0,1,35,0xd36546);r(23,0,1,36,0x6a202c);
        for(int i=1;i<=5;i++){
            int y=i*5;
            r(1,y,2,1,0xb03d36);r(21,y-1,2,1,0x822232);
        }
        for(int x:new int[]{0,24}){
            r(x,1,24,3,BRASS);r(x,2,24,1,GLINT);
            r(x,28,24,7,PAPER);r(x,27,24,1,GLINT);r(x,34,24,1,BRASS);
            r(x+4,30,15,1,EDGE);r(x+6,32,12,1,BRASS);
        }
        r(3,7,18,1,0xc8613e);r(5,24,14,1,BRASS);r(8,22,8,1,GLINT);
        key(3,12,0x552035,EDGE);key(2,11,0xffdc83,0xde8f41);
        r(27,8,18,1,GLINT);r(29,10,14,1,BRASS);r(28,14,16,8,PAPER);
        for(int x=29;x<43;x+=2)r(x,15,x%3==0?2:1,5,INK);
        r(49,0,13,35,EDGE);r(50,0,10,33,OX);r(55,0,4,30,BRASS);
        r(55,4,3,19,GLINT);r(55,11,2,4,FOIL);r(50,28,11,6,PAPER);
        prism(2.6,1.25,5.3,13.4,11.9,10.7,uv(0,0,24,36),uv(24,0,24,36),uv(49,0,13,35),mat(FOIL),mat(EDGE));
        box(2.5,1.18,5.21,13.5,1.54,10.79,EDGE);
        box(2.6,11.92,5.3,13.4,12.11,10.7,EDGE);
        box(2.5,12.11,5.21,13.5,12.4,10.79,GLINT);
        box(2.45,12.4,5.18,13.55,13.84,10.82,OX);
        box(2.61,13.84,5.35,13.39,14.18,10.65,BRASS);
        box(3.13,14.18,5.72,12.87,14.42,10.29,FOIL);
        box(3.11,12.7,10.815,4.35,13.54,10.835,0xc36142);
        for(int i=0;i<2;i++){
            double x=7.1+i*2.7;
            box(x,14.43,7.27,x+1.66,15.37+i*.4,8.94,PAPER);
            box(x-.04,15.15+i*.4,7.23,x+1.7,15.7+i*.4,8.98,0xcd853a);
        }
        save("rainy_pack",.323);
    }
    static void glass(int x,boolean label){
        g.translate(x,0);
        r(0,0,24,32,DEEP);r(1,1,22,30,SEA);r(2,2,18,27,0x184848);
        r(1,1,2,27,JADE);r(2,2,1,5,0xa2e1cd);r(4,4,1,22,0x2d6965);
        r(21,1,2,27,0x173b40);r(4,29,17,1,0x337974);
        for(int i=0;i<24;i++){
            int y=9-i/5;r(i,y,1,17,BRASS);r(i,y+1,1,15,i<2||i>21?0xc68a54:PAPER);
            if(i>=4&&i<19){r(i,y+3,1,1,DEEP);r(i,y+12,1,1,BRASS);}
            if(i>=7&&i<=16)r(i,y+14,1,1,0xb17f52);
        }
        if(label)seal(8,11);
        else for(int i=0;i<4;i++)r(5,12+i*2,15-i,1,i==0?WINE:DEEP);
        r(2,9,1,14,0xffe6be);
        g.translate(-x,0);
    }
    static void reserve()throws Exception{
        canvas();glass(0,true);glass(24,false);
        r(48,0,16,32,SEA);r(49,2,2,27,0x194547);r(59,1,2,28,JADE);
        for(int i=0;i<16;i++){
            int y=6+i/5;r(48+i,y,1,17,BRASS);r(48+i,y+1,1,15,0xc98e59);
        }
        // Chamfered glass, rolled neck, paper band and a broken wax seal.
        box(4.87,.52,5.51,11.13,.91,10.49,DEEP);
        box(4.59,.91,5.37,11.41,1.34,10.63,0x397d75);
        prism(4.46,1.34,5.23,11.54,10.13,10.77,uv(0,0,24,32),uv(24,0,24,32),uv(48,0,16,32),mat(SEA),mat(DEEP));
        box(4.79,10.13,5.44,11.21,10.74,10.56,0x478b80);
        box(5.43,10.74,5.91,10.57,11.27,10.09,SEA);
        box(6.23,11.27,6.41,9.77,11.68,9.59,JADE);
        box(6.67,11.68,6.66,9.33,14.4,9.34,DEEP);
        box(6.88,11.72,9.337,7.19,14.32,9.36,JADE);
        box(6.52,12.41,6.5,9.48,13.09,9.5,GLINT);
        box(6.41,13.61,6.4,9.59,14.1,9.6,STAMP);
        box(6.19,14.09,6.15,9.81,15.46,9.85,BRASS);
        box(6.17,14.32,6.14,9.83,14.67,9.86,GLINT);
        box(6.34,15.46,6.3,9.66,15.72,9.7,GLINT);
        box(8.35,12.08,9.52,9.29,14.11,9.66,OX);
        box(8.25,12.68,9.63,9.22,14.11,9.77,0xce4038);
        save("house_reserve",.427);
    }
    static void gift()throws Exception{
        canvas();
        box(2,1.6,2,14,10.3,14,SEA);
        box(2,1.1,2,14,1.61,14,DEEP);
        box(1.7,9.3,1.7,14.3,11.5,14.3,0x40877b);
        box(1.67,9.22,1.67,14.33,9.51,14.33,GLINT);
        for(int i=0;i<2;i++){
            double a=6.9,b=9.1;
            box(i==0?a:1.55,1.04,i==0?1.55:a,i==0?b:14.45,11.63+i*.06,i==0?14.45:b,STAMP);
            box(i==0?a:1.5,1.06,i==0?1.5:a,i==0?a+.36:14.5,11.7+i*.06,i==0?14.5:a+.36,GLINT);
        }
        box(6.8,11.61,6.8,9.2,13.68,9.2,BRASS);
        for(int d:new int[]{-1,1}){
            double x=8+d*3.13;
            box(x-1.6,11.8,7.2,x+1.6,12.35,8.8,WINE);
            box(x-1.56,13.46,7.23,x+1.56,14.36,8.77,STAMP);
            box(x-.44+d*1.6,12.1,7.11,x+.44+d*1.6,13.88,8.89,0xcf4c30);
            box(x-.4-d*1.21,12.29,7.1,x+.4-d*1.21,13.72,8.9,OX);
        }
        save("grand_box",.311);
    }
    static void stamp()throws Exception{
        canvas();
        // Bulb handle, spring, worn nameplate and a raised pad underneath.
        box(1,1.13,3.8,15,1.72,12.2,OX);
        box(1.08,1.72,3.86,14.92,2.38,12.14,INK);
        box(.93,2.38,3.7,15.07,4.23,12.3,BRASS);
        box(1.22,4.23,3.92,14.78,4.59,12.08,GLINT);
        box(4,2.57,12.27,12,4.08,12.34,PAPER);
        for(int i=0;i<7;i++)box(4.87+i,2.86,12.35,5.54+i,3.34+(i%3)*.2,12.37,OX);
        box(5.44,4.59,5.44,10.56,5.52,10.56,TIN);
        box(6.3,5.5,6.3,9.7,8.31,9.7,INK);
        for(int i=0;i<3;i++)box(6.03,5.85+i*.86,6.03,9.97,6.2+i*.86,9.97,BRASS);
        box(5.42,8.2,5.42,10.58,9.01,10.58,EDGE);
        box(5.8,9,5.8,10.2,11.29,10.2,OX);
        box(4.89,11.27,4.89,11.11,12.4,11.11,WINE);
        box(4.19,12.38,4.19,11.81,14.68,11.81,STAMP);
        box(5,14.68,5,11,15.36,11,0xd95641);
        box(5,12.82,11.8,6.36,14.2,11.84,0xeb7650);
        save("claim_stamp",.352);
    }
    public static void main(String[] args)throws Exception{pack();reserve();gift();stamp();}
}
