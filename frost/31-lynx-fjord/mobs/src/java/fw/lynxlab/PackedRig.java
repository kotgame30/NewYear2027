package fw.lynxlab;
import java.io.*;
import java.util.*;

/** Baked GLB skin tracks. Each joint has a row-major 3x4 skin matrix, followed by its socket XYZ. */
final class PackedRig{
 final Map<String,Integer> sockets=new HashMap<>();
 final Map<String,float[][]> clips=new LinkedHashMap<>();
 final Map<String,Track> tracks=new LinkedHashMap<>();
 record Track(int start,int step,float[] points){
  float sample(float f,int k){
   float t=Math.max(0,Math.min(points.length/3-1,(f-start)*step));
   int i=(int)t;float u=points[i*3+k];
   return u+(points[Math.min(i+1,points.length/3-1)*3+k]-u)*(t-i);
  }
 }
 final int[] quads;
 final int lit;
 final float[] mesh,skin,positions;
 PackedRig(String kind) {
  try(var src=new DataInputStream(new BufferedInputStream(Objects.requireNonNull(PackedRig.class.getResourceAsStream("/assets/frostlynxlab/"+kind+".bin"))))){
   int n=src.readInt();skin=new float[n*15];
   for(int i=0;i<n;i++)sockets.put(src.readUTF(),i*15+12);
   lit=src.readInt();int nv=src.readInt();
   mesh=new float[nv*11];positions=new float[nv*6];
   for(int i=0;i<mesh.length;i++)mesh[i]=src.readFloat();
   quads=new int[src.readInt()];for(int i=0;i<quads.length;i++)quads[i]=src.readInt();
   for(int j=src.readInt();j>0;j--){
    String clip=src.readUTF();float[][] frames=new float[src.readInt()][skin.length];
    for(float[] tick:frames)for(int k=0;k<tick.length;k++)tick[k]=src.readFloat();
    clips.put(clip,frames);
   }
   for(int j=src.readInt();j>0;j--){
    String key=src.readUTF();int t0=src.readInt(),step=src.readInt();float[] pts=new float[src.readInt()*3];
    for(int k=0;k<pts.length;k++)pts[k]=src.readFloat();
    tracks.put(key,new Track(t0,step,pts));
   }
   if(src.read()!=-1)throw new IOException("trailing bytes "+kind);
  }catch(IOException ex){throw new UncheckedIOException(ex);}
 }
 int last(String clip){return clips.get(clip).length-1;}
 void pose(String clip,float f,float amount){
  float[][] frames=clips.get(clip);
  float q=Math.max(0,Math.min(frames.length-1,f));int i=(int)q;
  float[] a=frames[i],b=frames[Math.min(i+1,frames.length-1)];
  for(int j=0;j<a.length;j++){
   float v=a[j]+(b[j]-a[j])*(q-i);
   skin[j]=amount==1?v:skin[j]+(v-skin[j])*amount;
  }
 }
 void solve(){
  for(int i=0,j=0;i<mesh.length;i+=11,j+=6){
   int a=15*(int)mesh[i+8],b=15*(int)mesh[i+9];
   float weight=mesh[i+10];
   for(int k=0;k<3;k++,a+=4,b+=4){
    float x=skin[a],y=skin[a+1],z=skin[a+2],u=skin[a+3];
    if(weight>0){
     x+=(skin[b]-x)*weight;y+=(skin[b+1]-y)*weight;
     z+=(skin[b+2]-z)*weight;u+=(skin[b+3]-u)*weight;
    }
    positions[j+k]=mesh[i]*x+mesh[i+1]*y+mesh[i+2]*z+u;
    positions[j+k+3]=mesh[i+3]*x+mesh[i+4]*y+mesh[i+5]*z;
   }
  }
 }
}