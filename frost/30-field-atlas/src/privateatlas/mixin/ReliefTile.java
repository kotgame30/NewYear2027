package privateatlas.mixin;

import privateatlas.ReliefTileAccess;

import hunternif.mc.impl.atlas.client.SubTile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import privateatlas.ReliefField;

@Mixin(value=SubTile.class,remap=false)
abstract class ReliefTile implements ReliefTileAccess {
    @Unique private ReliefField frostAtlas$relief;
    @Unique private int frostAtlas$x,frostAtlas$z,frostAtlas$step;

    @Override public void frostSurveyPosition(ReliefField relief,int x,int z,int step){
        frostAtlas$relief=relief;
        frostAtlas$x=x;
        frostAtlas$z=z;
        frostAtlas$step=step;
    }
    @Override public ReliefField frostRelief(){return frostAtlas$relief;}
    @Override public int frostSampleX(){return frostAtlas$x;}
    @Override public int frostSampleZ(){return frostAtlas$z;}
    @Override public int frostSampleStep(){return frostAtlas$step;}
}
