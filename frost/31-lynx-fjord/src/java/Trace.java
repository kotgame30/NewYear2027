package trace;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.minecraft.world.scores.*;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Test installation only. The route and its four locks belong to the world.
 * E1 admission belongs to one body during one uninterrupted visit. */
@Mod("bluetrace")
public final class Trace {
 private static final org.slf4j.Logger LOG=LogUtils.getLogger();
 static Trace live;
 private final Supplies supplies;
 // Only an actual collision may spend a lamp. Render, light and persistence go through mark().
 public static boolean spendLamp(ServerLevel l,String key){
  Trace r=live;
  if(r==null||r.progress==null||l.dimension()!=Level.OVERWORLD)return false;
  for(Hook h:r.hooks)if(h.lamp()&&h.key.equals(key)&&r.progress.time(h)==0){
   r.progress.flags.put("spent_"+key,1);
   r.mark(l,h,true);return true;
  }
  return false;
 }
 private static final String PASS="trace_admit";
 static final int RAISE_TICKS=36;
 private final List<Hook> hooks=new ArrayList<>();
 private final Map<BlockPos,Hook> targets=new HashMap<>();
 private final Set<Hook> pending=new LinkedHashSet<>();
 private final Map<UUID,Trail> trails=new HashMap<>();
 private final Map<String,Long> switches=new HashMap<>();
 private Progress progress;
 private Headworks headworks;
 private SignalWorks signals;
 private Thaw thaw;
 private Counterpoise balance;
 static boolean openWater(BlockPos pos){return live!=null&&live.thaw!=null&&live.thaw.permanent(pos);}
 private Objective objective;

 public Trace(net.neoforged.bus.api.IEventBus modBus){ DecorHull.BLOCKS.register(modBus);PassAudio.BANK.register(modBus);
  var events=NeoForge.EVENT_BUS;
  events.addListener(this::start);events.addListener(this::end);events.addListener(this::tick);
  events.addListener(this::rightClick);events.addListener(this::item);
  events.addListener(this::breakBlock);events.addListener(this::place);
  events.addListener(this::blast);events.addListener(this::tool);
  events.addListener(this::teleport);
  events.addListener((PlayerEvent.PlayerLoggedInEvent e)->resetJourney(e.getEntity()));
  events.addListener((PlayerEvent.PlayerLoggedOutEvent e)->resetJourney(e.getEntity()));
  events.addListener((PlayerEvent.PlayerRespawnEvent e)->resetJourney(e.getEntity()));
  events.addListener((PlayerEvent.PlayerChangedDimensionEvent e)->resetJourney(e.getEntity()));
  events.addListener((LivingDeathEvent e)->{if(e.getEntity() instanceof ServerPlayer p)resetJourney(p);});
  supplies=new Supplies();
 }

 // leave() also handles travel outside E. Release an active D5 gust on
 // lifecycle boundaries even if the departing body is still marked alive.
 private void resetJourney(Player who){
  if(signals!=null&&who instanceof ServerPlayer p)signals.release(p);
  leave(who);
 }
 record Hook(String key,int x,int y,int z,String kind,String need,String axis,int dx,int dz){
  static Hook read(String line){
   String[] p=line.strip().split(",",-1);
   if(p.length!=9||p[0].isBlank())throw new IllegalArgumentException("Invalid route hook "+line);
   var h=new Hook(p[0],Integer.parseInt(p[1]),Integer.parseInt(p[2]),Integer.parseInt(p[3]),
       p[4],p[5],p[6],Integer.parseInt(p[7]),Integer.parseInt(p[8]));
   if(h.gate()&&!Set.of("x","z").contains(h.axis))throw new IllegalArgumentException("Invalid gate axis "+line);
   return h;
  }
  BlockPos pos(){return new BlockPos(x,y,z);}
  boolean gate(){return kind.equals("gate");}
  boolean lamp(){return kind.equals("lamp");}
  boolean button(){return kind.equals("switch")||kind.equals("latch")||lamp();}
  boolean fromRightSide(double playerX){
   return !kind.equals("latch")||playerX>=x;
  }
  int gateX(int across){return x+(axis.equals("z")?across:0);}
  int gateZ(int across){return z+(axis.equals("x")?across:0);}
  boolean enabled(Map<String,Integer> flags){
   if(!need.isEmpty()&&flags.getOrDefault(need,0)<=0)return false;
   if(gate())return !need.isEmpty();
   return switch(key){
    case "handle","cellar" -> flags.getOrDefault("signal",0)>0;
    case "sluice" -> flags.getOrDefault("handle",0)>0;
    case "weight" -> flags.getOrDefault("sluice",0)>0;
    case "short" -> flags.getOrDefault("weight",0)>0;
    default -> true;
   };
  }
 }
 static final class Progress extends SavedData{
  final Map<String,Integer> flags=new HashMap<>();
  static Progress read(CompoundTag tag,HolderLookup.Provider lookup){
   var p=new Progress();
   for(String k:tag.getAllKeys())if(tag.getInt(k)>0)p.flags.put(k,tag.getInt(k));
   return p;
  }
  public CompoundTag save(CompoundTag n,HolderLookup.Provider lookup){flags.forEach(n::putInt);return n;}
  int time(Hook h){return flags.getOrDefault(h.key,0);}
 }
 private void reset(){
  signals=null;balance=null;thaw=null;headworks=null;progress=null;objective=null;targets.clear();hooks.clear();pending.clear();trails.clear();switches.clear();
 }
 private void start(ServerStartedEvent event){
  reset();
  var server=event.getServer();
  Path file=server.getServerDirectory().resolve("hooks.csv");
  if(!Files.isRegularFile(file))return;
  try{
   for(String row:Files.readAllLines(file)){
    if(row.isBlank()||row.startsWith("#"))continue;
    Hook h=Hook.read(row);if(!h.button()&&!h.gate())continue;
    hooks.add(h);
    if(h.button()){
     // Wheels have detached grips and spokes. Only real, directly visible barriers
     // count in this footprint; empty space is never an interaction proxy.
     if(h.key.equals("pump")&&h.pos().equals(new BlockPos(3868,82,-199))){
      for(int x=5;x<=9;x++)for(int y=82;y<=85;y++)for(int z=-96;z<=-94;z++)
       targets.put(new BlockPos(3856+x,y,z-96),h);
     }
     boolean wide=Set.of("wheel","sluice","handle").contains(h.key);
     int rx=wide?2:0,rz=wide?1:0,top=(wide||h.lamp())?2:1;
     for(int dx=-rx;dx<=rx;dx++)for(int dz=-rz;dz<=rz;dz++)for(int dy=0;dy<=top;dy++){
      BlockPos at=h.pos().offset(dx,dy,dz);
      if(targets.putIfAbsent(at,h)!=null)throw new IllegalArgumentException("Overlapping click targets at "+at);
     }
    }
   }
  }catch(IOException ex){throw new IllegalStateException("Cannot load route hooks",ex);}
  var level=server.overworld();
  progress=level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Progress::new,Progress::read,null),"bluetrace_route");
  var board=server.getScoreboard();
  objective=board.getObjective("north");
  if(objective==null)objective=board.addObjective("north",ObjectiveCriteria.DUMMY,Component.literal("North"),
      ObjectiveCriteria.RenderType.INTEGER,false,null);
  // Used for vanilla score replication; never display an objective in the public sidebar.
  board.setDisplayObjective(DisplaySlot.TEAM_BLACK,objective);
  for(Hook h:hooks){
   publish(level,h);
   if(h.lamp()||progress.time(h)>0)pending.add(h);
  }
  live=this;
  Fjord.install(level,progress); Refit.install(level,progress); DecorHull.install(level);
  if(progress.flags.containsKey("fjord_v1")&&hooks.stream().anyMatch(h->h.key.equals("sluice")&&h.pos().equals(new BlockPos(3934,77,-167))))
   headworks=new Headworks(level,progress);
  if(headworks!=null){
   signals=new SignalWorks(level,progress,objective,fw.trials.Returns.round(level,fw.trials.Dungeon.LYNX));
   thaw=new Thaw(level,progress,fw.trials.Returns.round(level,fw.trials.Dungeon.LYNX));
   balance=new Counterpoise(level,progress,objective);
  }
  unlock(level);
  LOG.info("BLUE TRACE route ready: {} controls/gates, {} progress entries",hooks.size(),progress.flags.size());
 }
 private void end(ServerStoppedEvent event){live=null;reset();}
 private void publish(ServerLevel l,Hook h){
  l.getServer().getScoreboard().getOrCreatePlayerScore(ScoreHolder.forNameOnly(h.key),objective).set(progress.time(h));
 }
 private void mark(ServerLevel l,Hook h,boolean state){
  if(state)progress.flags.put(h.key,(int)Math.clamp(l.getGameTime(),1,Integer.MAX_VALUE));
  else progress.flags.remove(h.key);
  progress.setDirty();
  for(Hook peer:hooks)if(peer.key.equals(h.key))pending.add(peer);
  publish(l,h);
  LOG.info("BLUE TRACE mechanism {} = {}",h.key,progress.time(h));
 }
 private void unlock(ServerLevel level){
  boolean changed;
  do{
   changed=false;
   for(Hook h:hooks)if(h.gate()&&progress.time(h)==0&&h.enabled(progress.flags)){
    mark(level,h,true);changed=true;
   }
  }while(changed);
 }
 // The two service doors fold against a recessed wall. The opening never waits
 // for someone to leave the recess, and no new solid is placed inside a player.
 private boolean seatLeaf(ServerLevel l,Hook h){
  BlockPos base=h.pos().offset(1,0,-2);
  AABB bay=new AABB(base).expandTowards(2,4,0).deflate(.0001);
  if(!l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,bay).isEmpty())return false;
  for(BlockPos b:BlockPos.betweenClosed(base,base.offset(2,4,0))){
   var state=l.getBlockState(b);
   if(state.isAir()||state.is(Blocks.LIGHT))l.setBlock(b,Blocks.BARRIER.defaultBlockState(),Block.UPDATE_ALL);
  }
  return true;
 }
 private boolean apply(ServerLevel l,Hook h){
  if(h.gate()){
   if(progress.time(h)==0)return true;
   // The hinged return leaves finish in 32 ticks. Vertical gates finish in 36.
   boolean hinged=h.key.equals("back")||h.key.equals("return");
   int duration=hinged?32:RAISE_TICKS;
   if(l.getGameTime()-progress.time(h)<duration)return false;
   // Resolve the leaf once, including a gate whose chunk unloaded during the lift.
   // No permanent tickets. All seven passages are pregenerated.
   for(int a=-1;a<=1;a++)l.getChunkAt(new BlockPos(h.gateX(a),h.y,h.gateZ(a)));
   // Only the nine shield blocks under the moving leaf may be removed.
   // Adjacent doors, the lintel and both piers remain collidable.
   for(int a=-1;a<=1;a++)for(int dy=0;dy<3;dy++){
    var pos=new BlockPos(h.gateX(a),h.y+dy,h.gateZ(a));
    if(l.getBlockState(pos).is(Blocks.BARRIER))l.removeBlock(pos,false);
   }
   if(h.key.equals("upgate")){
    Refit.cellarBars(l,true);
    if(signals!=null)signals.roof(true);
   }
   return !hinged||seatLeaf(l,h);
  }
  var lamp=h.pos().offset(h.dx,h.lamp()?3:2,h.dz);
  if(!l.hasChunkAt(lamp))return false;
  boolean lit=h.lamp()?progress.time(h)==0:progress.time(h)>0;
  // The B5 dock can include a third solid cell. Never replace its support.
  if(h.key.equals("handle")&&l.getBlockState(lamp).is(Blocks.BARRIER))lamp=lamp.above().south();
  if(!l.hasChunkAt(lamp))return false;
  var old=l.getBlockState(lamp);
  if(old.is(Blocks.LIGHT)||old.isAir()){
   if(lit)l.setBlock(lamp,Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL,15),Block.UPDATE_ALL);
   else if(old.is(Blocks.LIGHT))l.removeBlock(lamp,false);
  }
  return true;
 }
 private static boolean playable(ServerPlayer p){
  return p.level().dimension()==Level.OVERWORLD&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&!p.isCreative()
      &&!p.isPassenger()&&!p.getAbilities().flying&&!p.isFallFlying();
 }
 private static boolean clear(ServerPlayer p,BlockPos block,BlockHitResult click){
  if(!p.canInteractWithBlock(block,0))return false;
  Vec3 eyes=p.getEyePosition();
  // Extend the ray slightly beyond the clicked face so rounding never misses it.
  Vec3 delta=click.getLocation().subtract(eyes);
  // Full barriers share edges: bias into the picked cell at diagonal seams.
  // A wall lever/crank sits off centre and needs the actual ray extended instead.
  Vec3 hit=p.level().getBlockState(block).is(Blocks.BARRIER)
      ?click.getLocation().lerp(Vec3.atCenterOf(block),.004)
      :click.getLocation().add(delta.normalize().scale(.012));
  BlockHitResult result=p.level().clip(new ClipContext(eyes,hit,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
  return result.getType()==HitResult.Type.BLOCK&&result.getBlockPos().equals(block);
 }
 private void rightClick(PlayerInteractEvent.RightClickBlock e){
  if(progress==null||!(e.getEntity() instanceof ServerPlayer p)||!(e.getLevel() instanceof ServerLevel l)
      ||l.dimension()!=Level.OVERWORLD)return;
  BlockPos at=e.getPos();
  if(!inside(at)&&!inside(at.relative(e.getHitVec().getDirection())))return;
  if(thaw!=null&&thaw.isCache(at)&&l.getBlockState(at).is(Blocks.CHEST)){
   if(!playable(p)||!clear(p,at,e.getHitVec()))e.setCanceled(true);
   else e.setUseItem(TriState.FALSE);
   return;
  }
  if(signals!=null&&SignalWorks.side(at)!=0){
   if(e.getHand()==InteractionHand.MAIN_HAND&&playable(p)&&clear(p,at,e.getHitVec()))
    signals.press(p,SignalWorks.side(at));
   e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
   return;
  }
  if(balance!=null&&Counterpoise.which(at)!=0){
   if(e.getHand()==InteractionHand.MAIN_HAND&&playable(p)&&clear(p,at,e.getHitVec()))
    balance.pull(p,Counterpoise.which(at));
   e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
   return;
  }
  if(headworks!=null){
   int control=Headworks.which(at);
   if(control!=2){
    if(e.getHand()==InteractionHand.MAIN_HAND&&playable(p)&&clear(p,at,e.getHitVec())&&headworks.interact(p,control)){
     e.setUseItem(TriState.FALSE);
     return;
    }
    e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
    return;
   }
  }
  Hook h=targets.get(at);
  if(h!=null&&l.getBlockState(at).is(Blocks.BARRIER)){
   if(Boolean.getBoolean("trace.capture"))LOG.info("TRACE control {} pos={} clear={} active={} ready={} enabled={}",h.key,at,clear(p,at,e.getHitVec()),playable(p),headworks==null||headworks.ready(),h.enabled(progress.flags));
   e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
   if(e.getHand()!=InteractionHand.MAIN_HAND||!playable(p)||!h.fromRightSide(p.getX())
       ||!clear(p,at,e.getHitVec()))return;
   if(!h.enabled(progress.flags)){
    Headworks.say(p,switch(h.key){
     case "handle","cellar" -> "Сначала зажги сигнал на заставе";
     case "sluice" -> "Не хватает рукояти со склада";
     case "weight" -> "Сначала открой заслонку водосброса";
     default -> "Механизм пока заблокирован";
    });return;
   }
   if(h.key.equals("weight")&&balance!=null&&!balance.ready()){
    Headworks.say(p,"Выровняй грузы · слева подъём на 2, справа спуск на 3");return;
   }
   if(h.key.equals("sluice")&&headworks!=null&&!headworks.ready()){
    Headworks.say(p,"Нет давления · зажги три лампы на приводе рядом");return;
   }
   if(h.lamp()&&(!p.getTags().contains(PASS)||progress.flags.containsKey("spent_"+h.key)))return;
   if(!h.lamp()&&progress.time(h)>0)return;
   long now=l.getGameTime();
   if(now-switches.getOrDefault(h.key,-1000L)<8)return;
   switches.put(h.key,now);
   mark(l,h,progress.time(h)==0);
   unlock(l);
   if(!h.lamp())PassAudio.turn(l,at);
   l.playSound(null,at,h.gate()?SoundEvents.CHAIN_PLACE:SoundEvents.LEVER_CLICK,SoundSource.BLOCKS,.8f,progress.time(h)==0?.72f:1.15f);
   return;
  }
  // Other barrier targets include the supplies controller.
  if(!l.getBlockState(at).is(Blocks.BARRIER))e.setUseBlock(TriState.FALSE);
  if(alters(e.getItemStack()))e.setUseItem(TriState.FALSE);
 }

 // Authoritative movement history. Never serialize or reconstruct a visit from a login position.
 static final class Trail {
  enum Decision { OUT, ADMITTED, EXIT }
  private boolean seen,north,entry,admitted;
  private double x,y,z;
  static boolean stage(Map<String,Integer> flags){
   return flags.getOrDefault("signal",0)>0&&flags.getOrDefault("handle",0)>0
       &&flags.getOrDefault("sluice",0)>0&&flags.getOrDefault("weight",0)>0;
  }
  static boolean court(double x,double z){
   int u=Math.abs((int)Math.floor(x)-249),v=Math.abs((int)Math.floor(z)-12);
   return u<=27&&v<=22&&u+v<=42;
  }
  static boolean mouth(double x,double y){
   return x>=247&&x<252&&y>=71.75&&y<73.6;
  }
  Decision sample(double nx,double ny,double nz,boolean allowed,boolean ready,boolean grounded){
   boolean same=seen && Math.hypot(nx-x,nz-z)<=2 && Math.abs(y-ny)<=1.5;
   boolean region=court(nx,nz)&&ny>=71.75&&ny<78;
   boolean lane=mouth(nx,ny)&&nz>=-25.5&&nz< -10;
   if(!allowed||!ready){north=false;entry=false;admitted=false;}
   else if(!region){
    admitted=false;
    if(!lane||!same){north=false;entry=false;}
    // Remember a grounded approach on the north side. The player can sprint-jump
    // through the gate, but still must pass its actual three-block mouth.
    if(lane&&nz< -18&&grounded)north=true;
    if(lane&&same&&north&&z< -16.5&&nz>=-16.5&&nz>z){
     double gateX=x+(nx-x)*(-16.5-z)/(nz-z);
     entry=gateX>=248&&gateX<251;
    }
    if(nz< -17.5)entry=false;
   }else if(!admitted){
    admitted=entry&&same&&mouth(x,y)&&mouth(nx,ny)&&z< -10&&z>=-12&&nz>=-10&&nz>z;
    entry=false;north=false;
   }
   x=nx;y=ny;z=nz;seen=allowed;
   if(admitted&&region)return Decision.ADMITTED;
   if(court(nx,nz)&&ny>=71.5&&ny<78)return Decision.EXIT;
   return Decision.OUT;
  }
 }
 private void leave(Player player){
  if(!(player instanceof ServerPlayer p))return;
  if(signals!=null&&(!p.isAlive()||p.isRemoved()||p.level().dimension()!=Level.OVERWORLD))signals.release(p);
  trails.remove(p.getUUID());p.removeTag(PASS);
 }
 // Inner floors only. The snow above the roofs and B7 below remain public.
 // A long fall, a flight or a reconnect must not bypass the A5 signal.
 private static boolean barracks(BlockPos at){
  int x=at.getX(), y=at.getY(), z=at.getZ();
  return y>=143 && y<150 && x>=3904 && x<=4010 && (
         (x<=3926 && z>=-174 && z<=-153)
       ||(x>=3934 && x<=3962 && z>=-203 && z<=-181)
       ||(x>=3936 && x<=3960 && z>=-151 && z<=-128)
       ||(x>=3973 && x<=3996 && z>=-152 && z<=-130)
       ||(x>=3986 && z>=-204 && z<=-179)
       ||(x>=3943 && x<=3956 && z>=-118 && z<=-105));
 }
 private void route(ServerPlayer p){
  if(p.level().dimension()!=Level.OVERWORLD||p.isSpectator()||p.isCreative()||!p.isAlive()||p.isRemoved()){
   leave(p);return;
  }
  if(signals!=null&&barracks(p.blockPosition())&&progress.flags.getOrDefault("signal",0)==0){
   leave(p);p.stopRiding();p.stopFallFlying();p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
   p.teleportTo(p.serverLevel(),3856.5,124,-64.5,180,0);
   p.displayClientMessage(Component.literal("Сначала зажги огонь на сигнальной башне"),true);
   return;
  }
  // A bypass attempt must not turn an ejection to the west stair into a
  // shortcut to D1. A custom terrain conflict also needs a safe way out.
  if(signals!=null&&p.getX()<4061&&Egress.stair(p.blockPosition())){
   boolean cleared=Trail.stage(progress.flags);
   if(!cleared||!signals.exitReady){
    leave(p);p.stopRiding();p.stopFallFlying();p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
    if(cleared)p.teleportTo(p.serverLevel(),4012.5,72,-139.5,180,0);
    else p.teleportTo(p.serverLevel(),3856.5,124,-64.5,180,0);
    p.displayClientMessage(Component.literal(cleared?"Аварийный выход · к мосту":"Ко двору ведёт только открытый шлюз"),true);
    return;
   }
  }
  if(p.getX()<4074||p.getX()>4135||p.getZ()< -122||p.getZ()>-59){
   leave(p);return;
  }
  var history=trails.computeIfAbsent(p.getUUID(),id->new Trail());
  int lift=progress.flags.getOrDefault("arena",0);
  boolean open=Trail.stage(progress.flags)&&lift>0&&p.level().getGameTime()-lift>=RAISE_TICKS;
  var result=history.sample(p.getX()-3856,p.getY(),p.getZ()+96,playable(p),open,p.onGround());
  if(result==Trail.Decision.ADMITTED){
   if(!p.getTags().contains(PASS)){p.addTag(PASS);LOG.info("BLUE TRACE E1 admitted");}
   return;
  }
  p.removeTag(PASS);
  if(result==Trail.Decision.EXIT){
   // Returning through E3, entering from above and logging in inside all meet here.
   // No teleport on a legitimate crossing, no team reset and no progress flags.
   leave(p);p.stopRiding();p.stopFallFlying();p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
   p.teleportTo(p.serverLevel(),4076.5,72,-83.5,90,0);
  }
 }
 private void tick(ServerTickEvent.Pre e){
  if(progress==null)return;
  var l=e.getServer().overworld();
  if((l.getGameTime()&3)==0)for(Hook h:hooks)if(h.lamp()&&progress.flags.containsKey("spent_"+h.key)&&l.getGameTime()-progress.time(h)>=280){
   progress.flags.remove("spent_"+h.key);
   mark(l,h,false);
   if(l.hasChunkAt(h.pos()))l.playSound(null,h.pos(),SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,.7f,1.3f);
  }
  if(headworks!=null)headworks.tick();
  if(signals!=null)signals.tick();
  if(thaw!=null&&(l.getGameTime()&1)==0)thaw.tick();
  pending.removeIf(h->apply(l,h));
  for(ServerPlayer p:e.getServer().getPlayerList().getPlayers())route(p);
 }
 void plan(FreshSnow route,Set<ChunkPos> work){
  for(Hook h:hooks)route.include(work,h.pos(),h.gate()?3:1);
  supplies.plan(route,work);
 }
 String hint(){
  var f=progress.flags;
  if(!f.containsKey("signal"))return "Сигнальная башня";
  if(!f.containsKey("handle"))return "Склад казарм";
  if(!f.containsKey("sluice"))return "Насосная";
  if(!f.containsKey("weight"))return "Ворот в овраге";
  return "Двор Рыси";
 }
 void rearm(ServerLevel l,int next){
  trails.clear();switches.clear();pending.clear();
  for(Hook h:hooks){
   if(h.gate()){
    if(progress.time(h)>0&&(h.key.equals("back")||h.key.equals("return"))){
     var base=h.pos().offset(1,0,-2);
     for(BlockPos b:BlockPos.betweenClosed(base,base.offset(2,4,0)))
      if(l.getBlockState(b).is(Blocks.BARRIER))l.setBlock(b,Blocks.AIR.defaultBlockState(),18);
    }
    for(int a=-1;a<=1;a++)for(int dy=0;dy<3;dy++){
     var pos=new BlockPos(h.gateX(a),h.y+dy,h.gateZ(a));
     if(l.getBlockState(pos).isAir())l.setBlock(pos,Blocks.BARRIER.defaultBlockState(),18);
    }
   }
   progress.flags.remove(h.key);
   if(h.lamp())progress.flags.remove("spent_"+h.key);
   publish(l,h);
   if(h.button()&&!apply(l,h))pending.add(h);
  }
  Refit.cellarBars(l,false);
  supplies.rearm(next);
  progress.flags.put("pressure_v1",fw.trials.Rotation.pressure(next)+1);
  progress.flags.put("hoist_v1",fw.trials.Rotation.offset(next)+4);
  for(BlockPos at:List.of(Headworks.HUB.offset(2,0,1),Headworks.HUB.offset(-2,0,1),
      Headworks.HUB.south(),new BlockPos(4132,84,-193),new BlockPos(4140,84,-193))){
   var b=l.getBlockState(at);
   if(b.is(Blocks.LEVER)&&b.getValue(LeverBlock.POWERED))l.setBlock(at,b.setValue(LeverBlock.POWERED,false),18);
  }
  progress.flags.remove("basin_cache_v1");
  progress.flags.remove(SignalWorks.CALM);
  progress.flags.remove(SignalWorks.STEP);
  if(signals!=null){
   for(ServerPlayer p:l.getServer().getPlayerList().getPlayers())signals.release(p);
   signals=new SignalWorks(l,progress,objective,next);
  }
  headworks=new Headworks(l,progress);
  balance=new Counterpoise(l,progress,objective);
  thaw=new Thaw(l,progress,next);
  progress.setDirty();
 }
 static boolean inside(BlockPos p){
  return p.getX()>=3786&&p.getX()<=4178&&p.getZ()>=-301&&p.getZ()<=-16&&p.getY()>=-64&&p.getY()<320;
 }
 private boolean protectedArea(LevelAccessor level,BlockPos pos){
  return progress!=null&&level instanceof ServerLevel l&&l.dimension()==Level.OVERWORLD&&inside(pos);
 }
 private void breakBlock(BlockEvent.BreakEvent e){
  var id=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(e.getState().getBlock());
  if(id.getNamespace().equals("luckygroundwork")&&Set.of("lucky_block","aurora_block","eclipse_block").contains(id.getPath()))return;
  if(protectedArea(e.getLevel(),e.getPos()))e.setCanceled(true);
 }
 private void place(BlockEvent.EntityPlaceEvent e){
  if(protectedArea(e.getLevel(),e.getPos())||(e instanceof BlockEvent.EntityMultiPlaceEvent multi
        &&multi.getReplacedBlockSnapshots().stream().anyMatch(s->protectedArea(e.getLevel(),s.getPos()))))e.setCanceled(true);
 }
 private void tool(BlockEvent.BlockToolModificationEvent e){
  if(protectedArea(e.getLevel(),e.getPos()))e.setCanceled(true);
 }
 private void blast(ExplosionEvent.Detonate e){
  if(progress!=null&&e.getLevel().dimension()==Level.OVERWORLD)e.getAffectedBlocks().removeIf(Trace::inside);
 }
 private static boolean alters(ItemStack stack){
  return stack.getItem() instanceof BlockItem||stack.getItem() instanceof BucketItem||
         stack.getItem() instanceof BoatItem||stack.getItem() instanceof MinecartItem||
         stack.getItem() instanceof HangingEntityItem||stack.getItem() instanceof SpawnEggItem||
         stack.is(Items.ARMOR_STAND)||stack.is(Items.END_CRYSTAL)||stack.is(Items.BONE_MEAL)||
         stack.is(Items.FLINT_AND_STEEL)||stack.is(Items.FIRE_CHARGE)||stack.is(Items.ENDER_PEARL)||
         stack.is(Items.CHORUS_FRUIT)||stack.is(Items.GLASS_BOTTLE)||stack.is(Items.WATER_BUCKET);
 }
 private void item(PlayerInteractEvent.RightClickItem e){
  if(progress==null||!(e.getEntity() instanceof ServerPlayer p)||p.level().dimension()!=Level.OVERWORLD)return;
  ItemStack stack=e.getItemStack();
  if(!alters(stack))return;
  if(inside(p.blockPosition())){e.setCanceled(true);return;}
  if(stack.getItem() instanceof BucketItem){
   Vec3 a=p.getEyePosition(),b=a.add(p.getLookAngle().scale(p.blockInteractionRange()));
   var hit=p.level().clip(new ClipContext(a,b,ClipContext.Block.OUTLINE,ClipContext.Fluid.ANY,p));
   if(hit.getType()==HitResult.Type.BLOCK&&(inside(hit.getBlockPos())||inside(hit.getBlockPos().relative(hit.getDirection()))))e.setCanceled(true);
  }
 }
 private void teleport(EntityTeleportEvent e){
  if(progress==null||!(e.getEntity() instanceof ServerPlayer p)||p.isSpectator())return;
  if((e instanceof EntityTeleportEvent.EnderPearl||e instanceof EntityTeleportEvent.ChorusFruit)
      &&p.level().dimension()==Level.OVERWORLD&&(inside(p.blockPosition())||inside(BlockPos.containing(e.getTarget())))){
   e.setCanceled(true);return;
  }
  leave(p);
 }
}
