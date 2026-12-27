package fw.rimewild;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.io.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.client.sounds.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@EventBusSubscriber(modid=Rimewild.ID,value=Dist.CLIENT)
public final class ForestClient {
    static final ResourceLocation ATLAS=Rimewild.at("textures/brina.png");
    static final Map<Kin,Shape> meshes=new EnumMap<>(Kin.class);
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        Rimewild.FOLK.forEach((k,v)->e.registerEntityRenderer(v.get(),ctx->new Body(ctx,k)));
        e.registerEntityRenderer(Rimewild.GEM.get(),Blank::new);
        e.registerEntityRenderer(Rimewild.BOLT.get(),SpellDraw.Bolt::new);
        e.registerEntityRenderer(Rimewild.TRACE.get(),SpellDraw.Mark::new);
    }
    @SubscribeEvent public static void sprinkles(RegisterParticleProvidersEvent event){
        for(var f:Flake.values())event.registerSpriteSet(f.type.get(),sprites->
            (type,world,x,y,z,vx,vy,vz)->new Bit(world,sprites,f,x,y,z,vx,vy,vz));
    }
    static volatile boolean quiet;
    @SubscribeEvent public static void localHush(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null){quiet=false;return;}
        if((mc.player.tickCount&1)!=0)return;
        Vec3 ear=mc.player.getEyePosition();
        quiet=!mc.level.getEntitiesOfClass(Scar.class,mc.player.getBoundingBox().inflate(9),s->
            s.style()==Scar.Kind.SILENCE&&ear.distanceToSqr(s.position())<s.radius()*s.radius()&&Combat.clear(s,s.position(),ear)).isEmpty();
    }
    @SubscribeEvent public static void attenuate(PlaySoundEvent e){
        if(!quiet)return;
        SoundInstance s=e.getSound();
        if(s==null||s.isRelative()||s.isLooping()||s instanceof TickableSoundInstance||s.getLocation().getNamespace().equals(Rimewild.ID))return;
        switch(s.getSource()){
            case WEATHER,AMBIENT,BLOCKS,NEUTRAL -> e.setSound(new Damped(s));
            case PLAYERS -> {if(s.getLocation().getPath().contains("step"))e.setSound(new Damped(s));}
            default -> {}
        }
    }
    record Damped(SoundInstance s) implements SoundInstance{
        public ResourceLocation getLocation(){return s.getLocation();}
        public Sound getSound(){return s.getSound();}
        public WeighedSoundEvents resolve(SoundManager manager){return s.resolve(manager);}
        public SoundSource getSource(){return s.getSource();}
        public boolean isLooping(){return false;}
        public boolean isRelative(){return s.isRelative();}
        public int getDelay(){return s.getDelay();}
        public float getVolume(){return s.getVolume()*.211f;}
        public float getPitch(){return s.getPitch()*.872f;}
        public double getX(){return s.getX();}
        public double getY(){return s.getY();}
        public double getZ(){return s.getZ();}
        public Attenuation getAttenuation(){return s.getAttenuation();}
        public boolean canPlaySound(){return s.canPlaySound();}
    }
    static final class Bit extends TextureSheetParticle {
        final SpriteSet set;final float rollSpeed;final boolean bright;
        Bit(ClientLevel world,SpriteSet sprites,Flake f,double x,double y,double z,double vx,double vy,double vz){
            super(world,x,y,z);
            set=sprites;
            bright=f!=Flake.BARK&&f!=Flake.PETAL;
            hasPhysics=true;setSize(.033f,.033f);gravity=f.pull;
            friction=f==Flake.QUILL?.962f:.918f;
            xd=vx;yd=vy+(gravity>=.2?.059:.026);zd=vz;
            lifetime=f.span+random.nextInt(4);
            quadSize=f.size*(.58f+.62f*random.nextFloat());
            roll=oRoll=random.nextFloat()*6.28f;rollSpeed=(random.nextBoolean()?1:-1)*(.04f+random.nextFloat()*.203f);
            setSpriteFromAge(set);
        }
        @Override public ParticleRenderType getRenderType(){return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
        @Override protected int getLightColor(float delta){return bright?LightTexture.FULL_BRIGHT:super.getLightColor(delta);}
        @Override public void tick(){
            super.tick();if(removed)return;
            oRoll=roll;if(!onGround)roll+=rollSpeed;
            setSpriteFromAge(set);alpha=Math.min(1,(lifetime-age)*.236f);
        }
        @Override public float getQuadSize(float pt){
            double d=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x,y,z);
            return quadSize*(1-.38f*(age+pt)/lifetime)*Mth.clamp((float)(d-.16)*1.46f,0,1);
        }
    }
    static final class Blank extends EntityRenderer<Gem>{
        Blank(EntityRendererProvider.Context ctx){super(ctx);shadowRadius=0;}
        @Override public boolean shouldRender(Gem e,Frustum f,double x,double y,double z){return false;}
        @Override public ResourceLocation getTextureLocation(Gem m){return ATLAS;}
    }
    record Faces(float[] v,int n){}
    static final class Shape{
        final Faces[][] faces;
        final Matrix4f model=new Matrix4f();
        final Matrix3f normal=new Matrix3f();
        final Vector3f dir=new Vector3f();
        Shape(Kin k){
            try(var in=Rig.read("form/"+k.id)){
                int n;
                if(in.readInt()!=0x49434533||in.readUnsignedShort()!=1||(n=in.readUnsignedShort())!=Rig.of(k).bones.length)
                    throw new IOException("Mesh header "+k.id);
                faces=new Faces[2][n];
                for(int i=0;i<n;i++){
                    int count=in.readUnsignedShort();
                    float[][] dst={new float[25*count],new float[25*count]};int[] size={0,0};
                    for(int j=0;j<count;j++){
                        int glow=in.readUnsignedByte(),alpha=in.readUnsignedByte();
                        int pass=alpha<255?1:0;float[] v=dst[pass];int at=size[pass];
                        v[at]=glow;v[at+1]=alpha;for(int u=2;u<25;u++)v[at+u]=in.readFloat();
                        size[pass]+=25;
                    }
                    for(int q=0;q<2;q++)faces[q][i]=new Faces(Arrays.copyOf(dst[q],size[q]),size[q]);
                }
                if(in.read()!=-1)throw new IOException("Unexpected mesh tail "+k.id);
            }catch(IOException e){throw new UncheckedIOException(e);}
        }
        void draw(Denizen m,PoseStack.Pose root,MultiBufferSource buffers,int light,float pt){
            boolean copy=m.copy();
            float fade=m.on("death")?1-Rig.ease((m.frame(pt)/m.act().ticks()-.825f)/.175f):1;
            // A soft neutral sky component keeps dark wool and bark legible in a cave.
            // Emissive chips use the independent per-face light channel, without dynamic lights.
            int sky=light>>>16;
            int fill=Math.round(96*(1-Rig.ease((sky-80)/128f)));
            light=Math.max(fill,light&65535)|(Math.max(144,sky)<<16);
            int opacity=(int)((copy?149:255)*fade);
            if(opacity<4)return;
            float hurt=Math.clamp((m.hurtTime-pt)/10,0,1);
            int blue=copy?255:(int)(255-hurt*59),green=copy?234:(int)(255-hurt*72),red=copy?147:255;
            for(int p=0;p<2;p++){
                RenderType render=p==0&&opacity==255?RenderType.entityCutoutNoCull(ATLAS):RenderType.entityTranslucent(ATLAS);
                VertexConsumer buf=buffers.getBuffer(render);
                for(int i=0;i<faces[p].length;i++){
                    Faces layer=faces[p][i];
                    if(layer.n==0)continue;
                    var bone=m.rig.rig.bones[i];
                    if((bone.lostBit()&m.loss())!=0)continue;
                    var local=m.rig.matrix[i];
                    if(local.m00()*local.m00()+local.m10()*local.m10()+local.m20()*local.m20()<.0001)continue;
                    root.pose().mul(local,model);
                    normal.set(model);
                    boolean dark=m.kin==Kin.WINDFALL&&bone.name().equals("Heart")&&m.on("core");
                    float[] v=layer.v;
                    for(int j=0;j<layer.n;j+=25){
                        int glow=dark?0:(int)v[j];
                        int a=(int)v[j+1]*opacity/255;
                        int block=glow==0?light:Math.max(light&0xffff,glow*240/255)|(Math.max(light>>>16,glow*240/255)<<16);
                        dir.set(v[j+2],v[j+3],v[j+4]).mul(normal).normalize();
                        for(int q=j+5;q<j+25;q+=5)
                            buf.addVertex(model,v[q],v[q+1],v[q+2]).setColor(red,green,blue,a)
                                .setUv(v[q+3],v[q+4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(block).setNormal(dir.x,dir.y,dir.z);
                    }
                }
            }
        }
    }
    static final class Body extends EntityRenderer<Denizen> {
        final Shape shape;
        final Rig.Pose trail;
        Body(EntityRendererProvider.Context ctx,Kin k){
            super(ctx);shape=meshes.computeIfAbsent(k,Shape::new);trail=new Rig.Pose(k);shadowRadius=k.width*.48f;
        }
        @Override public ResourceLocation getTextureLocation(Denizen e){return ATLAS;}
        @Override protected float getShadowRadius(Denizen m){return m.underground()||m.vanished()||m.copy()?0:shadowRadius;}
        @Override public boolean shouldRender(Denizen m,Frustum f,double x,double y,double z){
            return super.shouldRender(m,f,x,y,z)||m.distanceToSqr(x,y,z)<9216&&f.isVisible(m.getBoundingBox().inflate(3,2,3));
        }
        @Override public void render(Denizen m,float yaw,float partial,PoseStack pose,MultiBufferSource out,int light){
            if(m.isInvisible())return;
            m.pose(partial);
            pose.pushPose();pose.mulPose(Axis.YP.rotationDegrees(-m.yaw(partial)));
            if(!m.on("burrow"))shape.draw(m,pose.last(),out,light,partial);
            SpellDraw.body(m,pose.last(),out,trail,partial);
            pose.popPose();
            super.render(m,yaw,partial,pose,out,light);
        }
    }
}
