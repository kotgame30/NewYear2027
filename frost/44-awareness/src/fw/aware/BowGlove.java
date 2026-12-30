package fw.aware;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import static fw.aware.DefenseGear.*;
import static fw.aware.SteelPaint.*;

/** Grip and release have different poses. The string runs between two
 * fingers. The cuff meets the player's real sleeve in both handednesses. */
final class BowGlove {
    private static final int PALM=0x392937, PAD=0x674237, STITCH=0xd79c50, WRAP=0x254942;
    final Vec3 palm,toward,forward,lateral,up;
    final double size;
    final int s;
    BowGlove(Vec3 at,int side,double scale,Vec3 wrist){
        s=side;size=scale;palm=at;
        toward=wrist.normalize();
        forward=Z.reverse();
        up=Y;
        lateral=X.scale(side);
    }
    Vec3 point(double x,double y,double z){
        return palm.add(s*x*size,y*size,-z*size);
    }
    void sleeve(PoseStack pose,MultiBufferSource src,int light,PlayerModel<?> model,ResourceLocation skin){
        var arm=s>0?model.rightArm:model.leftArm;
        var sleeve=s>0?model.rightSleeve:model.leftSleeve;
        var a=arm.storePose();var b=sleeve.storePose();
        boolean visible=arm.visible;
        var end=palm.add(toward.scale(.157*size));
        pose.pushPose();
        try{
            pose.translate(end.x,end.y,end.z);
            pose.mulPose(new Quaternionf().rotationTo(0f,-1f,0f,(float)toward.x,(float)toward.y,(float)toward.z));
            pose.scale((float)(.61*size),(float)(1.32*size),(float)(.61*size));
            pose.translate(.0625*s,-.625,0);
            arm.loadPose(PartPose.ZERO);sleeve.loadPose(PartPose.ZERO);arm.visible=true;
            arm.render(pose,src.getBuffer(RenderType.entitySolid(skin)),light,OverlayTexture.NO_OVERLAY);
            if(sleeve.visible)sleeve.render(pose,src.getBuffer(RenderType.entityTranslucent(skin)),light,OverlayTexture.NO_OVERLAY);
        }finally{arm.loadPose(a);sleeve.loadPose(b);arm.visible=visible;pose.popPose();}
    }
    void cuff(DefenseGear g,int accent){
        Vec3 a=normal(toward,Y),b=toward.cross(a).normalize();
        double[] d={-.012,.039,.056,.071,.082,.132,.153,.177,.196,.222,.237};
        double[] r={.050,.058,.056,.069,.069,.077,.081,.083,.086,.091,.080};
        int[] dye={PALM,0x382538,0xb27534,0x51352d,WRAP,0x133b39,0x53322d,STITCH,0xd4c4a9,0x8c7761};
        for(int i=1;i<d.length;i++)
            g.band(palm,toward,a,b,d[i-1]*size,d[i]*size,r[i-1]*size,r[i]*size,dye[i-1]);
        Vec3 face=palm.add(toward.scale(.111*size)).add(a.scale(.079*size));
        g.stud(face,toward,b,a,.032*size,BRASS);
        g.stud(face.add(a.scale(.008*size)),toward,b,a,.019*size,accent);
    }
    void piece(BowRig rig,Vec3 a,Vec3 b,double w0,double w1,double h,int color){
        rig.rod(a,b,Y,w0*size,w1*size,h*size,color,shade(color,1.35));
    }
    void hold(BowRig rig,DefenseGear g,int accent){
        cuff(g,accent);
        piece(rig,point(-.012,0,-.013),point(-.076,.016,-.007),.061,.064,.046,PALM);
        for(int i=0;i<4;i++){
            double y=.065-i*.034;
            Vec3 knuckle=point(-.031,y,.022),hinge=point(-.083,y+.006,.04);
            piece(rig,knuckle,hinge,.016,.015,.022,i==0?PAD:PALM);
            piece(rig,hinge,point(-.106,y+.001,-.017),.014,.013,.018,i==1?0x573631:PAD);
        }
        piece(rig,point(-.022,.025,-.028),point(-.066,.062,-.042),.023,.018,.018,PAD);
        piece(rig,point(-.066,.062,-.042),point(-.089,.079,-.027),.018,.016,.016,PALM);
    }
    void hook(BowRig rig,DefenseGear g,double release,int accent){
        cuff(g,accent);
        piece(rig,point(-.016,0,0),point(-.056,.022,.005),.052,.049,.033,PALM);
        for(int i=0;i<3;i++){
            double y=i==0?.058:i==1?-.002:-.032;
            double f=i==2?.019:0;
            Vec3 a=point(-.029,y,.015),b=point(-.086+f,y,.037+.037*release);
            Vec3 end=point(-.097+f-.018*(1-release),y+.002,-.006+.085*release);
            piece(rig,a,b,.014,.013,.014,i==0?PAD:0x573738);
            piece(rig,b,end,.013,.012,.014,PAD);
            piece(rig,end,point(-.088+f-.011*release,y,-.021+.10*release),.012,.011,.011,0x342630);
        }
        piece(rig,point(-.012,.029,-.021),point(-.066,.046,-.032),.017,.017,.013,PAD);
    }
}
