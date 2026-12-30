package fw.aware;

import net.minecraft.client.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.*;
import java.util.*;
import static fw.aware.Omen.*;

/** Camera-independent replica. The server supplies decisions, removals and hit points.
 * Client events may draw and play samples only. */
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class SpellView {
 static final class Marker<T extends Entity> extends EntityRenderer<T>{
  Marker(EntityRendererProvider.Context c){super(c);}
  public ResourceLocation getTextureLocation(T e){return net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS;}
 }
 @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
  SpellMesh.load();
  e.registerEntityRenderer(Eidolon.TYPE.get(),ShadowRunner::new);
  e.registerEntityRenderer(IceSpan.TYPE.get(),Marker::new);
 }
 record Key(Omen cue,double start){}
 static final ArrayList<Key> cues=new ArrayList<>();
 static long received,drawn,triangles,arms;
 static Object world;
 private record Paw(int owner,Vec3 at,Vec3 forward,long tick){}
 private static final ArrayDeque<Paw> sparks=new ArrayDeque<>();
 private static void tread(Minecraft mc){
  long t=mc.level.getGameTime();
  while(!sparks.isEmpty()&&(t-sparks.getFirst().tick()>=13||t<sparks.getFirst().tick()))sparks.removeFirst();
  if(mc.isPaused()||mc.player==null)return;
  for(Entity x:spirits){
   if(!(x instanceof Eidolon wolf)||wolf.kind()!=56||wolf.gift()!=10||wolf.level()!=mc.level||
      !wolf.onGround()||wolf.isRemoved()||(wolf.tickCount&2)!=0||wolf.distanceToSqr(mc.getCameraEntity()==null?mc.player:mc.getCameraEntity())>20*20)continue;
   var d=wolf.position().subtract(wolf.xo,wolf.yo,wolf.zo).multiply(1,0,1);
   if(d.lengthSqr()<.0025||d.lengthSqr()>2.25)continue;
   int side=(wolf.tickCount&1)==0?1:-1;var dir=d.normalize();
   var at=wolf.position().add(dir.cross(SteelPaint.Y).scale(.139*side)).add(dir.scale(side>0?.19:-.27));
   if(!sparks.isEmpty()&&sparks.getLast().owner==x.getId()&&sparks.getLast().tick==t)continue;
   if(sparks.size()>=64)sparks.removeFirst();
   sparks.addLast(new Paw(x.getId(),at,dir,t));
  }
 }
 static final Set<Entity> spirits=Collections.newSetFromMap(new IdentityHashMap<>());
 @SubscribeEvent public static void join(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e){
  if(e.getLevel().isClientSide&&(e.getEntity() instanceof Eidolon||e.getEntity() instanceof IceSpan))spirits.add(e.getEntity());
 }
 @SubscribeEvent public static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
  if(e.getLevel().isClientSide)spirits.remove(e.getEntity());
 }
 // Minecraft's normal crosshair target ends at melee reach. Longer-range scans
 // still require a fresh, private server sample and the same aim direction.
 static boolean looking(Minecraft mc,Entity target) {
  var p=mc.player;
  if(p==null||target==null||target.isRemoved()||target.isSpectator()||mc.getCameraEntity()!=p)return false;
  Vec3 eye=p.getEyePosition();
  var hit=target.getBoundingBox().inflate(.28);
  return hit.contains(eye)||hit.clip(eye,eye.add(p.getLookAngle().scale(14))).isPresent();
 }
 static void receive(Omen m){
  var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
  received++;
  double t=SteelHud.clock();
  int phase=m.phase(),s=m.spell();
  if(mc.level!=world)clear(mc);
  SpellAudio.cue(m,t);
  if(phase==FADE){cues.removeIf(k->k.cue.actor()==m.actor());return;}
  if(phase==MARK){
   cues.removeIf(k->k.cue.actor()==m.actor()&&k.cue.spell()==s&&k.cue.phase()==MARK);
   if(m.variant()==0)return;
  }
  if(phase==STOP||phase==LAND||phase==DISSOLVE||phase==RELEASE||phase==INFO||phase==AURA&&s!=62){
   cues.removeIf(k->{
    var x=k.cue;
    if(x.actor()!=m.actor()||x.spell()!=s)return false;
    return switch(phase){
     case STOP,RELEASE->x.phase()==WIND;
     case LAND->x.phase()==FLY&&m.variant()==x.variant();
     case INFO->x.phase()==INFO&&m.target()==x.target();
     default->(x.phase()==AURA||x.phase()==IMPRINT||x.phase()==MARK)&&(m.target()<0||x.target()==m.target());
    };
   });
  }
  if(phase==DISSOLVE)return;
  if(cues.size()>=256)cues.removeFirst();
  cues.add(new Key(m,t));
 }
 static void clear(Minecraft mc){
  cues.clear();sparks.clear();spirits.removeIf(x->x.level()!=mc.level);SpellAudio.reset();world=mc.level;
 }
 @SubscribeEvent public static void cleanup(ClientTickEvent.Post e){
  var mc=Minecraft.getInstance();
  if(world!=mc.level)clear(mc);
  if(mc.level==null)return;double t=SteelHud.clock();
  SpellAudio.sweep(t);tread(mc);
  cues.removeIf(k->t<k.start-2||t>=k.start+(k.cue.phase()==INFO?7:k.cue.ticks()+(k.cue.phase()==RELEASE?8:4)));
 }
 @SubscribeEvent public static void draw(RenderLevelStageEvent e){
  if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||cues.isEmpty()&&spirits.isEmpty()&&sparks.isEmpty())return;
  var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||mc.level!=world)return;
  var scene=new SpellScene(mc,e);
  for(Entity x:spirits)if(!x.isRemoved()&&x.level()==mc.level&&x.position().distanceToSqr(scene.b.eye)<64*64)scene.spirit(x);
  for(var paw:sparks)scene.resonance.ember(paw.at,paw.forward,Math.max(0,scene.now-paw.tick),1.);
  for(var k:cues)scene.draw(k);
  scene.mesh.finish(e.getModelViewMatrix(),true);
  scene.b.finish(e);triangles+=scene.mesh.vertices/3;drawn++;
 }
 @SubscribeEvent public static void hand(RenderHandEvent e){if(!cues.isEmpty())SpellPose.hand(e);}
 public static void pose(PlayerModel<?> model,LivingEntity entity){if(!cues.isEmpty())SpellPose.pose(model,entity);}
 @SubscribeEvent public static void overlay(RenderGuiEvent.Post e){if(!cues.isEmpty())SpellPose.hud(e);}
}
