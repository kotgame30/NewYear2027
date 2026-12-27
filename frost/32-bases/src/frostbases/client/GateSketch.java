package frostbases.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import frostbases.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import static frostbases.PowerType.*;

/** A fitter's chalk line. The brass rail is the actual swept path, with an
 * open frame at its end. Never inspect a neighbouring mechanism or its owner. */
final class GateSketch {
    private static final int CHALK=0xd798f8de, BRASS=0xffffc461, ERR=0xffff7754;
    private static GateBlock.Fitting previous;
    private static long first;
    private GateSketch(){}

    static boolean draw(Minecraft mc,RenderLevelStageEvent evt,MultiBufferSource.BufferSource ink,PowerNode installed) {
        var item=mc.player.getMainHandItem();
        GateBlock.Fitting f;
        boolean reverse=false;
        if (installed!=null) {
            if (installed.type()!=LOCK || GateBlock.open(installed.getBlockState())) return false;
            f=new GateBlock.Fitting(installed.getBlockPos(),installed.front(),LOCK,true,true);
            reverse=installed.mirrored();
        } else {
            if (!(item.getItem() instanceof BlockItem kit) || !(kit.getBlock() instanceof GateBlock) ||
                    !(mc.hitResult instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK) {
                previous=null;
                return false;
            }
            f=GateBlock.fitting(new BlockPlaceContext(mc.player,InteractionHand.MAIN_HAND,item,hit));
            if (f==null) {previous=null;return false;}
        }
        var eye=evt.getCamera().getPosition();
        Vec3 base=Vec3.atBottomCenterOf(f.pos()).subtract(eye);
        var pose=evt.getPoseStack();
        var pen=ink.getBuffer(RenderType.lines());
        boolean ok=f.supported() && f.room();
        pose.pushPose();
        pose.translate(base.x,base.y,base.z);
        pose.mulPose(Axis.YP.rotationDegrees(180-f.face().toYRot()));
        pose.translate(-.5,0,-.5);
        var type=f.type();
        int sides=type==SHUTTER?2:1;
        if (installed==null) {
            // Inward ticks at the four jamb corners and a small cross on a
            // blocked span. The guide deliberately makes no claim of permission.
            double side=type==SHUTTER?-1:0;
            frame(pose.last(),pen,side+.02,.034,.5,.98,1.968,ok?CHALK:ERR);
            if (!ok) {
                stroke(pose.last(),pen,side+.1,.13,.5,.9,1.87,.5,ERR);
                stroke(pose.last(),pen,.9,.13,.5,side+.1,1.87,.5,ERR);
            }
        }
        if (ok) {
            // The cover can choose either side at the moment it opens. The
            // outline here only marks its running edges, never predicts a wall.
            if (type==SECRET) {
                for (int d=-1;d<=1;d+=2) {
                    var path=GateTravel.transform(SECRET,d<0,false,1);
                    arrow(pose.last(),pen,.5,.84,.17,.5+path.slide(),.84,.17);
                }
            } else {
                for (int i=0;i<sides;i++) path(pose,pen,type,reverse,i!=0);
            }
        }
        pose.popPose();
        ink.endBatch();
        if (installed!=null) return true;
        long tick=mc.level.getGameTime();
        if (!f.equals(previous) || tick<first) {first=tick;previous=f;}
        if (tick-first>=5 && tick-first<56) {
            String key=!f.room()?"tight":!f.supported()?"floor":
                type==SHUTTER?"double":type==LOCK?"slide":type==SECRET?"secret":"sweep";
            WorkshopAim.legend(mc,evt,mc.hitResult.getLocation().subtract(eye),
                    Component.translatable("power.frostbases.plan."+key),ok?BRASS:ERR);
            ink.endBatch();
        }
        return true;
    }

    private static void path(PoseStack pose,VertexConsumer pen,PowerType type,boolean reverse,boolean second) {
        var box=GateTravel.outline(type,second);
        var finish=GateTravel.transform(type,reverse,second,1);
        var centre=box.getCenter();
        double z=centre.z;
        if (type==HATCH) {
            // Follow the moving edge, not the hinge.
            double x=box.minX-GateTravel.AXLE_X;
            double a=box.minX,b=GateTravel.AXLE_Z;
            for (int i=1;i<=8;i++) {
                double angle=Math.toRadians(GateTravel.transform(type,false,false,i/8.).angle());
                double u=GateTravel.AXLE_X+x*Math.cos(angle),v=GateTravel.AXLE_Z-x*Math.sin(angle);
                if (i==8) arrow(pose.last(),pen,a,.28,b,u,.28,v);
                else stroke(pose.last(),pen,a,.28,b,u,.28,v,BRASS);
                a=u;b=v;
            }
        } else {
            double mid=centre.x;
            stroke(pose.last(),pen,mid,.29,z,mid,.29,z+finish.lift(),BRASS);
            arrow(pose.last(),pen,mid,.29,z+finish.lift(),mid+finish.slide(),.29,z+finish.lift());
        }
        pose.pushPose();
        if (type==HATCH) {
            pose.translate(GateTravel.AXLE_X,0,GateTravel.AXLE_Z);
            pose.mulPose(Axis.YP.rotationDegrees(finish.angle()));
            pose.translate(-GateTravel.AXLE_X,0,-GateTravel.AXLE_Z);
        } else pose.translate(finish.slide(),0,finish.lift());
        frame(pose.last(),pen,box.minX,box.minY,z,box.maxX,box.maxY,BRASS);
        pose.popPose();
    }

    private static void frame(PoseStack.Pose p,VertexConsumer pen,double x,double y,double z,double X,double Y,int color) {
        stroke(p,pen,x,y,z,X,y,z,color);
        stroke(p,pen,x,Y,z,X,Y,z,color);
        for (int end=0;end<2;end++) {
            double at=end==0?x:X,dx=end==0?.113:-.113;
            stroke(p,pen,at,y,z,at,y+.55,z,color);
            stroke(p,pen,at,Y,z,at,Y-.55,z,color);
            stroke(p,pen,at,y+.125,z,at+dx,y+.125,z,color);
            stroke(p,pen,at,Y-.125,z,at+dx,Y-.125,z,color);
        }
    }
    private static void arrow(PoseStack.Pose p,VertexConsumer pen,double x,double y,double z,double X,double Y,double Z) {
        stroke(p,pen,x,y,z,X,Y,Z,BRASS);
        double r=Math.hypot(X-x,Z-z);
        if (r<1.e-6)return;
        double u=(X-x)/r,v=(Z-z)/r;
        for (int d=-1;d<=1;d+=2)
            stroke(p,pen,X,Y,Z,X-.18*u+d*.09*v,Y,Z-.18*v-d*.09*u,BRASS);
    }
    private static void stroke(PoseStack.Pose p,VertexConsumer pen,double x,double y,double z,double X,double Y,double Z,int color) {
        double length=Math.sqrt((X-x)*(X-x)+(Y-y)*(Y-y)+(Z-z)*(Z-z));
        if (length<1.e-6)return;
        float a=(float)((X-x)/length),b=(float)((Y-y)/length),c=(float)((Z-z)/length);
        pen.addVertex(p,(float)x,(float)y,(float)z).setColor(color).setNormal(p,a,b,c);
        pen.addVertex(p,(float)X,(float)Y,(float)Z).setColor(color).setNormal(p,a,b,c);
    }
}
