package fw.theatre;

import java.util.Arrays;
import java.util.Locale;
import static fw.theatre.ActingTest.*;

/** Project actual mesh vertices, including both blades and the loose thread. */
public final class CurtainCallTest {
 private static double floor(Rig rig,float[] p,int first,int last){
  double h=Double.POSITIVE_INFINITY;
  for(int j=first;j<=last;j++){
   float[] v=rig.quads[j];
   int y=j*12+4;
   for(int k=0;k<v.length;k+=9)
    h=Math.min(h,p[y]*v[k]+p[y+1]*v[k+1]+p[y+2]*v[k+2]+p[y+3]);
  }
  return h;
 }
 public static void main(String[] args){
  Rig rig=Rig.RIGS[2];
  float[] neutral=rig.motions.get("idle")[0].clone();
  for(int arm=1;arm<=2;arm++)rig.sleeve(neutral,arm,rig.motions.get("ensemble")[136]);
  float[] hold=null,prev=null;
  double travel=0,low=1,shear=1,thread=1,bill=1,step=0;
  for(int frame=0;frame<=288;frame++){
   double t=frame/8.;
   float[] p=neutral.clone();
   CurtainCall.pose(rig,p,t);
   rigid(p);
   if(t==0)check(Arrays.equals(p,neutral),"seamless start");
   if(t==30)hold=p;
   if(t>30)check(Arrays.equals(p,hold),"hold");
   check(Arrays.equals(neutral,0,12,p,0,12),"fixed anchor");
   for(int foot:new int[]{8,14})travel=Math.max(travel,delta(p,neutral,foot));
   for(int[] edge:new int[][]{{6,7},{7,8},{12,13},{13,14},{27,30},{32,33},{33,34},{34,43},{43,45},{43,47},{35,36},{36,37},{37,38},{39,40},{40,42}})
    check(Math.abs(d(neutral,edge[0],edge[1])-d(p,edge[0],edge[1]))<.00001,"joint");
   low=Math.min(low,floor(rig,p,1,48));
   shear=Math.min(shear,floor(rig,p,43,47));
   thread=Math.min(thread,floor(rig,p,40,42));
   bill=Math.min(bill,floor(rig,p,30,31));
   if(t==16)check(floor(rig,p,6,7)<.08,"knees");
   if(t==26)check(floor(rig,p,43,47)<.012&&floor(rig,p,30,31)<.05,"contact");
   if(prev!=null)for(int j=1;j<49;j++)step=Math.max(step,delta(p,prev,j));
   prev=p;
  }
  System.out.printf(Locale.ROOT,"289 samples @160Hz. Low %.6f shear %.5f thread %.5f bill %.5f foot drift %.8f max joint step %.5f%n",low,shear,thread,bill,travel,step);
  check(low>=-.00001&&travel<.00001&&step<.1,"floor, feet and continuity");
  System.out.println("PASS CurtainCallTest");
 }
}
