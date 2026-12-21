package groundwork;

import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The current player must keep holding the same object and physical atlas key. */
@EventBusSubscriber(modid="luckygroundwork")
public final class AtlasBurn {
    // Let the server's 60-tick channel settle before vanilla could auto-finish the item use.
    static final int USE_DURATION=AtlasBurnRules.DURATION+20;
    private record Channel(ServerLevel level,BlockPos fire,Block type,ItemStack book,UUID id,long start) {}
    private static final WeakHashMap<ServerPlayer,Channel> channels=new WeakHashMap<>();

    static boolean campfire(BlockState state){
        return state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE);
    }

    static boolean lit(BlockState state){
        return campfire(state) && state.getValue(CampfireBlock.LIT);
    }

    static boolean active(ServerPlayer player){return channels.containsKey(player);}

    static void release(ServerPlayer player,ItemStack book){
        var channel=channels.get(player);
        if(channel==null || channel.book!=book)return;
        channels.remove(player);
        if(player.isAlive())tell(player,"Сжигание прервано. Атлас остался цел.");
        // Vanilla is already releasing the item; don't stop the same use within its callback.
    }

    private static boolean near(ServerPlayer player,BlockPos pos){
        // Use the player's vanilla block reach, including modifiers, with a small allowance
        // for clicking a face of the campfire instead of its centre.
        double reach=player.blockInteractionRange()+.5;
        return player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos))<=reach*reach;
    }

    static void start(ServerPlayer player,BlockPos pos,ItemStack book){
        if(active(player))return;
        var level=player.serverLevel();
        var fire=level.getBlockState(pos);
        if(!AtlasItem.allowed(player) || !player.isShiftKeyDown() || player.isUsingItem()
                || !level.getWorldBorder().isWithinBounds(pos) || !near(player,pos)
                || player.getMainHandItem()!=book || book.getCount()!=1){
            tell(player,"Сжечь атлас можно в выживании рядом с костром.");
            return;
        }
        if(!lit(fire)){
            tell(player,"Костёр должен гореть.");
            return;
        }
        UUID id=AtlasItem.id(book);
        if(id==null || !AtlasLibrary.get(level).exists(id)){
            tell(player,"В этом атласе нет записей для сожжения.");
            return;
        }
        player.startUsingItem(InteractionHand.MAIN_HAND);
        if(!isHolding(player,book))return;
        channels.put(player,new Channel(level,pos.immutable(),fire.getBlock(),book,id,level.getGameTime()));
        tell(player,"Сжигание атласа: удерживай Shift + ПКМ 3 секунды.");
    }

    private static boolean isHolding(ServerPlayer player,ItemStack book){
        return player.isUsingItem() && player.getUsedItemHand()==InteractionHand.MAIN_HAND
            && player.getUseItem()==book;
    }

    @SubscribeEvent public static void onTick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer player))return;
        var channel=channels.get(player);
        if(channel==null)return;
        var level=player.serverLevel();
        boolean sameLevel=level==channel.level;
        boolean near=sameLevel && near(player,channel.fire);
        boolean lit=false;
        if(near && level.hasChunkAt(channel.fire)){
            var state=level.getBlockState(channel.fire);
            lit=state.is(channel.type) && lit(state);
        }
        boolean exact=player.getMainHandItem()==channel.book && channel.book.getCount()==1
            && channel.id.equals(AtlasItem.id(channel.book));
        long now=level.getGameTime();
        switch(AtlasBurnRules.step(channel.start,now,isHolding(player,channel.book),
                player.isShiftKeyDown(),near,lit,sameLevel && AtlasItem.allowed(player)
                && level.getWorldBorder().isWithinBounds(channel.fire),exact)){
            case CANCEL -> cancel(player);
            case HOLD -> {
                long elapsed=now-channel.start;
                if(elapsed>0 && elapsed%20==0)
                    tell(player,"Сжигание атласа · "+elapsed/20+"/3");
            }
            case READY -> {
                channels.remove(player);
                player.stopUsingItem();
                if(!AtlasLibrary.get(level).destroy(channel.id)){
                    tell(player,"Записи не удалены. Атлас остался у тебя.");
                    return;
                }
                channel.book.shrink(1);
                player.getInventory().setChanged();
                player.inventoryMenu.broadcastChanges();
                level.playSound(null,channel.fire,SoundEvents.CAMPFIRE_CRACKLE,SoundSource.BLOCKS,.7f,1f);
                tell(player,"Этот атлас сгорел. Его независимые копии не пострадали.");
            }
        }
    }

    @SubscribeEvent public static void onDamage(LivingDamageEvent.Pre event){
        if(event.getEntity() instanceof ServerPlayer player && event.getNewDamage()>0)
            cancel(player);
    }

    @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer player)channels.remove(player);
    }

    @SubscribeEvent public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event){
        if(event.getEntity() instanceof ServerPlayer player)cancel(player);
    }

    private static void cancel(ServerPlayer player){
        var channel=channels.remove(player);
        if(channel==null)return;
        if(isHolding(player,channel.book))player.stopUsingItem();
        if(player.isAlive())tell(player,"Сжигание прервано. Атлас остался цел.");
    }

    private static void tell(ServerPlayer player,String message){
        player.displayClientMessage(Component.literal(message),true);
    }
}
