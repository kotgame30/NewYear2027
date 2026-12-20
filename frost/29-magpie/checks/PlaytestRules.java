package fw.theatre;
public class PlaytestRules {
 public static void main(String[] args) {
  check(RagRules.choose(9,0,true,true)==RagRules.Attack.POUNCE);
  check(RagRules.STEP*6>1.7 && RagRules.CONTACT==12 && RagRules.LOCK<RagRules.CONTACT);
  check(RagRules.travelBudget(1.35)<.80 && RagRules.travelBudget(3.10)>1.70);
  check(RagRules.CLAW_DAMAGE==5f&&RagRules.POUNCE_DAMAGE==7.5f);
  check(ThreaderRules.DAMAGE==12.5f&&StageMobRules.HORN_DAMAGE==17.5f&&StageMobRules.SWEEP_DAMAGE==20);
  check(ThreaderRules.LOCK<ThreaderRules.CONTACT && ThreaderRules.CONTACT==13 && ThreaderRules.REACH==4.8);
  check(ThreaderRules.hit(0,0,4.7,0,1,4.8));
  check(!ThreaderRules.hit(.5,0,4.7,0,1,4.8)&&!ThreaderRules.hit(0,0,4.7,0,1,3));
  check(StageMobRules.HORN_LOCK==9&&StageMobRules.HORN_START==13&&StageMobRules.HORN_DONE==32);
  int tick=StageMobRules.HORN_START+1;
  check(StageMobRules.wave(.92,0,0,tick,true)&&!StageMobRules.wave(.92,0,0,tick,false));
  check(StageMobRules.SWEEP_HIT==14&&StageMobRules.SWEEP_LOCK<StageMobRules.SWEEP_HIT);
  check(StageMobRules.sweep(0,0,1.9,0,1,true)&&!StageMobRules.sweep(0,0,-1.9,0,1,true));
  check(StageMobRules.open(17)&&StageMobRules.open(25)&&!StageMobRules.open(26));
  System.out.println("Playtest rules: attack timings, range, dodge, obstruction, recovery OK");
 }
 static void check(boolean b){if(!b)throw new AssertionError();}
}
