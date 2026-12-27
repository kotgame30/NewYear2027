package fw.theatre;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/**
 * Render-thread state, shared by a body and either cord in any draw order.
 * A track holds no references to entities or levels. The clock is Minecraft
 * game ticks + partial tick. Never advance on another draw pass of a frame.
 */
final class ActorMotion {
 final Rig rig;
 final int part;
 final FlightWings wings;
 private double turnRate;
 final float[] pose,previous,aux;
 private final Matrix3f rotations=new Matrix3f();
 private final Quaternionf qa=new Quaternionf(),qb=new Quaternionf();
 final Quaternionf facingRotation=new Quaternionf();
 private final org.joml.Vector3f attachment=new org.joml.Vector3f();
 private double time=Double.NEGATIVE_INFINITY,packetAt,fadeAt,fadeFor,lastAge,goalAge;
 private double fromA,toA,fromB,toB,a,b;
 private float fromYaw,toYaw;
 private Vec3 raw,from,to;
 private int rawAge,rawA,rawB,impact,flags,fadeMask;
 private double stride,priorStride,load,priorLoad,walkAt=Double.NEGATIVE_INFINITY;
 private float rawYaw;
 private String clip;
 Vec3 position;
 float yaw;
 double age;
 int poseUpdates;
 final double[] metrics=new double[12];
 long serial;
 int observed;
 ActorMotion waitingPose;
 private float glanceYaw,glancePitch;
 private double gazeAt=Double.NEGATIVE_INFINITY;
 boolean fresh(double clock){return time!=clock;}
 void watch(double clock,Vec3 actor,float angle,Vec3 eye,boolean cutter){
  double dx=eye.x-actor.x, dz=eye.z-actor.z;
  double horizontal=Math.hypot(dx,dz);
  if(horizontal<.03)return;
  float rel=delta((float)Math.toDegrees(Math.atan2(-dx,dz))-angle);
  float down=(float)Math.toDegrees(Math.atan2(actor.y+2.25-eye.y,horizontal));
  boolean first=clock-gazeAt>3||clock<gazeAt;
  if(cutter){
   // A neck has stops. Keep the chosen shoulder directly behind the bird,
   // then travel through the front, never accumulating another full turn.
   if(!first&&Math.abs(rel)>155&&Math.abs(glanceYaw)>50)
    rel=Math.copySign(78f,glanceYaw);
   rel=Math.clamp(rel,-78,78);
  }
  if(first){glanceYaw=rel;glancePitch=down;}
  else {
   float limit=(float)(28*(clock-gazeAt));
   glanceYaw+=Math.clamp(cutter?rel-glanceYaw:delta(rel-glanceYaw),-limit,limit);
   glancePitch+=Math.clamp(down-glancePitch,-limit,limit);
  }
  gazeAt=clock;
 }

 ActorMotion(int part){
  this.part=part; wings=part==2?new FlightWings():null;
  rig=Rig.RIGS[part];
  int length=rig.name.length*12;
  pose=new float[length];
  previous=new float[length];
  aux=new float[length];
 }

 static float delta(float angle){
  return angle-360f*(float)Math.floor((angle+180f)/360f);
 }
 static double unit(double f){return Math.clamp(f,0,1);}
 static double mix(double x,double y,double t){return x+(y-x)*t;}
 private void advance(double now){
  double dt=Math.max(0,now-packetAt);
  double alpha=unit(dt);
  position=alpha>=1?to:from.lerp(to,alpha);
  // No +179 -> -179 long turns; a large route reversal takes several
  // frames, without delaying the world root or rotating a locked marker.
  yaw=(float)mix(fromYaw,toYaw,Math.min(alpha,dt*42/Math.max(1,Math.abs(toYaw-fromYaw))));
  age=mix(lastAge,goalAge,alpha);
  a=mix(fromA,toA,alpha);
  b=mix(fromB,toB,alpha);
 }

 void sample(double now,Vec3 incoming,float facing,String action,int tick,int hit,int state,int right,int left){
  if(now==time)return;
  boolean reset=raw==null||now<time||now-time>4||incoming.distanceToSqr(raw)>16;
  boolean changed=!action.equals(clip);
  if(!reset)advance(now);
  boolean received=reset||changed||tick!=rawAge||state!=flags||hit!=impact||facing!=rawYaw||
    right!=rawA||left!=rawB||!incoming.equals(raw);
  if(received){
   boolean contact=(state&4)!=0&&tick==hit;
   boolean landed=action.equals("stagger")&&tick==0;
   boolean exact=reset||contact||landed;
   boolean arms=part==2&&(Rig.ensemble(action,state)!=Rig.ensemble(clip==null?"":clip,flags)
    ||Math.abs(right-rawA)>4||Math.abs(left-rawB)>4);
   if(exact)fadeFor=0;
   else if(changed||arms){
    System.arraycopy(pose,0,previous,0,pose.length);
    fadeAt=now;
    fadeFor=action.equals("cut")?1.15:action.equals("attack")?1.6:2.35;
    fadeMask=changed?0:(1<<1)|(1<<2);
   }
   from=exact?incoming:position;
   to=incoming;
   fromYaw=exact?(reset?facing:yaw+delta(facing-yaw)):yaw;
   toYaw=fromYaw+delta(facing-fromYaw);
   // Ramp out the interpolation interval at the end of a committed
   // straight strike. Only continue a measured horizontal step, never a
   // turn, chase or idle; impact itself uses the actual snapshot exactly.
   int remaining=hit-tick;
   // After both cuts, drop is a committed landing with no damage flag.
   // Its final straight segment also needs to reach the mark by stagger/0.
   boolean committed=(state&2)!=0||(part==2&&action.equals("drop"));
   double lead=!changed&&committed&&remaining>=1&&remaining<=3?
     (4-remaining)/3.0:0;
   // Curved airborne approaches brake at the endpoint already. Applying
   // the straight sword predictor would overshoot a landing underneath a beam.
   if(part==2 && (action.equals("drop")||action.equals("dive")))lead=0;
   if(lead>0&&!exact&&tick==rawAge+1){
    double dx=incoming.x-raw.x,dz=incoming.z-raw.z;
    to=incoming.add(dx*lead,0,dz*lead);
   }
   lastAge=exact||changed?tick:age;
   goalAge=tick+lead;
   if(StageStride.active(part,action)){
    // Root and feet interpolate over exactly the same interval. A small
    // backstep reverses the gait without rotating away from the target.
    boolean resume=!reset&&(!changed||("idle".equals(clip)&&now-walkAt<4));
    if(!resume){stride=0;load=0;}
    priorStride=stride;priorLoad=load;
    double dx=incoming.x-from.x,dz=incoming.z-from.z;
    double ang=Math.toRadians(facing);
    double travel=Math.copySign(Math.hypot(dx,dz),dz*Math.cos(ang)-dx*Math.sin(ang));
    if(resume)stride+=travel;
    load=Math.clamp(load+(Math.abs(travel)>.005?.65:-.48),0,1);
    walkAt=now;
   }
   fromA=exact||Math.abs(right-rawA)>4?right:a;
   fromB=exact||Math.abs(left-rawB)>4?left:b;
   // The two hands are keyed independently on the ensemble timeline.
   toA=right;toB=left;
   if(part==2){
    if(right>=102&&right<105)toA+=(right-101)/3.;
    if(left>=164&&left<167)toB+=(left-163)/3.;
    if(right==105||left==167){if(right==105)fromA=right;if(left==167)fromB=left;}
   }
   if(part==2)turnRate=reset?0:turnRate*.56+.44*delta(facing-rawYaw);
   raw=incoming;rawYaw=facing;rawAge=tick;flags=state;clip=action;rawA=right;rawB=left;
   impact=hit;packetAt=now;
   advance(now);
  }
  // A fully fallen puppet may hold its final key for hundreds of frames.
  boolean held=!received&&time>=packetAt+1&&fadeFor==0;
  time=now;
  facingRotation.rotationY(-yaw*(float)(Math.PI/180));
  if(!held)palette();
 }

 private void palette(){
  float[][] rows=rig.motions.getOrDefault(Rig.track(part,clip),rig.motions.get("idle"));
  if(StageStride.active(part,clip)){
   StageStride step=StageStride.of(part);
   double fraction=unit(time-packetAt);
   sampleRows(step.pose,step.key(mix(priorStride,stride,fraction)),pose,0);
   double weight=mix(priorLoad,load,fraction);
   if(weight<1)blend(rig.motions.get("idle")[0],pose,(float)weight,pose,0);
  }else sampleRows(rows,Rig.frame(part,clip,age,impact,rows.length-1),pose,0);
  if(part==2&&clip.equals("defeat")){
   System.arraycopy(rig.motions.get("idle")[0],0,pose,0,pose.length);
   var arms=rig.motions.get("ensemble")[136];
   rig.sleeve(pose,1,arms);
   rig.sleeve(pose,2,arms);
   CurtainCall.pose(rig,pose,age);
  }else if(part==2){
   if(Rig.ensemble(clip,flags)){
    rows=rig.motions.get("ensemble");
    sampleRows(rows,2*a,aux,1<<1);
    rig.sleeve(pose,1,aux);
    sampleRows(rows,2*b,aux,1<<2);
    rig.sleeve(pose,2,aux);
   }
   // The feet run along the narrow beam. Twist only the torso toward
   // the stalls, carrying both hands, their grip and both cord sockets.
   if(clip.equals("beam")){
    long upper=Acting.bits(2,5)|Acting.bits(9,10)|Acting.bits(15,16)|Acting.bits(24,48);
    Acting.turn(pose,upper,2,0,31.8*Math.sin(Math.toRadians(yaw)),0);
   }
   float stroke=switch(clip){
    case "backhand" -> (float)(33+48*(1-unit(age/Math.max(1,impact))));
    case "thrust" -> (float)(33*unit((age-14)/9));
    case "slash" -> (float)(33-37*(1-unit(age/Math.max(1,impact))));
    default -> 0;
   };
   if(stroke!=0)rotateShears(stroke);
   wings.prepare(clip,age,impact,position.y-Math.floor(position.y),turnRate);
   if(wings.span>0){
    // Remove the authored vertical root jump from the vault: server position
    // now describes the complete arc. Keep leg tuck and bank around the chest.
    var body=Acting.bits(1,48);
    if(clip.equals("rise")||clip.equals("dive"))
     Acting.move(pose,body,0,-wings.span*Math.max(0,pose[rig.chest+7]-1.12),0);
    Acting.turn(pose,body,2,6*wings.span,0,wings.bank);
   }
  }
  // Overlay after sampling once, before crossfade, so body and cords share one time.
  // Never apply a recoil to an attack contact or to a gameplay anchor.
  double cueTime=rawAge+unit(time-packetAt);
  if((flags&StageCues.NOTICE)!=0)Prelude.notice(this,cueTime,glanceYaw,waitingPose);
  else if(part<2&&clip.equals("attack")&&rawAge>impact)
   Acting.doll(part,rig,pose,age-impact,(flags&StageCues.MISSED)!=0);
  else if(part==2&&clip.equals("stagger")&&(flags&StageCues.CUT_LOOK)!=0)
   Acting.bird(rig,pose,(flags&StageCues.LEFT)!=0?1:0,(flags&StageCues.ANGRY)!=0,cueTime,glanceYaw,glancePitch);
  if(fadeFor>0){
   double t=unit((time-fadeAt)/fadeFor);
   if(t>=1)fadeFor=0;
   else blend(previous,pose,(float)(t*t*(3-2*t)),pose,fadeMask);
  }
  Grip.align(part,pose);
  if(wings!=null)wings.pose(pose,rig.chest);
  poseUpdates++;
 }
 private void rotateShears(float stroke){
  double theta=Math.toRadians(stroke);
  float ca=(float)Math.cos(theta),sa=(float)Math.sin(theta);
  float ox=pose[12*rig.shoulder+3],oz=pose[12*rig.shoulder+11];
  for(int j=0;j<rig.arm.length;j++)if(rig.arm[j]==1){
   int i=j*12;
   for(int k=0;k<4;k++){
    float a=pose[i+k]-(k==3?ox:0),b=pose[i+k+8]-(k==3?oz:0);
    pose[i+k]=ca*a+sa*b+(k==3?ox:0);
    pose[i+k+8]=ca*b-sa*a+(k==3?oz:0);
   }
  }
 }

 private void sampleRows(float[][] rows,double frame,float[] dest,int mask){
  double t=Math.clamp(frame,0,rows.length-1);
  int i=(int)t;
  if(t==i)System.arraycopy(rows[i],0,dest,0,dest.length);
  else blend(rows[i],rows[i+1],(float)(t-i),dest,mask);
 }
 private Quaternionf read(float[] m,int o,Quaternionf q){
  return q.setFromNormalized(rotations.set(
    m[o],m[o+4],m[o+8],m[o+1],m[o+5],m[o+9],m[o+2],m[o+6],m[o+10]));
 }
 // Normalized shortest-arc rotation, linear translation. Elementwise matrix
 // lerp would collapse the shears and distort the normal during reversals.
 void blend(float[] u,float[] v,float f,float[] dest,int mask){
  for(int j=0;j<rig.name.length;j++){
   // Sleeve inputs need one arm and the chest only, never the other bones.
   if(mask!=0&&(mask&(1<<rig.arm[j]))==0&&!(dest==aux&&j*12==rig.chest))continue;
   int i=j*12;
   read(u,i,qa).nlerp(read(v,i,qb),f).get(rotations);
   dest[i]=rotations.m00();dest[i+1]=rotations.m10();dest[i+2]=rotations.m20();
   dest[i+4]=rotations.m01();dest[i+5]=rotations.m11();dest[i+6]=rotations.m21();
   dest[i+8]=rotations.m02();dest[i+9]=rotations.m12();dest[i+10]=rotations.m22();
   for(int k=i+3;k<=i+11;k+=4)dest[k]=u[k]+(v[k]-u[k])*f;
  }
 }
 int socketIndex(int side){return 12*(rig.eye>=0?rig.eye:side==0?rig.right:rig.left);}
 Vec3 socket(int side){
  int o=socketIndex(side);
  // Reuse exactly the float rotation passed to PoseStack even after multiple turns.
  facingRotation.transform(pose[o+3],pose[o+7],pose[o+11],attachment);
  return position.add(attachment.x,attachment.y,attachment.z);
 }
}
