package fw.theatre;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import java.util.Arrays;
import java.util.Locale;

/** Exercise the real Minecraft frustum with the complete three baked meshes.
 * The oracle encloses every transformed reference vertex, independently of
 * the per-bone centre/half-extent method in BoneMesh. */
public final class MeshBounds {
 static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static final class Buffer implements VertexConsumer {
  static final int WIDTH=11;
  final int[] payload=new int[11000*WIDTH];
  int offset;
  public void addVertex(float x,float y,float z,int color,float u,float v,int overlay,int light,float nx,float ny,float nz){
   put(x);put(y);put(z);payload[offset++]=color;put(u);put(v);payload[offset++]=overlay;payload[offset++]=light;
   put(nx);put(ny);put(nz);
  }
  void put(float v){payload[offset++]=Float.floatToRawIntBits(v);}
  float at(int i){return Float.intBitsToFloat(payload[i]);}
  public VertexConsumer addVertex(float x,float y,float z){throw new AssertionError();}
  public VertexConsumer setColor(int r,int g,int b,int a){throw new AssertionError();}
  public VertexConsumer setUv(float u,float v){throw new AssertionError();}
  public VertexConsumer setUv1(int u,int v){throw new AssertionError();}
  public VertexConsumer setUv2(int u,int v){throw new AssertionError();}
  public VertexConsumer setNormal(float x,float y,float z){throw new AssertionError();}
 }
 static final class Camera extends Frustum {
  final AABB[] queried=new AABB[64];
  final boolean[] visible=new boolean[64];
  int n;
  Camera(float pitch,float yaw,float fov,Vec3 at){
   super(new Matrix4f().rotateX(pitch).rotateY(yaw),new Matrix4f().perspective(fov,1.6f,.05f,112f));
   prepare(at.x,at.y,at.z);
  }
  @Override public boolean isVisible(AABB box){
   queried[n]=box;return visible[n++]=super.isVisible(box);
  }
  boolean oracle(AABB box){return super.isVisible(box);}
 }
 static final Buffer original=new Buffer(),kept=new Buffer();
 static final BoneMesh mesh=new BoneMesh();
 static int complete,partial,omitted,boxes,eligible,drawn,tested;
 static void check(ActorMotion m,Camera cam,Vec3 anchor,float yaw){
  var rotation=Axis.YP.rotationDegrees(yaw);
  PoseStack ps=new PoseStack();
  ps.mulPose(rotation);
  original.offset=kept.offset=0;
  mesh.draw(ps.last(),original,m.rig,m.pose,0xb39b85a8,113,77);
  require(mesh.culledVertices()==0,"unculled overload");
  mesh.draw(ps.last(),kept,m.rig,m.pose,0xb39b85a8,113,77,cam,anchor,rotation);
  require(mesh.culledVertices()*Buffer.WIDTH==original.offset-kept.offset,"incorrect number of rejected vertices");
  int start=0,target=0,index=0;
  for(float[] section:m.rig.quads){
   if(section.length==0)continue;
   int end=start+section.length/9*Buffer.WIDTH;
   AABB box=cam.queried[index];
   require(box!=null,"missing bounds");
   double x0=Double.MAX_VALUE,y0=x0,z0=x0,x1=-x0,y1=x1,z1=x1;
   for(int i=start;i<end;i+=Buffer.WIDTH){
    double x=anchor.x+original.at(i),y=anchor.y+original.at(i+1),z=anchor.z+original.at(i+2);
    x0=Math.min(x0,x);y0=Math.min(y0,y);z0=Math.min(z0,z);
    x1=Math.max(x1,x);y1=Math.max(y1,y);z1=Math.max(z1,z);
   }
   require(x0>=box.minX+.124&&x1<=box.maxX-.124&&y0>=box.minY+.124&&y1<=box.maxY-.124
       &&z0>=box.minZ+.124&&z1<=box.maxZ-.124,"transformed vertex outside conservative bounds");
   if(cam.oracle(new AABB(x0,y0,z0,x1,y1,z1))){
    eligible++;
    require(cam.visible[index],"visible bone incorrectly omitted");
   }
   if(cam.visible[index]){
    require(Arrays.equals(original.payload,start,end,kept.payload,target,target+end-start),
      "vertex order, UV, tint, overlay, light or normals changed");
    target+=end-start;
   }
   start=end;index++;
  }
  require(index==cam.n&&start==original.offset&&target==kept.offset,"output mismatch");
  boxes+=index;tested+=start/Buffer.WIDTH;drawn+=target/Buffer.WIDTH;
  if(target==start)complete++;else if(target==0)omitted++;else partial++;
 }
 public static void main(String[] args){
  Vec3 origin=new Vec3(1760.5,220,-1575.5);
  for(int actor=0;actor<3;actor++){
   int c0=complete,p0=partial,o0=omitted;
   String[] tracks=actor<2?new String[]{"walk","attack","tug","cut"}:
     new String[]{"beam","thrust","dive","backhand","slash","rise","stagger"};
   for(String clip:tracks)for(int turn=0;turn<60;turn++){
    ActorMotion motion=new ActorMotion(actor);
    int impact=actor==0?18:actor==1?23:switch(clip){case "backhand"->16;case "slash"->14;case "thrust"->23;default->25;};
    int age=turn%3==0?impact:(turn*11)%36;
    float yaw=turn%3==0?-179.99f:turn%3==1?179.99f:turn*13.4f;
    motion.sample(0,origin,yaw,clip,age,impact,turn%2==0?128:0,turn*2,turn*3);
    float pitch=turn%10==0?0:(float)(Math.sin(turn)*.48);
    float look=(float)(turn%10==0?0:turn%10==1?Math.PI:Math.sin(turn*1.82)*1.38);
    double distance=turn%10<=1?6:.32+turn%7*.8;
    var eye=origin.add(0,1.45,distance);
    Camera camera=new Camera(pitch,look,(float)Math.toRadians(50+turn%6*7),eye);
    check(motion,camera,origin,-yaw);
   }
   require(complete>c0&&partial>p0&&omitted>o0,"missing wholly visible, partially visible or fully culled view");
  }
  System.out.printf(Locale.ROOT,"PASS MeshBounds actual Frustum full=%d partial=%d outside=%d posedBoxes=%d directVisible=%d missing=0%n",complete,partial,omitted,boxes,eligible);
  System.out.printf(Locale.ROOT,"PASS original=%d emitted=%d skipped=%d exact retained vertex order/xyz/UV/shade/overlay/light/normal; >=0.124 block margin%n",tested,drawn,tested-drawn);
 }
}
