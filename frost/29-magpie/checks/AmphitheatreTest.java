package fw.theatre;

import java.util.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Headless deterministic integration. No Minecraft connection and no generated world. */
public final class AmphitheatreTest {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static final Duel.Board STALLS=new Duel.Board(){
  final Apron.Aisles aisles=new Apron.Aisles();
  public boolean guest(Duel.Target p){return Amphitheatre.inside(p.x(),Amphitheatre.deck(p.z()),p.z());}
  public double pursuitX(Duel.Target p,double x){return Apron.x(p,x);}
  public double pursuitZ(Duel.Target p,double z){return Apron.z(p,z);}
  public Duel.Cell bypass(double x,double z,double tx,double tz){return aisles.around(this,x,z,tx,tz);}
  public boolean clear(double x,double z){
   double a=Math.abs(x);
   return a<14 && z<35 && z>=-10 && !(a>2.5&&a<11.2&&z>=16&&z<=28);
  }
 };
 static void route(){
  int count=0;
  var grace=new Amphitheatre.Departure();
  var ai=new Duel();
  ai.phase2(true);
  for(double x:new double[]{0,-12,12,0})for(int sign:new int[]{-1,1}){
   for(int i=0;i<=180;i++){
    double z=sign<0?33-.2*i:-3+.2*i;
    double y=Apron.floor(x,z,.3);
    for(double hop:new double[]{0,1.25,2.2}){
     boolean active=Amphitheatre.inside(x,y+hop,z);
     check(active&&!grace.emptyForLongEnough(active),"lost row "+x+"/"+y+"/"+z);
    }
    ai.tick(List.of(new Duel.Target(1,x,z,0,.2*sign)),STALLS);
    check(ai.time()==count++&&ai.phase2(),"A-B-A reset");
    for(int k=0;k<2;k++)check(ai.doll(k).targetId()==1&&STALLS.clear(ai.doll(k).x(),ai.doll(k).z()),"frozen puppet");
   }
  }
  check(!Amphitheatre.inside(-22,13,26)&&!Amphitheatre.inside(18,0,0)&&
    !Amphitheatre.inside(0,34,11)&&!Amphitheatre.inside(-17,13,33),"neighbour incorrectly admitted");
  for(int missing:new int[]{1,13,29,30}){
   for(int n=1;n<=missing;n++)check(grace.emptyForLongEnough(false)==(n>=30),"exit grace");
   check(!grace.emptyForLongEnough(true),"return");
  }
  for(int side:new int[]{0,-12,12}){
   var d=new Duel();int alive=0;
   for(int n=0;n<440;n++)for(var h:d.tick(List.of(new Duel.Target(1,side,33,0,0)),STALLS)){
    check(h.doll()!=2,"bird projected a dive onto a row");alive|=1<<h.doll();
   }
   check(alive==3,"upper aisle not pressured by both at "+side+" hit mask "+alive);
  }
  System.out.println("PASS A-B-A, upper/lower, both stairs and centre, jumps, grace 30, upper pursuit 2/2; frames "+count);
 }
 static double peak,maxDelta,maxDrift,maxBank,maxSpread;
 static int flights,contacts,wing,unfold;
 static void observer(){
  Vec3 origin=new Vec3(1765.5,-31,-1660.5);
  var near=new ActorMotion(2);var far=new ActorMotion(2);
  var duel=new Duel();
  Vec3 old=null,prior=null;
  var p=List.of(new Duel.Target(7,-5,6,0,0));
  for(int t=0;t<310;t++){
   duel.tick(p,STALLS);
   var b=duel.boss();
   var pos=origin.add(b.x(),b.y(),b.z());
   if(old!=null)peak=Math.max(peak,pos.distanceTo(old));
   old=pos;
   if(b.clip().equals("rise")&&b.age()==0)flights++;
   if(b.contact())contacts++;
   int flags=b.contact()?4:b.warning()?2:0;
   for(int slice=0;slice<6;slice++){
    double clock=t+slice/6.;
    near.sample(clock,pos,b.yaw(),b.clip(),b.age(),b.impactTick(),flags,68,40);
    if(slice%2==0){
     far.sample(clock,pos,b.yaw(),b.clip(),b.age(),b.impactTick(),flags,68,40);
     maxDrift=Math.max(maxDrift,near.position.distanceTo(far.position));
     // World -> observer space -> world for two camera distances.
     for(Vec3 eye:new Vec3[]{origin.add(1,1.62,8),origin.add(-12,14.62,32)})
      check(near.position.subtract(eye).add(eye).distanceTo(near.position)<1e-8,"observer coordinates");
    }
    if(prior!=null)maxDelta=Math.max(maxDelta,near.position.distanceTo(prior));
    prior=near.position;
    if(b.contact())check(pos.distanceTo(near.position)<1.e-6&&near.wings.span==0,"contact");
    if(near.wings.span>.9)unfold++;
    maxBank=Math.max(maxBank,Math.abs(near.wings.bank));
    for(int k=0;k<6;k++){
     var m=near.wings.panel[k];
     check(Float.isFinite(m.m30())&&Math.abs(Math.abs(m.determinant())-1)<.00001,"rig distortion");
     if(k%3!=0){
      Vector3f hinge=k%3==1?new Vector3f(.59f,0,-.116f):new Vector3f(.469f,0,-.112f);
      near.wings.panel[k-1].transformPosition(hinge);
      check(hinge.distance(m.m30(),m.m31(),m.m32())<1.e-5,"loose hinge");
     }
     var tip=m.transformPosition(new Vector3f(1,0,0));
     maxSpread=Math.max(maxSpread,Math.abs(tip.x));
     wing++;
    }
   }
  }
  check(peak<2.1 && maxDelta<.4 && maxDrift<.00001 && flights>=2 && contacts>=2 && maxBank>2 && maxSpread>1.8 && unfold>50,
   "flight "+peak+" "+maxDelta+" "+maxDrift+" "+flights+" "+contacts+" "+maxBank+" "+maxSpread+" "+unfold);
  System.out.printf(Locale.ROOT,"PASS pose simulations 120/60 Hz, rises=%d contacts=%d wing checks=%d peak m/tick=%.4f visual m/frame=%.4f root drift=%.8f bank=%.2f spread=%.2f%n",flights,contacts,wing,peak,maxDelta,maxDrift,maxBank,maxSpread);
 }
 public static void main(String[] args){route();observer();}
}
