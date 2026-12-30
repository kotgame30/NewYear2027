package fw.aware;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.particles.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class StepView {
 static final Map<Integer,Stride> steps=new HashMap<>();
 static class Stride {
  final long start;final Vec3 dir,origin;final double distance;int length;
  final List<Vec3> path=new ArrayList<>();
  boolean rush,advance,attacking; int style; int tick;boolean moving;Vec3 before;
  Stride(Dash.Run r,LivingEntity p){
   dir=new Vec3(r.x(),0,r.z());origin=p.position();distance=r.distance();
   start=p.level().getGameTime();style=r.style();advance=style==19||style==25;length=Dash.ticks(style,distance);path.add(origin);
  }
  float age(){var mc=Minecraft.getInstance();return mc.level.getGameTime()-start+mc.getTimer().getGameTimeDeltaPartialTick(false);}
  float weight(){float t=age();return Indicator.ease(t/2.6f)*(1-Indicator.ease((t-length+2)/5));}
 }
 @SubscribeEvent public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e){
  e.enqueueWork(()->net.bettercombat.api.client.BetterCombatClientEvents.ATTACK_START.register((p,h)->{
   var s=steps.get(p.getId());if(s!=null)s.attacking=true;
  }));
 }
 static void receive(Dash.Run r){
  var l=Minecraft.getInstance().level;if(l==null||!(l.getEntity(r.id()) instanceof LivingEntity p))return;
  steps.put(r.id(),new Stride(r,p));
 }
 public static Vec3 move(LocalPlayer p,Vec3 delta){
  if(CrushView.flight!=null)return CrushView.move(p,delta);
  var s=steps.get(p.getId());if(s==null||s.tick>=s.length||s.moving)return delta;
  if(!p.isAlive()||p.isPassenger()||p.isInWater()||p.isInLava()||delta.y>.15||delta.y<-.65||delta.horizontalDistance()>1.1){steps.remove(p.getId());return delta;}
  double curve=Dash.curve(s.style,++s.tick,s.length);
  double want=s.distance*curve-p.position().subtract(s.origin).dot(s.dir);
  if(want>.85||want<-.1){steps.remove(p.getId());return delta;}
  double safe=Dash.stride(p,s.style,s.dir,Math.max(0,want));
  if(safe+.001<want){s.length=s.tick;}
  s.moving=true;s.before=p.position();
  return s.dir.scale(safe).add(0,Math.min(delta.y,-.01),0);
 }
 public static void after(LocalPlayer p){
  if(CrushView.flight!=null)CrushView.after(p);
  var s=steps.get(p.getId());if(s==null||!s.moving)return;s.moving=false;
  p.setDeltaMovement(p.getDeltaMovement().multiply(0,1,0));
  if(p.horizontalCollision||p.position().distanceToSqr(s.before)<.000001)s.tick=s.length;
  if(s.tick==s.length&&s.style==19)p.playSound(SoundEvents.PLAYER_ATTACK_SWEEP,.28f,.72f);
  if(s.tick==s.length)p.playSound(p.getBlockStateOn().getSoundType().getStepSound(),.48f,.78f);
 }
 @SubscribeEvent public static void clear(LevelEvent.Unload e){if(e.getLevel().isClientSide())steps.clear();}
 @SubscribeEvent public static void tick(ClientTickEvent.Post e){
  var mc=Minecraft.getInstance();var l=mc.level;if(l==null||mc.player==null||mc.isPaused())return;
  var o=mc.options;
  while(Keys.rush.consumeClick())if(mc.screen==null)PacketDistributor.sendToServer(new Rush.Request());
  while(Keys.dash.consumeClick())if(mc.screen==null)
   PacketDistributor.sendToServer(new Dash.Request((o.keyUp.isDown()?1:0)-(o.keyDown.isDown()?1:0),(o.keyLeft.isDown()?1:0)-(o.keyRight.isDown()?1:0)));
  steps.entrySet().removeIf(x->l.getGameTime()-x.getValue().start>x.getValue().length+6||l.getEntity(x.getKey())==null);
  for(var entry:steps.entrySet()){
   var p=l.getEntity(entry.getKey());var s=entry.getValue();
   if(s.age()>s.length+1)continue;
   if(p.position().distanceToSqr(s.path.getLast())>.0001)s.path.add(p.position());
   if(s.rush&&s.age()<s.length){
    double phase=s.age()*.65;
    for(int side:new int[]{-1,1}){
     Vec3 base=p.position().subtract(s.dir.scale(.35)).add(s.dir.z*side*.36,.82+.42*Math.cos(phase+side),-s.dir.x*side*.36);
     var mote=mc.particleEngine.createParticle(ParticleTypes.END_ROD,base.x,base.y,base.z,0,0,0);
     if(mote!=null){mote.setColor(.7f,.36f,1);mote.setParticleSpeed(-s.dir.x*.09,.03,-s.dir.z*.09);mote.scale(.53f);mote.setLifetime(6);}
    }
   }
   var state=p.getBlockStateOn();
   if(!state.isAir()&&p.onGround())for(int i=0;i<3;i++){
    double d=(l.random.nextDouble()-.5)*.51;
    var q=mc.particleEngine.createParticle(new BlockParticleOption(ParticleTypes.BLOCK,state),p.getX()+s.dir.z*d,p.getY()+.075,p.getZ()-s.dir.x*d,0,.03,0);
    if(q!=null){q.setParticleSpeed(-s.dir.x*.09,.035+l.random.nextDouble()*.07,-s.dir.z*.09);q.scale(.55f);q.setLifetime(7+i);}
   }
  }
 }
 public static void pose(PlayerModel<?> m,LivingEntity p){
  var s=steps.get(p.getId());if(s==null)return;
  float w=s.weight(),t=Math.min(1,s.age()/s.length);
  float side=(float)s.dir.dot(Vec3.directionFromRotation(0,p.yBodyRot-90));
  float f=(float)s.dir.dot(Vec3.directionFromRotation(0,p.yBodyRot));
  float push=(float)Math.sin(t*Math.PI),stride=(float)Math.sin(t*Math.PI*2);
  if(s.style==35){
   // TaCZ retains both hands on the weapon. Move the hips and feet below it.
   float plant=Indicator.ease((t-.58f)/.35f),sway=side*w*(.20f*push-.08f*plant);
   m.body.zRot+=sway;m.head.zRot-=sway*.7f;
   m.leftLeg.zRot+=side*w*(.42f*push-.29f*plant);
   m.rightLeg.zRot+=side*w*(-.25f*push+.46f*plant);
   m.leftLeg.xRot+=w*(f*.58f*stride-side*.17f*push);
   m.rightLeg.xRot-=w*(f*.58f*stride-side*.17f*push);
   m.jacket.copyFrom(m.body);m.hat.copyFrom(m.head);
   m.leftPants.copyFrom(m.leftLeg);m.rightPants.copyFrom(m.rightLeg);return;
  }
  if(s.style==25){
   float load=Indicator.ease(t/.34f),plant=Indicator.ease((t-.53f)/.38f);
   float trail=w*(load-plant),lean=side*(.29f*trail-.13f*plant*w);
   m.body.zRot+=lean;m.head.zRot-=lean*.6f;
   m.leftLeg.zRot+=side*w*(.56f*load-.73f*plant)-.16f*push;
   m.rightLeg.zRot+=side*w*(-.21f+.36f*plant)+.16f*push;
   m.leftLeg.xRot-=side*w*.25f;m.rightLeg.xRot+=side*w*.25f;
   if(!s.attacking&&!p.isUsingItem()){
    m.body.yRot+=side*trail*.24f;m.body.xRot+=.21f*w;
    m.rightArm.zRot+=.35f*trail;m.leftArm.zRot-=.33f*trail;
    m.leftArm.xRot-=w*(.27f+.33f*push);m.rightArm.xRot-=w*(.56f+.21f*plant);
   }
   m.jacket.copyFrom(m.body);m.leftSleeve.copyFrom(m.leftArm);m.rightSleeve.copyFrom(m.rightArm);
   m.leftPants.copyFrom(m.leftLeg);m.rightPants.copyFrom(m.rightLeg);m.hat.copyFrom(m.head);return;
  }
  if(s.advance){
   float beat=(float)Math.sin(t*3*Math.PI),plant=Indicator.ease((t-.68f)/.32f);
   float hand=p.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1;
   m.leftLeg.xRot+=(.85f*beat+.34f*plant)*w;m.rightLeg.xRot-=(.85f*beat+.34f*plant)*w;
   if(!s.attacking&&!p.isUsingItem()){
    m.body.xRot+=w*(.19f+.32f*push-.26f*plant);m.body.yRot+=hand*w*(.26f*push-.16f*plant);
    m.head.xRot-=.09f*w;
    var weapon=hand>0?m.rightArm:m.leftArm;var lead=hand>0?m.leftArm:m.rightArm;
    weapon.xRot+=(.48f*push-.73f*plant-weapon.xRot)*w;
    weapon.zRot+=hand*w*.25f;lead.xRot+=(-1.04f+.28f*beat-lead.xRot)*w;
   }
   m.jacket.copyFrom(m.body);m.leftSleeve.copyFrom(m.leftArm);m.rightSleeve.copyFrom(m.rightArm);
   m.leftPants.copyFrom(m.leftLeg);m.rightPants.copyFrom(m.rightLeg);m.hat.copyFrom(m.head);return;
  }
  m.body.xRot+=w*(.19f+.24f*f);m.body.zRot+=side*w*.22f;
  m.head.xRot-=w*.085f;m.head.zRot+=side*w*.06f;
  m.rightLeg.xRot=(1-w)*m.rightLeg.xRot+w*(-.68f*stride*f-.19f*push);
  m.leftLeg.xRot=(1-w)*m.leftLeg.xRot+w*(.68f*stride*f+.27f*push);
  m.leftLeg.zRot+=w*(side*.33f-.29f*push);m.rightLeg.zRot+=w*(side*.33f+.29f*push);
  m.rightArm.xRot=(1-w)*m.rightArm.xRot+w*(.62f*f-.36f*stride-.31f);
  m.leftArm.xRot=(1-w)*m.leftArm.xRot+w*(-.76f*f+.36f*stride-.64f);
  m.rightArm.zRot+=w*.29f;m.leftArm.zRot-=w*.29f;
  if(s.rush){
   float age=s.age(),load=Indicator.ease(age/4),cut=Indicator.ease((age-s.length+2)/3.3f),hold=1-Indicator.ease((age-s.length-1)/5);
   int sideArm=p.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1;
   var arm=sideArm==1?m.rightArm:m.leftArm;
   float twist=(load*.46f-cut*.88f)*hold*sideArm;
   m.body.yRot+=twist;m.head.yRot-=twist*.42f;
   arm.xRot+=( -2.02f+.92f*cut-arm.xRot)*load*hold;
   arm.yRot+=sideArm*(-.94f*load+1.86f*cut)*hold;
   arm.zRot+=sideArm*(.55f*load-.74f*cut)*hold;
  }
  m.jacket.copyFrom(m.body);m.leftSleeve.copyFrom(m.leftArm);m.rightSleeve.copyFrom(m.rightArm);
  m.leftPants.copyFrom(m.leftLeg);m.rightPants.copyFrom(m.rightLeg);m.hat.copyFrom(m.head);
 }
 @SubscribeEvent public static void hand(RenderHandEvent e){
  var p=Minecraft.getInstance().player;if(p==null)return;var s=steps.get(p.getId());if(s==null)return;
  if(s.style==35)return; // TaCZ applies its own scoped transform in GunGrip.
  if(s.style==25){
   if(s.attacking||p.isUsingItem())return;
   float t=Math.min(1,s.age()/s.length),w=s.weight();
   float side=(float)s.dir.dot(Vec3.directionFromRotation(0,p.getYRot()-90));
   float roll=side*(float)Math.sin(t*Math.PI*1.3f);
   var a=e.getPoseStack();a.translate(-w*roll*.145,-w*.086,.065*w);
   a.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(roll*11*w));return;
  }
  if(s.advance){
   if(s.attacking||p.isUsingItem())return;
   float t=Math.min(1,s.age()/s.length),w=s.weight(),brake=Indicator.ease((t-.68f)/.32f);
   int sign=(p.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT)==(e.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND)?1:-1;
   var a=e.getPoseStack();a.translate(sign*.09*w,-w*(.21-.25*brake),w*(.14-.21*brake));
   a.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(sign*w*(19-24*brake)));return;
  }
  if(s.rush&&e.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND){
   float age=s.age(),load=Indicator.ease(age/4),cut=Indicator.ease((age-s.length+2)/3.3f),hold=1-Indicator.ease((age-s.length-1)/5);
   int sign=p.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1;
   var mat=e.getPoseStack();
   mat.translate(sign*(.12*load-.64*cut)*hold,(.085*load-.18*cut)*hold,-.22*cut*hold);
   mat.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(sign*(-23*load+85*cut)*hold));
   mat.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-24*cut*hold));return;
  }
  float w=s.weight();e.getPoseStack().translate(-.08*w,-.16*w,.09*w);
  e.getPoseStack().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-14*w));
 }
 @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles e){
  var p=Minecraft.getInstance().player;if(p==null||!Minecraft.getInstance().options.getCameraType().isFirstPerson())return;
  var s=steps.get(p.getId());if(s!=null)e.setRoll(e.getRoll()+(float)s.dir.dot(Vec3.directionFromRotation(0,p.getYRot()-90))*s.weight()*2.2f);
 }
 static void vertex(BufferBuilder b,Vec3 p,double y,int col){b.addVertex((float)p.x,(float)(p.y+y),(float)p.z).setColor(col);}
 @SubscribeEvent public static void render(RenderLevelStageEvent e){
  if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||steps.isEmpty())return;
  boolean legacy=false;for(var step:steps.values())if(step.style==0){legacy=true;break;}
  if(!legacy)return;
  var b=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
  var eye=e.getCamera().getPosition();
  for(var s:steps.values()){
   if(s.style!=0)continue;
   int n=s.path.size();if(n<2)continue;
   float fade=1-Indicator.ease((s.age()-s.length+1)/6);
   for(int j=0;j<6;j++){
    int sign=j%2==0?1:-1;double h=.26+j*.18;
    var side=new Vec3(s.dir.z,0,-s.dir.x).scale(sign*(.21+.043*j));
    for(int i=1;i<n;i++){
     double u=(i-1.)/(n-1),v=i/(n-1.);
     var a=s.path.get(i-1).subtract(eye).add(side.scale(1.35-u*.5)).add(0,h+.11*Math.sin(4*u+j),0);
     var z=s.path.get(i).subtract(eye).add(side.scale(1.35-v*.5)).add(0,h+.11*Math.sin(4*v+j),0);
     for(int k=0;k<2;k++){
      if(s.rush&&k==0){
       a=a.add(0,(1-u)*(.45-h*.5),0);
       z=z.add(0,(1-v)*(.45-h*.5),0);
      }
      double width=s.advance?(k==0?.045:.009):s.rush?(k==0?.083:.018):(k==0?.058:.014);
      double l=width*Math.sin(u*Math.PI),r=width*Math.sin(v*Math.PI);
      int c=Indicator.tint(s.advance?(k==0?0x68bbdf:j%3==0?0xffcc79:0xe3fbff):s.rush?(k==0?0x8424cc:0xe9baff):(k==0?0x7461f6:0xbce8ff),fade*(k==0?.25f:.84f)*(float)v);
      vertex(b,a,-l,c);vertex(b,a,l,c);vertex(b,z,r,c);vertex(b,z,-r,c);
     }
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
 @EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
 static class Keys {
  static final KeyMapping rush=new KeyMapping("key.frosteye.rush",92,"key.categories.gameplay");
  static final KeyMapping dash=new KeyMapping("key.frosteye.step",93,"key.categories.gameplay");
  @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(dash);e.register(rush);}
 }
}
