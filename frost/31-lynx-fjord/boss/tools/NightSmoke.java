package fw.lynx;
public class NightSmoke{
 public static void main(String[] args){
  int checks=0;
  for(double r=2.6;r<7.21;r+=.1){
   for(int f=0;f<=63;f++){
    double z=Night.distance(f,r);
    assert z>=0&&z<=r&&z>=Night.distance(f-1,r);
    if(f<=15)assert z==0;
    if(f>=26)assert z==r;
    assert !Night.inside("rush",f,r,1.03,0,z);
    assert !Night.inside("echo",f,r,1.27,0,z);
    checks++;
   }
  }
  assert Night.strike("bell",22).equals("rim")&&Night.strike("bell",42).equals("core");
  assert Night.inside("rim",22,0,3,0,0)&&!Night.inside("rim",22,0,2,0,0);
  assert Night.inside("core",42,0,2,0,0)&&!Night.inside("core",42,0,3,0,0);
  assert Night.strike("retrace",44).equals("echo")&&Night.strike("rush",44).isEmpty();
  assert Night.guarding("brace",5)&&!Night.guarding("brace",18)&&Night.open("brace",18);
  assert Night.inside("spin",14,0,-2,0,0)&&!Night.inside("spin",14,0,-3,0,0);
  for(int i=0;i<3;i++){
   assert Night.lamp(Night.X[i],Night.Z[i]-1.1,0,1)==i;
   assert Night.lamp(Night.X[i],Night.Z[i]-1.1,0,-1)==-1;
  }
  System.out.println("PASS "+checks+" motion samples, double bell, echo, guard, counter, 3 lamp normals");
 }
}
