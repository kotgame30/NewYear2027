package fw.theatre;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import static fw.theatre.TheatreClient.*;

/** Three temporary render palettes. No game entities, hit targets or secondary cameras. */
@EventBusSubscriber(modid="frosttheatre",value=Dist.CLIENT)
public final class FrontRow {
 private static final ActorMotion[] preview={new ActorMotion(0),new ActorMotion(1),new ActorMotion(2)};
 private static final BoneMesh mesh=new BoneMesh();
 private static final Plumage plumage=new Plumage();
 private static boolean waiting,painted;
 private static long exitAt=-1000;
 private static Level level;
 static void seat(boolean open){
  var l=Minecraft.getInstance().level;
  if(l==null)return;
  if(open){painted=false;level=l;waiting=true;exitAt=-1000;}
  else if(waiting){waiting=false;exitAt=l.getGameTime();}
 }
 static ActorMotion last(Performer p){
  if(waiting)seat(false);
  return level==p.level()&&painted&&level.getGameTime()-exitAt<18?preview[p.part()]:null;
 }
 @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e){
  level=null;painted=waiting=false;exitAt=-1000;
 }
 @SubscribeEvent public static void draw(RenderLevelStageEvent e){
  if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||!waiting)return;
  Minecraft mc=Minecraft.getInstance();
  if(mc.level!=level||mc.player==null||!mc.player.isAlive())return;
  Vec3 o=Theatre.ORIGIN,eye=e.getCamera().getPosition(),p=mc.player.position();
  if(!Amphitheatre.preview(p.x-o.x,p.y-o.y,p.z-o.z))return;
  float partial=e.getPartialTick().getGameTimeDeltaPartialTick(false);
  double ticks=(level.getGameTime()%Prelude.LOOP)+partial;
  PoseStack ps=e.getPoseStack();
  var buffers=mc.renderBuffers().bufferSource();
  for(ActorMotion m:preview){
   Prelude.prepare(m,ticks);
   m.position=o.add(m.position);
   Vec3 shift=m.position.subtract(eye);
   ps.pushPose();
   try{
    ps.translate(shift.x,shift.y,shift.z);
    ps.mulPose(m.facingRotation);
    var type=RenderType.entityCutoutNoCull(PuppetRenderer.texture[m.part]);
    mesh.draw(ps.last(),buffers.getBuffer(type),m.rig,m.pose,-1,OverlayTexture.NO_OVERLAY,
       LightTexture.pack(13,11),e.getFrustum(),m.position,m.facingRotation);
    buffers.endBatch(type);
    if(m.part==2){
     m.wings.prepare("idle",0,-1,0,0);
     m.wings.pose(m.pose,m.rig.chest);
     plumage.draw(ps.last(),buffers.getBuffer(Plumage.TYPE),m.wings,LightTexture.pack(13,11),OverlayTexture.NO_OVERLAY);
     buffers.endBatch(Plumage.TYPE);
    }
   }finally{ps.popPose();}
  }
  var ink=RenderType.debugQuads();
  ps.pushPose();
  try{
   ps.translate(o.x-eye.x,o.y-eye.y,o.z-eye.z);
   var pen=new Ink(ps,buffers.getBuffer(ink));
   for(int i=0;i<2;i++){
    Vec3[] wire=Rig.cord(preview[2].socket(i),preview[2].position.z,preview[i].socket(i),null,o.y+4,o.z-4);
    strand(pen,wire,o,false,i==1?.017:.012,i==1?0xffffce72:0xffe6bc89);
   }
   buffers.endBatch(ink);
  }finally{ps.popPose();}
  if(!painted&&PROFILE)Theatre.LOG.info("STRINGS VIS rehearsal at={} actors=0 meshes=3",level.getGameTime());
  painted=true;
 }
}
