package fw.snowroot;

import com.mojang.blaze3d.shaders.FogShape;
import net.minecraft.client.*;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Cool aerial perspective at distance, with an open, high visibility centre for the fights.
 * Keep vanilla fluid and status effect fog, and blend only around the mouth and within the sanctuary. */
@EventBusSubscriber(modid=Snowroot.ID, value=Dist.CLIENT)
public final class Air {
    private static double cloud(Vec3 p,double x,double y,double z,double outer,double inner){
        double u=Math.clamp((outer-Math.sqrt(p.distanceToSqr(x,y,z)))/(outer-inner),0,1);
        return u*u*(3-2*u);
    }
    static boolean active(Camera cam){
        var m=Minecraft.getInstance();
        return m.level!=null&&m.player!=null&&cam.getFluidInCamera()==FogType.NONE&&!m.player.hasEffect(MobEffects.BLINDNESS)&&!m.player.hasEffect(MobEffects.DARKNESS)
            && Site.ambience(m.level,cam.getPosition())>0;
    }
    @SubscribeEvent public static void colour(ViewportEvent.ComputeFogColor e){
        if(!active(e.getCamera()))return;
        Vec3 p=Site.local(e.getCamera().getPosition());
        float weight=Site.ambience(Minecraft.getInstance().level,e.getCamera().getPosition());
        double lavender=cloud(p,191,65,-117,50,21), braid=cloud(p,133,14,100,46,26),lake=cloud(p,0,-12,66,59,25);
        double warm=cloud(p,34,78,-45,42,18),dawn=cloud(p,-2,185,120,65,21);
        double airy=Math.max(cloud(p,-114,143,-45,42,21),Math.max(cloud(p,217,27,56,48,20),cloud(p,-120,106,-162,40,18)));
        e.setRed((1-weight)*e.getRed()+weight*(float)(.102+.167*lavender+.104*braid+.102*warm+.039*airy+.31*dawn));
        e.setGreen((1-weight)*e.getGreen()+weight*(float)(.227+.025*lavender+.078*braid-.026*warm+.088*airy+.264*dawn+.04*lake));
        e.setBlue((1-weight)*e.getBlue()+weight*(float)(.368+.127*lavender+.174*braid-.145*warm+.155*airy+.234*dawn+.082*lake));
    }
    @SubscribeEvent public static void fog(ViewportEvent.RenderFog e){
        if(e.getMode()!=FogRenderer.FogMode.FOG_TERRAIN||e.getType()!=FogType.NONE||!active(e.getCamera())||e.getFarPlaneDistance()<52)return;
        Vec3 p=Site.local(e.getCamera().getPosition());
        float weight=Site.ambience(Minecraft.getInstance().level,e.getCamera().getPosition());
        double open=cloud(p,0,-11,66,57,32);
        double dense=Math.max(cloud(p,-111,140,-41,42,22),Math.max(cloud(p,132,15,101,49,26),cloud(p,212,27,58,50,28)));
        double grove=cloud(p,-111,140,-41,42,22), deep=cloud(p,212,27,58,50,28), canopy=cloud(p,132,15,101,49,26);
        double near=11.2-dense*1.6+open*8+grove*5,far=93-9*dense+20*open+grove*9+deep*2+canopy*3;
        e.setNearPlaneDistance((float)Math.min(near*weight+e.getNearPlaneDistance()*(1-weight),e.getNearPlaneDistance()));
        e.setFarPlaneDistance((float)Math.min(far*weight+e.getFarPlaneDistance()*(1-weight),e.getFarPlaneDistance()));
        e.setFogShape(FogShape.SPHERE);e.setCanceled(true);
    }
}
