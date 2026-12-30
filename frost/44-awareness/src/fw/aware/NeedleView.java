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
public class NeedleView {
 record Pulse(Vec3 at,Vec3 dir,long start,int delay,boolean impact,boolean self){}
 static final List<Pulse> list=new ArrayList<>();
 static void receive(Shadow.Fx fx){
  var mc=Minecraft.getInstance();var l=mc.level;if(l==null)return;
  var x=l.getEntity(fx.id());if(x==null)return;
  boolean hit=fx.kind()==5;
  Vec3 center=hit?x.position().add(0,x.getBbHeight()*.65,0):x.getEyePosition();
  if(!hit&&x instanceof net.bettercombat.client.animation.PlayerAttackAnimatable anim){
   anim.playAttackAnimation("bettercombat:one_handed_stab",net.bettercombat.logic.AnimatedHand.MAIN_HAND,Math.max(6,fx.ticks()*2),.5f);
  }
  if(hit){
   center=center.add(mc.gameRenderer.getMainCamera().getPosition().subtract(center).normalize().scale(x.getBbWidth()*.55));
   for(int i=0;i<8;i++){
    var q=mc.particleEngine.createParticle(ParticleTypes.END_ROD,center.x,center.y,center.z,0,0,0);
    if(q!=null){double a=i*2.4;q.setParticleSpeed(.09*Math.cos(a),.02+.1*Math.sin(a),.065*Math.cos(3*a));q.scale(.29f);q.setColor(1,.46f,.15f);q.setLifetime(5+i%6);}
   }
  }
  list.add(new Pulse(center,x.getLookAngle(),l.getGameTime(),hit?0:fx.ticks(),hit,x==mc.player));
 }
 @SubscribeEvent public static void clear(LevelEvent.Unload e){if(e.getLevel().isClientSide())list.clear();}
 @SubscribeEvent public static void hand(RenderHandEvent e){
  if(e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND)return;
  for(var v:list)if(v.self&&!v.impact){
   float t=Minecraft.getInstance().level.getGameTime()-v.start+e.getPartialTick()-v.delay;
   float draw=Indicator.ease((t+v.delay)/Math.max(1,v.delay-1))*(1-Indicator.ease((t+2)/2));
   float jab=Indicator.ease((t+2)/2)*(1-Indicator.ease(t/6));
   e.getPoseStack().translate(-.09*jab,.025*jab-.04*draw,.08*draw-.23*jab);
   e.getPoseStack().mulPose(com.mojang.math.Axis.XP.rotationDegrees(9*draw-7*jab));
  }
 }
 static void point(BufferBuilder b,Vec3 p,int col){b.addVertex((float)p.x,(float)p.y,(float)p.z).setColor(col);}
 static void streak(BufferBuilder b,Vec3 a,Vec3 z,Vec3 cross,double size,int col){
  var mid=a.lerp(z,.63);var w=cross.scale(size);
  point(b,a,col);point(b,mid.add(w),col);point(b,z,col);point(b,mid.subtract(w),col);
 }
 @SubscribeEvent public static void render(RenderLevelStageEvent e){
  if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||list.isEmpty())return;
  var mc=Minecraft.getInstance();long now=mc.level.getGameTime();var cam=e.getCamera();
  list.removeIf(v->now-v.start>12+v.delay);
  var b=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
  for(var v:list){
   float t=now-v.start+e.getPartialTick().getGameTimeDeltaPartialTick(false)-v.delay;
   Vec3 origin=v.at.subtract(cam.getPosition());
   if(v.impact){
    float f=Indicator.ease(t/8),power=1-f;
    var right=new Vec3(cam.getLeftVector());var up=new Vec3(cam.getUpVector());
    for(int i=0;i<8;i++){
     double a=i*Math.PI/4+.37+f*.16;
     var u=right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
     var n=right.scale(-Math.sin(a)).add(up.scale(Math.cos(a)));
     double len=(i%4==0?.34:i%2==0?.23:.12)*(.55+.84*Indicator.ease(t/3));
     var tail=origin.add(u.scale(len*f));var tip=origin.add(u.scale(len));
     streak(b,tail,tip,n,.031*power,Indicator.tint(0xff5729,.8f*power));
     streak(b,tail,tip,n,.012*power,Indicator.tint(0xffedac,power));
    }
   }else{
    float f=Indicator.ease((t+3)/3),back=Indicator.ease((t+1)/3);
    if(f<=back)continue;
    var r=v.dir.cross(new Vec3(0,1,0)).normalize();var up=r.cross(v.dir);
    var a=origin.add(r.scale(.35)).subtract(up.scale(.32)).add(v.dir.scale(.92));
    var z=origin.add(v.dir.scale(2.22)).subtract(up.scale(.085));
    var from=a.lerp(z,Math.max(back,f-.57));var to=a.lerp(z,f);
    for(int i=-1;i<=1;i++){
     var side=up.scale(i*.045);
     streak(b,from.add(side),to,up,.026*(1-back),Indicator.tint(0xce3f40,(i==0?.76f:.21f)*(1-back)));
     streak(b,from.add(side),to,up,.014*(1-back),Indicator.tint(0xffda87,(i==0?1:.39f)*(1-back)));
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
