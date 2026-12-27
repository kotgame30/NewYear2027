package fw.lynxlab;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import java.util.*;

final class PatrolVisual extends EntityRenderer<Patrol>{
 final Map<String,ResourceLocation> sprites=new HashMap<>();
 final ResourceLocation texture;
 final String kind;
 final PackedRig regular,officer;
 PackedRig rig;
 final float sx,sy,sz;
 float lift;
 static void register(EntityRenderersEvent.RegisterRenderers e){
  Patrol.types.forEach((name,type)->e.registerEntityRenderer(type.get(),c->new PatrolVisual(c,name)));
 }
 static ResourceLocation tex(String path){return ResourceLocation.fromNamespaceAndPath(LynxLab.ID,"textures/"+path+".png");}
 PatrolVisual(EntityRendererProvider.Context c,String name){
  super(c);kind=name;
  // Scale from the soles. Both the skinned mesh and lantern tracks use this transform.
  float stature=name.equals("watchman") ? .97f : name.equals("ice") ? .79f : 1f;
  sx=stature*switch(name){case "ice"->.90f;case "toad"->.83f;case "moth"->.68f;default->1.19f;};
  sy=stature*switch(name){case "toad"->SluiceCombat.HEIGHT_SCALE;case "moth"->.73f;default->1f;};
  sz=stature*switch(name){case "moth"->.75f;default->1f;};
  texture=tex("entity/"+name);regular=rig=new PackedRig(name);
  officer=name.equals("watchman")||name.equals("toad")?new PackedRig(name+"_chief"):null;shadowRadius=name.equals("moth")?.34f:.57f*stature;
 }
 @Override public boolean shouldRender(Patrol e,net.minecraft.client.renderer.culling.Frustum f,double x,double y,double z){
  if(super.shouldRender(e,f,x,y,z))return true;
  if(e.moth==null||e.clock()-e.getEntityData().get(Patrol.ZONE)>=MothCombat.VEIL_LIFE)return false;
  return f.isVisible(net.minecraft.world.phys.AABB.ofSize(e.vec(Patrol.AREA),6,2.6,6));
 }
 @Override public ResourceLocation getTextureLocation(Patrol e){return texture;}
 @Override protected boolean shouldShowName(Patrol e){
  var client=net.minecraft.client.Minecraft.getInstance();
  return e.getEntityData().get(Patrol.LEAD)&&e.hasCustomName()&&client.crosshairPickEntity==e&&client.player!=null&&client.player.distanceToSqr(e)<49;
 }
 static class Previous{String name,from;float at,f,previous;}
 final Map<Patrol,Previous> states=new WeakHashMap<>();
 @Override public void render(Patrol e,float yaw,float part,PoseStack ps,MultiBufferSource s,int light){
  if(e.isInvisible())return;
  var data=e.getEntityData();
  rig=officer!=null&&data.get(Patrol.LEAD)?officer:regular;
  String name=e.clip();
  if(!rig.clips.containsKey(name))name="hover";
  float t=e.tickCount+part;
  float frame=data.get(Patrol.FRAME);
  int last=rig.last(name);
  if(name.equals("death"))frame=(e.deathTime+part)*3;
  else if(frame<0){
   if(name.equals("walk")||name.equals("run")){
    double g=e.prevGait+(e.gait-e.prevGait)*part;
    frame=(float)((g-Math.floor(g))*last);
   }else frame=((t+e.getId()*7)*3)%last;
  }else if(name.equals(e.syncedClip))frame=Mth.lerp(part,e.priorFrame,frame);
  Previous state=states.computeIfAbsent(e,k->new Previous());
  if(!name.equals(state.name)){state.from=state.name;state.previous=state.f;state.at=t;state.name=name;}
  state.f=frame;
  float dt=t-state.at;
  if(state.from!=null&&dt>=0&&dt<2&&!name.equals("death")){
   rig.pose(state.from,state.previous,1);rig.pose(name,frame,dt*.5f);
  }else rig.pose(name,frame,1);
  rig.solve();
  float angle=Mth.rotLerp(part,e.yRotO,e.getYRot());
  ps.pushPose();
  ps.mulPose(Axis.YP.rotationDegrees(-angle));
  lift=kind.equals("moth") ? .27f*(name.equals("death") ? Mth.clamp(1-frame/28f,0f,1f) : 1f) : 0f;
  ps.translate(0,lift,0);
  ps.scale(sx,sy,sz);
  var out=s.getBuffer(RenderType.entityCutoutNoCull(texture));
  var mat=ps.last();
  float[] v=rig.mesh,p=rig.positions;
  int overlay=OverlayTexture.pack(0,e.hurtTime>0);
  // Matte, cold shale under the beam. Its bright ice veins return during
  // the warning, before the hooks release. Never make the model invisible.
  float shade=kind.equals("ice")?(name.equals("hang_idle")?1:name.equals("ambush")?Mth.clamp(1-frame/21f,0f,1f):0):0;
  int color=0xff000000|((255-Math.round(93*shade))<<16)|((255-Math.round(97*shade))<<8)|(255-Math.round(92*shade));
  for(int i:rig.quads){
   int k=i*6,u=i*11+6;
   out.addVertex(mat.pose(),p[k],p[k+1],p[k+2]).setColor(color).setUv(v[u],v[u+1])
     .setOverlay(overlay).setLight(i>=rig.lit&&shade<.5f?LightTexture.FULL_BRIGHT:light).setNormal(mat,p[k+3],p[k+4],p[k+5]);
  }
  if(kind.equals("watchman")&&net.neoforged.fml.ModList.get().isLoaded("fwnorth")){
   // Lens midpoint in the W11 bind pose, transformed by the actual animated wrist.
   int j=rig.sockets.get("Lantern")-12;float[] p0=rig.skin;
   var glass=new org.joml.Vector3f(
     -.382f*p0[j]+.458f*p0[j+1]+p0[j+3],
     -.382f*p0[j+4]+.458f*p0[j+5]+p0[j+7],
     -.382f*p0[j+8]+.458f*p0[j+9]+p0[j+11]);
   fw.north.FrostGlass.carried(mat.pose().transformPosition(glass),false);
  }
  ps.popPose();
  fx(e,ps,s,part,angle,name.equals("ward")?"sweep":name,frame);
  if(e.getEntityData().get(Patrol.LEAD))super.render(e,yaw,part,ps,s,light);
 }
 private Vec3 follow(String key,float f,float yaw){
  var track=rig.tracks.get(key);
  return new Vec3(track.sample(f,0),track.sample(f,1),track.sample(f,2)).multiply(sx,sy,sz).add(0,lift,0).yRot((float)Math.toRadians(-yaw));
 }
 private Vec3 anchor(String name,float yaw){
  int i=rig.sockets.get(name);
  return new Vec3(rig.skin[i],rig.skin[i+1],rig.skin[i+2]).multiply(sx,sy,sz).add(0,lift,0).yRot((float)Math.toRadians(-yaw));
 }
 private static void vtx(VertexConsumer v,PoseStack.Pose b,float x,float y,float u,float w,int color){
  v.addVertex(b.pose(),x,y,0).setColor(color).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY)
   .setLight(LightTexture.FULL_BRIGHT).setNormal(b,0,0,1);
 }
 private void draw(PoseStack ps,MultiBufferSource s,String sprite,Vec3 at,float width,float height,float alpha,float yaw,boolean floor){
  if(alpha<=0)return;
  var v=s.getBuffer(RenderType.entityTranslucent(sprites.computeIfAbsent(sprite,k->tex("fx/"+kind+"_"+k))));
  ps.pushPose();
  ps.translate(at.x,at.y,at.z);
  if(Float.isNaN(yaw))ps.mulPose(entityRenderDispatcher.cameraOrientation());
  else ps.mulPose(Axis.YP.rotationDegrees(-yaw));
  if(floor)ps.mulPose(Axis.XP.rotationDegrees(-90));
  int color=0xffffff|((int)(Mth.clamp(alpha,0,1)*255)<<24);
  float w=width/2,h=height/2;
  var b=ps.last();
  vtx(v,b,-w,-h,0,1,color);vtx(v,b,w,-h,1,1,color);vtx(v,b,w,h,1,0,color);vtx(v,b,-w,h,0,0,color);
  ps.popPose();
 }
 // Continuous UVs across narrow strips. The crest ripples and the ends
 // fray without widening the server's slowdown volume or covering the HUD.
 private void curtain(PoseStack ps,MultiBufferSource s,Vec3 at,float yaw,float width,float height,float age,int layer,float alpha){
  String key=layer==0?"veil":"roll";
  var v=s.getBuffer(RenderType.entityTranslucent(sprites.computeIfAbsent(key,k->tex("fx/moth_"+k))));
  ps.pushPose();
  ps.translate(at.x,at.y,at.z);
  ps.mulPose(Axis.YP.rotationDegrees(-yaw));
  var b=ps.last();
  float lastX=0,lastTop=0,lastBottom=0,lastU=0;
  int lastColor=0;
  for(int j=0;j<=32;j++){
   float u=j/32f,x=width*(u-.5f);
   float phase=age*.14f-layer*1.76f-u*8f;
   float edge=Math.min(1,Math.min(u,1-u)*7);
   float lo=-height*.48f+.055f*Mth.sin(phase*1.6f);
   float hi=height*(.45f+.068f*Mth.sin(phase)+.046f*Mth.cos(phase*2.47f+layer))-.17f*(1-edge);
   float a=alpha*edge*(.92f+.08f*Mth.sin(phase*2));
   int col=0xffffff|(Math.round(255*a)<<24);
   if(j>0){
    vtx(v,b,lastX,lastBottom,lastU,1,lastColor);vtx(v,b,x,lo,u,1,col);
    vtx(v,b,x,hi,u,0,col);vtx(v,b,lastX,lastTop,lastU,0,lastColor);
   }
   lastX=x;lastBottom=lo;lastTop=hi;lastColor=col;lastU=u;
  }
  ps.popPose();
 }
 private void dot(PoseStack ps,MultiBufferSource s,String sprite,Vec3 at,float size,float alpha){
  draw(ps,s,sprite,at,size,size,alpha,Float.NaN,false);
 }
 private void fx(Patrol e,PoseStack ps,MultiBufferSource s,float part,float yaw,String c,float f){
  var data=e.getEntityData();
  Vec3 here=e.getPosition(part);
  float hit=e.clock()-data.get(Patrol.HIT)+part;
  if(hit>=0&&hit<6){
   Vec3 impact=e.vec(Patrol.IMPACT).subtract(here);
   dot(ps,s,switch(kind){case "watchman"->"strike";case "toad"->"flash";case "moth"->"star";default->"gleam";},impact,.6f,1-hit/6);
   for(int j=0;j<6;j++){
    double r=hit*.103;
    dot(ps,s,switch(kind){case "watchman"->"coal";case "toad"->"shard";case "moth"->"shard";default->"sliver";},
     impact.add(Math.sin(j*2.7)*r,r*(.5+Math.cos(j*2))-.013*hit*hit,Math.cos(j*2.7)*r),.15f,1-hit/6);
   }
  }
  if(kind.equals("watchman")){
   if(!c.equals("bash")&&!c.equals("sweep"))return;
   var a=c.equals("bash")?WatchmanCombat.Attack.BASH:WatchmanCombat.Attack.SWEEP;
   if(f>=a.igniteFrame&&f<a.trailEnd){
    Vec3 glass=follow(c,f,yaw);
    dot(ps,s,"coal",glass,.51f,.69f);
    if(f>=a.trailStart){
     for(int j=0;j<6&&f-j>=a.trailStart;j++){

      dot(ps,s,c.equals("sweep")?"arc":"streak",follow(c,f-j,yaw),.35f,.86f-j*.12f);
     }
    }
   }
  }else if(kind.equals("ice")){
   if(c.equals("claw")&&f>=36&&f<60){
    for(int j=0;j<6;j++){dot(ps,s,"wake",follow("claw",f-j,yaw),.32f,.92f-j*.14f);}
   }else if(c.equals("ambush")){
    if(f<38){
     for(int j=0;j<CRUMBS.length;j++){
      float t=(f-CRUMBS[j])/18f;
      if(t<0||t>=1)continue;
      Vec3 v=follow(GRIP[j/3],0,yaw);
      dot(ps,s,"chip",v.add(0,-.07-t*t*1.6,0),.17f,1-t);
     }
    }else if(f>=52&&f<108)dot(ps,s,"rime",anchor("Chest",yaw),1.1f,.68f);
    else if(f>=111&&f<138){
     float t=(f-111)/27f;
     for(int j=0;j<12;j++)dot(ps,s,"powder",new Vec3(Math.sin(j*.524)*(t+.48),.12+.25*Math.sin(t*3),Math.cos(j*.524)*(t+.48)),.73f,1-t);
    }
   }
  }else{
   if(c.equals("swipe")&&f>=28&&f<48)dot(ps,s,"curve",follow("swipe",f,yaw),.76f,.9f);
   if(c.equals("spit")&&f>=20&&f<55){
    dot(ps,s,"steam",follow("spit",f,yaw).add(0,.15,0),.69f,.68f);
    dot(ps,s,"pearl",follow("spit",f,yaw),.34f,.78f);
   }
   if(c.equals("veil")&&f>=26&&f<67){
    for(String k:WING)for(int j=0;j<4;j++)if(f>=26+j*4)
      dot(ps,s,"rime",follow(k+j,f,yaw),.31f,.8f);
    if(f>54)draw(ps,s,"shear",new Vec3(0,1.52,0),3.7f,1.3f,.62f,yaw,false);
   }
   if(c.equals("pollen")&&f>=12&&f<48){
    float t=Math.min(1,(f-12)/18f);
    for(int i=-2;i<=2;i++){
     Vec3 a=follow("fan"+(i+2),f,yaw);
     dot(ps,s,"tip",a,.24f*t,t);
    }
   }
   float t=e.clock()-data.get(Patrol.FIRE)+part;
   int live=data.get(Patrol.MASK);
   for(int i=0;i<5;i++)if((live&(1<<i))!=0&&t>=0&&t<14){
    boolean moth=kind.equals("moth");
    Vec3 point=e.projectile(i,t).subtract(here);
    dot(ps,s,moth?"tip":"slush",point,moth?.36f:.48f,1);
    for(int j=1;j<=4&&t>=.21*j;j++)
     dot(ps,s,moth?"tail":"pearl",e.projectile(i,t-.21*j).subtract(here),.26f-j*.03f,.87f-.14f*j);
   }
   float zone=e.clock()-data.get(Patrol.ZONE)+part;
   if(zone>=0){
    Vec3 pos=e.vec(Patrol.AREA).subtract(here);
    float a=data.get(Patrol.ZONEAZ);
    if(kind.equals("moth")&&zone<MothCombat.VEIL_LIFE){
     float fade=Math.min(1,Math.min((zone+1)/4,(MothCombat.VEIL_LIFE-zone)/8));
     Vec3 forward=Patrol.dir(a),side=new Vec3(forward.z,0,-forward.x);
     float width=data.get(Patrol.LENGTH),height=(float)MothCombat.VEIL_HEIGHT;
     for(int layer=-1;layer<=1;layer++){
      double wave=zone*.16+layer*2.35;
      Vec3 center=pos.add(forward.scale(.22*layer)).add(0,.10*Math.sin(wave),0);
      curtain(ps,s,center,a,width,height,zone,layer,fade*(layer==0?1:.9f));
     }
     for(int j=0;j<22;j++){
      double x=((j*.618033+zone*.016)%1-.5)*width;
      double y=1.04-2.08*((zone*.022+j*.117)%1);
      Vec3 flake=pos.add(side.scale(x)).add(forward.scale(.31*Math.sin(j+zone*.14))).add(0,y,0);
      dot(ps,s,j%4==0?"flake":"dust",flake,.13f+.05f*(j%3),fade*.93f);
     }
    }else if(kind.equals("toad")&&zone<42){
     draw(ps,s,"ice",pos,.96f,data.get(Patrol.LENGTH),Math.min(1,(42-zone)/8),a,true);
    }
   }
  }
 }
 static final String[] WING={"ForeR","HindR","ForeL","HindL"};
 static final String[] GRIP={"L Rear","L Front","R Rear","R Front"};
 static final int[] CRUMBS={0,2,4,1,5,13,2,24,999,0,4,34};
}
