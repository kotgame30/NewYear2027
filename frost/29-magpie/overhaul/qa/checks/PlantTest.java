package fw.theatre;

import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Observe the pose actually consumed by the cloth, sole meshes and threads.
 * Independent straight travel, stop, reverse and narrow beam walks. */
public final class PlantTest {
 private static final int SUB=9;
 private static Vec3 joint(ActorMotion m,int i){
  return m.position.add(new Vec3(m.pose[i+3],m.pose[i+7],m.pose[i+11]).yRot((float)-Math.toRadians(m.yaw)));
 }
 private static void run(int part,String clip,float yaw,double speed){
  var m=new ActorMotion(part);
  var step=StageStride.of(part);
  var ids=Arrays.asList(m.rig.name);
  Vec3 direction=new Vec3(0,0,speed).yRot((float)-Math.toRadians(yaw));
  int[] feet={ids.indexOf("foot_r")*12,ids.indexOf("foot_l")*12};
  Vec3[] anchor={null,null};
  int plants=0,samples=0;
  double drift=0,jointDrift=0,low=999;
  var base=step.pose[0];
  Vec3[] lengths=new Vec3[4];
  for(int t=0;t<=100;t++){
   Vec3 p=direction.scale(Math.min(t,94));
   for(int f=0;f<SUB;f++){
    m.sample(t+f/(double)SUB,p,yaw,clip,t,-1,0,44,44);
    if(t<6||t>=94)continue;
    for(int q=0;q<2;q++){
     int i=feet[q];
     for(int k=0;k<2;k++){
      int j=i-12*k;
      int key=2*q+k;
      if(lengths[key]==null)lengths[key]=new Vec3(base[j+3]-base[j-9],base[j+7]-base[j-5],base[j+11]-base[j-1]);
      jointDrift=Math.max(jointDrift,Math.abs(lengths[key].length()-joint(m,j).distanceTo(joint(m,j-12))));
     }
     double phase=(t-1+f/(double)SUB)*speed/step.length+q*.5;
     phase-=Math.floor(phase);
     if(phase>.009&&phase<step.stance-.009){
      Vec3 v=joint(m,i);
      if(anchor[q]==null){anchor[q]=v;plants++;}
      drift=Math.max(drift,anchor[q].distanceTo(v));
      samples++;
     }else anchor[q]=null;
     float[] vertices=m.rig.quads[i/12];
     for(int j=0;j<vertices.length;j+=9)
      low=Math.min(low,vertices[j]*m.pose[i+4]+vertices[j+1]*m.pose[i+5]+vertices[j+2]*m.pose[i+6]+m.pose[i+7]);
    }
   }
  }
  System.out.printf(Locale.ROOT,"PLANT %s %s speed=%.3f plants=%d samples=%d drift=%.7f leg=%.6f minY=%.6f%n",
    m.rig.slug,clip,speed,plants,samples,drift,jointDrift,low);
  if(plants<10||samples<160||drift>.0002||low<-.003||jointDrift>.0011)
   throw new AssertionError(m.rig.slug+" "+clip);
  if(!clip.equals("beam")){
   for(int off:feet)for(int j=off;j<off+12;j++)
    if(Math.abs(m.pose[j]-m.rig.motions.get("idle")[0][j])>.0001)throw new AssertionError("running after stop");
  }
 }
 private static void spacing(){
  // At the first landing the player can stand on the mark itself. The cue
  // remains locked there. The bird must reopen space before the first blow.
  for(double x:new double[]{0,.14,.87,1.33,1.72,2.38,4.,7.1}){
   var d=new Duel();var target=List.of(new Duel.Target(3,x,0,0,0));var b=d.boss();
   int contacts=0;
   for(int i=0;i<800;i++){
    for(int j=0;j<2;j++)if(d.doll(j).canCut())d.cut(j);
    d.tick(target,(u,v)->true);
    if(!b.contact()||b.clip().equals("dive"))continue;
    double gap=Math.hypot(b.x()-x,b.z());
    if(gap<1.46||b.zoneX()!=x||b.zoneZ()!=0)throw new AssertionError("contact "+x+" gap="+gap);
    contacts++;
    if(contacts==2)break;
   }
   if(contacts!=2)throw new AssertionError("chase lost at "+x);
  }
  System.out.println("PASS close quarters, 8 fixed positions, including directly under the cue");
 }
 public static void main(String[] args){
  run(0,"walk",0,.267);run(1,"walk",-42,.222);
  run(2,"beam",-90,.198);run(2,"chase",0,.366);run(2,"chase",15,-.293);
  spacing();
 }
}
