package frostbases;

import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.GameType;

/**
 * A defensive drill for the separately launched, private yard. The badge
 * withdraws the host's privileges, never grants a right over a different
 * player. Keep the online owner, saved UUIDs, registry and FE routes intact.
 * The role lives in this server instance only. It never follows a player
 * through login, death, a change of world, or opening the game to LAN.
 */
final class YardPractice {
    static final boolean ENABLED=Boolean.getBoolean("frostbases.yard");
    private static final String REQUEST="frostbases_flip";
    private ServerPlayer raider;
    private long nextFlip;

    static boolean privateYard(ServerPlayer p){
        if(!ENABLED || p==null)return false;
        var server=p.serverLevel().getServer();
        return !server.isDedicatedServer() && !server.isPublished() && server.isSingleplayerOwner(p.getGameProfile())
            && p.level()==server.overworld() && p.getTags().contains("frostbases_playground")
            && p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL && p.isAlive() && !p.isRemoved();
    }

    static boolean raiding(ServerPlayer p){
        if(!ENABLED || p==null)return false;
        var service=ShelterService.forLevel(p.level());
        return service!=null && service.yard.raider==p && privateYard(p);
    }
    static boolean owns(ServerPlayer p,UUID owner){
        return p.getUUID().equals(owner) && !raiding(p);
    }
    // Attribute an action when it happens, not when a motor eventually stops.
    static UUID actor(Entity e){
        return e==null || e instanceof ServerPlayer p && raiding(p)?null:e.getUUID();
    }
    static boolean badge(ItemStack stack){
        if(!ENABLED || !stack.is(FrostBases.PASS.get()))return false;
        var data=stack.get(DataComponents.CUSTOM_DATA);
        return data!=null && data.copyTag().getBoolean("yard_badge");
    }
    static Component name(boolean raid){
        return Component.literal(raid?"Жетон · Нарушитель":"Жетон · Хозяин")
            .withStyle(raid?ChatFormatting.RED:ChatFormatting.GOLD);
    }
    private static void paint(ServerPlayer p,boolean raid){
        var bag=p.getInventory();
        for(int i=0;i<bag.getContainerSize();i++){
            var stack=bag.getItem(i);
            if(!badge(stack))continue;
            stack.set(DataComponents.CUSTOM_NAME,name(raid));
            stack.set(DataComponents.CUSTOM_MODEL_DATA,new CustomModelData(raid?82:81));
        }
        bag.setChanged();
    }
    void clear(){
        raider=null;
        nextFlip=0;
    }
    void reset(ServerPlayer p){
        if(!ENABLED || raider!=p && !p.getTags().contains("frostbases_playground"))return;
        if(raider==p || raider==null)clear();
        p.removeTag(REQUEST);
        paint(p,false);
    }
    void tick(ShelterService service){
        if(!ENABLED)return;
        if(raider!=null && !privateYard(raider))reset(raider);
        var host=service.world().getServer();
        if(host.isDedicatedServer() || host.isPublished())return;
        for(var p:host.getPlayerList().getPlayers())
            if(p.getTags().contains("frostbases_playground") && p.removeTag(REQUEST))flip(p);
    }
    // The local street can withdraw the host's rights on a marked
    // obstacle course. It never grants any foreign rights or touches LAN.
    void course(ServerPlayer p,boolean guest){
        if(!privateYard(p) || !p.getTags().contains("street16"))return;
        if(guest!=(raider==p)){
            FieldTools.stop(p);
            Protection.forget(p);
            raider=guest?p:null;
            paint(p,guest);
        }
        nextFlip=0;
    }
    static void flip(ServerPlayer p){
        if(!privateYard(p)){
            ShelterService.hint(p,"Жетон работает в одиночном дворе в режиме выживания.");
            return;
        }
        var service=ShelterService.forLevel(p.level());
        if(service==null || !service.player(p) || p.containerMenu!=p.inventoryMenu ||
            !p.containerMenu.getCarried().isEmpty() || p.isUsingItem())return;
        var drill=service.yard;
        long now=p.level().getGameTime();
        if(now<drill.nextFlip)return;
        drill.nextFlip=now+12;
        boolean raid=drill.raider!=p;
        FieldTools.stop(p);
        service.vaults.interrupt(p.getUUID(),false);
        Protection.forget(p);
        drill.raider=raid?p:null;
        paint(p,raid);
        p.displayClientMessage(Component.literal(raid?"Нарушитель · охрана видит тебя":"Хозяин · доступ восстановлен")
            .withStyle(raid?ChatFormatting.RED:ChatFormatting.GOLD),true);
    }
}
