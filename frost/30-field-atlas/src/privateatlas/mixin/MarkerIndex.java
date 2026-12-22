package privateatlas.mixin;
import hunternif.mc.impl.atlas.marker.MarkersData;
import hunternif.mc.impl.atlas.marker.MarkersDataHandler;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=MarkersDataHandler.class,remap=false)
abstract class MarkerIndex {
    @Inject(method="getMarkersData(ILnet/minecraft/world/level/Level;)Lhunternif/mc/impl/atlas/marker/MarkersData;",
        at=@At("HEAD"),cancellable=true)
    private void privateAtlas$read(int book,Level level,CallbackInfoReturnable<MarkersData> ci){
        if(level!=null && level.isClientSide())ci.setReturnValue(new MarkersData());
    }
}
