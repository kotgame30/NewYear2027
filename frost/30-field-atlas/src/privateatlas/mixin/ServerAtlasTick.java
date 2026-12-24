package privateatlas.mixin;
import hunternif.mc.impl.atlas.item.AtlasItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=AtlasItem.class,remap=false)
abstract class ServerAtlasTick {
    @Inject(method="inventoryTick",at=@At("HEAD"),cancellable=true)
    private void privateAtlas$skip(ItemStack stack,Level level,Entity carrier,int slot,boolean selected,CallbackInfo ci){
        ci.cancel();
    }
}
