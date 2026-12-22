package privateatlas;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/** Ink, cloth and paper shared by the folio, notes, route, proof and underground drawing. */
@EventBusSubscriber(modid=PrivateAtlas.ID,value=Dist.CLIENT)
final class Stationery {
    static final int PAPER=0xffeedfbf, LIGHT=0xffffefcb, DARK=0xff172c33, BLUE=0xff254956, TEAL=0xff205951,
        GOLD=0xffdbaa5f, RED=0xff963f2d, INK=0xff283940, MUTED=0xff625542, RULE=0xffb5a17c, MIST=0xffe6d3ac,
        WHITE=0xfffff3d9, DRAFT=0xff1d3845;
    static final int[] TYPES={0xff365669,0xff286456,0xffa53e2b,0xff845c27,0xff50416a,0xff833d51};
    static final String[] ICONS={
        "...###.../.#######./.##...##./##..#..##/##.###.##/.##...##./..#####../...###.../....#....",
        "....#..../...###.../...#.#.../..##.##../..#.#.#../.##.#.##./.#.###.#./##.#.#.##/#########",
        "....#..../...###.../...#.#.../..#.#.#../..#.#.#../.#..#..#./.#.....#./#...#...#/#########",
        ".#####.../....###../....####./...##.###/..##...##/.##.....#/##......./#......#./.....###.",
        "...###.../.#######./##.....##/##..#..##/#..###..#/#....##.#/#...##..#/#..##...#/##.....##",
        ".#######./##.....##/#.......#/#########/#..###..#/#...#...#/#.......#/#.......#/#########",
        "#.......#/######..#/##.#.#.##/##.#.#.##/##.#.#.##/##.#.#.##/##.#.#.##/#.#####.#/#...#...#",
        "....#..../...###.../..#.#.#../.#..#..#./#..###..#/.##.#.##./....#..../...###.../..#####..",
        "..###..../.##.##.../##...##../#.....##./###.#####/#.#.....#/#.#..#..#/#.#.###.#/#########",
        ".#######./.#.....#./###.##.#./.#.....#./###.##.#./.#.....#./###.##.#./.#.....#./.#######.",
        "......##./.....#.##/......##./.......#./..#####../.#......./.##....../##.#...../.##......",
        "...######/...#....#/#######.#/#..#..#.#/#..####.#/#.....###/#....#.../#....#.../######...",
        "....#..../..#####../.#..#..#./.#.....#./###.#.###/.#.....#./.#..#..#./..#####../....#....",
        "....#..../....#..../....#..../....#..../#########/....#..../....#..../....#..../....#....",
        "........./........./........./........./#########/........./........./........./........./.........",
        "#.......#/.#.....#./..#...#../...#.#.../....#..../...#.#.../..#...#../.#.....#./#.......#",
        "....#..../...###.../..#####../.##.#.##./##..#..##/....#..../....#..../....#..../....#....",
        "....#..../....#..../....#..../....#..../##..#..##/.##.#.##./..#####../...###.../....#....",
        "......###/.....#.##/....#.#.#/...#.#.#./..#.#.#../.#.#.#.../.##.#..../####...../##.......",
        "..#####../..#...#../..#...#../#########/#.......#/#...#...#/#...#...#/#.......#/#########",
        "...#...../...##..#./..###..#./..#.####./.##.#.##./##..#..##/#..###..#/.##...##./..#####..",
        ".....##../....#..#./...#...#./..#.#.#../.#...#.../##..#..../#..#...../###....../#........",
        "....#..../...##..../..###..../.####..../#########/.####..../..###..../...##..../....#....",
        "....#..../....##.../....###../....####./#########/....####./....###../....##.../....#....",
        "...#...../..###..#./..#.#.###/.##.###.#/.#..##..#/#....#..#/#.......#/#########/.........",
        "..#....../..######./..#####../..####.../..######./..#....../..#....../..#....../.###.....",
        "........./...##..##/...##..##/..##..##./..##..##./.##..##../.##..##../##..##.../.........",
        "....#..../.#.###.#./.##...##./.#..#..#./##.###.##/.#..#..#./.##...##./.#.###.#./....#....",
        "#.......#/##.....##/.#######./.#######./.#..#..#./.#######./..#.#.#../..#####../...#.#..."
    };
    static final int FLAG=25,BREAK=26;
    private static final String[][] ROWS=java.util.Arrays.stream(ICONS).map(s->s.split("/")).toArray(String[][]::new);
    private static ResourceLocation paper,plan;
    @SubscribeEvent static void reload(RegisterClientReloadListenersEvent e){
        e.registerReloadListener((ResourceManagerReloadListener) mgr->{
            var tm=Minecraft.getInstance().getTextureManager();
            BookArt.release();
            if(paper!=null)tm.release(paper);if(plan!=null)tm.release(plan);paper=plan=null;
        });
    }
    private static ResourceLocation grain(boolean cave){
        if(cave?plan!=null:paper!=null)return cave?plan:paper;
        var rng=new Random(42491);var img=new NativeImage(512,256,false);
        int base=cave?DRAFT:PAPER;
        for(int z=0;z<256;z++)for(int x=0;x<512;x++){
            int d=(int)(2.1*Math.sin(z*0.126+x*0.04)+1.4*Math.cos(x*0.17+Math.sin(z*0.1)*2)+rng.nextGaussian()*3.2);
            if(rng.nextInt(89)==0)d-=12;
            int col=0xff000000;
            for(int i=0;i<3;i++)col|=Math.clamp(((base>>(16-i*8))&255)+d,0,255)<<(8*i);
            img.setPixelRGBA(x,z,col);
        }
        var id=Minecraft.getInstance().getTextureManager().register("atlas_grain",new DynamicTexture(img));
        if(cave)plan=id;else paper=id;return id;
    }
    static void paper(GuiGraphics g,int x,int y,int w,int h,boolean cave){
        RenderSystem.setShaderColor(1,1,1,1);
        g.blit(grain(cave),x,y,w,h,0f,0f,512,256,512,256);
        g.fillGradient(x,y,x+w,y+12,0x30352112,0x00352112);
        g.fillGradient(x,y+h-14,x+w,y+h,0x00352112,0x30352112);
    }
    static void icon(GuiGraphics g,int index,int x,int y,int ink){
        if(index<0)return;
        var rows=ROWS[index];
        for(int j=0;j<rows.length;j++){
            var row=rows[j];
            for(int i=0;i<row.length();i++)if(row.charAt(i)=='#'){
                int start=i;
                while(i+1<row.length()&&row.charAt(i+1)=='#')i++;
                g.fill(x+start,y+j,x+i+1,y+j+1,ink);
            }
        }
    }
    static void outline(GuiGraphics g,int x,int y,int w,int h,int c){
        if(w<=0||h<=0)return;
        g.fill(x,y,x+w,y+1,c);g.fill(x,y+h-1,x+w,y+h,c);
        g.fill(x,y+1,x+1,y+h-1,c);g.fill(x+w-1,y+1,x+w,y+h-1,c);
    }
    static void cut(GuiGraphics g,int x,int y,int w,int h,int c){
        if(w<=4||h<=4){g.fill(x,y,x+w,y+h,c);return;}
        g.fill(x+2,y,x+w-2,y+h,c);
        g.fill(x+1,y+1,x+2,y+h-1,c);g.fill(x+w-2,y+1,x+w-1,y+h-1,c);
        g.fill(x,y+2,x+1,y+h-2,c);g.fill(x+w-1,y+2,x+w,y+h-2,c);
    }
    static void line(GuiGraphics g,double x1,double y1,double x2,double y2,float weight,int c){
        double dx=x2-x1,dy=y2-y1;float len=(float)Math.hypot(dx,dy);if(len<0.01)return;
        var ps=g.pose();ps.pushPose();ps.translate(x1,y1,0);ps.mulPose(Axis.ZP.rotation((float)Math.atan2(dy,dx)));
        ps.scale(len,weight/2,1);g.fill(0,-1,1,1,c);ps.popPose();
    }
    static void circle(GuiGraphics g,int x,int y,int r,int col){
        for(int j=-r;j<=r;j++){int i=(int)Math.sqrt(r*r-j*j);g.fill(x-i,y+j,x+i+1,y+j+1,col);}
    }
    static void arrow(GuiGraphics g,int x,int y,double angle,float size,int ink,int bright){
        var pose=g.pose();pose.pushPose();pose.translate(x,y,0);
        pose.mulPose(Axis.ZP.rotation((float)angle));pose.scale(size,size,1);
        for(int j=-10;j<=7;j++){
            int n=(j+10)*7/17;
            int gap=j>3?(j-3):0;
            g.fill(-n,j,-gap+1,j+1,ink);g.fill(gap,j,n+1,j+1,ink);
        }
        for(int j=-6;j<=4;j++){
            int n=(j+6)*4/10;
            g.fill(-n,j,n+1,j+1,bright);
        }
        pose.popPose();
    }
    static String fit(Font f,String s,int w){
        if(w<=0)return "";
        if(f.width(s)<=w)return s;
        return f.plainSubstrByWidth(s,Math.max(0,w-f.width("…")))+"…";
    }
    static void text(GuiGraphics g,Font f,String s,int x,int y,int ink){g.drawString(f,s,x,y,ink,false);}
    static void center(GuiGraphics g,Font f,String s,int x,int y,int ink){text(g,f,s,x-f.width(s)/2,y,ink);}
    static void fold(GuiGraphics g,int x,int y,int h){
        for(int i=-5;i<=5;i++){
            int alpha=i==0?51:(6-Math.abs(i))*5;
            g.fill(x+i,y,x+i+1,y+h,(alpha<<24)|(i>0?0xffefbb:0x563918));
        }
    }
    private Stationery(){}
}
