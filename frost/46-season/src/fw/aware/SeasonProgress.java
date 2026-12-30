package fw.aware;

import northatlas.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.scores.ScoreHolder;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.brewing.*;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

/** All point sources are attested on the main server thread. No client "give points" payload. */
final class SeasonProgress {
    static final String INVALID="fwNoSeasonKill";
    static final String[] KEYS=new String[SeasonRates.SIZE];
    static void init(){
        SeasonScroll.init();
        NeoForge.EVENT_BUS.register(SeasonProgress.class);
    }
    static boolean active(ServerPlayer p){return p!=null&&p.connection!=null&&p.getServer()!=null&&p.getServer().isSameThread()&&AtlasPoints.canUse(p);}
    static String[] keys(){
        if(KEYS[40]==null){
            for(int i=0;i<KEYS.length;i++){
                if(Chapters.added(i))KEYS[i]=Chapters.key(i);
                else if(Stealth.managed(i))KEYS[i]=Stealth.paidKey(i);
                else if(Arcana.magic(i))KEYS[i]=Arcana.at(i).key();
            }
        }
        return KEYS;
    }
    static int[] ranks(ServerPlayer p){
        int[] a=Codex.read(p);
        for(int i=9;i<=27;i++)a[i]=Melee.rank(p,i);
        for(int i=76;i<=90;i++)a[i]=Stealth.paid(p,i);
        for(var b:Chapters.books)for(var n:b.nodes())if(!n.base())a[n.id()]=Chapters.owned(p,n.id());
        return a;
    }
    static boolean canStudy(ServerPlayer p,int id){
        if(!active(p)||!Chapters.root(id)&&!Chapters.added(id))return false;
        int[] a=ranks(p);var row=SeasonRates.get(id);
        return row!=null&&SeasonPlan.blocked(a,id)==0&&row.allowed(a,a[id]+1);
    }
    static void prepare(ServerPlayer p){
        if(!Season.data(p).getBoolean("v1")){
            Season.apply(p,ranks(p),keys(),true);
            syncHistory(p);
        }
    }
    static boolean done(ServerPlayer p,String id){
        var a=p.getServer().getAdvancements().get(ResourceLocation.fromNamespaceAndPath("snowroot","forest/"+id));
        return a!=null&&p.getAdvancements().getOrStartProgress(a).isDone();
    }
    static void put(ServerPlayer p,CompoundTag n,String key,int x){
        if(n.getInt(key)==x)return;
        n.putInt(key,x);Season.dirty(p);
    }
    static void bit(ServerPlayer p,CompoundTag n,String key,int flag){put(p,n,key,n.getInt(key)|flag);}
    static void syncHistory(ServerPlayer p){
        var n=Season.data(p);
        int wins=fw.trials.SeasonWins.victories(p.serverLevel(),p.getUUID());
        var vault=NightVault.of(p.serverLevel()).data.getCompound("hero."+p.getUUID());
        for(int i=0;i<4;i++)if(vault.contains("victory."+i))wins|=1<<i;
        if(done(p,"mistress"))wins|=8;
        if(vault.getInt("mistressClears")>=2)wins|=136;
        bit(p,n,"first",wins&15);bit(p,n,"second",wins>>4&15);
        if(done(p,"memory"))bit(p,n,"hidden",1);
        var honors=p.getPersistentData().getCompound("frosthonors:personal");int total=0;
        for(var goal:fw.honors.Goal.ALL)if(Math.max(honors.getInt(goal.saveKey(false)),honors.getInt(goal.saveKey(true)))>=goal.max)total++;
        if(total>n.getInt("honors"))put(p,n,"honors",Math.min(total,30));
        if(n.getInt("first")==15&&!n.getBoolean("great"))SeasonScroll.deliver(p,n);
    }
    static void visit(ServerPlayer p,CompoundTag n){
        if(p.onGround()&&!p.isPassenger()&&!p.isFallFlying()&&n.getInt("sites")!=255){
            for(int i=0;i<Season.SITES.length;i++){
                var site=Season.SITES[i];
                if((n.getInt("sites")&(1<<i))!=0||!site.near(p.getX(),p.getZ())||Math.abs(p.getY()-site.y())>16)continue;
                int h=p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.getBlockX(),p.getBlockZ());
                if(p.getY()+3<h)continue;
                bit(p,n,"sites",1<<i);
                SurveyRoute.arrived(p,n.getInt("sites"));
                p.displayClientMessage(net.minecraft.network.chat.Component.literal("§6✦ §f"+site.name()),true);
            }
        }
        double x=p.getX()-2095.5,z=p.getZ()+2826.5;
        if((n.getInt("hidden")&2)==0&&x*x+z*z<=36&&Math.abs(p.getY()-104)<=4){
            var b=p.getScoreboard();var obj=b.getObjective("llglass");
            if(obj!=null){
                var val=b.getPlayerScoreInfo(ScoreHolder.forNameOnly("drain"),obj);
                if(val!=null&&val.value()==1)bit(p,n,"hidden",2);
            }
        }
    }
    @SubscribeEvent public static void join(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&active(p))prepare(p);
    }
    @SubscribeEvent public static void update(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p.tickCount%10!=0||!active(p))return;
        prepare(p);var n=Season.data(p);
        visit(p,n);kinetics(p,n);
        if(p.tickCount%40==0)syncHistory(p);
        Season.notifyChanges(p);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void first(FinalizeSpawnEvent e){
        var t=e.getSpawnType();
        if(MobSpawnType.isSpawner(t)||e.getSpawner()!=null||switch(t){
            case MOB_SUMMONED,SPAWN_EGG,COMMAND,DISPENSER,BREEDING,CONVERSION,BUCKET->true;
            default->false;
        })e.getEntity().getPersistentData().putBoolean(INVALID,true);
    }
    // Read the same column interval map as Snowroot. The sentinel alone also covers the
    // surface forest above the dungeon. Never award underground credit up there.
    private record Forest(int x,int z,short[] columns){
        static final int WIDTH=560,DEPTH=544;
        static Forest read(ServerLevel l){
            var rm=l.getServer().getResourceManager();
            try(var origin=rm.openAsReader(ResourceLocation.fromNamespaceAndPath("snowroot","site.txt"));
                var in=new java.io.DataInputStream(new java.io.BufferedInputStream(rm.open(ResourceLocation.fromNamespaceAndPath("snowroot","bounds.bin"))))){
                var a=origin.readLine().split("[|]");
                short[] columns=new short[WIDTH*DEPTH*2];
                for(int i=0;i<columns.length;i++)columns[i]=in.readShort();
                if(in.read()!=-1)throw new java.io.IOException("Unexpected bounds length");
                return new Forest(Integer.parseInt(a[0]),Integer.parseInt(a[2]),columns);
            }catch(java.io.IOException|RuntimeException ex){
                com.mojang.logging.LogUtils.getLogger().warn("Snowroot site data unavailable for seasonal combat goals",ex);
                return new Forest(0,0,null);
            }
        }
        boolean contains(BlockPos p){
            int a=p.getX()-x+256,b=p.getZ()-z+288;
            if(columns==null||a<0||a>=WIDTH||b<0||b>=DEPTH)return false;
            int k=2*(b*WIDTH+a);
            return p.getY()>=columns[k]&&p.getY()<=columns[k+1];
        }
    }
    private static final Map<net.minecraft.server.MinecraftServer,Forest> FORESTS=new WeakHashMap<>();
    static boolean white(ServerLevel l,BlockPos pos){
        var q=new BlockPos(pos.getX()&-16,-64,pos.getZ()&-16);
        return l.hasChunkAt(q)&&BuiltInRegistries.BLOCK.getKey(l.getBlockState(q).getBlock()).toString().equals("snowroot:sentinel")
            &&FORESTS.computeIfAbsent(l.getServer(),ignored->Forest.read(l)).contains(pos);
    }
    // These patrols and stage enemies run their own AI and register as MISC.
    // Count only actors from their own site. The boss puppets, props, decoys and pets
    // are not sources. White Forest's two real minibosses are legitimate opponents.
    static int encounter(ResourceLocation type){
        return switch(type.getNamespace()){
            case "frostlynxlab"->switch(type.getPath()){
                case "moth","toad","watchman","snow_hound","ice"->0;default->-2;};
            case "frosttheatre"->switch(type.getPath()){
                case "ragling_trial","prompter_trial","threader_trial","curtain_trial"->1;default->-2;};
            case "fwnocturne"->switch(type.getPath()){
                case "ink","bird","prism","pot","snap"->2;default->-2;};
            case "rimewild"->switch(type.getPath()){
                case "inverse","windfall","rustle","hushbell","snowowl","spinner","pupil","whitehart"->3;default->-2;};
            case "frostlynx","frostwitchvisual","frosteye"->-2;
            default->-1;
        };
    }
    static boolean battle(ServerPlayer p,Mob mob){
        if(!active(p)||mob.level()!=p.level()||mob.distanceToSqr(p)>128*128||mob.isNoAi()||mob.isInvulnerable()
            ||mob instanceof OwnableEntity||p.isAlliedTo(mob)||mob.isPassenger()&&mob.getVehicle() instanceof net.minecraft.world.entity.vehicle.Boat)return false;
        var d=mob.getPersistentData();
        if(d.getBoolean(INVALID)||d.contains(WinterTrials.TRIAL)||d.contains("fwSeasonKill"))return false;
        var type=BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        int area=encounter(type);
        if(area==-2||mob.getTags().contains("fw_summon"))return false;
        boolean dungeon=area>=0&&(area==3?white(p.serverLevel(),mob.blockPosition()):
            fw.trials.SeasonWins.inside(p.serverLevel(),mob.blockPosition(),area));
        if(area>=0&&!dungeon)return false;
        if(!dungeon&&!(mob instanceof Enemy||mob.getType().getCategory()==MobCategory.MONSTER))return false;
        var n=Season.data(p);
        if((n.getInt("combat")&31)==31)return false;
        // Outside a dungeon, admit up to four direct kills near the same spot within 90 s.
        // Persist a bounded ring so a reconnect cannot reset it. The limit follows the corpse, not the player.
        if(!dungeon&&!spread(n,mob.blockPosition(),p.level().getGameTime()))return false;
        d.putBoolean("fwSeasonKill",true);
        addKill(p,n,type.toString(),dungeon);return true;
    }
    static boolean spread(CompoundTag n,BlockPos pos,long now){
        long[] ring=n.getLongArray("recentKills");if(ring.length!=64)ring=new long[64];
        int close=0;
        for(int j=0;j<ring.length;j+=2){
            if(ring[j+1]==0||now>=ring[j+1]||ring[j+1]-now>1800)continue;
            if(BlockPos.of(ring[j]).distSqr(pos)<64&&++close>=4)return false;
        }
        int i=n.getInt("lastKill")&31;
        ring[i*2]=pos.asLong();ring[i*2+1]=now+1800;
        n.putLongArray("recentKills",ring);n.putInt("lastKill",(i+1)&31);return true;
    }
    static void addKill(ServerPlayer p,CompoundTag n,String type,boolean dungeon){
        int k=Math.min(100,n.getInt("kills")+1);put(p,n,"kills",k);
        if(k>=15)bit(p,n,"combat",1);
        if(k>=50)bit(p,n,"combat",2);
        if(k>=100)bit(p,n,"combat",4);
        if(unique(p,n,"types",type,10))bit(p,n,"combat",8);
        if(dungeon){int v=Math.min(25,n.getInt("deep")+1);put(p,n,"deep",v);if(v>=25)bit(p,n,"combat",16);}
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void kill(LivingDeathEvent e){
        if(e.getEntity() instanceof Mob mob&&e.getSource().getEntity() instanceof ServerPlayer p)battle(p,mob);
    }
    static boolean unique(ServerPlayer p,CompoundTag n,String key,String item,int max){
        var u=n.getCompound(key);
        if(u.size()<max&&!u.contains(item)){u.putBoolean(item,true);n.put(key,u);Season.dirty(p);}
        return u.size()>=max;
    }
    static void potion(ServerPlayer p,String id){
        if(!active(p))return;
        var n=Season.data(p);
        if(unique(p,n,"potions",id,5))bit(p,n,"craft",1);
    }
    static void brew(ServerPlayer p,int i,int second){
        if(i>=0&&i<8)potion(p,"frosteye:"+i);
        if(second>=0&&second<8)potion(p,"frosteye:"+second);
    }
    static void food(ServerPlayer p,ItemStack s){
        if(!active(p)||s.isEmpty()||!s.has(DataComponents.FOOD))return;
        var n=Season.data(p);
        if(unique(p,n,"foods",BuiltInRegistries.ITEM.getKey(s.getItem()).toString(),5))bit(p,n,"craft",8);
    }
    @SubscribeEvent public static void craft(PlayerEvent.ItemCraftedEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!active(p))return;
        var s=e.getCrafting();if(s.isEmpty())return;
        food(p,s);var n=Season.data(p);
        int b=s.is(Items.IRON_HELMET)?1:s.is(Items.IRON_CHESTPLATE)?2:s.is(Items.IRON_LEGGINGS)?4:s.is(Items.IRON_BOOTS)?8:0;
        if(b!=0&&!s.isDamaged()){
            bit(p,n,"armor",b);
            if(n.getInt("armor")==15)bit(p,n,"craft",2);
        }
        var id=BuiltInRegistries.ITEM.getKey(s.getItem());
        if(id.getNamespace().equals("create")&&s.getItem() instanceof BlockItem&&(n.getInt("craft")&16)==0){
            var pieces=n.getCompound("parts");pieces.putBoolean(id.toString(),true);n.put("parts",pieces);Season.dirty(p);
        }
    }
    @SubscribeEvent public static void smelt(PlayerEvent.ItemSmeltedEvent e){
        if(e.getEntity() instanceof ServerPlayer p)food(p,e.getSmelting());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void ore(BlockDropsEvent e){
        if(!(e.getBreaker() instanceof ServerPlayer p)||!active(p)||!(e.getState().is(Blocks.DIAMOND_ORE)||e.getState().is(Blocks.DEEPSLATE_DIAMOND_ORE)))return;
        if(e.getDrops().stream().anyMatch(d->d.getItem().is(Items.DIAMOND)))bit(p,Season.data(p),"craft",4);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void place(BlockEvent.EntityPlaceEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!active(p))return;
        var id=BuiltInRegistries.ITEM.getKey(e.getPlacedBlock().getBlock().asItem());
        if(!id.getNamespace().equals("create"))return;
        var n=Season.data(p);
        if((n.getInt("craft")&16)!=0||!n.getCompound("parts").getBoolean(id.toString()))return;
        var placed=n.getCompound("placed");
        if(placed.size()>=16)placed.remove(placed.getAllKeys().iterator().next());
        placed.putString(Long.toString(e.getPos().asLong()),id.toString());n.put("placed",placed);Season.dirty(p);
    }
    static void kinetics(ServerPlayer p,CompoundTag n){
        if(!n.contains("placed")||(n.getInt("craft")&16)!=0)return;
        var q=n.getCompound("placed");
        for(String s:List.copyOf(q.getAllKeys())){
            BlockPos pos;
            try{pos=BlockPos.of(Long.parseLong(s));}catch(NumberFormatException ex){q.remove(s);continue;}
            if(!p.blockPosition().closerThan(pos,32)||!p.level().hasChunkAt(pos))continue;
            if(!(p.level().getBlockEntity(pos) instanceof KineticBlockEntity k)||!q.getString(s).equals(BuiltInRegistries.ITEM.getKey(k.getBlockState().getBlock().asItem()).toString())){
                q.remove(s);Season.dirty(p);continue;
            }
            if(Math.abs(k.getSpeed())>.001f){
                n.remove("placed");n.remove("parts");bit(p,n,"craft",16);return;
            }
        }
    }
}
