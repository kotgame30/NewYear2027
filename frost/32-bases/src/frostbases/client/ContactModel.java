package frostbases.client;

import frostbases.FrostBases;
import java.util.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.*;

/** A direct, pre-station lead still needs a stationary contact shoe over its end.
 * Baked in the cable's own cell on rebuild, never drawn or polled per frame. */
final class ContactModel extends BakedModelWrapper<BakedModel> {
    private static final TagKey<Block> ROTORS=TagKey.create(Registries.BLOCK,id("rotor_contacts"));
    private static final ModelProperty<Integer> MASK=new ModelProperty<>();
    private static final Direction[] SIDES=Direction.values();
    private final Map<Direction,BakedModel> tips,mounts;
    private static ResourceLocation id(String key) { return ResourceLocation.fromNamespaceAndPath(FrostBases.ID,key); }
    private static ModelResourceLocation file(Direction d) {
        return ModelResourceLocation.standalone(id("block/power/contact_"+d.getSerializedName()));
    }
    private static ModelResourceLocation mount(Direction d) {
        return ModelResourceLocation.standalone(id("block/power/saddle_"+d.getSerializedName()));
    }
    private ContactModel(BakedModel base,Map<Direction,BakedModel> tips,Map<Direction,BakedModel> mounts) {
        super(base);
        this.tips=tips;
        this.mounts=mounts;
    }
    static void register(ModelEvent.RegisterAdditional event) {
        for (var side:SIDES) { event.register(file(side)); event.register(mount(side)); }
    }
    static void bake(ModelEvent.ModifyBakingResult event) {
        var tips=new EnumMap<Direction,BakedModel>(Direction.class);
        var mounts=new EnumMap<Direction,BakedModel>(Direction.class);
        for (var side:SIDES) {
            var model=event.getModels().get(file(side));
            var saddle=event.getModels().get(mount(side));
            if (model==null || saddle==null) return;
            tips.put(side,model);
            mounts.put(side,saddle);
        }
        var name=id("cable");
        var wrappers=new IdentityHashMap<BakedModel,ContactModel>();
        for (var s:BuiltInRegistries.BLOCK.get(name).getStateDefinition().getPossibleStates())
            event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(name,s),
                (key,base)->wrappers.computeIfAbsent(base,b->new ContactModel(b,tips,mounts)));
    }
    @Override public ModelData getModelData(BlockAndTintGetter view,BlockPos pos,BlockState s,ModelData incoming) {
        var data=super.getModelData(view,pos,s,incoming);
        int mask=0;
        for (var side:SIDES) {
            boolean linked=s.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side));
            if (!linked && mask>=64) continue;
            var at=pos.relative(side);
            var neighbour=view.getBlockState(at);
            if (linked) {
                if (neighbour.is(ROTORS)) mask|=1<<side.ordinal();
            } else if (neighbour.isSolidRender(view,at)) {
                // A ceramic stand-off on the first solid face keeps the lead off the floor.
                // Its short saddle has no socket or lamp: it never looks like a branch.
                mask|=(side.ordinal()+1)<<6;
            }
        }
        return mask==0?data:data.derive().with(MASK,mask).build();
    }
    @Override public List<BakedQuad> getQuads(BlockState s,Direction face,RandomSource rand,ModelData data,RenderType layer) {
        var base=super.getQuads(s,face,rand,data,layer);
        var mask=data.get(MASK);
        if (face!=null || mask==null || mask==0) return base;
        var result=new ArrayList<>(base);
        if (mask>=64) result.addAll(mounts.get(SIDES[(mask>>6)-1]).getQuads(null,null,rand,ModelData.EMPTY,null));
        for (var d:SIDES) if ((mask & (1<<d.ordinal()))!=0)
            result.addAll(tips.get(d).getQuads(null,null,rand,ModelData.EMPTY,null));
        return result;
    }
}
