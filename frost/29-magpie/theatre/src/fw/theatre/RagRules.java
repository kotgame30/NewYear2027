package fw.theatre;
final class RagRules {
 static final float CLAW_DAMAGE=2f*2.5f, POUNCE_DAMAGE=3f*2.5f;
 // Frames of the supplied 1.25 s source pose, played at 16 key intervals/s.
 static final int LOCK=5, CONTACT=12, DONE=20;
 // Two extra game ticks of visible compression after the aim has locked.
 // Only the crouch changes. Travel, impact pose and recovery retain the source cadence.
 static final int LOAD=2, IMPACT=CONTACT+LOAD;
 static int frame(int tick){
  return tick<=LOCK?tick:Math.max(LOCK+1,tick-LOAD);
 }
 static float pose(float tick){
  if(tick<=LOCK)return tick;
  float u=Math.min(1,(tick-LOCK)/(2+LOAD));
  return tick-LOAD*u*u*(3-2*u);
 }
 static final double STEP=.30, CLOSE=1.30, REACH=1.52, POUNCE_START=3.10;
 static final int CLAW_LOCK=3, CLAW_CONTACT=8, CLAW_DONE=16;
 enum Attack {NONE, CLAW, POUNCE}
 static Attack choose(double horizontalSquared,double dy,boolean ready,boolean seen){
  if(!ready||!seen||!Double.isFinite(horizontalSquared)||horizontalSquared<0||!(Math.abs(dy)<.8))return Attack.NONE;
  if(horizontalSquared<=CLOSE*CLOSE)return Attack.CLAW;
  return horizontalSquared<=POUNCE_START*POUNCE_START?Attack.POUNCE:Attack.NONE;
 }
 static boolean clawContact(int tick){return tick==CLAW_CONTACT;}
 static boolean attacking(String clip){return "claw".equals(clip)||"pounce".equals(clip);}
 static boolean clawHit(double x,double y,double z,double fx,double fz,boolean seen){
  if(!seen||Math.abs(y)>.82)return false;
  double d=x*x+z*z;
  if(d>REACH*REACH)return false;
  return d<.09||(x*fx+z*fz)>=Math.sqrt(d)*.52;
 }
 static double travelBudget(double distance){ return Math.max(0, Math.min(STEP*6,distance-.56)); }
 static boolean moves(int tick){return tick>=7&&tick<=CONTACT;}
 static boolean contact(int tick){return tick==CONTACT;}
 static boolean canHit(double x,double y,double z,double fx,double fz,boolean sight,boolean wall){
  if(!sight||wall||Math.abs(y)>.88)return false;
  double d=x*x+z*z;
  if(d>1.49*1.49)return false;
  if(d<.09)return true;
  return (x*fx+z*fz)>=Math.sqrt(d)*.62;
 }
}
