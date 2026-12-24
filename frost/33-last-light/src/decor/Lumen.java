package fw.orangery;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import static java.lang.Math.*;

final class Lumen {
 static final ResourceLocation WHITE=ResourceLocation.fromNamespaceAndPath(North.ID,"textures/ivory.png");
 static final Vec3[] path={new Vec3(2224,105.625,-2822),new Vec3(2234,105.625,-2822),new Vec3(2234,107.625,-2832),new Vec3(2255,109.625,-2832)};
 static final String[] flags={"heat","mirror1","mirror2","solved"};
 static final float[] phase=new float[4];
 static double last=-1,now,travel;
 static Vec3 eye;
 static boolean nearby;
 static float clamp(double x){return (float)max(0,min(1,x));}
 static float ease(double x){float u=clamp(x);return u*u*u*(10+u*(6*u-15));}
 static float angle(int i){return (float)toRadians(48+42*ease(phase[i]));}
 static void update(Scoreboard board,Objective ob,double clock,Vec3 pos){
  eye=pos;now=clock;nearby=pos.distanceToSqr(path[2])<65*65;
  double dt=last<0||clock<last?100:max(0,clock-last);last=clock;
  for(int i=0;i<4;i++){
   ReadOnlyScoreInfo s=ob==null?null:board.getPlayerScoreInfo(ScoreHolder.forNameOnly(flags[i]),ob);
   phase[i]=clamp(phase[i]+(s!=null&&s.value()>0?1:-1)*dt/(i==0?6:i==3?8:13));
  }
  if(phase[3]>0)travel=1;
  else if(phase[1]>=1 && phase[2]>=1)travel=clamp(travel+dt/8);
  else travel=clamp(travel-dt/3);
 }
 static final ByteBufferBuilder buf=new ByteBufferBuilder(524288);
 static VertexConsumer out;
 static final Matrix4f mat=new Matrix4f();
 static void v(double x,double y,double z,int c){
  out.addVertex(mat,(float)x,(float)y,(float)z).setColor(c).setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,1,0);
 }
 static void rect(double x,double y,double X,double Y,double z,int c){
  v(x,y,z,c);v(X,y,z,c);v(X,Y,z,c);v(x,Y,z,c);
 }
 static int mix(int a,int b,double f){
  double t=clamp(f);int c=0;
  for(int s=0;s<24;s+=8)c|=((int)(((a>>s)&255)*(1-t)+((b>>s)&255)*t))<<s;
  return c;
 }
 static void shine(double x,double y,double z,double size,double power){
  if(power<=0)return;
  for(int k=5;k>=1;k--){
   double h=size*k*.24;
   rect(x-h,y-h,x+h,y+h,z,(int)(power*80/k)<<24|0xffd989);
  }
  double w=size*.092;
  int color=((int)(250*power)<<24)|0xfff9df;
  rect(x-size,y-w,x+size,y+w,z,color);rect(x-w,y-size*1.35,x+w,y+size*1.35,z,color);
  rect(x-2*w,y-2*w,x+2*w,y+2*w,z,color);
 }
 static void at(Matrix4f view,Vec3 p){mat.set(view).translate((float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z));}
 static void glass(Matrix4f view,int i,double power){
  Vec3 p=path[i];
  float a=angle(i)-(float)toRadians(i==1?225:45);
  at(view,p);mat.rotateY(a);
  Vec3 d=eye.subtract(p).normalize();
  double side=d.x*sin(a)+d.z*cos(a)>0?1:-1,offset=(d.x*cos(a)-d.z*sin(a))*.65+d.y*.24;
  double z=side*.086;
  double t=phase[i],flash=sin(PI*t),pulse=.5+.5*sin(now*.105+i);
  for(int j=-12;j<12;j++)for(int k=-12;k<12;k++){
   double x=(k+.5)/14,y=(j+.5)/14;
   double edge=max(max(abs(x),abs(y)),(abs(x)+abs(y))*.7071);
   if(edge>.854)continue;
   double u=x+.52*y+offset+.045*sin(now*.047);
   int col=mix(0x152941,0x88bfd3,.47+y*.47+x*.18);
   col=mix(col,0x163252,edge>.75?.5:0);
   col=mix(col,0xe3fcff,(abs(u+.34)<.105?.36:abs(u+.12)<.032?.41:abs(u-.48)<.15?.15:0));
   col=mix(col,0xc0f4ff,(abs(x-y)<.065||abs(x+y)<.065)?.14:0);
   col=mix(col,0xffefb4,power*max(0,.52-hypot(x,y))*.94);
   if(edge>.794)col=mix(col,0xacfaff,.48+power*.33);
   col=mix(col,0xfff6d8,flash*max(0,1-abs(x-y*.4-2.25*t+1.12)*4));
   rect(k/14.,j/14.,(k+1)/14.,(j+1)/14.,z,0xff000000|col);
  }
  shine(-.49,.47,z+side*.006,.10,.26+.46*pulse);
  shine(.53,-.42,z+side*.006,.07,.45-.25*pulse);
  shine(0,0,z+side*.012,.26+.08*pulse+.19*flash,power);
 }
 static void ray(Matrix4f view,int i,double fraction){
  if(fraction<.001)return;
  Vec3 start=path[i],dir=path[i+1].subtract(start);
  Vec3 side=dir.cross(eye.subtract(start)).normalize();
  double end=fraction*dir.length();
  at(view,start);
  dir=dir.normalize();
  for(int k=0;k<4;k++){
   double w=new double[]{.115,.067,.037,.019}[k];
   int c=new int[]{0x12ffbd62,0x43ffcf78,0xffffe0a2,0xfffffff1}[k];
   double inner=new double[]{.067,.037,.019,0}[k];
   for(int sign:new int[]{1,-1}){
   Vec3 l=side.scale(w*sign),h=dir.scale(end),r=side.scale(inner*sign);
   v(r.x,r.y,r.z,c);v(l.x,l.y,l.z,c);v(h.x+l.x,h.y+l.y,h.z+l.z,c);v(h.x+r.x,h.y+r.y,h.z+r.z,c);}
  }
  for(int j=0;j<4;j++){
   double u=(now*.011+j*.25)%1;
   if(u>=fraction)continue;
   Vec3 q=start.add(dir.scale(dirLength(i)*u));
   at(view,q);mat.rotateY((float)atan2(eye.x-q.x,eye.z-q.z));
   shine(0,.07*sin(8*u+j),0,.064,.7*sin(PI*u));
  }
 }
 static double dirLength(int i){return path[i].distanceTo(path[i+1]);}
 static void draw(RenderLevelStageEvent e){
  if(!nearby)return;
  Matrix4f view=new Matrix4f();
  double one=ease(phase[0]),two=one*ease((phase[1]-.65)*2.86),three=two*ease(travel);
  {
   var source=MultiBufferSource.immediate(buf);
   out=source.getBuffer(RenderType.entityTranslucent(WHITE));
   glass(view,1,one); glass(view,2,two);
   ray(view,0,one);ray(view,1,two);ray(view,2,three);
   at(view,path[3]);mat.rotateY(-1.5707964f);
   shine(0,0,.62,.48+.1*sin(now*.11),three*ease(phase[3]));
   source.endBatch();out=null;
  }
 }
}