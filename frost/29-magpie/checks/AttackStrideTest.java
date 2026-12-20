package fw.theatre;
public class AttackStrideTest {
 public static void main(String[] args){
  for(var m:AttackStrideRules.Move.values()){
   int l=7,h=14,end=30;
   var pre=AttackStrideRules.plan(m,3,l,h,end,2.6,0,1,0,1);
   if(Math.hypot(pre.x(),pre.z())<.035)throw new AssertionError(m+" windup froze");
   var dodge=AttackStrideRules.plan(m,10,l,h,end,1.4,2,1,0,1);
   if(dodge.z()!=0||dodge.x()<0||dodge.x()>m.locked)throw new AssertionError(m+" followed dodge");
   var behind=AttackStrideRules.plan(m,h,l,h,end,-1,1,1,0,1);
   if(behind.x()!=0||behind.z()!=0)throw new AssertionError(m+" hit backward");
   var near=AttackStrideRules.plan(m,h,l,h,end,.2,0,1,0,1);
   if(near.x()>0||near.x() < -m.locked||near.z()!=0)throw new AssertionError(m+" crossed player");
   var after=AttackStrideRules.plan(m,h+1,l,h,end,1.6,0,1,0,1);
   if(Math.abs(after.z())<.025)throw new AssertionError(m+" recovery froze");
  }
  System.out.println("ATTACK_STRIDE_PASS all five movement profiles: advancing, lateral dodge, no overrun, mobile recovery");
 }
}
