package fw.theatre;

/** Visual accents over a sampled copy of the Silk palette. The rig files,
 * world roots, target/AI and any shared key frames stay immutable here.
 * In model space X is the bird's left, Y up, Z forward. */
final class Acting {
 private Acting() {}
 static long bits(int first,int last){return (-1L<<first)&(-1L>>>(63-last));}
 static double ease(double t,double a,double b){
  double u=Math.clamp((t-a)/(b-a),0,1);
  return u*u*(3-2*u);
 }
 static void move(float[] p,long mask,double x,double y,double z){
  while(mask!=0){
   int i=Long.numberOfTrailingZeros(mask)*12;
   p[i+3]+=x;p[i+7]+=y;p[i+11]+=z;
   mask&=mask-1;
  }
 }
 // Left multiply the selected 3x4 world matrices around a shared hinge.
 private static void transform(float[] p,long mask,int pivot,
     double xx,double xy,double xz,double yx,double yy,double yz,double zx,double zy,double zz){
  int o=pivot*12;
  double x=p[o+3],y=p[o+7],z=p[o+11];
  while(mask!=0){
   int i=Long.numberOfTrailingZeros(mask)*12;
   for(int k=0;k<4;k++){
    int j=i+k;
    double a=p[j]-(k==3?x:0),b=p[j+4]-(k==3?y:0),c=p[j+8]-(k==3?z:0);
    p[j]=(float)(a*xx+b*xy+c*xz+(k==3?x:0));
    p[j+4]=(float)(a*yx+b*yy+c*yz+(k==3?y:0));
    p[j+8]=(float)(a*zx+b*zy+c*zz+(k==3?z:0));
   }
   mask&=mask-1;
  }
 }
 static void turn(float[] p,long mask,int pivot,double pitch,double yaw,double roll){
  if(pitch==0&&yaw==0&&roll==0)return;
  double x=Math.toRadians(pitch),y=Math.toRadians(yaw),z=Math.toRadians(roll);
  double a=Math.cos(x),b=Math.sin(x),c=Math.cos(y),d=Math.sin(y),e=Math.cos(z),f=Math.sin(z);
  transform(p,mask,pivot,e*c,e*d*b-f*a,e*d*a+f*b,
                         f*c,f*d*b+e*a,f*d*a-e*b,-d,c*b,c*a);
 }
 private static void hinge(float[] p,long mask,int pivot,double degrees){
  int i=pivot*12;
  double x=p[i+2],y=p[i+6],z=p[i+10];
  double a=Math.toRadians(degrees),s=Math.sin(a),c=Math.cos(a),r=1-c;
  transform(p,mask,pivot,c+r*x*x,r*x*y-s*z,r*x*z+s*y,
                         r*y*x+s*z,c+r*y*y,r*y*z-s*x,
                         r*z*x-s*y,r*z*y+s*x,c+r*z*z);
 }
 static void snip(float[] p,double opening){
  hinge(p,bits(44,45),43,-opening);
  hinge(p,bits(46,47),43,opening);
 }

 // A wrist flick, then a short look at the empty palm. Act II snaps the
 // blades instead. We never touch the body or a second actor's yaw.
 private static final long SHEARS=bits(43,47),LEFT=bits(35,42)|(1L<<48);
 private static final long RIGHT=bits(32,34)|SHEARS,HEAD=bits(27,31);
 private static double pulse(double t,double a,double b,double c,double d){
  return ease(t,a,b)-ease(t,c,d);
 }
 private static void lift(float[] p,int side,double lift,double bend,double flick){
  boolean right=side==0;
  int arm=right?32:35;
  long chain=right?RIGHT:LEFT;
  turn(p,chain,arm,-lift,0,0);
  turn(p,chain&~(1L<<arm),arm+1,-bend,0,0);
  // Counter-rotate the props. In particular keep the reel's weight plumb.
  turn(p,chain&~bits(arm,arm+1),arm+2,lift+bend,0,flick);
 }
 private static double opening(float[] p){
  int i=43*12,j=44*12;
  double cos=p[i]*p[j]+p[i+4]*p[j+4]+p[i+8]*p[j+8];
  double sin=p[i+1]*p[j]+p[i+5]*p[j+4]+p[i+9]*p[j+8];
  return -Math.toDegrees(Math.atan2(sin,cos));
 }
 static void bird(Rig rig,float[] pose,int side,boolean phase2,double age,float relativeYaw,float relativePitch){
  if(age<=0||age>=21||side<0||side>1)return;
  double t=age,sign=side==0?-1:1;
  double jerk=pulse(t,0,3,3,7),hold=pulse(t,1,6,9,16);
  double look=pulse(t,1,5,8,14),glare=pulse(t,phase2?2:8,phase2?7:14,17,21);
  double clack=phase2?pulse(t,5.75,8,8.5,12):0;
  if(phase2){
   double tense=pulse(t,0,5,8,15);
   if(side==1)lift(pose,1,14*jerk,6*jerk,9*jerk);
   lift(pose,0,25*tense+6*jerk,17*tense,-10*tense+15*clack);
   double spread=pulse(t,0,5,5.75,8),close=pulse(t,5.75,8,10,16);
   double open=opening(pose);
   snip(pose,(16-open)*spread+(-12.3-open)*close);
   look=0;
  }else{
   lift(pose,side,21*jerk+(side==0?25:17)*hold,15*hold,
        sign*(9*jerk-12*hold));
   turn(pose,1L<<31,31,11*look,0,0);
  }
  // Carry the cut-side palm clear of the long bill, with the prop still
  // pivoting at the fingers rather than translating independently.
  double splay=pulse(t,0,4,16,21);
  turn(pose,side==0?RIGHT:LEFT,side==0?32:35,0,sign*34*splay,sign*20*splay);
  turn(pose,(side==0?SHEARS|(1L<<34):bits(37,42)|(1L<<48)),side==0?34:37,0,-sign*34*splay,-sign*20*splay);
  int head=27*12,hand=(side==0?34:37)*12;
  // Follow the moving palm, then the cutter. Remove the underlying
  // yaw/pitch before aiming, so a stooped landing still looks up.
  double dx=pose[hand+3]-pose[head+3],dz=pose[hand+11]-pose[head+11];
  double dy=pose[head+7]+.34-pose[hand+7];
  double yaw=Math.toDegrees(Math.atan2(pose[head+2],pose[head+10]));
  double pitch=Math.toDegrees(Math.asin(Math.clamp(-pose[head+6],-1.,1.)));
  double palmYaw=Math.clamp(Math.toDegrees(Math.atan2(dx,Math.max(dz,.2)))*.77,-41,41);
  double palmPitch=Math.clamp(Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz)))-16,4,26);
  double wantYaw=Math.clamp(-relativeYaw,-78,78);
  double wantPitch=Math.clamp(relativePitch,-23,48);
  double y=yaw+(palmYaw-yaw)*look+(wantYaw-yaw)*glare;
  double x=pitch+(palmPitch-pitch)*look+(wantPitch-pitch)*glare+6*clack;
  turn(pose,HEAD,27,0,-yaw,0);
  turn(pose,HEAD,27,x-pitch,0,0);
  turn(pose,HEAD,27,0,y,0);
  hinge(pose,HEAD,27,-sign*12*look+3*glare);
  double brow=phase2?-16*glare:12*look-9*glare;
  hinge(pose,1L<<28,28,brow);
  hinge(pose,1L<<29,29,-brow);
 }

 static void doll(int part,Rig rig,float[] pose,double recovery,boolean missed){
  double t=recovery;
  if(t<=0)return;
  if(part==0&&t<36&&missed){
   // Roll over the leading shoulder, coil, then rebound on the
   // original spring of the legs. Feet retain the exact Silk track.
   double tuck=pulse(t,4,13,14,22),roll=pulse(t,8,17,17,24);
   double spring=pulse(t,17,24,24,31),settle=pulse(t,24,30,30,36);
   long top=bits(2,6)|bits(10,13)|bits(17,20);
   turn(pose,top,2,23*tuck-9*spring+3*settle,-16*roll+6*spring,46*roll-13*spring+3*settle);
   turn(pose,bits(3,6),3,18*tuck-12*spring,-7*roll,5*roll);
   turn(pose,bits(10,13),10,-76*tuck-38*roll-16*spring,0,-22*roll-17*spring);
   turn(pose,bits(17,20),17,-41*tuck+17*roll-12*spring,0,24*roll+19*spring);
   turn(pose,1L<<4,4,22*roll-12*spring,0,12*roll);
   turn(pose,1L<<5,5,15*tuck-15*spring,0,-9*tuck);
  }
  if(part==1&&t<24){
   // Right mallet to the rim of the owl mask. The lids and the eyelet
   // share the tilt. The arm is keyed independently of the torso's rise.
   double reach=pulse(t,4,12,16,24),nudge=pulse(t,12,15,16,20);
   double askew=pulse(t,0,5,12,15);
   turn(pose,bits(4,6)|(1L<<14),4,-5*nudge,0,9*askew-2*nudge);
   setPitch(pose,10,-102-13*nudge,reach);
   setPitch(pose,11,-151-11*nudge,reach);
   setPitch(pose,12,-166-10*nudge,reach);
  }
 }
 private static void setPitch(float[] p,int bone,double goal,double weight){
  int i=bone*12;
  double pitch=Math.toDegrees(Math.atan2(p[i+9],p[i+5]));
  turn(p,bits(bone,13),bone,(goal-pitch)*weight,0,0);
 }
}
