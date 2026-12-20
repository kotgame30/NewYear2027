package fw.theatre;

import java.util.Arrays;
import java.util.Locale;

public final class ActingTest {
 static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
 static double d(float[] p,int i,int j){
  int u=i*12,v=j*12;
  return Math.hypot(p[u+3]-p[v+3],Math.hypot(p[u+7]-p[v+7],p[u+11]-p[v+11]));
 }
 static double delta(float[] a,float[] b,int index){
  int i=index*12;
  return Math.hypot(a[i+3]-b[i+3],Math.hypot(a[i+7]-b[i+7],a[i+11]-b[i+11]));
 }
 static double pitch(float[] p,int index){return Math.toDegrees(Math.asin(-p[index*12+6]));}
 static double yaw(float[] p,int index){return Math.toDegrees(Math.atan2(p[index*12+2],p[index*12+10]));}
 static void rigid(float[] p){
  for(int i=0;i<p.length;i+=12){
   for(int a=i;a<=i+8;a+=4){
    check(Float.isFinite(p[a+3]),"finite");
    for(int b=i;b<=a;b+=4){
     double dot=p[a]*p[b]+p[a+1]*p[b+1]+p[a+2]*p[b+2];
     check(Math.abs(dot-(a==b?1:0))<.00005,"rigidity");
    }
   }
  }
 }
 static double[] point(float[] p,int bone,float[] q,int k){
  double[] v=new double[3];
  for(int j=0;j<3;j++){
   int i=bone*12+j*4;
   v[j]=p[i]*q[k]+p[i+1]*q[k+1]+p[i+2]*q[k+2]+p[i+3];
  }
  return v;
 }
 static double floor(Rig r,float[] p){
  double low=Double.POSITIVE_INFINITY;
  for(int b=0;b<r.name.length;b++){
   float[] q=r.quads[b];
   for(int k=0;k<q.length;k+=9)low=Math.min(low,point(p,b,q,k)[1]);
  }
  return low;
 }
 static double cheek(Rig r,float[] p){
  float[] q=r.quads[12],f=r.quads[4];
  double low=Double.POSITIVE_INFINITY;
  // Distance between mesh vertices on mallet and rim.
  for(int k=0;k<q.length;k+=9){
   double[] a=point(p,12,q,k);
   for(int l=0;l<f.length;l+=9){
    int i=48;
    double x=a[0]-(p[i]*f[l]+p[i+1]*f[l+1]+p[i+2]*f[l+2]+p[i+3]);
    double y=a[1]-(p[i+4]*f[l]+p[i+5]*f[l+1]+p[i+6]*f[l+2]+p[i+7]);
    double z=a[2]-(p[i+8]*f[l]+p[i+9]*f[l+1]+p[i+10]*f[l+2]+p[i+11]);
    low=Math.min(low,x*x+y*y+z*z);
   }
  }
  return Math.sqrt(low);
 }
 static void doll(int part){
  Rig r=Rig.RIGS[part];
  int end=part==0?36:24;
  double low=1e9,cheek=1e9,maxShift=0,maxStep=0;
  float[] prev=null;
  for(int frame=0;frame<=end*2;frame++){
   float[] orig=r.motions.get("attack")[Math.min(r.motions.get("attack").length-1,frame+(part==0?38:50))],p=orig.clone();
   double t=frame*.5;
   if(part==0){
    Acting.doll(part,r,p,t,false);
    check(Arrays.equals(orig,p),"no roll on hit");
   }
   Acting.doll(part,r,p,t,true);
   if(t==0||t==end)check(Arrays.equals(orig,p),"contact/exit");
   rigid(p);
   low=Math.min(low,floor(r,p));
   check(Arrays.equals(orig,0,24,p,0,24),"root unchanged");
   for(int i:new int[]{9,part==0?16:17})
    check(Arrays.equals(orig,i*12,i*12+12,p,i*12,i*12+12),"planted feet");
   int head=part==0?3:4;
   check(Math.abs(d(orig,head,r.eye)-d(p,head,r.eye))<.00001,"eyelet");
   maxShift=Math.max(maxShift,delta(p,orig,r.eye));
   if(prev!=null)maxStep=Math.max(maxStep,delta(p,prev,r.eye));
   prev=p;
   if(part==1&&t>=12&&t<=16)cheek=Math.min(cheek,cheek(r,p));
  }
  System.out.printf("%s recovery %.1f..%d 40 Hz, floor %.5f, eyelet max step %.3f, travel vs Silk %.3f",
                    r.slug,0.,end,low,maxStep,maxShift);
  if(part==1)System.out.printf(", mallet/face min vertex separation %.4f",cheek);
  System.out.println();
  check(low>-.01,"floor");
  check(maxStep<.25&&maxShift>.05,"motion");
  if(part==1)check(cheek<.065,"mallet reaches mask");
 }
 // Conservative bill-space box around the darkest part of the silhouette.
 // Sample same-side turns too, when the palm would otherwise merge with it.
 static double near(Rig r,float[] p,int i,int side) {
  double closest=2;
  for(int j=34;j<48;j++){
   if(j>34&&j<=42&&(side==0||j<37||j>38))continue;
   if(side==1&&(j==34||j>=43))continue;
   float[] q=r.quads[j];
   for(int k=0;k<q.length;k+=9){
    var a=ActingTest.point(p,j,q,k);
    double x=a[0]-p[i+3],y=a[1]-p[i+7],z=a[2]-p[i+11];
    double X=x*p[i]+y*p[i+4]+z*p[i+8],Y=x*p[i+1]+y*p[i+5]+z*p[i+9],Z=x*p[i+2]+y*p[i+6]+z*p[i+10];
    double gap=Math.max(Math.max(Math.abs(X)-.14,Math.abs(Y)-.11),Math.abs(Z-.28)-.30);
    closest=Math.min(closest,gap);
   }
  }
  return closest;
 }

 static void bird(int side,boolean second){
  Rig r=Rig.RIGS[2];
  int frames=0;
  double maxJerk=0,maxSnap=0,maxAim=0,maxPalm=0;
  for(String clip:new String[]{"walk","vault","snapped"}){
   for(int f=0;f<=84;f++){
    double t=f*.25;
    float[][] keys=r.motions.get(clip);
    float[] orig=keys[Math.min(keys.length-1,clip.equals("walk")?(int)(t*3)%(keys.length-1):f/2)].clone();
    if(clip.equals("walk"))r.sleeve(orig,side+1,r.motions.get("ensemble")[Math.min(438,408+f/2)]);
    float[] p=orig.clone();
    int hand=side==0?34:37;
    float y=side==0?-55:55;
    Acting.bird(r,p,side,second,t,y,34);rigid(p);frames++;
    if(t==0||t==21)check(Arrays.equals(orig,p),"trim");
    check(Arrays.equals(orig,0,27*12,p,0,27*12),"no root/yaw/torso changes");
    check(Math.abs(d(p,44,45)-d(orig,44,45))<.00001&&Math.abs(d(p,46,47)-d(orig,46,47))<.00001,"shears");
    check(Math.abs(d(p,41,42)-d(orig,41,42))<.00001,"cord");
    if(t<=6)maxJerk=Math.max(maxJerk,delta(p,orig,hand));
    if(second&&t==5)maxSnap=d(p,45,47);
    if(second&&t==8)check(maxSnap-d(p,45,47)>.53,"snip at 8");
    if(t==7&&!second){
     maxPalm=Math.max(maxPalm,Math.abs(yaw(p,27)));
     check(Math.signum(yaw(p,27))==(side==0?-1:1),"correct palm");
    }
    if(t==15)maxAim=Math.max(maxAim,Math.abs(yaw(p,27)+y)+Math.abs(pitch(p,27)-34));
    if(f%4==0&&f>0&&f<80){
     float[] other=orig.clone();
     Acting.bird(r,other,side,second,t,-y,34);
     check(near(r,other,30*12,side)>0&&near(r,other,31*12,side)>0,"bill clearance");
    }
   }
  }
  System.out.printf("bird side=%d phase=%d %d samples, hand excursion %.3f, palm yaw %.1f, aim error %.5f deg%n",side,second?2:1,frames,maxJerk,maxPalm,maxAim);
  check(maxJerk>.09&&maxAim<.001&&(second||maxPalm>24),"reaction");
 }
 public static void main(String[] args){
  Locale.setDefault(Locale.ROOT);
  for(int side=0;side<2;side++){
   doll(side);
   bird(side,false);bird(side,true);
  }
  System.out.println("PASS ActingTest");
 }
}
