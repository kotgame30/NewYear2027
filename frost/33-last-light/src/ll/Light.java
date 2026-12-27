package fw.ll;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.*;
import java.util.*;
import static java.lang.Math.*;
import static fw.ll.Actor.*;
import static fw.ll.Combat.*;
import static fw.ll.Visual.*;
final class Light{
 final Actor a;final String k;final float f,t;final Clip c; final Vec3 p,v,start,eye;final PoseStack.Pose mat;final MultiBufferSource buffers;
 static final ResourceLocation white=tex("white"),rose=tex("rose");
 static final ResourceLocation[] fx={tex("f0"),tex("f1"),tex("f2"),tex("f3"),tex("f4"),white};
 static final int snow=0xffcffaff,gold=0xffffb955,cyan=0xff57ceff;
 static final Vec3 up=new Vec3(0,1,0);
 final Blend blend;
 // Only the stationary rose projection uses this cache. Recheck on movement, aim or tick.
 static final class Sight{
  final byte[] bits=new byte[152];int tick=-1;float yaw;Vec3 base;
  boolean clear(Actor actor,Vec3 p,Vec3 q,int slot){
   if(tick!=actor.tickCount||yaw!=actor.angle()||p.distanceToSqr(base)>.0004){
    Arrays.fill(bits,(byte)0);tick=actor.tickCount;yaw=actor.angle();base=p;
   }
   if(bits[slot]==0)bits[slot]=(byte)(visible(actor,p.add(0,1.51,0),q)?1:2);
   return bits[slot]==1;
  }
 }
 Light(Actor actor,float frame,float partial,Clip clip,PoseStack.Pose pose,MultiBufferSource b,Blend blend){
  this.blend=blend;
  a=actor;f=frame;t=partial;c=clip;k=a.clip();p=a.getPosition(t);v=dir(a.angle());start=a.point(ORIGIN);mat=pose;buffers=b;
  eye=net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
 }
 void vertex(VertexConsumer b,Vec3 q,int color,float u,float y){
  b.addVertex(mat.pose(),(float)(q.x-p.x),(float)(q.y-p.y),(float)(q.z-p.z)).setColor(color).setUv(u,y).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(mat,0,1,0);
 }
 void quad(Vec3 q,Vec3 x,Vec3 z,ResourceLocation id,int color,float u,float w,float y,float h){
  var b=buffers.getBuffer(RenderType.entityTranslucent(id));
  vertex(b,q.subtract(x).subtract(z),color,u,y);vertex(b,q.add(x).subtract(z),color,w,y);
  vertex(b,q.add(x).add(z),color,w,h);vertex(b,q.subtract(x).add(z),color,u,h);
 }
 void line(Vec3 x,Vec3 y,double size,int color){
  Vec3 d=y.subtract(x).scale(.5);if(d.lengthSqr()<1.e-8)return;
  quad(x.add(d),d,d.cross(eye.subtract(x)).normalize().scale(size),white,color,0,1,0,1);
 }
 void star(Vec3 q,double r,int color){
  if(a.kind==5)r=min(r,.061*eye.distanceTo(q));
  Vec3 x=eye.subtract(q).cross(up).normalize().scale(r);
  line(q.subtract(x),q.add(x),r*.069,color);line(q.add(0,-r*1.25,0),q.add(0,r*1.25,0),r*.069,color);
  line(q.subtract(x.scale(.38)),q.add(x.scale(.38)),r*.147,-1);
 }
 void chips(Vec3 q,double age,int n,int color,int tile){
  if(age<0||age>24)return;Random rnd=new Random(a.getId()*31L);
  for(int j=0;j<n;j++){
   double theta=rnd.nextDouble()*6.283,h=age-rnd.nextDouble()*2,r=.035+rnd.nextDouble()*.068,u=.03+rnd.nextDouble()*.115;
   if(h<0)continue;
   Vec3 x=q.add(cos(theta)*r*h,h*(u-.007*h),sin(theta)*r*h);
   if(x.y<q.y-.36)continue;
   Vec3 d=new Vec3(sin(theta)*.05,.11*cos(h*.43+theta),cos(theta)*.05).scale((1-h/26)*(a.kind==5?1.66:1));
   if(a.kind==5)line(x.subtract(d),x.add(d),.024,j%2==0?color:snow);
   else quad(x,eye.subtract(x).cross(up).normalize().scale(.074),d,fx[a.kind],color,tile*.25f,(tile+1)*.25f,1,0);
  }
 }
 Vec3 socket(float tick,int i){var q=c.at(tick,i);Vec3 base=a.kind==5?start:p;
  if(a.kind==5&&Hunt.dash(a)>0)base=start.add(v.scale(Hunt.dash(a)*Hunt.glide(tick)));
  return local(base,v,q.x,q.y,q.z);}
 Vec3 pos(double x,double forward,double y){return local(p,v,x,-forward,y);}
 void arc(int lo,int hi,int count,int color){
  if(f<lo||f>hi+5)return;
  for(int j=0;j<count;j++)for(int h=max(lo,(int)f-4);h<=min((int)f,hi);h++){
   double s=1-(f-h)/6;Vec3 x=socket(h-1,j),y=socket(h,j);
   line(x,y,.039*s,(color&0xffffff)|((int)(210*s)<<24));if(f-h<2)line(x,y,.012,-1);
  }
 }
 void draw(){
  int i=a.kind;
  float impact=a.now()+t-a.getEntityData().get(HIT);
  if(impact>=0&&impact<22){
   Vec3 q=a.point(IMPACT);
   if(k.equals("breach")&&a.getEntityData().get(MIRROR)>=0)shatter(q,impact,a.getEntityData().get(MIRROR));
   else chips(q,impact*1.5,15,i==1?gold:cyan,i==1?0:1);
   if(impact<5)star(q,.34*(1-impact/5),snow);
  }
  if(k.equals("death")){chips(p.add(0,.57,0),f-15,19,i==1?gold:snow,3);if(i==5)chips(p.add(0,.18,0),f-60,62,cyan,0);return;}
  if(a.keeper()&&p.distanceToSqr(eye)<324){
   double h=i==1?2.16:2.09;
   for(int j=0;j<3;j++){
    double r=(a.tickCount+t)*.067+j*PI*2/3;
    star(pos(.44*cos(r),.44*sin(r),h+.08*sin(r*2)),.084,gold);
   }
  }
  if(i==0){
   if(k.equals("feint")||k.equals("bite")||k.equals("miss")){
    if(f>6&&f<16)star(socket(f,0),.14,snow);arc(13,k.equals("feint")?17:22,2,snow);
    if(k.equals("miss"))chips(pos(0,.76,.14),f-23,12,-1,2);
   }
   if(k.equals("wake")||k.equals("hurt")||k.equals("listen"))chips(p.add(0,.76,0),f-6,9,-1,k.equals("hurt")?3:2);
  }else if(i==1){
   if(k.equals("sever")||k.equals("snare")||k.equals("miss")){
    for(int j=2;j<11;j++){float dt=f-(10+j*1.5f);if(dt>=0&&dt<14){
     Vec3 x=socket(f,j);x=new Vec3(x.x,p.y+.023+.085*sin(dt*.224),x.z);
     quad(x,new Vec3(.113,0,0),new Vec3(0,0,.124),white,0xff86705a,0,1,0,1);
    }}
    if(k.equals("snare")&&f>15&&f<32)star(socket(f,9).add(0,.15,0),.105,gold);
    if(k.equals("sever"))chips(socket(30,10),f-30,22,-1,1);
   }
   if(k.equals("brace")&&f>15&&f<42)star(pos(0,.64,.31),.11,gold);
   if(k.equals("slam"))chips(pos(0,.88,.12),f-22,22,-1,3);
   if(k.equals("stagger")||k.equals("hurt"))chips(p.add(0,1.3,0),f-2,14,-1,1);
  }else if(i==2){
   if(k.equals("dive")||k.equals("miss")){
    if(f<35&&a.getEntityData().get(MIRROR)==-2){
     Vec3 mark=a.point(END);star(mark.add(0,.07,0),.16,cyan);
     line(mark.add(0,1.8*(1-min(f/29,1)),0),mark.add(0,1.8*(1-min(f/29,1))+.22,0),.043,snow);}
    if(k.equals("miss"))chips(p,f-37,12,-1,2);
   }
   if(k.startsWith("bank")||k.equals("takeoff")||k.equals("hurt"))chips(p.add(0,.36,0),f-6,8,-1,3);
  }else if(i==3){
   if(k.equals("strike")&&f<20){
    Vec3 left=pos(-.64,2.4,.046),right=pos(.64,2.4,.046);
    for(int s:new int[]{-1,1})line(pos(.63*s,.12,.046),s<0?left:right,.012,0xc0df96d8);
    line(left,right,.018,0xd9ef96d2);
   }
   if(k.equals("slip")||k.equals("crawl")||k.equals("rush")){
    Vec3 d=k.equals("slip")?start:p.subtract(v.scale(.87));line(d.add(0,.023,0),p.add(0,.023,0),.17,0xe9121523);
    chips(p.add(0,.12,0),f%18,6,-1,2);
   }
   if(k.equals("mend"))for(int j=0;j<7;j++){
    double u=(f/32+j/7.)%1;star(pos(cos(j*5)*(.84-.66*u),sin(j*5)*(.84-.66*u),.66-.34*u),.06*sin(u*PI),gold);}
   if(k.equals("strike")||k.equals("miss"))chips(pos(0,1.95,.16),f-22,13,-1,2);
  }else if(i==4&&Set.of("charge","flash","recover").contains(k)){
   boolean charging=k.equals("charge"),keeper=a.keeper(),right=a.getEntityData().get(ECHO);
   double h=charging?min(1,f/20):k.equals("flash")?1:1-f/41;
   if(h<=.035)return;
   for(int j=0;j<9;j++){double u=(j/9.+f/38)%1;star(pos(.24*cos(7*j),-.45,2.77-.97*u),.079*h,gold);}
   int color=((int)(max(0,min(1,h))*(k.equals("flash")?229:165))<<24)|0xffffff;
   if(blend.sight==null)blend.sight=new Sight();
   Vec3 floor=charging&&f<Glasshouse.PRISM_LOCK?p:a.point(END);
   double dx=Glasshouse.CELL,dz=Glasshouse.LENS_Z/6;
   var across=new Vec3(v.z,0,-v.x).scale(dx*.502);
   var along=v.scale(dz*.502);
   for(int x=0;x<10;x++)for(int z=0;z<12;z++){
    double d=Glasshouse.LENS_MID+(z-5.5)*dz,side=(x-4.5)*dx;
    if(d>h*5.25&&charging||keeper&&Glasshouse.slit(right,side))continue;
    Vec3 q=local(floor,v,side,-d,.036);
    if(!blend.sight.clear(a,floor,q.add(0,.164,0),x*12+z))continue;
    quad(q,across,along,rose,color,x/10f,(x+1)/10f,z/12f,(z+1)/12f);
   }
   if(charging&&f>=Glasshouse.PRISM_LOCK){
    for(int tooth=0;tooth<32;tooth++){
     double theta=tooth*PI/16,theta2=theta+.142;
     if(keeper&&Glasshouse.slit(right,cos(theta+.071)*Glasshouse.LENS_X))continue;
     Vec3 left=local(floor,v,cos(theta)*Glasshouse.LENS_X,-Glasshouse.LENS_MID-sin(theta)*Glasshouse.LENS_Z,.055);
     Vec3 other=local(floor,v,cos(theta2)*Glasshouse.LENS_X,-Glasshouse.LENS_MID-sin(theta2)*Glasshouse.LENS_Z,.055);
     if(blend.sight.clear(a,floor,left,120+tooth))line(left,other,.018,tooth%4==0?snow:gold);
    }
    // Bracket the dark strip from the warm side. Reuse its neighbouring visibility rays.
    if(keeper)for(int col:new int[]{0,1}){
     double wall=dx*(1+2*col)*(right?1:-1);
     int x=(right?5:4)+(right?1:-1)*3*col;
     for(int z=0;z<12;z++){
      double d=Glasshouse.LENS_MID+(z-5.5)*dz;
      if(!Glasshouse.lit(false,false,wall,d))continue;
      Vec3 center=local(floor,v,(x-4.5)*dx,-d,.2);
      if(!blend.sight.clear(a,floor,center,12*x+z))continue;
      Vec3 q=local(floor,v,wall,-d,.066);
      line(q.subtract(along.scale(.8)),q.add(along.scale(.8)),.02,gold);
     }
    }
   }
   if(k.equals("flash"))chips(local(floor,v,0,-2,.15),f-6,28,gold,1);
  }else if(i==5)boss();
 }
 void glint(){
  for(int j=0;j<3;j++){
   Vec3 hit=Silver.preview(j,start,v);
   if(hit==null)continue;
   var pos=net.minecraft.core.BlockPos.containing(hit);
   if(!a.level().getBlockState(pos).is(net.minecraft.world.level.block.Blocks.BARRIER))continue;
   double phase=ease((f-14)/15);
   Vec3 normal=normal(j),axis=across(j),right=new Vec3(axis.z,0,-axis.x),high=normal.cross(right);
   Vec3 center=plane(j).add(high.scale(6.52-4.24*phase)).add(normal.scale(.139));
   Vec3 half=right.scale(1.957).add(high.scale(.67));
   line(center.subtract(half),center.add(half),.021,snow);
   star(center.lerp(hit,phase),.32,snow);
  }
 }
 void shatter(Vec3 hit,double age,int index){
  Vec3 n=normal(index),axis=across(index),right=new Vec3(axis.z,0,-axis.x),high=n.cross(right);
  var rand=new Random(13L+a.getId()*137L+index);
  for(int i=0;i<24;i++){
   double theta=rand.nextDouble()*2*PI,spread=rand.nextDouble();
   double dt=age-spread*3.1,radius=.063+rand.nextDouble()*.117;
   double spin=.23+rand.nextDouble()*.235,velocity=.089+.132*rand.nextDouble();
   Vec3 initial=hit.add(right.scale(cos(theta)*spread)).add(high.scale(sin(theta)*spread+.22));
   if(dt<0||!inGlass(index,initial))continue;
   Vec3 speed=n.scale(velocity).add(right.scale(.121*cos(theta))).add(high.scale(.154+.173*sin(theta)));
   Vec3 at=Silver.fall(initial,speed,dt);
   if(at.distanceToSqr(eye)<1.17)continue;
   double land=Silver.landing(initial.y,speed.y),fade=1-ease((dt-min(land,13))/5);
   if(fade<.01)continue;
   double angle=theta+spin*min(dt,land);
   Vec3 u=right.scale(cos(angle)).add(high.scale(sin(angle))).scale(radius*fade);
   Vec3 w=high.scale(cos(angle)).subtract(right.scale(sin(angle))).scale(radius*fade);
   double turn=dt*.47;
   w=w.scale(.73*cos(turn)).add(n.scale(.86*radius*fade*sin(turn)));
   if(at.y<Silver.FLOOR+radius){
    u=u.multiply(1,.12,1);w=w.multiply(1,.08,1);
   }
   if(u.cross(w).dot(eye.subtract(at))<0)u=u.scale(-1);
   Vec3 top=at.add(u),base=at.subtract(u.scale(.91)),edge=at.add(w.scale(.81));
   var buf=buffers.getBuffer(RenderType.entityTranslucent(white));
   vertex(buf,top,0xe6e1faff,0,0);vertex(buf,edge,0xc0adccf3,1,0);
   vertex(buf,base,0x64558dc1,1,1);vertex(buf,at.subtract(w.scale(.36)),0x9995afcc,0,1);
   line(top,edge,.013*fade,snow);
  }
 }
 void rush(){
  double distance=Hunt.dash(a);
  Vec3 side=new Vec3(v.z,0,-v.x);
  if(f<11){
   for(int sign:new int[]{-1,1}){
    Vec3 point=pos(.37*sign,.56,1.26);
    for(int q=0;q<4;q++){
     double r=(q+1)*.18*(1-f/13.);
     line(point.add(side.scale(sign*r)),point.add(v.scale(r)),.025,cyan);
    }
    star(point,.08+.012*f,snow);
   }
  }else if(f<34){
   Vec3 root=start.add(v.scale(distance*Hunt.glide(f)));
   double alpha=1-ease((f-22)/12);
   for(int i=0;i<6;i++){
    Vec3 head=root.add(side.scale((i%2==0?1:-1)*(.39+.105*i))).add(0,.29+i*.32,0);
    double tail=min(start.distanceTo(root),distance*(Hunt.glide(f)-Hunt.glide(f-4-i)));
    Vec3 rear=head.subtract(v.scale(tail)).add(0,.07*i,0);
    line(rear,head,.032*alpha,0x904bbada);line(head.lerp(rear,.58),head,.012*alpha,snow);
   }
   chips(start.add(0,.08,0),f-11,14,cyan,0);
   if(f>=23)chips(root.add(0,.05,0),f-23,12,snow,0);
  }
 }
 void shock(){
  Vec3 center=Hunt.waveCenter(a,v);
  boolean echo=a.getEntityData().get(Actor.ECHO);
  if(f<19||f>(echo?Resonance.END:68))return;
  if(f<36){
   double q=(f-19)/17;
   for(int i=0;i<3;i++){
    Vec3 tip=socket(f,i);
    star(tip,.09+.13*q,gold);
    if(echo)star(tip.add(0,.29+.3*(1-q),0),.085+.04*q,cyan);
   }
   return;
  }
  if(!visible(a,start.add(0,1.3,0),center))return;
  boolean back=echo&&f>=Resonance.RIM;
  double r=Resonance.radius(echo,f),fade=1-ease((f-(echo?78:58))/(echo?5:10));
  int trim=back?0xdbffbb52:0xc17acbff;
  double facing=back?-1:1;
  int n=56;
  for(int i=0;i<n;i++){
   Vec3 normal=dir(360f*i/n);
   Vec3 x=center.add(normal.scale(r)),y=center.add(dir(360f*(i+1)/n).scale(r));
   if(!visible(a,center,x))continue;
   Vec3 mid=x.lerp(y,.5).add(0,(.06+.05*sin(i*3.1))*fade,0);
   line(x,mid,.044*fade,trim);line(mid,y,.044*fade,trim);
   line(x,mid,.015*fade,snow);
   if(i%2==0){
    Vec3 tip=x.add(normal.scale(.19*facing)).add(0,(.14+.09*cos(i*4.3))*fade,0);
    line(x,tip,.037*fade,snow);line(tip,x.subtract(normal.scale(.27*facing)),.024*fade,back?gold:cyan);
    if(i%6==0)star(tip,.073*fade,snow);
   }
  }
 }
 void split(Vec3 m,Vec3 end,double length){
  Vec3 center=m;
  m=Hunt.crown(a,m);
  if(length>=0&&length<10)line(center,m,.045,gold);
  for(int sign:new int[]{-1,1}){
   Vec3 dest=Hunt.shard(a,m,end,sign);
   double len=m.distanceTo(dest);
   if(len<.1)continue;
   if(length<0){
    if(f>26){
     double b=min(.36,(f-26)*.016);
     line(m,m.lerp(dest,b),.016,0x94ffc271);star(m.lerp(dest,b),.106,gold);
    }
    continue;
   }
   double x=max(0,length-10),y=min(len,length);
   if(y<=x)continue;
   Vec3 head=m.lerp(dest,y/len),tail=m.lerp(dest,x/len);
   line(tail,head,.067,0x89ec9248);line(tail,head,.018,0xffffedc5);
   if(length<=len)star(head,.22,snow);
  }
 }
 void boss(){
  int j=a.getEntityData().get(MIRROR);
  if(k.equals("reflect")||k.equals("delay")){
   if(j<0)return;int fire=k.equals("reflect")?36:55;Vec3 m=a.point(BOUNCE),end=a.point(END);
   if(k.equals("delay"))split(m,end,(f-fire)*Hunt.RAY-socket(fire,1).distanceTo(m));
   if(f>=10&&f<fire+7){
    Vec3 n=socket(fire,1).subtract(m).normalize().add(end.subtract(m).normalize()).normalize();
    Vec3 right=n.cross(up).normalize(),top=right.cross(n);
    double s=.31*ease((f-10)/11)*(1-ease((f-fire)/7));
    Vec3 c=m.add(normal(j).scale(.17));
    Vec3 l=c.subtract(right.scale(s)),r=c.add(right.scale(s)),u=c.add(top.scale(s*1.35)),d=c.subtract(top.scale(s*1.35));
    for(Vec3 corner:new Vec3[]{u,d}){line(l,corner,.018,cyan);line(r,corner,.018,snow);}
    line(u,d,.025,snow);star(c,.14,snow);
   }
   if(f<fire){
    for(int u=0;u<3;u++)star(socket(f,u),.12,snow);
    double h=f>32?(f-36)/13:(f-11)/12;
    if(h>=0&&h<=1){
     Vec3 n=across(j),r=new Vec3(n.z,0,-n.x),d=up.add(n.scale(-.212556));
     Vec3 mid=plane(j).add(d.scale(6.38-5.2*h)).add(n.scale(.106));
     Vec3 side=r.scale(2.07).add(d.scale(.88));line(mid.subtract(side),mid.add(side),.036,-1);star(mid,.38,snow);
    }
    if(f>=18){
     star(m,.19,snow);
     // From the lock to release, two broken white lines converge on the final bearing.
     // No solid disc, no crosses at eye height, and no tracking after the tell.
     double left=1-(f-18)/(fire-18);
     Vec3 ground=end.add(0,-1.509,0),toward=m.subtract(end).multiply(1,0,1).normalize();
     Vec3 ortho=toward.cross(up).scale(.32+.45*left);
     for(int sign:new int[]{-1,1}){
      Vec3 side=ground.add(ortho.scale(sign));
      line(side,side.add(toward.scale(.66)),.017,0xdeadfaff);
      line(side.add(toward.scale(1.13)),side.add(toward.scale(1.42)),.014,0x94c3eaff);
     }
     for(int q=0;q<5;q++)star(m.lerp(end,((f-18)*.082+.049*q)%.73),.055,cyan);
    }
   }else{
    Vec3 origin=socket(fire,1);double dist=(f-fire)*Hunt.RAY;
    for(Vec3 dest:new Vec3[]{m,end}){
     double length=origin.distanceTo(dest);if(length<.01)return;
     for(int l=0;l<19;l++){
      double u=max(0,dist-l-1),b=min(dist-l,length);if(b<=u)continue;
      Vec3 x=origin.lerp(dest,u/length),y=origin.lerp(dest,b/length);
      if(y.distanceTo(eye)<.95){
       double len=x.distanceTo(y);
       if(len<.01||x.distanceTo(eye)<.95)continue;
       y=y.lerp(x,min(1,(.95-y.distanceTo(eye))/len));
      }
      line(x,y,.064,((int)(119*(1-l/19.))<<24)|0x669fff);line(x,y,.017,((int)(255*(1-l/19.))<<24)|0xffffff);
      if(l==0){star(y,.21,-1);if(dest==end&&y.distanceTo(eye)>1.65)for(int s:new int[]{-1,1})line(x,y.add(0,s*.175,0),.034,snow);}
     }
     dist-=length;origin=dest;
     if(dest==m&&dist>=0&&dist<7){star(m,.58*(1-dist/7),snow);chips(m,dist,11,cyan,1);}
    }
   }
   return;
  }
  int contact=switch(k){
   case "sweep","duet"->23;
   case "reverse","clamp"->17;
   case "stab"->19;
   case "smash"->34;
   case "ram"->30;
   default->0;
  };
  if(f>0&&f<contact){
   int color=k.equals("clamp")||k.equals("ram")?gold:cyan;
   double phase=f/contact;
   if(k.equals("stab")||k.equals("ram")){
    double reach=Hunt.dash(a)+(k.equals("ram")?5:3.3);
    for(int side=0;side<2;side++){
     double x=side==0?-.44:.44;
     Vec3 base=start.add(.036*v.z,0,-.036*v.x).add(0,.052,0);
     Vec3 edge=base.add(v.z*x,0,-v.x*x);
     line(edge.add(v.scale(.75)),edge.add(v.scale(reach)),.017,color);
    }
   }else if(!k.equals("smash")){
    double reach=k.equals("clamp")?1.92:3.48;
    for(int tooth=0;tooth<13;tooth++){
     double d=-1.24+tooth*.196;
     line(pos(reach*sin(d),reach*cos(d),.05),pos(reach*sin(d+.135),reach*cos(d+.135),.05),.014,tooth%3==0?snow:color);
    }
   }
   star(socket(f,k.equals("clamp")?3:1),.101+.106*phase,color);
  }
  switch(k){
   case "sweep","duet"->{arc(23,34,3,cyan);if(k.equals("duet")){if(f>34&&f<46)star(socket(f,1),.23,gold);arc(46,58,3,cyan);}}
   case "reverse"->arc(17,29,3,cyan);
   case "stab"->{if(Hunt.dash(a)>0)rush();arc(16,25,3,cyan);if(f>13&&f<24)star(socket(f,1),.19,snow);}
   case "ram","breach"->{if(k.equals("ram")&&f>14&&f<30)glint();if(f<30)star(socket(f,3),.2,gold);arc(28,k.equals("ram")?39:33,3,gold);
    if(k.equals("breach")&&f>41&&f<102)star(weakPoint(a,(int)f,0),.24,gold);}
   case "clamp"->{if(f>9&&f<24)star(socket(f,3),.19,gold);chips(socket(21,3),f-21,13,gold,1);}
   case "smash"->{shock();arc(30,37,3,cyan);Vec3 q=socket(36,1);chips(q,f-36,53,snow,0);
    if(f>=36&&f<62)for(int r=0;r<11;r++){Vec3 x=q;for(int u=0;u<4;u++){
     Vec3 y=x.add(dir(r*33+u%2*23).scale(.26));line(x,y,.018,((int)(200*(1-(f-36)/26))<<24)|0xbaffff);x=y;}}}
   case "phase","awaken","stagger","hurt"->{for(int u=0;u<3;u++)star(pos(.85,-.37,2.77+u*.31),.21*max(0,sin((f-u*5)*.164)),snow);}
  }
 }
}