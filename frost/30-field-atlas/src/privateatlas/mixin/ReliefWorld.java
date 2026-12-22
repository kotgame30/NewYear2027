package privateatlas.mixin;

import privateatlas.ReliefWorldAccess;

import hunternif.mc.impl.atlas.core.WorldData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import privateatlas.ReliefField;

@Mixin(value=WorldData.class,remap=false)
abstract class ReliefWorld implements ReliefWorldAccess {
    @Unique private ReliefField frostAtlas$relief;

    @Override public ReliefField frostRelief(){return frostAtlas$relief;}
    @Override public void frostRelief(ReliefField relief){frostAtlas$relief=relief;}
}
