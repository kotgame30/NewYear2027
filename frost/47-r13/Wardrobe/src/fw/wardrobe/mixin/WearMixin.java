package fw.wardrobe.mixin;

import fw.wardrobe.Clothes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.injection.Redirect;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ArmorItem.class)
abstract class WearMixin {
    @Redirect(method="dispenseArmor",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setItemSlot(Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/item/ItemStack;)V"))
    private static void frostwardrobe$dispense(LivingEntity target, EquipmentSlot slot, ItemStack stack) {
        int i=Clothes.part(stack);
        if(i>=0 && target instanceof Player p) Clothes.of(p).setItem(i,stack);
        else target.setItemSlot(slot,stack);
    }

    @Inject(method="use",at=@At("HEAD"),cancellable=true)
    private void frostwardrobe$wear(Level level,Player player,InteractionHand hand,
                                     CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        ItemStack held=player.getItemInHand(hand);
        int part=Clothes.part(held);
        if(part<0) return;
        Clothes clothes=Clothes.of(player);
        ItemStack previous=clothes.getItem(part);
        if(held.getCount()!=1 || !Clothes.canRemove(player,previous) || ItemStack.matches(previous,held)){
            cir.setReturnValue(InteractionResultHolder.fail(held));return;
        }
        if(!level.isClientSide)player.awardStat(Stats.ITEM_USED.get(held.getItem()));
        ItemStack taken=previous.isEmpty()?held:previous.copyAndClear();
        clothes.setItem(part,player.isCreative()?held.copy():held.copyAndClear());
        cir.setReturnValue(InteractionResultHolder.sidedSuccess(taken,level.isClientSide));
    }
}
