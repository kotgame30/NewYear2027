package fw.theatre;

import static fw.theatre.Acting.*;

/** Last bow. Sample a fresh idle[0] with both sleeves at ensemble[136]
 * before every call. All curves are absolute, including the final hold.
 * The entity anchor and the stock animation palettes remain untouched. */
final class CurtainCall {
 private CurtainCall() {}
 private static final long TOP=(1L<<2)|(1L<<10)|(1L<<16)|bits(24,48);
 private static final long RIGHT=bits(32,34)|bits(43,47), LEFT=bits(35,42)|(1L<<48);
 private static double crest(double t,double a,double b,double c){
  return ease(t,a,b)-ease(t,b,c);
 }
 private static void fold(float[] p,int hip,double thigh,double shin){
  turn(p,bits(hip,hip+2),hip,thigh,0,0);
  turn(p,bits(hip+1,hip+2),hip+1,shin-thigh,0,0);
  turn(p,1L<<(hip+2),hip+2,-shin,0,0);
 }
 private static void loosen(float[] p,long arm,int shoulder,double pitch,double roll){
  // The sleeve follows the shoulder but its weight hangs vertically.
  turn(p,arm,shoulder,0,0,-roll);
  turn(p,arm,shoulder,-pitch,0,0);
 }
 static void pose(Rig rig,float[] p,double t){
  if(t<=0)return;
  double recoil=crest(t,0,4,12),spread=crest(t,2,7,15);
  double knees=ease(t,5,16),land=crest(t,13,16,19),fan=crest(t,9,16,24);
  double bow=ease(t,13,26),settle=crest(t,21,26,30);

  // The neutral pose is symmetric. Solve the displacement of the ankle
  // once and carry the whole palette back onto both original footprints.
  int ankle=8*12;
  double y=p[ankle+7],z=p[ankle+11];
  double thigh=-60*knees-3*land,shin=86*knees+3*land;
  fold(p,6,thigh,shin);
  fold(p,12,thigh,shin);
  move(p,bits(1,rig.name.length-1),0,y-p[ankle+7],z-p[ankle+11]);
  // Front panels fold over the knees. The trailing panels fan out
  // behind the planted feet, with a delayed lift of the tail feathers.
  for(int lapel=9;lapel<=15;lapel+=6){
   int side=lapel==9?-1:1;
   turn(p,1L<<lapel,lapel,-49*knees-5*land,0,side*10*knees);
   turn(p,1L<<(lapel+2),lapel+2,49*knees+8*land+9*fan,0,side*20*knees);
  }
  turn(p,bits(18,23),18,11*fan+3*knees+3*land,-9*bow,0);

  // A last attempt to pull the strings, a catch on the knees, then
  // the head and bill follow the shoulders into the final bow.
  double pitch=-13*recoil+13*knees+7*land+49*bow+1.75*settle;
  double roll=6*recoil-6*bow;
  turn(p,TOP,2,pitch,0,roll);
  turn(p,1L<<10,10,-pitch*.76,0,0);
  turn(p,1L<<16,16,-pitch*.76,0,0);
  turn(p,bits(25,26),25,-pitch*.86+9*crest(t,16,23,29),0,0);
  turn(p,bits(27,31),27,-15*crest(t,1,6,11)+14*ease(t,9,17)+4*land+5*ease(t,19,29),
       15*crest(t,3,10,18)+9*bow,15*bow);
  turn(p,1L<<31,31,16*crest(t,0,5,12),0,0);
  turn(p,1L<<28,28,14*recoil-14*bow,0,0);
  turn(p,1L<<29,29,-14*recoil+14*bow,0,0);

  // The blades stay in the palm. The lower tip taps the floor at 26.
  loosen(p,RIGHT,32,pitch,roll);
  turn(p,RIGHT,32,-20*spread+3*bow,-15*spread,-16*spread);
  turn(p,RIGHT&~(1L<<32),33,11*bow,0,0);
  long grip=RIGHT&~bits(32,33);
  turn(p,grip,34,-11*bow,0,49.5*ease(t,10,26)+10*spread);
  turn(p,grip,34,-42*bow,0,0);

  // The spool sinks first. The loose thread swings out from the eyelet.
  loosen(p,LEFT,35,pitch,roll);
  turn(p,LEFT,35,-11*spread+19*bow,12*spread,22*spread-21*bow);
  turn(p,LEFT&~(1L<<35),36,73*ease(t,6,23),0,0);
  turn(p,LEFT&~bits(35,36),37,-92*ease(t,7,24),0,-20*bow);
  turn(p,bits(40,42),40,0,0,85*ease(t,9,26));
 }
}
