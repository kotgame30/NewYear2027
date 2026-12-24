package fw.ll;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import java.util.WeakHashMap;
import static java.lang.Math.*;

// Only skip passive actors behind an entire opaque cross-section of the view cone.
// A single visible cell (including glass) defeats that section. Never test attacks.
final class Shelter {
 private static final WeakHashMap<Actor,Shelter> cache=new WeakHashMap<>();
 private final BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
 private Vec3 from=Vec3.ZERO, to=Vec3.ZERO;
 private int until;
 private boolean hidden;
 static boolean blocked(Actor e,double x,double y,double z) {
  if(e.kind==5||e.hurtTime>0||e.isCurrentlyGlowing()||e.distanceToSqr(x,y,z)<64)return false;
  switch(e.clip()){
   case "idle","hide","perch","scan","listen","sense": break;
   default:return false;
  }
  Shelter s=cache.computeIfAbsent(e,k->new Shelter());
  if(e.tickCount<s.until && s.from.distanceToSqr(x,y,z)<.0064 && s.to.distanceToSqr(e.position())<.0064)return s.hidden;
  s.from=new Vec3(x,y,z);s.to=e.position();s.until=e.tickCount+2;
  double dx=e.getX()-x,dy=e.getY()+e.getBbHeight()*.5-y,dz=e.getZ()-z;
  double r=switch(e.kind){case 1,4->2.6;case 2->1.45;default->1.6;};
  double h=e.getBbHeight()*.5+.85;
  return s.hidden=s.wall(e,1,y,z,x,dy,dz,dx,h,r,r)
      ||s.wall(e,0,x,y,z,dx,dy,dz,r,h,r)||s.wall(e,2,z,x,y,dz,dx,dy,r,r,h);
 }
 boolean wall(Actor e,int axis,double a,double b,double c,double da,double db,double dc,double ra,double rb,double rc){
  double d=abs(da);
  if(d<ra+1)return false;
  int dir=da<0?-1:1;
  var level=e.level();
  // Include a margin for motion since the last test. Sample the interior of each block.
  plane:for(int i=(int)floor(a)+dir; ;i+=dir){
   double t=(i+.5-a)*dir;
   if(t>=d-ra)return false;
   double lo=t/(d+ra),hi=t/(d-ra);
   double mb=b+db*(lo+hi)*.5,mc=c+dc*(lo+hi)*.5;
   double eb=abs(db)*(hi-lo)*.5+rb*hi+.14,ec=abs(dc)*(hi-lo)*.5+rc*hi+.14;
   for(int j=(int)floor(mb-eb);j<=mb+eb;j++)for(int k=(int)floor(mc-ec);k<=mc+ec;k++){
    if(axis==0)pos.set(i,j,k);else if(axis==1)pos.set(k,i,j);else pos.set(j,k,i);
    if(!level.getBlockState(pos).isSolidRender(level,pos))continue plane;
   }
   return true;
  }
 }
}