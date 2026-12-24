package privateatlas.mixin;

import hunternif.mc.impl.atlas.item.EmptyAtlasItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import privateatlas.FolioService;
import privateatlas.PrivateAtlas;

/** Let the native item allocate its number and debit the blank. Open a single result immediately. */
@Mixin(value=EmptyAtlasItem.class,remap=false)
abstract class UseBlank {
    @Inject(method="use",at=@At("HEAD"),cancellable=true)
    private void frost$protectHeldBlank(Level w,Player user,InteractionHand hand,CallbackInfoReturnable<InteractionResultHolder<ItemStack>> ci){
        if(user instanceof ServerPlayer p&&!FolioService.allowBlank(p,hand))ci.setReturnValue(InteractionResultHolder.fail(p.getItemInHand(hand)));
    }
    @Redirect(method="use",at=@At(value="INVOKE",target="Lhunternif/mc/impl/atlas/item/AntiqueAtlasItems;getAtlasFromId(I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack frost$newBook(int number,Level level,Player player,InteractionHand hand){
        return player instanceof ServerPlayer p?FolioService.fresh(p,number)
            :hunternif.mc.impl.atlas.item.AntiqueAtlasItems.getAtlasFromId(number);
    }
    @Inject(method="use",at=@At("RETURN"))
    private void frost$openFirstPage(Level w,Player user,InteractionHand hand,CallbackInfoReturnable<InteractionResultHolder<ItemStack>> ci){
        if(!(user instanceof ServerPlayer p))return;
        var item=ci.getReturnValue().getObject();
        if(!PrivateAtlas.book(item))return;
        p.setItemInHand(hand,item);
        FolioService.open(p,hand);
    }
}
