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
 Light(Actor actor,float frame,float partial,Clip clip,PoseStack.Pose pose,MultiBufferSource b){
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
   Vec3 q=a.point(IMPACT);chips(q,impact*1.5,k.equals("breach")?65:15,i==1?gold:cyan,i==1?0:1);
   if(impact<5)star(q,.34*(1-impact/5),snow);
  }
  if(k.equals("death")){chips(p.add(0,.57,0),f-15,19,i==1?gold:snow,3);if(i==5)chips(p.add(0,.18,0),f-60,62,cyan,0);return;}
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
   if(k.equals("strike")&&f<20)line(start.add(0,.026,0),p.add(0,.026,0),.21,0xd9131523);
   if(k.equals("slip")||k.equals("crawl")||k.equals("rush")){
    Vec3 d=k.equals("slip")?start:p.subtract(v.scale(.87));line(d.add(0,.023,0),p.add(0,.023,0),.17,0xe9121523);
    chips(p.add(0,.12,0),f%18,6,-1,2);
   }
   if(k.equals("mend"))for(int j=0;j<7;j++){
    double u=(f/32+j/7.)%1;star(pos(cos(j*5)*(.84-.66*u),sin(j*5)*(.84-.66*u),.66-.34*u),.06*sin(u*PI),gold);}
   if(k.equals("strike")||k.equals("miss"))chips(pos(0,1.95,.16),f-22,13,-1,2);
  }else if(i==4&&Set.of("charge","flash","recover").contains(k)){
   double h=k.equals("charge")?f/50:k.equals("flash")?1:1-f/41;
   if(h<=.035)return;
   for(int j=0;j<9;j++){double u=(j/9.+f/38)%1;star(pos(.24*cos(7*j),-.45,2.77-.97*u),.079*h,gold);}
   int color=((int)(max(0,min(1,h))*(k.equals("flash")?255:174))<<24)|0xffffff;
   double dx=Glasshouse.LENS_X/5,dz=Glasshouse.LENS_Z/6;
   for(int x=0;x<10;x++)for(int z=0;z<12;z++){
    double d=Glasshouse.LENS_MID+(z-5.5)*dz;if(d>h*5.25&&k.equals("charge"))continue;
    Vec3 q=pos((x-4.5)*dx,d,.036);
    if(!visible(a,p.add(0,1.51,0),q.add(0,.164,0)))continue;
    quad(q,new Vec3(v.z,0,-v.x).scale(dx*.502),v.scale(dz*.502),rose,color,x/10f,(x+1)/10f,z/12f,(z+1)/12f);
   }
   if(k.equals("charge")&&f>26){
    for(int tooth=0;tooth<32;tooth++){
     double theta=tooth*PI/16,theta2=theta+.142;
     Vec3 left=pos(cos(theta)*Glasshouse.LENS_X,Glasshouse.LENS_MID+sin(theta)*Glasshouse.LENS_Z,.055);
     Vec3 right=pos(cos(theta2)*Glasshouse.LENS_X,Glasshouse.LENS_MID+sin(theta2)*Glasshouse.LENS_Z,.055);
     if(visible(a,p.add(0,1.51,0),left))line(left,right,.018,tooth%4==0?snow:gold);
    }
   }
   if(k.equals("flash"))chips(pos(0,2,.15),f-6,28,gold,1);
  }else if(i==5)boss();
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
    if(f>=23){
     star(m,.19,snow);
     for(int q=0;q<5;q++)star(m.lerp(end,((f-23)*.082+.049*q)%.43),.055,cyan);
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
  switch(k){
   case "sweep","duet"->{arc(23,34,3,cyan);if(k.equals("duet")){if(f>34&&f<46)star(socket(f,1),.23,gold);arc(46,58,3,cyan);}}
   case "reverse"->arc(17,29,3,cyan);
   case "stab"->{if(Hunt.dash(a)>0)rush();arc(16,25,3,cyan);if(f>13&&f<24)star(socket(f,1),.19,snow);}
   case "ram","breach"->{if(f<30)star(socket(f,3),.2,gold);arc(28,k.equals("ram")?39:33,3,gold);
    if(k.equals("breach")&&f>41&&f<102)star(weakPoint(a,(int)f,0),.24,gold);}
   case "clamp"->{if(f>9&&f<24)star(socket(f,3),.19,gold);chips(socket(21,3),f-21,13,gold,1);}
   case "smash"->{shock();arc(30,37,3,cyan);Vec3 q=socket(36,1);chips(q,f-36,53,snow,0);
    if(f>=36&&f<62)for(int r=0;r<11;r++){Vec3 x=q;for(int u=0;u<4;u++){
     Vec3 y=x.add(dir(r*33+u%2*23).scale(.26));line(x,y,.018,((int)(200*(1-(f-36)/26))<<24)|0xbaffff);x=y;}}}
   case "phase","awaken","stagger","hurt"->{for(int u=0;u<3;u++)star(pos(.85,-.37,2.77+u*.31),.21*max(0,sin((f-u*5)*.164)),snow);}
  }
 }
}