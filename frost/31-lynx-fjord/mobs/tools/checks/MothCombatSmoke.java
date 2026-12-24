package fw.lynxlab;
import static fw.lynxlab.MothCombat.*;
public class MothCombatSmoke {
 static final Aim F=new Aim(0,1),R=new Aim(1,0);
 static Input in(Move m,Aim aim){return new Input(m,aim,true,false);}
 static void ok(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  var c=new MothCombat();long id=0;
  for(int t=0;t<=50;t++){
   var o=c.tick(in(Move.POLLEN,t<12?F:R));
   if(t==16){id=o.launchVolley();ok(id!=0&&o.frame()==48&&o.aim().equals(F)&&o.locked());}
   else ok(o.launchVolley()==0);
   if(t==22){
    ok(c.collide(id,0,null,false)==null);
    ok(c.collide(id,0,3,true)==null);
    var h=c.collide(id,1,3,true);ok(h.rawHp()==5&&h.slow()==.2&&h.slowTicks()==30);
    ok(c.collide(id,2,3,true)==null);
    ok(c.collide(id,3,4,true).target()==4);
   }
   if(t==29)ok(c.collide(id,4,5,true)==null);
   if(t>40&&t<50)ok(o.clip()==null);
   if(t==50)ok(o.clip().equals("pollen")&&o.frame()==0);
  }
  c.reset();long veil=0;
  for(int t=0;t<=VEIL_CLEAR+1;t++){
   var o=c.tick(in(Move.VEIL,F));
   ok(o.launchVolley()==0);
   if(t==18)ok(o.fxFrame()==58);
   if(t==20){veil=o.plantVeil();ok(veil!=0&&o.fxFrame()==65);}
   else ok(o.plantVeil()==0);
   if(t==51)ok(o.fxFrame()==158);
   if(t==VEIL_CLEAR)ok(o.clearVeil()==veil);
   else ok(o.clearVeil()==0);
  }
  ok(VEIL_LIFE==60&&inCurtain(.45,2.77,1.10,5.6));
  ok(!inCurtain(.51,0,0,5.6)&&!inCurtain(0,1.3,0,2.4)&&!inCurtain(0,0,1.2,5.6));
  ok(c.reset()==0);c.tick(in(Move.POLLEN,F));
  c.tick(new Input(Move.POLLEN,F,true,true));
  for(int t=2;t<50;t++)ok(c.tick(in(Move.POLLEN,F)).launchVolley()==0);
  System.out.println("PASS: volley cues, per-target cap, walls/expiry, fixed veil timing, cooldown, interruption");
 }
}
