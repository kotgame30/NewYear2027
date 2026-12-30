package frostbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import frostbases.EquipmentSeries;
import net.minecraft.client.renderer.RenderType;

/** The reflector and its hot glass are inside the three existing apertures.
 * No sprite faces the camera. The grille and hood still occlude the light. */
final class WarningLens {
    private WarningLens(){}
    static boolean flash(long tick){
        int phase=Math.floorMod(tick,32);
        return phase<7 || phase>=11 && phase<18;
    }
    static void sweep(PowerRenderer.Draw r,float partial){
        var style=r.n().series();
        float y=style==EquipmentSeries.PHINEAS?8f:8.82f;
        float z=switch(style){case STANDARD->1.41f;case DESPICABLE->2.56f;case PHINEAS->3.53f;};
        float radius=style==EquipmentSeries.STANDARD?4.7f:3.58f;
        var clock=r.n().getLevel().getGameTime();
        float t=Math.floorMod(clock,32)+partial;
        float phase=(t>=11?t-11:t)/7;
        float k=Math.min(1,Math.min(phase,1-phase)*4);
        var poses=r.pose();
        poses.pushPose();
        poses.scale(1/16f,1/16f,1/16f);
        poses.translate(8,y,z);
        var pos=poses.last();
        var v=r.buffer().getBuffer(RenderType.debugQuads());
        // A wide vermilion face in sunshine, with a warm strip
        // travelling across the glass. Confined to this local lens.
        float u=(phase*2-1)*radius*.76f;
        for(int i=-4;i<=4;i++){
            float y0=i*radius*.21f;
            float w=radius*(float)Math.sqrt(1-(i*.21f)*(i*.21f));
            float a=y0-radius*.106f,b=y0+radius*.106f;
            glass(v,pos,-w,a,w,b,0,0xCCFF3015);
            float left=Math.max(-w,u-radius*.34f);
            float right=Math.min(w,u+radius*.34f);
            if(right>left)glass(v,pos,left,a,right,b,-.023f,(int)(210*k)<<24|0xffae38);
        }
        float core=radius*(.18f+.13f*k);
        glass(v,pos,-core,-core,core,core,-.052f,0xFFFEE999);
        poses.popPose();
    }
    private static void glass(VertexConsumer v,PoseStack.Pose t,float x,float y,float a,float b,float z,int color){
        v.addVertex(t,x,y,z).setColor(color);v.addVertex(t,x,b,z).setColor(color);
        v.addVertex(t,a,b,z).setColor(color);v.addVertex(t,a,y,z).setColor(color);
    }
}
