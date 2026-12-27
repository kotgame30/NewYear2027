package fw.theatre;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(modid="frosttheatre",value=Dist.CLIENT)
final class AttackFxClient {
 @SubscribeEvent public static void register(RegisterParticleProvidersEvent event){
  for(var kind:AttackFx.Kind.values()){
   event.registerSpriteSet(AttackFx.type(kind),sprites->(type,level,x,y,z,dx,length,dz)->{
    var fx=new Shape(level,x,y,z,dx,length,dz,kind,sprites.get(0,1));

    return fx;
   });
  }
 }

 private static final class Shape extends TextureSheetParticle {
  private static final int LIGHT=0xF000F0;
  private static final int ICE=0xB4F7FF, BLUE=0x39BDF6, DEEP=0x4768E7, AQUA=0x39EEE1;
  private static final int GOLD=0xFFC368, PINK=0xE0639B, PLUM=0xA63B77, BONE=0xFFF0CF, RED=0xC84A49;
  private static final int COUNT=28;
  private final AttackFx.Kind kind;
  private final ClientLevel world;
  private final Vec3 start,front,right;
  private final double extent;
  private final boolean[][] pierced=new boolean[3][COUNT];
  private int checked=-1;
  Shape(ClientLevel l,double x,double y,double z,double dx,double reach,double dz,AttackFx.Kind k,net.minecraft.client.renderer.texture.TextureAtlasSprite sprite){
   super(l,x,y,z);
   setSprite(sprite); world=l;kind=k;start=new Vec3(x,y,z);
   var bearing=new Vec3(dx,0,dz);
   front=bearing.lengthSqr()>.001?bearing.normalize():new Vec3(0,0,1);
   right=new Vec3(front.z,0,-front.x);
   extent=Math.max(0,Math.min(5,reach));lifetime=k.ticks;
   hasPhysics=false;
   setBoundingBox(new AABB(start,start.add(front.scale(extent))).inflate(2,2,2));
  }
  @Override public ParticleRenderType getRenderType(){return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
  @Override public void tick(){if(++age>=lifetime)remove();}
  @Override public void render(VertexConsumer v,Camera camera,float partial){
   float t=age+partial, u=t/lifetime, fade=1-u;
   if(fade<=0)return;
   Vec3 cam=camera.getPosition();
   switch(kind){
    case LUNGE_AIM, FAN_AIM, ECHO_AIM -> mark(v,cam,u);
    case HORN_WAVE -> wave(v,cam,t);
    case THREAD_CUE, THREAD_FLASH -> thread(v,cam,t,fade,kind==AttackFx.Kind.THREAD_CUE);
    case CLAW -> claw(v,cam,u,fade);
    case POUNCE -> pounce(v,cam,u,fade);
    case CURTAIN -> drape(v,cam,u,fade);
   }
  }
  // A low broken silk outline leaves the centre of a small enemy and the player's reticle clear.
  private void mark(VertexConsumer out,Vec3 cam,float u){
   boolean fan=kind==AttackFx.Kind.FAN_AIM, echo=kind==AttackFx.Kind.ECHO_AIM;
   float alpha=.46f+.34f*u;
   int color=fan?PINK:echo?AQUA:GOLD;
   int segments=fan?12:6;
   for(int side=-1;side<=1;side+=2){
    for(int i=0;i<segments;i++){
     double f=i/(double)segments,end=(i+.8)/segments;
     var a=seam(f,side,fan,echo);var b=seam(end,side,fan,echo);
     ribbon(out,cam,a,b,.018+u*.009,color,alpha);
    }
    star(out,cam,seam(Math.min(1,u*1.35),side,fan,echo),.061,BONE,alpha);
    if(fan){
     // Mark the two straight sides of the actual sector as short stitches.
     Vec3 ray=seam(1,side,true,false).subtract(start);
     for(int i=1;i<=3;i++){
      double a=i*.225;
      ribbon(out,cam,start.add(ray.scale(a)),start.add(ray.scale(a+.137)),.016,color,alpha*.8f);
     }
    }
   }
  }
  private Vec3 seam(double f,int side,boolean fan,boolean echo){
   if(fan){
    double arc=f*Math.acos(.46);
    return start.add(front.scale(Math.cos(arc)*extent)).add(right.scale(side*Math.sin(arc)*extent));
   }
   double distance=extent*(f*.89+.11);
   double width=echo?StageMobRules.width(distance):.152+.13*f;
   return start.add(front.scale(distance)).add(right.scale(side*width));
  }
  private Vec3 ring(double distance,double theta){
   double radius=StageMobRules.width(distance);
   return start.add(front.scale(distance)).add(right.scale(Math.cos(theta)*radius))
    .add(0,Math.max(-.89,Math.sin(theta)*radius*.72),0);
  }
  private double waveFront(double ticks){return Math.min(extent,(ticks+1)*StageMobRules.STEP);}
  private void wave(VertexConsumer out,Vec3 cam,float t){
   if(checked!=age){
    checked=age;
    for(int r=0;r<3;r++) {
     int phase=age-r*2;
     if(phase<0||phase*StageMobRules.STEP>extent+.2)continue;
     double d=waveFront(phase+.35);
     for(int i=0;i<COUNT;i++) {
      Vec3 v=ring(d,angle(i+.5,COUNT));
      pierced[r][i]=world.clip(new ClipContext(start,v,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,CollisionContext.empty())).getType()==HitResult.Type.MISS;
     }
    }
   }
   for(int r=2;r>=0;r--){
    float k=t-r*2;
    if(k<0||k*StageMobRules.STEP>extent+.3)continue;
    double d=waveFront(k);
    float alpha=(float)Math.max(0,(1-k/11.2))*(r==0?.97f:r==1?.66f:.39f);
    double weight=r==0?.108:.079;
    Vec3 center=start.add(front.scale(d));
    for(int i=0;i<COUNT;i++){
     if(!pierced[r][i])continue;
     double a=angle(i,COUNT),b=angle(i+1,COUNT);
     var x=ring(d,a);var y=ring(d,b);
     var n=x.subtract(center).normalize();var m=y.subtract(center).normalize();
     quad(out,cam,x.add(n.scale(weight)),y.add(m.scale(weight)),y.subtract(m.scale(weight)),x.subtract(n.scale(weight)),r==0?BLUE:DEEP,alpha*.50f);
     quad(out,cam,x.add(n.scale(weight*.36)),y.add(m.scale(weight*.36)),y.subtract(m.scale(weight*.36)),x.subtract(n.scale(weight*.36)),r==0?ICE:AQUA,alpha);
    }
   }
  }
  private void thread(VertexConsumer out,Vec3 cam,float age,float fade,boolean warning){
   if(extent<.12)return;
   Vec3 end=start.add(front.scale(extent));
   if(warning){
    for(double d=.13;d<extent;d+=.42){
     ribbon(out,cam,start.add(front.scale(d)),start.add(front.scale(Math.min(extent,d+.17))),.027,AQUA,.52f+.22f*fade);
    }
    for(int s=-1;s<=1;s+=2){
     Vec3 edge=right.scale(ThreaderRules.HALF_WIDTH*s);
     for(double d=.13;d<extent;d+=1.08){
      Vec3 v=start.add(edge).add(front.scale(d));
      ribbon(out,cam,v,v.add(front.scale(Math.min(.181,extent-d))),.013,ICE,.47f);
     }
    }
   }else{
    double weight=.026+fade*.042;
    ribbon(out,cam,start,end,weight*2.35,BLUE,fade*.50f);
    Vec3 from=start;
    for(int i=1;i<=16;i++){
     double u=i/16d;
     double wobble=Math.sin(u*Math.PI*10-age*.9)*Math.sin(u*Math.PI)*.035*fade;
     Vec3 next=start.add(front.scale(extent*u)).add(right.scale(wobble));
     ribbon(out,cam,from,next,weight,ICE,fade);
     from=next;
    }
    star(out,cam,start,.21+fade*.18,ICE,fade);
    star(out,cam,end,.16+fade*.12,GOLD,fade*.83f);
   }
  }
  private void claw(VertexConsumer out,Vec3 cam,float t,float fade){
   for(int claw=-1;claw<=1;claw++){
    Vec3 from=null;
    for(int i=0;i<=12;i++){
     double u=i/12d, a=-1.05+u*2.1+t*.34+claw*.055;
     double radius=extent*(.78+.22*t)-Math.abs(claw)*.12;
     Vec3 next=start.add(front.scale(Math.cos(a)*radius)).add(right.scale(Math.sin(a)*radius))
      .add(0,.63+claw*.16+(.5-u)*.40,0);
     if(from!=null){
      double w=(.022+.077*Math.sin(u*Math.PI))*Math.sqrt(fade);
      ribbon(out,cam,from,next,w,claw==0?RED:GOLD,fade*.86f);
      ribbon(out,cam,from,next,w*.29,BONE,fade*.88f);
     }
     from=next;
    }
   }
  }
  private void pounce(VertexConsumer out,Vec3 cam,float t,float fade){
   for(int s=-1;s<=1;s+=2){
    Vec3 from=null;
    for(int i=0;i<=12;i++){
     double u=i/12d;
     Vec3 next=start.add(front.scale((u-.83)*extent*(1+.44*t)))
      .add(right.scale(s*(.19+u*.88*t+u*.24)))
      .add(0,.055+.065*Math.sin(u*Math.PI)+.28*t*(1-u),0);
     if(from!=null)ribbon(out,cam,from,next,(.04+.095*Math.sin(u*Math.PI))*fade,RED,fade*.8f);
     from=next;
    }
   }
   for(int i=0;i<6;i++) {
    double a=angle(i,6)+t*.7;
    Vec3 at=start.add(right.scale(Math.cos(a)*(.31+t*.75))).add(front.scale(Math.sin(a)*(.28+t*.6))).add(0,.06+Math.sin(t*Math.PI)*(.10+i*.025),0);
    star(out,cam,at,.042+fade*.04,i%2==0?GOLD:BONE,fade*.82f);
   }
  }
  private void drape(VertexConsumer out,Vec3 cam,float t,float fade){
   for(int side=-1;side<=1;side+=2){
    Vec3 from=null;
    for(int i=0;i<=20;i++){
     double u=i/20d,a=side*(1.15*(1-u)+.06+t*.18);
     double r=extent*(.83+t*.14);
     Vec3 next=start.add(front.scale(Math.cos(a)*r)).add(right.scale(Math.sin(a)*r)).add(0,1.52-.82*u+.28*Math.sin(u*Math.PI),0);
     if(from!=null){
      double w=(.095+.18*Math.sin(u*Math.PI))*fade;
      quad(out,cam,from.add(0,w,0),next.add(0,w,0),next.add(0,-w,0),from.add(0,-w,0),PLUM,fade*.88f);
      ribbon(out,cam,from.add(0,-w*.49,0),next.add(0,-w*.49,0),w*.26,PINK,fade);
      ribbon(out,cam,from.add(0,-w*.64,0),next.add(0,-w*.64,0),w*.105,GOLD,fade);
     }
     from=next;
    }
    var edge=start.add(front.scale(extent*(.44+t*.38))).add(right.scale(side*(.91+t*.37))).add(0,.84+t*.52,0);
    star(out,cam,edge,.085+fade*.08,GOLD,fade*.64f);
   }
  }
  private static double angle(double i,int n){return i*2*Math.PI/n;}
  private void star(VertexConsumer out,Vec3 cam,Vec3 center,double size,int color,float a){
   ribbon(out,cam,center.add(0,-size,0),center.add(0,size,0),size*.23,color,a);
   ribbon(out,cam,center.subtract(right.scale(size)),center.add(right.scale(size)),size*.23,color,a);
  }
  private void ribbon(VertexConsumer v,Vec3 cam,Vec3 a,Vec3 b,double w,int color,float alpha){
   var normal=b.subtract(a).cross(cam.subtract(a.lerp(b,.5))).normalize();
   if(normal.lengthSqr()<.001)normal=new Vec3(0,1,0);
   var off=normal.scale(w);
   quad(v,cam,a.add(off),b.add(off),b.subtract(off),a.subtract(off),color,alpha);
  }
  private void quad(VertexConsumer v,Vec3 cam,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float alpha){
   if(alpha<.016f)return;
   var x=a.subtract(cam);var y=b.subtract(cam);var z=c.subtract(cam);var w=d.subtract(cam);
   vertex(v,x,getU0(),getV0(),color,alpha);vertex(v,y,getU1(),getV0(),color,alpha);
   vertex(v,z,getU1(),getV1(),color,alpha);vertex(v,w,getU0(),getV1(),color,alpha);
   vertex(v,w,getU0(),getV1(),color,alpha);vertex(v,z,getU1(),getV1(),color,alpha);
   vertex(v,y,getU1(),getV0(),color,alpha);vertex(v,x,getU0(),getV0(),color,alpha);
  }
  private static void vertex(VertexConsumer out,Vec3 p,float u,float v,int color,float a){
   out.addVertex((float)p.x,(float)p.y,(float)p.z).setUv(u,v)
    .setColor(((color>>16)&255)/255f,((color>>8)&255)/255f,(color&255)/255f,a).setLight(LIGHT);
  }
 }
}
