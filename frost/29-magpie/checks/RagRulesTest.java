package fw.theatre;
public class RagRulesTest {
 public static void main(String[] args) {
  int moves=0,n=0;
  for(int t=0;t<=RagRules.DONE;t++){if(RagRules.moves(t))moves++;if(RagRules.contact(t)){n++;if(t!=12)throw new AssertionError("contact frame");}}
  if(RagRules.STEP*moves<1.7||moves!=6||n!=1||RagRules.LOCK>=7)throw new AssertionError("timing");
  if(!RagRules.canHit(.1,0,1.2,0,1,true,false))throw new AssertionError("front");
  for(double[] d:new double[][]{{1.1,0,.1},{0,0,-1},{0,1.2,.3},{0,0,1.6}})if(RagRules.canHit(d[0],d[1],d[2],0,1,true,false))throw new AssertionError("dodge");
  if(RagRules.canHit(0,0,1,0,1,false,false)||RagRules.canHit(0,0,1,0,1,true,true))throw new AssertionError("wall");
  if(RagRules.choose(0,0,true,true)!=RagRules.Attack.CLAW||RagRules.choose(1.30*1.30,0,true,true)!=RagRules.Attack.CLAW)throw new AssertionError("close");
  if(RagRules.choose(1.31*1.31,0,true,true)!=RagRules.Attack.POUNCE||RagRules.choose(3.10*3.10,0,true,true)!=RagRules.Attack.POUNCE)throw new AssertionError("far");
  if(RagRules.choose(3.11*3.11,0,true,true)!=RagRules.Attack.NONE||RagRules.choose(1,.8,true,true)!=RagRules.Attack.NONE||RagRules.choose(1,0,false,true)!=RagRules.Attack.NONE||RagRules.choose(1,0,true,false)!=RagRules.Attack.NONE)throw new AssertionError("invalid");
  int c=0;for(int t=0;t<=RagRules.CLAW_DONE;t++)if(RagRules.clawContact(t)){c++;if(t!=8)throw new AssertionError("claw frame");}
  if(c!=1||RagRules.CLAW_LOCK>=8||!RagRules.clawHit(.2,0,1.4,0,1,true)||RagRules.clawHit(.2,0,-1.4,0,1,true)||RagRules.clawHit(.2,0,1.4,0,1,false)||RagRules.clawHit(0,0,1.53,0,1,true)||RagRules.clawHit(1.3,0,.1,0,1,true))throw new AssertionError("claw contact");
  System.out.println("RAGLING_RULES_PASS selection, facing, walls, and one timed contact per attack");
 }
}
