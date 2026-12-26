package frostbases.mixin;

import frostbases.Marks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStack.class)
abstract class CarriedMixin {
    @Inject(method="inventoryTick",at=@At("TAIL"))
    private void frostbases$carried(Level w,Entity e,int slot,boolean held,CallbackInfo ci){
        if(!(e instanceof ServerPlayer player) || (w.getGameTime()+slot)%8!=0)return;
        ItemStack item=(ItemStack)(Object)this;
        if(item.has(DataComponents.CUSTOM_DATA))Marks.carried(item,player,slot);
    }
}
