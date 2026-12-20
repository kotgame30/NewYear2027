package fw.theatre;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Quaternionf;
import java.util.Arrays;
import java.util.Locale;

public final class MotionTest {
 static final int SLICES=6;
 static double maxDrift,maxDelta,maxKnot,maxNatural,maxYaw,maxStride,maxMesh,maxNormal;
 static int measurements,vertices,contacts,smallDifferences;
 static float largestYaw=0;
 static void expect(boolean pass,String issue){if(!pass)throw new AssertionError(issue);}
 static void near(double a,double b,double e,String text){expect(Math.abs(a-b)<e,text+" ["+a+" vs "+b+"]");}
 static void rigid(ActorMotion m){
  var q=m.pose;
  for(int i=0;i<q.length;i+=12){
   for(int a=i;a<i+12;a+=4){
    double sq=q[a]*q[a]+q[a+1]*q[a+1]+q[a+2]*q[a+2];
    expect(Math.abs(sq-1)<.00001,"non rigid pose");
   }
   expect(Float.isFinite(q[i+3]+q[i+7]+q[i+11]),"invalid translation");
  }
 }
 static void drift(ActorMotion m,int side,Vec3 local,Vec3 root){
  int o=m.socketIndex(side);
  Vector3f v=new Matrix4f().rotate(com.mojang.math.Axis.YP.rotationDegrees(-m.yaw)).transformPosition(
    new Vector3f(m.pose[o+3],m.pose[o+7],m.pose[o+11]));
  Vec3 one=m.position.add(v.x,v.y,v.z);
  Vec3 two=root.add((float)local.x,(float)local.y,(float)local.z);
  double difference=one.distanceTo(two);
  if(difference>=.000005)smallDifferences++;
  if(difference>maxDrift){maxDrift=difference;largestYaw=m.yaw;}
 }
 static void broadcast(ActorMotion m,double when,Vec3 pos,float facing,String clip,int i,int hit,int flags,int a,int b){
  int old=m.poseUpdates;
  m.sample(when,pos,facing,clip,i,hit,flags,a,b);
  m.sample(when,pos,facing,clip,i,hit,flags,a,b);
  m.sample(when,pos,facing,clip,i,hit,flags,a,b);
  expect(m.poseUpdates<=old+1,"palette sampled more than once for body and cords");
  rigid(m);
  measurements++;
 }
 static void attack(int part,String clip,int hit,int authored){
  ActorMotion m=new ActorMotion(part),bird=new ActorMotion(2);
  Vec3 prior=null;
  float priorYaw=0;
  Vec3 field=new Vec3(1760.5,220,-1575.5);
  for(int tick=-10;tick<hit+4;tick++){
   boolean warning=tick>=0&&tick<hit,contact=tick==hit;
   double travel=part==0?Math.clamp((tick*19./18-14)/5,0,1)*3.95:part==1?0:
      Math.clamp((tick-hit+6)/6.,0,1)*5.5;
   Vec3 world=field.add(0,0,travel);
   float aim=tick<0?179:1;
   String action=tick<0?"idle":clip;
   int t=tick<0?tick+10:tick;
   int state=warning?(part==2?2:3):contact?4:0;
   int cue=(part==0?86:142)+(int)Math.round(Rig.attackTime(part,t,hit));
   for(int slice=0;slice<SLICES;slice++){
    double now=tick+10+slice/(double)SLICES;
    broadcast(m,now,world,aim,action,t,hit,state,0,0);
    if(prior!=null){
     maxDelta=Math.max(maxDelta,m.position.distanceTo(prior));
     maxYaw=Math.max(maxYaw,Math.abs(ActorMotion.delta(m.yaw-priorYaw)));
    }
    prior=m.position;priorYaw=m.yaw;
    if(part!=2){
     double beamZ=field.z-4;
     broadcast(bird,now,field.add(-.18*tick,5,-4),45,"beam",tick+10,-1,128,
       part==0?cue:68,part==1?cue:40);
     Vec3 raw=null;
     if(warning){
      Rig r=m.rig;
      var fr=r.motions.get("attack")[(int)Math.round(Rig.frame(part,action,t,hit,999))];
      int off=r.eye*12;
      raw=world.add(new Vec3(fr[off+3],fr[off+7],fr[off+11]).yRot((float)-Math.toRadians(aim))).add(0,.34,0);
     }
     var line=Rig.cord(bird.socket(part),bird.position.z,m.socket(part),raw,field.y+4,beamZ);
     drift(bird,part,line[0].subtract(m.position),m.position);
     drift(m,part,line[4].subtract(m.position),m.position);
     if(raw!=null){
      maxNatural=Math.max(maxNatural,raw.distanceTo(line[4].add(0,.34,0)));
      maxKnot=Math.max(maxKnot,line[3].distanceTo(raw));
      expect(maxKnot<=.16001,"gem exceeds hitbox budget");
     }
    }
    if(contact){
     near(m.age,tick,1e-6,"contact age");
     near(m.position.distanceTo(world),0,1e-6,"contact root");
     near(ActorMotion.delta(m.yaw-aim),0,1e-5,"contact yaw");
     near(Rig.frame(part,clip,m.age,hit,1000),authored,1e-6,"contact keyframe");
     if(part<2)expect(Arrays.equals(m.pose,m.rig.motions.get("attack")[authored]),"authored strike");
     if(slice==0)contacts++;
    }
   }
  }
  System.out.printf(Locale.ROOT,"PASS %s/%s contact tick=%d paletteKey40=%d%n",m.rig.slug,clip,hit,authored);
 }
 static void turns(){
  ActorMotion m=new ActorMotion(0);
  float last=179;Vec3 p=null;
  for(int i=0;i<96;i++){
   float next=i==0?179:i<=3?-179:i%24<12?6:-133;
   int age=i<48?(int)Math.round(i*.239*18/2.95):0;
   String clip=i<48||i%2==0?"walk":"idle";
   var at=new Vec3(.239*Math.min(i,48),0,0);
   for(int f=0;f<SLICES;f++){
    broadcast(m,i+f/(double)SLICES,at,next,clip,age,18,0,0,0);
    maxYaw=Math.max(maxYaw,Math.abs(ActorMotion.delta(m.yaw-last)));
    if(i==2)near(m.yaw,181,.01,"shortest path across seam");
    if(i>=2&&i<48)near(m.position.distanceTo(p),.239/SLICES,.00002,"steady gait");
    if(p!=null)maxStride=Math.max(maxStride,m.position.distanceTo(p));
    last=m.yaw;p=m.position;
   }
  }
  expect(maxYaw<7.01,"turn exceeded 42 degrees/tick "+maxYaw);
  var far=new Vec3(200,20,99);
  broadcast(m,99,far,18,"idle",0,18,0,0,0);
  expect(m.position.equals(far),"stale world interpolation");
 }
 // The optimized emitter is compared against the former per-vertex operations
 // on all 19,752 corners, including translucent tint, emissive light and UVs.
 static class Compare implements VertexConsumer {
  final ActorMotion m;
  final PoseStack.Pose root;
  int bone=0,k=0;
  Compare(ActorMotion m,PoseStack.Pose root){this.m=m;this.root=root;}
  public void addVertex(float x,float y,float z,int color,float u,float v,int overlay,int light,float nx,float ny,float nz){
   while(m.rig.quads[bone].length==k){bone++;k=0;}
   int i=bone*12;
   float[] q=m.rig.quads[bone],a=m.pose;
   Vector3f expected=root.pose().transformPosition(
    a[i]*q[k]+a[i+1]*q[k+1]+a[i+2]*q[k+2]+a[i+3],
    a[i+4]*q[k]+a[i+5]*q[k+1]+a[i+6]*q[k+2]+a[i+7],
    a[i+8]*q[k]+a[i+9]*q[k+1]+a[i+10]*q[k+2]+a[i+11],new Vector3f());
   Vector3f n=root.transformNormal(
    a[i]*q[k+3]+a[i+1]*q[k+4]+a[i+2]*q[k+5],
    a[i+4]*q[k+3]+a[i+5]*q[k+4]+a[i+6]*q[k+5],
    a[i+8]*q[k+3]+a[i+9]*q[k+4]+a[i+10]*q[k+5],new Vector3f());
   maxMesh=Math.max(maxMesh,expected.distance(x,y,z));
   maxNormal=Math.max(maxNormal,n.distance(nx,ny,nz));
   expect(maxMesh<.00001&&maxNormal<.00001,"coordinate or normal drift");
   expect(u==q[k+6]&&v==q[k+7]&&color==0xb39b85a8&&overlay==113&&light==(q[k+8]>.5f?15728880:77),"UV/tint/overlay/light");
   k+=9;vertices++;
  }
  public VertexConsumer addVertex(float x,float y,float z){throw new AssertionError();}
  public VertexConsumer setColor(int r,int g,int b,int a){throw new AssertionError();}
  public VertexConsumer setUv(float u,float v){throw new AssertionError();}
  public VertexConsumer setUv1(int u,int v){throw new AssertionError();}
  public VertexConsumer setUv2(int u,int v){throw new AssertionError();}
  public VertexConsumer setNormal(float x,float y,float z){throw new AssertionError();}
 }
 static void hold(){
  ActorMotion m=new ActorMotion(1);
  m.sample(0,Vec3.ZERO,0,"cut",40,23,8,0,0);
  m.sample(1,Vec3.ZERO,0,"cut",40,23,8,0,0);
  int before=m.poseUpdates;
  for(int j=1;j<=120;j++)m.sample(1+j/6.,Vec3.ZERO,0,"cut",40,23,8,0,0);
  expect(m.poseUpdates==before,"redundant palette work in a held cut pose");
  System.out.println("PASS no palette rebuild over 120 held frames");
 }
 static void geometry(){
  BoneMesh mesh=new BoneMesh();
  PoseStack ps=new PoseStack();
  ps.translate(3.41,2.52,-6.8);ps.mulPose(new Quaternionf().rotateXYZ(.35f,-2.14f,.22f));
  for(int i=0;i<3;i++){
   ActorMotion m=new ActorMotion(i);
   m.sample(100,Vec3.ZERO,0,i==2?"thrust":"attack",15,i==0?18:23,2,0,0);
   mesh.draw(ps.last(),new Compare(m,ps.last()),m.rig,m.pose,0xb39b85a8,113,77);
  }
  expect(vertices==19752,"vertex count");
 }
 static void guide(){
  double peak=0;Vec3 prior=null,priorEdge=null;
  for(int i=0;i<=2000;i++){
   double t=i/2000.;
   double y=6.7-5*t,z=-4-1.42*Math.min(1,t*4);
   Vec3[] cord=Rig.cord(new Vec3(1,y,z),z,new Vec3(1,1.8,0),null,4,-4);
   if(prior!=null)peak=Math.max(peak,Math.max(cord[1].distanceTo(priorEdge),cord[2].distanceTo(prior)));
   priorEdge=cord[1];prior=cord[2];
  }
  expect(peak<.03,"guide discontinuity");
 }
 public static void main(String[] args){
  attack(0,"attack",18,38);attack(1,"attack",23,50);
  attack(2,"dive",25,44);attack(2,"thrust",23,35);attack(2,"slash",14,35);attack(2,"backhand",16,35);
  turns();geometry();guide();hold();
  expect(maxDrift<.000005,"socket drift "+maxDrift+" yaw="+largestYaw);
  System.out.printf(Locale.ROOT,"PASS 6 samples/tick poses=%d contacts=%d yawMax=%.6fdeg stepMax=%.6f strikeStepMax=%.6f blocks%n",measurements,contacts,maxYaw,maxStride,maxDelta);
  System.out.printf(Locale.ROOT,"PASS socketMax=%.9f gemMax=%.6f unconstrainedBendMax=%.6f blocks%n",maxDrift,maxKnot,maxNatural);
  System.out.printf(Locale.ROOT,"PASS vertices=%d maxVertexDrift=%.9f maxNormalDrift=%.9f UV/lighting/tint/overlay equal%n",vertices,maxMesh,maxNormal);
 }
}
