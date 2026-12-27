package fw.ll;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraft.world.scores.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
@Mod("fwnocturne")
public class Nocturne {
 static final String ID="fwnocturne";
 static final String[] names={"snap","pot","bird","ink","prism","glazier"};
 static final String[] title={"Щёлкун","Горшечник","Стеклянный Клёст","Клякса","Витражница","Стекольщик"};
 static final float[] width={.75f,1.14f,.58f,.96f,1.42f,1.22f},height={1.04f,1.88f,.86f,.58f,1.6f,3.98f};
 static final int[] hp={21,44,18,25,38,320};
 static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,ID);
 static final List<DeferredHolder<EntityType<?>,EntityType<Actor>>> types=new ArrayList<>();
 static final DeferredHolder<EntityType<?>,EntityType<WeakSpot>> SPOT=TYPES.register("weak_spot",()->EntityType.Builder.<WeakSpot>of(WeakSpot::new,MobCategory.MISC).sized(.61f,.61f).clientTrackingRange(5).updateInterval(1).noSave().build(ID+":weak_spot"));
 static final List<Post> posts=new ArrayList<>();
 static final Map<String,Integer> duration=new HashMap<>();
 static final List<List<BlockPos>> panes=List.of(new ArrayList<>(),new ArrayList<>(),new ArrayList<>());
 static final UUID boss=uuid(-1);
 static final boolean QA=Boolean.getBoolean("lastlight.capture");
 record Post(int kind,Vec3 p,UUID id){}
 static UUID uuid(int i){return UUID.nameUUIDFromBytes(("fwnocturne-"+i).getBytes(StandardCharsets.UTF_8));}
 static InputStream file(String name){return Nocturne.class.getResourceAsStream("/assets/"+ID+"/"+name);}
 static List<String> lines(String s){try(var r=new BufferedReader(new InputStreamReader(file(s)))){return r.lines().toList();}catch(IOException e){throw new UncheckedIOException(e);}}
 public Nocturne(IEventBus bus){
  for(int j=0;j<6;j++){int i=j;types.add(TYPES.register(names[i],()->EntityType.Builder.<Actor>of((type,w)->new Actor(type,w,i),MobCategory.MISC).sized(width[i],height[i]).clientTrackingRange(6).updateInterval(1).noSave().build(ID+":"+names[i])));}
  TYPES.register(bus);
  Chimes.register(bus);
  Conservatory.register();
  bus.addListener((EntityAttributeCreationEvent e)->{for(int i=0;i<6;i++)e.put(types.get(i).get(),Mob.createMobAttributes().add(Attributes.MAX_HEALTH,hp[i]).add(Attributes.MOVEMENT_SPEED,i==5?.38:i==1?.286:.315).add(Attributes.ATTACK_DAMAGE,5).add(Attributes.KNOCKBACK_RESISTANCE,i==5?1:i==1?.64:.44).add(Attributes.FOLLOW_RANGE,64).build());});
  if(FMLEnvironment.dist==Dist.CLIENT)bus.addListener(Visual::register);
  for(String l:lines("posts.txt")){int[] p=nums(l);posts.add(new Post(p[1],new Vec3(p[2]+.5,p[3],p[4]+.5),uuid(posts.size())));}
  for(String l:lines("glass.txt")){int[] p=nums(l);panes.get(p[0]).add(new BlockPos(p[1],p[2],p[3]));}
  for(String l:lines("timing.txt")){String[] a=l.split(" ");duration.put(a[0]+a[1],Integer.parseInt(a[2]));}
  Combat.load();
  NeoForge.EVENT_BUS.addListener(Nocturne::tick);
  Zone.register();
  GlassThreshold.register();
  SteamLine.register();
  ArenaRails.register(bus);
 }
 static int[] nums(String l){return Arrays.stream(l.split(" ")).mapToInt(Integer::parseInt).toArray();}
 static int get(ServerLevel w,String obj,String key){
  var b=w.getScoreboard();var o=b.getObjective(obj);if(o==null)return 0;
  var s=b.getPlayerScoreInfo(ScoreHolder.forNameOnly(key),o);return s==null?0:s.value();
 }
 static void set(ServerLevel w,String obj,String key,int x){
  var b=w.getScoreboard();var o=b.getObjective(obj);if(o!=null)b.getOrCreatePlayerScore(ScoreHolder.forNameOnly(key),o).set(x);
 }
 static boolean inside(Vec3 p){return p.y>=63&&p.y<80&&Math.hypot(p.x-2168.5,p.z+2831.5)<29.7;}
 static boolean member(ServerPlayer p){
  return p.level().dimension()==net.minecraft.world.level.Level.OVERWORLD&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&!p.isCreative()
      &&!p.getAbilities().flying&&!p.isFallFlying()&&!p.isPassenger()
      &&p.getTags().contains("aurora_arena")&&inside(p.position());
 }
 static void glass(ServerLevel w,int i,boolean broken){
  for(BlockPos b:panes.get(i)){
   var s=w.getBlockState(b);
   if(broken&&s.is(Blocks.BARRIER))w.setBlockAndUpdate(b,Blocks.AIR.defaultBlockState());
   if(!broken&&s.isAir())w.setBlockAndUpdate(b,Blocks.BARRIER.defaultBlockState());
  }
  set(w,"llglass","silver"+i,broken?1:0);
 }
 static Actor spawn(ServerLevel w,int kind,Vec3 p,UUID id,int idx){
  var a=types.get(kind).get().create(w);a.setUUID(id);a.post=idx;a.home=p;
  a.moveTo(p.x,p.y,p.z,(idx*137)%360,0);a.face(p.add(Combat.dir(a.getYRot())));
  if(!w.noCollision(a))return null;
  if(a.keeper()){
   a.setCustomName(a.getTypeName());
   a.setCustomNameVisible(false);
  }
  a.begin(a.rest());
  if(idx<0)return w.addFreshEntity(a)?a:null;
  // A tracked actor can briefly be missing from the visible UUID index as a
  // section changes status. Ask the world's complete UUID set before insertion.
  return w.tryAddFreshEntityWithPassengers(a)&&a.isAddedToLevel()?a:null;
 }
 static int kind(int round,int i){
  int original=posts.get(i).kind();
  if(!fw.trials.Rotation.change(round,i))return original;
  return switch(original){
   case 0->3;case 3->0;case 1->4;case 4->1;
   default->original; // perches stay perches
  };
 }
 static void tick(LevelTickEvent.Post e){
  if(!(e.getLevel() instanceof ServerLevel w)||w!=w.getServer().overworld()||w.getGameTime()%10!=0||w.players().isEmpty()||get(w,"llglass","nocturne")!=1)return;
  Skylight.visit(w);
  boolean play=false;
  int round=fw.trials.Returns.round(w,fw.trials.Dungeon.GLASS);
  for(ServerPlayer p:w.players()){
   if(member(p)&&get(w,"llglass","solved")==1)play=true;
   if(p.isSpectator()||p.isCreative()||!p.isAlive()||p.getX()<2036||p.getX()>2350||p.getZ()<-2940||p.getZ()>-2710)continue;
   for(int i=0;i<posts.size();i++){
    Post s=posts.get(i);
    if(s.p.distanceToSqr(p.position())>48*48||w.getEntity(s.id)!=null)continue;
    BlockPos here=BlockPos.containing(s.p);
    // Terrain alone may be ready for several ticks before the entity manager.
    // Wait for this section, never force chunks and never change a cleared post.
    if(!w.hasChunkAt(here)||!w.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(here))
        ||get(w,"llposts","post"+i)>0)continue;
    int type=kind(round,i);
    var added=spawn(w,type,s.p,s.id,i);
    if(added==null&&type!=s.kind)added=spawn(w,s.kind,s.p,s.id,i);
    if(QA)System.out.println("POST "+i+" "+(added!=null));
   }
  }
  Actor a=w.getEntity(boss) instanceof Actor r?r:null;
  boolean cleared=get(w,"llposts","cleared")>0;
  // Only the lens uses this key. Never create an actor or a bar before entry.
  int sleeping=!cleared&&!play&&a==null?1:0;
  if(get(w,"llglass","atRest")!=sleeping)set(w,"llglass","atRest",sleeping);
  if(cleared&&(a==null||a.isDeadOrDying()||play))return;
  if(play&&a==null){
   for(int i=0;i<3;i++)if(get(w,"llglass","silver"+i)>0)glass(w,i,false);
   for(int[] h:new int[][]{{36,0},{35,3},{34,-4},{40,0}}){
    a=spawn(w,5,new Vec3(h[0]+2144.5,65,h[1]-2831.5),boss,-1);
    if(a!=null){a.face(new Vec3(2196,65,-2831.5));a.begin("awaken");break;}
   }
  }
  if(play&&a!=null)a.outsideSince=-1;
  if(!play){
   if(a!=null){
    // The entrance and emergency landing are still inside the registered encounter.
    boolean threshold=w.players().stream().anyMatch(p->p.isAlive()&&!p.isSpectator()&&!p.isCreative()
      &&p.getTags().contains("aurora_arena")&&p.getY()>=63&&p.getY()<80
      &&Math.hypot(p.getX()-2168.5,p.getZ()+2831.5)<=35.5);
    if(threshold){
     if(a.outsideSince<0)a.outsideSince=a.tickCount;
     if(a.tickCount-a.outsideSince<60)return;
    }
    a.clearBar();a.discard();
   }
   for(int i=0;i<3;i++)if(get(w,"llglass","silver"+i)>0)glass(w,i,false);
  }
 }
}