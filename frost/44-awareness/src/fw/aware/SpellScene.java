package fw.aware;

import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import static java.lang.Math.*;
import static fw.aware.Omen.*;
import static fw.aware.SteelPaint.*;

/** All world space effects use the same depth buffer as the level. The mesh layer and
 * the translucent strokes have separate, bounded buffers. No spell spawns client mobs. */
final class SpellScene {
 static final int[] CORE={0xadfcff,0xffeaae,0x86fff3,0xffd06a,0xe9b1ff,0xfff1ab},
  RIM={0x2698fc,0x9b74ff,0x03c5bd,0xff571a,0x9438ec,0x3cd995};
 static final double TAU=2*PI;
 static int school(int id){return Arcana.magic(id)?Arcana.at(id).school():2;}
 static int light(int id){return CORE[school(id)];}
 static int rim(int id){return RIM[school(id)];}
 final Minecraft mc;final ClientLevel l;final float dt;final double now;
 final SteelPaint b;final SpellMesh.Batch mesh;
 final Vec3 view;
 final Resonance resonance;
 final Entity self;
 SpellScene(Minecraft client,RenderLevelStageEvent event){
  this(client,event,client.level.getGameTime());
 }
 SpellScene(Minecraft client,RenderLevelStageEvent event,long tick){
  mc=client;l=mc.level;dt=event.getPartialTick().getGameTimeDeltaPartialTick(false);now=tick+(double)dt;
  b=new SteelPaint(event);view=new Vec3(event.getCamera().getLookVector());
  resonance=new Resonance(this);
  mesh=new SpellMesh.Batch(b.eye,285000);self=mc.options.getCameraType().isFirstPerson()?mc.getCameraEntity():null;
 }
 static Vec3 flat(double a){return new Vec3(cos(a),0,sin(a));}
 static Vec3 orbit(Vec3 c,Vec3 x,Vec3 y,double a,double r){return c.add(x.scale(cos(a)*r)).add(y.scale(sin(a)*r));}
 static double yaw(Vec3 dir){return atan2(-dir.x,-dir.z);}
 static double pitch(Vec3 dir){return asin(clamp(dir.y,-1.,1.));}
 Vec3 pos(Entity x){return x.getPosition(dt);}
 Vec3 center(Entity x){return pos(x).add(0,x.getBbHeight()*.51,0);}
 Vec3 hand(Entity src,int side){
  if(src==self){
   var s=SpellPose.gesture(src);
   if(s==null)return front(side*.27,-.21);
   var p=SpellPose.source(s,side,mc);
   double k=tan(toRadians(clamp(mc.options.fov().get(),45,112)*.5))/.700207538;
   int sign=mc.player.getMainArm()==HumanoidArm.RIGHT?1:-1;
   return b.eye.add(view.scale(-p.z)).add(b.right.scale(p.x*sign*SpellPose.width(mc)*1.15*k))
    .add(b.up.scale((p.y*1.14-.68*(1-s.weight()))*k));
  }
  var d=src.getViewVector(dt);
  return src.getEyePosition(dt).add(d.scale(.63)).add(side(d).scale(side*.32)).add(0,-.29,0);
 }
 Vec3 front(double side,double up){return b.eye.add(view.scale(.76)).add(b.right.scale(side)).add(b.up.scale(up));}
 void icon(String name,Vec3 spot,double size,double roll,double life,double a){
  Vec3 n=spot.subtract(b.eye).normalize();
  mesh.place(name,spot,size,yaw(n),pitch(n),roll,0,life,a,false);
 }
 // Faceted bands with an inner rim and a moving glint. Skip the occluded side
 // automatically through depth testing; ground signs sit just above the picked plane.
 void band(Vec3 c,Vec3 x,Vec3 y,double r,double w,double a,double span,int n,int bright,int base,double power){
  if(power<.016||r<.01)return;
  Vec3 dir=x.scale(cos(a)).add(y.scale(sin(a)));
  Vec3 prev=c.add(dir.scale(r)),off=dir.scale(w);
  double prevK=span>=TAU-.001?power:0;
  for(int j=1;j<=n;j++){
   double t=(double)j/n,phi=a+span*t,k=power*(span>=TAU-.001?.72+.28*pow(cos(3*phi-a),4):sin(t*PI));
   dir=x.scale(cos(phi)).add(y.scale(sin(phi)));var next=c.add(dir.scale(r));var dx=dir.scale(w);
   b.strip(prev,next,off,dx,-3.,0,base,0,.65,prevK,k);b.strip(prev,next,off,dx,0,.88,bright,1,.62,prevK,k);
   b.strip(prev,next,off,dx,.88,2.4,base,.46,0,prevK,k);
   prev=next;off=dx;prevK=k;
  }
 }
 void seal(Vec3 at,double radius,double spin,int points,int bright,int base,double a){
  if(a<.018)return;
  Vec3 c=at.add(0,.026,0),z=new Vec3(0,0,1);
  band(c,X,z,radius,.012+radius*.005,spin,TAU,48,bright,base,a);
  for(int j=0;j<points;j++){
   double angle=spin+TAU*j/points;
   Vec3 u=flat(angle),v=u.cross(Y);
   var p=c.add(u.scale(radius));
   Vec3 r=u.scale(.09*radius),s=v.scale(.035*radius);
   b.quad(p.add(r),p.add(s),p.subtract(r.scale(1.38)),p.subtract(s),tint(WHITE,a),tint(bright,.8*a),tint(base,.68*a),tint(bright,.8*a));
   band(c,X,z,.93*radius,.010,angle+.15,TAU/points-.3,9,bright,base,a*.73);
  }
 }
 void motes(Vec3 origin,double t,double radius,double h,int count,int bright,int base,double alpha,int seed){
  if(alpha<.012||origin.distanceToSqr(b.eye)>32*32)return;
  if(origin.distanceToSqr(b.eye)>13*13)count=(count+1)/2;
  for(int j=0;j<count;j++){
   int k=seed+j*211;double u=(t*(.022+.018*noise(k))+noise(k+19))%1;
   double a=TAU*noise(k+2)+1.15*u,pow=alpha*sin(u*PI),size=(.016+.037*noise(k+7))*min(1,radius*1.65);
   var q=origin.add(flat(a).scale(radius*(.55+.45*noise(k+5))*(1-.18*u))).add(0,h*u,0);
   if(j%3==0)b.star(q,size*1.46,bright,pow,.12+u);
   else b.facet(q,new Vec3(cos(a)*size*.44,size*2,sin(a)*size*.44),size*.55,bright,base,pow);
  }
 }
 void ribbon(Vec3 from,Vec3 to,double t,double r,int bright,int base,double opacity,int strands){
  Vec3 d=to.subtract(from);double length=d.length();if(length<.1||opacity<.018)return;
  Vec3 n=d.scale(1./length),s=side(n),q=s.cross(n);
  for(int j=0;j<strands;j++){
   double shift=TAU*j/strands+t*.28;
   b.cut(u->orbit(from.add(d.scale(u)),s,q,shift+u*5.7,r*sin(PI*u)),0,1,.015+.02*r,bright,base,opacity,15);
   double k=(t*.095+j*.47)%1.;
   b.star(orbit(from.add(d.scale(k)),s,q,shift+k*5.7,r*sin(PI*k)),.06,bright,opacity,shift);
  }
 }
 void spirit(Entity ent){
  var at=pos(ent);double age=ent.tickCount+dt;
  if(ent instanceof IceSpan span){
   double left=span.remaining()-dt;
   // Feet walk at y + .16. Only the small perimeter teeth reach the top
   // of the model: align the actual sheet with the collision plane.
   double time=left<11?2.79-left*.071:min(1.75,age*.11+.08);
   var deck=at.add(0,.127,0);
   mesh.place("lord_bridge",deck,1.27,1.06,.625,PI-toRadians(span.getYRot()),0,0,0,time,.985,true);
   if(left<=40||age<17)motes(at,age,.53,.42,7,CORE[0],RIM[0],.83,6);
   // Two brief flashes run along the rim before the physical deck expires.
   double warning=max(0,1-min(abs(left-30),abs(left-14))/6);
   if(warning>0){
    var across=flat(PI-toRadians(span.getYRot())).scale(.475);
    var forward=across.cross(Y);
    for(int sign:new int[]{-1,1}){
     var edge=at.add(0,.177,0).add(across.scale(sign));
     b.line(edge.subtract(forward),edge.add(forward),.026,.026,WHITE,warning,warning);
     b.star(edge,.155,CORE[0],warning,age*.1);
    }
   }
   return;
  }
  if(!(ent instanceof Eidolon x)||x.kind()==Chapters.COPY)return;
  int kind=x.kind();Vec3 motion=new Vec3(x.getX()-x.xo,x.getY()-x.yo,x.getZ()-x.zo);
  double left=x.remaining()-dt,life=ease((age+1)/6)*ease((left+1)/8);
  double angle=PI-toRadians(net.minecraft.util.Mth.rotLerp(dt,x.yBodyRotO,x.yBodyRot));
  double speed=motion.horizontalDistance();
  boolean wolf=kind==56,bear=kind==155,crow=kind==Eidolon.CROW,shade=kind==157;
  if(crow||shade||bear)angle=PI-toRadians(x.getViewYRot(dt));
  String name=switch(kind){case 56->"wolf";case 155->"bear";case 157->"guard";case Eidolon.CROW->"raven";default->"illusion";};
  int bright=shade?CORE[4]:CORE[2],base=shade?RIM[4]:RIM[2];
  int gift=x.gift();
  if(wolf&&gift>0||kind==53&&gift==11){
   int id=Weave.first[gift];base=rim(id);bright=light(id);
  }else if(kind==Eidolon.GUIDE){base=COPPER;bright=GOLD;}
  double size=wolf?1.12:bear?1.36:crow?.97:shade?1.16:1.13;
  double beat=x.beat()-now,window=wolf?13:shade?14:18;
  int action=shade&&age<13?3:beat>0&&(wolf||bear||shade||crow)?2:speed>.045&&(bear||wolf||shade)?1:0;
  var clip=SpellMesh.models.get(name).motion[action];
  double clock=action==3?age*.05:action==2?clip.seconds()*sat(1-beat/window):(age*.05)%clip.seconds();
  if(action==1)clock=(x.walkAnimation.position(dt)*(bear?.115:.078))%clip.seconds();
  double lift=(crow?.075:.03)+.022*sin(age*.19);
  mesh.spirit=true;mesh.halo=bright;mesh.bottom=(float)(at.y+lift-b.eye.y);
  mesh.sweep=(float)((age*.025+x.getId()*.19)%2.8-.45);
  mesh.place(name,at.add(0,lift,0),size,angle,0,crow?sin(age*.16)*.15:0,action,clock,life*(shade?.87:.81),true);
  mesh.spirit=false;
  var origin=at.add(0,x.getBbHeight()*.53,0);
  motes(at,age,x.getBbWidth()*.69,x.getBbHeight()*1.14,crow?6:11,bright,base,life*.73,x.getId());
  b.flash(origin,.67*size,base,.16*life);
  Vec3 direction=new Vec3(-sin(angle),0,-cos(angle));
  if(wolf||bear||crow){
   Vec3 side=direction.cross(Y);
   var drift=motion.scale(-1).scale(3).add(direction.scale(-.62*size));
   final int shadeBase=base,glint=bright;
   for(int j=0;j<3;j++){
    var start=origin.add(side.scale((j-1)*.14*size)).add(0,.17*size,0);
    double wave=age*.205+j*2.15;
    b.cut(u->start.add(drift.scale(u)).add(0,.15*sin(wave+u*5)+u*.28,0).add(side.scale(.25*u*cos(u*5+wave))),0,1,.04*size,glint,shadeBase,.64*life,12);
   }
   if(wolf&&gift>0)resonance.familiar(gift,origin,direction,age,life);
   if(bear&&beat>0)seal(at,1.18,age*.012,6,bright,base,life*sin(PI*sat(beat/18)));
  }else if(!shade){
   if(kind==53&&gift==11)resonance.familiar(gift,origin,direction,age,life);
   seal(at,.52,age*.027,4,bright,base,.56*life);
  }
  if(shade&&beat<=0){
   Entity foe=x.opponent();
   if(foe!=null&&foe.isAlive()&&x.hasLineOfSight(foe)){
    var target=foe==self?front(.20,-.13):center(foe);
    Vec3 knot=origin.add(0,.21,0);
    // Follows the living target, breaks at the start of the command.
    ribbon(target,knot,age,.068,0xc0ffcb,0x52d897,.70*life,2);
    b.star(knot,.14,0xb1ffd5,.9*life,age*.085);
   }
   b.cut(u->origin.add(0,.35-u*1.16,0).add(flat(u*3.85+age*.117).scale(.34+.22*u)),0,1,.038,bright,base,life*.73,18);
  }
  if(shade&&beat>0){
   Vec3 side=direction.cross(Y);double t=sat((window-beat)/window);
   b.cut(u->origin.add(direction.scale(.62+1.24*sin(u*PI))).add(side.scale(1.3*(u-.5))).add(0,.96-1.6*u,0),
     sat((t-.53)*3.2),sat((t-.25)*3.2),.19,bright,base,life,25);
  }
 }
 void draw(SpellView.Key key){
  Omen m=key.cue();int id=m.spell(),phase=m.phase();
  double age=max(0,now-key.start()),left=m.ticks()-age;
  if(left<=0||phase==INFO&&age>=7)return;
  Entity src=l.getEntity(m.actor()),dst=l.getEntity(m.target());
  Vec3 a=m.a(),end=m.b();
  if(min(a.distanceToSqr(b.eye),end.distanceToSqr(b.eye))>54*54&&(dst==null||dst.distanceToSqr(b.eye)>54*54))return;
  int c=light(id),r=rim(id),v=m.variant();double f=sat(age/m.ticks()),fade=ease((age+.7)/3)*ease(left/4);
  switch(phase){
   case WIND->{if(src!=null)wind(m,src,dst,age,f,c,r);}
   case RELEASE->{
    if(src!=null&&!Arcana.attack(id)){
     var h=hand(src,1);
     b.plume(h,src.getViewVector(dt),age,id,9,src==self?.32:.64,c,r,school(id)==0);
     if(id==68||id==75||id==62||id==51||id==154||id==155||id==157)seal(pos(src),.57+.39*out(f),f*.46,6,c,r,fade*.9);
    }
   }
   case FLY->bolt(m,age,f,c,r);
   case AURA->aura(m,src,dst,age,left,c,r);
   case CONTACT->strike(m,src,dst,age,f,fade,c,r);
   case PULSE->pulse(m,age,f,fade,c,r);
   case LINK,COMMAND->link(m,src,dst,age,f,fade,c,r);
   case PASSIVE,INFO,IMPRINT,RECALL->token(m,src,dst,age,f,fade,c,r);
   case LAND->b.flash(a,.44+f*.42,r,.41*(1-ease(f)));
   case STOP->b.plume(a.add(0,-.32,0),Y,age,id,11,.46,c,r,true);
   case MARK->{
    if(id==43){
     var dir=m.b().subtract(a).normalize();
     var normal=dir.scale(dir.dot(b.eye.subtract(a))>0?.285:-.285);
     resonance.flake(a.add(normal).add(0,1.22,0),side(dir),Y,.54,age,true,fade);
    }else if(id==51&&dst!=null&&v>0){
     boolean personal=dst==self;
     var axis=dst.getViewVector(dt);
     var at=personal?front(-.46,-.19):center(dst).add(axis.multiply(1,0,1).scale(.65)).add(0,.26,0);
     resonance.bud(at,v,personal?.175:.98,age,fade);
    }
   }
   case COMBO->{
    if(v<=0||v>=Weave.first.length)return;
    boolean ground=v==1||v==5||v==7;
    boolean mine=!ground&&self!=null&&dst==self;
    Vec3 at=ground||dst==null?a:mine?front(.22,-.16):center(dst);
    double scale=mine?.163:.78;
    Vec3 source=v==14?a:(src==null?m.b():src==self?front(-.24,-.17):center(src));
    if((v==4||v==8||v==13)&&!mine)icon("shadelink",at.add(0,scale*.79,0),scale*.48,PI*f,f*1.44,.78*fade);
    resonance.burst(v,source,at,scale,age,f,fade);
   }
  }
 }
 void wind(Omen m,Entity src,Entity dst,double age,double f,int c,int r){
  int id=m.spell();Vec3 target=dst==null?m.b():center(dst);
  double amp=ease(f*3),size=src==self?.46:1.;
  var h=hand(src,1);var forward=src.getViewVector(dt);
  var tangent=side(forward);var upper=tangent.cross(forward).normalize();
  double spiral=age*.146+f*3;
  for(int j=0;j<2;j++){
   var at=j==0?h:hand(src,-1);double sign=j==0?1:-1;
   double rad=(.14+.068*amp)*size;
   b.flash(at,.37*size,r,.32*amp);
   band(at,tangent,upper,rad,.013*size,spiral*sign,TAU*.81,18,c,r,amp*.94);
   band(at,tangent,upper,rad*.81,.008*size,PI-spiral*sign,TAU*.48,11,WHITE,c,.87*amp);
   b.star(orbit(at,tangent,upper,sign*spiral+1.6,rad),.079*size,c,amp,age*.09);
  }
  if(id==41||id==58){
   // A diagonal silhouette beside the casting hand settles onto the aim line.
   double a=ease(f*.99),k=ease((f-.65)/.35);
   var d=forward.add(tangent.scale(-.43*(1-k))).add(upper.scale(.45*(1-k))).normalize();
   var at=h.add(forward.scale(.34+.38*a)).add(upper.scale(.05+.065*a)).add(tangent.scale(.25-.11*k));
   mesh.place(id==41?"lance":"ember",at,(id==41?.65:.44)*(.65+.35*a),yaw(d),pitch(d),age*.22,0,age*.05,amp,false);
   b.flash(at,.38,r,.25*amp);ribbon(hand(src,-1),at,age,.072,c,r,amp*.65,2);
  }else if(id==43||id==49||id==44||id==63){
   double radius=id==44||id==63?3:id==49?.79:1.5;
   if(id==43){
    var u=side(target.subtract(m.a()).normalize());
    var base=target.add(0,.05,0);
    b.line(base.subtract(u.scale(radius)),base.add(u.scale(radius)),.017,.017,c,amp,amp);
    motes(base,age,1.21,.56,10,c,r,amp,id);
    if(f>.58)mesh.place("wall",target,1.875,yaw(target.subtract(m.a())),0,0,0,(f-.58)*.42,amp,true);
   }else{
    seal(target,radius,.14*age/m.ticks(),id==49?4:8,c,r,amp*.88);
    if(id==44&&f>.69)mesh.place("circle",target,3.8,2.7,3.8,yaw(target.subtract(m.a())),0,0,0,(f-.69)/.31*.32,1,true);
    if(id==63){
     double drop=ease((f-.52)/.48);
     var meteor=target.add(0,3.79-3.54*drop,0);
     mesh.place("meteor",meteor,1.08,age*.157,age*.055,age*.21,0,age*.05,ease((f-.11)/.34),false);
     b.flash(meteor,1.12,r,.45*amp);
     for(int j=0;j<6;j++){
      var pillar=meteor.add(flat(j*TAU/6+age*.08).scale(.52));
      double high=.54+drop*1.22;
      b.cut(u->pillar.add(0,u*high,0).add(flat(jPhase(pillar,age,u)).scale(.16*u)),0,1,.082,c,r,amp*(.3+.7*drop),13);
     }
    }
   }
  }else if(id==75){
   seal(pos(src),6,f*.28,12,c,r,amp*.72);motes(pos(src),age,1.7,2.1,29,c,r,amp,id);
   mesh.place("dawn",pos(src).add(0,2.55,0),1.25,yaw(forward),0,0,0,age*.05,amp,false);
  }else if(id==57){
   // The flock converges at release, the tick of the server hit.
   var origin=src.getEyePosition(dt).add(forward.scale(.65));
   for(int j=0;j<5;j++){
    double phi=j*TAU/5+age*.19;
    double k=ease((f-.032*j)/(1-.032*j)),s=sin(k*PI);
    var offset=tangent.scale(cos(phi)*(.60+.80*s)).add(upper.scale(sin(phi)*(.44+.51*s)+s*.45));
    var at=origin.lerp(target,k).add(offset.scale(1-k*.93));
    var dir=target.subtract(at).normalize();
    double gain=amp*ease((1.05-k)*4.);
    mesh.place("raven",at,.38+.115*noise(j+44),yaw(dir),pitch(dir),.28*cos(phi),0,(age*.063+j*.22)%1.,gain*.86,false);
    b.cut(u->at.subtract(dir.scale(u*min(.89,.34+2*k))).add(0,.058*sin(u*7+age*.28),0),0,1,.028,c,r,gain*.85,10);
   }
  }else if(dst!=null&&dst!=self){
   int marks=school(id)==1?4:3;
   Vec3 normal=target.subtract(h).normalize(),u=side(normal),v=u.cross(normal);
   for(int j=0;j<marks;j++)band(target,u,v,.72-.27*out(f),.013,spiral*.35+TAU*j/marks,4.1/marks,12,c,r,amp*.8);
   if(id==65||id==69||id==70)ribbon(h,target,age,.15,c,r,amp*.6,2);
  }
 }
 static double jPhase(Vec3 x,double age,double u){return x.x*2+x.z*3+age*.35+u*5;}
 void bolt(Omen m,double age,double f,int c,int r){
  boolean ice=m.spell()==41,pulse=m.spell()==47;
  Vec3 line=m.b().subtract(m.a()),dir=line.normalize();
  var side=side(dir);var u=side.cross(dir);
  // Impulse resolves on release. The crest travels away from a line
  // which is already lit all the way to the impact point.
  if(pulse){
   double q=ease((1.-f)*1.25);
   b.line(m.a(),m.b(),.024,.056,c,.18*q,.82*q);
   ribbon(m.a(),m.b(),age,.091,c,r,q*.73,2);
  }
  double progress=pulse?out(f*2.35):sat(age*(ice?1.64:1.28)/max(.001,line.length()));
  var at=m.a().lerp(m.b(),progress);
  // Release from the right palm; the visual meets the collision ray within the first block.
  if(m.actor()==mc.player.getId()&&self!=null&&!pulse)at=at.add(b.right.scale(.22*(1-ease(age/1.1))));
  double head=yaw(dir),theta=pitch(dir),power=ease((age+.35)*1.45)*(pulse?ease((1-f)*3):1);
  mesh.place(pulse?"pulse":ice?"lance":"ember",at,pulse?.83:ice?.93:.54,head,theta,age*.36,0,age*.05,power,false);
  double trail=min(at.distanceTo(m.a())+.12,pulse?1.65:2.55);
  var start=at.subtract(dir.scale(trail));
  double radius=pulse?.38:ice?.105:.21;
  ribbon(start,at,age,radius,c,r,power,3);
  b.flash(at,.54,r,power*.40);
  if(pulse)band(at,side,u,.75,.03,age*.29,TAU,32,c,r,power);
  for(int i=0;i<8;i++){
   double a=noise(i)*TAU+age*.51,z=(age*.22+noise(i+55))%1;
   Vec3 p=orbit(at.subtract(dir.scale(trail*z)),side,u,a,radius*(.65+z));
   b.facet(p,dir.scale(.18*(1-z)),.022,c,r,power*(1-z));
  }
 }
 void aura(Omen m,Entity src,Entity dst,double age,double left,int c,int r){
  int id=m.spell(),v=m.variant();Vec3 a=m.a();
  if(m.target()>=0&&(dst==null||!dst.isAlive()))return;
  Vec3 root=dst==null?a:pos(dst),mid=dst==null?a:center(dst);
  double secs=age/20.,q=ease((age+.74)/4)*ease(left/5),phi=age*.08;
  boolean mine=dst==self&&self!=null;
  Vec3 dir=m.b().subtract(a).normalize();
  double heading=yaw(dir);
  switch(id){
   case 43,154->{
    boolean wall=id==43;
    double end=wall?3.37:2.79;
    double t=left<12?end-.05*left:min(1.7,secs+(wall?.177:0));
    mesh.place(wall?"wall":"lord_trap",a,1.875,heading,0,0,0,t,.96,true);
    Vec3 side=side(dir);
    if(wall){
     for(int j=-3;j<=3;j++){
      var tip=a.add(side.scale(j*.413)).add(0,1.63+.47*cos(j*.8),0);
      if(age<12||left<12)b.plume(tip.add(0,-.55,0),Y,age<12?age:12-left,j*209,4,.85,c,r,true);
      b.star(tip,.072,c,q*pow(max(0,cos(j+phi)),4),phi*.29);
     }
    }else{
     for(int j=0;j<2;j++){
      var p=a.add(dir.scale(j==0?.45:-.45)).add(0,.068,0);
      b.line(p.subtract(side.scale(1.46)),p.add(side.scale(1.46)),.016,.016,c,.6*q,.6*q);
     }
     motes(a,age,1.18,.88,12,c,r,q,id);
    }
   }
   case 49->{
    mesh.place("trap",a,1.,heading,0,0,0,min(1.3,secs),ease(left/6),true);
    if(v==1||v==7){
     // A charged pad stays legible after the short combo cue expires.
     int k=v==1?41:58;
     seal(a.add(0,.044,0),.81,phi*.4,8,light(k),rim(k),q);
     motes(a,age,.7,.52,16,light(k),rim(k),q,v);
     if(v==7)resonance.furnace(a.add(0,.074,0),age,q);
     else resonance.flake(a.add(0,.075,0),X,new Vec3(0,0,1),.68,age,false,q*.79);
    }else b.star(a.add(0,.182,0),.096,c,q*(.7+.3*cos(phi*1.36)),phi);
   }
   case 62->{
    mesh.place("trail",a,.51,.39,.51,heading+sin(a.z)*1.5,0,0,0,secs%2,q*.86,true);
    b.flash(a.add(0,.18,0),.47,r,.39*q);
    motes(a,age,.28,.84,4,c,r,q,id+(int)(a.z*53));
   }
   case 156->{
    double size=.59+.05*v+.09*ease(1-left/12.);
    var sun=a.add(0,1.94+.16*sin(phi*1.8),0);
    mesh.place("sun",sun,size,phi*.67,-phi*.24,0,0,secs%2,q,false);
    b.flash(sun,1.45,r,.38*q);b.star(sun,.71,c,.75*q,phi);
    seal(a,4.,phi*.046,12,c,r,q*(left<20?.93:.55));
    for(int j=0;j<2;j++)band(sun,b.right,b.up,.64*size+.36,.019,PI*j+phi,2.1,18,c,r,q);
    motes(a,age,1.52,2.63,19,c,r,q,id);
   }
   case 58->{
    if(v==3){
     for(int j=0;j<11;j++){
      var puff=root.add(flat(phi*.36+j*2.4).scale(.7)).add(0,.32+(age*.041+j*.46)%1.21,0);
      b.flash(puff,.43+.09*cos(j),j%2==0?0xc1e9fa:0x9ca8ce,(mine?.105:.29)*q);
     }
    }else{
     for(int j=0;j<5;j++){
      double s=phi*1.34+j*TAU/5;
      var p=root.add(flat(s).scale(.37)).add(0,.19+.42*(.5+.5*cos(s*3.1)),0);
      b.flash(p,.33,r,.34*q);b.facet(p,Y.scale(.35+.16*sin(phi*2+j)),.068,c,r,q);
     }
     motes(root,age,.53,1.78,15,c,r,q,id);
    }
   }
   case 41,64,59->{
    double h=dst.getBbHeight();var mark=root.add(0,h+.25+.061*sin(phi),0);
    if(mine)mark=front(.29,.06);
    double size=mine?.095:.29;
    if(id==41){
     icon("shatter",mark,size,phi*.27,secs%2,q);
     if(!mine)for(int j=0;j<3;j++){
      var u=flat(TAU*j/3+phi*.31);
      var p=mid.add(u.scale(dst.getBbWidth()*.54));
      for(int k=0;k<4;k++){
       var w=p.add(u.cross(Y).scale(k%2==0?.103:-.086)).add(0,-.118,0);
       b.line(p,w,.017,.007,j%2==0?c:WHITE,.86*q,.68*q);p=w;
      }
     }
    }else if(id==64){
     icon("hex",mark,size,.095*sin(phi),secs%2,q);
     band(mid,X,new Vec3(0,0,1),.54,.013,phi,TAU,32,c,r,.6*q);
    }else{
     var fuse=root.add(0,h*.78,0);
     band(fuse,b.right,b.up,.62,.03,phi,TAU*left/m.ticks(),36,c,RIM[4],q);
     b.star(orbit(fuse,b.right,b.up,phi,.62),.13,c,q,phi);
    }
    b.flash(mark,size*1.18,r,.38*q);
   }
   case 69->{
    // One articulated chain from the ground to each wrist.
    for(int j=0;j<3;j++){
     double ang=TAU*j/3+.34;
     Vec3 base=root.add(flat(ang).scale(.72)).add(0,.025,0);
     Vec3 wrist=mid.add(flat(ang+.59).scale(.39)).add(0,.07+.08*sin(phi+j),0);
     Vec3 axis=wrist.subtract(base);
     double roll=atan2(axis.z,axis.x);
     mesh.place("chains",base.lerp(wrist,.5),.41,axis.length()/1.6,.41,-roll,0,-acos(axis.y/axis.length()),0,secs%2,q,false);
     b.star(wrist,.088,c,q,phi);
    }
    seal(root,.74,0,6,c,r,.65*q);
   }
   case 40,51,55,68,70,71,74,75,155,158->{
    boolean hidden=mine&&(id==74||id==68);
    if(id==71){
     mesh.place("spring",root,.91,.98,.91,phi*.16,0,0,0,secs<2.8?secs:1+secs%1,q,true);
     seal(root,.86,-phi*.33,6,c,r,q*.76);
     motes(root,age,.54,1.7,17,c,r,q,id);
     if(age%20<6){double pct=(age%20)/6;band(root.add(0,.08+pct,0),X,new Vec3(0,0,1),.48+.23*pct,.016,phi,TAU,26,c,r,q*(1-pct));}
    }else if(id==70){
     var at=mine?front(-.39,-.15):mid.add(b.right.scale(-.48)).add(0,.64+.055*sin(phi),0);
     resonance.lunar(at,mine?.074:.23,age,q);
    }else if(id==74||id==68){
     double rot=dst==null?0:PI-toRadians(dst.getViewYRot(dt));
     var back=new Vec3(sin(rot),0,cos(rot));
     if(!hidden){
      mesh.place(id==74?"guardian":"veil",mid.add(back.scale(.32)).add(0,.37+.048*sin(phi),0),id==74?1.65:1.04,rot,0,0,0,secs<1.78?secs:.88+secs%1,q,false);
     }else{
      for(int j:new int[]{-1,1}){
       var p=front(j*.51,-.14);
       b.flash(p,.15,r,.23*q);
       for(int i=0;i<4;i++)b.facet(p.add(b.up.scale(.029*i)).add(b.right.scale(j*i*.019)),b.up.add(b.right.scale(j)).scale(.039),.012,c,r,q*.8);
      }
     }
     motes(root,age,.66,1.74,16,c,r,q,id);
    }else if(id==158){
     if(v==1&&src!=null&&src!=dst){
      Vec3 source=src==self?front(.23,-.14):center(src);
      var dest=mine?front(-.26,-.17):mid;
      ribbon(source,dest,age,.12,c,r,.68*q,2);
      for(int j=0;j<4;j++){
       double k=(age*.031+j*.25)%1;
       var sparkle=source.lerp(dest,k).add(0,.1*sin(k*PI),0);
       b.star(sparkle,.087,GOLD,sin(PI*k)*q,age*.22);
      }
     }
     var at=mine?front(-.43,-.14):root.add(0,2.27+.11*sin(phi),0);
     icon("star",at,mine?.115:.59,phi*.17,secs%2,q);b.flash(at,mine?.146:.52,c,.29*q);
    }else if(id==75){
     motes(root,age,.83,2.1,17,c,r,q,id);
     var at=mine?front(0,.27):root.add(0,2.21,0);icon("dawn",at,mine?.18:.61,0,secs,q);
    }else{
     String shape=switch(id){case 40->"focus";case 51->"barrier";case 55->"swap";case 155->"shield";default->"light";};
     var axis=dst.getViewVector(dt);
     var at=mine?front(-.46,-.19):mid.add(axis.multiply(1,0,1).scale(.65)).add(0,.26,0);
     double time=id==51?.37+min(.98,secs):secs%2;
     if(mine)icon(shape,at,.162,0,time,.86*q);
     else mesh.place(shape,at,id==51?.97:.66,yaw(axis),0,0,0,time,q*.84,false);
     if(!mine)band(mid,X,new Vec3(0,0,1),.7,.019,phi,TAU*.76,32,c,r,.72*q);
     else b.flash(at,.14,r,.17*q);
    }
   }
  }
 }
 void strike(Omen m,Entity src,Entity dst,double age,double f,double power,int c,int r){
  Vec3 at=m.a();int id=m.spell(),v=m.variant();
  if(dst==self&&self!=null)at=front(.18,-.21);
  var dir=m.b().subtract(at).normalize();
  boolean melee=Arcana.attack(id)||id==152;
  b.plume(at,dir,age,id*77+m.target(),melee?24:16,dst!=null&&dst==self?.46:1.,c,r,school(id)==0||id==69);
  if(melee){
   Vec3 normal=side(dir),lift=normal.cross(dir).normalize();
   Vec3 pivot=at.add(dir.scale(.29));
   int blades=id==66?3:1;
   double tail=ease((f-.25)/.64),head=out(f/.48);
   for(int j=0;j<blades;j++){
    double shift=(j-1)*.18;
    b.cut(u->pivot.add(normal.scale(1.42*(u-.5)+shift)).add(lift.scale((u-.52)*1.45-shift)).add(dir.scale(.34*sin(u*PI))),tail,head,id==66?.082:.15,c,r,power,24);
   }
   String shape=id==152?(v==2?"blade_sun":"blade"):SpellMesh.clip(id);
   mesh.place(shape,pivot,.66,yaw(dir),-.25,.93-.91*f,0,age*.05,power*.71,false);
  }else if(id==45||id==59||id==64){
   icon(SpellMesh.clip(id),at,.83+.17*out(f),f*.52,age*.05,power*.91);
   if(id==45)for(int j=0;j<11;j++){
    var s=flat(TAU*j/11);var p=at.add(s.scale(out(f)*1.27)).add(0,age*.13*noise(j)-f*f*.83,0);
    mesh.place("shard",p,.21-.12*f,yaw(s),f*3+j,.7,0,0,power,false);
   }
  }else if(id==56||id==157){
   for(int j=0;j<3;j++){
    double offset=.17*(j-1);
    var origin=at.add(b.right.scale(offset));
    b.cut(u->origin.add(b.right.scale((u-.5)*.51)).add(b.up.scale(.75*(.5-u))),ease((f-.16)/.68),out(f/.34),.043,c,r,power,15);
   }
  }else if(id==43||id==51||id==74||id==155){
   band(at,b.right,b.up,.1+.48*out(f),.019,age*.07,TAU,32,c,r,power);
  }
 }
 void pulse(Omen m,double age,double f,double power,int c,int r){
  int id=m.spell(),v=m.variant();Vec3 a=m.a();
  if(v==-1){b.plume(a,Y,age,id,9,.53,c,r,id==41);return;}
  double rad=switch(id){case 44,63->3;case 49->.86;case 75->6;case 156->v;case 53->v==11?2.:.68;default->.67;};
  b.plume(a.add(0,.1,0),Y,age,id*111,rad>=2?28:12,rad>=2?1.95:.87,c,r,school(id)==0);
  if(id==43&&v==5){motes(a,age,1.21,2.4,22,CORE[5],c,power,id);return;}
  if(id==44){
   mesh.place("circle",a,3.8,2.7,3.8,yaw(m.b().subtract(a)),0,0,0,.32+age*.05,1,true);
   for(int j=0;j<12;j++){
    var p=a.add(flat(j*PI/6).scale(2.42));
    b.plume(p,Y,age-j%4,j*29,5,1.24,c,r,true);
   }
  }
  if(id==75){
   for(int j=0;j<9;j++){
    var s=flat(j*TAU/9+.28);var start=a.add(s.scale(.39));
    double k=sat((f-(j%3)*.035)*1.12);
    var top=start.add(s.scale(1.02+out(k)*3.76)).add(0,1.58*sin(k*PI)+.17,0);
    b.cut(u->start.lerp(top,u).add(0,.90*sin(u*PI),0),k*k,1,.041,c,r,power,20);
    b.star(top,.17,GOLD,power,k);
   }
  }
  if(id==63||id==156){
   for(int j=0;j<14;j++){
    var q=flat(j*TAU/14);
    double k=noise(j+32),t=sat(f*1.5-.24*k);
    var foot=a.add(q.scale((.1+.89*k)*rad*out(t))).add(0,.04,0);
    var peak=foot.add(q.scale(.33)).add(0,(.72+k*1.31)*sin(t*PI),0);
    b.line(foot,peak,.21*(1-t),.002,r,.87*power,.18*power);
    b.line(foot,foot.lerp(peak,.78),.093*(1-t),0,c,.98*power,.28*power);
    b.star(peak,.095,c,power,age*.41+j);
   }
   b.flash(a.add(0,.6,0),rad*.56,r,.52*(1-f));
  }
  if(id==49){
   mesh.place("trap",a,1.,yaw(m.b().subtract(a)),0,0,0,1.42+age*.05,power,true);
   if(v>0)seal(a,.86,age*.075,6,v==1?CORE[0]:CORE[3],v==1?RIM[0]:RIM[3],power);
  }
  if(id==75){
   for(int j=0;j<8;j++){
    var q=flat(j*TAU/8);
    var base=a.add(q.scale(5.83));
    b.line(base,base.add(0,2.3*ease(f*2),0),.13,.027,c,.56*power,0);
    b.star(base.add(0,.13+.99*f,0),.16,c,power,age*.33);
   }
  }
  seal(a,max(.15,rad*out(f*1.42)),f*.17,rad<1?4:8,c,r,power*.88);
 }
 void link(Omen m,Entity src,Entity dst,double age,double f,double power,int c,int r){
  int id=m.spell(),v=m.variant();Vec3 a=m.a(),end=m.b();
  boolean onSelf=src==dst&&src!=null;
  if(id==57){
   // After contact, banking silhouettes peel off. No second charge.
   Vec3 u=end.subtract(a).normalize(),side=side(u);
   for(int j=0;j<5;j++){
    double k=sat((f-.027*j)*1.13),s=sin(k*PI),p=j-2,dir=j%2==0?1:-1;
    var at=end.add(side.scale((p*.76+.24*dir)*out(k))).add(0,(.96+noise(j)*1.6)*k,0).add(u.scale(.87*k));
    var d=u.scale(.39).add(side.scale((p*.38+.2*dir)*(1-k))).add(0,.22+.62*k,0).normalize();
    mesh.place("raven",at,.41+.10*noise(j+44),yaw(d),pitch(d),(k-.5)*p,0,(age*.065+j*.21)%1.,s*.84,false);
    b.cut(t->at.subtract(d.scale(t*.73)).add(0,.07*sin(t*7+age*.28),0),0,1,.027,c,r,power*s,10);
   }
   return;
  }
  if(id==55){
   var d=end.subtract(a).normalize();var x=side(d);
   for(int j=0;j<2;j++){
    var point=(j==0?a:end).add(0,1.02,0);
    mesh.place("swap",point,1.1,yaw(d),0,age*.18,0,age*.05,power*.65,false);
    b.plume(point,d,age,id*j,14,1.4,c,r,true);
   }
   for(int j=0;j<2;j++){
    int sign=j==0?-1:1;
    b.cut(t->m.a().lerp(m.b(),t).add(0,.8+.32*sin(PI*t),0).add(x.scale(.5*sign*sin(PI*t))),f*f,out(f),.085,c,r,power,22);
   }
   return;
  }
  if(id==71&&v==12){
   var endPos=dst!=null&&dst==self?front(.19,-.16):dst==null?end:center(dst);
   var orb=a.lerp(endPos,ease(f)).add(0,.48*sin(PI*f),0);
   resonance.flower(orb,.145,age*.18,power);
   b.cut(t->m.a().lerp(endPos,ease(t)).add(0,.48*sin(PI*t),0),max(0,f-.32),f,.022,IVORY,GOLD,power,12);return;
  }
  if(onSelf&&id>=70&&id<=74){
   if(dst==self){
    a=front(-.43,-.23);end=front(.42,-.22);
   }else{
    a=center(dst).add(-.58,.04,0);end=center(dst).add(.58,.04,0);
   }
  }
  if(id==70||id==73||id==74||id==71||id==158){
   Vec3 at=dst==self?front(.01,-.19):end;
   if(id==70||id==73){
    icon(SpellMesh.clip(id),at,dst==self?.16:.68,f*.51,age*.05,power);
    b.flash(at,dst==self?.18:.61,c,.39*power);
    motes(at.add(0,-.35,0),age,dst==self?.17:.61,.88,12,c,r,power,id);
   }

  }
  if(id==65||id==67||id==61){
   var orb=a.lerp(end,ease(f)).add(0,.52*sin(f*PI),0);
   icon(SpellMesh.clip(id),orb,id==65?.42:.31,age*.2,age*.05,power);
   b.flash(orb,.34,r,power*.46);
  }
  if(id==45||id==155||id==157) b.plume(end,Y,age-3,id,11,.74,c,r,true);
  ribbon(a,end,age,id==65?.32:.16,c,r,power,id==65?3:2);
 }
 void token(Omen m,Entity src,Entity dst,double age,double f,double power,int c,int r){
  int id=m.spell();Vec3 a=m.a();
  if(m.phase()==RECALL){
   seal(a,.43,age*.072,4,c,r,power);b.star(a.add(0,.17,0),.16,c,power,age*.11);return;
  }
  if(m.phase()==IMPRINT){
   if(id==50||id==153||id==152&&m.target()<0){
    mesh.place(id==50?"inscription":id==152?(m.variant()==4?"blade_sun":"blade"):"forge",a,.67,id==153?.045*sin(age*.131):age*.065,0,0,0,(age*.05)%2,power,true);
    seal(a,.63,age*.044,8,c,r,power);motes(a,age,.53,1.05,16,c,r,power,id);
   }else if(id==152&&dst!=null){
    icon(m.variant()==2?"blade_sun":"blade",center(dst).add(0,1.35,0),.38,-.55,0,power);
   }else{
    seal(a,.84,age*.091,6,c,r,power);b.plume(a,Y,age,id,19,1.35,c,r,true);
   }
   return;
  }
  if(m.phase()==INFO){
   if(age>=7||!SpellView.looking(mc,dst))return;
   var pos=center(dst).add(0,dst.getBbHeight()*.5+.64,0);
   icon(id==72?"artifact":"recognition",pos,.28,0,(now*.05)%2.,.78);return;
  }
  if(src==null||!Arcana.magic(id))return;
  String name=id>=152?switch(id){case 152->"blade";case 153->"forge";case 154->"shard";case 155->"raven";case 156->"sun";case 157->"skull";default->"star";}:SpellMesh.clip(id);
  var at=src==self?front(-.61,-.085+.043*f):hand(src,-1).add(0,.31,0);
  double size=(src==self?.067:.33)*(id==46?.51:1);
  icon(name,at,size,.22*sin(f*PI),age*.05,power*.93);
  b.flash(at,size,r,power*.36);
  band(at,b.right,b.up,.95*size,.064*size,age*.14,TAU*.74,16,c,r,power);
 }
}
