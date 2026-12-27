package fw.lynxlab;
import java.io.*;
import java.util.*;
final class HoundRig {
 record Joint(String name,int parent,float[] quad){}
 record Clip(float[][] frames){}
 static final Joint[] BONES;
 static final Map<String,Clip> CLIPS;
 static final int HEAD;
 static int joint(String name){
   for(int i=0;i<BONES.length;i++) if(BONES[i].name().equals(name)) return i;
   throw new IllegalStateException(name);
 }
 static{
  try(var stream=new DataInputStream(new BufferedInputStream(Objects.requireNonNull(HoundRig.class.getResourceAsStream("/assets/frostlynxlab/hound.hnd"))))){
   if(stream.readInt()!=0x484e4432)throw new IOException("Wrong Hound rig version");
   BONES=new Joint[stream.readInt()];
   if(BONES.length!=34)throw new IOException("Unexpected Hound bone count");
   int h=-1,q=0;
   for(int i=0;i<BONES.length;i++){
    String name=stream.readUTF();
    int parent=stream.readInt(),n=stream.readInt();
    if(parent>=i||n<0||n>25000||n%4!=0)throw new IOException("Bad Hound joint "+name);
    float[] m=new float[n*8];
    for(int j=0;j<m.length;j++)m[j]=stream.readFloat();
    BONES[i]=new Joint(name,parent,m);q+=n/4;if("Head".equals(name))h=i;
   }
   HEAD=h;
   if(h<0||q!=1092||stream.readInt()!=8)throw new IOException("Incomplete Hound resources: "+q);
   var clips=new LinkedHashMap<String,Clip>();
   for(int i=0;i<8;i++){
    String name=stream.readUTF();int n=stream.readInt();
    if(n<2||n>240)throw new IOException("Unexpected clip length "+name);
    float[][] m=new float[n][BONES.length*10];
    for(float[] f:m)for(int j=0;j<f.length;j++){f[j]=stream.readFloat();if(!Float.isFinite(f[j]))throw new IOException("Bad animation float");}
    if(clips.put(name,new Clip(m))!=null)throw new IOException("Duplicate clip "+name);
   }
   if(!clips.keySet().equals(Set.of("idle","walk","run","bite","dash","hop","hurt","death"))||stream.read()!=-1)throw new IOException("Wrong animation inventory");
   CLIPS=Map.copyOf(clips);
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
 }
}
