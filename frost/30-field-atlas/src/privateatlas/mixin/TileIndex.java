package privateatlas.mixin;
import hunternif.mc.impl.atlas.core.AtlasData;
import hunternif.mc.impl.atlas.core.TileDataHandler;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import privateatlas.FolioClient;
@Mixin(value=TileDataHandler.class,remap=false)
abstract class TileIndex {
    @Inject(method="getData(ILnet/minecraft/world/level/Level;)Lhunternif/mc/impl/atlas/core/AtlasData;",at=@At("HEAD"),cancellable=true)
    private void privateAtlas$read(int book,Level level,CallbackInfoReturnable<AtlasData> ci){
        if(level!=null&&level.isClientSide())ci.setReturnValue(FolioClient.data(book,level));
    }
}
