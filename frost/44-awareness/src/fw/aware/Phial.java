package fw.aware;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.aware.BladeFilm.*;

/** The splash flasks rotate in world space. Keep the four inventory silhouettes,
 * cork, metal feet and front and back stamps when the bottle leaves the hand. */
public final class Phial {
 static final int[][] MARK={
   {8,8,28,54,34,8,99}, {8,12,30,55,119,107,54},
   {62,127,127,73,127,62,42}, {28,28,127,127,127,28,28}
 };
 // The server fires instantly from eye height. Ease only the rendered
 // model out of the palm. Both the trail and the glass use the same offset.
 static Vec3 release(Vec3 direction,int sign,double t,boolean first){
  double gain=1-gate(t,.04,2.52);
  if(gain<=0)return Vec3.ZERO;
  Vec3 forward=direction.normalize(),right=new Vec3(-forward.z,0,forward.x).normalize();
  if(right.lengthSqr()<.1)return Vec3.ZERO;
  Vec3 up=right.cross(forward);
  double hand=sign*(first?.432:.307),height=first?-.249:-.588;
  double pull=(first?.76:.56)*(1-gate(t,-.12,1.9));
  return right.scale(hand*gain).add(up.scale(height*gain*(1-.5*gate(t,0,1.22)))).add(forward.scale(pull));
 }
 static Vec3 offset(Snowball ball,double tick){
  if(tick>2.53||!(ball.getOwner() instanceof net.minecraft.world.entity.player.Player p))return Vec3.ZERO;
  var a=Gestures.actions.get(p.getId());
  boolean left=a!=null&&a.tick()+12>=ball.level().getGameTime()&&a.off();
  var mc=Minecraft.getInstance();
  return release(ball.getDeltaMovement(),Gestures.side(p,left),max(0,tick),p==mc.player&&mc.options.getCameraType().isFirstPerson());
 }
 public static boolean thrown(Snowball ball,PoseStack v,MultiBufferSource src,float delta){
  int kind=Alchemy.id(ball.getItem());if(kind<12||kind>15)return false;
  var cam=Minecraft.getInstance().gameRenderer.getMainCamera();
  double t=max(0,ball.tickCount-1+delta);
  var origin=offset(ball,t).add(0,.086,0);
  if(ball.getPosition(delta).add(origin).distanceToSqr(cam.getPosition())<.29)return true;
  Vec3 velocity=ball.getDeltaMovement();
  v.pushPose();
  v.translate(origin.x,origin.y,origin.z);
  v.mulPose(Axis.YP.rotation((float)atan2(velocity.x,velocity.z)));
  v.scale(.376f,.376f,.376f);
  tumble(v,src,kind,t);
  v.popPose();
  return true;
 }
 static void tumble(PoseStack v,MultiBufferSource src,int k,double t){
  v.mulPose(Axis.ZP.rotation((float)(.25-t*.256)));
  v.mulPose(Axis.XP.rotation((float)(-.34+t*.12)));
  v.mulPose(Axis.YP.rotation((float)(.27*sin(t*.4))));
  model(v,src,k,t);
 }
 static void model(PoseStack v,MultiBufferSource src,int k,double t){
  var g=new BladeFilm(v,src);var jar=new Cruet(g);
  int c=ReagentPaint.TONE[k],low=ReagentPaint.DARK[k],lit=ReagentPaint.LIT[k];
  boolean silver=k==12||k==15;
  int rim=silver?0xbddefb:0xffc566,metal=silver?0x525e99:0xc96027;
  // Closed underside, shaped glass shoulders, distinct cap and cork.
  jar.band(0,-.410,.17,-.41,c,low,1);
  jar.band(.17,-.410,.208,-.428,low,metal,1);
  jar.band(.208,-.428,.236,-.428,rim,metal,1);
  jar.band(.236,-.428,.306,-.423,0x443353,0x17142a,1);
  jar.band(.306,-.423,.32,-.418,metal,rim,1);
  jar.band(.32,-.418,.36,-.366,0x423551,metal,1);
  jar.band(.36,-.366,.36,-.322,metal,rim,1);
  jar.band(.36,-.322,.451,-.211,0x8dbfe2,0xa5ccf7,.38);
  jar.band(.451,-.211,.451,.114,0x5ca8e9,0xc0e5f7,.15);
  jar.band(.451,.114,.254,.294,0x9dcafb,0xecfeff,.55);
  jar.band(.254,.294,.254,.336,0x95c6ee,0x6da2c7,.77);
  jar.band(.312,.30,.311,.359,0x301c31,metal,1);
  jar.band(.311,.359,.245,.37,rim,metal,1);
  jar.band(.205,.363,.229,.477,0x72371f,0xea984d,1);
  jar.band(.229,.477,0,.485,0xe09552,0xffdb88,1);
  double h=.145+.017*sin(.86*t);
  jar.band(.348,-.318,.425,-.217,low,c,1);
  jar.band(.425,-.217,.425,-.059,low,c,1);
  jar.band(.425,-.059,.425,.113,c,Cruet.blend(c,lit,.21),1);
  jar.band(.425,.113,.368,h,c,lit,1);
  jar.band(.368,h,0,h+.016,lit,c,.94);
  for(int side:new int[]{-1,1}){
   var p=new Vec3(0,-.061,.322*side);
   for(int j=0;j<5;j++){
    double u=(t*.064+.618*j+2)%1;
    var bead=new Vec3((.16+.04*sin(39*j+u*3))*(j%2==0?1:-1),-.23+.348*u,.309*side);
    g.dot(bead,A.scale(.013),B.scale(.017),lit,.81*sin(PI*u));
   }
   g.dot(p,A.scale(.221),B.scale(.222),0x241427,.91);
   g.dot(p.add(0,0,.003*side),A.scale(.189),B.scale(.189),k==15?0x651532:lit,1.);
   int[] rows=MARK[k-12];
   for(int y=0;y<7;y++)for(int x=0;x<7;x++)if((rows[y]&(1<<x))!=0){
    var a=p.add(.029*(x-3),.029*(3-y),.006*side);
    g.line(a.add(0,.0146,0),a.add(0,-.0146,0),A,.0146,.0146,k==15?0xfffbc3:0x261835,1,1);
   }
   for(int i:new int[]{-1,1}){
    var v0=p.add(.29*i,-.126,0);var v1=p.add(.29*i,.143,0);
    g.line(v0,v1,A,.014,.025,0xd3faff,.31,.95);
    g.line(v1,v1.add(-i*.093,.086,-.063*side),B,.016,.009,0xf2fcff,.94,.4);
    var a=p.add(i*.20,-.203,.002*side);g.dot(a,A.scale(.031),B.scale(.034),lit,.88);
   }
  }
 }
}
