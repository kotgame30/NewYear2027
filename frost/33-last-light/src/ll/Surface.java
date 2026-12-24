package fw.ll;

import java.util.*;
import com.mojang.blaze3d.vertex.*;
import org.joml.Matrix4f;
import org.joml.Vector3f;

// Rigid parts only. Build levels once per model, keeping material seams and pivots.
final class Surface {
 private record Cell(int x,int y,int z){}
 private static final class Cluster {
  float x,y,z;int n;
  void add(float[] g,int i){x+=g[i];y+=g[i+1];z+=g[i+2];n++;}
 }
 private static float[] reduce(float[] g,float size) {
  if(g.length<=24*24)return g;
  var grid=new HashMap<Cell,Cluster>();
  Cluster[] ids=new Cluster[g.length/8];
  for(int k=0;k<g.length;k+=8){
   var cell=new Cell(Math.round(g[k]/size),Math.round(g[k+1]/size),Math.round(g[k+2]/size));
   var p=grid.computeIfAbsent(cell,z->new Cluster());
   ids[k/8]=p;p.add(g,k);
  }
  float[] out=new float[g.length];int t=0;
  for(int i=0;i<ids.length;i+=3){
   if(ids[i]==ids[i+1]||ids[i]==ids[i+2]||ids[i+1]==ids[i+2]) continue;
   for(int k=i;k<i+3;k++){
    Cluster c=ids[k];
    out[t++]=c.x/c.n;out[t++]=c.y/c.n;out[t++]=c.z/c.n;
    System.arraycopy(g,k*8+3,out,t,5);t+=5;
   }
  }
  return t==0?g:Arrays.copyOf(out,t);
 }
 static float[][] build(float[][] parts,float size){
  float[][] result=new float[parts.length][];
  for(int i=0;i<parts.length;i++)result[i]=reduce(parts[i],size);
  return result;
 }
 private final Matrix4f bone=new Matrix4f(),m=new Matrix4f();
 private final Vector3f n=new Vector3f();
 // Compose once per bone. The original exporter splits ABC / ACD along the game's diagonal.
 static boolean same(float[] g,int i,int j){
  for(int k=0;k<8;k++)if(g[i+k]!=g[j+k])return false;
  return true;
 }
 void draw(PoseStack.Pose camera,VertexConsumer out,float[] q,int s,float[] g,int overlay,int light){
  bone.set(q[s],q[s+8],-q[s+4],0, q[s+1],q[s+9],-q[s+5],0, q[s+2],q[s+10],-q[s+6],0, q[s+3],q[s+11],-q[s+7],1);
  camera.pose().mul(bone,m);
  for(int j=0;j<g.length;j+=24){
   bone.transformDirection(g[j+3],g[j+4],g[j+5],n);
   camera.transformNormal(n.x,n.y,n.z,n);
   boolean pair=j+48<=g.length&&same(g,j,j+24)&&same(g,j+16,j+32)
      &&g[j+3]==g[j+27]&&g[j+4]==g[j+28]&&g[j+5]==g[j+29];
   for(int k=0;k<4;k++){
    int t=j+(k==3?(pair?40:16):k*8);float x=g[t],y=g[t+1],z=g[t+2];
    out.addVertex(m.m00()*x+m.m10()*y+m.m20()*z+m.m30(),
        m.m01()*x+m.m11()*y+m.m21()*z+m.m31(),
        m.m02()*x+m.m12()*y+m.m22()*z+m.m32(),-1,g[t+6],g[t+7],overlay,light,n.x,n.y,n.z);
   }
   if(pair)j+=24;
  }
 }
}