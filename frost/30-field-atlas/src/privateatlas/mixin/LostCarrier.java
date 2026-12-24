package privateatlas.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import privateatlas.FolioService;

@Mixin(value=ItemEntity.class,remap=false)
abstract class LostCarrier {
    @Inject(method="hurt",at=@At("RETURN"))
    private void frost$burn(DamageSource source,float damage,CallbackInfoReturnable<Boolean> ci){
        var entity=(ItemEntity)(Object)this;
        if(entity.isRemoved())FolioService.gone(entity);
    }
    @Inject(method="tick",at=@At("RETURN"))
    private void frost$expired(CallbackInfo ci){
        var entity=(ItemEntity)(Object)this;
        if(entity.isRemoved()&&entity.getAge()>=entity.lifespan)FolioService.gone(entity);
    }
}
