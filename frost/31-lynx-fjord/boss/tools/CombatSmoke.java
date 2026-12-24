package fw.lynx;
public class CombatSmoke {
 static boolean allowed(double x,double y,double z){ return Arena.eligible(true,true,true,true,x,y,z-96); }
 public static void main(String[] args) throws Exception {
  int cells=0;
  for(int x=4075;x<=4135;x++) for(int z=-13;z<=37;z++){
   boolean in=x>=4078&&x<=4132&&z>=-10&&z<=34&&Math.abs(x-4105)+Math.abs(z-12)<=42;
   if(in)cells++;
   for(double dx:new double[]{.001,.5,.999})for(double dz:new double[]{.001,.5,.999})
   for(double h:new double[]{72,73,74.25,76.5}){
    assert allowed(x+dx,h,z+dz)==in;
    assert !Arena.eligible(false,true,true,true,x+dx,h,z+dz-96);
    assert !Arena.eligible(true,false,true,true,x+dx,h,z+dz-96);
    assert !Arena.eligible(true,true,false,true,x+dx,h,z+dz-96);
    assert !Arena.eligible(true,true,true,false,x+dx,h,z+dz-96);
   }
  }
  assert !allowed(4105.5,72,-10.1)&&!allowed(4077.6,72,12.5);
  assert !allowed(4105.5,78,12.5)&&!allowed(4105.5,70,12.5);
  assert Arena.special(4082.5,-90.5,0,0).equals("snag");
  assert Arena.special(4082.5,-90.5,1,0).isEmpty();
  assert Arena.special(4085.5,-82.5,0,0).equals("A");
  assert Arena.special(4125.5,-82.5,0,0).equals("B");
  assert Arena.special(4125.5,-82.5,0,1).isEmpty();
  assert Combat.inside("arc",0,0,-1.15)&&!Combat.inside("arc",0,0,-1.16);
  assert Combat.inside("arc",0,0,3.45)&&!Combat.inside("arc",0,0,3.46);
  assert Combat.inside("pendulum",.4,0,3.85)&&!Combat.inside("pendulum",.4,0,3.86);
  assert Combat.inside("vault",2.15,0,3.25)&&!Combat.inside("vault",2.16,0,3.25);
  int i=0;
  for(String kind:new String[]{"arc","pendulum","vault"}){
   assert Combat.damage(kind)==new int[]{11,10,13}[i];
   assert Combat.active(kind)==new int[]{12,12,27}[i];
   assert Combat.off(kind)==new int[]{16,16,31}[i];
   assert Combat.end(kind)==new int[]{26,25,39}[i];
   assert Math.abs(Combat.pose(kind,Combat.active(kind))-new double[]{15.2,17.6,34.6}[i])<1.0e-12;
   i++;
  }
  System.out.println("PASS: E2 "+cells+" walkable cells at 4 heights, corners/edges/roofs, admission, 3 sockets, original 3 attacks");
 }
}