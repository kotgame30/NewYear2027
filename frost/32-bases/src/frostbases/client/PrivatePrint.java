package frostbases.client;

import frostbases.*;
import frostbases.EquipmentSeries.Signal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** One transient local prop, never part of the issued photo. The press
 * sound alone is insufficient: automatic shots also use the same rollers. */
final class PrivatePrint {
    private static StationMenu window;
    private static PowerNode prop;
    private static int age,lens,stock;
    private static String voice;
    private static boolean spraying,shown;
    private PrivatePrint(){}

    static void cancel(){window=null;prop=null;voice=null;}
    static void signal(Signal sound,PowerNode station,StationMenu menu){
        if(menu.type!=station.type() || menu.series!=EquipmentSeries.DESPICABLE ||
            !(Minecraft.getInstance().screen instanceof StationScreen) || !TheatreCues.visible(station,6))return;
        var tag=menu.panel;
        if(!tag.getBoolean("owner") || !tag.getBoolean("live") || !tag.getBoolean("on") ||
            tag.getBoolean("plan") || tag.getBoolean("choose"))return;
        if(sound==Signal.PAPER_PRINT && menu.type==PowerType.VIEWER){
            if(!tag.getBoolean("paper") || !tag.contains("rgb") ||
                !TheatreCues.available("print",true))return;
        }else if(sound==Signal.MIST_PRIME && menu.type==PowerType.DIFFUSER){
            if(tag.getInt("function")!=0 || tag.getInt("charge")<1 || tag.getBoolean("spray"))return;
        }else return;
        window=menu;prop=station;age=0;lens=tag.getInt("source");stock=tag.getInt("charge");
        voice=null;shown=false;spraying=false;
    }

    static void tick(Minecraft mc){
        if(window==null)return;
        var tag=window.panel;
        if(window!=mc.player.containerMenu || !(mc.screen instanceof StationScreen) || !LocalSound.enabled() ||
            !tag.getBoolean("owner") || !tag.getBoolean("live") || !tag.getBoolean("on") ||
            tag.getBoolean("plan") || tag.getBoolean("choose") || !TheatreCues.visible(prop,6)){
            cancel();return;
        }
        age++;
        if(window.type==PowerType.DIFFUSER){
            if(age>90 || tag.getInt("function")!=0 || tag.getInt("charge")!=stock){cancel();return;}
            if(tag.getBoolean("spray"))spraying=true;
            else if(spraying){
                // Valve primed, outlet actually became blocked, charge returned.
                TheatreCues.aborted(prop);
                if(tag.getString("status").startsWith("Выход закрыт · смесь сохранена")){
                    WorkshopTheatre.spill(prop);
                    if(TheatreCues.available("mishap",true) &&
                    TheatreCues.perform(TheatreCues.take("mishap","misfire",
                            TheatreCues.chooseSecond("mishap")),null,prop,6,false,window))
                        TheatreCues.remember("mishap");
                }
                cancel();
            }
            return;
        }
        if(!tag.contains("rgb") || tag.getInt("source")!=lens || !TheatreCues.propsEnabled() ||
            age>53){cancel();return;}
        boolean issued=!tag.getBoolean("paper") && "Кадр готов".equals(tag.getString("sheet"));
        if(voice==null){
            if(age>13 || !TheatreCues.available("print",true)){cancel();return;}
            if(!issued)return;
            if(!TheatreCues.chance("print",24)){cancel();return;}
            voice=TheatreCues.take("proof","pair",TheatreCues.chooseSecond("print"));
        }else if(!issued)cancel();
    }

    static void render(StationMenu menu,GuiGraphics g,float partial){
        if(menu!=window || voice==null)return;
        float t=age+Math.min(1,partial);
        if(t>=15 && !shown){
            if(t>18 || !TheatreCues.available("print",true)){cancel();return;}
            shown=true;
            if(TheatreCues.perform(voice,null,prop,6,false,window))TheatreCues.remember("print");
        }
        var pose=g.pose();
        pose.pushPose();
        pose.translate(181,128,2);
        stamp(g,voice,t,shown);
        pose.popPose();
    }
    // Same physical stamp for the monitor and the separate display stand.
    static void stamp(GuiGraphics g,String voice,float t,boolean shown){
        if(t<0 || t>=54)return;
        var pose=g.pose();
        pose.pushPose();
        int h=Math.round(Math.min(1,Math.min(t/15,(54-t)/9))*34);
        g.fill(-20,-2,20,2,0xff29343c);
        g.fill(-18,-1,18,1,0xff0e171c);
        g.fill(-14,-h-1,16,0,0x77091622);
        g.fill(-15,-h-2,15,-1,0xfffff3d9);
        if(h>7)g.fill(-12,-h+1,12,-4,0xff59a2a3);
        if(shown && h>=32){
            // A stamped pair of goggles and a hand-cut comedy moustache.
            int ink=0xff252332;
            int y=(int)(2*Math.sin((t-15)*.71)) - 22;
            pose.translate("pair".equals(voice)?-3:0,y,0);
            g.fill(-9,-7,9,10,0xffffbf31);
            g.fill(-7,-9,7,-7,0xffffbf31);
            g.fill(-11,-3,11,0,ink);
            for(int x:new int[]{-5,4}){
                g.fill(x-4,-6,x+5,3,ink);
                g.fill(x-3,-5,x+4,2,0xffd0d5cf);
                g.fill(x-2,-4,x+3,1,0xfffff8dd);
                g.fill(x-1,-3,x+1,0,ink);
            }
            int bob=(int)(t/4)%2;
            g.fill(-4,4+bob,4,7+bob,ink);
            g.fill(-7,6+bob,-2,8+bob,ink);
            g.fill(2,6+bob,7,8+bob,ink);
            if("pair".equals(voice)){
                pose.translate(10,4,0);
                g.fill(-3,-4,4,7,0xffffd762);
                g.fill(-4,-2,5,3,ink);
                g.fill(-2,-1,3,2,0xfffff8dd);
                g.fill(-1,0,1,2,ink);
                g.fill(-1,4,2,5,ink);
            }
        }
        pose.popPose();
    }
}
