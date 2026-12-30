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
        String base=switch(id){case "uncorked"->"house_reserve";case "pack_open"->"rainy_pack";
            case "ember","ash"->"cigarette";default->id;};
        if(base.equals(id))Files.writeString(MODELS.resolve(id+"_icon.json"),"""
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
            """.formatted(base,id,num(size),num(size),num(size),num(size),num(size),num(size),String.join(",\n",cubes));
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
    static void pack(int state)throws Exception{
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
        // Four staggered gold filters over torn foil. Tabs are held by the strip at the back.
        prism(2.85,1.3,5.91,13.15,10.31,10.09,uv(0,0,24,36),uv(24,0,24,36),uv(49,0,13,35),mat(EDGE),mat(EDGE));
        box(2.76,1.22,5.85,13.24,1.56,10.15,BRASS);
        box(2.81,10.31,5.87,13.19,10.66,10.13,0x552436);
        box(2.77,10.66,5.82,13.23,10.92,10.18,FOIL);
        box(2.91,10.92,6.08,13.09,11.02,9.91,0x26202b);
        box(2.84,10.92,5.88,13.16,11.58,6.16,0xadada5);
        // Lid stands up behind the sticks. Empty packet keeps a bent corner.
        box(2.87,11.58,5.88,13.13,13.92,6.17,WINE);
        box(3.12,11.61,6.17,12.88,13.74,6.23,PAPER);
        box(3.04,13.91,5.83,12.96,14.14,6.24,BRASS);
        box(3.98,10.76,5.71,5.31,state==0?14.16:11.37,5.86,0x8eabb7);
        box(4.09,10.77,5.65,4.34,state==0?14.14:11.38,5.72,0xf9dc92);
        for(int i=0;i<5;i++){
            int h=Math.abs(2-i);
            box(2.89+2.04*i,10.68,9.84,4.91+2.04*i,11.11+.36*h,10.15,h==2?PAPER:0xfff7df);
        }
        if(state==2){
            box(3,10.96,6.16,3.54,12.36,9.83,0xa7adb8);
            box(3.54,11.37,7.23,5.96,11.75,9.83,0xebd4ab);
            box(12.54,10.96,6.18,13.13,11.85,9.82,0xedcaa4);
        }else for(int i=0;i<4;i++){
            double x=3.36+2.38*i,z=7.21+(i%2)*.31;
            double top=13.8+(i==2?1.8:i==0?.56:i==1?-.61:.25);
            if(i==2&&state==1)top+=2.67;
            box(x,10.97,z,x+1.97,top-1.6,z+1.98,0xfff6df);
            box(x-.02,top-1.6,z-.02,x+1.99,top-1.36,z+2,0xbc743a);
            box(x,top-1.36,z,x+1.97,top,z+1.98,0xefaa55);
            box(x+.21,top,z+.21,x+1.76,top+.09,z+1.77,0xffe6ba);
        }
        if(state==0){
            box(4.04,11.15,9.47,4.36,14.65,9.64,0x8eabb7);
            box(4.03,14.53,5.78,4.4,14.7,9.93,0xffdc83);
        }
        save(state==2?"paper_case":state==1?"pack_open":"rainy_pack",.36);
    }
    static void smoke(int step)throws Exception{
        canvas();
        double tip=step==0?15.3:step==1?14:10.45;
        // The filter stays fixed in the grip as the paper burns down.
        box(7.23,1.05,7.23,8.77,4.86,8.77,0xc68341);
        box(7.25,1.15,8.77,7.96,4.85,8.8,0xe7a258);
        for(int i=0;i<3;i++)box(7.52+i*.33,1.79+i*.88,8.805,7.68+i*.33,2+i*.88,8.84,PAPER);
        box(7.31,.91,7.31,8.69,1.05,8.69,0xf9dcc1);
        box(7.22,4.86,7.22,8.78,5.13,8.78,0x5b2035);
        box(7.2,5.13,7.2,8.8,5.49,8.8,0xf6c84c);
        box(7.24,5.49,7.24,8.76,tip-.21,8.76,0xfff5df);
        box(7.23,5.53,7.36,7.24,tip-.32,7.51,0xd4bfac);
        if(step==0)box(7.36,tip-.21,7.36,8.64,tip,8.64,0x603e33);
        else{
            box(7.22,tip-.21,7.22,8.78,tip+.08,8.78,0x693331);
            box(7.27,tip+.08,7.27,8.73,tip+.34,8.73,0xff6021);
            box(7.34,tip+.34,7.34,8.68,tip+.65,8.68,0x786c72);
            box(7.77,tip+.65,7.39,8.66,tip+.99,8.67,0xaaa19b);
        }
        save(step==0?"cigarette":step==1?"ember":"ash",.265);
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
    static void reserve(boolean open)throws Exception{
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
        if(open){
            box(6.48,14.09,6.53,9.52,14.65,9.47,JADE);
            box(6.93,14.65,6.93,9.07,14.69,9.07,0x151821);
        }else{
            box(6.19,14.09,6.15,9.81,15.46,9.85,BRASS);
            box(6.17,14.32,6.14,9.83,14.67,9.86,GLINT);
            box(6.34,15.46,6.3,9.66,15.72,9.7,GLINT);
        }
        box(8.35,12.08,9.52,9.29,14.11,9.66,OX);
        box(8.25,12.68,9.63,9.22,14.11,9.77,0xce4038);
        save(open?"uncorked":"house_reserve",.405);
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
    static void bundles()throws Exception{
        int[] cloth={0x326850,0x854559,0x85502e,0x463863,0x296364,0x39517c};
        int[] cuff={0xcc3137,0xf18575,0xe68c32,0xc08ceb,0xe6572f,0x76adbc};
        String[] names={"grinch","sable","beaver","crow","yeti","walrus"};
        for(int i=0;i<6;i++)bale("bale_"+names[i],cloth[i],cuff[i],i);
    }
    static void emblem(int x,int y,int type){
        switch(type){
            case 0->{
                r(x-1,y,16,12,EDGE);r(x,y,14,10,PAPER);
                for(int k=0;k<6;k++){r(x+k,y+k,2,1,BRASS);r(x+12-k,y+k,2,1,BRASS);}
                r(x+5,y+4,4,4,WINE);r(x+6,y+4,2,1,STAMP);
            }
            case 1->{
                r(x,y,14,11,EDGE);r(x+2,y-1,10,14,GLINT);
                r(x+3,y+1,7,10,BRASS);r(x+4,y,2,9,PAPER);r(x+7,y,2,10,FOIL);
                r(x,y-1,14,2,0xf9856b);r(x,y+10,14,2,STAMP);
                r(x+11,y+4,4,2,PAPER);r(x+13,y+6,3,2,PAPER);
            }
            case 2->{
                r(x,y-1,14,14,0x3e3231);r(x+1,y,12,11,0x7d919e);
                r(x+1,y,12,2,0xdbe8d9);r(x+2,y+2,2,7,TIN);r(x+4,y+2,5,7,0x4b6170);
                r(x+9,y+3,2,6,0xcde3e1);r(x+7,y+6,5,2,PAPER);
            }
            case 3->{
                r(x+1,y+7,9,6,INK);r(x+3,y+4,6,3,DEEP);r(x+2,y+4,8,2,GLINT);
                r(x+2,y+8,2,3,0xba9cd8);
                for(int j=0;j<9;j++){r(x+6+j,y+8-j,3,1,PAPER);if(j>2)r(x+6+j,y+6-j,3,2,FOIL);}
            }
            case 4->{
                r(x+2,y+5,9,8,OX);r(x+3,y+4,8,8,STAMP);r(x+5,y+1,5,9,0xf3542d);
                r(x+5,y-2,2,6,0xff7831);r(x+10,y+3,3,8,0xeb452a);
                r(x+4,y+8,7,5,GLINT);r(x+6,y+5,3,8,GLINT);r(x+7,y+9,3,3,FOIL);
            }
            case 5->{
                r(x+3,y+3,9,7,0x193844);r(x+1,y+5,13,4,0x70b6ba);
                r(x+3,y+3,8,4,0x8dd9db);r(x+4,y+7,7,3,FOIL);r(x+4,y+4,2,2,INK);
                r(x+13,y+3,2,7,0xf38f69);r(x+7,y+1,4,2,STAMP);
            }
        }
    }
    static void bale(String name,int cloth,int cuff,int type)throws Exception{
        canvas();
        int seam=0x291e1a,strap=0xa66636;
        for(int j=0;j<32;j++){
            r(0,j,48,1,j<3?cuff:j==31?seam:cloth);
            for(int i=0;i<48;i+=9)if(j>4&&j%4==0)r(i+(j/4)%2*4,j,3,1,cloth+0x101010);
        }
        for(int i=1;i<48;i+=4)r(i,4,2,1,PAPER);
        r(13,6,22,22,seam);r(14,7,20,19,BRASS);r(15,8,18,17,cloth-0x101010);
        emblem(17,11,type);
        var face=uv(0,0,48,32);
        prism(1.81,3.8,3.59,14.19,11.31,12.41,face,face,mat(cloth),mat(seam),mat(seam));
        box(1.65,3.44,3.45,14.35,4.35,12.55,seam);
        box(1.72,10.8,3.52,14.28,11.66,12.48,cuff);
        for(double x:new double[]{2,12.75}){
            box(x,4.1,3.25,x+1.25,10.78,12.75,strap);
            for(double z:new double[]{3.13,12.48}){
                box(x-.24,6.1,z,x+1.5,8.52,z+.39,seam);
                box(x-.13,6.35,z-.13,x+1.39,8.4,z+.54,BRASS);
                box(x+.25,6.93,z-.17,x+1.04,7.83,z+.57,GLINT);
            }
            box(x-.12,11.67,4.1,x+1.38,11.92,11.9,BRASS);
        }
        // The silhouette identifies the contents even when the label faces away.
        switch(type){
            case 0->{
                for(int j=0;j<4;j++){
                    double y=11.4+j*.48;
                    box(2.9+j%2*.5,y,4.7,12.22+j%2*.48,y+.46,11.6,j%2==0?PAPER:FOIL);
                }
                box(6.6,13.3,4.7,7.8,13.46,11.6,OX);
            }
            case 1->{
                for(double x:new double[]{3.2,8.7}){
                    box(x,11.31,5.9,x+4.4,13.4,10.1,PAPER);
                    for(int k=0;k<4;k++)box(x+.5*k,12.34,6.05,x+.5*k+.26,13.54,10,GLINT);
                    box(x-.2,13.42,5.7,x+4.6,13.96,10.3,OX);
                }
            }
            case 2->{
                for(int j=0;j<4;j++)box(3.2,11.37,4.7+1.8*j,12.8,12.5+j%3*.45,6.4+1.8*j,j%2==0?TIN:0x566373);
                box(7.5,11.35,4.27,8.4,13.47,11.7,INK);
            }
            case 3->{
                for(double x:new double[]{4.,8.,12.}){
                    box(x-1.6,11.4,6,x+1.6,12.5,10,DEEP);box(x-.89,12.5,7,x+.89,13.98,9,0x665482);
                    box(x-1,13.98,6.89,x+1,14.5,9.12,GLINT);
                }
            }
            case 4->{
                for(int j=0;j<6;j++){
                    int x=3+j%3*3,z=5+j/3*3;
                    box(x,11.4,z,x+2.9,12.7+(j*7%5)*.37,z+2.9,j%2==0?0x373444:0x232232);
                }
                box(2.5,12.2,4.2,13.5,12.76,4.95,BRASS);
            }
            case 5->{
                for(int j=0;j<3;j++){
                    double x=3.8+3.1*j;
                    box(x,11.4,5,x+1.93,12.5,10.6,0x639ca5);
                    box(x,12.45,8.9,x+2.3,13.3,11.6,TIN);
                    box(x,13.3,10.1,x+1,14.22,11.6,cuff);
                    box(x+1.42,13.3,10.1,x+2.36,14.06,11.6,0xd76648);
                }
            }
        }
        // A loop under the bottom leaves the latch and protruding stock readable.
        box(5.2,3.17,3.47,6.15,3.46,12.52,BRASS);
        box(9.85,3.17,3.47,10.8,3.46,12.52,BRASS);
        save(name,.515);
        sheet=new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);g=sheet.createGraphics();
        r(4,4,24,24,INK);r(2,7,28,18,INK);r(3,8,26,16,cloth);
        r(4,5,24,3,cuff);r(5,25,22,2,BRASS);r(6,23,20,2,seam);
        for(int x:new int[]{5,24}){
            r(x,5,3,21,strap);r(x,6,2,15,GLINT);r(x-1,12,5,5,EDGE);r(x,13,3,3,GLINT);
        }
        r(9,8,14,15,cloth-0x101010);emblem(9,10,type);r(6,4,19,1,FOIL);
        g.dispose();ImageIO.write(sheet,"png",TEXTURES.resolve(name+".png").toFile());
    }
    public static void main(String[] args)throws Exception{
        bundles();if(args.length>0&&args[0].equals("bales"))return;
        for(int i=0;i<3;i++){pack(i);smoke(i);}
        reserve(false);reserve(true);
        if(args.length>0&&args[0].equals("pocket"))return;
        gift();stamp();
    }
}
