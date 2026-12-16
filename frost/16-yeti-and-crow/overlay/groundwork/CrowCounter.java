
package groundwork;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import software.bernie.geckolib.animation.AnimatableManager;

public final class CrowCounter extends SeatedCharacter {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"luckygroundwork");
    public static final DeferredHolder<EntityType<?>,EntityType<CrowCounter>> TYPE=TYPES.register("crow_counter",()->
        EntityType.Builder.<CrowCounter>of(CrowCounter::new,MobCategory.MISC)
            .sized(1.62f,.70f).clientTrackingRange(10).updateInterval(10).build("luckygroundwork:crow_counter"));
    private static final EntityDataAccessor<ItemStack> REWARD=SynchedEntityData.defineId(CrowCounter.class,EntityDataSerializers.ITEM_STACK);
    private static final String TRADE_UNTIL="FrostCrowNextTrade";
    private ItemStack nextDisplay=ItemStack.EMPTY;
    private long busyUntil,showAt,clearAt;

    public static void register(IEventBus bus){TYPES.register(bus);}
    public CrowCounter(EntityType<? extends CrowCounter> type,Level level){super(type,level);}
    @Override protected String animationId(){return "crow_counter";}
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar registrar){}
    @Override protected void defineSynchedData(SynchedEntityData.Builder data){data.define(REWARD,ItemStack.EMPTY);}
    public ItemStack display(){return entityData.get(REWARD);}

    @Override public void tick(){
        super.tick();
        if(level().isClientSide())return;
        long now=level().getGameTime();
        if(!nextDisplay.isEmpty()&&now>=showAt){
            entityData.set(REWARD,nextDisplay.copy());nextDisplay=ItemStack.EMPTY;
            if(Boolean.getBoolean("frost.previewTrace"))System.out.println("FROST CROW DISPLAY");
        }
        if(!display().isEmpty()&&now>=clearAt)entityData.set(REWARD,ItemStack.EMPTY);
    }

    @Override public InteractionResult interact(Player actor,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND||actor.isSpectator())return InteractionResult.PASS;
        if(actor instanceof ServerPlayer player)tryTrade(player);
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    private void tell(ServerPlayer p,String s){p.displayClientMessage(Component.literal(s),true);}

    public static boolean acceptsPayment(ItemStack pay){
        return pay.is(Items.AMETHYST_SHARD)||pay.is(Items.GOLD_INGOT)||pay.is(Items.LAPIS_LAZULI);
    }

    private void tryTrade(ServerPlayer p){
        if(!(level() instanceof ServerLevel world)||p.distanceToSqr(this)>20.25||!p.hasLineOfSight(this))return;
        if(!(world.getEntity(CrowTower.CROW_ID) instanceof CrowHoarder crow)||!crow.isAlive()||distanceToSqr(crow)>12){
            tell(p,"Вороны сейчас нет у прилавка.");return;
        }
        var pay=p.getMainHandItem();
        if(!acceptsPayment(pay)){tell(p,"Ворона принимает один осколок аметиста, один золотой слиток или одну единицу лазурита.");return;}
        Item paymentItem=pay.getItem();
        boolean amethystPayment=pay.is(Items.AMETHYST_SHARD); // Capture before the stack may become empty.
        long now=world.getGameTime();
        if(now<p.getPersistentData().getLong(TRADE_UNTIL)){tell(p,"Ворона припрятала следующую находку. Загляни чуть позже.");return;}
        if(now<busyUntil){tell(p,"Подожди, ворона ещё перебирает блестяшки.");return;}
        var loot=roll(world);
        var inv=p.getInventory();
        int slot=-1;
        for(int i=0;i<36;i++){
            var stack=inv.getItem(i);
            if(stack.isEmpty()||(ItemStack.isSameItemSameComponents(stack,loot)&&stack.getCount()+loot.getCount()<=stack.getMaxStackSize())){
                slot=i;break;
            }
        }
        if(slot<0){tell(p,"Освободи место в инвентаре. Плата осталась у тебя.");return;}

        // One server-side transaction. The pile on the lid is only a rendering of the already granted stack.
        var existing=inv.getItem(slot);
        pay.shrink(1);
        if(existing.isEmpty())inv.setItem(slot,loot.copy());else existing.grow(loot.getCount());
        inv.setChanged();
        p.getPersistentData().putLong(TRADE_UNTIL,now+1200);
        busyUntil=now+50;showAt=now+9;clearAt=now+50;
        nextDisplay=loot.copy();entityData.set(REWARD,ItemStack.EMPTY);
        crow.peck();
        world.playSound(null,blockPosition(),SoundEvents.ITEM_PICKUP,SoundSource.NEUTRAL,.48f,.78f);
        tell(p,"Ворона: "+loot.getHoverName().getString()+" ×"+loot.getCount()+" уже у тебя.");
        if(Boolean.getBoolean("frost.previewTrace"))System.out.printf("FROST CROW TRADED cost=1 reward=%s count=%d payment=%s%n",
            BuiltInRegistries.ITEM.getKey(loot.getItem()),loot.getCount(),BuiltInRegistries.ITEM.getKey(paymentItem));
    }
    private static ItemStack roll(ServerLevel world){
        int n=world.getRandom().nextInt(100);
        if(n<29){
            var button=new ItemStack(Items.SPRUCE_BUTTON);
            button.set(DataComponents.CUSTOM_NAME,Component.literal("Старая пуговица"));
            return button;
        }
        if(n<53)return new ItemStack(Items.TORCH,4);
        if(n<72)return new ItemStack(Items.ARROW,3);
        if(n<87)return new ItemStack(Items.COOKED_COD,2);
        if(n<97)return new ItemStack(Items.IRON_NUGGET,3);
        return new ItemStack(Items.GOLD_NUGGET,2);
    }
}
