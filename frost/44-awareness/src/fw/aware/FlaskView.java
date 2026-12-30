package fw.aware;

import java.util.*;
import net.minecraft.client.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.projectile.Snowball;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import static fw.aware.SteelPaint.*;

/** Reaction packets are authoritative. Puddles cache the actual support
 * underneath each droplet once, never ray-march the scene every frame. */
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class FlaskView {
 record Zone(Reactions.Burst event,long time,Spill.Pool pool){}
 static final List<Zone> zones=new ArrayList<>();
 static final class Flight {
  final Snowball ball;
  final int kind;
  final ArrayDeque<Vec3> path=new ArrayDeque<>();
  long last;
  Flight(Snowball b,int k){ball=b;kind=k;}
 }
 static final Map<Integer,Flight> flying=new LinkedHashMap<>();
 @SubscribeEvent public static void clear(LevelEvent.Unload e){
  if(e.getLevel().isClientSide()){zones.clear();flying.clear();Gestures.clear();EdgeTrace.paths.clear();}
 }
 static void receive(Reactions.Burst m){
  var mc=Minecraft.getInstance();var l=mc.level;
  if(l==null||m.kind()<0||m.kind()>15||m.duration()<1)return;
  if(m.kind()>=12&&m.target()>=0){Gestures.release(m,l.getGameTime());return;}
  if(zones.size()>=24)zones.remove(0);
  var pool=m.kind()<12?null:Spill.sample(m.center(),Math.clamp(m.radius()*.5,2.5,3.5),mc.player,m.kind());
  zones.add(new Zone(m,l.getGameTime(),pool));
 }
 @SubscribeEvent public static void trail(EntityTickEvent.Post e){
  if(!(e.getEntity() instanceof Snowball b)||!b.level().isClientSide)return;
  int i=Alchemy.id(b.getItem());if(i<12||i>15)return;
  var f=flying.computeIfAbsent(b.getId(),key->new Flight(b,i));f.last=b.level().getGameTime();
  f.path.addFirst(new Vec3(b.xo,b.yo+.086,b.zo).add(Phial.offset(b,b.tickCount-1)));if(f.path.size()>6)f.path.removeLast();
  if(flying.size()>24)flying.remove(flying.keySet().iterator().next());
 }
 static void flight(SteelPaint b,Flight f,double now,float partial){
  double fade=1-ease((now-f.last-1)*.25);
  if(f.ball.isRemoved())partial=1;
  Vec3 head=f.ball.getPosition(partial).add(0,.086,0).add(Phial.offset(f.ball,f.ball.tickCount-1+partial));int i=0;
  if(head.distanceToSqr(b.eye)>1800)return;
  int c=ReagentPaint.TONE[f.kind],light=ReagentPaint.LIT[f.kind];
  Vec3 old=head;
  for(var v:f.path){
   double q=(6-i)/6.,r=.026*q*fade;
   b.line(old,v,r*2,r*1.6,c,q*fade*.19,q*fade*.08);
   b.line(old,v,r,r*.44,i==0?light:c,q*fade*.8,q*q*fade*.51);
   b.star(v.add(.096*Math.sin(v.x*6),-.015*i*i,.064*Math.cos(v.z*7)),.036*q,light,q*fade*.91,.15*now);
   i++;old=v;
  }
 }
 @SubscribeEvent public static void draw(RenderLevelStageEvent e){
  if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||zones.isEmpty()&&flying.isEmpty())return;
  var mc=Minecraft.getInstance();if(mc.level==null)return;
  float partial=mc.getTimer().getGameTimeDeltaPartialTick(false);
  long tick=mc.level.getGameTime();double now=tick+partial;
  zones.removeIf(z->tick-z.time>=z.event.duration()||tick<z.time);
  flying.values().removeIf(f->tick-f.last>=5||tick<f.last);
  var b=new SteelPaint(e);var fx=new ReagentPaint(b);
  int busy=0;for(var z:zones)if(z.pool!=null)busy++;
  for(var f:flying.values())flight(b,f,now,partial);
  for(var z:zones){
   var m=z.event;int k=m.kind();double t=now-z.time;
   if(z.pool!=null){
    double sq=z.pool.center().distanceToSqr(b.eye);
    if(sq<1800)fx.field(z.pool,k,t,m.duration(),sq>530||busy>=7?4:sq>145||busy>=3?2:1);
    continue;
   }
   var x=mc.level.getEntity(m.target());
   boolean local=x!=null&&x==mc.player&&mc.options.getCameraType().isFirstPerson();
   Vec3 p=x==null?m.center():x.getPosition(partial);
   double h=x==null?1.67:x.getBbHeight();
   var center=p.add(0,h*.53,0);
   if(center.distanceToSqr(b.eye)>1640)continue;
   if(local)center=b.eye.add(new Vec3(e.getCamera().getLookVector()).scale(.85));
   if(k>=8){
    if(local)center=center.add(b.up.scale(-.23));
    fx.contact(center,k,m.radius()==2?-1:1,t,local?.19:Math.clamp(h*.54,.47,1.35));
   }else if(x!=null&&(local||!x.isInvisible()))fx.draught(center,k,t,h,local);
  }
  b.finish(e);
 }
}
