package fw.lynx;

/** E2. Coordinates of walkable cells, in the local test overworld. */
final class Arena {
 static final int X=4105,Y=72,Z=-84;
 static final double LEFT=4085.5,RIGHT=4125.5,VAULT_START=-85.75;
 static final double SNAG_X=4084.25,SNAG_Z=-90.5;
 static boolean floor(int x,int z){
  int dx=Math.abs(x-X),dz=Math.abs(z-Z);
  return dx<=27 && dz<=22 && dx+dz<=42;
 }
 static boolean eligible(boolean admitted,boolean alive,boolean survival,boolean overworld,
                         double x,double y,double z){
  return admitted && alive && survival && overworld && y>=Y-.25 && y<Y+6 &&
      floor((int)Math.floor(x),(int)Math.floor(z));
 }
 static String special(double x,double z,int snag,int leap){
  if(snag<=0&&Math.hypot(x-4082.5,z+90.5)<2.9)return "snag";
  if(leap<=0&&Math.hypot(x-LEFT,z-VAULT_START-Combat.LAND_Z)<2.35)return "A";
  if(leap<=0&&Math.hypot(x-RIGHT,z-VAULT_START-Combat.LAND_Z)<2.35)return "B";
  return "";
 }
 private Arena(){}
}