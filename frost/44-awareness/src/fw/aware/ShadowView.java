package fw.aware;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.level.LevelEvent;
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public class ShadowView {
 record Arc(long start,int delay,Vec3 center,Vec3 right,Vec3 front,boolean hit,boolean self){}
 static final List<Arc> arcs=new ArrayList<>();
 static boolean ready;
 static void receive(Shadow.Fx fx){
  if(fx.kind()==17){CrossView.receive(fx);return;}
  if(fx.kind()==16){WhirlView.receive(fx);return;}
  if(fx.kind()==15){var s=StepView.steps.get(fx.id());if(s!=null)s.advance=true;return;}
  if(fx.kind()==14){GuardView.receive(fx);return;}
  if(fx.kind()==13){RhythmView.receive(fx);return;}
  if(fx.kind()==11||fx.kind()==12){DuetView.receive(fx);return;}
  if(fx.kind()==10){CounterView.receive(fx);return;}
  if(fx.kind()==9){var u=Minecraft.getInstance().player;if(u!=null)u.getPersistentData().putLong("fwHunterVisual",u.level().getGameTime()+20L*fx.ticks());return;}
  if(fx.kind()==8){MarkView.receive(fx);return;}
  if(fx.kind()==7){var s=StepView.steps.get(fx.id());if(s!=null)s.rush=true;return;}
  if(fx.kind()==6){ThrowView.receive(fx.id());return;}
  if(fx.kind()>=4){NeedleView.receive(fx);return;}
  var mc=Minecraft.getInstance();var l=mc.level;if(l==null)return;
  if(fx.kind()<2){ready=fx.kind()==1;return;}
  var p=l.getEntity(fx.id());if(p==null)return;
  boolean hit=fx.kind()==3;
  Vec3 front=hit?p.position().subtract(mc.gameRenderer.getMainCamera().getPosition()).multiply(1,0,1).normalize():p.getLookAngle();
  Vec3 right=front.cross(new Vec3(0,1,0)).normalize();
  Vec3 center=hit?p.position().add(0,p.getBbHeight()*.58,0).subtract(front.scale(p.getBbWidth()*.48)):p.getEyePosition().add(0,-.28,0);
  arcs.add(new Arc(l.getGameTime(),hit?0:fx.ticks(),center,right,front,hit,p==mc.player));
  if(hit)for(int i=0;i<19;i++){
   double a=i*2.39996,r=.06+l.random.nextDouble()*.17;
   Vec3 v=right.scale(Math.cos(a)*r).add(0,Math.sin(a)*r,0).subtract(front.scale(.035));
   var q=mc.particleEngine.createParticle(i%3==0?ParticleTypes.END_ROD:ParticleTypes.SMOKE,center.x,center.y,center.z,0,0,0);
   if(q!=null){q.setColor(.68f,.39f,.99f);q.setParticleSpeed(v.x,v.y,v.z);q.scale(.68f);q.setLifetime(7+i%8);}
  }
 }
 @SubscribeEvent public static void clear(LevelEvent.Unload e){if(e.getLevel().isClientSide()){arcs.clear();ready=false;}}
 @SubscribeEvent public static void hud(RenderGuiEvent.Post e){
  var mc=Minecraft.getInstance();if(!ready||mc.options.hideGui||mc.player==null||!Shadow.blade(mc.player))return;
  var g=e.getGuiGraphics();int x=g.guiWidth()/2,y=g.guiHeight()/2;
  for(int s:new int[]{-1,1})for(int i=0;i<6;i++){
   int u=x+s*(11+i),v=y+4-i;
   g.fill(u-1,v-1,u+2,v+2,0xaa360958);g.fill(u,v,u+1,v+2,i<3?0xffeedaff:0xffb875ff);
  }
 }
 @SubscribeEvent public static void hand(RenderHandEvent e){
  var mc=Minecraft.getInstance();if(mc.level==null||e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND)return;
  for(var a:arcs)if(a.self&&!a.hit){
   float t=mc.level.getGameTime()-a.start+e.getPartialTick()-a.delay;
   float f=Indicator.ease((t+a.delay)/Math.max(1,a.delay))*(1-Indicator.ease(t/5));
   e.getPoseStack().translate(-.055*f,.03*f,-.16*f);
   e.getPoseStack().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-12*f));
  }
 }
 static Vec3 path(Arc a,double u,double side){
  double k=u*2-1;
  if(a.hit)return a.center.add(a.right.scale(-k*.46)).add(0,k*.59+side,0);
  return a.center.add(a.right.scale(-Math.sin(k*1.23)*1.23)).add(a.front.scale((1.81+side)*Math.cos(k*.94))).add(0,-k*.49+.31*k*k+side*.52,0);
 }
 static void point(BufferBuilder b,Arc a,Vec3 eye,double u,double off,int color){
  Vec3 p=path(a,u,off).subtract(eye);b.addVertex((float)p.x,(float)p.y,(float)p.z).setColor(color);
 }
 @SubscribeEvent public static void render(RenderLevelStageEvent e){
  if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||arcs.isEmpty())return;
  long now=Minecraft.getInstance().level.getGameTime();arcs.removeIf(a->now-a.start>a.delay+12);
  Vec3 eye=e.getCamera().getPosition();var b=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
  for(var a:arcs){
   float t=now-a.start+e.getPartialTick().getGameTimeDeltaPartialTick(false)-a.delay;
   double tip=Indicator.ease((t+(a.hit?1:3))/4),tail=Indicator.ease((t-1)/7);
   if(tip<=tail)continue;
   for(int layer=0;layer<5;layer++){
    int col=new int[]{0x231333,0x7226bf,0xb277ff,0xffeaff,0x9775ff}[layer];
    double width=new double[]{.18,.107,.053,.017,.009}[layer];
    float opacity=new float[]{.38f,.55f,.81f,.96f,.71f}[layer]*(1-Indicator.ease(t/8));
    for(int i=0;i<28;i++){
     double u=tail+(tip-tail)*i/28,v=tail+(tip-tail)*(i+1)/28;
     if(!a.hit)width*=.82;
     double w=width*Math.sin(Math.PI*i/28),h=width*Math.sin(Math.PI*(i+1)/28);
     double off=layer==4?-.118:0;
     int c=Indicator.tint(col,opacity*(float)(.28+.72*Math.sin(Math.PI*(i+.5)/28)));
     point(b,a,eye,u,off-w,c);point(b,a,eye,v,off-h,c);point(b,a,eye,v,off+h,c);point(b,a,eye,u,off+w,c);
    }
   }
  }
  var mesh=b.build();if(mesh==null)return;
  var shader=RenderSystem.getShader();var stack=RenderSystem.getModelViewStack();
  stack.pushMatrix().set(e.getModelViewMatrix());RenderSystem.applyModelViewMatrix();
  RenderSystem.enableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
  try{RenderSystem.setShader(GameRenderer::getPositionColorShader);BufferUploader.drawWithShader(mesh);}
  finally{stack.popMatrix();RenderSystem.applyModelViewMatrix();RenderSystem.setShader(()->shader);RenderSystem.enableCull();RenderSystem.disableBlend();RenderSystem.depthMask(true);}
 }
}
