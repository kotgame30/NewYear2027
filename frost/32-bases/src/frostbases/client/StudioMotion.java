package frostbases.client;

import frostbases.EquipmentSeries;
import frostbases.PowerType;
import frostbases.client.PowerRenderer.Draw;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import static frostbases.EquipmentSeries.*;
import static frostbases.PowerType.*;

/** Small functional indicators. Receives only the physical readings already
 * available at the machine. Housings and idle controls use the chunk mesh. */
final class StudioMotion {
    private static final int LIGHT=LightTexture.FULL_BRIGHT;
    private static final String[] GILLS={"gill0","gill1","gill2"};
    private static final String[] FILAMENT={"pilot_rpm0","pilot_rpm1","pilot_rpm2"};

    private static final String[] CHARGE={"volt0","volt1","volt2","volt3","volt4"};
    static void keys(PowerType type, EquipmentSeries series,List<String> keys){
        if(type==LAST_SEAL)keys.addAll(List.of("notice_a","notice_b","paused","armed_text"));
        if(type==ESCAPE)keys.add("return");
        if(type==DIFFUSER)keys.addAll(List.of("stem","partial","nozzle"));
        if(type==SNARE)keys.addAll(List.of("clutch","line"));
        if(type==SENTRY)keys.addAll(List.of("store_a","store_b","snow_cup","snow_load"));
        if(type==GEOPHONE)keys.addAll(List.of("top_spring","bottom_spring"));
        if(type==BEAM || type==WATCH)keys.add("crossed");
        if(type==SEQUENCER)keys.addAll(List.of("relay_0","relay_1","relay_2"));
        if(type==CALL)keys.add("shuttle");
        if(type==HORN)keys.addAll(List.of("beacon_a","beacon_b"));
        if(type==VIEWER || type==PATROL)keys.addAll(List.of("glass","test"));
        if(type==PATROL)keys.add("siren");
        if(type.camera())keys.addAll(List.of("lid_base","lid_top","exposure"));
        if(type==PERISCOPE)keys.add("bearing");
        if(type==SHREDDER && series==PHINEAS)keys.addAll(List.of("feed_a","feed_b"));
        if(type==SHREDDER && series==DESPICABLE)keys.add("catcher");
        if(type==INLET)keys.addAll(List.of("flow_0","flow_1","flow_2"));
        if(type==CRANK){
            keys.add("ratchet_ring");
            if(series==PHINEAS)keys.add("eccentric");
        }
        if(type.storage())keys.add("level_fork");
        if(type==CHARGER)keys.addAll(List.of("rectifier","volt0","volt1","volt2","volt3","volt4"));
        if(type==FABRICATOR)keys.addAll(List.of("wire_reel","board","stylus","pool"));
        if(type.engine()){
            keys.addAll(List.of("tach","exhaust","pilot_rpm0","pilot_rpm1","pilot_rpm2"));
            if(series==PHINEAS)keys.add("idler");
            if(type==TURBO){
                keys.add("assist");
                if(series==STANDARD)keys.addAll(List.of(GILLS));
                else keys.add("opposed");
                if(series==PHINEAS)keys.add("mercury");
            }
        }
    }

    static boolean near(Draw r,double distance){
        return r.n().getBlockPos().closerToCenterThan(
            Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(),distance);
    }

    static void shaft(Draw r,String part,double x,double y,double angle){
        var pose=r.pose();
        pose.pushPose();
        r.pivot((r.n().type().wide()?32:16)-x,y,(float)angle);
        r.model(part);
        pose.popPose();
    }

    static void snare(Draw r,float pull,boolean loaded){
        var pose=r.pose();
        double diameter=1-.48*pull;
        double lift=3.63*pull, half=5.56-4.34*diameter;
        boolean thread=loaded || pull>.055;
        for(int s=-1;s<=1;s+=2){
            pose.pushPose();
            pose.translate((8+5.56*s)/16,0,.5);
            pose.mulPose(Axis.YP.rotationDegrees(s*211*pull));
            pose.translate(-.5,0,-.5);
            r.model("clutch");
            pose.popPose();
            if(!thread || !near(r,22))continue;
            pose.pushPose();
            pose.translate((8+5.56*s)/16,1.71/16,0);
            pose.mulPose(Axis.ZP.rotation((float)Math.atan2(lift,-s*half)));
            pose.scale((float)Math.hypot(half,lift),1,1);
            r.model("line");
            pose.popPose();
        }
        if(!thread)return;
        pose.pushPose();
        pose.translate(.5,lift/16,.5);
        pose.scale((float)diameter,1,(float)diameter);
        pose.translate(-.5,0,-.5);
        r.model("act");
        pose.popPose();
    }

    static void springs(Draw r,double travel) {
        var p=r.pose();
        p.pushPose();
        p.translate(0,12.41/16,0);
        p.scale(1,(float)(1-travel/3.09),1);
        p.translate(0,-12.41/16,0);
        r.model("top_spring");
        p.popPose();
        p.pushPose();
        p.translate(0,5.48/16,0);
        p.scale(1,(float)(1+travel/2.61),1);
        p.translate(0,-5.48/16,0);
        r.model("bottom_spring");
        p.popPose();
    }

    // The test card is local artwork. A neighbour is never sent the
    // selected camera, any photograph, text of a log or an operator ID.
    static void monitor(Draw r,double t,boolean live,boolean test){
        if(!live)return;
        r.model("glass",LIGHT);
        if(!test)return;
        if(r.n().type()==PATROL && WarningLens.flash(r.n().getLevel().getGameTime()))
            r.model("siren",LIGHT);
        if(near(r,14)){
            double h=r.n().type()==VIEWER?7.47:switch(r.n().series()){
                case STANDARD->4.59;
                case DESPICABLE->4.81;
                case PHINEAS->4.15;
            };
            var p=r.pose();p.pushPose();
            p.translate(0,h*(t%15)/240,0);
            r.model("test",LIGHT);
            p.popPose();
        }
    }

    static void glass(Draw r,float aperture,boolean expose){
        if(aperture<.995f){
            // Closed is an opaque mechanical blind. The two halves run
            // under the rim, then disappear into the cassette behind it.
            double v=2.21*ease(aperture)/16;
            double back=.012*ease((aperture-.69)/.31);
            var p=r.pose();
            p.pushPose();
            p.translate(0,v,back);
            r.model("lid_top");
            p.translate(0,-2*v,0);
            r.model("lid_base");
            p.popPose();
        }
        if(expose && aperture>.85f)r.model("exposure",LIGHT);
    }

    private static double ease(double f){
        double v=Math.clamp(f,0,1);
        return v*v*(3-2*v);
    }

    /** The head visits eight actual pads in a serpentine path. The lead
     * only flows while the tip is down and there is a paid production tick.
     * Coasting lifts the tool before the truck glides back to its home stop. */
    static void solder(Draw r,int mask,double cycle,double travel,float angle,double now){
        var pose=r.pose();
        boolean live=r.n().moving();
        if((mask&7)!=0 || live)r.model("board");
        shaft(r,"wire_reel",3.24,13.02,angle);
        int step=Math.floorMod((int)Math.floor(cycle),8);
        double h=cycle-Math.floor(cycle);
        double p=ease(h/.38);
        int prev=(step+7)%8;
        double x0=prev<4?prev:7-prev, x1=step<4?step:7-step;
        double x=((x0+(x1-x0)*p)*1.56-2.34)*travel;
        double z=((prev<4?-1:1)*(1-p)+(step<4?-1:1)*p)*.93*travel;
        double press=ease((h-.38)/.18)*(1-ease((h-.81)/.18))*(live?1:0);
        pose.pushPose();
        pose.translate(x/16,0,0);
        r.model("act");
        pose.translate(0,-.8*press/16,z/16);
        r.model("stylus");
        if(live){
            r.model("count1",LIGHT);
            if(press>.91 && near(r,12))r.model("pool",LIGHT);
        }
        pose.popPose();
        if(r.n().series()==DESPICABLE && near(r,18))
            WorkshopTheatre.inspect(r,now,mask,x,z,press);
    }

    static void reserve(Draw r,float fill){
        var style=r.n().series();
        double stroke=switch(r.n().type()){
            case CELL -> 4.06;
            case BATTERY -> style==STANDARD?11.64:style==DESPICABLE?11.79:9.07;
            default -> style==STANDARD?16.08:style==DESPICABLE?13.42:14.28;
        };
        r.lift("level_fork",stroke*fill);
    }

    static void dock(Draw r,float angle){
        if(!near(r,22))return;
        shaft(r,"rectifier",4.31,8.13,angle);
        int level=r.n().displayedTool()>0?r.n().segments():0;
        for(int i=0;i<5 && (i==4?level==10:level>i*2);i++)r.model(CHARGE[i],LIGHT);
    }

    static void cutter(Draw r,double angle,double age){
        if(r.n().series()==PHINEAS){
            shaft(r,"feed_a",5.62,10.76,angle*.5);
            shaft(r,"feed_b",9.34,10.76,22.5-angle*.5);
        }else if(r.n().series()==DESPICABLE){
            double blink=1.19*(ease((age-5)/2)-ease((age-10)/3));
            r.lift("catcher",-blink);
        }
    }

    private static void secondStage(Draw r,float angle,float speed,float load){
        switch(r.n().series()){
            case STANDARD -> {
                shaft(r,"assist",2.69,13.43,-angle);
                var p=r.pose();
                for(int i=0;i<3;i++){
                    double y=(15.48-.83*i)/16;
                    double opened=ease((speed*(.82+.18*load)-.115*i)/.73);
                    p.pushPose();
                    p.translate(0,y,1.43/16);
                    p.mulPose(Axis.XP.rotationDegrees((float)(74*opened)));
                    p.translate(0,-y,-1.43/16);
                    r.model(GILLS[i]);
                    p.popPose();
                }
            }
            case DESPICABLE -> {
                shaft(r,"assist",19.92,13.29,angle);
                shaft(r,"opposed",25.17,13.29,22.5-angle);
            }
            case PHINEAS -> {
                shaft(r,"assist",13.19,7.15,-angle);
                shaft(r,"opposed",16.06,5.38,angle+22.5);
                r.lift("mercury",speed*(2.49+2.55*load+.18*Math.sin(Math.toRadians(angle))));
            }
        }
    }

    static void engine(Draw r,float angle,float speed,float load){
        if(!near(r,22))return;
        var series=r.n().series();
        if(r.n().type()==TURBO)secondStage(r,angle,speed,load);
        if(series==STANDARD)shaft(r,"exhaust",7,8.58,angle);
        else if(series==DESPICABLE)shaft(r,"exhaust",8.15,8.31,-angle);
        else {
            shaft(r,"exhaust",10.13,6.28,angle);
            shaft(r,"idler",13.27,6.28,22.5-angle);
        }
        if(!near(r,16))return;
        double x=series==STANDARD?14.61:series==DESPICABLE?14.565:16.675;
        double y=series==STANDARD?5.92:series==DESPICABLE?7.69:5.69;
        shaft(r,"tach",x,y,-67+134*speed*(.82+.18*load));
        if(r.n().moving()){
            for(int i=0;i<3 && speed>.11+.35*i;i++)r.model(FILAMENT[i],LIGHT);
        }
    }
}
