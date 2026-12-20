package fw.theatre;
import net.minecraft.world.phys.Vec3;

public final class GazeTest {
 public static void main(String[] args) throws Exception {
  var yaw=ActorMotion.class.getDeclaredField("glanceYaw");
  yaw.setAccessible(true);
  for(int dir:new int[]{1,-1}){
   var bird=new ActorMotion(2);
   float previous=0;
   // Circle behind her, then reappear at the opposite shoulder in one stagger.
   for(int f=0;f<=120;f++){
    double a=Math.toRadians(dir*(160+Math.min(f,84)*140./84));
    bird.watch(f/6.,Vec3.ZERO,0,new Vec3(-Math.sin(a),1.6,Math.cos(a)),true);
    float actual=Math.clamp(yaw.getFloat(bird),-78,78);
    if(f>0&&Math.abs(actual-previous)>28./6+.001)throw new AssertionError("neck snapped");
    if(f==16&&actual*dir<70)throw new AssertionError("flipped in rear dead band");
    previous=actual;
   }
   System.out.println("target="+(-60*dir)+" neck="+previous);
   if(Math.abs(previous+60*dir)>.01)throw new AssertionError("wrong shoulder");
  }
  System.out.println("PASS GazeTest");
 }
}
