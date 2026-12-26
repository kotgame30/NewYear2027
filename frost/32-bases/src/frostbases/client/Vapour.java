package frostbases.client;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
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
    // Read a vanilla smoke sprite from the active pack at emission time.
    // No registration, copied texture or sprite retained across a reload.
    private static final ResourceLocation[] FRAMES=java.util.stream.IntStream.range(0,8)
        .mapToObj(i->ResourceLocation.withDefaultNamespace("big_smoke_"+i)).toArray(ResourceLocation[]::new);
    private static final ResourceLocation[] FLAKES=java.util.stream.IntStream.range(4,8)
        .mapToObj(i->ResourceLocation.withDefaultNamespace("generic_"+i)).toArray(ResourceLocation[]::new);
    // The usual translucent particle pass writes to the depth buffer. A
    // nearly transparent foreground curl would hide all deeper layers while
    // leaving the wall behind them readable. Give the entire cloud one
    // translucent batch. Scene depth testing stays ON, smoke cannot paint
    // over a wall. ParticleEngine resets depth writes at the end of the pass.
    private static final ParticleRenderType CURTAIN=new ParticleRenderType(){
        @Override public BufferBuilder begin(Tesselator tess,TextureManager textures){
            var buffer=PARTICLE_SHEET_TRANSLUCENT.begin(tess,textures);
            RenderSystem.depthMask(false);
            return buffer;
        }
        @Override public boolean isTranslucent(){return true;}
        @Override public String toString(){return "frostbases:curtain";}
    };
    private static final class Curl extends TextureSheetParticle {
        private final float opacity,spin;
        Curl(ClientLevel level,double x,double y,double z,TextureAtlas atlas,boolean broad,int kind){
            super(level,x,y,z);
            var frames=broad?FRAMES:FLAKES;
            setSprite(atlas.getSprite(frames[random.nextInt(frames.length)]));
            float tint=.74f+random.nextFloat()*.16f;
            if(kind==AMBER)setColor(Math.min(1f,tint*1.25f),tint*.54f,tint*.12f);
            else if(kind==FRAIL)setColor(tint*.81f,tint*.37f,tint*1.10f);
            else setColor(tint*.95f,tint,tint*1.04f);
            lifetime=(kind==WHITE?(broad?26:18):17)+random.nextInt(8);
            quadSize=(kind==WHITE?(broad?1.04f:.72f):kind==AMBER?.53f:.48f)*(.86f+.34f*random.nextFloat());
            opacity=kind==WHITE?(broad?.46f:.31f):kind==AMBER?.42f:.37f;
            spin=(random.nextFloat()-.5f)*(broad?.065f:.12f);
            oRoll=roll=(random.nextFloat()-.5f)*1.25f;
            xd=(random.nextDouble()-.5)*.021;
            zd=(random.nextDouble()-.5)*.021;
            yd=kind==AMBER?-.014-random.nextDouble()*.012:.007+random.nextDouble()*.016;
            friction=.985f;
            setSize(.12f,.12f);
        }
        @Override public ParticleRenderType getRenderType(){return CURTAIN;}
        @Override public void tick(){
            oRoll=roll;roll+=spin;
            super.tick();
        }
        @Override public float getQuadSize(float dt){
            return quadSize*(.62f+.68f*(age+dt)/lifetime);
        }
        @Override public void render(VertexConsumer mesh,Camera camera,float dt){
            // A player can walk into a particle after it was emitted. Start
            // fading it *before* it fills the screen. Fog handles the interior.
            float near=Mth.clamp((float)((camera.getPosition().distanceToSqr(x,y,z)-1.0)/5.25),0,1);
            float t=(age+dt)/lifetime;
            // From outside it still reads as a curtain. In the cloud the
            // camera already has distance fog, so avoid doubling its opacity.
            float window=camera.getEntity()==viewer?1-.65f*Mth.lerp(dt,last,amount):1;
            alpha=window*opacity*near*Mth.clamp(Math.min(t*5,(1-t)*2.65f),0,1);
            if(alpha>.025f)super.render(mesh,camera,dt);
        }
    }
    private static int used;
    private static long burst=Long.MIN_VALUE;
    private static final ParticleOptions GOLD=new DustParticleOptions(new Vector3f(1,.58f,.12f),.99f);
    private static final ParticleOptions IRIS=new DustParticleOptions(new Vector3f(.74f,.38f,.96f),.86f);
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
        var mode=mc.options.particles().get();
        boolean thin=mode==ParticleStatus.MINIMAL;
        int budget=thin?18:mode==ParticleStatus.DECREASED?56:112;
        if(burst!=mc.level.getGameTime()){used=0;burst=mc.level.getGameTime();}
        var atlas=wave.kind()!=SNOW && mc.getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES)
            instanceof TextureAtlas sprites?sprites:null;
        var eye=mc.gameRenderer.getMainCamera().getPosition();
        int n=0,colourIndex=0;
        for(int packed:wave.points()){
            var v=wave.unpack(packed);
            // No billboard over the crosshair. The local fog below supplies
            // the near field and leaves a readable path along the wall.
            double dist=eye.distanceToSqr(v);
            if(dist>30*30 || dist<(wave.kind()==WHITE?1.38:.32) || thin && (++n%3!=0))continue;
            double x=v.x,y=v.y,z=v.z;
            switch(wave.kind()){
                case WHITE -> {
                    int count=thin || dist>16*16 || mode==ParticleStatus.DECREASED?1:1+wave.density();
                    for(int i=0;i<count && used<budget;i++,used++){
                        if(atlas!=null)mc.particleEngine.add(new Curl(mc.level,x,y,z,atlas,i==0,WHITE));
                        else mc.level.addParticle(ParticleTypes.WHITE_SMOKE,x,y,z,0,.01,0);
                    }
                }
                case AMBER -> {
                    // A low drifting amber veil with smaller warm motes, rather than a
                    // screen full of huge dust squares. Preserve the exact server samples.
                    int sample=colourIndex++;
                    if(used<budget && atlas!=null && !thin){
                        mc.particleEngine.add(new Curl(mc.level,x,y,z,atlas,true,AMBER));used++;
                    }
                    if(used<budget && (thin || atlas==null || sample%3!=2)){
                        mc.level.addParticle(GOLD,x,y,z,0,-.035,0);used++;
                    }
                    if(used<budget && !thin && wave.density()>0 && sample%5==0){
                        mc.level.addParticle(ParticleTypes.FALLING_HONEY,x,y,z,0,-.08,0);used++;
                    }
                }
                case FRAIL -> {
                    // Thin violet wisps rise faster than amber. Fine motes preserve
                    // a readable difference even on the minimum particle setting.
                    int sample=colourIndex++;
                    if(used<budget && !thin && atlas!=null){
                        mc.particleEngine.add(new Curl(mc.level,x,y,z,atlas,false,FRAIL));used++;
                    }
                    if(used<budget && (thin || atlas==null || sample%3!=2)){
                        mc.level.addParticle(IRIS,x,y,z,0,.022,0);used++;
                    }
                }
                case SNOW -> {
                    if(used<budget){mc.level.addParticle(ParticleTypes.SNOWFLAKE,x,y,z,0,.013,0);used++;}
                    if(used<budget && wave.density()>0){mc.level.addParticle(ParticleTypes.ITEM_SNOWBALL,x,y,z,0,.02,0);used++;}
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
