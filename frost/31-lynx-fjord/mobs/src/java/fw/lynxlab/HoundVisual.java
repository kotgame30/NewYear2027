package fw.lynxlab;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;

import org.joml.Vector3f;

final class HoundVisual extends EntityRenderer<SnowHound>{
 static final ResourceLocation HOUND=tex("entity/snow_hound");
 static final String[] EFFECT={"bite_arc","bite_shard","rake_groove","rake_chips","dash_edge","skid_fan"};
 static final ResourceLocation[][] SPRITES=new ResourceLocation[6][8];
 static{for(int j=0;j<EFFECT.length;j++)for(int k=0;k<8;k++)SPRITES[j][k]=tex("fx/"+EFFECT[j]+"_0"+k);}
 private static ResourceLocation tex(String path){return ResourceLocation.fromNamespaceAndPath(LynxLab.ID,"textures/"+path+".png");}
 static void register(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(SnowHound.TYPE.get(),HoundVisual::new);}
 private Matrix4f[] bones;
 final Vector3f p=new Vector3f(),n=new Vector3f();
 HoundVisual(EntityRendererProvider.Context c){
  super(c);shadowRadius=.49f;
 }
 @Override protected boolean shouldShowName(SnowHound who){return false;}
 @Override public ResourceLocation getTextureLocation(SnowHound who){return HOUND;}

 @Override public void render(SnowHound e,float yaw,float partial,PoseStack ps,MultiBufferSource sources,int light){
  if(e.isInvisible())return;
  var clip=e.clip();
  float g=e.clipAge()+partial;
  var pose=poses.computeIfAbsent(e,k->new HoundPose());
  float frame=pose.solve(clip,g,e.phase(partial),e.tickCount+partial);
  bones=pose.bones;
  float heading=Mth.rotLerp(partial,e.yRotO,e.getYRot());
  ps.pushPose();
  try{
   ps.mulPose(Axis.YP.rotationDegrees(-heading));
   ps.scale(.81f,.78f,1f);
   var vc=sources.getBuffer(RenderType.entityCutoutNoCull(HOUND));
   var bottom=ps.last();
   int overlay=OverlayTexture.pack(0,e.hurtTime>0);
   for(int i=0;i<bones.length;i++){
    var m=bones[i];
    float[] v=HoundRig.BONES[i].quad();
    for(int j=0;j<v.length;j+=8){
     m.transformPosition(p.set(v[j],v[j+1],v[j+2]));
     m.transformDirection(n.set(v[j+5],v[j+6],v[j+7])).normalize();
     vc.addVertex(bottom.pose(),p.x,p.y,p.z).setColor(-1).setUv(v[j+3],v[j+4])
       .setOverlay(overlay).setLight(light).setNormal(bottom,n.x,n.y,n.z);
    }
   }
   if(HoundCombat.forClip(clip)!=null)effects(e,frame,partial,heading,ps,sources);
  }finally{ps.popPose();}
  super.render(e,yaw,partial,ps,sources,light);
 }
 final java.util.Map<SnowHound,HoundPose> poses=new java.util.WeakHashMap<>();
 static final int JAW=HoundRig.joint("Jaw"),LEFT=HoundRig.joint("FL_Paw"),RIGHT=HoundRig.joint("FR_Paw");
 private Vector3f local(SnowHound e,net.minecraft.world.phys.Vec3 v,float partial,float yaw){
   var d=v.subtract(e.getPosition(partial));
   return new Vector3f((float)d.x,(float)d.y,(float)d.z).rotateY(yaw*Mth.DEG_TO_RAD).mul(1f/.81f,1f/.78f,1f);
 }
 private void billboard(PoseStack ps,MultiBufferSource s,int type,float phase,Vector3f v,float w,float h,float yaw,boolean flip){
   ps.pushPose();ps.translate(v.x,v.y,v.z);
   ps.mulPose(Axis.YP.rotationDegrees(yaw));ps.mulPose(entityRenderDispatcher.cameraOrientation());
   paint(ps,s,type,phase,0,0,0,w,h,false,flip);
   ps.popPose();
 }
 private boolean supported(SnowHound e,float partial,float yaw,Vector3f toe){
   var pos=e.getPosition(partial);
   var p=new Vector3f(toe.x,0,toe.z).rotateY(-yaw*Mth.DEG_TO_RAD);
   double x=pos.x+p.x,z=pos.z+p.z;
   return !e.level().noCollision(e,new net.minecraft.world.phys.AABB(x-.06,pos.y-.075,z-.06,x+.06,pos.y+.012,z+.06));
 }
 private void effects(SnowHound e,float f,float partial,float yaw,PoseStack ps,MultiBufferSource s){
   if("bite".equals(e.clip())){
     if(f>=21&&f<33){
       var m=bones[JAW].transformPosition(new Vector3f(0,-.41f,.02f));
       billboard(ps,s,0,(f-21)/12,m,1.04f,.55f,yaw,true);
     }
   }else{
     if(f>=18&&f<32){
       var paw=bones[LEFT].transformPosition(new Vector3f());
       if(supported(e,partial,yaw,paw)){
       paint(ps,s,2,(f-18)/14,paw.x,.012f,paw.z,.38f,.46f,true,false);
       billboard(ps,s,3,(f-18)/14,paw.set(paw.x,.14f,paw.z),.43f,.31f,yaw,false);
       }
     }
     if(f>33&&f<62){
       var tail=local(e,e.past(Math.min(f-33,12),partial),partial,yaw);
       float len=tail.length();
       if(len>.075f&&len<2.1f){
         for(int side=-1;side<=1;side+=2){
           ps.pushPose();ps.translate(side*.429f+tail.x*.5f,.64f+tail.y*.5f,tail.z*.5f);
           ps.mulPose(Axis.YP.rotation((float)Math.atan2(-tail.z,tail.x)));
           ps.mulPose(Axis.ZP.rotation((float)Math.asin(Mth.clamp(tail.y/len,-1,1))));
           paint(ps,s,4,(f-33)/29,0,0,0,len+.28f,.283f,false,false);
           ps.popPose();
         }
       }
     }
     for(int i=0;i<2;i++){
       float age=f-60-i;
       if(age>=0&&age<19){
         var toe=bones[i==0?RIGHT:LEFT].transformPosition(new Vector3f());
         if(toe.y<.19f&&supported(e,partial,yaw,toe))billboard(ps,s,5,age/19,toe.set(toe.x*1.61f,.24f,toe.z-.06f),.91f,.59f,yaw,false);
       }
     }
   }
   int hit=e.hitAge();
   if(hit>=0&&hit<6)billboard(ps,s,1,(hit+partial)/6,local(e,e.impact(),partial,yaw),1.14f,1.08f,yaw,false);
 }
 private static void paint(PoseStack ps,MultiBufferSource sources,int type,float phase,float x,float y,float z,float w,float h,boolean ground,boolean flip){
  int sample=Math.min(7,Math.max(0,(int)(phase*8)));
  var v=sources.getBuffer(RenderType.entityTranslucent(SPRITES[type][sample]));
  PoseStack.Pose b=ps.last();
  float a=flip?0:1,c=1-a;
  if(ground){
   vtx(v,b,x-w/2,y,z-h/2,0,a,0,1,0);vtx(v,b,x-w/2,y,z+h/2,0,c,0,1,0);
   vtx(v,b,x+w/2,y,z+h/2,1,c,0,1,0);vtx(v,b,x+w/2,y,z-h/2,1,a,0,1,0);
  }else{
   vtx(v,b,x-w/2,y-h/2,z,0,a,0,0,1);vtx(v,b,x+w/2,y-h/2,z,1,a,0,0,1);
   vtx(v,b,x+w/2,y+h/2,z,1,c,0,0,1);vtx(v,b,x-w/2,y+h/2,z,0,c,0,0,1);
  }
 }
 private static void vtx(VertexConsumer v,PoseStack.Pose b,float x,float y,float z,float u,float w,float nx,float ny,float nz){
  v.addVertex(b.pose(),x,y,z).setColor(-1).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY)
   .setLight(LightTexture.FULL_BRIGHT).setNormal(b,nx,ny,nz);
 }
}
