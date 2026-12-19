package fw.lynx;

/** Distances in blocks. Times in game ticks from a locked origin and facing. */
final class Combat {
 static final double ARC_R=3.45, ARC_CORE=1.15, ARC_A=-1.24, ARC_B=1.48;
 static final double LANE_HALF=.80, LANE_END=3.85, LANE_SLOPE=.11;
 static final double LAND_R=2.15, LAND_Z=3.25;
 static int warn(String a){return switch(a){case "arc","pendulum" -> 1;case "vault" -> 5;default -> -1;};}
 static int active(String a){return switch(a){case "arc","pendulum" -> 12;case "vault" -> 27;default -> -1;};}
 static int off(String a){return switch(a){case "arc","pendulum" -> 16;case "vault" -> 31;default -> -1;};}
 static int end(String a){return switch(a){case "arc" -> 26;case "pendulum" -> 25;case "vault" -> 39;default -> -1;};}
 static int damage(String a){return switch(a){case "arc" -> 9;case "pendulum" -> 8;case "vault" -> 12;default -> throw new IllegalArgumentException(a);};}
 // Keep the original poses, beam sockets and contact frames. The wind-up,
 // impact and recovery are retimed independently on client and server.
 static double pose(String id,double t){
  if(active(id)<0)return t;
  double contact=switch(id){case "arc" -> 15.2;case "pendulum" -> 17.6;default -> 34.6;};
  double release=switch(id){case "arc" -> 19.6;case "pendulum" -> 22;default -> 38.4;};
  double finish=switch(id){case "arc" -> 36;case "pendulum" -> 37;default -> 50;};
  if(t<=active(id))return contact*t/active(id);
  if(t<=off(id))return contact+(release-contact)*(t-active(id))/(off(id)-active(id));
  return Math.min(finish,release+(finish-release)*(t-off(id))/(end(id)-off(id)));
 }
 static boolean inside(String id,double x,double y,double z){
  if(y<-.25||y>1.55)return false;
  return switch(id){
   case "arc" -> {double a=Math.atan2(x,z),r=Math.hypot(x,z);
    yield r<=ARC_CORE || (a>=ARC_A&&a<=ARC_B&&r<=ARC_R);}
   case "pendulum" -> z>=0&&z<=LANE_END&&Math.abs(x-LANE_SLOPE*z)<=LANE_HALF;
   case "vault" -> Math.hypot(x,z-LAND_Z)<=LAND_R;
   default -> false;
  };
 }
 static String special(double x,double z,int snag,int leap){
  if(snag<=0&&x<3&&z>=5&&z<=10)return "snag";
  if(leap<=0&&Math.hypot(x-8,z-4)<2.35)return "A";
  if(leap<=0&&Math.hypot(x-12,z-11)<2.35)return "B";
  return "";
 }
}
