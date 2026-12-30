package fw.wardrobe.mixin;

import fw.wardrobe.Clothes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.ContainerHelper;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class PlayerClothesMixin implements Clothes.Appearance {
    // Only the four presence bits are replicated to other players. The full
    // item components travel through the owner's normal menu and player save.
    @Unique private static final EntityDataAccessor<Byte> FROSTWARDROBE_MASK =
            SynchedEntityData.defineId(Player.class,EntityDataSerializers.BYTE);

    @Inject(method="defineSynchedData",at=@At("TAIL"))
    private void frostwardrobe$define(SynchedEntityData.Builder data,CallbackInfo ci) {
        data.define(FROSTWARDROBE_MASK,(byte)0);
    }
    @Override public byte frostwardrobe$getMask() {
        return ((Player)(Object)this).getEntityData().get(FROSTWARDROBE_MASK);
    }
    @Override public void frostwardrobe$setMask(byte mask) {
        ((Player)(Object)this).getEntityData().set(FROSTWARDROBE_MASK,mask);
    }

    @Inject(method="canTakeItem",at=@At("HEAD"),cancellable=true)
    private void frostwardrobe$dispenserSlot(net.minecraft.world.item.ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        int i=Clothes.part(stack);
        if(i>=0) cir.setReturnValue(Clothes.of((Player)(Object)this).getItem(i).isEmpty());
    }

    @Inject(method="addAdditionalSaveData",at=@At("TAIL"))
    private void frostwardrobe$save(CompoundTag tag,CallbackInfo ci) {
        Player p=(Player)(Object)this;
        Clothes c=Clothes.of(p);
        if(c.isEmpty()) tag.remove(Clothes.KEY);
        else tag.put(Clothes.KEY,ContainerHelper.saveAllItems(new CompoundTag(),c.getItems(),p.registryAccess()));
    }

    @Inject(method="readAdditionalSaveData",at=@At("TAIL"))
    private void frostwardrobe$read(CompoundTag tag,CallbackInfo ci) {
        Player p=(Player)(Object)this;
        Clothes c=Clothes.of(p);
        c.getItems().clear();
        if(tag.contains(Clothes.KEY,10)) ContainerHelper.loadAllItems(tag.getCompound(Clothes.KEY),c.getItems(),p.registryAccess());
        c.setChanged();
        if(!p.level().isClientSide) c.migrate();
    }

    @Inject(method="dropEquipment",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Inventory;dropAll()V"))
    private void frostwardrobe$drop(CallbackInfo ci) {
        Clothes.of((Player)(Object)this).dropOnDeath();
    }
}
