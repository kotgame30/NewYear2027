package frostbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import frostbases.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ModelEvent;
import static frostbases.PowerType.*;

/** Closed leaves and permanent door frames live in the chunk mesh, even outside BER distance. */
final class GateRenderer {
    private static final Map<String,ModelResourceLocation> PARTS=new HashMap<>();
    private static final Map<PowerNode,Stroke> STROKES=new WeakHashMap<>();
    private static final class Stroke {
        double clock;
        float value;
        boolean open;
    }
    private static void register(ModelEvent.RegisterAdditional event,String part) {
        var path=ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"block/entrance/"+part);
        var key=ModelResourceLocation.standalone(path);
        PARTS.put(part,key);
        event.register(key);
    }
    static void parts(ModelEvent.RegisterAdditional event) {
        register(event,"rail_carriage");
        register(event,"rail_reverse");
        register(event,"rail_exposed");
        for (var t:List.of(HATCH,LOCK,SHUTTER)) for (int i=1;i<=5;i++) {
            var trim="trim"+i+"_"+t.id()+"_";
            register(event,trim+"left");
            if (t==SHUTTER) register(event,trim+"right");
        }
        for (var t:PowerType.values()) if (t.access() && t!=SECRET) {
            for (var series:EquipmentSeries.values()) {
                var prefix=series.getSerializedName()+"_"+t.id()+"_";
                if (t.door()) register(event,prefix+"left");
                if (t==SHUTTER) register(event,prefix+"right");
                if (t.electric() || t==REMOTE) register(event,prefix+"live");
            }
        }
    }

    private record Draw(PowerNode node,PoseStack pose,MultiBufferSource buffer,int overlay) {
        void model(String key,int light) {
            var game=Minecraft.getInstance();
            var model=game.getModelManager().getModel(PARTS.get(key));
            game.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffer.getBuffer(Sheets.cutoutBlockSheet()),node.getBlockState(),model,1,1,1,light,overlay);
        }
        private static float smooth(double f) {
            double u=Math.clamp(f,0,1);
            return (float)(u*u*(3-2*u));
        }
        void leaf(String key,int light,float stroke,boolean left) {
            pose.pushPose();
            if (node.type()==HATCH) {
                // Inward hinge on the post. Neither the handle nor the picture is scaled.
                pose.translate(.88,0,.51);
                pose.mulPose(Axis.YP.rotationDegrees(88*smooth(stroke)));
                pose.translate(-.88,0,-.51);
            } else {
                // Disengage the seals, then slide outside the surrounding solid wall.
                var release=smooth(stroke/.32);
                var travel=smooth((stroke-.19)/.81);
                pose.translate((left?1:-1)*.899*travel,0,-.808*release);
            }
            model(key,light);
            pose.popPose();
        }
        void hidden(int light,float stroke,int skin) {
            var sweeper=smooth((stroke-.18)/.82);
            var unbolt=smooth(stroke/.29);
            var cover=node.cover();
            var lower=skin==WallCover.CUSTOM?cover.lower():WallCover.stock(skin);
            var upper=skin==WallCover.CUSTOM?cover.upper():lower;
            var blocks=Minecraft.getInstance().getBlockRenderer();
            // The wall is a pair of solid 1/8-block veneers on opposite sides of a
            // pocket. Their thickness is constant; each remains visible at full travel.
            for (int side=0;side<2;side++) {
                pose.pushPose();
                pose.translate((node.mirrored()?-.86:.86)*sweeper,0,side==0?-.159*unbolt:.875+.159*unbolt);
                pose.pushPose();
                pose.scale(1,1,.125f);
                for (int row=0;row<2;row++) {
                    var material=row==0?lower:upper;
                    if (node.front().getAxis()==net.minecraft.core.Direction.Axis.X &&
                            material.getBlock() instanceof net.minecraft.world.level.block.RotatedPillarBlock)
                        material=material.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
                    blocks.renderSingleBlock(material,pose,buffer,light,overlay);
                    pose.translate(0,1,0);
                }
                pose.popPose();
                if (side==1) {
                    pose.translate(1,0,.125);
                    pose.mulPose(Axis.YP.rotationDegrees(180));
                }
                pose.translate(0,0,-.178);
                model((node.mirrored()!=(side==1))?"rail_reverse":"rail_carriage",light);
                pose.popPose();
            }
        }
    }
    static void draw(PowerNode n,float frame,PoseStack pose,MultiBufferSource buffer,int light,int overlay) {
        var t=n.type();
        boolean open=t.door() && GateBlock.open(n.getBlockState());
        boolean live=(t.electric() || t==REMOTE) && n.face()==PowerNode.Face.LIVE;
        if (!open) STROKES.remove(n);
        boolean exposed=t==SECRET && !open && GateBlock.damage(n.getBlockState())>0;
        if (!open && !live && !exposed) return;
        pose.pushPose();
        pose.translate(.5,0,.5);
        pose.mulPose(Axis.YP.rotationDegrees(180-n.front().toYRot()));
        pose.translate(t.wide()?-1.5:-.5,0,-.5);
        var prefix=n.series().getSerializedName()+"_"+t.id()+"_";
        int skin=t.door()?GateBlock.skin(n.getBlockState()):0;
        var draw=new Draw(n,pose,buffer,overlay);
        if (live) draw.model((skin==0?prefix:"standard_"+t.id()+"_")+"live",LightTexture.FULL_BRIGHT);
        if (skin!=0 && t!=SECRET) prefix="trim"+skin+"_"+t.id()+"_";
        if (exposed) {
            draw.model("rail_exposed",light);
            pose.translate(1,0,1);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            draw.model("rail_exposed",light);
        }
        if (open) {
            double time=n.getLevel().getGameTime()+(double)frame;
            var m=STROKES.computeIfAbsent(n,k->new Stroke());
            if (!m.open) {
                m.open=true;
                m.clock=time;
                m.value=n.closing()?1:0;
            }
            double elapsed=Math.clamp(time-m.clock,0,20);
            m.clock=time;
            double ticks=GateBlock.duration(t);
            m.value=(float)Math.clamp(m.value+elapsed*(n.closing()?-1:1)/ticks,0,1);
            if (t==SECRET) draw.hidden(light,m.value,skin);
            else {
                draw.leaf(prefix+"left",light,m.value,true);
                if (t==SHUTTER) draw.leaf(prefix+"right",light,m.value,false);
            }
        }
        pose.popPose();
    }
}
