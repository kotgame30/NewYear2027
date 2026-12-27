package fw.theatre;
final class AttackStrideRules {
 enum Move {
  CLAW(.080,.075,.052,.85,.85), POUNCE(.063,0,.068,1.05,1.05),
  // Plant for the marked cut, cord and cone. Resume footwork on recovery.
  THREAD(.075,0,.064,2.1,1.2), HORN(.064,0,.069,2.2,1.3),
  CURTAIN(.106,0,.067,1.35,1.1);
  final double wind,locked,recovery,preferred,space;
  Move(double w,double l,double r,double p,double s){wind=w;locked=l;recovery=r;preferred=p;space=s;}
 }
 record Step(double x,double z){}
 static Step plan(Move m,int age,int lock,int hit,int end,double dx,double dz,double fx,double fz,int side){
  double d=Math.hypot(dx,dz);
  if(d<1e-4||age<1||age>=end)return new Step(0,0);
  if(age>lock&&age<=hit){
   if(m.locked==0)return new Step(0,0);
   double ahead=dx*fx+dz*fz;
   // Committed attacks never steer into the target's dodge.
   double step=ahead<=0?0:Math.min(m.locked,Math.max(-m.locked*.68,(ahead-m.space)*.34));
   return new Step(fx*step,fz*step);
  }
  double pace=age<=lock?m.wind:m.recovery;
  double fade=age<=lock?Math.min(1,.70+age*.12):Math.max(.5,Math.min(1,(end-age)*.18));
  double forward=Math.max(-.32,Math.min(.86,(d-m.preferred)*1.5));
  double lateral=Math.sqrt(1-forward*forward)*(side<0?-1:1);
  return new Step((dx*forward+dz*lateral)*pace*fade/d,(dz*forward-dx*lateral)*pace*fade/d);
 }
}
