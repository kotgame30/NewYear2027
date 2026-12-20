package fw.theatre;
import java.util.*;
import net.minecraft.world.phys.Vec3;

/** Headless render-path rehearsal using actual baked rows, stage plan and
 * the first fourteen snapshots of Duel. No client or level is started. */
public final class PreludeTest {
 private static final TheatreHall hall=new TheatreHall();
 private static final Vec3 eyes=new Vec3(0,1.62,14);
 private static final Vec3[] root=new Vec3[3];
 private static final int SLICES=6;
 private static float facing;
 private static double maxStep,near=999,maxPinch,open,closed,lift0,lift1;
 private static int poses,rays,anchors,joins;
 private static void expect(boolean pass,String issue){if(!pass)throw new AssertionError(issue);}
 private static Vec3 point(ActorMotion m,int j){
  int i=j*12;
  return m.position.add(new Vec3(m.pose[i+3],m.pose[i+7],m.pose[i+11]).yRot((float)-Math.toRadians(m.yaw)));
 }
 private static void see(Vec3 v){
  for(int s=0;s<400;s++){
   Vec3 p=eyes.lerp(v,s/400.);
   int x=(int)Math.floor(p.x+.5),y=(int)Math.floor(p.y),z=(int)Math.floor(p.z+.5);
   if(hall.get(x,y,z)!=null)throw new AssertionError("Sightline "+v+" blocked by "+hall.get(x,y,z)+" at "+x+"/"+y+"/"+z);
  }
  rays++;
 }
 private static void rigid(ActorMotion m){
  for(int i=0;i<m.pose.length;i+=12){
   float[] p=m.pose;
   for(int a=i;a<i+12;a+=4){
    double sq=p[a]*p[a]+p[a+1]*p[a+1]+p[a+2]*p[a+2];
    expect(Math.abs(sq-1)<.00001,"basis");
    expect(Float.isFinite(p[a+3]),"translation");
   }
  }
  poses++;
 }
 private static void anchors(ActorMotion bird,ActorMotion doll){
  int k=doll.part;
  Vec3[] cord=Rig.cord(bird.socket(k),bird.position.z,doll.socket(k),null,4,-4);
  expect(point(bird,k==0?34:42).distanceTo(cord[0])<.0002,"top attachment");
  expect(point(doll,doll.rig.eye).distanceTo(cord[4])<.0002,"doll attachment");
  anchors+=2;
 }
 private static double span(ActorMotion b){return point(b,45).distanceTo(point(b,47));}
 private static double pinch(ActorMotion b){
  Vec3 a=point(b,39),u=point(b,41).subtract(a);
  Vec3 tip=point(b,45).lerp(point(b,47),.5);
  return a.add(u.scale(Math.clamp(tip.subtract(a).dot(u)/u.lengthSqr(),0,1))).distanceTo(tip);
 }
 private static ActorMotion[] actors(){return new ActorMotion[]{new ActorMotion(0),new ActorMotion(1),new ActorMotion(2)};}
 private static void initial(){
  var ai=new Duel();
  ai.tick(List.of(new Duel.Target(1,0,9,0,0)),(x,z)->true);
  for(int j=0;j<2;j++)root[j]=new Vec3(ai.doll(j).x(),0,ai.doll(j).z());
  root[2]=new Vec3(ai.boss().x(),ai.boss().y(),ai.boss().z());facing=ai.boss().yaw();
  for(int x=-1;x<=1;x++)for(int z=9;z<=14;z++)for(int y=0;y<2;y++)
   expect(hall.get(x,y,z)==null,"entrance");
 }
 // Conservative local boxes enclose the complete head and chest. Transform
 // the steel vertices back to those spaces before testing for penetration.
 private static void clearance(ActorMotion m){
  for(int j=44;j<=46;j+=2){
   int a=j*12;
   float[] p=m.pose,v=m.rig.quads[j];
   for(int i=0;i<v.length;i+=9){
    double x=v[i],y=v[i+1],z=v[i+2];
    double X=p[a]*x+p[a+1]*y+p[a+2]*z+p[a+3],Y=p[a+4]*x+p[a+5]*y+p[a+6]*z+p[a+7],
      Z=p[a+8]*x+p[a+9]*y+p[a+10]*z+p[a+11];
    for(int k=2*12;k<=27*12;k+=25*12){
     boolean head=k==27*12;
     double dx=X-p[k+3],dy=Y-p[k+7],dz=Z-p[k+11];
     double u=p[k]*dx+p[k+4]*dy+p[k+8]*dz,h=p[k+1]*dx+p[k+5]*dy+p[k+9]*dz,d=p[k+2]*dx+p[k+6]*dy+p[k+10]*dz;
     boolean overlap=head ? Math.abs(u)<.55&&Math.abs(h-.44)<.46&&Math.abs(d+.045)<.505 :
                            Math.abs(u)<.44&&Math.abs(h-.35)<.33&&Math.abs(d-.05)<.30;
     expect(!overlap,"blade vertex inside head/chest");
    }
   }
  }
 }
 private static void rehearsal(){
  var m=actors();
  var first=actors();
  for(var f:first)Prelude.prepare(f,0);
  for(int k=0;k<=Prelude.LOOP*SLICES;k++){
   double t=k/(double)SLICES;
   for(var f:m){
    Prelude.prepare(f,t);
    rigid(f);
    expect(f.position.distanceToSqr(root[f.part])<1e-12,"fight root");
    expect(f.yaw==(f.part==2?facing:0),"fight yaw");
    if(k==Prelude.LOOP*SLICES)expect(Arrays.equals(f.pose,first[f.part].pose),"loop");
   }
   for(int j:new int[]{0,1}){
    anchors(m[2],m[j]);
    see(point(m[j],j==0?3:4));see(point(m[j],j==0?19:2));
   }
   for(int j:new int[]{27,30,38,43,45,47})see(point(m[2],j));
   clearance(m[2]);
   double dist=pinch(m[2]);
   near=Math.min(near,dist);
   maxPinch=Math.max(maxPinch,dist);
  }
 }
 private static void transition(double beat){
  var still=actors();
  for(var last:still)Prelude.prepare(last,beat);
  var m=actors();
  var ai=new Duel();
  Vec3[] previous=new Vec3[4];
  int hash[]=new int[]{Arrays.hashCode(still[0].pose),Arrays.hashCode(still[1].pose),Arrays.hashCode(still[2].pose)};
  for(int k=0;k<=Prelude.END*SLICES;k++){
   int tick=k/SLICES;
   double t=k/(double)SLICES;
   if(k%SLICES==0)ai.tick(List.of(new Duel.Target(1,0,9,0,0)),(x,z)->true);
   for(int j=0;j<3;j++){
    var f=m[j];
    var b=ai.boss();
    if(j==2)f.sample(t,new Vec3(b.x(),b.y(),b.z()),b.yaw(),b.clip(),b.age(),-1,0,tick,tick);
    else{
     var d=ai.doll(j);
     f.sample(t,new Vec3(d.x(),0,d.z()),d.yaw(),d.clip(),d.age(),d.impactTick(),tick==13?1:0,d.impactTick(),1);
    }
    Vec3 at=f.position;
    float yaw=f.yaw;
    float[] real=t==13?f.pose.clone():null;
    Prelude.notice(f,t,60,still[j]);
    expect(f.position==at&&f.yaw==yaw,"combat root unchanged");
    if(k==0){
     expect(Arrays.equals(f.pose,still[j].pose),"seam at curtain");
     joins++;
    }
    if(t==13)expect(Arrays.equals(real,f.pose),"cuttable pose");
    rigid(f);
   }
   for(int j=0;j<2;j++)anchors(m[2],m[j]);
   for(int j=0;j<4;j++){
    Vec3 p=point(m[2],switch(j){case 0->42;case 1->34;case 2->45;default->47;});
    if(previous[j]!=null)maxStep=Math.max(maxStep,p.distanceTo(previous[j]));
    previous[j]=p;
   }
   clearance(m[2]);
   if(t==5.5)open=span(m[2]);
   if(t==7)closed=span(m[2]);
   if(t==10){
    lift0=point(m[0],1).y-point(still[0],1).y;
    lift1=point(m[1],1).y-point(still[1],1).y;
   }
  }
  for(int i=0;i<3;i++)expect(hash[i]==Arrays.hashCode(still[i].pose),"cached rehearsal changed");
 }
 public static void main(String[] args){
  initial();rehearsal();
  for(int k=0;k<Prelude.LOOP*2;k++)transition(k*.5);
  System.out.printf(Locale.ROOT,"poses=%d sightlines=%d anchors=%d joins=%d repeat=%d snap=%d t13=clean%n",poses,rays,anchors,joins,Prelude.LOOP,Prelude.SNAP);
  System.out.printf(Locale.ROOT,"pinch midpoint to thread min=%.4f max=%.4f blade span t5.5=%.4f t7=%.4f lift t10=%.4f/%.4f peak socket/tip step@120Hz=%.4f%n",near,maxPinch,open,closed,lift0,lift1,maxStep);
  expect(lift0>.28&&lift1>.22,"lift");
  expect(open>.7&&closed<.18,"shears");
  expect(near<.12&&maxPinch<.35,"thread alignment");
  expect(maxStep<.24,"jump");
  System.out.println("PASS prelude + blade vertex check");
 }
}
