package fw.aware;

import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.aware.SteelPaint.*;
import static fw.aware.Spill.PATCHES;
import static fw.aware.Spill.SECTORS;
import static fw.aware.Spill.RINGS;
import fw.aware.Spill.Pool;
import fw.aware.Spill.Spot;

/** Transient contact marks, potion and splinter effects. All instances share
 * one depth-tested batch per frame. Curves are parameterised in game ticks. */
final class ReagentPaint {
 static final int[] TONE={0xffa53c,0xff483a,0x459cff,0xff5285,0xb582ff,0xaac7e6,0x29f5c2,0xbdfb49,0xaceb25,0x57eaff,0xffce34,0xbc66ff,0xffb629,0xff5a12,0x86d43c,0xff629a};
 static final int[] DARK={0xc44a0b,0x9b1e2d,0x2244d0,0xbe2556,0x512d95,0x355880,0x13675d,0x367929,0x558112,0x156ecf,0xdd4e0b,0x5d1ac9,0xac4c04,0xb22d06,0x386027,0xbb2744};
 static final int[] LIT={0xfff0ac,0xffdab0,0xbff9ff,0xffefcf,0xffdcff,0xe3f6ff,0xdcffd2,0xecffc0,0xedffa4,0xeaffff,0xffffbf,0xffe6ff,0xfff9ad,0xffe284,0xe6ffac,0xfff3cf};
 static final double TAU=2*PI;
 final SteelPaint b;
 final Vec3 R,U;
 ReagentPaint(SteelPaint batch){b=batch;R=b.right;U=b.up;}
 static Vec3 ray(double a){return new Vec3(cos(a),0,sin(a));}
 Vec3 orbit(double a){return R.scale(cos(a)).add(U.scale(sin(a)));}
 void mist(Vec3 center,Vec3 x,Vec3 y,int c,double opacity){
  if(opacity<.003)return;
  Vec3 last=center.add(x);
  int a=tint(c,opacity),f=tint(c,0);
  for(int j=1;j<=9;j++){
   var v=center.add(x.scale(cos(j*TAU/9))).add(y.scale(sin(j*TAU/9)));
   b.quad(center,last,v,center,a,f,f,a);last=v;
  }
 }
 void heart(Vec3 p,double scale,int k,double opacity){
  if(scale<=.002||opacity<.01)return;
  b.flash(p,2*scale,TONE[k],.52*opacity);
  for(int i=0;i<2;i++){
   var dir=i==0?R:U;
   b.line(p.subtract(dir.scale(scale)),p.add(dir.scale(scale)),.32*scale,.32*scale,TONE[k],opacity,opacity);
  }
  for(int i=0;i<2;i++){
   var dir=i==0?R:U;
   b.line(p.subtract(dir.scale(.81*scale)),p.add(dir.scale(.81*scale)),.18*scale,.18*scale,LIT[k],opacity,opacity);
  }
 }
 void bead(Vec3 p,double r,int k,double fade){
  if(fade<.005||r<=.001)return;
  var x=R.scale(r);var y=U.scale(r);
  int top=tint(LIT[k],fade),middle=tint(TONE[k],fade),base=tint(DARK[k],fade);
  b.quad(p.add(x),p.add(y.scale(1.46)),p.subtract(x),p.subtract(y),middle,top,middle,base);
  b.line(p.subtract(x.scale(.41)),p.add(y.scale(.64)),.21*r,.13*r,WHITE,fade,fade*.56);
 }
 void ring(Vec3 center,Vec3 x,Vec3 y,double start,double turn,double w,int k,double fade,int pieces){
  if(fade<.002||w<=.0001)return;
  Vec3 last=null;
  for(int i=0;i<=pieces;i++){
   double u=i/(double)pieces,a=start+turn*u;
   var p=center.add(x.scale(cos(a))).add(y.scale(sin(a)));
   if(last!=null){
    double taper=.1+.9*sin(PI*(i-.5)/pieces);
    b.line(last,p,w*taper*2,w*taper*2,TONE[k],fade*.25,fade*.25);
    b.line(last,p,w*taper,w*taper,i>pieces*.7?LIT[k]:TONE[k],fade,fade);
   }
   last=p;
  }
 }
 void contact(Vec3 p,int k,int side,double t,double size){
  if(t<0||t>=15)return;
  double u=t/15,f=1-ease((u-.24)/.76),burst=out(t/6.6);
  Vec3 a=R.scale(side*.80).add(U.scale(.60)),d=U.scale(.80).subtract(R.scale(side*.60));
  double w=size*(.28+burst*.47);
  p=p.add(b.eye.subtract(p).normalize().scale(size*.27));
  b.flash(p,w*.95,TONE[k],.48*f);
  if(t<5)b.star(p,size*(.21+.11*sin(t*.71)),LIT[k],1-ease(t/5),side*.67);
  // A cut is sharp at contact. Only the residue hangs in the air.
  double e=1-ease(t/7.);
  if(e>.001)for(int j=-1;j<2;j++){
   Vec3 v=p.add(d.scale(j*w*.08));
   var start=v.subtract(a.scale(w*(1.-abs(j)*.34)*(1-t/9)));
   var tip=v.add(a.scale(w*(1.-abs(j)*.17)));
   b.line(start,v,.001,w*.029,TONE[k],.2*e,e);
   b.line(v,tip,w*.03,0,LIT[k],e,.65*e);
  }
  if(k==8){
   for(int j=0;j<13;j++){
    int s=j*31;double q=(t-2*noise(s+5))/13;if(q<0||q>1)continue;
    double g=sin(PI*sqrt(q))*f;
    var at=p.add(orbit(TAU*noise(s+7)).scale(w*(.36+.84*noise(s+2))*sqrt(q))).add(0,size*(.38*q-q*q*.93),0);
    bead(at,(.018+noise(s+3)*.035)*size,k,g);
    if(j%3==0)mist(at,R.scale(.148*size),U.scale(.165*size),TONE[k],.43*g);
   }
  }else if(k==9){
   for(int j=0;j<8;j++){
    Vec3 axis=orbit(j*.7854+.23);double length=(.14+.24*noise(j+15))*size;
    var mid=p.add(axis.scale(.24*w+.63*w*burst)).add(0,-.56*u*u,0);
    b.facet(mid,axis.scale(length*(1-.5*u)),.054*size,LIT[k],TONE[k],f);
    if(j%2==0)b.star(mid,.072*size,WHITE,f,.52+t*.09);
   }
  }else if(k==10){
   for(int j=0;j<5;j++){
    double angle=1.2566*j-.24*side;
    var axis=orbit(angle);var n=orbit(angle+PI/2);Vec3 last=p;
    for(int h=1;h<=6;h++){
     double q=h/6.;double phase=t*.46;int salt=(int)phase*74+h*7+j*213;double disp=noise(salt)-.5+(noise(salt+74)-noise(salt))*ease(phase%1);
     Vec3 pt=p.add(axis.scale(w*q*(1.2-.3*noise(j)))).add(n.scale(w*disp*.45));
     b.line(last,pt,.035*w,.026*w,TONE[k],f*.68,f*.5);
     b.line(last,pt,.011*w,.006*w,LIT[k],f,f);last=pt;
    }
    b.star(last,.072*size,TONE[k],f,angle);
   }
  }else{
   for(int j=0;j<3;j++){
    double r=w*(.98-.84*ease((t-j)*.08));double alpha=j*TAU/3+.21*t;
    ring(p,R.scale(r),U.scale(r*.8),alpha,4.35,.025*size,k,f,17);
    b.star(p.add(orbit(alpha).scale(r)),.097*size,LIT[k],f,alpha);
   }
  }
 }
 void draught(Vec3 center,int k,double t,double h,boolean local){
  double u=t/32,fade=ease((t+.68)/3.3)*(1-ease((t-16)/16)),head=out(u*.92);
  if(fade<=.002)return;
  int color=TONE[k],lit=LIT[k];
  double scale=local?.244:h*.55;
  // First person: anchor motifs beside the hands, away from the reticle.
  // Third person: wind once round the player in world space.
  for(int side:new int[]{1,-1}){
   var focus=local?center.add(R.scale(side*.524)).add(U.scale(-.28+.57*head)):center.add(0,scale*(head*1.17-.53),0);
   var left=local?R.scale(side):X;
   var vertical=local?U:new Vec3(0,0,1);
   Vec3 last=null;
   for(int j=0;j<=27;j++){
    double q=j/27.,a=q*3.1-4.9*head+.36*k+(side<0?PI:0);
    double r=scale*(.48+.11*sin(a*1.75+k)+.14*(1-q));
    double twist=switch(k){case 0->.09*cos(2*a);case 1->.12*cos(5*PI*q);case 2->.079*cos(5*a);case 3->-.12*sin(PI*q);case 5->.065*round(2*cos(a*3));default->0;};
    var p=local?focus.add(left.scale(scale*(.55*sin(q*3.3+u*5)+twist))).add(U.scale(scale*(-q*1.83+.042*sin(q*17)))):
     focus.add(cos(a)*r,-q*scale*.92+scale*twist,sin(a)*r);
    double width=scale*(k==4?.064:.031)*sin(PI*q)*fade;
    if(last!=null){
     b.line(last,p,width*2.35,width*2.1,color,fade*.135,fade*.135);
     b.line(last,p,width,width*.92,color,.79*fade,.72*fade);
     b.line(last,p,width*.31,width*.25,lit,fade,.86*fade);
    }
    last=p;
   }
   if(k==6)ring(focus,left.scale(.47*scale),U.scale(.207*scale),t*.11,5.84,.014*scale,k,.83*fade,20);
   for(int j=0;j<11;j++){
    int n=j*23+19*k+side*7;
    double age=(u+noise(n))%1,g=sin(PI*age)*fade,ang=TAU*noise(n+1)+.082*t;
    double radius=scale*(.45+.32*noise(n+2)),sz=scale*(.035+.045*noise(n+11))*g;
    var p=local?focus.add(left.scale(scale*(noise(n+3)-.45))).add(U.scale((age-.67)*scale*2.16)):
     center.add(cos(ang)*radius,(age-.48)*scale*1.9,sin(ang)*radius);
    switch(k){
     case 0->{
      b.flash(p,sz*2,color,g*.52);b.facet(p,U.scale(sz*1.65),sz*.43,lit,color,g);
     }
     case 1->{
      var tip=p.add(U.scale(sz*1.4));var foot=p.subtract(U.scale(sz*.52));
      for(int dir:new int[]{-1,1})b.line(foot.add(R.scale(dir*sz*.79)),tip,sz*.3,sz*.16,dir>0?lit:color,g,g);
     }
     case 2->{b.star(p,sz*1.42,lit,g,ang*.34);if(j%2==0)b.facet(p,U.scale(sz*3.),sz*.61,lit,color,g);}
     case 3->heart(p,sz,k,g);
     case 4->mist(p,R.scale(sz*3.7),U.scale(sz*3.92),j%3==0?DARK[k]:color,g*.43);
     case 5->{
      Vec3 x=R.scale(sz),y=U.scale(sz*1.32);
      b.quad(p.subtract(x),p.add(y),p.add(x),p.subtract(y),tint(DARK[k],g),tint(lit,g),tint(color,g),tint(INK,g));
      b.line(p.subtract(x),p.add(y),sz*.116,sz*.14,lit,g,g);
     }
     case 6->b.star(p,sz*1.33,color,g,t*.06);
     case 7->{var leaf=R.scale(sin(ang)).add(U.scale(cos(ang)));b.facet(p,leaf.scale(sz*2),sz*.62,lit,color,g);b.line(p,p.add(leaf.scale(-sz)),.08*sz,0,lit,g,g*.36);}
    }
   }
  }
 }
 static final Vec3 Z=new Vec3(0,0,1);
 void surface(Pool pool,int k,double t,double fade){
  boolean hot=k==13;
  for(int i=0;i<SECTORS;i++){
   Vec3[] here=pool.skin()[i],next=pool.skin()[(i+1)%SECTORS];
   double wave=sin(i*1.396+.127*t),pulse=cos(i*.524+.09*t);
   for(int j=0;j<RINGS;j++){
    var a=here[j];var d=next[j];var c=next[j+1];var h=here[j+1];
    if(a==null||d==null||c==null||h==null||abs(a.y-h.y)>.05||abs(a.y-c.y)>.05||abs(a.y-d.y)>.05)continue;
    double lo=fade*ease((t-1.42*pool.radius()*j/RINGS+.75)/4);
    double hi=fade*ease((t-1.42*pool.radius()*(j+1)/RINGS+.75)/4);
    if(lo<.002)continue;
    int base=hot?0x631c0f:0x9e4709,mid=hot?0xbc300b:0xde7909;
    double power=hot?.61:.82;
    int inner=tint(j==0?mid:base,power*lo);
    int outer=tint(j==RINGS-1?mid:base,hi*power*(j==RINGS-1?.34:1.));
    b.quad(a,h,c,d,inner,outer,outer,inner);
    if(j==RINGS-1&&!hot){
     var left=a.lerp(h,.51+.16*wave);var right=d.lerp(c,.51+.16*sin((i+1)*1.396+.127*t));
     b.line(left,right,.018,.014,0xffbb33,hi*(.67+.27*wave),hi*(.66+.23*pulse));
     if(wave>.24)b.line(left,right,.006,.003,0xfffda4,hi*wave,hi*wave);
    }
   }
  }
 }
 void shatter(Pool pool,int k,double t){
  if(t>17)return;
  var p=pool.center();
  b.flash(p.add(0,.17,0),.66+min(1.05,t*.16),TONE[k],.72*(1-ease(t/8)));
  for(int i=0;i<26;i++){
   double f=t/(9+7*noise(i+75));if(f>=1)continue;
   var end=pool.points()[(i*17+2)%PATCHES];var d=ray(end.a());
   Vec3 spot=p.lerp(end.pos(),f).add(0,(1.6+noise(17*i+9)*3.2)*f*(1-f),0);
   double g=1-ease((f-.62)/.38);
   if(i%3==0)b.facet(spot,d.scale(.115*g).add(0,.15*g*sin(i*3+t*.52),0),.048*g,0xe6fbff,0x699ec4,.81*g);
   else{
    bead(spot,.047*g,k,g);
    var tail=spot.subtract(d.scale(min(.22,end.r()*f))).add(0,.36*(2*f-1),0);
    b.line(tail,spot,.007,.035*g,TONE[k],0,.87*g);
   }
  }
 }
 void flame(Vec3 p,double h,double phase,double power,int index){
  var lateral=R.multiply(1,0,1).normalize();
  if(lateral.lengthSqr()<.4)lateral=X;
  for(int j=0;j<1+index%3;j++){
   double sign=j==0?0:((index+j)%2==1?1:-1);
   double length=(1-(.34+.16*sin(.7*phase+index))*abs(sign)+.09*sin(phase*1.72+j*27))*h;
   Vec3 base=p.add(lateral.scale(.22*sign*h));
   Vec3 last=base;
   for(int a=1;a<=5;a++){
    double u=a*.2;
    double wind=u*h*(.178*sin(phase-u*4+j*1.75)+.055*cos(phase*1.64-u*4.7)+.065*sign+.064);
    var at=base.add(0,u*length,0).add(lateral.scale(wind));
    double w=(.226-.087*abs(sign))*h,lo=w*(1-(u-.2)*(u-.2)),hi=w*(1-u*u);
    int prev=tint(a==1?0xffde60:a<4?0xff8222:0xee390c,power*(1.15-.62*u));
    int next=tint(a<3?0xff9a22:a<5?0xff4810:0xc9280e,power*(1-.71*u));
    b.quad(last.subtract(lateral.scale(lo)),at.subtract(lateral.scale(hi)),at.add(lateral.scale(hi)),last.add(lateral.scale(lo)),prev,next,next,prev);
    if(a<=3)b.line(last,at,lo*.53,hi*(a==3?0:.53),a==1?0xfffbc3:0xffe366,power,power*.76);
    last=at;
   }
  }
 }
 void field(Pool pool,int k,double t,double duration,int lod){
  double fade=1-ease((t-duration+15)/15);
  if(t<=17)shatter(pool,k,t);
  if(fade<=0)return;
  int color=TONE[k],lit=LIT[k],dark=DARK[k];
  double scale=pool.radius()/3.2;
  if(pool.skin()!=null)surface(pool,k,t,fade);
  for(int j=0;j<PATCHES;j+=lod){
   Spot spot=pool.points()[j];var p=spot.pos();
   double a=spot.a(),r=spot.r(),g=ease((t-1.42*r+.85)/4)*fade;
   if(g<.003||p.distanceToSqr(b.eye)>2200)continue;
   double seed=noise(j+28),speed=noise(j*31-25),w=scale*(.29+seed*.31)*g;
   double f=(t/(20+speed*12)+j*.618034)%1,s=sin(f*PI)*g;
   double beat=t*.16+a;
   if(j>=44)w*=.64;
   if(!spot.solid()){
    var falling=p.add(0,-1.46*f,0);
    bead(falling,.043*s,k,s);
    if(j%2==0)mist(falling,R.scale(.3),U.scale(.25),color,.34*s);
    continue;
   }
   if(k==12){
    double size=w*(1+.08*sin(beat));
    Vec3 axis=ray(a+.47),side=ray(a+.47+PI*.5);
    mist(p,axis.scale(size*1.67),side.scale(size*1.22),dark,.36*g);
    mist(p,axis.scale(size*1.34),side.scale(size*.91),color,(.36+.19*sin(beat+j*17))*g);
    var q=p.add(axis.scale(.046*sin(beat)));
    // Meniscus, bursting bubbles, and small foam flecks, all on the same liquid.
    double rise=ease((f-.57)/.43),bubbleSize=(.035+.084*speed)*s;
    if(j%3!=1){
     var bubble=q.add(0,bubbleSize+.24*rise,0);
     mist(bubble,R.scale(bubbleSize),U.scale(bubbleSize),color,.72*s);
     ring(bubble,R.scale(bubbleSize),U.scale(bubbleSize),a,5.78,.009,k,.82*s,9);
     b.star(bubble.add(U.scale(bubbleSize*.58)),.024*s,lit,s,.3);
    }
    if(f<.54&&j%3!=1){
     double ripple=size*(.18+f*1.32);
     ring(q,axis.scale(ripple),side.scale(ripple),a+f*.42,4.8,.009,k,.66*g*(1-f/.54),9);
     if(f<.42)bead(q.add(.18*f,1.96*f*(.42-f),.028),.033*g,k,g*(1-f/.42));
    }
    if(j%5==2){
     double curl=f*(.24+.38*seed);
     var point=q.add(.117*sin(f*PI*2+beat),curl+.04,.05*cos(beat));
     mist(point,R.scale(.16+.27*f),U.scale(.16+.40*f),0xffcf5a,s*.34);
    }
   }else if(k==13){
    // Larger patches fragment into tongues, glowing embers linger between them.
    double pulse=.5+.5*sin(t*(.257+speed*.143)+a*1.46+seed);
    double h=w*(.46+noise(j+18)*.74+.66*pulse+.19*cos(beat+.47))*1.09;
    mist(p,X.scale(1.7*w),Z.scale(1.7*w),0xda3109,.72*g);
    b.flash(p.add(0,.18*h,0),w*1.63,0xff6820,(.37+.27*pulse)*g);
    if(j%7!=2)flame(p,h,t*(.29+speed*.16)+j*3.13,g,j);
    var ember=p.add(.18*sin(beat+f),f*(1.08+seed*.82),.24*f*cos(beat));
    b.line(ember.add(-.023,-.082,.012),ember,.008,.016,lit,.19*s,s);
    if(j%3==0)mist(p.add(.19*sin(beat),.32+f*.81,.05),R.scale(.19+.23*f),U.scale(.22+.39*f),0x433746,.41*s);
   }else if(k==14){
    var q=p.add(.112*cos(beat*.74),.069+f*(.67+.55*seed),.13*sin(beat*.84));
    double r1=w*(.94+.34*f);
    mist(p,X.scale(1.45*w),Z.scale(1.52*w),0x417620,.49*g);
    mist(q,R.scale(r1*1.61),U.scale(r1*1.09),0x203e35,.86*s);
    for(int i=0;i<3;i++){
     double ang=i*2.094+beat*.38;
     var lob=q.add(R.scale(r1*.56*cos(ang))).add(U.scale(r1*.42*sin(ang)));
     mist(lob,R.scale(.93*r1),U.scale(.81*r1),i==0?0xc0fe43:i==1?0x77c83e:0x44954a,.61*s);
    }
    bead(q,.03*s,k,s);if(j%3==0)b.star(q.add(0,.152,0),.061*s,lit,s,beat);
   }else{
    mist(p,X.scale(1.41*w),Z.scale(1.38*w),0xe63c88,.47*g);
    double spin=a+f*2.6;
    var q=p.add(ray(spin).scale(.32*f)).add(0,.034+f*(1.4+seed*.47),0);
    if(j%5==0)heart(q,.098*s,k,s);
    else{
     var axis=orbit(spin+t*.071);
     b.facet(q,axis.scale(.126*s),.046*s,lit,color,s);
     if(j%3==0)b.flash(q,.199*s,color,.56*s);
    }
    if(j%4==0){
     var tangent=ray(a+PI*.5);
     var last=p;
     for(int i=1;i<=7;i++){
      double u=i/7.;
      var next=p.add(tangent.scale(u*.54)).add(0,.21*sin(PI*u)*(.81+.37*sin(beat)),0);
      b.line(last,next,.011,.009,color,.55*g,.75*g);last=next;
     }
    }
   }
  }
 }
}
