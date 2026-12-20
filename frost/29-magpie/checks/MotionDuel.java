package fw.theatre;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import net.minecraft.world.phys.Vec3;

/** CPU-only integration of actual Duel paths and visual packet interpolation.
 * Has no networking or player controls. Time sampling assumes 6 frames/tick. */
public final class MotionDuel {
 static final int FRAMES=6;
 static final double Y=220, Z=-1575.5;
 static final ActorMotion[] models={new ActorMotion(0),new ActorMotion(1),new ActorMotion(2)};
 static final TreeMap<String,Integer> hits=new TreeMap<>();
 static final double[] stride=new double[2], maxYaw=new double[3], maxMove=new double[3];
 static final String[] largest={"","",""};
 static final Vec3[] prior=new Vec3[2];
 static final String[] prev={"",""};
 static final Duel model=new Duel();
 static double maxHitPos,maxHitAngle,maxEye,maxGem;
 static int cuts,connections,landings;
 static double maxLanding;
 static Vec3 packed(double x,double y,double z){
  return new Vec3((float)(1760.5+x),(float)(Y+y),(float)(Z+z));
 }
 static void evaluate(int i,double clock,Vec3 at,float yaw,String clip,int age,int impact,int flags,int right,int left){
  ActorMotion m=models[i];
  var p=m.position;
  float priorYaw=m.yaw;
  m.sample(clock,at,yaw,clip,age,impact,flags,right,left);
  if(p!=null){
   double move=p.distanceTo(m.position);
   if(i==2&&clip.equals("stagger")&&age==0&&clock==(int)clock){
    landings++;
    maxLanding=Math.max(move,maxLanding);
    MotionTest.near(m.position.distanceTo(at),0,1e-6,"landing anchor");
   }
   if(move>maxMove[i]){
    maxMove[i]=move;
    largest[i]=clip+"/"+age+"@"+(int)clock;
   }
   maxYaw[i]=Math.max(maxYaw[i],Math.abs(ActorMotion.delta(m.yaw-priorYaw)));
  }
  if((flags&4)!=0&&age==impact){
   if(clock==(int)clock)hits.merge(m.rig.slug+"/"+clip,1,Integer::sum);
   maxHitPos=Math.max(maxHitPos,m.position.distanceTo(at));
   maxHitAngle=Math.max(maxHitAngle,Math.abs(ActorMotion.delta(m.yaw-yaw)));
   MotionTest.near(m.age,impact,.00001,"impact phase");
   if(i<2)MotionTest.expect(java.util.Arrays.equals(m.pose,m.rig.motions.get("attack")[i==0?38:50]),"contact key");
  }
 }
 static int cue(int i){
  var d=model.doll(i);
  if(d.attacking())return (i==0?86:142)+(int)Math.round(Rig.attackTime(i,d.age(),d.impactTick()));
  if(d.clip().equals("tug"))return 13+d.age();
  if(d.clip().equals("wake"))return 44+d.age();
  if(model.time()<13)return model.time();
  if(d.cut())return Math.min(219,204+d.age());
  return i==0?68:40;
 }
 static void frame(int t,int f){
  double when=t+f/(double)FRAMES;
  var b=model.boss();
  int state=(b.warning()?2:0)|(b.contact()?4:0)|(model.doll(0).attacking()||model.doll(1).attacking()?128:0);
  evaluate(2,when,packed(b.x(),b.y(),b.z()),b.yaw(),b.clip(),b.age(),b.clip().equals("drop")?b.dropTicks():b.impactTick(),state,cue(0),cue(1));
  ActorMotion bird=models[2];
  for(int i=0;i<2;i++){
   var d=model.doll(i);
   Vec3 at=packed(d.x(),0,d.z());
   if(!d.clip().equals(prev[i]))stride[i]=0;
   int age=d.age();
   if(d.clip().equals("walk")&&prior[i]!=null){
    stride[i]+=prior[i].distanceTo(at)*(i==0?18/2.95:32/3.75);
    age=(int)Math.round(stride[i]);
   }
   if(d.cut())age=Math.min(age,2*Math.min(20,model.exposed()?model.exposedTicks():Duel.CUT_HOLD-d.age()));
   prev[i]=d.clip();prior[i]=at;
   int flags=(d.canCut()?1:0)|(d.warning()?2:0)|(d.attacking()&&d.age()==d.impactTick()?4:0)|(d.cut()?8:0);
   evaluate(i,when,at,d.yaw(),d.clip(),age,d.impactTick(),flags,d.impactTick(),d.targetId());
   var m=models[i];
   if(!d.cut()){
    Vec3 raw=null;
    if(d.canCut()){
     float[][] rows=m.rig.motions.get(d.clip());
     float[] key=rows[(int)Math.round(Rig.frame(i,d.clip(),age,d.impactTick(),rows.length-1))];
     int off=m.rig.eye*12;
     raw=at.add(new Vec3(key[off+3],key[off+7],key[off+11]).yRot((float)-Math.toRadians(d.yaw()))).add(0,.34,0);
    }
    Vec3[] cord=Rig.cord(bird.socket(i),bird.position.z,m.socket(i),raw,Y+4,Z-4);
    MotionTest.drift(bird,i,cord[0].subtract(m.position),m.position);
    MotionTest.drift(m,i,cord[4].subtract(m.position),m.position);
    if(raw!=null)maxGem=Math.max(maxGem,raw.distanceTo(cord[3]));
    connections++;
   }
  }
 }
 // Independent reference for the chest-space arm exchange and shears turn.
 static void armKeys(){
  Rig rig=Rig.RIGS[2];
  float[][] arms=rig.motions.get("ensemble"),step=rig.motions.get("walk");
  double maximum=0;
  int matrices=0;
  for(int t=0;t<arms.length;t++){
   float[] body=step[t%step.length].clone();
   for(int side=1;side<=2;side++){
    rig.sleeve(body,side,arms[t]);
    for(int j=0;j<rig.arm.length;j++)if(rig.arm[j]==side){
     matrices++;
     for(int row=0;row<3;row++){
      int chest=rig.chest+row*4;
      for(int col=0;col<4;col++){
       float expected=col==3?body[chest+3]:0;
       for(int k=0;k<3;k++){
        int source=rig.chest+4*k;
        float rot=body[chest]*arms[t][source]+body[chest+1]*arms[t][source+1]+body[chest+2]*arms[t][source+2];
        expected+=rot*(arms[t][12*j+4*k+col]-(col==3?arms[t][source+3]:0));
       }
       maximum=Math.max(maximum,Math.abs(expected-body[12*j+4*row+col]));
      }
     }
    }
   }
  }
  MotionTest.expect(maximum<=1.e-6,"sleeve mismatch");
  System.out.printf(Locale.ROOT,"PASS all 509 ensemble keys: %d arm transforms, peak element difference %.9f%n",matrices,maximum);
 }
 public static void main(String[] args){
  armKeys();
  int steps=3600;
  for(int t=0;t<steps;t++){
   model.phase2(t>=1800);
   List<Duel.Target> group=new ArrayList<>();
   for(int j=0;j<(t<1200?1:2);j++){
    double q=t*.015+j*Math.PI;
    double x=t<450?0:8*Math.cos(q),z=t<450?1:6*Math.sin(q);
    group.add(new Duel.Target(1+j,x,z,t<450?0:-.12*Math.sin(q),t<450?0:.09*Math.cos(q)));
   }
   if(t>600&&t%400>70)for(int j=0;j<2;j++)if(model.doll(j).canCut()&&model.doll(j).age()>5&&model.cut(j))cuts++;
   model.tick(group,(x,z)->true);
   for(int f=0;f<FRAMES;f++)frame(t,f);
  }
  System.out.printf(Locale.ROOT,"Landings %d, largest final frame displacement %.8f blocks%n",landings,maxLanding);
  MotionTest.expect(landings>5&&maxLanding<.13,"last drop step");
  MotionTest.expect(MotionTest.maxDrift<.000005,"attachment precision");
  MotionTest.expect(hits.size()==6&&cuts>10,"missing cue");
  MotionTest.expect(maxHitPos<.00001&&maxHitAngle<.001,"contact position or angle");
  MotionTest.expect(maxGem<.16001,"active knot outside cut volume");
  System.out.printf(Locale.ROOT,"PASS Duel synthetic relay ticks=%d frames=%d cords=%d cuts=%d contacts=%s%n",steps,steps*FRAMES,connections,cuts,hits);
  System.out.printf(Locale.ROOT,"PASS maxContactPositionDelta=%.9f blocks maxContactYawDelta=%.9f deg maxGemDelta=%.9f blocks maxSocketDelta=%.9f blocks%n",maxHitPos,maxHitAngle,maxGem,MotionTest.maxDrift);
  System.out.printf(Locale.ROOT,"Extended sample: %d of %d endpoints differ by >=0.000005 blocks, max at yaw=%.6f deg%n",MotionTest.smallDifferences,connections*2,MotionTest.largestYaw);
  for(int i=0;i<3;i++)System.out.printf(Locale.ROOT,"%s per 1/6 tick: yawMax=%.6f deg moveMax=%.6f blocks at=%s%n",models[i].rig.slug,maxYaw[i],maxMove[i],largest[i]);
 }
}
