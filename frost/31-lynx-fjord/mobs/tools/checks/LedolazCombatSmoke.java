package fw.lynxlab;
import static fw.lynxlab.LedolazCombat.*;
public final class LedolazCombatSmoke {
  static Aim A=new Aim(0,-1), TURNED=new Aim(0,1);
  static void check(boolean yes,String name){if(!yes) throw new AssertionError(name);}
  static Target t(int id,double x,double y,double z,boolean clear){return new Target(id,x,y,z,clear,true);}
  static Input on(Target t,Aim a){return new Input(t,a,true,false,true,0);}
  static void claw(Target candidate,boolean expect){
    LedolazCombat c=new LedolazCombat();Target first=t(8,0,0,-1.62,true);
    check(c.tick(on(first,A)).phase()==Phase.CLAW,"claw start");
    int hits=0;
    for(int i=1;i<=CLAW_TOTAL;i++){
      Output o=c.tick(on(i<CLAW_WINDUP?first:candidate,i>=CLAW_WINDUP-3?TURNED:A));
      check(o.moveScale()>0,"walk through swing");
      if(o.impact()!=null){hits++;check(i==11 && o.frame()==49 && o.impact().hp()==5 && !o.impact().contactFx(false),"aligned single impact");}
    }
    check(hits==(expect?1:0),"claw result");
    for(int i=1;i<CLAW_GAP;i++)check(c.tick(on(first,A)).phase()==Phase.FREE,"claw cooldown");
  }
  static void drop(Target atFloor,boolean expect){
    LedolazCombat c=new LedolazCombat();Target below=t(55,0,-4,-1,true);
    Input hang=new Input(below,A,false,true,true,0);
    Output o=c.tick(hang);check(o.phase()==Phase.HANG_CUE && o.frame()==0,"start from beam");
    for(int i=1;i<=DROP_CUE;i++){o=c.tick(hang);check(o.release()==(i==DROP_CUE),"single release with warning");}
    check(o.frame()==38,"release frame");
    for(int i=1;i<15;i++){o=c.tick(new Input(atFloor,A,false,false,true,i/15.0));check(o.impact()==null && o.frame()<111 && !o.floorEffects(),"no damage or spray in air");}
    o=c.tick(new Input(atFloor,A,true,false,true,1));
    check(o.frame()==111 && o.floorEffects() && (o.impact()!=null)==expect,"landing separate from hit");
    if(expect)check(o.impact().hp()==7.5f && o.impact().contactFx(true),"ambush damage");
    for(int i=1;i<=LAND_RECOVERY;i++){o=c.tick(on(atFloor,A));check(o.impact()==null && !o.floorEffects(),"no duplicate land");}
  }
  public static void main(String[] args){
    claw(t(8,0,0,-2.14,true),true); claw(t(8,0,0,-2.4,true),false);
    claw(t(8,0,0,-1.4,false),false);claw(t(9,0,0,-1.4,true),false);claw(t(8,0,0,1.4,true),false);
    drop(t(55,0,0,-1.24,true),true);drop(t(55,0,0,-1.85,true),false);
    drop(t(55,0,0,-1.24,false),false);drop(t(9,0,0,-1.24,true),false);
    LedolazCombat c=new LedolazCombat(); Target t=t(55,0,-4,0,true);
    check(c.tick(new Input(t,A,false,true,true,0)).phase()==Phase.HANG_CUE,"hang start");
    check(c.tick(new Input(t,A,false,true,false,0)).phase()==Phase.FREE,"abort if obstruction");
    c=new LedolazCombat();c.tick(new Input(t,A,false,true,true,0));
    for(int i=0;i<DROP_CUE;i++)c.tick(new Input(t,A,false,true,true,0));
    for(int i=0;i<DROP_TIMEOUT;i++){Output o=c.tick(on(t,A));check(o.impact()==null && !o.floorEffects(),"never fabricate landing");}
    System.out.println("PASS: claw at VFX frame 49, landing at frame 111; damage, miss, line of sight, facing, terrain cue, cooldown, obstruction, and single impact.");
  }
}
