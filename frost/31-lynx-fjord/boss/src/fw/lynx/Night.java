package fw.lynx;

/** Common to the encounter, animation clock and telegraphs. +Z follows the locked ray. */
final class Night {
 // Reach of the leading lantern. Stop before the target on a direct attack,
 // preserving an uninterrupted path past the player when lured into a lamp.
 static final double TIP=1.48;
 static double stop(double range,double gap,boolean lamp){
  if(lamp||gap<4.02&&range>=gap+1.4)return range;
  return Math.max(0,Math.min(range,gap-1.40));
 }
 static final double MAX=7.2, HALF=1.02, RETURN=1.26, INNER=2.55, OUTER=5.75, SPIN=2.95;
 static final int RUN=15, BRAKE=26, ECHO=44, BELL=22, CORE=42, RIPOSTE=14;
 static boolean rush(String a){return "rush".equals(a)||"retrace".equals(a);}
 static boolean special(String a){return Hunt.active(a)||switch(a){case "rush","retrace","bell","brace","riposte","broken","bound"->true;default->false;};}
 static int end(String a){return switch(a){
  case "rush"->45;case "retrace"->63;case "bell"->64;case "brace"->38;
  case "riposte"->37;case "bound"->17;case "broken"->34;default->-1;};}
 static double back(double t){return -distance(t+12,5.6);}
 static double lift(double t){double u=Math.clamp((t-3)/11,0,1);return 3.2*u*(1-u);}
 static double distance(double t,double range){
  double u=Math.clamp((t-RUN)/(BRAKE-RUN),0,1);
  return range*u*u*(3-2*u);
 }
 // Keep the original acceleration after locking on. A collision shortens only the
 // remaining path, never past positions. The renderer and the return strike use it too.
 record Charge(double range,double limit) {
  double at(double tick){return Math.min(limit,distance(tick,range));}
  boolean stopped(){return limit<range;}
  boolean touches(int t,double x,double y,double z){
   return Math.abs(x)<=HALF&&y>=-.25&&y<=1.55&&z>=Math.max(0,at(t-1)-.38)&&z<=at(t)+TIP;
  }
  double contact(int t,double x,double y,double z){
   if(!touches(t,x,y,z))return limit;
   return Math.clamp(z-1.40,at(t-1),limit);
  }
  boolean live(double t){return !stopped()||distance(t-1,range)<limit;}
 }
 static String strike(String a,int t){
  if(rush(a)&&t>RUN&&t<=BRAKE)return "rush";
  if("retrace".equals(a)&&t==ECHO)return "echo";
  if("bell".equals(a))return t==BELL?"rim":t==CORE?"core":"";
  if("riposte".equals(a)&&t==RIPOSTE)return "spin";
  return "";
 }
 static boolean inside(String part,int t,double length,double x,double y,double z){
  if(y<-.25||y>1.55)return false;
  double r=Math.hypot(x,z);
  return switch(part){
   case "rush" -> new Charge(length,length).touches(t,x,y,z);
   case "echo" -> z>=0&&z<=length+TIP&&Math.abs(x)<=RETURN;
   case "rim" -> r>=INNER&&r<=OUTER;
   case "core" -> r<=INNER;
   case "spin" -> r<=SPIN;
   default -> false;};
 }
 static int damage(String part){return switch(part){case "rush"->12;case "echo"->9;case "rim"->10;case "core"->12;case "spin"->12;default->throw new IllegalArgumentException(part);};}
 static boolean guarding(String a,int t){return a.equals("brace")&&t>=5&&t<18;}
 static boolean open(String a,int t){
  return switch(a){
   case "exhaust"->t<29;case "brace"->t>=18&&t<36;case "broken"->t>=4&&t<31;
   case "bell"->t>=CORE+1&&t<60;case "riposte"->t>=RIPOSTE+2&&t<34;
   case "rush"->t>BRAKE&&t<42;case "retrace"->t>ECHO&&t<60;
   case "snag"->t>=11&&t<42;case "stun"->true;
   default->false;};
 }
 static boolean punish(String a,int t){return open(a,t)||(Combat.active(a)>0&&t>=Combat.off(a)&&t<Combat.end(a));}
 static final String[] KEYS={"left","rear","right"};
 static final double[] X={4082.5,4105.5,4128.5},Z={-90.5,-63.5,-90.5};
 static int lamp(double x,double z,double dx,double dz){
  for(int i=0;i<3;i++){
   double a=X[i]-x,b=Z[i]-z;
   if(a*dx+b*dz>0&&Math.hypot(a,b)<=1.96&&Math.abs(a*dz-b*dx)<1.02)return i;
  }
  return -1;
 }
}
