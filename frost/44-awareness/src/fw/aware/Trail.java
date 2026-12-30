package fw.aware;

import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import northatlas.SurvivalSkills;

import static northatlas.SurvivalSkills.*;

@EventBusSubscriber(modid="frosteye")
public final class Trail {
    private static final ResourceLocation PACE=ResourceLocation.fromNamespaceAndPath("frosteye","snow_pace");
    private static final String CLIENT="fwTrailPreview";
    private static final Map<ServerPlayer,Integer> sent=new WeakHashMap<>();
    private static final Set<String> WITCH_ICE=Set.of("ice_melee","ice_projectile","ice_ground");

    // Only the owner needs prediction for use duration, powder snow and backpack access.
    record Snapshot(int ranks) implements CustomPacketPayload{
        static final Type<Snapshot> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","trail"));
        public Type<Snapshot> type(){return TYPE;}
        static final StreamCodec<ByteBuf,Snapshot> CODEC=StreamCodec.composite(ByteBufCodecs.VAR_INT,Snapshot::ranks,Snapshot::new);
        void receive(Player p){if(p!=null&&p.level().isClientSide)p.getPersistentData().putInt(CLIENT,ranks);}
    }
    public static int active(Player p,int id){
        if(p instanceof ServerPlayer sp)return id==9?(northatlas.AtlasPoints.canUse(sp)?Chapters.rankOf(sp,Chapters.POCKET):0):level(sp,id);
        return p!=null&&p.isLocalPlayer()&&p.level().isClientSide&&!p.isSpectator()&&!p.isCreative()
            ?(p.getPersistentData().getInt(CLIENT)>>(2*id))&3:0;
    }
    static int attributes(ServerPlayer p){return SurvivalSkills.packed(p)|(active(p,9)<<18);}
    static boolean snow(BlockState s){return s.is(Blocks.SNOW)||s.is(Blocks.SNOW_BLOCK)||s.is(Blocks.POWDER_SNOW);}
    static boolean onSnow(Player p){
        BlockPos at=p.blockPosition();
        var foot=p.level().getBlockState(at);
        if(foot.is(Blocks.POWDER_SNOW))return true;
        if(!p.onGround())return false;
        if(foot.is(Blocks.SNOW))return true;
        return snow(p.level().getBlockState(p.getOnPos()));
    }
    static double pace(Player p,int ranks){
        if(ranks==0||p.isPassenger()||p.isInWaterOrBubble()||p.isInLava()||p.isFallFlying()||p.getAbilities().flying)return 0;
        int step=(ranks>>(SNOW*2))&3,run=(ranks>>(ENDURANCE*2))&3;
        int sprint=p.isSprinting()?switch(run){case 1->3;case 2->5;case 3->8;default->0;}:0;
        // A single modifier, so toggling sprint never duplicates a snow bonus.
        return (sprint+(step>0&&onSnow(p)?step*5:0))/100d;
    }
    static void update(ServerPlayer p){
        int bits=attributes(p);
        var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
        if(speed!=null){
            double value=pace(p,bits);
            var prior=speed.getModifier(PACE);
            if(prior!=null&&prior.amount()!=value)speed.removeModifier(PACE);
            if(value>0&&(prior==null||prior.amount()!=value))
                speed.addTransientModifier(new AttributeModifier(PACE,value,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        if(p.connection!=null&&sent.getOrDefault(p,-1)!=bits){
            sent.put(p,bits);PacketDistributor.sendToPlayer(p,new Snapshot(bits));
        }
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Pre e){
        if(e.getEntity() instanceof ServerPlayer p&&!(p instanceof net.neoforged.neoforge.common.util.FakePlayer))update(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p)sent.remove(p);
    }
    @SubscribeEvent public static void change(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p)sent.remove(p);
    }
    public static int chilled(LivingEntity x,int ticks){
        int r=x instanceof ServerPlayer p?level(p,COLD):0;
        return r==0||ticks<=0?ticks:Math.max(1,(ticks*(100-5*r)+99)/100);
    }
    static double iceFactor(LivingEntity x){
        return x instanceof ServerPlayer p?switch(level(p,COLD)){case 1->.97;case 2->.94;case 3->.90;default->1;}:1;
    }
    @SubscribeEvent(priority=EventPriority.LOW) public static void ice(LivingIncomingDamageEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||e.getAmount()<=0)return;
        // Only typed ice hits. The mixed spell and weapon paths scale their ice component at source.
        var source=e.getSource();
        if(source.is(DamageTypes.FREEZE)||source.typeHolder().unwrapKey().map(k->k.location().getNamespace().equals("frostwitchvisual")
            &&WITCH_ICE.contains(k.location().getPath())).orElse(false))
            e.setAmount((float)(e.getAmount()*iceFactor(p)));
    }
    static boolean mobility(int id){return id==19||id==23||id==25||id==35||id==85||id==87;}
    static int cooldown(ServerPlayer p,int id,int base){
        if(!mobility(id)||base<=0)return base;
        int ticks=(base*(100-5*level(p,ENDURANCE))+99)/100;
        // Preserve the launch duration when rank or equipment changes mid-cooldown.
        p.getPersistentData().putInt("fwTrailSpan"+id,ticks);
        return ticks;
    }
    static int span(ServerPlayer p,int id,int base){
        if(!mobility(id))return base;
        int saved=p.getPersistentData().getInt("fwTrailSpan"+id);
        return saved>0&&saved<=2047?saved:base;
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var old=e.getOriginal().getPersistentData();
        for(int id:new int[]{19,23,25,35,85,87}){
            String key="fwTrailSpan"+id;
            if(old.contains(key))p.getPersistentData().putInt(key,old.getInt(key));
        }
    }
    public static boolean meal(ItemStack stack,FoodProperties props){
        if(props==null||stack.is(Items.GOLDEN_APPLE)||stack.is(Items.ENCHANTED_GOLDEN_APPLE)
            ||stack.getUseAnimation()!=UseAnim.EAT||stack.has(DataComponents.SUSPICIOUS_STEW_EFFECTS))return false;
        for(var effect:props.effects()){
            var kind=effect.effect().getEffect();
            if(kind.is(MobEffects.HEAL)||kind.is(MobEffects.REGENERATION))return false;
        }
        return true;
    }
    static boolean medicine(ItemStack s){
        if(!s.is(Items.POTION))return false;
        for(var effect:s.getOrDefault(DataComponents.POTION_CONTENTS,PotionContents.EMPTY).getAllEffects())
            if(effect.getEffect().is(MobEffects.HEAL))return true;
        return false;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void begin(LivingEntityUseItemEvent.Start e){
        if(!(e.getEntity() instanceof Player p)||e.getDuration()<=0)return;
        var stack=e.getItem();
        int percent=medicine(stack)?active(p,AID)*15:meal(stack,stack.getFoodProperties(p))?active(p,REST)*10:0;
        if(percent==0)return;
        // Use the unmodified duration, keeping a stronger previous EAT bonus.
        int ticks=(int)Math.ceil(stack.getUseDuration(p)*100d/(100+percent));
        e.setDuration(Math.min(e.getDuration(),Math.max(1,ticks)));
    }
}
