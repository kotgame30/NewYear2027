package fw.honors;

import java.util.*;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import fw.wardrobe.Clothes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.stats.StatType;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.level.storage.LevelResource;
import java.nio.file.Files;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import northatlas.Sites;
import weather2.ServerTickHandler;
import weather2.weathersystem.storm.WeatherObjectParticleStorm;
import static fw.honors.Goal.*;

/** Server only. Store personal bests in the player's save. No world-global scores or rewards. */
public final class Ledger {
    public static final String KEY="frosthonors:personal";
    private static final String K="kitchen_parts",T="tool_parts",D="dish_parts";
    private static final int VALID_NPCS=Arrays.stream(Sites.values()).mapToInt(Sites::bit).reduce(0,(a,b)->a|b);
    private static final Map<ServerPlayer,Watch> watches=new WeakHashMap<>();
    private static final EquipmentSlot[] BODY={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
    private static final class Watch {
        long stormId=Long.MIN_VALUE;
        boolean silent=true;
        final boolean ordinary;
        Watch(ServerPlayer p){
            var root=p.server.getWorldPath(LevelResource.ROOT);
            ordinary=Files.notExists(root.resolve("lucky-sites.tsv"))
                && Files.notExists(root.resolve("lucky-integrated.nbt"))
                && groundwork.QuestBridge.transferring(p);
        }
    }
    // Lazy initialization after NeoForge registries are ready.
    private static final class ListOf {
        static final Item THERMOMETER=item("cold_sweat:thermometer");
        static final Item ATLAS=item("frostwar:northern_atlas");
        static final ResourceLocation BIOMES=ResourceLocation.parse("minecraft:adventure/adventuring_time");
        static final List<Item> FURNITURE=BuiltInRegistries.ITEM.stream()
            .filter(i->{
                var name=BuiltInRegistries.ITEM.getKey(i);
                return name.getNamespace().equals("another_furniture")&&i instanceof BlockItem
                    &&!name.getPath().equals("stone_tombstone")&&!name.getPath().equals("furniture_hammer");
            }).toList();
        static final List<EntityType<?>> ENEMIES=BuiltInRegistries.ENTITY_TYPE.stream()
            .filter(type->type.getCategory()==MobCategory.MONSTER).toList();
        static final Item[] KITCHEN=items(KITCHEN_ITEMS);
        static final Item[] SOUPS=items(DISH_ITEMS);
        static final Item[] TOOLS=items(TOOL_ITEMS);
        static Item item(String name){return BuiltInRegistries.ITEM.get(ResourceLocation.parse(name));}
        static Item[] items(ResourceLocation[] ids){return Arrays.stream(ids).map(BuiltInRegistries.ITEM::get).toArray(Item[]::new);}
    }
    private static final Map<Goal,ResourceLocation> ADVANCEMENTS=Map.of(
        PET,ResourceLocation.parse("minecraft:husbandry/tame_an_animal"),
        BREW,ResourceLocation.parse("minecraft:nether/brew_potion"),
        WHEEL,ResourceLocation.parse("create:water_wheel"),
        PRESS,ResourceLocation.parse("create:mechanical_press"),
        BRASS,ResourceLocation.parse("create:brass"),
        STEAM,ResourceLocation.parse("create:steam_engine"),
        TRAIN,ResourceLocation.parse("create:train")
    );

    private static CompoundTag record(ServerPlayer p){
        var tags=p.getPersistentData();
        if(!tags.contains(KEY,10))tags.put(KEY,new CompoundTag());
        return tags.getCompound(KEY);
    }
    private static final class Update {
        final ServerPlayer p;
        final CompoundTag data;
        final Watch watch;
        int fresh;
        boolean dirty;
        Update(ServerPlayer p){
            this.p=p;
            data=record(p);
            watch=watches.computeIfAbsent(p,Watch::new);
        }
        int value(Goal g){return Math.clamp(data.getInt(g.saveKey(watch.ordinary)),0,g.max);}
        boolean done(Goal g){return value(g)>=g.max;}
        void best(Goal g,long amount){
            int n=(int)Math.min(amount,g.max);
            if(n<=value(g))return;
            data.putInt(g.saveKey(watch.ordinary),n);
            if(n==g.max)fresh|=1<<g.ordinal();
            dirty=true;
        }
        void increment(Goal g){best(g,value(g)+1);}
        void parts(Goal g,String key,StatType<Item> type,Item[] options){
            int mask=data.getInt(key);
            int next=mask;
            for(int i=0;i<options.length;i++)
                if((mask&(1<<i))==0 && p.getStats().getValue(type,options[i])>0)next|=1<<i;
            if(next!=mask){data.putInt(key,next);dirty=true;}
            best(g,Integer.bitCount(next));
        }
        void flush(boolean force){flush(force,false);}
        void flush(boolean force,boolean openBook){
            if(!force&&!dirty)return;
            int[] totals=new int[ALL.length];
            for(Goal g:ALL)totals[g.ordinal()]=value(g);
            var view=new Honors.Snapshot(totals,data.getInt(K),data.getInt(T),data.getInt(D),watch.silent?0:fresh,watch.ordinary,openBook);
            PacketDistributor.sendToPlayer(p,view);
        }
    }

    private static void savedStats(Update u){
        var p=u.p;
        var stats=p.getStats();
        if(u.watch.ordinary){
            if(!u.done(PINS)){
                var adventure=p.server.getAdvancements().get(ListOf.BIOMES);
                if(adventure!=null){
                    int count=0;
                    for(String ignored:p.getAdvancements().getOrStartProgress(adventure).getCompletedCriteria())if(++count==PINS.max)break;
                    u.best(PINS,count);
                }
            }
            u.best(LOCAL,stats.getValue(Stats.CUSTOM,Stats.TRADED_WITH_VILLAGER));
        }
        if(!u.done(HIKE))u.best(HIKE,((long)stats.getValue(Stats.CUSTOM,Stats.WALK_ONE_CM)+stats.getValue(Stats.CUSTOM,Stats.CROUCH_ONE_CM)+stats.getValue(Stats.CUSTOM,Stats.SPRINT_ONE_CM))/100L);
        if(!u.done(BOAT))u.best(BOAT,stats.getValue(Stats.CUSTOM,Stats.BOAT_ONE_CM)/100);
        if(!u.done(SHIELD))u.best(SHIELD,stats.getValue(Stats.CUSTOM,Stats.DAMAGE_BLOCKED_BY_SHIELD)/10);
        if(!u.done(HUNTER)){
            long slain=0;
            for(var type:ListOf.ENEMIES) {
                slain+=stats.getValue(Stats.ENTITY_KILLED,type);
                if(slain>=HUNTER.max)break;
            }
            u.best(HUNTER,slain);
        }
        if(!u.done(FURNITURE)){
            int kinds=0;
            for(var item:ListOf.FURNITURE)if(stats.getValue(Stats.ITEM_CRAFTED,item)>0&&++kinds==FURNITURE.max)break;
            u.best(FURNITURE,kinds);
        }
        u.parts(COOK,K,Stats.ITEM_CRAFTED,ListOf.KITCHEN);
        u.parts(SOUP,D,Stats.ITEM_USED,ListOf.SOUPS);
        u.parts(TOOLS,T,Stats.ITEM_CRAFTED,ListOf.TOOLS);
        u.best(FISH,stats.getValue(Stats.CUSTOM,Stats.FISH_CAUGHT));
        u.best(ENCHANT,stats.getValue(Stats.CUSTOM,Stats.ENCHANT_ITEM));
        u.best(IRON,(long)stats.getValue(Stats.BLOCK_MINED,Blocks.IRON_ORE)+stats.getValue(Stats.BLOCK_MINED,Blocks.DEEPSLATE_IRON_ORE));
        u.best(DIAMOND,(long)stats.getValue(Stats.BLOCK_MINED,Blocks.DIAMOND_ORE)+stats.getValue(Stats.BLOCK_MINED,Blocks.DEEPSLATE_DIAMOND_ORE));
        for(var entry:ADVANCEMENTS.entrySet())if(!u.done(entry.getKey())){
            var advancement=p.server.getAdvancements().get(entry.getValue());
            if(advancement!=null && p.getAdvancements().getOrStartProgress(advancement).isDone())u.best(entry.getKey(),1);
        }
    }

    private static boolean eligible(ServerPlayer p){
        return p.isAlive() && !p.isSpectator() && !p.isCreative()
            && !(p instanceof net.neoforged.neoforge.common.util.FakePlayer) && p.connection!=null;
    }
    private static void winterKit(Update u) {
        var p=u.p;
        if(!u.done(MERCURY)){
            for(int i=0;i<9;i++)if(p.getInventory().getItem(i).is(ListOf.THERMOMETER)){
                u.best(MERCURY,1);break;
            }
        }
        if(u.done(FUR)&&u.done(GUARD))return;
        var clothing=Clothes.of(p);
        int pieces=0,pairs=0;
        for(int i=0;i<4;i++)if(Clothes.part(clothing.getItem(i))==i) {
            pieces++;
            var armor=p.getItemBySlot(BODY[i]);
            if(armor.getItem() instanceof ArmorItem && Clothes.part(armor)<0)pairs++;
        }
        u.best(FUR,pieces);u.best(GUARD,pairs);
    }

    private static boolean cover(ServerLevel level,BlockPos pos){
        return level.getChunkSource().hasChunk(pos.getX()>>4,pos.getZ()>>4)
            && level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos.getX(),pos.getZ())>pos.getY();
    }

    // Sample exactly once per second, independently of opening the book.
    // Roof coverage matches FrostWinter. Snow and rain alone do not count.
    private static void blizzard(Update u){
        if(u.done(STORM)&&u.done(ROOF))return;
        var p=u.p;
        var level=p.serverLevel();
        var weather=ServerTickHandler.getWeatherManagerFor(level);
        long prev=u.watch.stormId;
        u.watch.stormId=Long.MIN_VALUE;
        if(weather==null)return;
        long stormId=Long.MIN_VALUE;
        for(var obj:weather.getStormObjects()) {
            if(!(obj instanceof WeatherObjectParticleStorm s)||s.isDead||s.pos==null
                    ||s.getType()!=WeatherObjectParticleStorm.StormType.SNOWSTORM||!(s.getIntensity()>0)
                    ||!(Math.hypot(s.pos.x-p.getX(),s.pos.z-p.getZ())<s.getSize()))continue;
            stormId=s.ID;
            if(stormId==prev)break;
        }
        if(stormId==Long.MIN_VALUE)return;
        var at=BlockPos.containing(p.getEyePosition());
        if(!cover(level,at)) {
            u.increment(STORM);
            u.watch.stormId=stormId;
        }else if(prev==stormId){
            u.watch.stormId=prev;
            for(var side:Direction.Plane.HORIZONTAL)if(!cover(level,at.relative(side)))return;
            u.best(ROOF,1);
        }
    }

    // View is created by the atlas server after it has decided whether to
    // save an edit. We read only the owner's resolved counts, never labels or positions.
    public static void atlas(ServerPlayer p, boolean opened,int seen,int marks){
        if(!eligible(p))return;
        var u=new Update(p);
        if(u.watch.ordinary)return;
        if(opened)u.best(LEAF,1);
        u.best(PINS,marks);
        u.best(LOCAL,Integer.bitCount(seen&VALID_NPCS));
        if(opened){savedStats(u);winterKit(u);}
        u.flush(opened);
    }

    // The full Atlas is unavailable on worlds with no campaign journal.
    // Only show a personal, read-only view. Never act on a canceled interaction,
    // touch campaign data, or open other tabs during an arena transfer.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void ordinaryBook(PlayerInteractEvent.RightClickItem e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!e.getItemStack().is(ListOf.ATLAS)
            ||!p.isAlive()||p.isSpectator()||p.hasDisconnected()||p instanceof net.neoforged.neoforge.common.util.FakePlayer)return;
        var u=new Update(p);
        if(!u.watch.ordinary||!groundwork.QuestBridge.transferring(p))return;
        if(eligible(p)){u.best(LEAF,1);savedStats(u);winterKit(u);}
        u.flush(true,true);
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if(e.getEntity() instanceof ServerPlayer p){
            var u=new Update(p);
            savedStats(u);
            if(eligible(p))winterKit(u);
            u.flush(true);
            u.watch.silent=false;
        }
    }
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p)watches.remove(p);
    }
    @SubscribeEvent public static void clonePlayer(PlayerEvent.Clone e){
        if(e.getEntity() instanceof ServerPlayer p && e.getOriginal() instanceof ServerPlayer old) {
            var data=old.getPersistentData();
            if(data.contains(KEY,10))p.getPersistentData().put(KEY,data.getCompound(KEY).copy());
            watches.remove(old);
        }
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) {
            var u=new Update(p);
            u.flush(true);
            u.watch.silent=false;
        }
    }
    @SubscribeEvent public static void changedLevel(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p){
            var u=new Update(p);
            u.watch.stormId=Long.MIN_VALUE;
            u.flush(true);
        }
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p.tickCount%10!=0)return;
        if(!eligible(p)){
            var watch=watches.get(p);
            if(watch!=null)watch.stormId=Long.MIN_VALUE;
            return;
        }
        var u=new Update(p);
        winterKit(u);
        if(p.tickCount%20==0){savedStats(u);blizzard(u);}
        u.flush(false);
        u.watch.silent=false;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST) public static void kill(LivingDeathEvent e){
        if(!(e.getSource().getEntity() instanceof ServerPlayer p) || !eligible(p) ||
                e.getEntity().getType().getCategory()!=MobCategory.MONSTER)return;
        var u=new Update(p);
        Entity direct=e.getSource().getDirectEntity();
        if(direct instanceof AbstractArrow && !(direct instanceof ThrownTrident) && p.distanceToSqr(e.getEntity())>=25*25)
            u.best(ARROW,1);
        if(p.getHealth()+p.getAbsorptionAmount()<=4f)u.best(LAST,1);
        u.flush(false);
    }
    @SubscribeEvent public static void gun(EntityKillByGunEvent e){
        if(!e.getLogicalSide().isServer() || !(e.getAttacker() instanceof ServerPlayer p) || !eligible(p)
            || e.getKilledEntity()==null || e.getKilledEntity().getType().getCategory()!=MobCategory.MONSTER)return;
        var u=new Update(p);
        u.increment(GUN);
        u.flush(false);
    }
}
