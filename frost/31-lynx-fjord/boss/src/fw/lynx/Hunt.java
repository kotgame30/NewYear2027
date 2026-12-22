package fw.lynx;
import net.minecraft.world.phys.Vec3;

final class Hunt {
 static final Vec3 GALLERY=new Vec3(4126.5,80,-85.5),TOWER=new Vec3(4122.5,91,-67.5);
 static final int CAST=9,HIT=14,LOCK=23,CROSS=44,LEAP=32;
 static final double WIDTH=1.08,RADIUS=2.65;
 static boolean active(String a){return switch(a){
  case "draw_ice","ascent","volley","toll","plunge","flurry","stalk","pounce","exhaust","relay"->true;
  default->false;};}
 static boolean flying(String a){return switch(a){case "ascent","plunge","flurry","relay"->true;default->false;};}
 static int phase(double hp){return hp<=.25?3:hp<=.5?2:hp<=.75?1:0;}
 static double wave(double t,int n){return (t-22-n*28)*1.12;}
 static Vec3 path(String a,Vec3 from,Vec3 to,double t){
  if(a.equals("pounce"))return from.lerp(to,Math.clamp(t/(CROSS-LOCK),0,1));
  if(!flying(a))return from;
  double u=Math.clamp((t-4)/(LEAP-4),0,1);
  double lift=(a.equals("flurry")?2.4:Math.abs(to.y-from.y)*.36+2.35);
  return from.lerp(to,u).add(0,4*u*(1-u)*lift,0);
 }
 static Vec3 bolt(Vec3 from,Vec3 to,double t,int lane){
  Vec3 line=to.subtract(from);
  Vec3 side=new Vec3(-line.z,0,line.x).normalize();
  double f=Math.clamp((t-CAST)/(HIT-CAST),0,1);
  double span=.65+.56*f;
  return from.add(0,1.67,0).lerp(to,f).add(side.scale(lane*span))
    .add(0,(lane==0?.58:-.37)*span,0);
 }
}
