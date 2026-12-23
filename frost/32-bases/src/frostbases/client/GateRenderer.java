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
        for (int i=0;i<5;i++) register(event,"secret_"+i);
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
        void leaf(String key,int light,float stroke,boolean left) {
            double rail=left?(node.type().wide()?2:1):0;
            pose.pushPose();
            pose.translate(rail,0,0);
            pose.scale(1-stroke,1,1);
            pose.translate(-rail,0,0);
            model(key,light);
            pose.popPose();
        }
    }
    static void draw(PowerNode n,float frame,PoseStack pose,MultiBufferSource buffer,int light,int overlay) {
        var t=n.type();
        boolean open=t.door() && GateBlock.open(n.getBlockState());
        boolean live=(t.electric() || t==REMOTE) && n.face()==PowerNode.Face.LIVE;
        if (!open) STROKES.remove(n);
        if (!open && !live) return;
        pose.pushPose();
        pose.translate(.5,0,.5);
        pose.mulPose(Axis.YP.rotationDegrees(180-n.front().toYRot()));
        pose.translate(t.wide()?-1.5:-.5,0,-.5);
        var prefix=n.series().getSerializedName()+"_"+t.id()+"_";
        var draw=new Draw(n,pose,buffer,overlay);
        if (live) draw.model(prefix+"live",LightTexture.FULL_BRIGHT);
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
            double ticks=t==SHUTTER?12:t==HATCH?4:6;
            m.value=(float)Math.clamp(m.value+elapsed*(n.closing()?-1:1)/ticks,0,1);
            float stroke=m.value*m.value*(3-2*m.value);
            if (stroke<.999f) {
                draw.leaf(t==SECRET?"secret_"+GateBlock.skin(n.getBlockState()):prefix+"left",light,stroke,true);
                if (t==SHUTTER) draw.leaf(prefix+"right",light,stroke,false);
            }
        }
        pose.popPose();
    }
}
