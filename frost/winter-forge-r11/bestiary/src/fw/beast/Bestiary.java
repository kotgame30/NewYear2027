package fw.beast;

import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.*;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.*;
import org.slf4j.Logger;
import static java.util.Map.entry;

@Mod(Bestiary.ID)
public final class Bestiary {
    public static final String ID="frostbestiary";
    static final Logger LOG=LogUtils.getLogger();
    public static ResourceLocation id(String key){return ResourceLocation.fromNamespaceAndPath(ID,key);}
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,ID);
    public static final DeferredHolder<EntityType<?>,EntityType<Candle>> CANDLE=TYPES.register("candle",
        ()->EntityType.Builder.of(Candle::new,MobCategory.CREATURE).sized(.56f,.91f)
              .eyeHeight(.51f).clientTrackingRange(7).updateInterval(2).fireImmune().build(ID+":candle"));
    public static final DeferredHolder<Item,Item> EMBER=ITEMS.register("ember",Candle.Ember::new);
    // Exact entity types. Never substitute a derived modded class, including
    // dungeon bosses, for one of the base types. Their death logic is untouched.
    static final Map<EntityType<?>,String> FORMS=Map.ofEntries(
        entry(EntityType.ZOMBIE,"snowman"),entry(EntityType.SKELETON,"soldier"),
        entry(EntityType.STRAY,"keeper"),entry(EntityType.CREEPER,"mimic"),
        entry(EntityType.SPIDER,"rimewolf"),entry(EntityType.ENDERMAN,"blizzard"),
        entry(EntityType.POLAR_BEAR,"bear"),entry(EntityType.BAT,"raven"),
        entry(EntityType.WITCH,"witch"),entry(EntityType.SLIME,"drift"),
        entry(EntityType.DROWNED,"whaler"),entry(EntityType.PHANTOM,"aurora"),
        entry(EntityType.CAVE_SPIDER,"crystal"));
    public Bestiary(IEventBus mod) {
        Voices.init(mod);
        TYPES.register(mod);
        ITEMS.register(mod);
        mod.addListener(Bestiary::attributes);
        mod.addListener(Bestiary::messages);
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(Bestiary::tick);
        bus.addListener(Bestiary::track);
        bus.addListener(Bestiary::joined);
        bus.addListener(Wilds::natural);
        bus.addListener(Wilds::encounter);
        bus.addListener(Raven::carry);
        bus.addListener(Raven::keep);
        Depth.register();
    }
    private static void attributes(EntityAttributeCreationEvent event){
        event.put(CANDLE.get(),Candle.attributes());
    }
    public static String kind(Entity e) {
        if(e instanceof Candle)return "candle";
        if(!(e instanceof Mob m)||m.isNoAi())return null;
        String s=FORMS.get(m.getType());
        if(s==null)return null;
        if(m.getPersistentData().getBoolean(IGNORE))return null;
        if(!m.level().isClientSide&&m.getTags().contains("frostbestiary.ignore"))return null;
        return s;
    }
    static final String IGNORE=ID+".skip", STATE=ID+".brain", ANIM=ID+".action";
    static CompoundTag memory(Entity m){
        CompoundTag tag=m.getPersistentData();
        if(!tag.contains(STATE,10))tag.put(STATE,new CompoundTag());
        return tag.getCompound(STATE);
    }
    private static void joined(EntityJoinLevelEvent e){
        if(e.getLevel().isClientSide()||!(e.getEntity() instanceof Mob m)||!FORMS.containsKey(m.getType()))return;
        // A temporary clip must never replay on chunk reload or server restart.
        m.getPersistentData().remove(ANIM);
        if(m.getTags().contains("frostbestiary.ignore")||m.getTags().stream().anyMatch(t->
                t.startsWith("fw.quest.")||t.startsWith("fjord.npc")||t.startsWith("fw.boss.")||
                t.startsWith("frosttrials.")||t.startsWith("frosttheatre."))){
            m.getPersistentData().putBoolean(IGNORE,true);
        }
    }
    static void tick(EntityTickEvent.Pre e){
        if(!(e.getEntity() instanceof Mob m)||!(m.level() instanceof ServerLevel l)||!m.isAlive())return;
        String kind=kind(m);
        if(kind==null||m.isPassenger())return;
        Voices.accents(m,kind);
        if(m instanceof Candle)return;
        CompoundTag data=memory(m);
        switch(kind){
            case "raven" -> Raven.tick(l,(Bat)m,data);
            case "witch","whaler","drift","aurora","crystal" -> Depth.tick(l,m,kind,data);
            default -> Hunt.tick(l,m,kind,data);
        }
    }
    public static boolean valid(Player p){
        return p instanceof ServerPlayer sp&&p.isAlive()&&!p.isRemoved()&&!p.isCreative()&&!p.isSpectator()
            &&!p.isInvulnerable()&&!(p instanceof FakePlayer)&&!sp.isChangingDimension()&&sp.connection!=null;
    }
    public static ServerPlayer nearest(Mob m,double max){
        if(!(m.level() instanceof ServerLevel l))return null;
        double best=max*max;ServerPlayer target=null;
        for(var p:l.players()){
            double d=m.distanceToSqr(p);
            if(d<=best&&valid(p)){target=p;best=d;}
        }
        return target;
    }
    public static boolean protectedAt(ServerLevel l,BlockPos pos){return Wilds.reserved(l,pos);}

    // One small authoritative play message per change, with a snapshot for
    // newly tracking players. Game time makes pausing and replay deterministic.
    record Action(int entity,UUID uuid,String clip,long start,int ticks,boolean skip) implements CustomPacketPayload {
        static final Type<Action> TYPE=new Type<>(id("action"));
        static final StreamCodec<RegistryFriendlyByteBuf,Action> CODEC=StreamCodec.of((buf,a)->{
            buf.writeVarInt(a.entity);buf.writeUUID(a.uuid);buf.writeUtf(a.clip,48);
            buf.writeLong(a.start);buf.writeVarInt(a.ticks);buf.writeBoolean(a.skip);
        },buf->new Action(buf.readVarInt(),buf.readUUID(),buf.readUtf(48),buf.readLong(),buf.readVarInt(),buf.readBoolean()));
        @Override public Type<Action> type(){return TYPE;}
        void apply(Entity m){
            var root=m.getPersistentData();
            if(skip)root.putBoolean(IGNORE,true);
            if(ticks<=0)root.remove(ANIM);
            else{
                var a=new CompoundTag();a.putString("clip",clip);
                a.putLong("start",start);a.putInt("duration",ticks);
                root.put(ANIM,a);
            }
        }
    }
    private static void messages(RegisterPayloadHandlersEvent e){
        e.registrar("1").playToClient(Action.TYPE,Action.CODEC,(a,context)->{
            Entity m=context.player().level().getEntity(a.entity);
            if(m instanceof Mob && m.getUUID().equals(a.uuid))a.apply(m);
        });
    }
    private static void track(PlayerEvent.StartTracking e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!(e.getTarget() instanceof Mob m)
                ||(!FORMS.containsKey(m.getType())&&!(m instanceof Candle)))return;
        boolean skip=m.getPersistentData().getBoolean(IGNORE);
        if(!skip&&clip(m).isEmpty())return;
        var a=m.getPersistentData().getCompound(ANIM);
        PacketDistributor.sendToPlayer(p,new Action(m.getId(),m.getUUID(),clip(m),a.getLong("start"),duration(m),skip));
    }
    public static String clip(Entity m){
        var root=m.getPersistentData();
        if(!root.contains(ANIM,10))return "";
        var a=root.getCompound(ANIM);
        long dt=m.level().getGameTime()-a.getLong("start");
        return dt<a.getInt("duration")?a.getString("clip"):"";
    }
    public static float elapsed(Entity m){
        return Math.max(0,m.level().getGameTime()-m.getPersistentData().getCompound(ANIM).getLong("start"));
    }
    public static int duration(Entity m){return m.getPersistentData().getCompound(ANIM).getInt("duration");}
    public static void play(Mob m,String key,int ticks){
        if(m.level().isClientSide||ticks<=0||key.isEmpty())return;
        if(key.equals(clip(m))&&elapsed(m)==0)return;
        var a=new Action(m.getId(),m.getUUID(),key,m.level().getGameTime(),ticks,false);
        a.apply(m);
        if(m.isAddedToLevel())PacketDistributor.sendToPlayersTrackingEntity(m,a);
    }
    public static void stop(Mob m){
        if(m.level().isClientSide||clip(m).isEmpty())return;
        var a=new Action(m.getId(),m.getUUID(),"",0,0,false);
        a.apply(m);
        if(m.isAddedToLevel())PacketDistributor.sendToPlayersTrackingEntity(m,a);
    }
}
