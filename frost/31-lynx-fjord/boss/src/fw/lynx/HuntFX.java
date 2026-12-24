package fw.lynx;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

final class HuntFX {
 static final ResourceLocation TEX=ResourceLocation.fromNamespaceAndPath("frostlynx","textures/rime.png");
 static final Vec3 UP=new Vec3(0,1,0);
 static final int BLUE=0xd851cfff,ICE=0xffdbffff,AMBER=0xffffae51;
 final Matrix4f m;final VertexConsumer out;final Vec3 a,b,eye,across,up;final Level level;
 final double time;
 HuntFX(PoseStack stack,MultiBufferSource src,Lynx e,Vec3 a,Vec3 b,double t){
  m=stack.last().pose();out=src.getBuffer(RenderType.entityTranslucent(TEX));this.a=a;this.b=b;level=e.level();
  var camera=Minecraft.getInstance().gameRenderer.getMainCamera();
  eye=camera.getPosition();across=new Vec3(camera.getLeftVector());up=new Vec3(camera.getUpVector());
  time=level.getGameTime()+t-Math.floor(t);
 }
 static double u(double n){return Math.clamp(n,0,1);}
 static double random(int i){int z=i*0x45d9f3b;z=(z^(z>>>16))*0x45d9f3b;return ((z^(z>>>16))&65535)/65536.;}
 static double wrap(double v,double d){return v-d*Math.floor(v/d);}
 static int fade(int col,double f){return (col&0xffffff)|((int)((col>>>24)*u(f))<<24);}
 void pt(Vec3 p,int c,int k,int x,int y){
  out.addVertex(m,(float)(p.x-a.x),(float)(p.y-a.y),(float)(p.z-a.z)).setColor(c)
   .setUv((k+.009f+.982f*x)/8,.009f+.982f*y).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,1,0);
 }
 void plane(Vec3 p,Vec3 r,Vec3 h,int k,int c){
  if((c>>>24)<3)return;
  pt(p.subtract(r).subtract(h),c,k,0,1);pt(p.add(r).subtract(h),c,k,1,1);
  pt(p.add(r).add(h),c,k,1,0);pt(p.subtract(r).add(h),c,k,0,0);
 }
 void sprite(Vec3 p,double w,double h,int k,int c){
  if(p.distanceToSqr(eye)<.32)return;
  plane(p,across.scale(w),up.scale(h),k,c);
 }
 void ribbon(Vec3 p,Vec3 q,double w,int k,int c){
  Vec3 v=q.subtract(p),n=v.cross(eye.subtract(p)).normalize();
  plane(p.lerp(q,.5),v.scale(.5),n.scale(w),k,c);
 }
 Vec3 ground(Vec3 p){
  double y=72.045;
  if(Math.abs(p.z+79)<3.5&&Math.abs(p.x-4105.5)>16){
   var pos=BlockPos.containing(p.x,72,p.z);var s=level.getBlockState(pos).getCollisionShape(level,pos);
   if(!s.isEmpty()&&s.bounds().maxY<=1)y+=s.bounds().maxY;
  }
  return new Vec3(p.x,y,p.z);
 }
 void stripe(Vec3 p,Vec3 q,double w,int c){
  Vec3 v=q.subtract(p);plane(p.lerp(q,.5),v.scale(.515),v.cross(UP).normalize().scale(w),0,c);
 }
 static Vec3 radial(double ang){return new Vec3(Math.sin(ang),0,Math.cos(ang));}
 void ring(Vec3 p,double r,double width,int c){
  if(r<=.02)return;
  for(int j=0;j<68;j++)stripe(ground(p.add(radial(j*Math.TAU/68).scale(r))),ground(p.add(radial((j+1)*Math.TAU/68).scale(r))),width,c);
 }
 void burst(Vec3 p,double t,int count,int color,double speed){
  if(t<0||t>14)return;
  for(int i=1;i<=count;i++){
   double d=random(77*i),k=random(43*i),age=t/(8+6*k);
   if(age>1)continue;
   Vec3 v=radial(d*Math.TAU),q=p.add(v.scale((.1+.94*k)*age*speed)).add(0,4*age*(1-age)*(.16+random(i)*.78),0);
   ribbon(q,q.add(v.scale(.09+.26*k)).add(0,.15-age*.3,0),.018+.043*d,4,fade(color,1-age*age));
   if(i%3==0)sprite(q,.62,.34,2,fade(0x9bc4e9ff,1-age));
  }
 }
 void bolt(double t,int lane,Lynx caster){
  if(t>Hunt.HIT)return;
  Vec3 from=Hunt.bolt(a,b,0,lane),v=Hunt.bolt(a,b,Hunt.HIT,lane).subtract(from).normalize(),side=v.cross(UP).normalize();
  double f=u(t/Hunt.CAST);
  Vec3 core=Hunt.bolt(a,b,t,lane);
  if(t>Hunt.CAST&&caster.stopAtWall(from,core).distanceToSqr(core)>1e-8)return;
  if(t<Hunt.CAST){
   for(int i=0;i<14;i++){
    double ang=i*2.39+t*.32,dist=.18+(1-f)*.73*random(i*74);
    Vec3 q=from.add(side.scale(dist*Math.cos(ang))).add(0,dist*Math.sin(ang),0);
    ribbon(q,q.lerp(from,.48),.045,4,0xca84e7ff);
   }
   sprite(from,.86*f,.86*f,1,0xc931caff);
  }else{
   Vec3 back=Hunt.bolt(a,b,t-1.6,lane);
   ribbon(back,core,.44,7,0x8541adff);ribbon(back.lerp(core,.2),core,.13,7,ICE);
   for(int i=0;i<17;i++){
    double d=random(i+19);Vec3 q=core.lerp(back,d).add(radial(i*2.4).scale(.32*d)).add(0,(random(i*51)-.5)*d,0);
    ribbon(q,q.add(v.scale(-.54)),.038,4,fade(ICE,1-d));
   }
   burst(from,t-Hunt.CAST,7,ICE,1.4);
  }
  if(t>Hunt.HIT)return;
  sprite(core,.75,.75,1,0xf960dfff);
  Vec3 perp=side.cross(v).normalize();
  Vec3 tip=core.add(v.scale(.8*f)),tail=core.subtract(v.scale(.98*f));
  for(int i=0;i<6;i++){
   Vec3 n=core.add(side.scale(.22*Math.cos(i*Math.TAU/6))).add(perp.scale(.22*Math.sin(i*Math.TAU/6)));
   Vec3 q=core.add(side.scale(.22*Math.cos((i+1)*Math.TAU/6))).add(perp.scale(.22*Math.sin((i+1)*Math.TAU/6)));
   int c=i%3==0?ICE:i%2==0?0xff4b95d9:0xff83eaff;
   pt(tip,c,0,0,0);pt(n,c,0,0,1);pt(tail,c,0,1,1);pt(q,c,0,1,0);
  }
 }
 void wave(double r){
  if(r<0||r>65)return;
  int n=Math.max(64,(int)(r*7));
  for(int j=0;j<n;j++){
   double theta=j*Math.TAU/n;
   Vec3 dir=radial(theta),end=radial((j+1)*Math.TAU/n);
   Vec3 p=ground(a.add(dir.scale(r))),q=ground(a.add(end.scale(r)));
   if(!Arena.floor((int)Math.floor(p.x),(int)Math.floor(p.z)))continue;
   double h=.26+.12*Math.sin(theta*15+time*.31)+.17*random(j+81);
   Vec3 top=p.add(0,h,0),right=q.add(0,.26+.12*Math.sin((j+1)*Math.TAU/n*15+time*.31)+.17*random(j+82),0);
   pt(p,0xf6fff5c3,0,0,1);pt(q,0xf6fff5c3,0,1,1);pt(right,0x1aff953d,0,1,0);pt(top,0x1aff953d,0,0,0);
   stripe(p,q,.095,0xffffda8e);
   stripe(p.add(dir.scale(-.34)),q.add(end.scale(-.34)),.31,0x65ef8c31);
   if(j%2==0){
    Vec3 fog=p.subtract(dir.scale(random(j)*1.2)).add(0,.18,0);
    sprite(fog,.89,.34,2,0xabffd898);
    ribbon(fog,fog.add(dir.scale(-.25)).add(0,h*random(j*12),0),.036,4,0xffffe7b0);
   }
  }
 }
 void snow(double opacity){
  // Air volume is world-anchored. Only the sampling window follows the camera.
  for(int i=1;i<=1760;i++){
   double speed=.10+.22*random(i*41),x=wrap(i*13.141+time*speed-eye.x,44)-22;
   double z=wrap(i*7.71+time*.073+Math.sin(i+time*.034)*1.2-eye.z,44)-22;
   double rr=x*x+z*z;
   if(rr>441||rr<1.6)continue;
   double y=72+wrap(12*random(i*37)-time*(.052+speed*.28),9);
   Vec3 p=new Vec3(x+eye.x,y,z+eye.z);
   double k=opacity*u((441-rr)/125)*u((rr-1.6)/10);
   double size=.014+.052*random(189*i);
   if(i%5==0)sprite(p,size*2,size*2,6,fade(0xc2f0ffff,k));
   else ribbon(p,p.add(speed*.93,-.058,.032),size,4,fade(0xe4d9f8ff,k));
  }
  for(int i=1;i<=148;i++){
   double phase=time*.047+i*2.7;
   double x=wrap(i*17.61+time*(.16+.13*random(i*53)),54)+4078,z=wrap(i*13.26+time*.048+2*Math.cos(phase),42)-105;
   Vec3 p=new Vec3(x,72.17+random(i*89)*.89+.2*Math.sin(phase),z);
   double k=opacity*u(p.distanceToSqr(eye)/22)*u((x-4078)/4)*u((4132-x)/4);
   sprite(p,3.8,1.02,2,fade(0x76a6cde9,k));
   sprite(p.add(.6,0,0),4.3,.57,3,fade(0x61d9f6fc,k));
  }
 }

 void dash(double t,boolean run){
  Vec3 line=b.subtract(a).normalize(),side=line.cross(UP);
  if(!run&&t<18){
   Vec3 p=a.add(0,1.8,0);
   sprite(p,2,1.55,2,0xdf1f405a);
   for(int sign:new int[]{-1,1}){
    Vec3 e=p.add(side.scale(sign*.32));
    sprite(e,1.12,.64,1,0xe8fe741e);
    Vec3 d=side.scale(.215*sign).add(0,.067,0);
    ribbon(e.subtract(d),e.add(d),.11,4,0xffffa019);
    ribbon(e.subtract(d.scale(.63)),e.add(d.scale(.63)),.055,4,0xffffef9a);
   }
  }
  Vec3 head=run?Hunt.path("pounce",a,b,t):a;
  if(run){
   for(int i=0;i<20;i++){
    Vec3 p=head.add(side.scale((random(i)-.5)*1.48)).add(0,.1+1.6*random(i*97),0);
    ribbon(p,p.subtract(line.scale(1+random(i*65)*3.3)),.085,3,0xcebbf9ff);
   }
   burst(head,t%9,14,ICE,1.8);
  }
 }
 void melee(String id,double t,float yaw,Night.Charge path){
  double angle=-Math.toRadians(yaw);
  if(id.equals("arc")||id.equals("pendulum")||id.equals("riposte")){
   double f=t-(id.equals("riposte")?Night.RIPOSTE:Combat.active(id));
   if(f< -4||f>9)return;
   for(int j=0;j<36;j++){
    double q=u((f+4-j*.13)/8),s=u((f+4-(j+1)*.13)/8);
    double r=id.equals("riposte")?2.75:3.26;
    Vec3 p,v;
    if(id.equals("pendulum")){
     p=a.add(radial(angle+.07).scale(r*q)).add(0,.14+2.5*(1-q),0);
     v=a.add(radial(angle+.07).scale(r*s)).add(0,.14+2.5*(1-s),0);
    }else{
     double sweep=id.equals("arc")?2.72:Math.TAU;
     p=a.add(radial(angle-1.24+sweep*q).scale(r)).add(0,.82+.48*q,0);
     v=a.add(radial(angle-1.24+sweep*s).scale(r)).add(0,.82+.48*s,0);
    }
    ribbon(p,v,.15,0,fade(0xca57c8ff,1-j/36.));ribbon(p,v,.038,0,fade(ICE,1-j/36.));
   }
  }else if(Night.rush(id)){
   Vec3 q=a.add(radial(angle).scale(path.at(t)));
   if(t>=Night.RUN&&t<Night.BRAKE+1&&path.live(t))burst(q,(t-Night.RUN)%7,18,ICE,1.3);
   if(id.equals("retrace")&&t>=Night.ECHO-2)ribbon(a.add(0,.51,0),q.add(0,.51,0),.34,7,fade(AMBER,1-(t-Night.ECHO)/6));
  }else if(id.equals("vault"))burst(a.add(radial(angle).scale(Combat.LAND_Z)),t-Combat.active(id),44,ICE,3);
  else if(id.equals("bell")){burst(a,t-22,53,AMBER,5.6);burst(a,t-42,31,ICE,2.7);}
  else if(id.equals("brace")||id.equals("broken")||id.equals("snag"))burst(a.add(0,1.4,0),t-4,17,AMBER,1.3);
 }
 static void draw(PoseStack stack,MultiBufferSource src,Lynx e,Vec3 a,Vec3 b,double t){
  HuntFX f=new HuntFX(stack,src,e,a,b,t);
  double age=f.time-e.impactTime();
  if(age>=0&&age<11){
   Vec3 v=e.impact();f.sprite(v,.87,.87,1,fade(0xca80edff,1-age/8));f.burst(v,age,22,ICE,1.18);
  }
  switch(e.clip()){
   case "volley"->{for(int lane=-1;lane<=1;lane++)f.bolt(t,lane,e);}
   case "toll"->{
    for(int i=0;i<3;i++){
     double r=Hunt.wave(t,i);f.wave(r);
     if(r>=-8&&r<=6)f.sprite(a.add(0,1.8,1.8),3,3,1,fade(0xffffb744,1-Math.abs(r)/8));
    }
   }
   case "plunge"->{
    for(int i=0;i<24;i++){
     double r=Hunt.RADIUS+.74*(1-u(t/28));
     Vec3 q=f.ground(b.add(radial(i*Math.TAU/24).scale(r)));
     f.sprite(q,.44,.28,2,0xa7f9d79c);
    }
    f.ring(b,Hunt.RADIUS,.065,AMBER);f.ring(b,Hunt.RADIUS*u(t/Hunt.LEAP),.04,ICE);}
   case "exhaust"->f.burst(a,t,50,ICE,3);
   case "flurry"->{f.snow(u(t/6));f.burst(a,t-3,32,ICE,2);}
   case "stalk","pounce"->{boolean run=e.clip().equals("pounce");f.snow(run?.69*u((21-t)/5):1-.31*u(t/12));f.dash(t,run);}
   case "ascent","relay"->{
    f.burst(a,t-4,32,ICE,1.7);
    for(int i=0;i<3;i++){
     Vec3 q=Hunt.path(e.clip(),a,b,t).add(0,.35+i*.21,0);
     Vec3 p=Hunt.path(e.clip(),a,b,t-3-i).add(0,.35+i*.21,0);
     f.ribbon(p,q,.17,3,fade(0xb590e5ff,u((32-t)/6)));
    }
   }
   default->f.melee(e.clip(),t,e.getYRot(),e.charge());
  }
 }
}
