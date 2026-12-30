package fw.aware.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import fw.aware.Firearms;
import fw.aware.RefitPreview;
import com.tacz.guns.client.gui.GunRefitScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
@Mixin(value=GunRefitScreen.class,remap=false)
abstract class GunComparison {
    @Inject(method="renderAttachmentTooltip",at=@At("HEAD"),cancellable=true)
    private void frosteye$compare(GuiGraphics g,ItemStack stack,int x,int y,CallbackInfo ci){
        if(RefitPreview.draw(g,stack,x,y))ci.cancel();
    }
}
