package trace;
import java.nio.file.*;
import java.util.*;
import static trace.Trace.Trail.Decision.*;

public final class TraceSmoke {
 static Trace.Trail walk(double px,double speed,boolean jump){
  var t=new Trace.Trail();
  var last=OUT;
  for(double z=-25;z<=-9;z+=speed){
   double h=jump&&z>=-18&&z<=-15?73.2:72;
   last=t.sample(px,h,z,true,true,h==72);
  }
  assert last==ADMITTED:px+" "+speed+" "+jump;
  return t;
 }
 static void rejected(boolean allowed,boolean ready){
  var t=new Trace.Trail();
  for(double z=-25;z<=-9;z+=.25)assert t.sample(249.5,72,z,allowed,ready,true)!=ADMITTED;
 }
 public static void main(String[] args)throws Exception{
  var controls=new HashMap<String,Trace.Hook>();int gates=0;
  Set<String> solids=new HashSet<>();
  for(String row:Files.readAllLines(Path.of(args[0]))){
   var h=Trace.Hook.read(row);
   if(h.button())controls.put(h.key(),h);
   if(!h.gate())continue;
   gates++;
   for(int a=-1;a<=1;a++)for(int dy=0;dy<3;dy++)
    assert solids.add(h.gateX(a)+","+(h.y()+dy)+","+h.gateZ(a));
  }
  assert solids.size()==9*gates;
  var flags=new HashMap<String,Integer>();
  var order=List.of("signal","handle","sluice","weight");
  for(int i=0;i<4;i++){
   for(int j=0;j<4;j++)assert controls.get(order.get(j)).enabled(flags)==(j<=i);
   assert !Trace.Trail.stage(flags);
   flags.put(order.get(i),i+1);
  }
  assert Trace.Trail.stage(flags);
  for(String key:order){
   var missing=new HashMap<>(flags);missing.remove(key);
   assert !Trace.Trail.stage(missing);
  }
  for(String latch:List.of("short","cellar")){
   var h=controls.get(latch);
   assert !h.fromRightSide(h.x()-.001)&&h.fromRightSide(h.x())&&h.fromRightSide(h.x()+1);
  }
  assert controls.values().stream().filter(Trace.Hook::lamp).count()==3;
  int passages=0;
  for(double px:new double[]{248.31,249.5,250.69})for(double speed:new double[]{.09,.22,.28,.36,.55,.91})
   for(boolean jump:new boolean[]{false,true}){
    var t=walk(px,speed,jump);
    assert t.sample(249.5,72,12.5,true,true,true)==ADMITTED;
    assert t.sample(227.5,73,15.5,true,true,true)==ADMITTED;
    assert t.sample(270.5,74.3,18.5,true,true,false)==ADMITTED;
    assert t.sample(222.5,72,12.5,true,true,true)==ADMITTED;
    assert t.sample(221.5,72,12.5,true,true,true)==OUT;
    assert t.sample(222.5,72,12.5,true,true,true)==EXIT;
    passages++;
   }
  rejected(false,true);rejected(true,false);
  var intruder=new Trace.Trail();
  assert intruder.sample(249.5,90,12.5,true,true,false)==OUT;
  assert intruder.sample(249.5,77,12.5,true,true,false)==EXIT;
  assert new Trace.Trail().sample(249.5,72,12.5,true,true,true)==EXIT;
  assert new Trace.Trail().sample(222,72,12.5,true,true,true)==EXIT;
  var teleport=new Trace.Trail();
  teleport.sample(249.5,72,-22,true,true,true);
  teleport.sample(249.5,72,-16,true,true,true);
  assert teleport.sample(249.5,72,-9,true,true,true)==EXIT;
  var under=new Trace.Trail();
  for(double z=-25;z<=-9;z+=.25)assert under.sample(249.5,z< -13?68:72,z,true,true,true)!=ADMITTED;
  var airborne=new Trace.Trail();
  for(double z=-25;z<=-9;z+=.25)assert airborne.sample(249.5,73,z,true,true,false)!=ADMITTED;
  var side=new Trace.Trail();
  for(double z=-25;z<=-9;z+=.25)assert side.sample(247.5,72,z,true,true,true)!=ADMITTED;
  var legit=walk(249.5,.25,false);
  assert legit.sample(249.5,72,12.5,true,true,true)==ADMITTED;
  assert new Trace.Trail().sample(249.5,72,12.5,true,true,true)==EXIT;
  assert legit.sample(249.5,72,12.5,true,true,true)==ADMITTED;
  System.out.printf("PASS: %d independent E1 passages and jumps; 4 locks, %d gates (%d contact cells), latches, E3, flight, teleport, relog and isolated visitors%n",passages,gates,solids.size());
 }
}