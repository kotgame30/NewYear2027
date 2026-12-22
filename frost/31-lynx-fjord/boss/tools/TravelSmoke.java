package fw.lynx;
public class TravelSmoke implements Pursuit.Step {
 // Stylised test of the agreed courtyard, stone bevel walls and three 1x1 lamp pedestals.
 static boolean walkable(double x,double z){
  for(int i=(int)Math.floor(x-.47);i<=x+.47;i++)
   for(int j=(int)Math.floor(z-.47);j<=z+.47;j++){
    if(!Arena.floor(i,j-96)||(j==5&&(i==4082||i==4128))||(j==32&&i==4105)||(j==-10&&(i==4102||i==4108))||((i==4080||i==4130)&&(j==0||j==24))||(i==4130&&j==12))return false;
   }
  return true;
 }
 double x,z;int cases,failures;
 public boolean move(double x,double z){
  if(!walkable(x,z+96))return false;
  this.x=x;this.z=z;return true;
 }
 void route(double fromX,double fromZ,double tx,double tz,double speed){
  cases++;x=fromX;z=fromZ;
  for(int i=0;i<600;i++){
   double oldX=x,oldZ=z;
   if(Pursuit.advance(x,z,tx,tz,speed,this)){
    assert Math.hypot(tx-x,tz-z)<.00001;
    return;
   }
   assert Math.hypot(oldX-x,oldZ-z)<=speed+.00001;
  }
  if(++failures<=8)System.out.println("stuck: "+fromX+","+fromZ+" -> "+tx+","+tz+" at "+x+","+z);
 }
 public static void main(String[] args){
  var sim=new TravelSmoke();
  for(int a=4078;a<=4132;a++)for(int b=-10;b<=34;b++){
   double x=a+.5,z=b+.5;
   if(!walkable(x,z))continue;
   sim.route(4105.5,-83.5,x,z-96,.245);
   sim.route(x,z-96,4105.5,-83.5,.135);
   sim.route(x,z-96,Arena.LEFT,Arena.VAULT_START,.255);
   sim.route(x,z-96,Arena.RIGHT,Arena.VAULT_START,.255);
   sim.route(x,z-96,Arena.SNAG_X,Arena.SNAG_Z,.255);
  }
  System.out.println("arithmetic navigation paths="+sim.cases+" failures="+sim.failures);
  assert sim.failures==0;
 }
}