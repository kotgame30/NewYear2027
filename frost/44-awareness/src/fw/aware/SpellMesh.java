package fw.aware;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.nio.*;
import java.util.*;
import static java.lang.Math.*;

/** Rigid articulated mesh player. One native batch per pass, no entity per spark or bone. */
final class SpellMesh {
 record Library(String[] models,String[] clips,String[] schools,int count){}
 static final Library lib=new com.google.gson.Gson().fromJson(new String(bytes("library.json"),java.nio.charset.StandardCharsets.UTF_8),Library.class);
 record Part(String name,float[] xyz,int[] color,int[] index){}
 record Motion(int n,float seconds,float release,float recover,float[] data){}
 final Part[] parts;final Motion[] motion;final float height,width,depth;
 static final Map<String,SpellMesh> models=new HashMap<>();
 static String clip(int id){int n=Arcana.clip(id);return n<0?"shard":lib.clips[n];}
 static byte[] bytes(String name){
  try(var stream=SpellMesh.class.getResourceAsStream("/assets/frosteye/arcana/"+name)){
   if(stream==null)throw new IllegalStateException("Absent resource "+name);
   return stream.readAllBytes();
  }catch(Exception e){throw new IllegalStateException(name,e);}
 }
 SpellMesh(String name){
  var in=ByteBuffer.wrap(bytes(name+".bin"));
  if(in.getInt()!=0x46574d32)throw new IllegalStateException(name);
  parts=new Part[in.getInt()];motion=new Motion[in.getInt()];height=in.getFloat();width=in.getFloat();depth=in.getFloat();
  for(int n=0;n<parts.length;n++){
   byte[] key=new byte[in.getShort()&65535];in.get(key);
   int count=in.getInt(),ix=in.getInt();
   float[] xyz=new float[count*3];int[] c=new int[count],indices=new int[ix];
   for(int j=0;j<count;j++){
    xyz[j*3]=in.getFloat();xyz[j*3+1]=in.getFloat();xyz[j*3+2]=in.getFloat();c[j]=in.getInt();
   }
   in.asIntBuffer().get(indices);in.position(in.position()+4*ix);
   parts[n]=new Part(new String(key,java.nio.charset.StandardCharsets.UTF_8),xyz,c,indices);
  }
  for(int j=0;j<motion.length;j++){
   int frames=in.getInt();float seconds=in.getFloat(),release=in.getFloat(),recover=in.getFloat();
   float[] tracks=new float[frames*parts.length*13];in.asFloatBuffer().get(tracks);
   in.position(in.position()+4*tracks.length);motion[j]=new Motion(frames,seconds,release,recover,tracks);
  }
  if(in.hasRemaining())throw new IllegalArgumentException(name);
 }
 static void load(){
  if(models.containsKey("caster"))return;
  for(String name:lib.models)models.put(name,new SpellMesh(name));
  models.put("caster",new SpellMesh("caster"));
  if(models.get("caster").motion.length!=43||lib.count!=61)throw new IllegalStateException("Wrong spell library");
 }
 static final class Batch {
  private static final ByteBufferBuilder MEMORY=new ByteBufferBuilder(1<<20);
  final Vec3 eye;
  final Matrix4f root=new Matrix4f(),part=new Matrix4f(),local=new Matrix4f();
  final float[] pose=new float[13];
  final Vector3f scratch=new Vector3f();
  BufferBuilder mesh;int vertices;int budget;
  boolean spirit;
  int halo;
  float sweep,bottom;
  // A soft travelling band of reflected light, fading out through the feet.
  // Position is relative to the spirit rather than the player's camera.
  int spectral(int rgb,int opacity){
   float y=scratch.y-bottom;
   float t=max(0f,1f-abs(y-sweep)*3.35f);
   float lift=.08f+t*t*.52f;
   int rr=(rgb>>16)&255,gg=(rgb>>8)&255,bb=rgb&255;
   rr+=(int)(((halo>>16&255)-rr)*lift);
   gg+=(int)(((halo>>8&255)-gg)*lift);
   bb+=(int)(((halo&255)-bb)*lift);
   return (int)(opacity*(.33f+.67f*min(1f,max(0f,y*3.1f))))<<24|rr<<16|gg<<8|bb;
  }
  Batch(Vec3 eye,int limit){this.eye=eye;budget=limit;}
  void place(String name,Vec3 at,double scale,double yaw,double pitch,double roll,int state,double t,double alpha,boolean floor){
   place(name,at,scale,scale,scale,yaw,pitch,roll,state,t,alpha,floor);
  }
  void place(String name,Vec3 at,double sx,double sy,double sz,double yaw,double pitch,double roll,int state,double t,double alpha,boolean floor){
   if(alpha<.016||sx<.0005||vertices>=budget||!Double.isFinite(t))return;
   var model=models.get(name);if(model==null)return;
   root.translation((float)(at.x-eye.x),(float)(at.y-eye.y+(floor?model.height*sy*.5:0)),(float)(at.z-eye.z))
    .rotateYXZ((float)yaw,(float)pitch,(float)roll).scale((float)sx,(float)sy,(float)sz);
   draw(model,state,t,alpha);
  }
  void draw(SpellMesh model,int index,double t,double alpha){
   var track=model.motion[min(model.motion.length-1,max(0,index))];
   double time=clamp(t/track.seconds,0.,1.)*(track.n-1);
   int frame=min(track.n-2,(int)time);
   int span=model.parts.length*13;float k=(float)(time-frame);int start=frame*span;
   var a=track.data;
   for(int n=0;n<model.parts.length;n++){
    Part group=model.parts[n];if(group.index.length==0)continue;
    int offset=start+n*13;
    if(a[offset+12]<=0&&a[offset+span+12]<=0)continue;
    for(int j=0;j<13;j++)pose[j]=a[offset+j]+(a[offset+span+j]-a[offset+j])*k;
    int opacity=min(255,(int)(255*alpha*pose[12]));
    if(opacity<4||vertices+group.index.length>budget)continue;
    local.set(pose[0],pose[1],pose[2],0,pose[3],pose[4],pose[5],0,pose[6],pose[7],pose[8],0,pose[9],pose[10],pose[11],1);
    root.mul(local,part);
    if(mesh==null)mesh=new BufferBuilder(MEMORY,VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_COLOR);
    int prefix=opacity<<24;
    for(int i:group.index){
     int v=3*i;
     part.transformPosition(group.xyz[v],group.xyz[v+1],group.xyz[v+2],scratch);
     mesh.addVertex(scratch.x,scratch.y,scratch.z).setColor(spirit?spectral(group.color[i],opacity):prefix|group.color[i]);
    }
    vertices+=group.index.length;
   }
  }
  void finish(Matrix4f view,boolean depth){
   if(mesh==null)return;
   var data=mesh.build();mesh=null;if(data==null)return;
   var prev=RenderSystem.getShader();var stack=RenderSystem.getModelViewStack();
   stack.pushMatrix();if(view!=null)stack.set(view);RenderSystem.applyModelViewMatrix();
   RenderSystem.enableDepthTest();RenderSystem.depthMask(depth);RenderSystem.disableCull();
   RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
   try{RenderSystem.setShader(GameRenderer::getPositionColorShader);BufferUploader.drawWithShader(data);}
   finally{
    stack.popMatrix();RenderSystem.applyModelViewMatrix();RenderSystem.setShader(()->prev);
    RenderSystem.enableCull();RenderSystem.disableBlend();RenderSystem.depthMask(true);
   }
  }
 }
}
