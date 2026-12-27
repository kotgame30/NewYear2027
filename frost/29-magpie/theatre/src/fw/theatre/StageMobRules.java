package fw.theatre;
final class StageMobRules {
 static final int HORN_LOCK=9,HORN_CUE=5,HORN_START=13,HORN_DONE=32,SWEEP_LOCK=5,SWEEP_HIT=14,OPEN_START=17,OPEN_END=25,SWEEP_DONE=31;
 static final float HORN_DAMAGE=7f*2.5f,SWEEP_DAMAGE=8f*2.5f;
 static final double STEP=.57,HORN_REACH=4.35,SWEEP_REACH=1.98;
 static double width(double forward){return .27+Math.max(0,forward)*.26;}
 static boolean wave(double f,double side,double height,int age,boolean clear){
  int t=age-HORN_START;
  if(!clear||t<0||f<.04||f>HORN_REACH||Math.abs(side)>width(f)||Math.abs(height)>1.0)return false;
  double front=Math.min(HORN_REACH,(t+1)*STEP),back=Math.max(0,t*STEP-.27);
  return f>=back&&f<=front;
 }
 static boolean sweep(double x,double y,double z,double fx,double fz,boolean seen){
  if(!seen||Math.abs(y)>.95)return false;
  double d=x*x+z*z;
  return d<=SWEEP_REACH*SWEEP_REACH&&(d<.07||(fx*x+fz*z)>=Math.sqrt(d)*.46);
 }
 static boolean open(int t){return t>=OPEN_START&&t<=OPEN_END;}
}