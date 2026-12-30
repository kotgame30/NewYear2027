import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import static java.lang.StrictMath.*;

/** A narrow pilot flame with a stationary ice star, readable through one lit face at a distance. */
public final class BakeLamp {
    static final int SIZE=32,FRAMES=16;
    static final int[] TONES={0x101a2b,0x102943,0x154268,0x115e87,0x0b80a6,0x10a1c8,0x36c8e4,
        0x5fe8ee,0x93f6fc,0xc0fbff,0xe2ffff,0xf5ffff};
    static double sq(double x){return x*x;}
    static int pixel(int x,int y,int frame){
        double t=2*PI*frame/FRAMES;
        double dx=x-15.5,dy=y-16.5;
        double pulse=.5+.5*cos(t-.7);
        double glint=sin(.86*x+1.3*(x/4)+.44*sin(y*.18+t));
        double d=sq(dx/15)+sq(dy/19);
        double light=1.5+5.9*exp(-1.7*d)+glint*.49+pulse*.78-abs(dy)*.055;
        if(y<3||y>28)light-=1.4;
        if(x==2||x==4||x==28)light+=y>4&&y<24?1.15:0;
        if(x<2||x>29)light-=1.35;
        double flame=x-15.5-sin(t+.12*y)*min(3.,max(0.,(19-y)*.25));
        if(y>=6&&y<=24&&abs(flame)<(1.+(y-5)*.37)*min(1.,(25-y)/5.))light+=.8;
        if(abs(dx)+abs(dy)<8.7&&abs(dx)+abs(dy)>7.1)light+=1.2;
        if(abs(dx)<1.&&abs(dy)<9+pulse||abs(dy)<1.&&abs(dx)<8||abs(dx)+abs(dy)<5.2)light=11;
        for(int i=0;i<4;i++){
            int u=(int)floor((2.+i*7.+t*4/PI)%8.);
            int v=(i<2?6:23)+(i%2)*2+(int)round(1.5*sin(t+i*1.3));
            if(x==v&&y==23-i*4-u&&u>0&&u<7)light+=2.1;
        }
        if(y>=26&&abs(dx)<(y==26?2:4))light=1;
        if(y==25&&abs(dx)<3)light=9;
        return TONES[max(0,min(TONES.length-1,(int)floor(light)))];
    }
    public static void main(String[] args)throws Exception{
        var image=new BufferedImage(SIZE,SIZE*FRAMES,BufferedImage.TYPE_INT_RGB);
        for(int k=0;k<FRAMES;k++)for(int y=0;y<SIZE;y++)for(int x=0;x<SIZE;x++)
            image.setRGB(x,k*SIZE+y,pixel(x,y,k));
        var out=Path.of(args[0],"assets","frostdeath","textures","block");
        Files.createDirectories(out);
        ImageIO.write(image,"png",out.resolve("home_glass.png").toFile());
        Files.writeString(out.resolve("home_glass.png.mcmeta"),"{\"animation\":{\"frametime\":2,\"interpolate\":true}}\n");
    }
}
