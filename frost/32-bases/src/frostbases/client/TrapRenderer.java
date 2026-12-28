package frostbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import frostbases.EquipmentSeries;
import frostbases.PowerType;
import frostbases.PowerNode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import java.util.List;
import static frostbases.PowerType.*;
import static frostbases.TrapGeometry.*;

/** Only moving pieces are submitted here. Rear guards, guide rails and all
 * hinges remain a chunk mesh. All finishes share the same stroke curves. */
final class TrapRenderer {
    private TrapRenderer(){}
    static void keys(PowerType type,EquipmentSeries series,List<String> keys){
        if(series==EquipmentSeries.PHINEAS && (type==SHOVE || type==CUT_GATE || type==PAINT_JET))keys.add("needle");
        keys.addAll(List.of("safe","armed","warn"));
        switch(type){
            case DROP_FLOOR->keys.addAll(List.of("west","east"));
            case CUT_GATE->keys.addAll(List.of("bars","bottom","brace","winch","pull"));
            case SHOVE->keys.addAll(List.of("piston","tip","middle","head","collar"));
            case PAINT_JET->{
                keys.addAll(List.of("jet","pigment","witness"));
                if(series==EquipmentSeries.DESPICABLE)keys.add("blinkers");
            }
            case TINES->keys.addAll(List.of("row","counter"));
            default->throw new IllegalArgumentException(type.id());
        }
    }
    private static double ease(double f){
        double t=Math.clamp(f,0.,1.);return t*t*(3-2*t);
    }
    static void draw(PowerRenderer.Draw r,float partial){
        var n=r.n();var type=n.type();int bits=n.dial(),phase=phase(bits);
        var pose=r.pose();
        double dt=Math.max(0,n.getLevel().getGameTime()-n.strokeAt()+partial);
        double start=ease(dt/lead(type));
        double end=1-ease(dt/reverse(type));
        boolean warning=phase==WIND_UP;
        double pulse=.5+.5*Math.sin(dt*1.25);
        if(warning){
            r.model("warn",pulse>.4?LightTexture.FULL_BRIGHT:r.light());
        }else if((bits&1)!=0)r.model("armed",(bits&2)!=0 && (bits&8)==0?LightTexture.FULL_BRIGHT:r.light());
        else r.model("safe");
        double full=switch(phase){
            case STRIKE->ease(dt/travel(type));
            case WAIT,DOWN->1;
            case RETURN->end;
            default->0;
        };
        if(n.series()==EquipmentSeries.PHINEAS && (type==CUT_GATE || type==PAINT_JET || type==SHOVE)){
            // Inator dial. Pull the needle into the red sector before the stroke.
            double zero=(bits&3)==3?.12:0;
            double swing=warning?zero+(1-zero)*start:phase==BOUNCE?end:zero+(1-zero)*
                    (phase==STRIKE || phase==DOWN?1:phase==RETURN?end:0);
            float angle=(float)(-92*swing);
            pose.pushPose();
            if(type==PAINT_JET)r.pivot(10.79,11.26-.2*2.66,angle);
            else if(type==CUT_GATE)r.pivot(11.7,30.64-.2*1.29,angle);
            else r.pivot(11.37,14.74-.2*1.13,angle);
            r.model("needle");pose.popPose();
        }
        switch(type){
            case DROP_FLOOR->{
                double a=(warning?.036*start:phase==STRIKE?.036+.964*full:full)*90;
                flap(r,false,a);flap(r,true,a);
            }
            case SHOVE->{
                double stroke=warning?1.12*start:phase==STRIKE?1.12+14.82*full:15.94*full;
                // The three finite sleeves have overlapping ends, even at
                // maximum stroke. No stretching of fasteners or tread marks.
                slide(r,"piston",stroke/3);
                slide(r,"middle",2*stroke/3);
                slide(r,"tip",stroke);
                slide(r,"head",stroke);
                pose.pushPose();
                pose.translate(0,0,(warning?1.65*start:phase==STRIKE?1.65*(1-full):0)/16.);
                r.model("collar");pose.popPose();
            }
            case CUT_GATE->{
                // On obstruction rewind from the actual stopping point, including
                // the last moment of descent. A blocked start just lifts the pawl.
                double interrupted=.54+28.8*ease((bits>>>20&7)/(double)travel(type));
                double travel=warning?.54*start:phase==BOUNCE?interrupted*end:phase==STRIKE?.54+28.8*full:29.34*full;
                double pawl=(bits>>>23&15)/8d;
                wheel(r,0,travel*32.5-41*pawl);
                if(n.series()!=EquipmentSeries.PHINEAS)wheel(r,7.88,-travel*32.5+41*pawl);
                if(travel>.01){
                    pose.pushPose();pose.translate(0,30.8/16,0);
                    pose.scale(1,(float)(travel/29.34),1);pose.translate(0,-30.8/16,0);
                    r.model("bars");pose.popPose();
                    if(travel>1.45){
                        double y=(29.34-travel)*.683;
                        r.lift("brace",y);
                        r.lift("pull",y+.74*pawl);
                    }
                }
                r.lift("bottom",29.34-travel);
            }
            case PAINT_JET->{
                double impulse=warning?start:phase==STRIKE || phase==WAIT?1:phase==RETURN?end:0;
                r.lift("witness",7.31*impulse);
                if(n.series()==EquipmentSeries.DESPICABLE && impulse>.06){
                    pose.pushPose();
                    pose.translate(0,12.39/16,0);
                    pose.scale(1,(float)impulse,1);
                    pose.translate(0,-12.39/16,0);
                    r.model("blinkers");
                    pose.popPose();
                }
                pose.pushPose();
                pose.translate(0,0,warning?-.018*start:phase==STRIKE?.018*Math.sin(Math.min(1,dt/4.)*Math.PI):0);
                r.model("jet");
                int stock=Math.min(PAINT_CAPACITY,bits>>14&15);
                if(stock>0){
                    var ink=DyeColor.byId(bits>>10&15).getTextureDiffuseColor();
                    var sprite=Minecraft.getInstance().getBlockRenderer().getBlockModel(Blocks.WHITE_CONCRETE.defaultBlockState()).getParticleIcon();
                    var pen=r.buffer().getBuffer(Sheets.cutoutBlockSheet());
                    ink(r,sprite,pen,ink,7.36f,3.57f,0,0);
                    ink(r,sprite,pen,ink,8.64f,3.57f,1,0);
                    ink(r,sprite,pen,ink,8.64f,2.4f,1,1);
                    ink(r,sprite,pen,ink,7.36f,2.4f,0,1);
                    // Pigment in the side glass is still when the nozzle kicks.
                    // The bottom of the column is fixed. Each physical dye adds one division.
                    pose.popPose();pose.pushPose();
                    pose.translate(0,3.56/16,0);
                    pose.scale(1,(float)stock/PAINT_CAPACITY,1);
                    pose.translate(0,-3.56/16,0);
                    r.tinted("pigment",r.light(),((ink>>>16)&255)/255f,((ink>>>8)&255)/255f,(ink&255)/255f);
                }
                pose.popPose();
            }
            case TINES->{
                double stroke=warning?.13*start:phase==STRIKE?.13+.87*full:full;
                for(int s=-1;s<=1;s+=2){
                    double z=(s<0?5.28:10.72)/16;
                    pose.pushPose();
                    pose.translate(.5,.77/16,z);
                    pose.mulPose(Axis.XP.rotationDegrees((float)(s*71*stroke)));
                    pose.translate(-.5,-.77/16,-z);
                    r.model(s<0?"row":"counter");
                    pose.popPose();
                }
            }
            default->{}
        }
    }
    private static void slide(PowerRenderer.Draw r,String part,double distance){
        var pose=r.pose();
        pose.pushPose();
        pose.translate(0,0,-distance/16);
        r.model(part);
        pose.popPose();
    }
    private static void wheel(PowerRenderer.Draw r,double dx,double degrees){
        var pose=r.pose();
        pose.pushPose();
        pose.translate(dx/16,0,0);
        r.pivot(16-4.16,30.68,(float)degrees);
        r.model("winch");
        pose.popPose();
    }
    private static void ink(PowerRenderer.Draw r,TextureAtlasSprite s,VertexConsumer pen,int color,float x,float y,float a,float b){
        var t=r.pose().last();
        pen.addVertex(t,x/16,y/16,.0065f).setColor(color|0xFF000000)
            .setUv(s.getU(a),s.getV(b)).setOverlay(r.overlay()).setLight(r.light()).setNormal(t,0,0,-1);
    }
    private static void flap(PowerRenderer.Draw r,boolean right,double angle){
        var pose=r.pose();
        double pin=right?.9735:.0265;
        pose.pushPose();pose.translate(pin,.959,0);
        pose.mulPose(Axis.ZP.rotationDegrees((float)(right?angle:-angle)));
        pose.translate(-pin,-.959,0);
        r.model(right?"east":"west");
        // The same texel density as the neighbouring floor: one continuous
        // swatch split in half. No second compressed copy of a plank pattern.
        var s=wood(r.n());
        var pen=r.buffer().getBuffer(Sheets.cutoutBlockSheet());
        float lo=right?.506f:.001f, hi=right?.999f:.494f;
        grain(r,s,pen,lo,.002f);grain(r,s,pen,lo,.998f);
        grain(r,s,pen,hi,.998f);grain(r,s,pen,hi,.002f);
        pose.popPose();
    }
    private static final java.util.IdentityHashMap<net.minecraft.client.resources.model.BakedModel,TextureAtlasSprite> flooring=new java.util.IdentityHashMap<>();
    static void reload(){flooring.clear();}
    private static TextureAtlasSprite wood(PowerNode n){
        var block=Minecraft.getInstance().getBlockRenderer().getBlockModel(n.swatch());
        return flooring.computeIfAbsent(block,model->{
            var quads=model.getQuads(n.swatch(),net.minecraft.core.Direction.UP,
                    net.minecraft.util.RandomSource.create(42));
            return quads.isEmpty()?model.getParticleIcon():quads.getFirst().getSprite();
        });
    }
    private static void grain(PowerRenderer.Draw r,TextureAtlasSprite s,VertexConsumer pen,float x,float z){
        var t=r.pose().last();
        pen.addVertex(t,x,.9985f,z).setColor(-1).setUv(s.getU(x),s.getV(z))
            .setOverlay(r.overlay()).setLight(r.light()).setNormal(t,0,1,0);
    }
}
