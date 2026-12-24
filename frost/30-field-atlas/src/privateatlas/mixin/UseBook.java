package privateatlas.mixin;

import hunternif.mc.impl.atlas.item.AtlasItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import privateatlas.FolioService;

@Mixin(value=AtlasItem.class,remap=false)
abstract class UseBook {
    @Inject(method="use",at=@At("HEAD"),cancellable=true)
    private void frost$open(Level w,Player user,InteractionHand hand,CallbackInfoReturnable<InteractionResultHolder<ItemStack>> ci){
        if(user instanceof ServerPlayer player)FolioService.open(player,hand);
        ci.setReturnValue(InteractionResultHolder.sidedSuccess(user.getItemInHand(hand),w.isClientSide()));
    }
    @Inject(method="useOn",at=@At("HEAD"),cancellable=true)
    private void frost$noLegacyEditor(UseOnContext ctx,CallbackInfoReturnable<InteractionResult> ci){
        ci.setReturnValue(InteractionResult.PASS);
    }
}
