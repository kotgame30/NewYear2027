package fw.aware;
import java.util.*;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.level.LevelEvent;
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public class Haze {
 record Seed(double angle,double layer,double variation){}
 record Cloud(long start,int duration,Seed[] particles){
  static Cloud create(Vec3 c,long start,int duration){
   var rng=new Random(Double.doubleToLongBits(c.x+3*c.z)^457971L);
   var seeds=new Seed[78];
   for(int i=0;i<seeds.length;i++)
    seeds[i]=new Seed(i*2.399963+rng.nextDouble()*.35,rng.nextDouble(),rng.nextDouble());
   return new Cloud(start,duration,seeds);
  }
 }
 static final Map<Vec3,Cloud> clouds=new HashMap<>();
 static void receive(Smoke.Puff p){
  var l=Minecraft.getInstance().level;if(l!=null)sync(p,l.getGameTime());
 }
 static void sync(Smoke.Puff p,long now){
  var old=clouds.get(p.center());
  // A repeated snapshot for a late observer must not restart an existing swirl.
  long start=now-p.age();
  if(old!=null&&p.age()>0&&p.duration()==old.duration&&Math.abs(start-old.start)<=3)return;
  clouds.put(p.center(),Cloud.create(p.center(),start,p.duration()));
 }
 @SubscribeEvent public static void clear(LevelEvent.Unload e){if(e.getLevel().isClientSide())clouds.clear();}
 static final net.minecraft.resources.ResourceLocation TEX=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("frosteye","textures/vapor.png");
 record Wisp(Vec3 pos,double depth,float size,float spin,int tint,int tile){}
 static void vertex(BufferBuilder b,Vec3 p,Vec3 x,Vec3 y,int u,int v,Wisp w){
  int du=2*u-1,dv=1-2*v;
  b.addVertex((float)(p.x+x.x*du+y.x*dv),(float)(p.y+x.y*du+y.y*dv),(float)(p.z+x.z*du+y.z*dv)).setUv(((w.tile&1)+.005f+.99f*u)*.5f,((w.tile>>1)+.005f+.99f*v)*.5f).setColor(w.tint);
 }
 @SubscribeEvent public static void render(RenderLevelStageEvent e){
  if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||clouds.isEmpty())return;
  var l=Minecraft.getInstance().level;if(l==null)return;
  var camera=e.getCamera();Vec3 eye=camera.getPosition(),forward=new Vec3(camera.getLookVector()),up=new Vec3(camera.getUpVector()),right=forward.cross(up);
  long now=l.getGameTime();float sub=e.getPartialTick().getGameTimeDeltaPartialTick(false);
  draw(pos->l.getBlockState(pos).isSolidRender(l,pos),e.getModelViewMatrix(),eye,forward,up,right,now,sub);
 }
 static void draw(java.util.function.Predicate<net.minecraft.core.BlockPos> solid,org.joml.Matrix4f view,Vec3 eye,Vec3 forward,Vec3 up,Vec3 right,long now,float sub){
  clouds.entrySet().removeIf(x->now-x.getValue().start>=x.getValue().duration);
  var list=new ArrayList<Wisp>();
  for(var entry:clouds.entrySet()){
   Vec3 c=entry.getKey();if(c.distanceToSqr(eye)>6400)continue;
   Cloud cloud=entry.getValue();float age=now-cloud.start+sub,end=cloud.duration-age;
   if(c.subtract(eye).dot(forward)<-4||age<0)continue;
   for(int i=0;i<cloud.particles.length;i++){
    var s=cloud.particles[i];
    double a=s.angle,layer=s.layer,seed=s.variation;
    float t=age-(float)seed*3,expand=1-(float)Math.pow(1-Mth.clamp(t/9,0,1),3);
    float fade=Indicator.ease(t/3)*Indicator.ease((end-(float)seed*4)/13);
    if(fade<=0)continue;
    double outer=i<48?1.83+.34*seed:i<68?1.1:.38;
    double wind=Math.sin(t*.055+a)*.13;
    double y=(layer*2.15-1.09)*expand+.16*Math.sin(a+t*.072)+.003*t+.44*(1-fade);
    double r=(outer+wind)*expand*(1-.18*Math.abs(y));
    double spin=a+Math.sin(layer*8+t*.048)*.14;
    Vec3 center=c.add(r*Math.cos(spin),y,r*Math.sin(spin));
    Vec3 p=center.subtract(eye);double depth=p.dot(forward);
    if(depth<.08)continue;
    if(solid.test(net.minecraft.core.BlockPos.containing(center)))continue;
    float size=(float)((1.22+.42*seed+.13*Math.cos(t*.081+a))*(.32+.68*expand));
    float opacity=fade*(float)(.65+.27*seed)*Indicator.ease((float)depth/.56f);
    int base=(int)(147+37*y+12*Math.sin(a)+12*Math.cos(a*.5+t*.048));
    int tint=Indicator.tint((base-10)<<16|base<<8|(base+16),opacity);
    list.add(new Wisp(p,depth,size,(float)(a+.29*Math.sin(t*.041+a)+.006*t),tint,i%4));
   }
  }
  if(list.isEmpty())return;
  list.sort(Comparator.comparingDouble(Wisp::depth).reversed());
  BufferBuilder b=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
  for(var w:list){
   double co=Math.cos(w.spin)*w.size,si=Math.sin(w.spin)*w.size;
   Vec3 x=right.scale(co).add(up.scale(si)),y=up.scale(co).subtract(right.scale(si));
   vertex(b,w.pos,x,y,0,1,w);vertex(b,w.pos,x,y,1,1,w);vertex(b,w.pos,x,y,1,0,w);vertex(b,w.pos,x,y,0,0,w);
  }
  var shader=RenderSystem.getShader();var stack=RenderSystem.getModelViewStack();
  int tex=RenderSystem.getShaderTexture(0);
  stack.pushMatrix().set(view);RenderSystem.applyModelViewMatrix();
  RenderSystem.enableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();
  RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
  try{
   RenderSystem.setShader(GameRenderer::getPositionTexColorShader);RenderSystem.setShaderTexture(0,TEX);
   BufferUploader.drawWithShader(b.buildOrThrow());
  }finally{
   stack.popMatrix();RenderSystem.applyModelViewMatrix();RenderSystem.setShaderTexture(0,tex);
   RenderSystem.setShader(()->shader);RenderSystem.enableCull();RenderSystem.disableBlend();RenderSystem.depthMask(true);
  }
 }
 static float density(ViewportEvent e){
  var l=Minecraft.getInstance().level;if(l==null)return 0;
  float f=0;
  for(var x:clouds.entrySet()){
   double d=x.getKey().distanceTo(e.getCamera().getPosition());
   double a=l.getGameTime()-x.getValue().start+e.getPartialTick();
   f=Math.max(f,Indicator.ease((float)((3-d)/.65))*Indicator.ease((float)a/4)*Indicator.ease((float)(x.getValue().duration-a)/8));
  }return f;
 }
 @SubscribeEvent public static void fog(ViewportEvent.RenderFog e){
  float f=density(e);if(f<=0)return;
  e.setNearPlaneDistance(-.25f*f);e.setFarPlaneDistance(Math.min(e.getFarPlaneDistance(),2.1f/Math.max(.001f,f*f)));e.setCanceled(true);
 }
 @SubscribeEvent public static void color(ViewportEvent.ComputeFogColor e){
  float f=density(e);if(f<=0)return;
  e.setRed(Mth.lerp(f,e.getRed(),.47f));e.setGreen(Mth.lerp(f,e.getGreen(),.53f));e.setBlue(Mth.lerp(f,e.getBlue(),.61f));
 }
}
