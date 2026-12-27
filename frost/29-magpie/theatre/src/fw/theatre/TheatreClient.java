package fw.theatre;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid="frosttheatre",value=Dist.CLIENT)
public final class TheatreClient {
 @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
  for(var t:java.util.List.of(Performer.JUMPER,Performer.WARDEN,Performer.BIRD,Performer.KNOT))
   e.registerEntityRenderer(t.get(),PuppetRenderer::new);
  e.registerEntityRenderer(Ragling.TYPE.get(),RaglingVisual::new);
  e.registerEntityRenderer(Threader.TYPE.get(),ThreaderVisual::new);
  e.registerEntityRenderer(StageMob.PROMPTER.get(),PrompterVisual::new);
  e.registerEntityRenderer(StageMob.CURTAIN.get(),CurtainVisual::new);
 }
 // Weak keys, with no entity in the value. No state survives entity
 // replacement/rejoin. The main and cord passes sample one shared palette.
 private static final java.util.WeakHashMap<Performer,ActorMotion> actors=new java.util.WeakHashMap<>();
 static final boolean PROFILE=Boolean.getBoolean("frosttheatre.motionMetrics");
 private static ActorMotion motion(Performer p,float partial,Vec3 raw){
  ActorMotion m=actors.computeIfAbsent(p,key->new ActorMotion(key.part()));
  double clock=(double)p.tickCount+partial;
  if(!m.fresh(clock))return m;
  int flags=p.flags();
  if((flags&StageCues.NOTICE)!=0)m.waitingPose=FrontRow.last(p);
  else m.waitingPose=null;
  if(p.part()==2&&(flags&(StageCues.NOTICE|StageCues.CUT_LOOK))!=0){
   var player=p.level().getEntity(p.getEntityData().get(Performer.PEER));
   if(player instanceof net.minecraft.world.entity.player.Player who)
    m.watch(clock,raw,p.facing(),who.getEyePosition(partial),(flags&StageCues.CUT_LOOK)!=0);
  }
  if(PROFILE)trace(p,m,flags);
  m.sample(clock,raw,p.facing(),p.clip(),p.age(),p.impact(),flags,
    p.getEntityData().get(Performer.A),p.getEntityData().get(Performer.B));
  return m;
 }
 private static void trace(Performer p,ActorMotion m,int flags){
  int part=p.part(),t=p.age();
  int what=(flags&StageCues.NOTICE)!=0&&t==7?1:
   (flags&StageCues.CUT_LOOK)!=0&&t==8?2:
   part==0&&(flags&StageCues.MISSED)!=0&&t==p.impact()+17?3:
   part==1&&p.clip().equals("attack")&&t==p.impact()+12?4:0;
  if(what!=0&&m.observed!=what)Theatre.LOG.info("STRINGS VIS {} part={} age={} flags={} peer={} previous={}",
    switch(what){case 1->"lift";case 2->(flags&StageCues.ANGRY)!=0?"snap":"surprise";case 3->"roll";default->"mask";},
    part,t,flags,p.getEntityData().get(Performer.PEER),m.waitingPose!=null);
  m.observed=what;
 }
 static void strand(Ink pen,Vec3[] line,Vec3 pos,boolean taut,double width,int color){
  Vec3 last=line[0].subtract(pos);
  for(int k=1;k<line.length;k++){
   Vec3 end=line[k].subtract(pos);
   int n=k==3&&!taut?8:1;
   Vec3 from=last;
   for(int s=1;s<=n;s++){
    double t=(double)s/n;
    Vec3 next=s==n?end:from.lerp(end,t).add(0,-.29*Math.sin(Math.PI*t),0);
    pen.stroke(last,next,width,color);
    last=next;
   }
  }
 }
 /** Opt-in observations, render thread only. No disk or network traffic. */
 public static long sample(Performer p,double[] fields){
  if(!PROFILE)return 0;
  ActorMotion m=actors.get(p);
  if(m==null||m.serial==0)return 0;
  System.arraycopy(m.metrics,0,fields,0,12);
  return m.serial;
 }
 // Compare an actual line endpoint (float, relative to the doll) with the
 // socket independently transformed by the same Y rotation as body drawing.
 private static double drift(ActorMotion m,int side,Vec3 lineStart,Vec3 local){
  int i=m.socketIndex(side);
  var v=Axis.YP.rotationDegrees(-m.yaw).transform(m.pose[i+3],m.pose[i+7],m.pose[i+11],new org.joml.Vector3f());
  return m.position.add(v.x,v.y,v.z).distanceTo(lineStart.add((float)local.x,(float)local.y,(float)local.z));
 }
 static final class PuppetRenderer extends EntityRenderer<Performer>{
  @Override protected boolean shouldShowName(Performer actor){return false;}
  private final BoneMesh mesh=new BoneMesh();
  private final Plumage plumage=new Plumage();
  private long measured,skipped,submitted;
  private void observe(int part){
   for(float[] bone:Rig.RIGS[part].quads)submitted+=bone.length/9;
   skipped+=mesh.culledVertices();
   if(++measured==1200){
    com.mojang.logging.LogUtils.getLogger().info("SILK FRUSTUM part={} frames={} tested={} skipped={}",part,measured,submitted,skipped);
    measured=skipped=submitted=0;
   }
  }
  static final ResourceLocation[] texture=java.util.Arrays.stream(Rig.RIGS).map(r->
    ResourceLocation.fromNamespaceAndPath("frosttheatre","textures/entity/"+r.slug+".png")).toArray(ResourceLocation[]::new);
  PuppetRenderer(EntityRendererProvider.Context c){super(c);shadowRadius=0;}
  public ResourceLocation getTextureLocation(Performer p){return texture[Math.min(2,p.part())];}
  @Override public boolean shouldRender(Performer e, Frustum f,double x,double y,double z){
   return e.part()!=3&&e.shouldRender(x,y,z)&&f.isVisible(e.getBoundingBoxForCulling().inflate(18,9,18));
  }
  @Override public void render(Performer p,float yaw,float partial,PoseStack ps,MultiBufferSource buffers,int light){
   int part=p.part();
   if(part==3||p.isInvisible())return;
   long start=PROFILE?System.nanoTime():0;
   Vec3 raw=p.anchor();
   if(raw.distanceToSqr(p.position())>256)return;
   ActorMotion m=motion(p,partial,raw);
   Vec3 pos=m.position;
   int flags=p.flags();
   if(PROFILE){
    double[] stats=m.metrics;
    stats[0]=pos.x;stats[1]=pos.y;stats[2]=pos.z;stats[3]=m.yaw;
    stats[4]=stats[5]=stats[6]=Double.NaN;
    stats[7]=m.age;
    boolean hit=(flags&4)!=0&&p.age()==p.impact();
    stats[8]=hit?pos.distanceTo(raw):Double.NaN;
    stats[9]=hit?Math.abs(ActorMotion.delta(m.yaw-p.facing())):Double.NaN;
    stats[10]=m.poseUpdates;
   }
   ps.pushPose();
   try{
    // Cancel only the vanilla entity track: it has a separate multi-tick
    // interpolation buffer. Animated root, bones and cords use one clock.
    ps.translate(pos.x-Mth.lerp((double)partial,p.xOld,p.getX()),pos.y-Mth.lerp((double)partial,p.yOld,p.getY()),
      pos.z-Mth.lerp((double)partial,p.zOld,p.getZ()));
    ps.pushPose();
    try{
     ps.mulPose(m.facingRotation);
     boolean fallen=part<2&&(flags&8)!=0&&p.age()>=14;
     VertexConsumer v=buffers.getBuffer(fallen?RenderType.entityTranslucent(texture[part]):RenderType.entityCutoutNoCull(texture[part]));
     boolean through=fallen&&entityRenderDispatcher.camera.getPosition().distanceToSqr(pos)<6.25;
     int shade=through?0x42676487:fallen?0xb39b85a8:-1;
     int overlay=OverlayTexture.pack(0,p.hurtTime>0);
     mesh.draw(ps.last(),v,m.rig,m.pose,shade,overlay,Math.max(light,LightTexture.pack(11,10)),
       net.minecraft.client.Minecraft.getInstance().levelRenderer.getFrustum(),pos,m.facingRotation);
     if(part==2)plumage.draw(ps.last(),buffers.getBuffer(Plumage.TYPE),m.wings,Math.max(light,LightTexture.pack(11,10)),overlay);
     if(PROFILE)observe(part);
    }finally{ps.popPose();}
    if(part!=2&&(flags&8)!=0)return;
    var pen=new Ink(ps,buffers.getBuffer(RenderType.debugQuads()));
    if(part<2){
     boolean taut=(flags&33)!=0;
     if(p.level().getEntity(p.getEntityData().get(Performer.PEER)) instanceof Performer bird&&bird.part()==2&&!bird.isInvisible()){
      var boss=motion(bird,partial,bird.anchor());
      Vec3 knot=(flags&1)!=0?Rig.knot(p):null;
      var line=Rig.cord(boss.socket(part),boss.position.z,m.socket(part),knot,
        Theatre.ORIGIN.y+4,Theatre.ORIGIN.z-4);
      strand(pen,line,pos,taut,taut?.022:.012,taut?0xffffde52:0xffe6bc89);
      if(PROFILE){
       m.metrics[4]=drift(boss,part,pos,line[0].subtract(pos));
       m.metrics[5]=drift(m,part,pos,line[line.length-1].subtract(pos));
      }
      if((flags&1)!=0){
       pen.gem(line[3].subtract(pos),.19);
       if(PROFILE)m.metrics[6]=line[3].distanceTo(knot);
      }
     }
    }else{
     if((p.flags()&16)!=0)pen.circle(Vec3.ZERO,.92,false,.98);
     else if(p.clip().equals("drop"))pen.circle(p.mark().subtract(pos),.92,false,m.age/(double)Math.max(1,p.impact()));
    }
    if((p.flags()&6)!=0 && p.impact()>0){
     Vec3 center=p.mark().subtract(pos);
     boolean contact=(p.flags()&4)!=0;
     pen.circle(center,p.radius(),contact,m.age/(double)p.impact());
     if(part==2){
      double half=p.radius()*.46;
      if(contact&&!p.clip().equals("dive")){
       double phi=-Math.toRadians(m.yaw);
       for(int i=-8;i<8;i++){
        Vec3 u=pen.rad(new Vec3(0,1.02,0),phi+i*.12,1.98);
        Vec3 end=pen.rad(new Vec3(0,1.02,0),phi+(i+1)*.12,1.98);
        pen.stroke(u,end,.035,0xffffefcc);
       }
      }
      for(int d=-1;d<=1;d+=2){
       pen.stroke(center.add(-half,.046,-d*half),center.add(half,.046,d*half),.034,
        contact?0xffffffff:0xffffdbc2);
      }
     }
    }
   }finally{
    ps.popPose();
    if(PROFILE){m.metrics[11]=System.nanoTime()-start;m.serial++;}
   }
  }
 }
 static final class Ink {
  static final int COUNT=56;
  static final double[] SIN=new double[COUNT+1],COS=new double[COUNT+1];
  static{
   for(int i=0;i<=COUNT;i++){SIN[i]=Math.sin(i*Math.TAU/COUNT);COS[i]=Math.cos(i*Math.TAU/COUNT);}
  }
  final VertexConsumer v;final org.joml.Matrix4f m;
  Ink(PoseStack ps,VertexConsumer v){this.v=v;m=ps.last().pose();}
  void point(double x,double y,double z,int rgb){
   float a=(float)x,b=(float)y,c=(float)z;
   v.addVertex(m.m00()*a+m.m10()*b+m.m20()*c+m.m30(),
               m.m01()*a+m.m11()*b+m.m21()*c+m.m31(),
               m.m02()*a+m.m12()*b+m.m22()*c+m.m32()).setColor(rgb);
  }
  void point(Vec3 p,int rgb){point(p.x,p.y,p.z,rgb);}
  void face(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color){point(a,color);point(b,color);point(c,color);point(d,color);}
  void ribbon(Vec3 a,Vec3 b,double x,double y,double z,int color){
   point(a.x-x,a.y-y,a.z-z,color);point(a.x+x,a.y+y,a.z+z,color);
   point(b.x+x,b.y+y,b.z+z,color);point(b.x-x,b.y-y,b.z-z,color);
   point(b.x-x,b.y-y,b.z-z,color);point(b.x+x,b.y+y,b.z+z,color);
   point(a.x+x,a.y+y,a.z+z,color);point(a.x-x,a.y-y,a.z-z,color);
  }
  void stroke(Vec3 a,Vec3 b,double w,int color){
   double x=b.x-a.x,y=b.y-a.y,z=b.z-a.z;
   double d=Math.sqrt(x*x+y*y+z*z);
   if(d<1e-4)return;
   x/=d;y/=d;z/=d;
   boolean upright=Math.abs(y)>.9;
   double f=w/Math.sqrt(z*z+(upright?y*y:x*x));
   double i=upright?0:-z*f,j=upright?z*f:0,k=upright?-y*f:x*f;
   ribbon(a,b,i,j,k,color);
   ribbon(a,b,y*k-z*j,z*i-x*k,x*j-y*i,color);
  }
  void gem(Vec3 o,double r){
   for(int i=0;i<4;i++){
    Vec3 a=rad(o,i*Math.PI/2,r*.76),b=rad(o,(i+1)*Math.PI/2,r*.76);
    Vec3 top=o.add(0,r,0),base=o.add(0,-r,0);
    int col=i%2==0?0xffffb331:0xffffeb78;
    face(top,a,base,b,col);face(top,b,base,a,col);
   }
  }
  Vec3 rad(Vec3 p,double theta,double r){return p.add(Math.sin(theta)*r,0,Math.cos(theta)*r);}
  void circle(Vec3 at,double r,boolean contact,double stage){
   double x=at.x,y=at.y+.026,z=at.z;
   int fill=r<1?0x60ffe859:contact?0x88ffb949:0x55ed3843;
   for(int i=0;i<COUNT;i++){
    double a=x+SIN[i]*(r-.09),b=z+COS[i]*(r-.09);
    double c=x+SIN[i+1]*(r-.09),d=z+COS[i+1]*(r-.09);
    point(x,y,z,fill);point(a,y,b,fill);point(c,y,d,fill);point(x,y,z,fill);
    int ink=r<1?0xfffee669:contact?0xfffffece:i<stage*COUNT?0xffffc34f:0xffff545a;
    point(a,y,b,ink);point(x+SIN[i]*r,y,z+COS[i]*r,ink);
    point(x+SIN[i+1]*r,y,z+COS[i+1]*r,ink);point(c,y,d,ink);
    if(i%4==0&&r>1)stroke(new Vec3(a,y,b),new Vec3(a,y+(contact?.44:.15+stage*.15),b),.02,ink);
   }
  }
 }
}
