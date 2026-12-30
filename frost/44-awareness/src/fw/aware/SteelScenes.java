package fw.aware;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import static fw.aware.SteelPaint.*;

/** Motion paths in world space, composed from the same time curves as hit tests. */
final class SteelScenes {
 private final SteelPaint b;
 private final ClientLevel level;
 private final float dt;
 private final double time;
 SteelScenes(SteelPaint brush,ClientLevel world,float delta,double tick){b=brush;level=world;dt=delta;time=tick;}
 boolean near(Entity x){return x!=null&&x.isAlive()&&x.position().distanceToSqr(b.eye)<1600;}
 boolean first(Entity x){return x==Minecraft.getInstance().player&&Minecraft.getInstance().options.getCameraType().isFirstPerson();}
 int hand(LivingEntity x){return x.getMainArm()==HumanoidArm.RIGHT?1:-1;}
 void swings(Player viewer){
  for(var entry:SteelPose.beats.entrySet()){
   if(!(level.getEntity(entry.getKey()) instanceof Player p)||!near(p)||!Shadow.blade(p)||p.isUsingItem())continue;
   var beat=entry.getValue();
   double t=time-beat.contact();
   if((beat.kind()==17||beat.kind()==18)&&t>=-3&&t<8){
    var f=p.getViewVector(dt);int sign=beat.kind()==17?beat.sign():0;
    var right=side(f);var up=right.cross(f);
    var root=p.getEyePosition(dt).add(0,-.39,0);
    var axis=sign==0?up:right.scale(sign).add(up.scale(.13));
    // Broad steel and a thin hot edge. An overhead chop stays vertical.
    Path path=u->{
     var a=(.51-u)*(sign==0?1.95:2.68);
     return root.add(f.scale((2.32+.19*Math.sin(Math.PI*u))*Math.cos(a))).add(axis.scale(2.26*Math.sin(a)));
    };
    // The cleaver crosses centre at the hit. Allow for the two render
    // interpolation steps between attack start and hand rotation in BC.
    slash(path,t-1.42,2.3,2.3,4.1,.178,IVORY,RUST);
   }
   if(beat.kind()==14&&t>=-2&&t<5){
    var f=p.getViewVector(dt);var s=side(f).scale(hand(p));var root=p.getEyePosition(dt).add(0,-.28,0);
    Path path=u->root.add(s.scale(.93-1.6*u)).add(f.scale(1.34+.85*Math.sin(u*Math.PI))).add(0,-.82+1.51*u,0);
    slash(path,t,1.75,1.5,3.7,.135,GOLD,RUST);
   }
  }
  for(var arc:DuetView.arcs){
   var actor=level.getEntity(arc.player());
   if(!(actor instanceof Player player)||!near(player)||!Shadow.blade(player))continue;
   double t=time-arc.tick();boolean off=arc.off();
   var f=player.getViewVector(dt);var right=side(f).scale((off?-1:1)*hand(player));
   var origin=player.getEyePosition(dt).add(0,-.43,0);
   Path path=u->{
    double a=1.13-2.23*u;
    double y=arc.quick()?.13*Math.sin(a):off?-.88+1.57*u:.26-.47*u;
    return origin.add(f.scale(1.98*Math.cos(a))).add(right.scale(1.75*Math.sin(a))).add(0,y,0);
   };
   slash(path,t,arc.quick()?1.2:1.75,1.32,arc.quick()?2.75:3.64,arc.quick()?.081:.12,off?CYAN:GOLD,off?BLUE:RUST);
  }
  for(var entry:CrossView.cuts.entrySet()){
   var actor=entry.getKey();if(!near(actor))continue;
   var c=entry.getValue();var f=c.front();var axis=side(f);var up=axis.cross(f);
   var origin=actor.getEyePosition(dt).add(0,-.19,0);
   for(int i=0;i<2;i++){
    int arm=(i==0?1:-1)*c.sign();
    double t=time-c.start()-9-i*2;
    Path path=u->CrossView.edge(origin,f,axis,up,arm,u);
    slash(path,t,1.96,1.5,i==0?6.2:4.7,.143,i==0?GOLD:CYAN,i==0?RUST:BLUE);
   }
  }
  for(var entry:WhirlView.spins.entrySet()){
   var actor=entry.getKey();if(!near(actor))continue;
   var spin=entry.getValue();double age=time-spin.start();
   if(age<=11||age>=19.8)continue;
   var center=actor.getPosition(dt).add(0,actor.getBbHeight()*.57,0);
   double tail=Whirl.phase(age-3.72),head=Whirl.phase(age);
   double weight=1-ease((age-16)/3.2);
   Path path=u->WhirlView.point(spin,center,u,spin.radius()*.93);
   b.cut(path,tail,head,.196,CYAN,BLUE,weight,48);
   b.cut(u->WhirlView.point(spin,center,u,spin.radius()*.66).add(0,-.076,0),Whirl.phase(age-2.85),Whirl.phase(age-.21),.071,GOLD,RUST,.73*weight,28);
   for(int j=0;j<3;j++){
    double q=age-.27*j;
    b.cut(u->WhirlView.point(spin,center,u,spin.radius()*.98).add(0,.17*Math.sin(6.28*u),0),
      Whirl.phase(q-1.6),Whirl.phase(q-.33),.024,WHITE,NAVY,weight*.62,17);
   }
   b.cut(u->WhirlView.point(spin,center,u,spin.radius()*.78).add(0,-.084,0),Whirl.phase(age-2.8),Whirl.phase(age-.34),
     .053,IVORY,RUST,.84*weight,34);
   if(head>tail)b.star(path.at(head),.137,CYAN,weight,.22);
   for(int i=0;i<25;i++){
    double u=(i+.3)/25;
    if(u<tail||u>head)continue;
    double life=(head-u)*2.1;
    var q=WhirlView.point(spin,center,u,spin.radius()*(.89+.12*noise(i))).add(0,(noise(i+12)-.5)*life*.57,0);
    var v=q.subtract(center).normalize();
    b.line(q.subtract(v.scale(.115)),q,0,.017,CYAN,0,.81*weight*(1-life));
   }
  }
  for(var entry:FrostArcView.swing.entrySet()){
   var actor=level.getEntity(entry.getKey());if(!near(actor))continue;
   double age=time-entry.getValue();
   if(age<1||age>=10)continue;
   var f=actor.getViewVector(dt);var s=side(f).scale(actor instanceof LivingEntity mob?hand(mob):1);
   Vec3 base=actor.getEyePosition(dt).add(0,-.32,0);
   if(age<8){
    double power=ease((age-1)/5.5);
    for(int j=0;j<12;j++){
     double u=(age/6.5+j*.23)%1;
     Vec3 q=base.add(s.scale(.44+.39*(1-u))).add(f.scale(.67+noise(j+44)*.67*(1-u))).add(0,(noise(j+31)-.5)*(.85-.73*u),0);
     b.facet(q,f.scale(.11).add(0,.035,0),.018,CYAN,BLUE,power*Math.sin(u*Math.PI));
    }
   }
   slash(u->base.add(f.scale(1.62-.63*Math.pow(2*u-1,2))).add(s.scale(1.23-2.4*u)).add(0,.34-.68*u,0),
    age-7.9,1.68,1.22,2.7,.088,WHITE,BLUE);
  }
  for(var wave:FrostArcView.flying.values())rime(wave);
  for(var entry:CrushView.motions.entrySet()){
   var actor=level.getEntity(entry.getKey());if(!near(actor))continue;
   var motion=entry.getValue();double age=time-motion.tick();var dir=motion.dir();
   var origin=actor.getEyePosition(dt).add(0,-.39,0);
   var s=side(dir);
   slash(u->origin.add(dir.scale(.55+1.47*Math.sin(Math.PI*u*.84))).add(s.scale(.36-.48*u)).add(0,1.56-2.85*u,0),
      age-11.45,3.42,1.13,3.7,.148,GOLD,RUST);
   if(age>1&&age<12){
    double power=Math.sin((age-1)*Math.PI/11);
    for(int j=-1;j<=1;j+=2){
     var feet=actor.getPosition(dt).add(0,.24,0).add(s.scale(.21*j));
     b.cut(u->feet.subtract(dir.scale(1.59*(1-u))).add(0,(age-6)*.14*(1-u)-.21*(1-u)*(1-u),0),
      0,1,.051,IVORY,COPPER,power*.72,12);
    }
   }
  }
 }
 void slash(Path path,double t,double lead,double after,double trailing,double width,int bright,int base){
  if(t<=-lead||t>after+trailing)return;
  double h=ease((t+lead)/(lead+after)),a=ease((t+.18)/(trailing+after+.18));
  double glow=1-ease((t-after)/trailing);
  b.cut(path,a,h,width,bright,base,glow,26);
  if(h>.025&&h-a>.03){
   b.star(path.at(h),width*(.69+.38*glow),bright,glow,.34);
   for(int j=1;j<=5;j++){
    double u=h-j*.075;
    if(u<a)continue;
    var q=path.at(u).add(0,(noise(j*12)-.5)*.11*j,0);
    b.line(q,q.add(path.at(u+.04).subtract(path.at(u)).scale(.46)),0,.012,bright,0,.66*glow);
   }
  }
 }
 void rime(FrostArcView.Wave wave){
  Vec3 start=wave.a(),f=wave.d(),axis=FrostArc.axis(f);
  double age=time-wave.tick(),distance=Math.max(.06,(age+1)*FrostArc.SPEED);
  if(distance>9||b.eye.distanceToSqr(start)>1600)return;
  Vec3 n=axis.cross(f).normalize();
  Path edge=u->FrostArc.curve(start,f,axis,distance,2*u-1);
  // A transparent crescent with split, faceted teeth. Avoid the old
  // screen-spanning solid plane when seen straight down its flight axis.
  double alpha=.97*(1-ease((age-7)/2));
  b.cut(edge,0,1,.122,CYAN,NAVY,alpha,28);
  for(int s=-1;s<=1;s+=2){
   double k=s;
   b.cut(u->edge.at(u).add(n.scale(k*.091*Math.sin(Math.PI*u))).subtract(f.scale(.2)),
      .025,.975,.027,WHITE,BLUE,.69*alpha,21);
  }
  for(int j=-6;j<=6;j++){
   double u=j/6.4,weight=1-Math.abs(u)*.6;
   var p=edge.at((u+1)*.5);
   var back=p.subtract(f.scale(weight*(.32+.43*noise(j+74)))).add(axis.scale(u*.19)).add(n.scale((j%2==0?1:-1)*.158*weight));
   Vec3 x=p.add(axis.scale(.081*weight)),y=p.subtract(axis.scale(.081*weight));
   var mid=p.lerp(back,.51).add(n.scale(.046*weight));
   b.quad(x,p,mid,back,tint(BLUE,.36*alpha),tint(WHITE,.88*alpha),tint(CYAN,.49*alpha),tint(BLUE,.03));
   b.quad(back,mid,p,y,tint(CYAN,.12*alpha),tint(NAVY,.55*alpha),tint(WHITE,.99*alpha),tint(CYAN,.64*alpha));
   if((j&1)==0)b.star(p,.05*weight,CYAN,alpha,.28);
  }
  for(int j=0;j<18;j++){
   double u=(age*.16+noise(j+28))%1;
   var at=edge.at(noise(21*j+3)).subtract(f.scale(.1+1.28*u)).add(n.scale((noise(j+65)-.5)*u*.65));
   if(at.subtract(start).dot(f)<.38)continue;
   b.facet(at,f.scale(.17).add(axis.scale(.09)),.025,WHITE,CYAN,(1-u)*alpha);
  }
 }
 void travel(Entity x,StepView.Stride s){
  if(!near(x)||s.path.size()<2)return;
  boolean slip=s.style==25;
  double fade=1-ease((s.age()-s.length+.5)/5);
  var dir=s.dir;var axis=side(dir);
  Vec3 end=x.getPosition(dt);
  int count=s.path.size();
  for(int j=0;j<(slip?3:5);j++){
   double side=(j%2==0?1:-1)*(.33+.044*j);
   double h=slip?.12+j*.29:.14+.215*j;
   int c=j==0?IVORY:slip?CYAN:GOLD;
   double tail=ease((s.age()-s.length*.5-j*.18)/(s.length*.5+4));
   Path curve=u->{
    double ix=u*(count-1);int k=Math.min(count-2,(int)ix);
    var a=s.path.get(k);var z=k+1==count-1?end:s.path.get(k+1);
    var point=a.lerp(z,ix-k);
    return point.add(axis.scale(side*(1.44-.72*u))).add(0,h+Math.sin(4*u+h*2)*.108*(1-u),0);
   };
   b.cut(curve,tail,1,j==0?.058:.032,c,slip?BLUE:RUST,.78*fade,16);
  }
  for(int j=1;j<count&&j<=13;j++){
   var pos=s.path.get(j);
   double life=(s.age()-j)/8;
   if(life<0||life>1)continue;
   Vec3 at=pos.add(axis.scale((j%2==0?1:-1)*(.12+.32*life))).add(0,.1+.45*life-.43*life*life,0);
   b.facet(at,dir.scale(.15-.12*life),.018,IVORY,slip?CYAN:COPPER,1-ease(life));
  }
 }
 void impact(SteelView.Landing land){
  double age=time-land.start();Vec3 center=land.at();
  if(age<0||age>14||center.distanceToSqr(b.eye)>1600)return;
  for(var c:land.lines()){
   double t=age-c.when();
   if(t<0||t>=9)continue;
   double wave=1-ease((t-2)/7),width=1.38*c.weight()*(1-.5*ease(t/4));
   var end=c.start().lerp(c.end(),out(t/.84));
   b.line(c.start(),end,.115*width,.076*width,RUST,.31*wave,.16*wave);
   b.line(c.start(),end,.075*width,.047*width,INK,.86*wave,.55*wave);
   b.line(c.start(),end,.039*width,.027*width,RUST,.93*wave,.81*wave);
   b.line(c.start(),end,.014*width,.009*width,IVORY,wave,wave);
   if(t<4&&c.weight()>.65){
    var v=c.end().subtract(c.start()).normalize();
    var q=c.end().add(v.scale(.065*t)).add(0,.13*t-.024*t*t,0);
    b.facet(q,v.scale(.08).add(0,.175-.027*t,0),.055,GOLD,RUST,(1-t/4)*wave);
    b.flash(q,.132,COPPER,.37*(1-t/4));
   }
  }
  if(age<5){
   var f=land.dir();
   b.cut(u->center.add(f.scale(.48+1.23*u)).add(0,1.56*(1-u)*(1-u)+.06,0),ease(age/4.5),1,.17,IVORY,RUST,1-ease(age/4.8),18);
   b.flash(center.add(f.scale(.83)).add(0,.23,0),.96,GOLD,.56*(1-ease(age/5)));
  }
  b.plume(center.add(land.dir().scale(.83)).add(0,.17,0),Y,age,(int)land.start(),21,1.2,GOLD,RUST,true);
 }
 void shield(LivingEntity x,SteelView.Ward ward){
  if(!near(x))return;
  double age=time-ward.start(),length=8+4*ward.max();
  double a=out(age/3)*(1-ease((age-length+3)/3));
  if(a<.01)return;
  var f=Vec3.directionFromRotation(0,x.getViewYRot(dt));var side=side(f);
  var center=x.getEyePosition(dt).add(0,first(x)?-.38:-.39,0);
  // A pair of engraved winglets travel with the shield. Keep the centre
  // open so arrows remain legible as they approach the player.
  for(int j=-1;j<=1;j+=2){
   double sign=j;
   Path edge=u->{
    double y=(u-.5)*.95;
    double r=(.49+.12*Math.sin(Math.PI*u))*a;
    return center.add(side.scale(sign*r)).add(f.scale(.90-.21*r-.19*Math.abs(y))).add(0,y,0);
   };
   b.cut(edge,0,1,.051,CYAN,BLUE,.85*a,18);
   b.cut(u->edge.at(u).add(side.scale(sign*.066)),.15,.85,.025,IVORY,RUST,.74*a,14);
   b.star(edge.at((.22+.56*(.5+.5*Math.sin(age*.38)))),.047,IVORY,a,.35);
  }
  for(int i=0;i<ward.remaining();i++){
   int sign=(i&1)==0?1:-1;
   var pos=center.add(f.scale(.89)).add(side.scale(sign*(.43+(i/2)*.090))).add(0,.392+.018*(i/2),0);
   b.facet(pos,Y.scale(.128),.036,IVORY,GOLD,a);
  }
 }
 void mark(Player p){
  if(CounterView.id<0||time>=CounterView.end)return;
  var x=level.getEntity(CounterView.id);
  if(x==null||!x.isAlive()||p.distanceToSqr(x)>144||!p.hasLineOfSight(x))return;
  Vec3 anchor=x.getPosition(dt).add(0,x.getBbHeight()+.28,0);
  // At sword distance a tall enemy's head can be outside the first-person
  // frustum. Slide the cue to its visible shoulder instead of clipping it.
  if(first(p)){
   Vec3 delta=anchor.subtract(b.eye);
   double close=ease((delta.normalize().dot(b.up)-.385)/.158);
   double outward=Math.min(.87,.5*x.getBbWidth()+.22);
   anchor=anchor.lerp(x.getPosition(dt).add(0,Math.min(x.getBbHeight()*.79,1.66),0)
       .subtract(b.right.scale(outward)),close);
  }
  double left=sat((CounterView.end-time)/(double)Math.max(1,CounterView.end-CounterView.start));
  double alpha=out((time-CounterView.start)/3.2)*sat((CounterView.end-time)/3);
  int bright=CounterView.gold?GOLD:CYAN,dark=CounterView.gold?RUST:NAVY;
  double spread=((first(p)?.151:.141)+.05*(1-alpha))*Math.clamp(b.eye.distanceTo(anchor)/3,.69,1.92);
  b.flash(anchor,spread*1.35,dark,alpha*.46);
  for(int sign:new int[]{-1,1}){
   Vec3 top=anchor.add(b.up.scale(.66*spread)),bottom=anchor.subtract(b.up.scale(.79*spread));
   var side=anchor.add(b.right.scale(sign*spread*.94));
   b.line(top,side,.024,.021,INK,alpha,alpha);
   b.line(side,bottom,.021,.022,INK,alpha,alpha);
   b.line(top,side,.009,.012,bright,alpha,alpha);
   b.line(side,bottom,.012,.007,bright,alpha,alpha);
  }
  b.facet(anchor,b.up.scale(.97*spread),spread*.18,WHITE,bright,alpha);
  var bar=anchor.add(b.up.scale(spread*.99));
  b.line(bar.subtract(b.right.scale(spread)),bar.add(b.right.scale(spread)),.014,.014,INK,.79*alpha,.79*alpha);
  b.line(bar.subtract(b.right.scale(spread*left)),bar.add(b.right.scale(spread*left)),.008,.008,bright,alpha,alpha);
 }
 void contact(SteelView.Echo echo){
  Steel h=echo.hit();double t=time-echo.start();int seed=echo.seed(),v=h.variant();
  var q=h.at();var f=h.facing().normalize();
  if(t<0||t>=15||q.distanceToSqr(b.eye)>1600)return;
  var axis=side(f);double fade=1-ease((t-1)/6);
  switch(h.skill()){
   case 9 -> {
    // Short, hand-oriented nick. Ordinary hits never paint a huge sweep.
    var ray=axis.scale(Math.signum(v)*.38).add(0,-.23,0);
    b.cut(u->q.add(ray.scale(2*u-1)),ease(t/4),out((t+1)/2.8),.060,WHITE,NAVY,.9*fade,10);
    b.plume(q,f,t,seed,Math.abs(v)==2?12:7,Math.abs(v)==2?1.09:.89,IVORY,COPPER,false);
   }
   case 10 -> {
    // Grip locks to the ground in the direction of the incoming impulse.
    for(int j=-1;j<=1;j+=2){
     double sign=j;
     Vec3 x=q.add(0,.09,0).add(axis.scale(.21*sign));
     b.cut(u->x.add(f.scale(.30-.92*u)).add(0,.19*(1-u)*(1-u),0),
      ease((t-2)/6),out(t/3),.059,IVORY,BLUE,fade,10);
     b.plume(x,f,t,seed+j,4,.48,IVORY,BLUE,false);
    }
   }
   case 11 -> {
    for(int j=-1;j<=1;j+=2){
     double k=j;
     b.cut(u->q.add(axis.scale((u-.5)*.76)).add(0,k*(.045+.1*Math.sin(Math.PI*u)+t*.017),0),
        ease((t-2)/6),out((t+.6)/2),.052,CYAN,BLUE,.96*fade,11);
    }
    b.plume(q,f,t,seed,8,.81,CYAN,BLUE,false);
   }
   case 12 -> {
    var at=q.add(0,.1,0);
    for(int j=0;j<7;j++){
     double a=j*Math.PI/6;
     var ray=axis.scale(Math.cos(a)).add(Y.scale(Math.sin(a))).scale(.58+.21*noise(seed+j));
     var end=at.add(ray.scale(.82*out(t/4.3)));
     b.line(at.add(ray.scale(.71*ease(t/6))),end,.021*fade,.002,GOLD,.65*fade,.2*fade);
    }
    b.plume(at,f,t,seed,15,.98,IVORY,COPPER,false);
   }
   case 13 -> {
    if(v==0&&t<5){
     double sign=level.getEntity(h.owner()) instanceof LivingEntity mob?hand(mob):1;
     var end=q.add(h.facing());
     Vec3 origin=q.add(axis.scale(sign*.46)).add(f.scale(.64)).add(0,-.41,0);
     if(origin.distanceTo(end)<.32)return;
     b.cut(u->origin.lerp(end,u),ease(t/4.3),1,.068,CYAN,BLUE,fade,14);
     for(int j=-1;j<=1;j+=2){
      double sign2=j;
      b.cut(u->origin.lerp(end,u).add(axis.scale(.16*sign2*(1-u))).add(0,.15*sign2*Math.sin(u*Math.PI),0),
        ease(t/3.8),1,.024,WHITE,BLUE,.9*fade,13);
     }
    }else if(v>0){
     b.plume(q,f,t,seed,13,1.11,CYAN,BLUE,false);
     if(v==2){
      b.star(q,.36*fade,GOLD,fade,.72);
      for(int j=0;j<3;j++){
       double d=.19+j*.08;Vec3 shoulder=q.subtract(f.scale(d*2));
       for(int s=-1;s<=1;s+=2)b.line(shoulder.add(axis.scale(d*s)),q,.019*fade,0,GOLD,fade,.25*fade);
      }
     }
    }
   }
   case 14 -> {
    b.cut(u->q.add(axis.scale(.33-.66*u)).add(0,-.62+1.23*u,0),ease(t/5),out((t+1)/2.3),.083,IVORY,RUST,fade,14);
    b.plume(q,f,t,seed,v==2?23:14,v==2?1.32:1,GOLD,COPPER,false);
   }
   case 15 -> b.plume(q,f,t,seed,9,.88,v<0?CYAN:GOLD,v<0?BLUE:RUST,false);
   case 16 -> {
    if(v==5){
     for(int j=0;j<3;j++){
      int index=j;
      for(int s=-1;s<2;s+=2){
       double k=s;
       b.cut(u->q.add(f.scale(.62+.43*u)).add(axis.scale(k*(.62-.45*u))).add(0,1.05+index*.134+.2*u,0),
         ease((t-1.3)/5.3),out(t/3),.045,IVORY,j==1?BLUE:RUST,.93*fade,12);
      }
     }
    }
    else if(v==3)for(int j=-1;j<=1;j+=2){
     var at=q.add(axis.scale(j*.49)).add(0,1,0);
     b.plume(at,f,t,seed+j,6,.64,j>0?CYAN:GOLD,j>0?BLUE:RUST,false);
    }
    else b.plume(q,f,t,seed,16,.91,IVORY,BLUE,false);
   }
   case 17 -> {
    b.plume(q,f,t,seed,v==0?6:14,v==0?.69:1.13,IVORY,COPPER,true);
    if(v!=0)b.flash(q,.41,GOLD,.46*fade);
    if(v==2)b.cut(u->q.add(0,.82-1.62*u,0),ease(t/5),out((t+1)/2),.144,GOLD,RUST,fade,15);
   }
   case 18 -> {
    for(int j=0;j<3;j++){
     double k=j;
     b.cut(u->q.add(axis.scale((u-.5)*.61)).add(0,-.19+.087*k+.11*Math.pow(2*u-1,2),0),
       ease((t-.8*k)/4),out((t+1)/2),.031,CYAN,BLUE,.69*fade,9);
    }
    if(v<0)for(int sign:new int[]{-1,1}){
     var start=q.add(axis.scale(.30*sign)).add(0,-.17,0);
     b.line(start,start.add(axis.scale(.17*sign*ease(t/3))).add(0,.27*ease(t/4),0),.024,.006,GOLD,fade,.35*fade);
    }
    b.plume(q,f,t,seed,5+Math.abs(v)/17,.55,IVORY,BLUE,false);
   }
   case 19,25 -> b.plume(q,f,t,seed,8,.78,h.skill()==19?GOLD:CYAN,NAVY,false);
   case 20 -> {
    boolean full=Math.abs(v)==2;
    b.plume(q,f,t,seed,full?13:8,full?1.03:.8,full?GOLD:IVORY,BLUE,false);
    if(full)b.cut(u->q.add(f.scale(u*.63)).add(axis.scale(.25*Math.signum(v)*u)).add(0,.18*Math.sin(Math.PI*u),0),
      ease(t/5),out((t+.2)/2.3),.072,GOLD,RUST,.91*fade,14);
   }
   case 21 -> {
    if(v==3){
     b.plume(q,f,t,seed,18,1.13,CYAN,NAVY,true);
     for(int i=0;i<5;i++){
      double a=i*Math.PI*.4+t*.16;
      var ray=axis.scale(Math.sin(a)).add(Y.scale(Math.cos(a)));
      var at=q.add(ray.scale(.23+.35*out(t/4.5)));
      b.facet(at,ray.scale(.41*fade),.078,WHITE,BLUE,fade);
      b.star(at,.084,IVORY,fade,.61);
     }
    }
    else if(v<=0)b.plume(q,f,t,seed,v<0?19:8,v<0?1.19:.76,CYAN,BLUE,true);
    else for(int j=0;j<7;j++){
     double a=j*Math.PI*2/7;
     var dir=axis.scale(Math.cos(a)).add(Y.scale(Math.sin(a)));
     var at=q.add(dir.scale(.16+.27*out(t/5))).add(0,-.023*t,0);
     b.facet(at,dir.scale(.35*fade),.061,WHITE,BLUE,fade);
    }
   }
   case 22 -> {
    if(v==2){
     for(int j=-1;j<=1;j+=2){
      var ray=axis.scale(.55*j).add(0,.58,0);
      b.cut(u->q.add(ray.scale(1-2*u)),ease((t-1)/6),1,.071,j>0?CYAN:GOLD,j>0?BLUE:RUST,fade,11);
     }
     b.star(q,.33,IVORY,fade,.76);
    }
    b.plume(q,f,t,seed,9,.78,v==1?GOLD:CYAN,v==1?RUST:BLUE,false);
   }
   case 23 -> b.plume(q,f,t,seed,16,1.1,GOLD,RUST,true);
   case 24 -> {
    b.cut(u->q.add(f.scale(1.33*u)).add(0,.16*Math.sin(u*Math.PI),0),ease(t/4.7),out(t/1.6),.061,IVORY,BLUE,fade,12);
    b.plume(q,f,t,seed,9,.82,CYAN,BLUE,false);
   }
   case 26 -> {
    if(!(level.getEntity(h.owner()) instanceof LivingEntity player)||first(player))return;
    Vec3 at=player.getPosition(dt).add(0,.88,0);
    for(int i=0;i<7;i++){
     double u=sat((t-.46*i)/9);var offset=f.yRot((float)(i*2.39+u*1.35)).scale(.62-.34*u);
     b.star(at.add(offset).add(0,-.62+1.26*u,0),.056,JADE,Math.sin(u*Math.PI),u);
    }
   }
   case 27 -> {
    b.plume(q,Y,t,seed,21,1.09,IVORY,RUST,true);
    if(t<10){
     b.cut(u->q.add(axis.scale(.81*(u-.5))).add(0,.09+.015*t,0),ease((t-4)/6),out(t/4),.065,IVORY,RUST,1-ease(t/10),13);
     b.star(q.add(0,.11+.018*t,0),.21,GOLD,1-ease(t/10),.35*t);
    }
   }
  }
 }
}
