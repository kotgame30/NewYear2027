package fw.orangery;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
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
 // Four mechanical stops, shared with the workshop datapack. Zero error faces the receiver.
 static final int[][] stops={{},{-30,-15,0,15},{16,-30,-15,0}};
 static final int[] detent={0,0,0};
 static final float[] previous=new float[3],degrees=new float[3];
 static double last=-1,now,travel;
 static Vec3 eye;
 static boolean nearby;
 static float clamp(double x){return (float)max(0,min(1,x));}
 static float ease(double x){float u=clamp(x);return u*u*u*(10+u*(6*u-15));}
 static float angle(int i){return (float)toRadians(90+degrees[i]);}
 static void update(Scoreboard board,Objective ob,double clock,Vec3 pos){
  eye=pos;now=clock;nearby=pos.distanceToSqr(path[2])<65*65;
  double dt=last<0||clock<last?100:max(0,clock-last);last=clock;
  for(int i=0;i<4;i++){
   ReadOnlyScoreInfo s=ob==null?null:board.getPlayerScoreInfo(ScoreHolder.forNameOnly(flags[i]),ob);
   int value=s==null?0:s.value();
   if(i==0||i==3){
    phase[i]=clamp(phase[i]+(value>0?1:-1)*dt/(i==0?6:8));
   }else{
    int next=max(0,min(3,value));
    if(next!=detent[i]||dt>=30){
     previous[i]=degrees[i];
     detent[i]=next;
     phase[i]=0;
    }
    phase[i]=clamp(phase[i]+dt/9);
    degrees[i]=previous[i]+(stops[i][next]-previous[i])*ease(phase[i]);
   }
  }
  if(phase[3]>0)travel=1;
  else travel=clamp(travel+(abs(degrees[1])<.3&&phase[0]>=.99?dt/8:-dt/3));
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
  // Recessed index marks. A fixed amber notch and a white moving tooth
  // make the linkage readable even when this pane receives no light yet.
  for(int j=0;j<4;j++){
   double x=(j-1.5)*.167;
   boolean selected=j==detent[i],goal=j==i+1;
   double size=goal?.062:.046;
   rect(x-size,-.675-size,x+size,-.675+size,z+side*.007,goal?0xffedb651:0xff243849);
   if(selected)rect(x-.03,-.705,x+.03,-.645,z+side*.012,0xfffcf4da);
  }
  shine(-.49,.47,z+side*.006,.10,.26+.46*pulse);
  shine(.53,-.42,z+side*.006,.07,.45-.25*pulse);
  shine(0,0,z+side*.012,.26+.08*pulse+.19*flash,power);
 }
 // Tarnished floor inlay catches the *actual* direction including unaligned stops.
 // Snapshot collision heights per tick. No beam appears over a missing tile.
 static final double[][] castHeights=new double[3][44];
 static final long[] casts={-1,-1,-1};
 static final float[] castAngle={-999,-999,-999};
 static void inlay(Matrix4f view,int i,Vec3 start,Vec3 dir,double size){
  if(eye.distanceToSqr(start)>36*36)return;
  var mc=Minecraft.getInstance();
  if(mc.level==null||mc.player==null)return;
  long tick=mc.level.getGameTime();
  boolean check=casts[i]!=tick||abs(castAngle[i]-degrees[i])>.4f;
  double[] heights=castHeights[i];
  if(check){java.util.Arrays.fill(heights,Double.NaN);casts[i]=tick;castAngle[i]=degrees[i];}
  double yaw=atan2(dir.x,dir.z);
  for(int j=0;j<heights.length;j++){
   double d=1.37+.5*j;
   if(d>=size-.97)break;
   var pos=start.add(dir.scale(d));
   if(Double.isNaN(heights[j])){
    var hit=mc.level.clip(new ClipContext(pos,pos.add(0,-8,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
    heights[j]=hit.getType()==HitResult.Type.BLOCK&&hit.getDirection()==net.minecraft.core.Direction.UP?hit.getLocation().y:-1;
   }
   if(heights[j]<101.5||heights[j]>105.25)continue;
   at(view,new Vec3(pos.x,heights[j]+.037,pos.z));
   mat.rotateY((float)yaw).rotateX((float)(PI*.5));
   double trace=pow(max(0,cos(now*.154-d*1.14)),6);
   rect(-.077,-.232,.077,.232,0,0x47ffc473);
   rect(-.019,-.236,.019,.236,-.003,(((int)(150+trace*93))<<24)|0xfff2c6);
   if(trace>.14)rect(-.111,-.024,.111,.024,-.004,((int)(210*trace)<<24)|0xfffdea);
  }
 }
 static void ray(Matrix4f view,int i,double fraction){
  if(fraction<.001)return;
  Vec3 start=path[i],dir=path[i+1].subtract(start);
  boolean stray=i>0&&abs(degrees[i])>.15f;
  if(stray){
   // Twice the mirror's angular error. Start outside the holder's own collision.
   double target=dir.length(),length=min(target,7.25+max(0,target-7.25)*ease(1-abs(degrees[i])/9.));
   dir=dir.normalize().yRot((float)toRadians(2*degrees[i])).scale(length);
   var mc=Minecraft.getInstance();
   if(mc.level!=null&&mc.player!=null){
    var hit=mc.level.clip(new ClipContext(start.add(dir.normalize().scale(1.42)), start.add(dir),
         ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
    if(hit.getType()==HitResult.Type.BLOCK)dir=hit.getLocation().subtract(start);
   }
  }
  Vec3 side=dir.cross(eye.subtract(start)).normalize();
  double distance=dir.length(),end=fraction*distance;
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
   Vec3 q=start.add(dir.scale(distance*u));
   at(view,q);mat.rotateY((float)atan2(eye.x-q.x,eye.z-q.z));
   shine(0,.07*sin(8*u+j),0,.064,.7*sin(PI*u));
  }
  inlay(view,i,start,dir,end);
  if(stray){
   Vec3 tip=start.add(dir.scale(max(0,end-.035)));
   at(view,tip);mat.rotateY((float)atan2(eye.x-tip.x,eye.z-tip.z));
   shine(0,0,0,.135+.023*sin(now*.32),.86*fraction);
  }
 }
 static void draw(RenderLevelStageEvent e){
  if(!nearby)return;
  Matrix4f view=new Matrix4f();
  double one=ease(phase[0]),two=one*ease(travel);
  double three=two*ease(1-abs(degrees[2])/4.);
  {
   var source=MultiBufferSource.immediate(buf);
   out=source.getBuffer(RenderType.entityTranslucent(WHITE));
   glass(view,1,one); glass(view,2,two);
   ray(view,0,one);ray(view,1,one);ray(view,2,two);
   at(view,path[3]);mat.rotateY(-1.5707964f);
   shine(0,0,.62,.48+.1*sin(now*.11),three*ease(phase[3]));
   source.endBatch();out=null;
  }
 }
}