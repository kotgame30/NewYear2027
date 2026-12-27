package fw.theatre;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import java.io.*;
import java.util.*;

final class RaglingVisual extends EntityRenderer<Ragling>{
 @Override protected boolean shouldShowName(Ragling entity){return false;}

 static final ResourceLocation TEX=ResourceLocation.fromNamespaceAndPath("frosttheatre","textures/entity/ragling.png");
 record Vertex(float x,float y,float z,float u,float v,float nx,float ny,float nz){}
 static final class Bone{
  float[] at;
  final List<Bone> child=new ArrayList<>();
  final List<Vertex> vertices=new ArrayList<>();
  final float fabric;
  Bone(float[] a,String key){at=a;fabric=Footwork.cloth(key);}
 }
 record Track(Bone bone,String action,float[][] rows){}
 record Clip(float seconds,Map<Bone,List<Track>> tracks){}
 static final Map<String,Bone> BONES=new LinkedHashMap<>();
 static final Map<String,Clip> CLIPS=new HashMap<>();
 static final int[][][] FACE={
  {{1,1,0},{1,0,0},{0,0,0},{0,1,0}},{{0,1,1},{0,0,1},{1,0,1},{1,1,1}},
  {{0,1,0},{0,0,0},{0,0,1},{0,1,1}},{{1,1,1},{1,0,1},{1,0,0},{1,1,0}},
  {{0,0,0},{1,0,0},{1,0,1},{0,0,1}},{{0,1,1},{1,1,1},{1,1,0},{0,1,0}}
 };
 static final int[][] NORMAL={{0,0,-1},{0,0,1},{-1,0,0},{1,0,0},{0,-1,0},{0,1,0}};
 static{
  try(BufferedReader br=new BufferedReader(new InputStreamReader(
      Footwork.clips("ragling"),
      java.nio.charset.StandardCharsets.UTF_8))){
    String ln;Clip cur=null;
    while((ln=br.readLine())!=null){
      String[] c=ln.split("\\|");
      switch(c[0]){
        case "g"->{var b=new Bone(numbers(c[3]),c[1]);BONES.put(c[1],b);if(!c[2].equals("-"))BONES.get(c[2]).child.add(b);}
        case "b"->bake(BONES.get(c[1]),numbers(c[2]),numbers(c[3]),numbers(c[4]),numbers(c[5]),numbers(c[6]));
        case "a"->{cur=new Clip(Float.parseFloat(c[2]),new IdentityHashMap<>());CLIPS.put(c[1],cur);}
        case "k"->{float[][] rows=new float[c.length-3][];for(int i=3;i<c.length;i++)rows[i-3]=numbers(c[i]);var bone=Objects.requireNonNull(BONES.get(c[1]));cur.tracks.computeIfAbsent(bone,k->new ArrayList<>()).add(new Track(bone,c[2],rows));}
        default->throw new IllegalArgumentException("ragling model row");
      }
    }
    if(BONES.size()!=33||CLIPS.size()!=7||!CLIPS.containsKey("claw"))throw new IllegalStateException("Ragling rig incomplete");
  }catch(Exception e){throw new ExceptionInInitializerError(e);}
 }
 static void bake(Bone b,float[] lo,float[] hi,float[] uv,float[] p,float[] r){
  var rotation=new org.joml.Quaternionf().rotationZYX((float)Math.toRadians(r[2]),(float)Math.toRadians(r[1]),(float)Math.toRadians(r[0]));
  for(int f=0;f<6;f++){
   var n=NORMAL[f];var nv=rotation.transform(new org.joml.Vector3f(n[0],n[1],n[2]));
   for(int j=0;j<4;j++){
    var q=FACE[f][j];
    var c=rotation.transform(new org.joml.Vector3f((q[0]==0?lo[0]:hi[0])-p[0],(q[1]==0?lo[1]:hi[1])-p[1],(q[2]==0?lo[2]:hi[2])-p[2]));
    b.vertices.add(new Vertex(c.x+p[0]-b.at[0],c.y+p[1]-b.at[1],c.z+p[2]-b.at[2],uv[j<2?0:2]/128f,uv[(j==0||j==3)?1:3]/64f,nv.x,nv.y,nv.z));
   }
  }
 }
 static float[] numbers(String s){var v=s.split(",");float[] p=new float[v.length];for(int i=0;i<v.length;i++)p[i]=Float.parseFloat(v[i]);return p;}
 static final float[] ORIGIN={0,0,0};
 static final Set<Bone> STRIDE_LEGS=Set.of(BONES.get("hip_0"), BONES.get("hip_1"), BONES.get("hip_2"), BONES.get("hip_3"), BONES.get("shin_0"), BONES.get("shin_1"), BONES.get("shin_2"), BONES.get("shin_3"));
 RaglingVisual(EntityRendererProvider.Context c){super(c);shadowRadius=.50f;}
 @Override public ResourceLocation getTextureLocation(Ragling p){return TEX;}
 @Override public void render(Ragling e,float yaw,float partial,PoseStack ps,MultiBufferSource buffers,int light){
  if(e.isInvisible())return;
  var motion=e.footwork;
  float stepT=motion.sample(e,partial,0.84)*CLIPS.get("walk").seconds;
  String id=e.activeClip();
  if(id.equals("walk")&&motion.stopped())id="idle";
  Clip clip=CLIPS.getOrDefault(id,CLIPS.get("idle"));
  int age=e.clipAge();
  float t=id.equals("pounce")?RagRules.pose(age+partial)/16f:(age+partial)/20f;
  if(id.equals("idle")||id.equals("walk")||id.equals("ready"))t%=clip.seconds;
  else t=Math.min(t,clip.seconds);
  if(id.equals("walk"))t=stepT;
  float stride=0;
  if(id.equals("claw")||(id.equals("pounce")&&(age<=RagRules.LOCK||age>RagRules.IMPACT))){
   stride=motion.stride;
  }
  ps.pushPose();
  try{
   ps.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial,e.yRotO,e.getYRot())));
   ps.scale(1.5f/16f,1.5f/16f,1.5f/16f);
   var v=buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
   draw(BONES.get("root"),ORIGIN,clip,t,ps,v,light,OverlayTexture.pack(0,e.hurtTime>0),stride,stepT,motion);
  }finally{ps.popPose();}
  super.render(e,yaw,partial,ps,buffers,light);
 }
 static void draw(Bone b,float[] parent,Clip clip,float t,PoseStack ps,VertexConsumer v,int light,int overlay,float stride,float stepT,Footwork motion){
  ps.pushPose();
  ps.translate(b.at[0]-parent[0],b.at[1]-parent[1],b.at[2]-parent[2]);
  for(Track tr:clip.tracks.getOrDefault(b,List.of())){
   var rows=tr.rows;int j=0;while(j<rows.length-2&&t>rows[j+1][0])j++;
   float[] a=rows[j],z=rows[Math.min(j+1,rows.length-1)];
   float k=a[0]==z[0]?0:Mth.clamp((t-a[0])/(z[0]-a[0]),0,1);
   float x=Mth.lerp(k,a[1],z[1]),y=Mth.lerp(k,a[2],z[2]),w=Mth.lerp(k,a[3],z[3]);
   if(tr.action.equals("position"))ps.translate(x,y,w);
   else if(tr.action.equals("scale"))ps.scale(x,y,w);
   else{
    ps.mulPose(Axis.ZP.rotationDegrees(w));ps.mulPose(Axis.YP.rotationDegrees(y));ps.mulPose(Axis.XP.rotationDegrees(x));
   }
  }
  if(b.fabric>0){
   ps.mulPose(Axis.XP.rotationDegrees(motion.lean(b.fabric)));
   ps.mulPose(Axis.ZP.rotationDegrees(motion.sway(b.fabric)));
  }
  if(stride>.01f&&STRIDE_LEGS.contains(b)){
   for(Track tr:CLIPS.get("walk").tracks.getOrDefault(b,List.of())){
    if(tr.action.equals("scale"))continue;
    var keys=tr.rows;int j=0;while(j<keys.length-2&&stepT>keys[j+1][0])j++;
    var a=keys[j];var z=keys[Math.min(j+1,keys.length-1)];
    float k=a[0]==z[0]?0:Mth.clamp((stepT-a[0])/(z[0]-a[0]),0,1);
    float x=Mth.lerp(k,a[1],z[1])*stride,y=Mth.lerp(k,a[2],z[2])*stride,w=Mth.lerp(k,a[3],z[3])*stride;
    if(tr.action.equals("position"))ps.translate(x,y,w);
    else{
     ps.mulPose(Axis.ZP.rotationDegrees(w));ps.mulPose(Axis.YP.rotationDegrees(y));ps.mulPose(Axis.XP.rotationDegrees(x));
    }
   }
  }
  var pose=ps.last();
  for(Vertex q:b.vertices)
   v.addVertex(pose.pose(),q.x,q.y,q.z).setColor(-1).setUv(q.u,q.v).setOverlay(overlay).setLight(light).setNormal(pose,q.nx,q.ny,q.nz);
  for(Bone child:b.child)draw(child,b.at,clip,t,ps,v,light,overlay,stride,stepT,motion);
  ps.popPose();
 }
}
