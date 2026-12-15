package groundwork;

import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.EntityBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** A sealed item resides in the same player snapshot as the inventory, never in both. */
final class Talisman {
    private static final String COMBAT = "FrostTalismanCombatUntil";
    private static final String POCKET = "FrostTalisman";
    private static final int LOCK_TICKS = 30 * 20;
    final Integrated mod;
    final int capacity;

    Talisman(Integrated mod) {
        this.mod=mod;
        capacity=Math.clamp(Integer.getInteger("frost.talismans",2),0,2);
        NeoForge.EVENT_BUS.addListener(this::commands);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,this::damage);
    }

    private void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("talisman").executes(context->
            open(context.getSource().getPlayerOrException())));
    }

    private int open(ServerPlayer p) {
        int seconds=(int)((remaining(p)+19)/20);
        String error=seconds>0 ? "После боя подожди ещё "+seconds+" с." :
            !eligible(p) ? "Встань на сухую землю в Верхнем мире вне перерыва." :
            p.containerMenu!=p.inventoryMenu || !p.inventoryMenu.getCarried().isEmpty() ? "Сначала закрой другое меню." : null;
        if(error!=null){
            p.displayClientMessage(Component.literal("Талисман • "+error).withStyle(ChatFormatting.GOLD),true);
            return 0;
        }
        p.openMenu(new SimpleMenuProvider((id,inventory,ignored)->new TalismanMenu(id,this,p),
            Component.literal("Талисман")));
        return 1;
    }

    private void damage(LivingIncomingDamageEvent event) {
        if(!mod.ready() || mod.arena.active() || event.isCanceled() || event.getAmount()<=0)return;
        if(event.getEntity() instanceof ServerPlayer victim) lock(victim);
        if(event.getSource().getEntity() instanceof ServerPlayer actor && actor!=event.getEntity()) lock(actor);
    }

    private void lock(ServerPlayer p) {
        // This top-level timer follows relogs, but the new player after death can recover items.
        p.getPersistentData().putLong(COMBAT,mod.server.overworld().getGameTime()+LOCK_TICKS);
        if(p.containerMenu instanceof TalismanMenu) p.closeContainer();
    }

    private long remaining(ServerPlayer p) {
        if(!mod.ready())return 0;
        return Math.max(0,p.getPersistentData().getLong(COMBAT)-mod.server.overworld().getGameTime());
    }

    boolean eligible(ServerPlayer p) {
        return mod.ready() && !mod.arena.active() && !mod.arena.pending(p)
            && p.serverLevel()==mod.server.overworld() && p.level().getWorldBorder().isWithinBounds(p.blockPosition())
            && Integrated.survival(p) && p.isAlive() && !p.isRemoved() && !p.isSleeping() && !p.isPassenger()
            && !p.isChangingDimension() && !p.hasDisconnected() && p.onGround() && !p.isOnFire()
            && !p.isInWaterOrBubble() && !p.isInLava() && remaining(p)==0;
    }

    // Default deny unknown mod items, inventories and opaque data. Only audited identity tags are accepted.
    static boolean accepts(ItemStack stack) {
        if(stack.isEmpty())return false;
        var item=stack.getItem();
        if(!(item instanceof AtlasItem) && !(item instanceof Mockingbird)
                && !BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft"))return false;
        if(item instanceof BlockItem block && block.getBlock() instanceof EntityBlock
            || item==Items.BUNDLE || !item.canFitInsideContainerItems()
            || stack.has(DataComponents.CONTAINER) || stack.has(DataComponents.BUNDLE_CONTENTS)
            || stack.has(DataComponents.BLOCK_ENTITY_DATA) || stack.has(DataComponents.ENTITY_DATA)
            || stack.has(DataComponents.BUCKET_ENTITY_DATA) || stack.has(DataComponents.CONTAINER_LOOT)
            || stack.has(DataComponents.CHARGED_PROJECTILES))return false;
        for(var type : stack.getComponents().keySet()) {
            var key=BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
            if(key==null || !key.getNamespace().equals("minecraft"))return false;
        }
        var custom=stack.get(DataComponents.CUSTOM_DATA);
        if(custom==null)return true;
        var tag=custom.copyTag();
        if(item instanceof AtlasItem)return tag.getAllKeys().equals(Set.of("FrostAtlas")) && tag.hasUUID("FrostAtlas");
        if(item==Items.GOLD_NUGGET)return tag.getAllKeys().equals(Set.of("lucky_coin")) && tag.getBoolean("lucky_coin");
        return tag.getAllKeys().equals(Set.of("frost_rune")) &&
            (item==Items.ECHO_SHARD && tag.getString("frost_rune").equals("veil")
            || item==Items.PRISMARINE_SHARD && tag.getString("frost_rune").equals("flare"));
    }

    private static String key(int slot) {return "slot"+slot;}
    private static CompoundTag pocket(ServerPlayer p) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(POCKET);
    }
    private static boolean intact(ServerPlayer p) {
        var data=p.getPersistentData();
        if(data.contains(Player.PERSISTED_NBT_TAG) && !data.contains(Player.PERSISTED_NBT_TAG,Tag.TAG_COMPOUND))
            return false;
        var persisted=data.getCompound(Player.PERSISTED_NBT_TAG);
        return !persisted.contains(POCKET) || persisted.contains(POCKET,Tag.TAG_COMPOUND);
    }

    record Entry(ItemStack item,boolean unreadable) {}
    static Entry read(ServerPlayer p,int slot) {
        var data=pocket(p);
        if(!intact(p))return new Entry(ItemStack.EMPTY,true);
        if(!data.contains(key(slot)))return new Entry(ItemStack.EMPTY,false);
        try {
            var item=ItemStack.parse(p.registryAccess(),data.get(key(slot))).orElse(ItemStack.EMPTY);
            if(!item.isEmpty() && item.getCount()==1)return new Entry(item,false);
        } catch(RuntimeException ignored) {
            // Preserve an unrecognised record for the owner, even if a mod has been removed.
        }
        return new Entry(ItemStack.EMPTY,true);
    }

    int transfer(ServerPlayer p,int slot,boolean take,ItemStack expected) {
        if(slot<0 || slot>=2 || !eligible(p))return 3;
        var entry=read(p,slot);
        if(entry.unreadable())return 3;
        if(take) {
            if(entry.item().isEmpty() || !ItemStack.matches(expected,entry.item()))return 3;
        } else if(slot>=capacity || !entry.item().isEmpty() || !accepts(p.getMainHandItem())
            || !ItemStack.matches(expected,p.getMainHandItem()))return 1;

        var persisted=SurvivalStore.child(p.getPersistentData(),Player.PERSISTED_NBT_TAG);
        var original=pocket(p).copy();
        var next=original.copy();
        boolean[] full={false};
        boolean ok=mod.inventoryTransaction(p,()->{
            if(take) {
                if(!p.getInventory().add(entry.item().copy())){full[0]=true;return false;}
                next.remove(key(slot));
            } else {
                var one=p.getMainHandItem().copyWithCount(1);
                var encoded=one.save(p.registryAccess());
                if(!ItemStack.matches(one,ItemStack.parse(p.registryAccess(),encoded).orElse(ItemStack.EMPTY)))return false;
                next.put(key(slot),encoded);
                p.getMainHandItem().shrink(1);
            }
            persisted.put(POCKET,next);
            p.getInventory().setChanged();
            return true;
        },()->persisted.put(POCKET,original));
        return ok?0:full[0]?2:3;
    }
}
