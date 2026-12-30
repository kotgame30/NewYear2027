package fw.aware;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import java.util.*;
import static java.lang.Math.*;
import static fw.aware.BladeFilm.*;

/** A blade's previous rendered positions, not another simulated attack.
 * Only the portion of the edge in motion leaves a short transparent wake. */
final class EdgeTrace {
 static final Map<Player,Track[]> paths=new WeakHashMap<>();
 private record Sample(double tick,Vec3 tip,Vec3 inner){
  Vec3 at(double f){return tip.lerp(inner,f);}
 }
 static final class Track {
  final Deque<Sample> samples=new ArrayDeque<>();
  int oil=-1;Item sword;
  void reset(){samples.clear();}
 }
 static Vec3 point(Matrix4f matrix,double w){
  var v=matrix.transformPosition((float)w,(float)w,.5f,new org.joml.Vector3f());
  return new Vec3(v.x,v.y,v.z);
 }
 static void band(BladeFilm out,Sample a,Sample b,double from,double to,int c1,int c2,
                  double near,double far,double one,double two){
  out.vertex(a.at(from),c1,near*one);out.vertex(a.at(to),c2,far*one);
  out.vertex(b.at(to),c2,far*two);out.vertex(b.at(from),c1,near*two);
 }
 static void draw(Track tr,Matrix4f mat,MultiBufferSource src,ItemStack sword,int k,double now,double force,boolean first){
  double length=first?1.87:2.55;
  var s=new Sample(now,point(mat,tip(sword)-.009),point(mat,start(sword)));
  Sample last=tr.samples.peekLast();
  if(last!=null&&(tr.oil!=k||tr.sword!=sword.getItem()||now<last.tick||now-last.tick>1.5||
     s.tip.distanceToSqr(last.tip)>2.25||s.inner.distanceToSqr(last.inner)>1.21)){
   tr.reset();last=null;
  }
  tr.oil=k;tr.sword=sword.getItem();
  while(!tr.samples.isEmpty()&&tr.samples.getFirst().tick<=now-length)tr.samples.removeFirst();
  if(force>.012&&tr.samples.size()>0){
   var out=new BladeFilm(new Matrix4f(),src);Sample a=null;
   // Newest edge at the tip, vanishing away from it. The outer line fades
   // considerably faster than the wash to avoid tracing a hard fan.
   for(var z:tr.samples){
    if(a!=null)strip(out,a,z,k,now,length,force,first);
    a=z;
   }
   if(a!=null)strip(out,a,s,k,now,length,force,first);
  }
  if(last==null||now-last.tick>.082)tr.samples.addLast(s);
  while(tr.samples.size()>28)tr.samples.removeFirst();
 }
 static void strip(BladeFilm out,Sample a,Sample b,int k,double now,double length,double force,boolean first){
  double dt=b.tick-a.tick;
  if(dt<=.0001)return;
  Vec3 da=a.tip.subtract(b.tip),db=a.inner.subtract(b.inner);
  double speed=da.subtract(db).length()/dt;
  double q=force*gate(speed,.028,.245)*(first?.63:.9);
  if(q<.005)return;
  double one=q*pow(max(0,1-(now-a.tick)/length),1.46),two=q*pow(max(0,1-(now-b.tick)/length),1.46);
  int c=color(k),hot=HOT[k];
  band(out,a,b,-.035,.056,c,c,.0,.45,one,two);
  band(out,a,b,.056,.57,c,DEEP[k],.45,0,one,two);
  band(out,a,b,.052,.082,hot,c,.91,.47,one,two);
  band(out,a,b,.24,.254,hot,c,.31,.16,one,two);
 }
 static void update(ItemStack sword,ItemDisplayContext view,PoseStack pose,MultiBufferSource src,int k,double now){
  var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
  boolean first=view.firstPerson(),right=view==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND||view==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
  Player owner=first?mc.player:null;
  if(!first){
   for(var x:mc.level.players())if(x.getMainHandItem()==sword||x.getOffhandItem()==sword){owner=x;break;}
  }
  if(owner==null||owner.isSpectator()||!owner.isAlive()||owner.isInvisible()&&!first)return;
  boolean off=right!=(owner.getMainArm()==HumanoidArm.RIGHT);
  ItemStack actual=off?owner.getOffhandItem():owner.getMainHandItem();
  if(actual!=sword&&(!first||!ItemStack.isSameItemSameComponents(actual,sword)))return;
  int index=(first?0:2)+(right?0:1);
  var set=paths.get(owner);
  boolean active=false;
  var beat=SteelPose.beats.get(owner.getId());
  if(beat!=null&&now-beat.contact()>=-3.57&&now-beat.contact()<4.66)
   active=beat.kind()>=17?!off:beat.sign()==(right?1:-1);
  if(!active)for(var cut:DuetView.arcs)if(cut.player()==owner.getId()&&cut.off()==off&&abs(now-cut.tick())<=3.7){active=true;break;}
  if(!active)active=CrossView.cuts.containsKey(owner)||!off&&(WhirlView.spins.containsKey(owner)||FrostArcView.swing.containsKey(owner.getId()));
  if(owner.isUsingItem()||!active){
   if(set!=null&&set[index]!=null)set[index].reset();
   return;
  }
  if(set==null){set=new Track[4];paths.put(owner,set);}
  var tr=set[index];if(tr==null)set[index]=tr=new Track();
  draw(tr,pose.last().pose(),src,sword,k,now,1,first);
 }
}
