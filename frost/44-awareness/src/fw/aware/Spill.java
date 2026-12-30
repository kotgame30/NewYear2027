package fw.aware;

import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;

/** Collision samples are captured once, at impact. Geometry is independent
 * of graphics classes so a real level can be used to test cliff and wall cases. */
final class Spill {
 static final double TAU=2*PI;
 static Vec3 horizontal(double a){return new Vec3(cos(a),0,sin(a));}
 static double noise(int k){int a=k*0x27d4eb2d;a^=a>>>15;a*=0x85ebca6b;return ((a^(a>>>13))&65535)/65535.;}
 static final int PATCHES=60, SECTORS=36, RINGS=5;
 record Spot(Vec3 pos,double r,double a,boolean solid){}
 record Pool(Vec3 center,double radius,Spot[] points,Vec3[][] skin){}

 static double reach(Vec3 p,Vec3 dir,double range,net.minecraft.world.entity.Entity context){
  if(context==null)return range;
  var start=p.add(0,.14,0);
  var hit=context.level().clip(new net.minecraft.world.level.ClipContext(start,start.add(dir.scale(range)),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,context));
  return hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS?range:max(0,start.distanceTo(hit.getLocation())-.09);
 }
 static Vec3 floor(Vec3 p,net.minecraft.world.entity.Entity context){
  if(context==null)return p;
  var hit=context.level().clip(new net.minecraft.world.level.ClipContext(p.add(0,.14,0),p.add(0,-1.7,0),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.ANY,context));
  return hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS?null:hit.getLocation().add(0,.027,0);
 }
 static Pool sample(Vec3 center,double radius,net.minecraft.world.entity.Entity context,int kind){
  Spot[] points=new Spot[PATCHES];
  int origin=(int)round(center.x*619.+center.z*857.);
  double turn=TAU*noise(origin+151);
  for(int j=0;j<PATCHES;j++){
   double a=j*2.39996323+turn+.21*(noise(j+715)-.5);
   double d=radius*(j<44?sqrt((j+.25)/44.)*(.825+.15*noise(j+228)):.913+.061*noise(j));
   var dir=horizontal(a);
   double reach=reach(center,dir,d,context);
   if(reach<d-.001)d=reach*(.34+.63*noise(j+277));
   var pt=center.add(dir.scale(d));
   var ground=floor(pt,context);
   points[j]=new Spot(ground==null?pt:ground,d,a,ground!=null);
  }
  // An irregular, connected surface on level terrain. Separate drops on
  // stairs and gaps instead of connecting floor heights through the air.
  Vec3[][] skin=null;
  if(kind==12||kind==13){
   skin=new Vec3[SECTORS][RINGS+1];var base=floor(center,context);
   for(int i=0;i<SECTORS;i++){
    double a=turn+TAU*i/SECTORS;
    Vec3 dir=horizontal(a);
    double width=radius*(.875+.062*sin(a*3+turn)+.039*sin(a*7)+.09*(noise(i+55)-.5));
    double r=reach(center,dir,width,context);
    skin[i][0]=base;
    for(int h=1;h<=RINGS;h++)skin[i][h]=floor(center.add(dir.scale(r*(h==RINGS?1.:h*.219))),context);
   }
  }
  return new Pool(center,radius,points,skin);
 }
}
