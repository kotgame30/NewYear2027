package privateatlas;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import static privateatlas.Stationery.*;
import static privateatlas.Streets.*;

/** Only first-hit masonry and known room edges are engraved. No world or chunk reads on the client. */
final class StreetsArt {
    private static final int[] DYES={0,0xff918b7c,0xff99613f,0xffa44530,0xff46817a,0xff635b53,
        0xff693e2c,0xffd5b982,0xffbd8954,0xff47869a};
    private static final int[] INKS={0,0xff918c80,0xff83705a,0xff6b5346,0xff756956,0xff53473b,
        0xff453322,0xffccb78e,0xffa28760,0xff8d948c};
    private static final int JOINT=0xff4a382e,GILT=0xfff5dca1;
    static void draw(FolioScreen ui){
        var s=ui.page().streets;var c=ui.land;
        if(c.scale<.125||s.isEmpty())return;
        int left=c.blockX(c.x)-2,top=c.blockZ(c.y)-2,right=c.blockX(c.x+c.w)+2,bottom=c.blockZ(c.y+c.h)+2;
        boolean colour=MapPigments.enabled();
        var paints=colour?DYES:INKS;
        var visible=new ArrayList<Mark>();
        if((right-left)*(bottom-top)>390000){
            for(var m:s.all()){
                var p=m.pos();
                if(p.getX()>=left&&p.getX()<=right&&p.getZ()>=top&&p.getZ()<=bottom)visible.add(m);
            }
        }else for(int x=left>>4;x<=right>>4;x++)for(int z=top>>4;z<=bottom>>4;z++)visible.addAll(s.sector(x,z));
        if(c.scale<1.25){
            // One silhouette per occupied pixel, retaining the darker walls of narrow lanes.
            var spots=new HashMap<Long,Integer>();
            for(var m:visible){
                if(m.kind()==ROAD&&c.scale<.5)continue;
                int x=c.sx(m.pos().getX()+.5),z=c.sy(m.pos().getZ()+.5);
                if(c.contains(x,z)){
                    long k=(long)x<<32|z&0xffffffffL;
                    if(m.kind()==ROAD||m.kind()==BRIDGE)spots.putIfAbsent(k,m.kind());else spots.put(k,m.kind());
                }
            }
            spots.forEach((k,v)->{int a=(int)(k>>32),b=k.intValue();
                ui.g.fill(a,b,a+1,b+1,v==ROAD||v==BRIDGE?paints[v]:JOINT);});
            return;
        }
        // Back to front keeps the lit cap and the little south face on a tall wall distinct.
        visible.sort(Comparator.comparingInt(m->m.pos().getZ()));
        for(int pass=0;pass<3;pass++)for(var m:visible){
            int kind=m.kind();boolean ground=kind==ROAD||kind==BRIDGE;
            if(ground&&pass!=0||!ground&&pass==0)continue;
            int x=m.pos().getX(),z=m.pos().getZ();
            int a=c.sx(x),b=c.sy(z),u=c.sx(x+1),v=c.sy(z+1);
            if(u<c.x-1||a>c.x+c.w+1||v<c.y-1||b>c.y+c.h+1)continue;
            var g=ui.g;
            int rise=ground?0:Math.min((int)(c.scale*1.5),Math.round((float)(Math.sqrt(m.depth())*c.scale*.43)));
            if(pass==1){
                int shadow=1+rise/2;
                g.fill(a+1,b+1,u+shadow,v+shadow,0x73503220);
                g.fill(a-1,b-1-rise,u+1,v+1,JOINT);continue;
            }
            if(rise>0){
                // A vertical hatch is a drawing convention. No new ground footprint is inferred.
                g.fill(a,b-rise,u,v,kind==WOOD?0xff765035:0xff726254);
                g.fill(a+1,b-rise,u,v,kind==WOOD?0xff92633e:0xffa59a89);
                for(int y=v-2;y>b-rise;y-=3)g.fill(a,y,u,y+1,0xff7c6d5d);
                if(rise>=4&&u-a>=4&&((x+z)&1)==0)g.fill(a+1,v-rise+1,a+2,v-1,JOINT);
                g.fill(a,v-1,u,v,0xff604c3c);
                v-=rise;b-=rise;
            }
            g.fill(a,b,u,v,paints[kind]);
            int hash=(x*31+z*73+m.pos().getY()*17)&7;
            if(hash<2)g.fill(a,b,u,v,0x20fff4c0);
            if(hash==7)g.fill(a,b,u,v,0x2033271b);
            if(c.scale<2.5){
                if(!ground)g.fill(a,b,u,b+1,0xffd6c198);
                continue;
            }
            if(ground){
                if(kind==BRIDGE){
                    g.fill(a,b,u,b+1,0xff83522e);
                    if(c.scale>=5)g.fill(a+1,b+1,a+2,v-1,0xffdbad70);
                }else if(c.scale>=4&&hash%3==0)g.fill(a+1,b+2,a+3,b+3,0xffaf8c5f);
                continue;
            }
            var north=s.at(x,z-1);var west=s.at(x-1,z);
            if(north==null||north.pos().getY()<m.pos().getY())g.fill(a,b,u,b+1,GILT);
            if(west==null||west.pos().getY()<m.pos().getY())g.fill(a,b,a+1,v,0xffedd6ad);
            switch(kind){
                case ROOF,COPPER -> {
                    g.fill(a,v-1,u,v,kind==ROOF?0xff762f22:0xff275854);
                    if(c.scale>=4)g.fill(a+(z&1),b+1,a+1+(z&1),v-1,0x7ff7d298);
                }
                case WALL,STONE -> {
                    if(c.scale>=4){
                        g.fill(a,v-1,u,v,0xff66544a);
                        int edge=a+((z&1)==0?0:(u-a)/2);
                        g.fill(edge,b+1,edge+1,v,0xff706257);
                    }
                    if(kind==WALL&&(x+z&1)==0)g.fill(a+1,b+1,u,v-1,0xffcfbd98);
                }
                case GATE -> {
                    g.fill(a+1,b+1,u,v,0xff4d3227);
                    if(c.scale>=4)g.fill(a+2,b+2,u-1,v,0xffffc663);
                }
                case WINDOW -> g.fill(a,b+(v-b)/2,u,b+(v-b)/2+1,0xffc5e0cf);
                case WOOD -> g.fill(a,b,a+1,v,0xff633d2d);
            }
        }
        if(c.scale>=3.5)for(var m:visible)if(m.kind()==GATE){
            var p=m.pos();int x=c.sx(p.getX()+.5),y=c.sy(p.getZ()+.5);
            if(!c.contains(x,y))continue;
            gate(ui.g,x,y);
            if(ui.over(x-5,y-6,11,12))ui.tip="Дверь или ворота";
        }
    }
    private static void gate(GuiGraphics g,int x,int y){
        g.fill(x-5,y-4,x+6,y+5,JOINT);g.fill(x-4,y-6,x+5,y-4,JOINT);
        g.fill(x-4,y-3,x+5,y+4,GILT);g.fill(x-3,y-5,x+4,y-2,GILT);
        g.fill(x-2,y-1,x+3,y+5,JOINT);g.fill(x-1,y-2,x+2,y,JOINT);
        g.fill(x-1,y,x+2,y+4,0xffa55c38);
    }
}
