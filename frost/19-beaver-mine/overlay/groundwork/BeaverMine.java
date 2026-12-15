
package groundwork;

import java.util.*;
import java.util.random.RandomGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

final class BeaverMine {
 private static final int X=1600, Y=66, Z=-1614;
 private static final int[] LANES={-7,0,7};
 private static final int FRONT=6;
 private static final String DATA="frost_beaver_mine_v1";
 private static final UUID MINER=UUID.fromString("c87ef1b9-c79f-4773-8db6-31c8adaf8622");
 private static final UUID[] SPIDERS={UUID.fromString("340b99db-f05c-4c61-8f0c-def081fac094"),UUID.fromString("18c731ca-900a-4056-9cf5-11beee68e507")};
 private static final BlockPos NPC=p(3,0,4), SIGN=p(-3,0,3);
 private static final TicketType<ChunkPos> TICKET=TicketType.create("frost_beaver_mine",Comparator.comparingLong(ChunkPos::toLong),280);
 private static final SavedData.Factory<MineData> FACTORY=new SavedData.Factory<>(MineData::new,MineData::load);
 private boolean ready,attempt=true,tickets;
 private MineData current;
 private final Set<ChunkPos> chunks=new LinkedHashSet<>();
 private static final class MineData extends SavedData{
  BeaverRound round=BeaverRound.start(RandomGenerator.getDefault());
  boolean built,spidersSpawned,gateOpened;
  static MineData load(CompoundTag n,HolderLookup.Provider look){
   var d=new MineData();d.built=n.getBoolean("built");d.spidersSpawned=n.getBoolean("spiders");
   d.round=new BeaverRound(n.getIntArray("order"),n.hasUUID("winner")?n.getUUID("winner"):null,n.getInt("chosen"),n.getBoolean("claimed"));d.gateOpened=n.contains("opened")?n.getBoolean("opened"):d.round.chosen()>=0;
   return d;
  }
  @Override public CompoundTag save(CompoundTag n,HolderLookup.Provider look){
   n.putBoolean("built",built);n.putBoolean("opened",gateOpened);n.putBoolean("spiders",spidersSpawned);n.putIntArray("order",round.order());
   if(round.winner()!=null)n.putUUID("winner",round.winner());n.putInt("chosen",round.chosen());n.putBoolean("claimed",round.claimed());return n;
  }
 }
 BeaverMine(){
  NeoForge.EVENT_BUS.addListener(this::tick);
  NeoForge.EVENT_BUS.addListener(this::click);
  NeoForge.EVENT_BUS.addListener(this::talk);
  NeoForge.EVENT_BUS.addListener(this::breaking);
  NeoForge.EVENT_BUS.addListener(this::placing);
  NeoForge.EVENT_BUS.addListener(this::explosion);
  NeoForge.EVENT_BUS.addListener(this::piston);
 }
 private static BlockPos p(int x,int y,int z){return new BlockPos(X+x,Y+y,Z+z);}
 private static BlockPos panel(int r){return p(LANES[r]+2,1,1);}
 private static BlockPos chest(int r){return p(LANES[r],0,-14);}
 private static boolean protectedSite(BlockPos p){
  return p.getX()>=X-11&&p.getX()<=X+11&&p.getY()>=Y-3&&p.getY()<=Y+8&&p.getZ()>=Z-18&&p.getZ()<=Z+FRONT;
 }
 private static void set(Map<BlockPos,BlockState> m,int x,int y,int z,Block block){m.put(p(x,y,z),block.defaultBlockState());}
 private static Block rock(int x,int y,int z){
  int i=Math.floorMod(x*97+y*37+z*13,23);
  return i<2?Blocks.ANDESITE:i<5?Blocks.COBBLESTONE:i==5?Blocks.MOSSY_COBBLESTONE:Blocks.STONE;
 }
 private static boolean aisle(int x,int z){
  for(int n:LANES)if(Math.abs(x-n)<=(z<=-9?2:1))return true;
  return false;
 }
 private static Map<BlockPos,BlockState> make(){
  var m=new LinkedHashMap<BlockPos,BlockState>();
  for(int x=-11;x<=11;x++)for(int z=-18;z<=FRONT;z++){
   set(m,x,-1,z,rock(x,-1,z));set(m,x,-2,z,Blocks.STONE);set(m,x,-3,z,Blocks.STONE);
   if(z<=0)for(int y=0;y<=5;y++){
    boolean hollow=z<0&&z>=-15&&y<=3&&aisle(x,z);
    set(m,x,y,z,hollow?Blocks.AIR:rock(x,y,z));
   }else for(int y=0;y<=3;y++)set(m,x,y,z,Blocks.AIR);
   if(z<=0){
    int lip=6+(Math.abs(x)<=8&&z<=-2?1:0)+(Math.abs(x)<=5&&z<=-4&&z>=-13?1:0);
    for(int y=6;y<lip;y++)set(m,x,y,z,rock(x,y,z));
    set(m,x,lip,z,(Math.floorMod(x+z,9)>0)?Blocks.SNOW_BLOCK:rock(x,lip,z));
   }
  }
  // Facing south: spruce frames with lamps and three visible rails.
  for(int r=0;r<3;r++){
   int c=LANES[r];for(int z=-13;z<=5;z++){
    if(z==0)continue;
    m.put(p(c,0,z),Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE,RailShape.NORTH_SOUTH));
   }
   for(int dx:new int[]{-2,2})for(int y=0;y<=4;y++)set(m,c+dx,y,0,Blocks.STRIPPED_SPRUCE_LOG);
   for(int dx=-2;dx<=2;dx++)set(m,c+dx,4,0,Blocks.SPRUCE_PLANKS);
   set(m,c,4,1,Blocks.SPRUCE_PLANKS);
   m.put(p(c,3,1),Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
   m.put(p(c+1,2,1),(r==0?Blocks.LIME_STAINED_GLASS:r==1?Blocks.LIGHT_BLUE_STAINED_GLASS:Blocks.PURPLE_STAINED_GLASS).defaultBlockState());
   set(m,c+1,1,1,Blocks.SPRUCE_PLANKS);

   set(m,c+2,0,1,Blocks.SPRUCE_PLANKS);
   set(m,c-1,2,-7,Blocks.TORCH);
   set(m,c+1,2,-11,Blocks.TORCH);
   set(m,c-1,1,-7,Blocks.COBBLESTONE_WALL);
   set(m,c+1,1,-11,Blocks.COBBLESTONE_WALL);
   m.put(chest(r),Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,Direction.SOUTH));
  }
  set(m,-3,-1,3,Blocks.SPRUCE_PLANKS);set(m,-3,0,3,Blocks.SPRUCE_SIGN);
  set(m,3,2,4,Blocks.LIGHT);set(m,5,0,5,Blocks.STRIPPED_SPRUCE_LOG);
  for(int x:new int[]{-10,10}){set(m,x,0,5,Blocks.STRIPPED_SPRUCE_LOG);set(m,x,1,5,Blocks.LANTERN);}
  return m;
 }
 private static boolean terrain(BlockState s){
  if(s.isAir()||s.getBlock() instanceof LeavesBlock||s.getBlock() instanceof BushBlock||s.getBlock() instanceof RotatedPillarBlock)return true;
  var b=s.getBlock();
  return b==Blocks.SNOW||b==Blocks.SNOW_BLOCK||b==Blocks.GRASS_BLOCK||b==Blocks.DIRT||b==Blocks.PODZOL||b==Blocks.COARSE_DIRT||
   b==Blocks.STONE||b==Blocks.MOSSY_COBBLESTONE||b==Blocks.ANDESITE||b==Blocks.GRANITE||b==Blocks.DIORITE||b==Blocks.GRAVEL||b==Blocks.SAND||
   b==Blocks.ICE||b==Blocks.PACKED_ICE||b==Blocks.FERN||b==Blocks.SHORT_GRASS;
 }
 private void tick(ServerTickEvent.Post event){
  var l=event.getServer().overworld();
  if(ready){playScene(l);if(l.getGameTime()%5==0)access(l);return;}
  if(!attempt||l.getGameTime()%10!=0)return;
  if(l.getSeed()!=20270101L||l.getWorldBorder().getSize()!=1700||!java.nio.file.Files.isRegularFile(event.getServer().getWorldPath(LevelResource.ROOT).resolve("lucky-sites.tsv"))){
   attempt=false;System.err.println("FROST BEAVER skipped: not the Deep Winter map");return;
  }
  if(!tickets){
   for(int x=(X-11)>>4;x<=(X+11)>>4;x++)for(int z=(Z-18)>>4;z<=(Z+FRONT)>>4;z++){
    var chunk=new ChunkPos(x,z);chunks.add(chunk);l.getChunkSource().addRegionTicket(TICKET,chunk,2,chunk);
   }
   tickets=true;
  }
  if(chunks.stream().anyMatch(c->!l.areEntitiesLoaded(c.toLong())))return;
  var d=l.getDataStorage().computeIfAbsent(FACTORY,DATA);
  if(!d.built){
   var map=make();
   for(var e:map.entrySet()){
    var pos=e.getKey();var prev=l.getBlockState(pos);
    if(Groundwork.protects(l,pos)||l.getBlockEntity(pos)!=null||(!prev.equals(e.getValue())&&!terrain(prev))){
     attempt=false;System.err.println("FROST BEAVER mine obstructed at "+pos+": "+prev);return;
    }
   }
   map.forEach((pos,b)->l.setBlock(pos,b,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE));
   if(l.getBlockEntity(SIGN) instanceof SignBlockEntity sign){
    var t=sign.getFrontText().setMessage(0,Component.literal("Шахта бобра")).setMessage(1,Component.literal("Один выбор на мир")).setMessage(2,Component.literal("Поговори")).setMessage(3,Component.literal("с бобром у вагонетки"));
    sign.setText(t,true);sign.setChanged();
   }
   d.built=true;d.setDirty();l.getDataStorage().save();
  }
  if(d.gateOpened&&d.round.chosen()>=0)open(l,d.round.chosen(),false);
  var e=l.getEntity(MINER);
  if(e==null){
   var b=BeaverMiner.TYPE.get().create(l);
   if(b==null){attempt=false;return;}
   b.setUUID(MINER);b.setCustomName(Component.literal("Бобёр-шахтёр"));b.moveTo(X+3.45,Y,Z+4.4,0,0);
   if(!l.addFreshEntity(b)){attempt=false;return;}
  }else if(!(e instanceof BeaverMiner)){attempt=false;return;}
  prop(l,CART,0,HOME_X,Y,HOME_Z);if(d.round.chosen()<0||!d.gateOpened)prop(l,CHARGE,1,CRATE_X,Y+1,CRATE_Z);else hideCharge(l); current=d; ready=true;
  System.out.printf("FROST BEAVER READY npc=%s gates=3 chosen=%d%n",NPC,d.round.chosen());
 }
 private void access(ServerLevel l){
  var d=current;
  for(var player:l.players()){
   if(player.isSpectator()||player.isCreative())continue;
   var pos=player.blockPosition();int x=pos.getX()-X,z=pos.getZ()-Z,y=pos.getY()-Y;
   if(z>0||z< -16||Math.abs(x)>11||y<0||y>3)continue;
   int route=-1;for(int r=0;r<3;r++)if(Math.abs(x-LANES[r])<=2){route=r;break;}
   if(route<0||!d.gateOpened||!d.round.owns(player.getUUID(),route)){
    player.teleportTo(X+.5,Y,Z+2.55);
    player.displayClientMessage(Component.literal("Бобёр: ход только для того, кто открыл штольню."),true);
   }else if(z<=-7&&!d.spidersSpawned&&d.round.outcome(route)==BeaverRound.Outcome.SPIDERS){
    var first=spawnSpider(l,route,0); var second=spawnSpider(l,route,1);
    if(first&&second){d.spidersSpawned=true;d.setDirty();l.getDataStorage().save();}
   }
  }
 }
 private static boolean spawnSpider(ServerLevel l,int route,int i){
  if(l.getEntity(SPIDERS[i])!=null)return true;
  var spider=EntityType.CAVE_SPIDER.create(l);if(spider==null)return false;
  spider.setUUID(SPIDERS[i]);spider.setPersistenceRequired();spider.moveTo(X+LANES[route]+(i==0?-1.03:1.55),Y,Z-11-i*2.15,0,0);
  return l.addFreshEntity(spider);
 }
 private static void open(ServerLevel l,int route,boolean fx){
  int c=LANES[route];
  for(int dx=-1;dx<=1;dx++)for(int y=0;y<=3;y++){
   var pos=p(c+dx,y,0);var to=dx==0&&y==0?Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE,RailShape.NORTH_SOUTH):Blocks.AIR.defaultBlockState();
   if(!l.getBlockState(pos).equals(to))l.setBlock(pos,to,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
  }
  if(fx){
   l.playSound(null,p(c,1,0),SoundEvents.GENERIC_EXPLODE.value(),SoundSource.BLOCKS,.58f,.78f);
   l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,X+c+.5,Y+1.6,Z+.65,24,.75,.9,.20,.035);
  }
 }
 private static boolean here(ServerLevel l){return l.dimension().equals(ServerLevel.OVERWORLD);}
 private static void tell(ServerPlayer p,String s){p.displayClientMessage(Component.literal(s),true);}
 private static boolean eligible(ServerPlayer p){return !p.isCreative()&&!p.isSpectator()&&p.isAlive();}

 private static final UUID CART=UUID.fromString("0665a372-02ca-4fdc-bccd-1e0297a49af0");
 private static final UUID CHARGE=UUID.fromString("65bb2a59-2c2d-497c-98d9-03bac0b92330");
 private static final double HOME_X=X+3.45,HOME_Z=Z+4.4;
 private static final double CRATE_X=X+5.50,CRATE_Z=Z+5.50;
 private long sceneAt=-1;
 private BeaverProp prop(ServerLevel l,UUID id,int form,double x,double y,double z){
  var old=l.getEntity(id);
  if(old instanceof BeaverProp b){b.form(form);b.moveTo(x,y,z,0,0);return b;}
  if(old!=null)return null;
  var b=BeaverProp.TYPE.get().create(l);if(b==null)return null;
  b.setUUID(id);b.form(form);b.moveTo(x,y,z,0,0);
  return l.addFreshEntity(b)?b:null;
 }
 private void hideCharge(ServerLevel l){
  if(l.getEntity(CHARGE) instanceof BeaverProp b)b.discard();
 }
 private boolean select(ServerPlayer player,int gate,BeaverMiner miner){
  if(!ready||!eligible(player)||!here(player.serverLevel())||miner.isRemoved()
    ||!MINER.equals(miner.getUUID())||player.distanceToSqr(miner)>36)return false;
  var l=player.serverLevel();var d=current;
  if(!d.round.choose(player.getUUID(),gate)){
   tell(player,"Бобёр: кто-то уже выбрал. Больше связок нет.");player.closeContainer();return false;
  }
  d.gateOpened=false;d.setDirty();l.getDataStorage().save();
  sceneAt=l.getGameTime();
  player.closeContainer();
  tell(player,"Бобёр: смотри за фонарём. Сейчас открою твою штольню.");
  if(Boolean.getBoolean("frost.previewTrace"))System.out.println("FROST BEAVER CHOSEN "+gate+" scene=true");
  return true;
 }
 private static float facing(double dx,double dz){return(float)Math.toDegrees(Math.atan2(-dx,dz));}
 private void hold(BeaverMiner b,int phase,double x,double z,float yaw){
  b.phase(phase);b.stagePose(x,Y,z,yaw);
 }
 private void move(BeaverMiner b,int phase,int t,int lo,int hi,double x1,double z1,double x2,double z2){
  double k=trackProgress(t-lo,hi-lo);
  hold(b,phase,x1+(x2-x1)*k,z1+(z2-z1)*k,facing(x2-x1,z2-z1));
 }
 // Short acceleration/deceleration ramps retain every scheduled phase boundary, with flat speed in between.
 static double trackProgress(int elapsed,int duration){
  double ramp=Math.min(5,duration*.20),t=Math.clamp((double)elapsed,0,duration);
  double length=duration-ramp;
  if(t<ramp)return .5*t*t/ramp/length;
  if(t>duration-ramp){double remaining=duration-t;return 1-.5*remaining*remaining/ramp/length;}
  return (t-.5*ramp)/length;
 }
 private void playScene(ServerLevel l){
  if(!(l.getEntity(MINER) instanceof BeaverMiner b))return;
  var d=current;
  if(sceneAt<0){
   if(d.round.chosen()>=0&&!d.gateOpened)sceneAt=l.getGameTime();else return;
  }
  int t=(int)Math.min(1000,l.getGameTime()-sceneAt),route=d.round.chosen();
  if(route<0){sceneAt=-1;return;}
  // The barricade ends at Z+1. Anchor the decorative bundle in the first open
  // rail cell, with enough clearance for the whole model. Keep the same reach.
  double gx=X+LANES[route]+.5,chargeX=gx+.18,chargeZ=p(LANES[route],0,1).getZ()+.36;
  double approach=chargeZ+.91,hideX=gx,hideZ=Z+5.75;
  if(t<18)hold(b,1,HOME_X,HOME_Z,0);
  else if(t<43)move(b,2,t,18,43,HOME_X,HOME_Z,CRATE_X-.4,CRATE_Z-.8);
  else if(t<58){hold(b,3,CRATE_X-.4,CRATE_Z-.8,0);}
  else if(t<66){hideCharge(l);hold(b,4,CRATE_X-.4,CRATE_Z-.8,facing(gx-CRATE_X,approach-CRATE_Z));}
  else if(t<123)move(b,5,t,66,123,CRATE_X-.4,CRATE_Z-.8,gx,approach);
  else if(t<139)hold(b,6,gx,approach,180);
  else if(t<151){
   hold(b,7,gx,approach,180);
   prop(l,CHARGE,1,chargeX,Y+.03,chargeZ);
   if(t==139)l.playSound(null,p(LANES[route],0,1),SoundEvents.TNT_PRIMED,SoundSource.BLOCKS,.38f,1.16f);
  }else if(t<172)move(b,8,t,151,172,gx,approach,hideX,hideZ);
  else if(t<196)hold(b,9,hideX,hideZ,0); // Keep the gate behind the beaver.
  else if(t<245)move(b,10,t,196,245,hideX,hideZ,HOME_X,HOME_Z);
  else if(t<264)hold(b,11,HOME_X,HOME_Z,0);
  else {hold(b,0,HOME_X,HOME_Z,0);sceneAt=-1;}
  if(t>=145&&t<182&&t%3==0){
   l.sendParticles(ParticleTypes.SMOKE,chargeX,Y+.51,chargeZ,3,.06,.12,.06,.018);
   l.sendParticles(ParticleTypes.FLAME,chargeX,Y+.48,chargeZ,1,.04,.05,.04,.01);
  }
  if(t>=182&&!d.gateOpened){
   hideCharge(l);open(l,route,true);d.gateOpened=true;d.setDirty();l.getDataStorage().save();
   if(Boolean.getBoolean("frost.previewTrace"))System.out.println("FROST BEAVER SCENE OPEN "+route);
  }
 }


 private void click(PlayerInteractEvent.RightClickBlock e){
  if(!ready||!(e.getEntity() instanceof ServerPlayer player)||!here(player.serverLevel())||!protectedSite(e.getPos()))return;
  int loot=-1;for(int i=0;i<3;i++)if(chest(i).equals(e.getPos()))loot=i;
  if(loot<0)return;
  e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
  if(e.getHand()!=InteractionHand.MAIN_HAND||!eligible(player))return;
  var l=player.serverLevel();var d=current;
  if(!d.gateOpened||!d.round.owns(player.getUUID(),loot)||d.round.claimed()){
   tell(player,"Тайник уже пуст или открыт не тобой.");return;
  }
  if(d.round.outcome(loot)==BeaverRound.Outcome.SPIDERS&&(!d.spidersSpawned||Arrays.stream(SPIDERS).anyMatch(id->{var ent=l.getEntity(id);return ent!=null&&ent.isAlive();}))){
   tell(player,"Сначала разберись с пещерными пауками.");return;
  }
  var rewards=items(l,d.round.outcome(loot));
  if(player.getInventory().items.stream().filter(ItemStack::isEmpty).count()<rewards.size()){tell(player,"Освободи "+rewards.size()+" ячейки в инвентаре.");return;}
  if(!d.round.claim(player.getUUID(),loot))return;
  d.setDirty();l.getDataStorage().save();
  for(var stack:rewards)player.getInventory().add(stack);
  l.playSound(null,chest(loot),SoundEvents.CHEST_OPEN,SoundSource.BLOCKS,.85f,.85f);
  tell(player,"Тайник открыт.");
  if(Boolean.getBoolean("frost.previewTrace"))System.out.println("FROST BEAVER CLAIMED "+d.round.outcome(loot));
 }

 private static List<ItemStack> items(ServerLevel l,BeaverRound.Outcome out){
  return switch(out){
   case VEIN -> {
    var pick=new ItemStack(Items.DIAMOND_PICKAXE);
    pick.set(DataComponents.CUSTOM_NAME,Component.literal("Зуб бобра").withStyle(ChatFormatting.GOLD));
    var ench=l.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
    pick.enchant(ench.getHolderOrThrow(Enchantments.EFFICIENCY),6);pick.enchant(ench.getHolderOrThrow(Enchantments.UNBREAKING),3);yield List.of(pick);
   }
   case SPIDERS -> List.of(Integrated.coin(2),new ItemStack(Items.DIAMOND,4),new ItemStack(Items.NAME_TAG));
   case EMPTY -> {
    var paper=new ItemStack(Items.PAPER);paper.set(DataComponents.CUSTOM_NAME,Component.literal("Рельсы были. Остальное додумал ты."));
    yield List.of(new ItemStack(Items.STICK),paper);
   }
  };
 }

 private void talk(PlayerInteractEvent.EntityInteract e){
  if(!ready||!(e.getTarget() instanceof BeaverMiner miner)||!(e.getEntity() instanceof ServerPlayer player))return;
  e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
  if(e.getHand()!=InteractionHand.MAIN_HAND)return;
  if(current.round.winner()!=null){tell(player,"Бобёр: единственную связку уже использовали.");return;}
  if(!eligible(player)){tell(player,"Выбор доступен в выживании.");return;}
  miner.showMap();
  player.openMenu(new net.minecraft.world.SimpleMenuProvider((id,inv,p)->new BeaverMenu(id,route->select(player,route,miner)),Component.literal("Бобёр-шахтёр")));
 }

 private void breaking(BlockEvent.BreakEvent e){
  if(ready&&e.getLevel() instanceof ServerLevel l&&here(l)&&protectedSite(e.getPos()))e.setCanceled(true);
 }
 private void placing(BlockEvent.EntityPlaceEvent e){
  if(ready&&e.getLevel() instanceof ServerLevel l&&here(l)&&protectedSite(e.getPos()))e.setCanceled(true);
 }
 private void explosion(ExplosionEvent.Detonate e){
  if(ready&&e.getLevel() instanceof ServerLevel l&&here(l))e.getAffectedBlocks().removeIf(BeaverMine::protectedSite);
 }
 private void piston(PistonEvent.Pre e){
  if(!ready||!(e.getLevel() instanceof ServerLevel l)||!here(l))return;
  if(protectedSite(e.getPos())||protectedSite(e.getPos().relative(e.getDirection()))){e.setCanceled(true);return;}
  var s=e.getStructureHelper();
  if(s!=null&&s.resolve()&&(s.getToDestroy().stream().anyMatch(BeaverMine::protectedSite)
    ||s.getToPush().stream().anyMatch(p->protectedSite(p)||protectedSite(p.relative(s.getPushDirection())))))e.setCanceled(true);
 }
}
