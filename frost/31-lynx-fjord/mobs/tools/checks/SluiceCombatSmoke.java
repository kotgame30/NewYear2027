package fw.lynxlab;
import static fw.lynxlab.SluiceCombat.*;
public class SluiceCombatSmoke {
 static final Aim F=new Aim(0,1), R=new Aim(1,0);
 static Target target(double d,boolean clear){return new Target(3,0,0,d,clear,true);}
 static Input in(Target t,Aim a){return new Input(t,a,true,false);}
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void swipe(boolean blocked){
  var c=new SluiceCombat();var target=target(1.7,true);ok(c.tick(in(target,F)).attack()==Attack.SWIPE,"swipe select");
  int count=0;
  for(int i=1;i<=29;i++){
   var p=c.tick(in(i==11&&blocked?target(1.7,false):target,i==11?R:F));
   if(i==11)ok(p.frame()==37&&p.lockAim()&&p.aim().equals(F)&&p.movementScale()>0,"synced swipe");
   if(p.swipe()!=null){count++;ok(i==11&&p.swipe().rawHp()==5f,"single hit");}
   if(i>23)ok((p.attack()!=null)==(i==29),"swipe cadence");
  }
  ok(count==(blocked?0:1),"occlusion or one hit");
 }
 static void shot(Surface surface,boolean valid,boolean late,boolean reset){
  var c=new SluiceCombat();var target=target(4.4,true);ok(c.tick(in(target,F)).attack()==Attack.SPIT,"spit select");
  long id=0;int releases=0,opening=0;
  for(int i=1;i<=50;i++){
   var p=c.tick(in(i>=13?null:target,i>=13?R:F));
   if(p.shot()!=null){releases++;id=p.shot().sequence();ok(i==16&&p.frame()==51&&p.shot().aim().equals(F),"release sync and no tracking");}
   ok(p.swipe()==null,"no damage at release");
   if(p.spitOpening())opening++;
   if(i==(late?32:22)){
    if(reset)c.reset();
    ok(!c.resolve(id+1,Surface.FLOOR,null,true).floorIce(),"wrong projectile ignored");
    var hit=c.resolve(id,surface,9,valid);
    boolean body=surface==Surface.ENTITY&&valid&&!late&&!reset;
    ok((hit.strike()!=null)==body&&(!body||hit.strike().rawHp()==7.5f),"single direct impact");
    ok(hit.floorIce()==(surface==Surface.FLOOR&&valid&&!late&&!reset),"only valid floor creates ice");
    ok(!hit.contactFx(false)&&hit.contactFx(true)==body,"accepted damage gates impact");
    ok(c.resolve(id,surface,9,valid).strike()==null&&!c.resolve(id,surface,9,valid).floorIce(),"no duplicate");
   }
  }
  ok(releases==1&&(reset||opening>7),"one release and recovery gap");
 }
 public static void main(String[] args){
  swipe(false);swipe(true);
  for(double y:new double[]{-1,0,1})for(double d:new double[]{2.11,2.6,3.8,5.25}){
   var test=new SluiceCombat();
   for(int t=0;t<=16;t++){
    var goal=t<=10?new Target(3,0,y,d,true,true):new Target(3,d,-y,0,true,true);
    var pose=test.tick(in(goal,t<=10?F:R));
    ok(pose.lockAim()==(t>=11),"spit lock tick");
    if(t==16){
     var s=pose.shot();ok(s!=null&&s.aim().equals(F),"no late turn");
     double ticks=(d-MUZZLE_Z)/SHOT_SPEED;
     double height=MUZZLE_Y+s.verticalSpeed()*ticks-SHOT_GRAVITY*ticks*(ticks+1)/2;
     ok(height>y&&height<y+1.8,"trajectory through standing player");
     if(y<0)ok(height>.15,"clear the upper floor at a ledge");
     if(y==0)ok(MUZZLE_Y+s.verticalSpeed()*13-SHOT_GRAVITY*91<0,"miss reaches floor");
    }
   }
  }
  for(var s:Surface.values()){shot(s,true,false,false);shot(s,false,false,false);}
  shot(Surface.ENTITY,true,true,false);shot(Surface.FLOOR,true,false,true);
  var c=new SluiceCombat();c.tick(in(target(4.4,true),F));
  c.tick(new Input(target(4.4,true),F,true,true));
  for(int i=0;i<20;i++)ok(c.tick(in(target(4.4,true),F)).shot()==null,"stagger cancels windup");
  System.out.println("PASS: swipe/spit timing, locked direction, collision, dodge, obstruction, reset, no duplicate impact");
 }
}