package fw.lynxlab;
import com.mojang.logging.LogUtils;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.nio.file.*;
import java.util.*;

@Mod(LynxLab.ID)
public final class LynxLab{
 static final String ID="frostlynxlab";
 static final org.slf4j.Logger LOG=LogUtils.getLogger();
 public LynxLab(IEventBus mod){
  Patrol.register(mod);
  SnowHound.register(mod);
  if(FMLEnvironment.dist==Dist.CLIENT){
   mod.addListener(HoundVisual::register);mod.addListener(PatrolVisual::register);
  }
  NeoForge.EVENT_BUS.addListener(LynxLab::ready);
  NeoForge.EVENT_BUS.addListener(LynxLab::stale);
  NeoForge.EVENT_BUS.addListener(LynxLab::update);
 }
 static boolean arena(double x,double z){return x>=4076&&x<=4136&&z>=-114&&z<=-56;}
 static Vec3 keepOut(Entity e,Vec3 v){
  double x=e.getX(),z=e.getZ();
  if(!arena(x,z)&&arena(x+v.x,z+v.z))return new Vec3(0,v.y,0);
  return v;
 }
 static boolean player(ServerPlayer p,PathfinderMob m,double range){
  return p!=null&&m.level()==p.level()&&p.isAlive()&&!p.isSpectator()&&!p.isCreative()
   &&!arena(p.getX(),p.getZ())&&p.distanceToSqr(m)<range*range;
 }
 static void wander(PathfinderMob m){
  if(m.tickCount%67!=m.getId()%67||!m.onGround()||!m.getNavigation().isDone())return;
  var n=m.getPersistentData();
  if(!n.contains("post"))return;
  var home=BlockPos.of(n.getLong("post"));
  double x=home.getX()+.5,z=home.getZ()+.5;
  if(m.distanceToSqr(x,home.getY(),z)<30){
   x+=m.getRandom().nextInt(7)-3;z+=m.getRandom().nextInt(7)-3;
  }
  if(!arena(x,z))m.getNavigation().moveTo(x,home.getY(),z,.62);
 }
 record Spot(String id,String kind,Vec3 pos){}
 static final class Registry extends SavedData{
  CompoundTag placed=new CompoundTag();
  List<Spot> pending=new ArrayList<>(),marks=new ArrayList<>();
  int generation;
  static Registry load(CompoundTag n,HolderLookup.Provider provider){Registry r=new Registry();r.placed=n.getCompound("placed");r.generation=n.getInt("generation");return r;}
  public CompoundTag save(CompoundTag n,HolderLookup.Provider provider){n.put("placed",placed);n.putInt("generation",generation);return n;}
 }
 private static Registry state(ServerLevel w){
  return w.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Registry::new,Registry::load),"blue_trace_patrol");
 }
 private static void ready(ServerStartedEvent e){
  var s=e.getServer();var r=state(s.overworld());
  var src=s.getWorldPath(LevelResource.ROOT).resolve("mobspots.csv");
  if(!Files.isRegularFile(src))src=Path.of("mobspots.csv");
  if(!Files.isRegularFile(src)){LOG.info("Blue Trace patrols disabled (no mobspots.csv)");return;}
  Set<String> seen=new HashSet<>();
  try{for(String row:Files.readAllLines(src)){
   if(row.isBlank()||row.startsWith("#"))continue;
   String[] t=row.trim().replace("\uFEFF","").split("\\s*,\\s*");
   Vec3 v=new Vec3(Double.parseDouble(t[2]),Double.parseDouble(t[3]),Double.parseDouble(t[4]));
   if(t.length!=5||!seen.add(t[0])||!Double.isFinite(v.lengthSqr())||arena(v.x,v.z)||!Set.of("hound","ice","toad","watchman","moth").contains(t[1]))
     throw new IllegalArgumentException("Invalid placement: "+row);
   var spot=new Spot(t[0],t[1],v);
   r.marks.add(spot);
   if(!r.placed.contains(t[0]))r.pending.add(spot);
  }}catch(java.io.IOException ex){throw new java.io.UncheckedIOException(ex);}
  LOG.info("BLUE_TRACE_PATROLS total={} pending={}",seen.size(),r.pending.size());
 }
 private static boolean ours(Entity m){
  return (m instanceof SnowHound||m instanceof Patrol)&&m.getPersistentData().contains("spot");
 }
 // Unloaded old patrols may be far from their post. Reject them before AI can run.
 private static void stale(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e){
  if(e.getLevel() instanceof ServerLevel w&&w==w.getServer().overworld()&&ours(e.getEntity())
      &&e.getEntity().getPersistentData().getInt("fwShift")!=state(w).generation)e.setCanceled(true);
 }
 public static void shift(ServerLevel w,int round){
  Registry r=state(w);
  if(r.marks.isEmpty())throw new IllegalStateException("No patrol plan");
  var old=new ArrayList<Entity>();
  for(var e:w.getAllEntities())if(ours(e))old.add(e);
  old.forEach(Entity::discard);
  r.generation=round-1;
  r.placed=new CompoundTag();r.setDirty();
  r.pending.clear();r.pending.addAll(r.marks);
 }
 static String kind(Spot s,int generation){
  if(!fw.trials.Rotation.change(generation+1,s.id.hashCode()))return s.kind;
  return switch(s.kind){case "hound"->"watchman";case "watchman"->"hound";default->s.kind;};
 }
 private static PathfinderMob prepare(ServerLevel w,Spot s,UUID id,String kind,int generation){
  PathfinderMob m=kind.equals("hound")?SnowHound.TYPE.get().create(w):Patrol.types.get(kind).get().create(w);
  if(m==null)return null;
  var base=BlockPos.containing(s.pos);
  m.setUUID(id);m.setPersistenceRequired();m.getPersistentData().putLong("post",base.asLong());m.getPersistentData().putString("spot",s.id);
  m.getPersistentData().putInt("fwShift",generation);
  m.moveTo(s.pos.x,s.pos.y,s.pos.z,180f,0f);
  if(m instanceof Patrol p){if(kind.equals("ice"))p.suspend(base);else LeadPatrol.assign(p);}
  return m;
 }
 private static void update(ServerTickEvent.Post e){
  var w=e.getServer().overworld();
  Patrol.expire(w);
  if(e.getServer().getTickCount()%5!=0)return;
  var r=state(w);
  for(var it=r.pending.iterator();it.hasNext();){
   var s=it.next();Vec3 v=s.pos;var base=BlockPos.containing(v);
   if(!w.isPositionEntityTicking(base))continue;
   var uuid=UUID.nameUUIDFromBytes(("blue-trace:"+s.id+(r.generation==0?"":"/"+r.generation)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
   if(w.getEntity(uuid)==null){
    String kind=kind(s,r.generation);
    var m=prepare(w,s,uuid,kind,r.generation);
    if(m==null)continue;
    if(!s.kind.equals(kind)&&!w.noCollision(m)){
     kind=s.kind;m=prepare(w,s,uuid,kind,r.generation);
     if(m==null)continue;
    }
    if(!w.noCollision(m)||!w.addFreshEntity(m)){
      if(e.getServer().getTickCount()%200==0)LOG.warn("Blocked post {} at {}",s.id,v);
      continue;
    }
    LOG.info("BLUE_TRACE_SPAWN {} {} {}",s.id,kind,m.position());
   }
   r.placed.putBoolean(s.id,true);r.setDirty();it.remove();
  }
 }
}
