package fw.theatre;

import java.util.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import static net.minecraft.world.level.block.Blocks.*;

/** One isolated rehearsal, one shared route. Everything is expressed in the box office's frame. */
final class SnowPlay extends SavedData {
 static final BlockPos BASE=new BlockPos(1662,68,-1597);
 static BlockPos at(int east,int datum,int north){return BASE.offset(east,datum-68,-north);}
 private static SnowPlay book;
 private static ServerLevel stage;
 private static StageBrake brake;
 private final Set<String> finished=new HashSet<>();
 private boolean installed;
 private int mask;
 private static final Map<String,BlockPos> gates=new LinkedHashMap<>();
 private static final Map<BlockPos,Button> buttons=new HashMap<>();
 private static final Map<String,Button> controls=new HashMap<>();
 private static final Map<String,Room> rooms=new LinkedHashMap<>();
 private static final Map<UUID,Room> last=new HashMap<>();
 private static final Map<UUID,Long> cooldown=new HashMap<>();
 private static final List<BlockPos> route=new ArrayList<>();
 private record Room(String key,BlockPos pos,int rx,int rz,int floor,String label){}
 private record Button(String id,BlockPos pos,BlockPos model){}
 private static int i(String[] a,int n){return Integer.parseInt(a[n]);}
 private static BlockPos p(String[] a,int n){return at(i(a,n),i(a,n+1),i(a,n+2));}
 private static SnowPlay read(CompoundTag n,HolderLookup.Provider h){
  var s=new SnowPlay();s.installed=n.getBoolean("Ready");s.mask=n.getInt("Step");
  if(s.installed&&n.getLong("Anchor")!=BASE.asLong())throw new IllegalStateException("Snow anchor changed");
  for(Tag v:n.getList("Done",Tag.TAG_STRING))s.finished.add(v.getAsString());
  return s;
 }
 public CompoundTag save(CompoundTag n,HolderLookup.Provider h){
  ListTag a=new ListTag();for(String k:finished)a.add(StringTag.valueOf(k));n.put("Done",a);
  n.putLong("Anchor",BASE.asLong());n.putBoolean("Ready",installed);n.putInt("Step",mask);return n;
 }
 static boolean done(String id){return book!=null&&book.finished.contains(id);}
 static boolean allowed(){return done("jump")&&done("lights")&&done("masks")&&done("guard");}
 static void complete(String id){
  if(book==null||!book.finished.add(id))return;
  book.setDirty();Theatre.LOG.info("SNOW SOLVED {}",id);
  if(gates.containsKey(id)){
   gate(id);
   var a=gates.get(id);stage.playSound(null,a,SoundEvents.IRON_DOOR_OPEN,SoundSource.BLOCKS,1,.72f);
  }
 }
 static boolean inside(BlockPos v){
  int x=v.getX()-BASE.getX(), y=v.getY()-BASE.getY()+68, d=BASE.getZ()-v.getZ();
  return x>=-19&&x<=126&&d>=-5&&d<=99&&y>=-45&&y<=57 ||
   x>=-4&&x<=4&&d>=-15&&d< -7&&y>=63&&y<=72 || x>=-9&&x<=9&&d>=-7&&d<=28&&y>46&&y<=82 || x>=-22&&x<=-8&&d>=-4&&d<=6&&y>=65&&y<=72;
 }
 static boolean open(ServerLevel w){
  stage=w;
  book=w.getDataStorage().computeIfAbsent(new SavedData.Factory<>(SnowPlay::new,SnowPlay::read),"frost_snow_play");
  boolean clean=!book.installed;
  if(clean){
    SnowBuild.build(w,BASE);
    // Drop the three masks one block and leave the sightline over the keys free.
    for(int x=54;x<=58;x++){
     for(int d=(x==54||x==58)?61:60;d<=61;d++){
      var v=at(x,18,d);
      if(!w.getBlockState(v).is(d==60?OCHRE_FROGLIGHT:DARK_OAK_PLANKS))
       throw new IllegalStateException("Unexpected box office masonry at "+v);
      w.setBlock(v,AIR.defaultBlockState(),18);
     }
     for(int y=16;y<=17;y++){
      var v=at(x,y,61);
      if(w.getBlockState(v).isAir())w.setBlock(v,DARK_OAK_PLANKS.defaultBlockState(),18);
     }
    }
   }
  else{
   int removed=0;
   for(int x:new int[]{-3,3}){
    BlockPos spot=at(x,68,-3);
    if(w.getBlockEntity(spot) instanceof SnowDecor.Prop prop && prop.rig!=null
       && prop.rig.code.equals("01_06") && prop.cache!=null && w.removeBlock(spot,false))removed++;
   }
   Theatre.LOG.info("SNOW SPAWN TEST CACHE removed={}",removed);
  }
  try(var stream=new BufferedReader(new InputStreamReader(SnowPlay.class.getResourceAsStream("/snow.tsv"),StandardCharsets.UTF_8))){
   int props=0,signs=0,loot=0,casts=0;
   for(String line;(line=stream.readLine())!=null;){
    var a=line.split("\\t");BlockPos pos=p(a,1);
    switch(a[0]){
     case "room"->rooms.put(a[4],new Room(a[4],pos,i(a,5),i(a,6),i(a,7),a[8]));
     case "gate"->gates.put(a[4],pos);
     case "use"->{
      var btn=new Button(a[4],pos,a.length>5?p(a,5):null);
      controls.put(btn.id,btn);buttons.put(pos,btn);buttons.put(pos.south(),btn);buttons.put(pos.above(),btn);
      if(btn.model!=null&&!btn.id.startsWith("mask"))buttons.putIfAbsent(btn.model,btn);
     }
     case "path"->route.add(pos);
     case "fight"->{RoomFights.add(a[4],a[5],pos,i(a,6),i(a,7));casts++;}
     case "prop"->{
      if(clean&&!SnowDecor.place(w,pos,a[4],i(a,5),Float.parseFloat(a[6])))throw new IllegalStateException("Lost prop "+line);
      props++;
     }
     case "sign"->{
      if(w.getBlockState(pos).getBlock() instanceof SignBlock && w.removeBlock(pos,false))signs++;
     }
     case "loot"->{StageCache.plant(w,pos,a[4],i(a,5),clean);loot++;}
    }
   }
   buttons.putIfAbsent(at(31,18,44),controls.get("bill"));
   // Outline-only cells on the hanging paper, also for worlds first built before W16.
   for(var anchor:List.of(at(30,18,62),at(31,18,44)))
    if(w.getBlockEntity(anchor) instanceof SnowDecor.Prop prop&&prop.rig!=null&&prop.rig.code.equals("03_05"))prop.installCells(w);
   syncMasks(w);
   for(String key:gates.keySet())gate(key);
   syncLights(w,0);
   brake=new StageBrake(w);
   audit(w);
   RoomFights.prime(w);
   book.installed=true;book.setDirty();
   Theatre.LOG.info("SNOW THEATRE READY first={} rooms={} actors={} props={} signsRemoved={} chests={} anchor={} final={}",
    clean,rooms.size(),RoomFights.size(),props,signs,loot,BASE,Theatre.SITE);
  }catch(IOException ex){throw new UncheckedIOException(ex);}
  return clean;
 }
 private static void audit(ServerLevel w){
  int n=0;
  for(var v:route){
   if(gates.containsValue(v))continue;
   var area=new AABB(v.getX()+.21,v.getY()+.005,v.getZ()+.21,v.getX()+.79,v.getY()+1.825,v.getZ()+.79);
   if(w.getBlockState(v.below()).getCollisionShape(w,v.below()).isEmpty()||!w.noCollision(area)){
    if(n++<18)Theatre.LOG.error("SNOW OBSTRUCTION {} {} {} {}",v,w.getBlockState(v.below()),w.getBlockState(v),w.getBlockState(v.above()));
   }
  }
  Theatre.LOG.info("SNOW WALK samples={} obstructions={}",route.size(),n);
 }
 // Reconstruct from the two individual saves including a stop between lighting and opening.
 private static void syncMasks(ServerLevel w){
  for(int j=0;j<3;j++){
   var pos=controls.get("mask"+j).pos;
   Block key=book.mask>LightCue.order(j)?SEA_LANTERN:WAXED_CHISELED_COPPER;
   if(!w.getBlockState(pos).is(key))w.setBlock(pos,key.defaultBlockState(),18);
  }
 }
 private static void syncLights(ServerLevel w,int newly){
  for(int n=1;n<=2;n++){
   String key="light"+n;
   var b=controls.get(key);
   boolean lit=done(key);
   if(newly==0||newly==n)SnowDecor.project(w,b.model,lit,newly==n);
   BlockPos plate=at(81,n==1?40:34,n==1?67:29);
   for(var p:List.of(plate,b.pos.above(),at(36,35,n==1?32:36),at(41,35,n==1?32:36))){
    // A second player may be timing the other lamp right now.
    if(!lit&&newly!=0&&cues[n-1]>=0&&p.equals(b.pos.above()))continue;
    var state=(lit?SEA_LANTERN:GRAY_CONCRETE).defaultBlockState();
    if(w.getBlockState(p)!=state)w.setBlock(p,state,18);
   }
  }
  if(done("light1")&&done("light2"))complete("lights");
 }
 private static void gate(String name){
  var c=gates.get(name);if(c==null)return;
  for(int z=-1;z<=1;z++)for(int h=0;h<4;h++){
   var v=c.offset(0,h,z);
   if(done(name)&&stage.getBlockState(v).is(IRON_BARS))stage.setBlock(v,AIR.defaultBlockState(),18);
  }
  stage.setBlock(c.above(4),(done(name)?OCHRE_FROGLIGHT:REDSTONE_BLOCK).defaultBlockState(),18);
 }
 static void shutdown(){RoomFights.clear();SnowLift.clear();book=null;stage=null;brake=null;Arrays.fill(cues,-1);trainTime=0;last.clear();cooldown.clear();rooms.clear();buttons.clear();gates.clear();controls.clear();route.clear();}
 private static void notice(ServerPlayer p,String msg){p.displayClientMessage(Component.literal("§6♫ §f"+msg),true);}
 private static boolean travel(ServerPlayer p,BlockPos target){
  if(!stage.noCollision(p,p.getBoundingBox().move(Vec3.atBottomCenterOf(target).subtract(p.position()))))return false;
  p.teleportTo(target.getX()+.5,target.getY()+.05,target.getZ()+.5);
  p.setDeltaMovement(Vec3.ZERO);p.connection.resetPosition();p.fallDistance=0;p.hurtMarked=true;
  return true;
 }
 static void guide(ServerPlayer p){
  p.sendSystemMessage(Component.literal("§6Театр под снегом §f· от спавна на северо-запад, касса 1662 68 −1597. Вниз по ступеням. На таблички и медные панели нажимай ПКМ."));
  p.sendSystemMessage(Component.literal("§7"+hint()));
 }
 static String hint(){
  if(!done("jump"))return "I · Мастерская: за верстаками на востоке ищи Прыгуна";
  if(!done("lights"))return "II · Заведи оба прожектора и поймай белый свет после трёх ударов";
  if(!done("masks"))return "III · Порядок масок подскажет афиша";
  if(!done("guard"))return "IV–V · За грузами есть обход. Внизу встреть Сторожа";
  if(!done("victory"))return "V · Ищи предсценье и спуск между креслами";
  return "Выход за правой кулисой";
 }
 // Predict only the fixed controls, so an atlas held on right click doesn't open
 // behind the lift ride. Server remains authoritative over the interaction and distance.
 private static class PanelFaces {
  static final Set<BlockPos> targets=load();
  static Set<BlockPos> load(){
   var set=new HashSet<BlockPos>();
   try(var data=new BufferedReader(new InputStreamReader(SnowPlay.class.getResourceAsStream("/snow.tsv"),StandardCharsets.UTF_8))){
    for(String line;(line=data.readLine())!=null;)if(line.startsWith("loot\t"))set.add(p(line.split("\t"),1));
    else if(line.startsWith("use\t")){
     var a=line.split("\t");var v=p(a,1);
     set.add(v);set.add(v.south());set.add(v.above());
     if(a.length>5)set.add(p(a,5));
    }
   }catch(IOException ex){throw new UncheckedIOException(ex);}
   return Set.copyOf(set);
  }
 }
 static void click(PlayerInteractEvent.RightClickBlock e){
  if(e.getLevel().isClientSide){
   if(e.getLevel().dimension()==net.minecraft.world.level.Level.OVERWORLD && !e.getEntity().isSpectator() &&
      inside(e.getPos()) && PanelFaces.targets.contains(SnowDecor.origin(e.getLevel(),e.getPos()))){
    e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
   }
   return;
  }
  if(!(e.getEntity() instanceof ServerPlayer p)||stage==null||p.level()!=stage||p.isSpectator()||!p.isAlive())return;
  var pos=e.getPos();
  if(!inside(pos))return;
  if(brake!=null&&StageBrake.HANDLE.equals(pos)){brake.click(e,p);return;}
  var origin=SnowDecor.origin(stage,pos);
  if(stage.getBlockEntity(origin) instanceof SnowDecor.Prop prop && prop.cache!=null){
   e.setCanceled(true);e.setCancellationResult(InteractionResult.CONSUME);
   if(e.getHand()==InteractionHand.MAIN_HAND && p.canInteractWithBlock(pos,0))prop.cache.show(p);
   return;
  }
  var b=buttons.get(origin);
  // One three-mask asset uses one origin. Select the face under the real hit.
  if(b==null&&controls.get("mask1").model.equals(origin)){
   double local=e.getHitVec().getLocation().x-origin.getX()-.5;
   b=controls.get("mask"+(local<-.58?0:local>.58?2:1));
  }
  if(b==null)return;
  e.setCanceled(true);e.setCancellationResult(InteractionResult.CONSUME);
  if(e.getHand()!=InteractionHand.MAIN_HAND||groundwork.Integrated.freezes(stage)||!p.canInteractWithBlock(pos,0))return;
  var eye=p.getEyePosition();var delta=e.getHitVec().getLocation().subtract(eye);
  var pick=stage.clip(new net.minecraft.world.level.ClipContext(eye,eye.add(delta).add(delta.normalize().scale(.012)),
      net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
  if(pick.getType()!=HitResult.Type.BLOCK||!SnowDecor.origin(stage,pick.getBlockPos()).equals(origin))return;
  long now=stage.getGameTime();
  if(now<cooldown.getOrDefault(p.getUUID(),0L))return;
  cooldown.put(p.getUUID(),now+5);
  String id=b.id;
  Theatre.LOG.info("SNOW USE {} actor={}",id,p.getId());
  if(!RoomFights.unlocked(id)){notice(p,"Сначала освободи зал от охраны");return;}
  if(id.startsWith("light")){
   if(done(id)){notice(p,"Прожектор уже направлен на сцену");return;}
   int n=id.equals("light1")?1:2;
   if(cues[n-1]<0){
    cues[n-1]=0;
    notice(p,"Три удара · нажми ещё раз на белом свете");
    return;
   }
   if(!LightCue.accepts(n,cues[n-1])){
    notice(p,LightCue.step(n,cues[n-1])==4?"Поздно · дождись нового такта":"Рано · дождись белого света");
    return;
   }
   cues[n-1]=-1;
   complete(id);
   syncLights(stage,id.equals("light1")?1:2);
   int count=(done("light1")?1:0)+(done("light2")?1:0);
   notice(p,"Свет "+count+" / 2 · "+(count==1?"Найди второй прожектор":"Спуск у западного края"));
   if(count==2)complete("lights");
  }else if(id.startsWith("mask")){
   if(done("masks")){notice(p,"Путь уже открыт");return;}
   int n=id.charAt(4)-'0';
   SnowDecor.play(stage,b.model,"select_"+(n+1));
   int previous=book.mask;
   book.mask=LightCue.mask(previous,n);book.setDirty();
   boolean correct=book.mask==previous+1;
   syncMasks(stage);
   notice(p,correct?"Маски "+book.mask+" / 3":book.mask==1?"Новая фраза · маска 1 / 3":"Сначала · сверь порядок с афишей");
   if(book.mask==3)complete("masks");
  }else switch(id){
   case "bill" -> p.sendSystemMessage(Component.literal("§eАфиша §f· Сначала звон колокола, потом луна, последним падает перо."));
   case "up","down" -> {if(SnowLift.use(p,id.equals("down")))SnowDecor.play(stage,at(30,3,60),id.equals("down")?"descend":"ascend");}
   case "rest" -> {if(allowed()){complete("rest");notice(p,"Короткий путь открыт · у кассы новая остановка");}}
   case "resume" -> {if(done("rest")&&allowed())travel(p,at(65,-18,38));else notice(p,"Сначала отметься в предсценье");}
   case "home" -> {if(done("rest"))travel(p,at(0,68,-2));else notice(p,"Сначала отметься в предсценье");}
   case "exit" -> {if(done("victory"))travel(p,at(0,68,-2));}
  }
  stage.playSound(null,b.pos,SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.BLOCKS,.84f,1f+book.mask*.12f);
 }
 private static final int[] cues={-1,-1};
 private static int trainTime;
 private static void stageCues(ServerLevel w){
  for(int n=1;n<=2;n++){
   int i=n-1,age=cues[i];
   if(age<0)continue;
   Button b=controls.get("light"+n);
   if(done(b.id)||!w.hasChunkAt(b.pos)){cues[i]=-1;continue;}
   if(age%10==0&&w.players().stream().noneMatch(p->p.isAlive()&&!p.isSpectator()&&b.pos.closerToCenterThan(p.position(),14))){
    w.setBlock(b.pos.above(),GRAY_CONCRETE.defaultBlockState(),18);cues[i]=-1;continue;
   }
   cues[i]=(age+1)%LightCue.cycle(n);
   int tick=LightCue.step(n,cues[i]);
   if(tick==LightCue.step(n,age)&&age!=0)continue;
   Block lamp=switch(tick){
    case 0->RED_TERRACOTTA;case 1->ORANGE_TERRACOTTA;
    case 2->OCHRE_FROGLIGHT;case 3->SEA_LANTERN;default->GRAY_CONCRETE;
   };
   w.setBlock(b.pos.above(),lamp.defaultBlockState(),18);
   if(tick!=4)w.playSound(null,b.pos,tick==3?SoundEvents.AMETHYST_BLOCK_CHIME:SoundEvents.NOTE_BLOCK_HAT.value(),
       SoundSource.BLOCKS,.74f,.68f+.22f*tick);
  }
 }
 private static void trap(ServerLevel w,long time){
  var q=at(69,3,57);
  int t=trainTime;trainTime=(trainTime+1)%108;
  if(!w.isLoaded(q)){trainTime=0;return;}
  if(t==0||t==26||t==61){
   for(int x:new int[]{65,71})for(int d:new int[]{54,60})w.setBlock(at(x,7,d),(t==0?REDSTONE_BLOCK:t==26?SHROOMLIGHT:REDSTONE_LAMP).defaultBlockState(),18);
   SnowDecor.play(w,at(68,3,56),t==0?"warning":t==26?"slide":"return");
   if(t==0)SnowDecor.play(w,at(65,3,60),"signal_flash");
   if(t==26)SnowDecor.play(w,at(72,6,56),"drop_return");
   if(t<61)w.playSound(null,q,SoundEvents.ANVIL_LAND,SoundSource.BLOCKS,.54f,t==0?1.6f:.7f);
  }
  if(t<26&&t%5==0)for(int z=-2;z<=2;z++)
   w.sendParticles(ParticleTypes.FLAME,q.getX()+.5,q.getY()+.15,q.getZ()+z+.5,1,.3,0,.1,0);
  if(t==38)for(ServerPlayer p:w.players())if(!p.isCreative()&&!p.isSpectator()&&p.isAlive()&&
    new AABB(q).inflate(1.45,.65,2.1).intersects(p.getBoundingBox())){boolean hit=p.hurt(w.damageSources().generic(),4);Theatre.LOG.info("SNOW TRAP contact={} actor={} tick={}",hit,p.getId(),t);}
 }
 static void tick(ServerLevel w){
  RoomFights.tick(w);SnowLift.tick(w);
  long time=w.getGameTime();boolean danger=false;
  for(ServerPlayer p:w.players()){
   if(!p.isAlive()||p.isSpectator()||p.isCreative())continue;
   var v=p.blockPosition();int x=v.getX()-BASE.getX(),d=BASE.getZ()-v.getZ(),y=v.getY();
   if(x<-18||x>126||d<0||d>99||y>69){last.remove(p.getUUID());continue;}
   if((y<=-37||p.fallDistance>5.2f)&&y<55){
    Room safe=last.get(p.getUUID());
    travel(p,safe==null?at(0,68,-2):safe.pos);continue;
   }
   if(d<15||y>56){
    if(d<=5 && Math.abs(x)<=5 && y==68 && last.put(p.getUUID(),rooms.get("box"))!=rooms.get("box")){
     SnowDecor.play(w,at(-4,68,2),"shutter_up");
    }
    continue;
   }
   if((y<39&&!done("jump")||y<21&&!done("lights")||y<9&&!done("masks")||
      y<-12&&x>55&&!done("guard")||y<-24&&x>84&&!allowed())){
     travel(p,!done("jump")?at(34,47,71):!done("lights")?at(41,31,34):!done("masks")?at(33,16,57):at(45,-18,57));
     continue;
   }
   if(Math.abs(y-3)<=2&&Math.abs(x-69)<12&&Math.abs(d-57)<7)danger=true;
   if(time%6!=0)continue;
   for(Room room:rooms.values()){
    var c=room.pos;
    if(Math.abs(y-c.getY())>1 || Math.abs(v.getX()-c.getX())>=room.rx||Math.abs(v.getZ()-c.getZ())>=room.rz)continue;
    if(last.put(p.getUUID(),room)!=room){
     switch(room.key){
      case "check" -> SnowDecor.play(w,at(11,47,55),"tighten");
      case "cut" -> SnowDecor.play(w,at(58,47,92),"unfurl");
      case "screen" -> SnowDecor.play(w,at(81,36,54),"unfurl");
      case "blind" -> SnowDecor.play(w,at(50,32,89),"locked_rattle");
      case "fake" -> SnowDecor.play(w,at(53,16,21),"draw_open");
      case "desk" -> SnowDecor.play(w,at(91,3,60),"lever_a_throw");
      case "booth" -> SnowDecor.play(w,at(97,3,78),"lever_b_throw");
      case "stageway" -> SnowDecor.play(w,at(103,-31,74),"part");
      case "step" -> {for(int a:new int[]{95,111})SnowDecor.play(w,at(a,-31,51),"cue_wave");}
     }
     if(room.key.equals("mirror"))for(int a:new int[]{29,37})SnowDecor.play(w,at(a,16,79),"light_warmup");
    }
    break;
   }
  }
  if(!groundwork.Integrated.freezes(w)){
   stageCues(w);
   if((brake==null||!brake.brake(trainTime,danger))&&(danger||trainTime!=0))trap(w,time);
  }
 }
}
