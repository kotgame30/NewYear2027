package fw.lynxlab;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

// The same local pose solver runs in the renderer and in the headless checks.
final class HoundPose {
 final Matrix4f[] bones=new Matrix4f[HoundRig.BONES.length];
 private final Quaternionf qa=new Quaternionf(),qb=new Quaternionf();
 private String name,advance;
 private float last,begin,oldPhase,basePhase;
 private boolean blend;
 private final float[] current=new float[bones.length*10],previous=current.clone();
 private static final int[] toes={HoundRig.joint("FR_Toes"),HoundRig.joint("FL_Toes"),HoundRig.joint("BR_Toes"),HoundRig.joint("BL_Toes")};
 HoundPose(){for(int i=0;i<bones.length;i++)bones[i]=new Matrix4f();}
 static float stride(String c){return "walk".equals(c)?1.35f:"run".equals(c)?2.32f:0;}
 static float lerp(float t,float a,float b){return a+t*(b-a);}
 private void sample(String c,float frame,float[] buf){
   var frames=HoundRig.CLIPS.get(c).frames();
   var a=frames[(int)frame];var b=frames[Math.min((int)frame+1,frames.length-1)];
   float t=frame-(int)frame;
   for(int k=0;k<buf.length;k+=10){
    qa.set(a[k+3],a[k+4],a[k+5],a[k+6]);qb.set(b[k+3],b[k+4],b[k+5],b[k+6]);qa.slerp(qb,t);
    for(int i=0;i<3;i++)buf[k+i]=lerp(t,a[k+i],b[k+i]);
    buf[k+3]=qa.x;buf[k+4]=qa.y;buf[k+5]=qa.z;buf[k+6]=qa.w;
   }
   if(HoundCombat.forClip(c)!=null)buf[0]=buf[1]=buf[2]=0;
 }
 float solve(String clip,float age,float phase,float now){
   var atk=HoundCombat.forClip(clip);
   if(!clip.equals(name)){
     advance=blend||stride(name)==0||stride(clip)==0?null:name;
     blend=name!=null&&now-last<3;
     System.arraycopy(current,0,previous,0,current.length);
     begin=now;name=clip;oldPhase=basePhase=phase;
   }
   last=now;
   float t=blend?Math.min(1,Math.max(0,(now-begin)/(atk==null?3:2))):1;
   if(atk!=null&&age>=atk.lock)t=1;
   blend=t<1;
   t=t*t*(3-2*t);
   int n=HoundRig.CLIPS.get(clip).frames().length-1;
   float f=stride(clip)>0?phase*n:"idle".equals(clip)?(age*3)%n:Math.min(n,age*3);
   sample(clip,f,current);
   if(blend&&advance!=null){
     float dist=phase-basePhase;
     if(dist<0)dist+=1;
     oldPhase=(oldPhase+dist*stride(clip)/stride(advance))%1;
     basePhase=phase;
     sample(advance,oldPhase*(HoundRig.CLIPS.get(advance).frames().length-1),previous);
   }
   for(int i=0;i<bones.length;i++){
     int k=i*10;
     qa.set(current[k+3],current[k+4],current[k+5],current[k+6]);
     if(blend){
       for(int a=k;a<k+3;a++)current[a]=lerp(t,previous[a],current[a]);
       qb.set(previous[k+3],previous[k+4],previous[k+5],previous[k+6]);qa.slerp(qb,1-t);
       current[k+3]=qa.x;current[k+4]=qa.y;current[k+5]=qa.z;current[k+6]=qa.w;
     }
     var m=bones[i];int parent=HoundRig.BONES[i].parent();
     if(parent<0)m.identity();else m.set(bones[parent]);
     m.translate(current[k],current[k+1],current[k+2]).rotate(qa);
   }
   // Lift a blended limb at the shoulder/hip, preserving every rigid segment.
   if(blend)for(int toe:toes){
     int paw=HoundRig.BONES[toe].parent();
     float min=Math.min(low(toe),low(paw));
     if(min<.001f){
       int i=toe;
       while(i>0&&HoundRig.BONES[i].name().contains("_")){
         var m=bones[i];m.m31(m.m31()+.001f-min);
         i=HoundRig.BONES[i].parent();
       }
     }
   }
   return f;
 }
 float low(int i){
   var m=bones[i];float y=Float.POSITIVE_INFINITY;
   float[] v=HoundRig.BONES[i].quad();
   for(int j=0;j<v.length;j+=8)y=Math.min(y,m.m01()*v[j]+m.m11()*v[j+1]+m.m21()*v[j+2]+m.m31());
   return y;
 }
}