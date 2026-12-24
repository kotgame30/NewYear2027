package frostbases.client;

import frostbases.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.*;

/** Both courses are baked directly into the section as ordinary opaque block quads.
 * No range-dependent holes, live-world BE reads from chunk workers or references to
 * another block's private model data. A missing swatch falls back to solid boards. */
final class CoverModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<BlockState> MATERIAL=new ModelProperty<>();
    private CoverModel(BakedModel base) { super(base); }

    static void bake(ModelEvent.ModifyBakingResult event) {
        for (String id:List.of("secret","gate_leaf")) {
            var key=ResourceLocation.fromNamespaceAndPath(FrostBases.ID,id);
            for (var state:BuiltInRegistries.BLOCK.get(key).getStateDefinition().getPossibleStates()) {
                if (!WallCover.dynamic(state)) continue;
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(key,state),
                    (model,original)->new CoverModel(original));
            }
        }
        PowerNode.onWallDisplay(n->{
            var mc=Minecraft.getInstance();
            if (n.getLevel()!=mc.level || mc.level==null) return;
            var pos=n.getBlockPos();
            mc.levelRenderer.setBlocksDirty(pos.getX()-1,pos.getY()-1,pos.getZ()-1,
                pos.getX()+1,pos.getY()+2,pos.getZ()+1);
        });
    }
    @Override public ModelData getModelData(BlockAndTintGetter view,BlockPos pos,BlockState state,ModelData incoming) {
        boolean upper=WallCover.upperBlock(state);
        ModelData data=upper?view.getModelData(pos.below()):incoming;
        var cover=data==null?null:data.get(WallCover.SWATCH);
        if (cover==null) return incoming;
        return ModelData.of(MATERIAL,upper?cover.upper():cover.lower());
    }
    private static BakedModel model(BlockState material) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(material);
    }
    @Override public List<BakedQuad> getQuads(BlockState state,Direction face,RandomSource random,ModelData data,RenderType layer) {
        var material=data.get(MATERIAL);
        if (material==null || !WallCover.dynamic(state)) return super.getQuads(state,face,random,data,layer);
        return model(material).getQuads(material,face,random,ModelData.EMPTY,layer);
    }
    @Override public TextureAtlasSprite getParticleIcon(ModelData data) {
        var material=data.get(MATERIAL);
        return material==null?super.getParticleIcon(data):model(material).getParticleIcon(ModelData.EMPTY);
    }
}
