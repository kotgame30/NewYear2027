package frostbases.client;

import com.mojang.blaze3d.shaders.FogShape;
import frostbases.FrostBases;
import frostbases.MistPuffs;
import static frostbases.MistPuffs.*;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.*;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.joml.Vector3f;

/** All particles come from points already clipped against the room. No local
 * search for blocks, players, guards or line ownership. The soft sight limit
 * needs fresh contact pulses. It cannot survive a dimension or body change. */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class Vapour {
    private static final ParticleOptions GOLD=new DustParticleOptions(new Vector3f(1,.54f,.08f),1.85f);
    private static final ParticleOptions IRIS=new DustParticleOptions(new Vector3f(.71f,.32f,.96f),1.62f);
    private static ClientLevel scene;
    private static LocalPlayer viewer;
    private static int fresh;
    private static float amount,last;
    private static void clear(){
        scene=null;viewer=null;fresh=0;last=amount=0;
    }
    public static void puff(MistPuffs wave){
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null)return;
        if(wave.kind()==WHITE && wave.inside() && !mc.player.isSpectator()){
            if(scene!=mc.level || viewer!=mc.player)clear();
            scene=mc.level;viewer=mc.player;fresh=7;
        }
        var random=mc.level.random;
        boolean thin=mc.options.particles().get()==ParticleStatus.MINIMAL;
        int n=0;
        for(int packed:wave.points()){
            var v=wave.unpack(packed);
            // No billboard over the crosshair. The local fog below supplies
            // the near field and leaves a readable path along the wall.
            double dist=mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(v);
            if(dist>30*30 || dist<(wave.kind()==WHITE?1.38:.32) || thin && (++n%3!=0))continue;
            double x=v.x,y=v.y,z=v.z;
            switch(wave.kind()){
                case WHITE -> {
                    int count=thin?1:1+wave.density();
                    for(int i=0;i<count;i++){
                        var particle=mc.particleEngine.createParticle(i==0?ParticleTypes.CLOUD:ParticleTypes.WHITE_SMOKE,
                            x,y,z,0,0,0);
                        if(particle==null)continue;
                        float grey=random.nextFloat()*.16f+.64f;
                        particle.setColor(grey*.92f,grey,grey*1.04f);
                        particle.setLifetime(16+random.nextInt(10));
                        particle.setParticleSpeed((random.nextDouble()-.5)*.021,.008+random.nextDouble()*.016,
                            (random.nextDouble()-.5)*.021);
                        particle.scale(i==0?2.45f:4.7f);
                    }
                }
                case AMBER -> {
                    mc.level.addParticle(GOLD,x,y,z,0,-.045,0);
                    if(wave.density()>0)mc.level.addParticle(ParticleTypes.FALLING_HONEY,x,y,z,0,-.11,0);
                }
                case FRAIL -> mc.level.addParticle(IRIS,x,y,z,0,.022,0);
                case SNOW -> {
                    mc.level.addParticle(ParticleTypes.SNOWFLAKE,x,y,z,0,.013,0);
                    if(wave.density()>0)mc.level.addParticle(ParticleTypes.ITEM_SNOWBALL,x,y,z,0,.02,0);
                }
            }
        }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        if(scene==null)return;
        var mc=Minecraft.getInstance();
        if(scene!=mc.level || viewer!=mc.player || !viewer.isAlive() || viewer.isSpectator()){clear();return;}
        if(mc.isPaused())return;
        last=amount;
        if(fresh>0){fresh--;amount=Math.min(1,amount+.20f);}
        else if(amount>0)amount=Math.max(0,amount-.18f);
        else clear();
    }
    private static float alpha(ViewportEvent event){
        var mc=Minecraft.getInstance();
        if(viewer==null || scene!=mc.level || viewer!=mc.player || event.getCamera().getEntity()!=viewer ||
            event.getCamera().getFluidInCamera()!=FogType.NONE || viewer.hasEffect(MobEffects.BLINDNESS) ||
            viewer.hasEffect(MobEffects.DARKNESS))return 0;
        return Mth.lerp(Mth.clamp((float)event.getPartialTick(),0f,1f),last,amount);
    }
    @SubscribeEvent public static void fog(ViewportEvent.RenderFog event){
        float a=alpha(event);
        if(a<=.01f || event.getType()!=FogType.NONE)return;
        float far=Math.min(event.getFarPlaneDistance(),4.25f/a);
        float near=Math.min(event.getNearPlaneDistance(),.76f/a);
        if(far<=near || far>=event.getFarPlaneDistance())return;
        event.setNearPlaneDistance(near);
        event.setFarPlaneDistance(far);
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true);
    }
    @SubscribeEvent public static void tint(ViewportEvent.ComputeFogColor event){
        float a=alpha(event)*.82f;
        if(a<=0)return;
        // Leave the time of day perceptible. Mist is not night vision.
        float light=.48f+.28f*event.getGreen();
        event.setRed(Mth.lerp(a,event.getRed(),light*.92f));
        event.setGreen(Mth.lerp(a,event.getGreen(),light));
        event.setBlue(Mth.lerp(a,event.getBlue(),light*1.05f));
    }
}
