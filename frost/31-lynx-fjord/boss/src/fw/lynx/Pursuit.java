package fw.lynx;

/** Fixed-speed approach. The world still vetoes every candidate position. */
final class Pursuit {
 interface Step { boolean move(double x,double z); }
 private static final double[] SLIDE={.78,1.58,2.1,-.78,-1.58,-2.1};
 private static final double[][] POSTS={{4082.5,-90.5},{4128.5,-90.5},{4105.5,-63.5},{4080.5,-95.5},{4080.5,-71.5},{4130.5,-95.5},{4130.5,-83.5},{4130.5,-71.5},{4102.5,-105.5},{4108.5,-105.5}};
 static boolean advance(double x,double z,double tx,double tz,double speed,Step step){
  double dx=tx-x,dz=tz-z,dist=Math.hypot(dx,dz);
  if(dist<.000001)return true;
  double scale=Math.min(1,speed/dist);
  dx*=scale;dz*=scale;
  if(step.move(x+dx,z+dz))return dist<=speed;
  // Follow a post edge towards the target's side, stable even when directly opposite.
  for(double[] post:POSTS){
   double px=post[0],pz=post[1],r=.97;
   if(Math.abs(x+dx-px)>r+.001||Math.abs(z+dz-pz)>r+.001)continue;
   if(Math.abs(x-px)>=r-.00001&&step.move(x,z+Math.copySign(speed,tz-pz)))return false;
   if(Math.abs(z-pz)>=r-.00001&&step.move(x+Math.copySign(speed,tx-px),z))return false;
  }
  for(double a:SLIDE){
   if(step.move(x+dx*Math.cos(a)+dz*Math.sin(a),z+dz*Math.cos(a)-dx*Math.sin(a)))break;
  }
  return false;
 }
}