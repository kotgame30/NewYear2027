package fw.stitch;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;

import net.minecraft.resources.ResourceLocation;

import org.joml.Matrix4f;
import org.joml.Vector3f;

final class StitchRenderer {
 static final ResourceLocation FABRIC=ResourceLocation.fromNamespaceAndPath("stitch","textures/stitch.png");
 static final ResourceLocation ICON=ResourceLocation.fromNamespaceAndPath("stitch","textures/icon.png");
 private final StitchRig rig=StitchRig.INSTANCE;
 private final float[] scratch=new float[12*rig.bones.length];
 private final Matrix4f bone=new Matrix4f(),model=new Matrix4f();
 private final Vector3f normal=new Vector3f(),u=new Vector3f(),v=new Vector3f();
 private static final float BOW_X=-.20573985f, BOW_Y=-.22545757f, BOW_Z=.036f;
 private final int grip=java.util.List.of(rig.bones).indexOf("leaf_long")*12;
 // The palm holds the large bow, not the hinge. Follow the moving socket,
 // including the shoulder rotation and the interpolation between keyframes.
 void blade(PoseStack stack,MultiBufferSource buffers,int light,int overlay,String clip,double time,boolean held){
  var pose=rig.pose(clip,time,scratch);
  if(held)stack.translate(-component(pose,grip),-component(pose,grip+4),-component(pose,grip+8));
  draw(stack.last(),buffers,light,overlay,pose,clip.equals("mark")&&time>=2);
 }
 private static float component(float[] p,int i){
  return p[i]*BOW_X+p[i+1]*BOW_Y+p[i+2]*BOW_Z+p[i+3];
 }
 private void draw(PoseStack.Pose root,MultiBufferSource buffers,int light,int overlay,float[] pose,boolean thread){
  var out=buffers.getBuffer(RenderType.entityCutoutNoCull(FABRIC));
  int fill=LightTexture.pack(Math.max(11,LightTexture.block(light)),LightTexture.sky(light));
  for(int j=0;j<rig.faces.length;j++){
   var q=rig.faces[j]; int t=j*12;
   if(q.length==0||(!thread&&rig.bones[j].equals("gold_turn")))continue;
   bone.set(pose[t],pose[t+4],pose[t+8],0,pose[t+1],pose[t+5],pose[t+9],0,
            pose[t+2],pose[t+6],pose[t+10],0,pose[t+3],pose[t+7],pose[t+11],1);
   if(Math.abs(bone.determinant3x3())<1.e-10f)continue;
   root.pose().mul(bone,model);
   for(int k=0;k<q.length;k+=36){
    bone.transformDirection(q[k+9]-q[k],q[k+10]-q[k+1],q[k+11]-q[k+2],u);
    bone.transformDirection(q[k+18]-q[k],q[k+19]-q[k+1],q[k+20]-q[k+2],v);
    u.cross(v,normal);
    if(normal.lengthSquared()<1e-18f)continue;
    bone.transformDirection(q[k+3],q[k+4],q[k+5],u);
    if(normal.dot(u)<0)normal.negate();
    normal.normalize();
    boolean hot=q[k+8]>.5f;
    // The thread glows. Graphite, wood and brass keep the world lighting.
    int shade=hot?255:Math.round(235+20*normal.y);
    int colour=0xff000000|shade*0x010101;
    root.transformNormal(normal,normal);
    for(int i=k;i<k+36;i+=9){
     float x=q[i],y=q[i+1],z=q[i+2];
     out.addVertex(
      model.m00()*x+model.m10()*y+model.m20()*z+model.m30(),
      model.m01()*x+model.m11()*y+model.m21()*z+model.m31(),
      model.m02()*x+model.m12()*y+model.m22()*z+model.m32(),
      colour,q[i+6],q[i+7],overlay,hot?LightTexture.FULL_BRIGHT:fill,normal.x,normal.y,normal.z);
    }
   }
  }
 }
 static void icon(PoseStack ps,MultiBufferSource buffers,int overlay){
  var pen=buffers.getBuffer(RenderType.entityCutoutNoCull(ICON));
  for(int corner=0;corner<4;corner++){
   float x=corner==1||corner==2?1:0,y=corner>=2?1:0;
   pen.addVertex(ps.last().pose(),x,y,.50f).setColor(-1).setUv(x,1-y).setOverlay(overlay)
    .setLight(LightTexture.FULL_BRIGHT).setNormal(ps.last(),0,0,1);
  }
 }
}
