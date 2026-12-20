package fw.theatre;

import net.minecraft.world.phys.Vec3;
import static fw.theatre.Acting.*;

/**
 * Client only. Rehearsal and recognition share one pose function so walking
 * in halfway through a stitch never cuts to a different authored key.
 * No mutable global state. The combat palette is the exit target, not a clock.
 */
final class Prelude {
 private Prelude() {}
 static final int SNAP=7, END=13, LOOP=64;
 // Positions relative to Theatre.ORIGIN, matching the first Duel.tick.
 private static final Vec3[] START={new Vec3(-3,0,-2.5),new Vec3(3,0,-2.5),new Vec3(.198,5,-4)};
 private static final float BIRD= Duel.face(1,.62);
 private static final long SCISSORS=bits(43,47), R=bits(32,34)|SCISSORS,
   L=bits(35,42)|(1L<<48), HEAD=bits(27,31);
 private static double wave(double t){return Math.sin(t*Math.TAU/LOOP);}
 private static double pulse(double t,double a,double b,double c,double d){
  return ease(t,a,b)*(1-ease(t,c,d));
 }
 // Two brisk stitches, a longer test pull, a rest. Offset echoes use
 // periodic time, not an absolute level time converted to float.
 private static double stitch(double t){
  t=t-LOOP*Math.floor(t/LOOP);
  return pulse(t,1,7,9,15)+pulse(t,16,21,24,30)+pulse(t,32,40,47,59);
 }

 static void prepare(ActorMotion m,double ticks){
  m.position=START[m.part];
  m.yaw=m.part==2?BIRD:0;
  m.facingRotation.rotationY(-m.yaw*(float)(Math.PI/180));
  m.age=ticks-LOOP*Math.floor(ticks/LOOP);
  pose(m,m.pose,m.age,0,0);
 }

 static void notice(ActorMotion m,double age,float relativeYaw){
  notice(m,age,relativeYaw,null);
 }
 static void notice(ActorMotion m,double age,float relativeYaw,ActorMotion last){
  if(age<0||age>=END)return;
  // Hold the viewer's last rehearsal beat, not the viewer's camera.
  // The cuttable knot starts exactly when this overlay reaches weight 0.
  pose(m,m.aux,last==null?0:last.age,age,relativeYaw);
  double cross=ease(age,m.part==2?8.5:9,END);
  if(cross==0)System.arraycopy(m.aux,0,m.pose,0,m.pose.length);
  else m.blend(m.aux,m.pose,(float)cross,m.pose,0);
 }

 private static void pose(ActorMotion m,float[] p,double beat,double age,float relativeYaw){
  // The neutral key is always copied. Never deform a shared baked row.
  System.arraycopy(m.rig.motions.get("idle")[0],0,p,0,p.length);
  if(m.part==2)bird(p,beat,age,relativeYaw,m.yaw);
  else if(m.part==0)jumper(p,beat,age);
  else warden(p,beat,age);
 }

 private static void bird(float[] p,double t,double age,float relativeYaw,float yaw){
  double sew=stitch(t), pull=stitch(t-1.6), test=pulse(t,32,40,47,59);
  double notice=ease(age,0,3.8), retract=ease(age,.25,6.2), mend=1-retract;
  double lift=pulse(age,6.3,9,9.5,12.7), aim=notice*(1-ease(age,9,13));
  // Face the stage while sewing. Start turning into the patrol after the snip.
  double unwind=yaw*(1-ease(age,6,12.5));
  double headTurn=(34+5*sew)*(1-notice)+
    Math.clamp(-ActorMotion.delta(relativeYaw+(float)unwind),-63,63)*aim;
  turn(p,HEAD,27,34+6*sew- (19+6*sew)*notice,headTurn,
      (5*wave(t)-6*pull)*(1-notice)-9*aim);
  turn(p,1L<<31,31,9*pulse(age,.5,2,4,6),0,0);
  turn(p,bits(18,23),18,2*wave(t-6),6*wave(t-4),0);

  // The shears' tips catch the short, modelled thread descending
  // from the spool. Roll the wrist back OUT through +Z to clear the
  // face before the big opening/closing silhouette on the right.
  double pitch=-(22+13*sew)*mend-17*retract-13*lift;
  double elbow=(38+25*sew)*mend;
  turn(p,R,32,pitch,0,0);
  turn(p,bits(33,34)|SCISSORS,33,0,elbow,0);
  turn(p,SCISSORS,34,0,-elbow,0);
  turn(p,SCISSORS,34,-pitch,0,50*mend-5*retract);
  turn(p,SCISSORS,34,0,162*mend,0);
  turn(p,R,32,0,0,(-12-12*lift)*retract);
  double opening=(-6-8*sew)*mend+13*retract
    -29*ease(age,5.55,SNAP)+16*ease(age,8.5,11.5);
  snip(p,opening);

  turn(p,L,35,(-12-9*pull)*mend-14*retract-17*lift,
    (-22+4*pull)*mend,20*test*mend+16*lift+7*retract);
  turn(p,bits(38,42),38,0,0,(-7*pull-9*test)*mend);
  turn(p,bits(1,48),0,0,unwind,0);
 }

 private static void jumper(float[] p,double t,double age){
  // Watch, check whether the bird noticed, then mimic the wrist a beat late.
  double peek=pulse(t,0,9,43,59), copy=stitch(t-5);
  double caught=ease(age,0,3), hide=1-caught;
  double yank=pulse(age,SNAP,9.25,9.6,12.9);
  turn(p,bits(3,6),3,-(24+14*peek)*hide-7*yank,
       55*peek*hide,(-9+16*copy)*hide+8*caught);
  turn(p,bits(10,13),10,-28*hide-18*yank,0,-(18+66*copy)*hide-12*yank);
  turn(p,bits(11,13),11,-25*copy*hide,0,18*copy*hide);
  turn(p,bits(17,20),17,-12*hide,0,(21+63*stitch(t-7))*hide+10*yank);
  turn(p,bits(18,20),18,-26*copy*hide,0,-11*copy*hide);
  turn(p,bits(7,9),7,-19*yank,0,0);
  turn(p,bits(15,16),15,27*yank,0,0);
  move(p,bits(1,20),0,.48*yank,0);
 }

 private static void warden(float[] p,double t,double age){
  // No voluntary movement. Only the repeated test pull on the brass eye
  // reaches the sleeping puppet, then the heavier body follows the snap.
  double tug=stitch(t-2.7)*(1-ease(age,1,6));
  double yank=pulse(age,SNAP,9.85,10,12.9), sag=1-ease(age,SNAP,9.7);
  turn(p,bits(4,6)|(1L<<14),4,25*sag-10*tug-10*yank,0,-10*sag+8*tug);
  turn(p,bits(10,13),10,-8*sag,0,-10*tug-24*yank);
  turn(p,bits(18,21),18,-8*sag,0,10*tug+24*yank);
  move(p,bits(1,21),0,.085*tug+.33*yank,0);
 }
}
