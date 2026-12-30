package fw.aware.mixin;

import fw.aware.SeasonBrewing;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe only actual server-side changes to a brewing stand made by this player. */
@Mixin(AbstractContainerMenu.class)
abstract class SeasonBrewingInput {
    @Unique private ItemStack[] fw$before;
    @Inject(method="clicked",at=@At("HEAD"))
    private void fw$beforeBrew(int slot,int key,ClickType type,Player player,CallbackInfo ci){
        if(player instanceof ServerPlayer&&(Object)this instanceof BrewingStandMenu menu)
            fw$before=SeasonBrewing.input(menu);
    }
    @Inject(method="clicked",at=@At("RETURN"))
    private void fw$afterBrew(int slot,int key,ClickType type,Player player,CallbackInfo ci){
        if(fw$before!=null&&player instanceof ServerPlayer p&&(Object)this instanceof BrewingStandMenu menu){
            var before=fw$before;fw$before=null;
            SeasonBrewing.mark(p,menu,before);
        }
    }
}
