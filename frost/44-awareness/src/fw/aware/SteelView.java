package fw.aware;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.level.LevelEvent;
import static fw.aware.SteelPaint.*;

@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class SteelView {
 record Echo(Steel hit,long start,int seed){}
 record Ward(long start,int max,int remaining){}
 record Crack(Vec3 start,Vec3 end,double when,double weight){}
 record Landing(long start,Vec3 at,Vec3 dir,List<Crack> lines){}
 static final ArrayDeque<Echo> hits=new ArrayDeque<>();
 static final Map<Integer,Ward> wards=new HashMap<>();
 static final List<Landing> ground=new ArrayList<>();
 static long tempoEnd=-1,restored=-1,shiftEnd=-1,breath=-1,planted=-1;
 static int shift;
 static void receive(Steel f){
  Minecraft mc=Minecraft.getInstance();var l=mc.level;var p=mc.player;
  if(l==null||p==null)return;
  long now=l.getGameTime();
  if(northatlas.DefenseSkills.managed(f.skill())){DefenseView.receive(f);return;}
  if(f.skill()==9&&f.variant()>10){breath=now;return;}
  if(f.skill()==29){if(f.owner()!=p.getId())SteelPose.remote(f,now);return;}
  if(f.skill()==10)SteelPose.brace.put(f.owner(),now);
  if(f.skill()==28){p.getPersistentData().putInt("fwForge",f.variant());return;}
  if(f.skill()==18&&f.variant()==0){planted=now;return;}
  if(f.skill()==26){
   if(f.variant()==0){tempoEnd=now+60;return;}
   restored=now;tempoEnd=-1;
  }
  if((f.skill()==19||f.skill()==25)&&f.variant()<=1){shiftEnd=f.variant()==0?-1:now+20;shift=f.skill();return;}
  if(f.skill()==24){
   if(f.variant()==0){wards.remove(f.owner());return;}
   if(f.variant()>0){wards.put(f.owner(),new Ward(now,f.variant(),f.variant()));return;}
   int left=-1-f.variant();
   if(left==0)wards.remove(f.owner());
   else wards.computeIfPresent(f.owner(),(k,v)->new Ward(v.start,v.max,left));
  }
  if(f.at().distanceToSqr(p.position())>48*48)return;
  if(hits.size()>=64)hits.removeFirst();
  hits.addLast(new Echo(f,now,((int)now*31+f.owner()*17+f.skill())^(int)(f.at().z*53)));
 }
 // Sample once when the boots make contact. Each fissure terminates at the
 // first ledge, wall or drop. Never perform terrain traces every render frame.
 static void land(LivingEntity x,Vec3 at,boolean charged){
  var l=x.level();long now=l.getGameTime();
  SteelPose.landing.put(x.getId(),now);
  Vec3 front=Vec3.directionFromRotation(0,x.getYRot());
  var lines=new ArrayList<Crack>();
  int arms=charged?15:9;
  for(int j=0;j<arms;j++){
   int seed=(int)now+j*17;
   double a=(j+.37*noise(seed))*2*Math.PI/arms;
   var d=front.yRot((float)a);
   double max=(charged?1:.70)*(1.36+1.03*noise(seed+1));
   Vec3 last=at.add(0,.026,0).add(d.scale(.24));
   for(int i=1;i<=5;i++){
    Vec3 point=at.add(d.scale(.24+(max-.24)*i/5)).add(side(d).scale((noise(seed+i+1)-.5)*.24));
    var trace=l.clip(new ClipContext(point.add(0,.49,0),point.add(0,-.55,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,x));
    if(trace.getType()!=HitResult.Type.BLOCK)break;
    var q=trace.getLocation().add(0,.026,0);
    if(Math.abs(q.y-last.y)>.15)break;
    lines.add(new Crack(last,q,i*.57+noise(seed+9)*.69,(1-i*.125)*(.7+.5*noise(seed))));
    last=q;
   }
  }
  if(ground.size()>=8)ground.removeFirst();
  ground.add(new Landing(now,at,front,lines));
 }
 @SubscribeEvent public static void clear(LevelEvent.Unload e){
  if(e.getLevel().isClientSide()){hits.clear();wards.clear();ground.clear();SteelPose.clear();SteelHud.reset();tempoEnd=restored=shiftEnd=breath=planted=-1;}
 }
 @SubscribeEvent public static void tick(ClientTickEvent.Post e){
  var mc=Minecraft.getInstance();var l=mc.level;
  if(l==null||mc.isPaused())return;
  long t=l.getGameTime();
  while(!hits.isEmpty()&&t-hits.getFirst().start>16)hits.removeFirst();
  wards.entrySet().removeIf(x->t-x.getValue().start>=8+4*x.getValue().max||l.getEntity(x.getKey())==null);
  ground.removeIf(x->t-x.start>14);
  SteelPose.trim(t);
  if(CounterView.id>=0&&t>=CounterView.end)CounterView.id=-1;
  if(LungeView.delay>0&&t-LungeView.start>LungeView.delay+7)LungeView.delay=0;
  DuetView.arcs.removeIf(x->t-x.tick()>6);
  FrostArcView.flying.values().removeIf(x->t-x.tick()>12);
  FrostArcView.swing.values().removeIf(x->t-x>18);
  CrossView.cuts.values().removeIf(x->t-x.start()>18);
  WhirlView.spins.values().removeIf(x->t-x.start()>20);
  CrushView.motions.values().removeIf(x->t-x.tick()>27);
  if(mc.player==null||!mc.player.isAlive()){tempoEnd=restored=shiftEnd=breath=planted=-1;CounterView.id=-1;}
 }
 @SubscribeEvent public static void render(RenderLevelStageEvent e){
  if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
  var mc=Minecraft.getInstance();var l=mc.level;var p=mc.player;
  if(p==null||l==null)return;
  float dt=e.getPartialTick().getGameTimeDeltaPartialTick(false);
  long now=l.getGameTime();
  if(hits.isEmpty()&&wards.isEmpty()&&ground.isEmpty()&&CounterView.id<0&&SteelPose.beats.isEmpty()&&DuetView.arcs.isEmpty()&&WhirlView.spins.isEmpty()&&CrossView.cuts.isEmpty()&&
     FrostArcView.flying.isEmpty()&&FrostArcView.swing.isEmpty()&&StepView.steps.isEmpty()&&CrushView.motions.isEmpty())return;
  var brush=new SteelPaint(e);
  double time=now+(double)dt;
  var scene=new SteelScenes(brush,l,dt,time);
  scene.swings(p);
  for(var entry:StepView.steps.entrySet()){
   var actor=l.getEntity(entry.getKey());var s=entry.getValue();
   if(actor!=null&&s.style!=0)scene.travel(actor,s);
  }
  for(var w:ground)scene.impact(w);
  for(var entry:wards.entrySet())if(l.getEntity(entry.getKey()) instanceof LivingEntity entity)
   scene.shield(entity,entry.getValue());
  for(var echo:hits)scene.contact(echo);
  scene.mark(p);
  brush.finish(e);
 }
}
