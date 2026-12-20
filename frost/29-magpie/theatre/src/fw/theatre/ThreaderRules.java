package fw.theatre;
final class ThreaderRules {
 static final int LOCK=7,CONTACT=13,DONE=29;
 static final float DAMAGE=5f*2.5f;
 static final double REACH=4.8,HALF_WIDTH=.41,VERTICAL=.92;
 static boolean contact(int t){return t==CONTACT;}
 static boolean hit(double x,double y,double z,double fx,double fz,double clear){
  double forward=x*fx+z*fz,lateral=Math.abs(x*fz-z*fx);
  return forward>=.12&&forward<=Math.min(REACH,clear)&&lateral<=HALF_WIDTH&&Math.abs(y)<=VERTICAL;
 }
}