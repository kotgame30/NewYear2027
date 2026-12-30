package fw.market.client;

import fw.market.ServicePoint;

import com.google.gson.JsonObject;
import fw.market.SiteFrame;
import java.util.List;
import static java.lang.Math.*;
import net.minecraft.client.Minecraft;

/** A Bakelite pull, sprung cloth pennant and twin pilot lamps. A visitor
 * can see the reply at the pole even if all sound categories are muted. */
public final class CrossingDisplay extends ShopStreet.Fittings {
    public static final List<String> ENTRANCES=List.of("yeti","walrus");
    private static final class Contact {
        int lamp=-1;
        long expires,edition,transition;
        double from;
        double height(double t){
            double h=lamp>=1&&lamp<=4?1:0;
            double v=Workshop.step((t-transition)/11);
            return from+(h-from)*v;
        }
    }
    private static final Contact[] flags={new Contact(),new Contact()};
    public static void clear(){
        for(var slot:flags){slot.expires=0;slot.transition=0;slot.from=0;slot.lamp=-1;}
    }
    public static void relay(JsonObject o){
        int i=o.get("flag").getAsInt();var w=Minecraft.getInstance().level;
        if(w==null||i<0||i>1)return;
        long t=w.getGameTime(),rev=o.get("edition").getAsLong();
        int n=o.get("lamp").getAsInt();
        var slot=flags[i];
        if(n!=slot.lamp||slot.edition!=rev||t>slot.expires){
            slot.from=slot.lamp<0||slot.edition!=rev?0:slot.height(t);
            slot.transition=t;
        }
        slot.lamp=n;slot.expires=t+55;slot.edition=rev;
    }
    private static Contact entry(SiteFrame f){return flags["walrus".equals(f.id())?1:0];}
    static int current(boolean east,int fallback){
        var world=Minecraft.getInstance().level;
        int side=east?1:0;var f=SiteView.place(ENTRANCES.get(side));
        return world!=null&&active(f,world.getGameTime())&&flags[side].lamp<=5?flags[side].lamp:fallback;
    }
    public static boolean active(SiteFrame f,long tick){
        if(f==null||!ENTRANCES.contains(f.id()))return false;
        var slot=entry(f);
        return slot.lamp>=0&&slot.edition==f.revision()&&tick<=slot.expires;
    }
    CrossingDisplay(WorkRenderer renderer){super(renderer);}
    private static final int PLATE=0x143a40,TUBE=0x87572e,PULL=0xd73821,MILK=0xffedc4,VENT=0x161b22;
    @Override void draw(){
        var status=entry(place);
        int mode=status.lamp;
        boolean pier=place.id().equals("walrus");
        mid=within(32);close=within(18);
        double h=status.height(now),q=now-status.transition;
        double impulse=q>21||q<0||mode==0?0:sin(min(PI,q*PI/14));
        double blink=sin(now*.19);
        at(pier?4.5:11.5,pier?1.32:.78,pier?-2.5:2.5,pier?90:180);
        finish(METAL);
        // Keep all fasteners on the face of the solid doorpost, off the stairs.
        b(0,0,8.29,10.6,12.42,.84,VENT);
        plate(0,0,9.04,13.4,11.9,1.31,1.1,COPPER);
        plate(0,0,9.8,12.67,11.25,.62,.85,PLATE);
        b(0,-4,10.31,8.57,1.05,.65,BLACK);
        for(int s=-1;s<=1;s+=2){
            b(s*5.25,.17,10.22,.72,8.86,.52,BRASS);
            if(close)for(int y:new int[]{-4,4})pin(s*5.13,y,10.59,.48,.62,LIGHT);
        }
        // The small enamel hood has the same box nose, pillars and round lamps as the car.
        paintCar(mode,blink);
        double touch=mode==0?aim(ServicePoint.SIGNAL):0;
        double lever=-4-2.37*h-2.21*impulse+.85*touch;
        b(0,-5.7,10.58,2,4.27,1.88,BLACK);
        b(0,lever-.63,11.38,.94,4.6,.79,BRASS);
        pin(0,lever,11.91,1.25,2.52,BRONZE);
        finish(HIDE);
        plate(0,lever,13.4,8.48,2.43,2.23,.54,PULL);
        if(mid)b(0,lever+.62,14.56,6,.47,.21,0xffb568);
        catchLight(-2.7,lever+.46,14.74,1.1,touch);
        finish(METAL);
        // The lantern at the bath stays clear. The flag is drawn alongside it.
        double mast=pier?-6.34:6.14,sign=pier?-1:1;
        b(mast,9.69,7.86,1.1,29,1.25,TUBE);b(mast,23.68,7.86,1.99,2.23,1.99,BRASS);
        b(mast,22.72,7.86,2.46,.57,2.46,INK);
        pivot(mast,6+15.36*h,8.31,0,0,sign*(-52+54*h));
        b(sign*5,0,0,10.27,1.06,1.39,BRASS);
        finish(LINEN);
        for(int i=0;i<5;i++){
            int ink=mode==3?0x358866:mode==5?0x61554e:0xcb3427;
            double y=-2.83+.24*sin(now*.18-i*.8);
            double z=i*.25*sin(now*.17-i*.57);
            b(sign*(2+i*1.72),y,z,1.79,4.71,.56,ink);
            b(sign*(2+i*1.72),y-1.6+i*.77,z,1.81,1.04,.81,MILK);
        }
        end();end();
    }
    private void paintCar(int mode,double blink){
        boolean on=mode==3||mode==2&&blink>-.27||mode==1||mode==4;
        int light=mode==3?0x92ffc4:mode==2?0xffefb5:0xff9a22;
        b(0,1.26,10.61,8.29,3.8,1.32,CREAM);
        b(0,3.35,10.63,6.14,2.27,.91,MILK);
        b(0,3.32,11.13,4.76,1.29,.34,INKBLUE);
        b(0,3.27,11.42,.4,1.49,.18,BRONZE);
        b(0,.37,11.51,7.74,2.32,.68,VENT);
        for(int s=-1;s<=1;s+=2){
            b(s*2.9,-1.34,10.73,1.65,1.27,1.06,BLACK);
            if(mid){
                b(s*4.22,2.52,10.55,1.26,1.08,1.04,BRASS);
                b(s*1.09,.34,11.93,.53,1.43,.34,EDGE);
            }
            m.glow(on);pin(s*2.86,.47,12.16,.94,.46,on?light:mode==5?PULL:0x9ca5a3);m.glow(false);
        }
        finish(PLAIN);b(0,.42,12.05,.58,1.55,.31,EDGE);
    }
}
