package privateatlas.mixin;

import privateatlas.ReliefTileAccess;
import privateatlas.ReliefWorldAccess;

import hunternif.mc.impl.atlas.client.SubTileQuartet;
import hunternif.mc.impl.atlas.client.TileRenderIterator;
import hunternif.mc.impl.atlas.core.ITileStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=TileRenderIterator.class,remap=false)
abstract class ReliefIterator {
    @Shadow @Final private ITileStorage tiles;
    @Shadow @Final private SubTileQuartet quartet;
    @Shadow private int chunkX,chunkY,step;

    @Inject(method="next()Lhunternif/mc/impl/atlas/client/SubTileQuartet;",
        at=@At(value="INVOKE",target="Lhunternif/mc/impl/atlas/client/SubTileQuartet;setCoords(II)V"))
    private void frostAtlas$placeSamples(CallbackInfoReturnable<SubTileQuartet> callback){
        var field=tiles instanceof ReliefWorldAccess access?access.frostRelief():null;
        if(field==null)return;
        // The iterator joins the four quadrants on each chunk intersection.
        int x=2*chunkX-step,z=2*chunkY-step;
        for(int i=0;i<4;i++){
            var tile=(ReliefTileAccess)quartet.get(i);
            tile.frostSurveyPosition(field,x+(i&1)*step,z+(i>>1)*step,step);
        }
    }
}
