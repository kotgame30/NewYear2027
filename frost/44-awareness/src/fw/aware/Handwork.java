package fw.aware;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Quaternionf;
import static java.lang.Math.*;
import static fw.aware.SteelPaint.ease;

/** Keep the real blade (including enchantments, shape and oil) in its wielder's
 * grip throughout sharpening. Only the sweep and contact sparks belong to the wheel. */
public final class Handwork {
    static double beat(double age){
        double v=(age%24)/24;
        return ease((v-.23)/.116)*(1-ease((v-.375)/.47));
    }
    private static ChapterView.Cue smith(LivingEntity x){
        if(!Melee.sword(x.getMainHandItem())||!x.isAlive()||x.isInvisible())return null;
        for(var c:ChapterView.cues)if(c.f.actor()==x.getId()&&c.f.phase()==ChapterFX.BUILD&&switch(c.f.skill()){
            case Chapters.HALLMARK,Chapters.MASTERWORK,Chapters.TEMPER,Chapters.SETTING->true;
            default->false;
        })return c;
        return null;
    }
    private static double phase(LivingEntity x){
        var cue=ChapterView.find(x.getId(),Chapters.HONE,ChapterFX.BUILD);
        if(cue==null||x.isInvisible()||!x.isAlive()||!Melee.sword(x.getMainHandItem()))return -1;
        return cue.age(SteelHud.clock());
    }
    private static void edge(PoseStack pose,MultiBufferSource src,int light,LivingEntity x,Vec3 grip,int side,double age,boolean first,ChapterView.Cue forge){
        var mc=Minecraft.getInstance();var sword=x.getMainHandItem();
        double v=sin(age*PI/8),pull=ease(age/4)*ease((80-age)/5);
        var pivot=BladeFilm.grip(sword);
        double yaw=PI*.5+side*(first?.84+.15*v:.233+.165*v);
        double slope=(first?.115:-.134)+.065*v+(1-pull)*.86;
        double flat=(first?-.22:-.62)*side;
        if(forge!=null){
            boolean rune=forge.f.skill()==Chapters.HALLMARK;
            double press=beat(age);
            double a=forge.a(SteelHud.clock(),6,7);
            double target=forge.f.from().y-x.getY()+(rune?.071:.038);
            double dz=forge.f.from().subtract(x.position()).horizontalDistance()+grip.z;
            // Keep the edge at the table as the grip moves with the arm. For
            // distant work the item is never stretched to reach another block.
            double tilt=atan2(target-(1.50+grip.y),max(.86,dz));
            yaw=PI*.5+side*(.14+.027*sin(age*.198));
            slope=(1-a)*.84+a*(max(-.24,min(.49,tilt))+.043*(1-press));
            flat=side*(-1.01-.18*press);
        }
        pose.pushPose();
        try{
            pose.translate(grip.x,grip.y,grip.z);
            pose.mulPose(new Quaternionf().rotateY((float)yaw).rotateZ((float)slope).rotateX((float)flat).rotateZ((float)(-PI*.25)));
            float scale=first?.733f:1.04f;
            pose.scale(scale,scale,scale);pose.translate(.5-pivot,.5-pivot,0);
            mc.getItemRenderer().renderStatic(sword,ItemDisplayContext.NONE,light,OverlayTexture.NO_OVERLAY,pose,src,mc.level,0);
        }finally{pose.popPose();}
    }
    public static boolean hand(LivingEntity x,HumanoidArm arm,PoseStack pose,MultiBufferSource src,int light){
        if(arm!=x.getMainArm())return false;
        var forge=smith(x);
        double age=forge==null?phase(x):forge.age(SteelHud.clock());if(age<0)return false;
        if(!(x instanceof net.minecraft.client.player.AbstractClientPlayer player)||!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer render))return false;
        var model=render.getModel();int side=arm==HumanoidArm.RIGHT?1:-1;
        var grip=PourView.joint(side>0?model.rightArm:model.leftArm,side);
        pose.pushPose();
        try{
            pose.scale(-1,-1,1);
            edge(pose,src,light,x,grip.add(0,-.013,-.086),side,age,false,forge);
        }finally{pose.popPose();}
        return true;
    }
    static boolean first(RenderHandEvent e){
        if(e.getHand()!=InteractionHand.MAIN_HAND)return false;
        var mc=Minecraft.getInstance();var x=mc.player;
        double age=phase(x);if(age<0)return false;
        if(!(mc.getEntityRenderDispatcher().getRenderer(x) instanceof PlayerRenderer render))return false;
        int side=x.getMainArm()==HumanoidArm.RIGHT?1:-1;
        double v=sin(age*PI/8),a=ease(age/4)*ease((80-age)/5);
        var grip=new Vec3(side*(.476-.102*a+.044*v),-.53+.21*a+.017*v,-.71-.166*a-.117*v);
        var pose=e.getPoseStack();var src=e.getMultiBufferSource();int light=e.getPackedLight();
        PourView.arm(pose,src,light,render.getModel(),x.getSkin().texture(),grip,side,.71,.29);
        edge(pose,src,light,x,grip,side,age,true,null);
        e.setCanceled(true);return true;
    }
    private Handwork(){}
}
