package frostbases.client;

import frostbases.*;
import java.util.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.*;

/** Flexible tails belong to the receiving shell. They meet the exact centre
 * of a linked vertical lead and disappear with it. Baked during chunk rebuild,
 * not part of a moving lens, wheel, tripwire or camera mount. */
final class LeadModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Boolean> FED=new ModelProperty<>();
    private static final Direction[] HEADINGS={Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST};
    private static final ResourceLocation LINE=ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"cable");
    private enum Shoe {
        LOW(PowerType.WATCH,PowerType.BELL,PowerType.HORN,PowerType.SEQUENCER,PowerType.GEOPHONE,
            PowerType.DISPATCH,PowerType.SENTRY,PowerType.ESCAPE,PowerType.DIFFUSER),
        HIGH(PowerType.BEAM,PowerType.TRIP),
        CENTRE(PowerType.LENS,PowerType.PERISCOPE);
        final PowerType[] devices;
        Shoe(PowerType... types){devices=types;}
        ModelResourceLocation file(Direction face){
            return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(FrostBases.ID,
                "block/power/feed_"+name().toLowerCase(Locale.ROOT)+"_"+face.getSerializedName()));
        }
    }
    private final BakedModel tail;
    private LeadModel(BakedModel base,BakedModel tail){super(base);this.tail=tail;}
    static void register(ModelEvent.RegisterAdditional event){
        for(var shoe:Shoe.values())for(var dir:HEADINGS)event.register(shoe.file(dir));
    }
    static void bake(ModelEvent.ModifyBakingResult event){
        for(var shoe:Shoe.values())for(var type:shoe.devices){
            var key=ResourceLocation.fromNamespaceAndPath(FrostBases.ID,type.id());
            for(var s:BuiltInRegistries.BLOCK.get(key).getStateDefinition().getPossibleStates()){
                if(WallCover.lined(s) || !s.hasProperty(BlockStateProperties.HORIZONTAL_FACING))continue;
                var dir=s.getValue(BlockStateProperties.HORIZONTAL_FACING);
                var tail=event.getModels().get(shoe.file(dir));
                if(tail!=null)event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(key,s),
                    (k,old)->new LeadModel(old,tail));
            }
        }
    }
    @Override public ModelData getModelData(BlockAndTintGetter view,BlockPos pos,BlockState s,ModelData incoming){
        var data=super.getModelData(view,pos,s,incoming);
        var below=view.getBlockState(pos.below());
        return below.is(BuiltInRegistries.BLOCK.get(LINE)) && below.getValue(PipeBlock.UP)
            ?data.derive().with(FED,true).build():data;
    }
    @Override public List<BakedQuad> getQuads(BlockState s,Direction face,RandomSource rand,ModelData data,RenderType layer){
        var base=super.getQuads(s,face,rand,data,layer);
        if(face!=null || !Boolean.TRUE.equals(data.get(FED)))return base;
        var result=new ArrayList<>(base);
        result.addAll(tail.getQuads(null,null,rand,ModelData.EMPTY,null));
        return result;
    }
}
