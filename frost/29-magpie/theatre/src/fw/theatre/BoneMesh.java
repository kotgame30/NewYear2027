package fw.theatre;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import net.minecraft.client.renderer.LightTexture;

/** Main render thread. Write the 4 corners together, transforming their
 * common face normal once. BufferBuilder has a fast full-vertex entry point.
 * No baked coordinates, winding order, UVs or light bits are changed. */
final class BoneMesh {
 // Immutable local AABBs of each textured bone. There are no sockets,
 // strings, warnings or other gameplay cues in this mesh pass.
 private static final double MARGIN=0.125;
 private static final java.util.IdentityHashMap<Rig,Box[]> BOUNDS=new java.util.IdentityHashMap<>();
 private record Box(double x,double y,double z,double rx,double ry,double rz){
  static Box[] bake(Rig rig){
   Box[] result=new Box[rig.quads.length];
   for(int j=0;j<result.length;j++){
    float[] q=rig.quads[j];
    if(q.length==0)continue;
    double x0=q[0],x1=x0,y0=q[1],y1=y0,z0=q[2],z1=z0;
    for(int k=9;k<q.length;k+=9){
     x0=Math.min(x0,q[k]);x1=Math.max(x1,q[k]);
     y0=Math.min(y0,q[k+1]);y1=Math.max(y1,q[k+1]);
     z0=Math.min(z0,q[k+2]);z1=Math.max(z1,q[k+2]);
    }
    result[j]=new Box((x0+x1)*.5,(y0+y1)*.5,(z0+z1)*.5,(x1-x0)*.5,(y1-y0)*.5,(z1-z0)*.5);
   }
   return result;
  }

  // Transform the centre by the full posed affine matrix, and the half
  // extents by |linear part|. This conservatively encloses all eight corners
  // even when a blade, forearm or tail turns past the entity's hitbox.
  boolean visible(Frustum frustum,Vec3 anchor,Matrix4f w){
   double cx=anchor.x+w.m00()*x+w.m10()*y+w.m20()*z+w.m30();
   double cy=anchor.y+w.m01()*x+w.m11()*y+w.m21()*z+w.m31();
   double cz=anchor.z+w.m02()*x+w.m12()*y+w.m22()*z+w.m32();
   double dx=Math.abs(w.m00())*rx+Math.abs(w.m10())*ry+Math.abs(w.m20())*rz+MARGIN;
   double dy=Math.abs(w.m01())*rx+Math.abs(w.m11())*ry+Math.abs(w.m21())*rz+MARGIN;
   double dz=Math.abs(w.m02())*rx+Math.abs(w.m12())*ry+Math.abs(w.m22())*rz+MARGIN;
   // AABB is immutable and is the public input to Frustum.isVisible.
   return frustum.isVisible(new AABB(cx-dx,cy-dy,cz-dz,cx+dx,cy+dy,cz+dz));
  }
 }
 private int culled;
 int culledVertices(){return culled;}
 private final Matrix4f actor=new Matrix4f(),world=new Matrix4f();
 private final Matrix4f bone=new Matrix4f(),model=new Matrix4f();
 private final Vector3f normal=new Vector3f();
 void draw(PoseStack.Pose root,VertexConsumer out,Rig rig,float[] pose,int shade,int overlay,int fill){
  draw(root,out,rig,pose,shade,overlay,fill,null,null,null);
 }
 void draw(PoseStack.Pose root,VertexConsumer out,Rig rig,float[] pose,int shade,int overlay,int fill,
           Frustum frustum,Vec3 anchor,Quaternionf rotation){
  culled=0;
  Box[] boxes=null;
  if(frustum!=null&&anchor!=null&&rotation!=null){
   boxes=BOUNDS.computeIfAbsent(rig,Box::bake);
   actor.rotation(rotation);
  }
  for(int j=0;j<rig.quads.length;j++){
   float[] q=rig.quads[j];
   if(q.length==0)continue;
   int t=j*12;
   bone.set(pose[t],pose[t+4],pose[t+8],0,
            pose[t+1],pose[t+5],pose[t+9],0,
            pose[t+2],pose[t+6],pose[t+10],0,
            pose[t+3],pose[t+7],pose[t+11],1);
   if(boxes!=null&&!boxes[j].visible(frustum,anchor,actor.mul(bone,world))){
    culled+=q.length/9;
    continue;
   }
   root.pose().mul(bone,model);
   for(int k=0;k<q.length;k+=36){
    bone.transformDirection(q[k+3],q[k+4],q[k+5],normal);
    root.transformNormal(normal,normal);
    int light=q[k+8]>.5f?LightTexture.FULL_BRIGHT:fill;
    for(int u=k;u<k+36;u+=9){
     float x=q[u],y=q[u+1],z=q[u+2];
     out.addVertex(
       model.m00()*x+model.m10()*y+model.m20()*z+model.m30(),
       model.m01()*x+model.m11()*y+model.m21()*z+model.m31(),
       model.m02()*x+model.m12()*y+model.m22()*z+model.m32(),
       shade,q[u+6],q[u+7],overlay,light,normal.x,normal.y,normal.z);
    }
   }
  }
 }
}
