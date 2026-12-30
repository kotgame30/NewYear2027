package fw.aware;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.*;
import org.joml.Matrix4f;
import static java.lang.Math.*;

/** Local-space transparent glaze. Drawn after the held item's transform, hence
 * follows Player Animator and Better Combat even through a left-handed swing. */
public final class BladeFilm {
 static final ResourceLocation PAPER=ResourceLocation.withDefaultNamespace("textures/misc/white.png");
 static final RenderType TYPE=RenderType.entityTranslucent(PAPER,false);
 static final int[] DEEP={0x43880e,0x1064e0,0xf5660b,0x6631e6},HOT={0xf0ff94,0xecfeff,0xffffbf,0xffddff};
 static final Vec3 A=new Vec3(1,0,0),B=new Vec3(0,1,0),C=new Vec3(0,0,1),ACROSS=new Vec3(-.7071,.7071,0);
 static double smooth(double t){t=clamp(t,0.,1.);return t*t*(3-2*t);}
 static double gate(double t,double a,double b){return smooth((t-a)/(b-a));}
 static double tip(ItemStack blade){
  return blade.is(Pierce.DAGGER.get())?.698:blade.is(Pierce.SHORT.get())?.889:.947;
 }
 static double start(ItemStack blade){return blade.is(Pierce.DAGGER.get())?.323:blade.is(Pierce.CLAYMORE.get())?.43:.413;}
 static double grip(ItemStack blade){return blade.is(Pierce.CLAYMORE.get())?.131:.167;}
 static int color(int n){return Infusion.TONES[n];}
 final VertexConsumer buf;
 final Matrix4f matrix;
 BladeFilm(PoseStack pose,MultiBufferSource source){
  this(pose.last().pose(),source);
 }
 BladeFilm(Matrix4f space,MultiBufferSource source){
  matrix=space;buf=source.getBuffer(TYPE);
 }
 void vertex(Vec3 p,int rgb,double alpha){
  int value=(int)clamp(alpha*255+.5,0.,255.)<<24|(rgb&0xffffff);
  buf.addVertex(matrix,(float)p.x,(float)p.y,(float)p.z).setColor(value)
   .setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xf000f0).setNormal(0,0,1);
 }
 void line(Vec3 p,Vec3 q,Vec3 width,double a,double b,int rgb,double ap,double aq){
  if(ap<.002&&aq<.002)return;
  var x=width.scale(a);var y=width.scale(b);
  vertex(p.subtract(x),rgb,ap);vertex(p.add(x),rgb,ap);vertex(q.add(y),rgb,aq);vertex(q.subtract(y),rgb,aq);
 }
 void dot(Vec3 p,Vec3 x,Vec3 y,int rgb,double alpha){
  vertex(p.subtract(x),rgb,alpha);vertex(p.add(y),rgb,alpha);vertex(p.add(x),rgb,alpha);vertex(p.subtract(y),rgb,alpha);
 }
 void gleam(Vec3 p,double size,int k,double alpha){
  if(size<.0002||alpha<.004)return;
  dot(p,A.scale(size*.88),B.scale(size),color(k),alpha*.24);
  dot(p,A.scale(size),B.scale(size*.12),HOT[k],alpha);
  dot(p,A.scale(size*.11),B.scale(size*1.35),0xffffff,alpha);
 }
 static Vec3 xy(double value,double offset,double z){return new Vec3(value-offset,value+offset,z);}
 static void film(PoseStack mat,MultiBufferSource src,ItemStack blade,int k,double t,double amount,double flare){
  if(amount<.01)return;
  var g=new BladeFilm(mat,src);
  double lo=start(blade),hi=tip(blade);
  double thickness=blade.is(Pierce.DAGGER.get())?.033:blade.is(Pierce.CLAYMORE.get())?.062:.047;
  int color=color(k);
  for(int face=-1;face<=1;face+=2){
   double z=.5+face*.034;
   double phase=(t*.023+.17*k)%1;
   double runner=lo+(hi-lo)*phase;
   for(int i=0;i<16;i++){
    double u=i/16.,v=(i+1)/16.,a=lo+(hi-lo)*u,b=lo+(hi-lo)*v;
    double show=gate(amount,1-u-.19,1-u+.02),next=gate(amount,1-v-.19,1-v+.02);
    if(show+next<.002)continue;
    double w=thickness*(1-.82*gate(u,.80,1)),w2=thickness*(1-.82*gate(v,.80,1));
    double hot=(.14+.245*flare)+.42*exp(-pow((a-runner)*14,2));
    var pa=xy(a,0,z);var pb=xy(b,0,z);
    g.line(pa,pb,ACROSS,w*1.37,w2*1.37,DEEP[k],show*.13,next*.13);
    g.line(pa,pb,ACROSS,w,w2,color,show*hot,next*hot);
    double r=switch(k){
     case 0->.37*sin(10*u-2*t*.09);
     case 1->(i%4-1.5)*.24;
     case 2->(i%2==0?-.29:.29);
     default->.43*cos(14*u-.13*t);
    };
    double s=switch(k){
     case 0->.37*sin(10*v-2*t*.09);
     case 1->((i+1)%4-1.5)*.24;
     case 2->-r;
     default->.43*cos(14*v-.13*t);
    };
    g.line(xy(a,r*w,z),xy(b,s*w2,z),ACROSS,w*.155,w2*.155,HOT[k],show*(.34+hot),next*(.34+hot));
    g.line(xy(a,-.52*w,z),xy(b,-.52*w2,z),ACROSS,w*.24,w2*.24,color,.92*show,.92*next);
   }
   double bright=sin(PI*phase)*gate(amount,1-phase-.15,1-phase+.02);
   g.gleam(xy(runner,0,z),.045+.02*flare,k,bright*.82);
  }
 }
 public static void after(ItemStack blade,ItemDisplayContext view,PoseStack mat,MultiBufferSource src){
  if(!view.firstPerson()&&view!=ItemDisplayContext.THIRD_PERSON_LEFT_HAND&&view!=ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)return;
  int kind=Infusion.kind(blade);if(kind<0)return;
  // Only known flat sword models share the edge coordinates. Do not draw a
  // free-floating diagonal through an unrelated mod's 3D sword or spear.
  if(!standard(blade))return;
  var p=Minecraft.getInstance().player;
  double time=SteelHud.clock(),boost=0;
  if(p!=null&&(p.getMainHandItem()==blade||p.getOffhandItem()==blade)){
   var beat=SteelPose.beats.get(p.getId());
   if(beat!=null)boost=exp(-pow((time-beat.contact())*.39,2));
  }
  EdgeTrace.update(blade,view,mat,src,kind-8,time);
  film(mat,src,blade,kind-8,time,1,boost);
 }
 static boolean standard(ItemStack s){
  return s.is(Pierce.DAGGER.get())||s.is(Pierce.SHORT.get())||s.is(Pierce.CLAYMORE.get())||
   s.is(Items.WOODEN_SWORD)||s.is(Items.STONE_SWORD)||s.is(Items.IRON_SWORD)||s.is(Items.GOLDEN_SWORD)||s.is(Items.DIAMOND_SWORD)||s.is(Items.NETHERITE_SWORD);
 }
}
