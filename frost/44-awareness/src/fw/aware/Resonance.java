package fw.aware;

import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.aware.SteelPaint.*;
import static fw.aware.SpellScene.*;
import static fw.aware.SpellScene.TAU;

/** Art for the fifteen pair resolutions. Long-lived signs and charges come from
 * the server. Footfalls are client-only and are never tracks for a pursuit. */
final class Resonance {
 private static final Vec3 Z=new Vec3(0,0,1);
 private final SpellScene scene;
 private final SteelPaint b;
 Resonance(SpellScene scene){this.scene=scene;b=scene.b;}

 private void twig(Vec3 c,Vec3 axis,Vec3 cross,double length,double fraction,int color,double power){
  Vec3 end=c.add(axis.scale(length*fraction));
  b.line(c,end,length*.027,length*.009,color,power,.85*power);
  if(fraction<.45)return;
  for(int j=0;j<2;j++){
   double d=.44+j*.24;if(d>=fraction)break;
   var fork=c.add(axis.scale(length*d));
   for(int sign:new int[]{-1,1}){
    var tip=fork.add(axis.add(cross.scale(1.11*sign)).scale(length*min(fraction-d,.18-.039*j)));
    b.line(fork,tip,length*.018,length*.006,color,power,.66*power);
   }
  }
  b.star(end,.067*length,color,power,.3);
 }
 void flake(Vec3 c,Vec3 x,Vec3 y,double size,double t,boolean gold,double a){
  int light=gold?CORE[5]:CORE[0],rim=gold?GOLD:RIM[0];
  double f=out(t*.092);
  b.flash(c,.93*size,rim,.56*a);
  for(int j=0;j<6;j++){
   double angle=TAU*j/6.;
   var axis=x.scale(cos(angle)).add(y.scale(sin(angle)));
   var cross=x.scale(-sin(angle)).add(y.scale(cos(angle)));
   twig(c,axis,cross,size,f,light,a);
  }
  scene.band(c,x,y,.39*size*f,.016*size,0,TAU,24,light,rim,.89*a);
  b.star(c,.23*size,WHITE,a,.4+t*.04);
 }
 void furnace(Vec3 at,double age,double a){
  for(int j=0;j<3;j++){
   double angle=TAU*j/3.+.24;
   var p=at.add(flat(angle).scale(.76));
   scene.band(at,X,Z,.76,.024,angle-.59,1.18,13,CORE[3],RIM[3],a);
   b.flash(p.add(0,.1,0),.32,RIM[3],.65*a);
   b.facet(p.add(0,.09,0),Y.scale(.19+.046*sin(age*.36+j)),.064,CORE[3],RIM[3],a);
   b.star(p,.123,CORE[3],.78*a,age*.07);
  }
 }
 void bud(Vec3 center,int count,double scale,double age,double power){
  for(int j=0;j<count;j++){
   var stem=center.add(b.right.scale((j==0?-1:1)*.39*scale)).add(b.up.scale((.32+sin(age*.16+j)*.032)*scale));
   b.flash(stem,scale*.26,RIM[5],.53*power);
   for(int k=-1;k<=1;k++){
    var dir=b.up.add(b.right.scale(k*.86)).normalize();
    b.facet(stem.add(dir.scale(.045*scale)),dir.scale(scale*(k==0?.24:.18)),.053*scale,k==0?CORE[5]:JADE,k==0?GOLD:GREEN,power);
   }
   b.star(stem,.083*scale,WHITE,power,age*.03);
  }
 }
 void lunar(Vec3 p,double size,double age,double a){
  // Waxing crescent. Construct both rims instead of drawing a second opaque disk.
  var x=b.right;var y=b.up;
  for(int j=0;j<22;j++){
   double r=1.1+4.*j/22,q=1.1+4.*(j+1)/22;
   Vec3 v=orbit(p,x,y,r,size),w=orbit(p,x,y,q,size);
   var shift=x.scale(size*.68);
   Vec3 u=v.add(shift.scale(sin(PI*j/22.))),t=w.add(shift.scale(sin(PI*(j+1)/22.)));
   b.quad(v,w,t,u,tint(0x291543,.96*a),tint(0x291543,.96*a),tint(0x994ff2,.76*a),tint(0x994ff2,.76*a));
   b.line(v,w,.046*size,.046*size,CORE[5],a,a);
  }
  b.flash(p,size*1.41,RIM[4],.33*a);
  b.star(p.add(x.scale(size*.44)).add(y.scale(.24*size)),size*(.32+.061*cos(age*.17)),GOLD,a,age*.037);
 }
 void ember(Vec3 at,Vec3 f,double age,double life){
  var x=f.cross(Y);
  double q=life*(1-ease((age-2)/11));
  var c=at.add(0,.025,0);
  b.flash(c,.178,RIM[3],.44*q);
  pad(c,f,x,.052,.054,q);
  for(int i=-1;i<=1;i++)pad(c.add(f.scale(i==0?.091:.073)).add(x.scale(.051*i)),f,x,.031,.019,q);
  if(age<7)b.facet(c.add(0,.016+age*.022,0),Y.scale(.069),.014,CORE[3],RIM[3],q);
 }
 private void pad(Vec3 p,Vec3 f,Vec3 x,double length,double width,double a){
  var dx=x.scale(width);var dz=f.scale(length);
  b.quad(p.add(dz),p.add(dx),p.subtract(dz),p.subtract(dx),tint(CORE[3],a),tint(COPPER,a),tint(RIM[3],a),tint(COPPER,a));
 }
 void familiar(int gift,Vec3 center,Vec3 direction,double age,double life){
  var side=direction.cross(Y);
  switch(gift){
   case 2 -> {
    for(int j=-1;j<=1;j+=2){
     double a=age*.36+PI*(j+1)*.5;
     var tip=center.add(direction.scale(.77)).add(side.scale(.094*j)).add(0,.16+.026*sin(a),0);
     b.facet(tip,Y.scale(-.161),.038,WHITE,BLUE,life);
     b.star(tip,.082+.046*sin(a),CORE[0],life,.33+a*.32);
    }
   }
   case 6 -> {
    for(int j=0;j<4;j++){
     double f=(age*.053+j*.25)%1,amount=sin(f*PI)*life;
     var p=center.add(direction.scale(.48-.94*f)).add(0,.455+.033*sin(6.28*f)-f*.14,0);
     Vec3 u=direction.scale(.096),v=side.scale(.039).add(0,.098,0);
     for(int sign:new int[]{1,-1}){
      var corner=p.add(v.scale(sign));
      b.line(p.add(u),corner,.014,.017,IVORY,amount,amount);
      b.line(corner,p.subtract(u),.017,.013,GOLD,amount,amount);
     }
     b.line(p.subtract(v),p.add(v),.009,.008,VIOLET,.74*amount,.74*amount);
     b.star(p,.034,IVORY,amount,age*.03);
    }
   }
   case 10 -> {
    for(int j=0;j<5;j++){
     double t=(age*.078+j*.2)%1,k=sin(t*PI)*life;
     var p=center.add(direction.scale(.16-.88*t)).add(side.scale(.086*sin(j*4.+t*9))).add(0,.22+.38*t,0);
     b.flash(p,.21,RIM[3],.31*k);b.facet(p,Y.scale(.19),.042,CORE[3],RIM[3],k);
    }
   }
   case 11 -> {
    var p=center.add(0,.19,0).add(direction.scale(.22));
    scene.band(p,side,Y,.21+.026*sin(age*.25),.018,age*.066,TAU,20,CORE[4],RIM[4],life);
    b.flash(p,.24,RIM[4],.51*life);
   }
   case 12 -> flower(center.add(0,.55+.048*sin(age*.21),0),.129,age*.07,life);
  }
 }
 void flower(Vec3 p,double size,double angle,double power){
  for(int j=0;j<5;j++){
   double a=angle+j*TAU/5.;
   var dir=b.right.scale(cos(a)).add(b.up.scale(sin(a)));
   b.facet(p.add(dir.scale(.55*size)),dir.scale(1.08*size),.28*size,IVORY,GOLD,power);
  }
  b.star(p,.55*size,WHITE,power,angle);
 }
 void burst(int key,Vec3 source,Vec3 at,double size,double age,double f,double power){
  if(power<.008||key<1||key>15)return;
  var x=b.right;var y=b.up;
  var side=side(source.subtract(at));
  int color=light(Weave.first[key]),edge=rim(Weave.second[key]);
  double t=out(f),s=size;
  switch(key){
   case 1 -> {
    // Radial frost runs along the existing rune instead of stamping a second seal.
    for(int i=0;i<6;i++){
     double phi=i*TAU/6;
     var dir=flat(phi);
     var p=at.add(dir.scale(.26+.68*t)).add(0,.09+.21*t*t,0);
     b.facet(p,dir.add(0,.46,0).scale(.26-.09*t),.035,WHITE,BLUE,power);
     b.star(p,.096,CORE[0],power,phi);
    }
   }
   case 2 -> {
    for(int k:new int[]{-1,1}){
     var p=at.add(x.scale(s*(.19+.45*t)*k)).add(y.scale(.12*s*cos(PI*f)));
     var dir=y.add(x.scale(k*.38));
     b.facet(p,dir.scale(-.52*s),.125*s,WHITE,BLUE,power);
     b.plume(p,dir.reverse(),age-5,203+k,7,.54,color,RIM[0],true);
    }
   }
   case 3 -> {
    var from=source.lerp(at,.065);var to=source.lerp(at,.94);
    double arch=min(.88,.19+.12*from.distanceTo(to));
    for(int j=0;j<22;j++){
     double u=(j+.44)/22,swirl=age*.17+u*12,k=power*sin(PI*u),drift=.06+.145*noise(4*j);
     var p=from.lerp(to,u).add(side.scale(drift*cos(swirl))).add(0,.04+arch*sin(PI*u)+.31*f+drift*sin(swirl),0);
     b.flash(p,.175+.13*t+.09*noise(j),j%2==0?WHITE:0x9bd5ea,.33*k);
     if(j%4==0)b.star(p,.056,IVORY,.8*k,swirl);
    }
    for(int j=0;j<3;j++){
     double phase=j*TAU/3+age*.18;
     b.cut(u->from.lerp(to,u).add(0,.06+arch*sin(PI*u)+.26*f+.10*sin(phase+u*10),0)
       .add(side.scale(.17*cos(phase+u*10))),sat(f*f-.04),sat(.23+2.55*f),.034,
       j==1?IVORY:CORE[0],j==1?COPPER:0x6ab8d2,power*.76,20);
    }
   }
   case 4 -> {
    var root=at.add(y.scale(.72*s));
    for(int j=0;j<8;j++){
     var next=root.add(y.scale(-.19*s)).add(x.scale((j%2==0?1:-1)*(.11+.12*noise(j))*s));
     if(j<t*8){
      b.line(root,next,.026*s,.012*s,CORE[0],power,power);
      if(j%2==0)b.line(next,next.add(x.scale(-.24*s)).add(y.scale(-.16*s)),.012*s,0,WHITE,power,.33*power);
      b.flash(next,.17*s,RIM[0],power*.69);
     }
     root=next;
    }
   }
   case 5 -> {
    Vec3 point=at.add(0,1.24,0);
    for(int j=0;j<8;j++){
     double angle=j*TAU/8,life=sin(PI*f)*power;
     var p=orbit(point,x,y,angle,.59+.45*t);
     b.facet(p,p.subtract(point).normalize().scale(.24),.036,WHITE,GOLD,life);
    }
   }
   case 6 -> {
    for(int i=0;i<5;i++){
     double a=i*TAU/5+f*2.7;
     var point=orbit(at,x,y,a,(.95-.52*t)*s);
     b.facet(point,point.subtract(at).normalize().scale(.27*s),.062*s,CORE[1],RIM[1],power);
    }
   }
   case 7 -> {
    for(int i=0;i<3;i++)b.plume(at.add(flat(TAU*i/3+.24).scale(.76)),Y,age-i*1.6,121+i,7,.6,CORE[3],RIM[3],false);
   }
   case 8,14 -> {
    Vec3 start=key==8?at:source,end=key==8?source:at;
    for(int j=0;j<3;j++){
     double phase=j*TAU/3.,v=sat((f-j*.065)*1.21),a=power*sin(PI*v);
     Vec3 point=orbit(start.lerp(end,ease(v)),side,Y,phase+v*5,.44*sin(PI*v));
     int bright=key==8?CORE[4]:v<.48?CORE[3]:IVORY,base=key==8?RIM[4]:v<.48?RIM[3]:GOLD;
     b.cut(u->orbit(start.lerp(end,ease(u)),side,Y,phase+u*5,.44*sin(PI*u)),max(0,v-.22),v,.025,bright,base,a,12);
     b.flash(point,.19,base,.53*a);b.star(point,.111,bright,a,phase+v*2);
    }
   }
   case 9 -> {
    for(int i=0;i<5;i++){
     double phi=i*TAU/5.-f;
     var point=orbit(at,x,y,phi,s*(.19+.7*t));
     b.facet(point,point.subtract(at).normalize().scale(.32*s),.062*s,JADE,GREEN,power);
    }
   }
   case 10 -> b.plume(at,Y,age-3,166,19,s*1.25,CORE[3],RIM[3],false);
   case 11 -> {
    for(int j=0;j<2;j++)scene.band(at,x,y,s*(.6-.4*ease(f)+.16*j),s*.022,age*.041+j,TAU,28,CORE[4],RIM[4],power);
   }
   case 12 -> flower(at.add(y.scale(.49*s)),s*.3,age*.087,power);
   case 13 -> {
    for(int j=0;j<2;j++){
     double a=PI*j+f*3.1,r=s*(.87-.59*ease(f));
     var axis=y.add(x.scale((j==0?1:-1)*.54)).normalize();
     scene.band(at,x,axis,r,.033*s,a,TAU,24,CORE[3],RIM[3],power);
     for(int k=0;k<6;k++){
      var p=orbit(at,x,axis,a+k*TAU/6.,r);
      b.facet(p,axis.scale(.13*s),.026*s,IVORY,COPPER,power);
     }
    }
   }
   case 15 -> b.flash(at,.87*s,0x6327ad,.56*power);
  }
  if(key==1||key==5||key==7||key==3)return;
  // Small two-colour seal for an owner or spectator, kept away from the reticle.
  for(int j=0;j<2;j++){
   double angle=PI*j+t*4.1;
   double rad=s*(.73+.32*f);
   int light=j==0?color:light(Weave.second[key]),rim=j==0?rim(Weave.first[key]):edge;
   scene.band(at,x,y,rad,.017*s,angle,2.50,16,light,rim,.65*power);
   b.star(orbit(at,x,y,angle+1.3,rad),.128*s,light,power,angle);
  }
 }
}
