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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.*;

/** A wire wears six flush faces. A panel keeps its working face, dial and
 * animation in a lined recess. Meshes go into the chunk, never a separate
 * draw call per wire. ModelData is immutable and contains no live BE. */
final class LiningModel extends BakedModelWrapper<BakedModel> {
    private final PowerType type;
    private static final Direction[] SIDES=Direction.values();
    private LiningModel(BakedModel raw,PowerType t){super(raw);type=t;}
    static void bake(ModelEvent.ModifyBakingResult event){
        for(var type:PowerType.values()){
            if(!type.recess())continue;
            var id=ResourceLocation.fromNamespaceAndPath(FrostBases.ID,type.id());
            var wrappers=new IdentityHashMap<BakedModel,LiningModel>();
            for(var s:BuiltInRegistries.BLOCK.get(id).getStateDefinition().getPossibleStates()){
                if(!WallCover.lined(s))continue;
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(id,s),
                    (key,raw)->wrappers.computeIfAbsent(raw,m->new LiningModel(m,type)));
            }
        }
    }
    @Override public ModelData getModelData(BlockAndTintGetter view,BlockPos pos,BlockState s,ModelData incoming){
        return incoming==null?ModelData.EMPTY:incoming;
    }
    private static BlockState material(ModelData d){
        var finish=d.get(WallCover.SWATCH);
        return finish==null?Blocks.STONE_BRICKS.defaultBlockState():finish.lower();
    }
    private static BakedModel skin(BlockState s){
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(s);
    }
    @Override public TextureAtlasSprite getParticleIcon(ModelData data){
        return skin(material(data)).getParticleIcon(ModelData.EMPTY);
    }
    // Move one copied face at section rebuild time. Never modify a shared quad.
    private static BakedQuad offset(BakedQuad q,Direction d,float fraction){
        int[] v=q.getVertices().clone();
        int slot=d.getAxis().ordinal();
        float value=d.getAxisDirection()==Direction.AxisDirection.POSITIVE?1-fraction:fraction;
        for(int i=slot;i<v.length;i+=v.length/4)v[i]=Float.floatToRawIntBits(value);
        return new BakedQuad(v,q.getTintIndex(),q.getDirection(),q.getSprite(),q.isShade(),q.hasAmbientOcclusion());
    }
    private static boolean flush(BakedQuad q,Direction d){
        int[] v=q.getVertices();
        float plane=d.getAxisDirection()==Direction.AxisDirection.POSITIVE?1:0;
        for(int i=d.getAxis().ordinal();i<v.length;i+=v.length/4)
            if(Math.abs(Float.intBitsToFloat(v[i])-plane)>.0001f)return false;
        return true;
    }
    private float depth(){
        return switch(type){
            case TRIP,BEAM,GEOPHONE,METER -> 13.85f;
            case LENS,PERISCOPE,WATCH,DISPATCH,BELL,HORN -> 12.62f;
            case ESCAPE -> 9.84f;
            case SEQUENCER -> 6.58f;
            default -> 10.37f;
        };
    }
    @Override public List<BakedQuad> getQuads(BlockState s,Direction face,RandomSource rand,ModelData data,RenderType layer){
        if(!WallCover.lined(s))return super.getQuads(s,face,rand,data,layer);
        var mat=material(data);
        var model=skin(mat);
        if(type==PowerType.CABLE)return model.getQuads(mat,face,rand,ModelData.EMPTY,layer);
        var front=s.getValue(BlockStateProperties.HORIZONTAL_FACING);
        // Keep a full wall on both sides, above, below and behind the panel.
        if(face!=null && face!=front)return model.getQuads(mat,face,rand,ModelData.EMPTY,layer);
        var result=new ArrayList<BakedQuad>();
        for(var q:super.getQuads(s,face,rand,data,layer))
            if(!flush(q,front.getOpposite()))result.add(q);
        if(face==null){
            // The inner walls remain visible looking into a socket even if
            // vanilla culls the matching exterior face against adjacent stone.
            for(var side:SIDES)if(side.getAxis()!=front.getAxis())
                for(var q:model.getQuads(mat,side,rand,ModelData.EMPTY,layer))
                    result.add(offset(q,side,.998f));
            for(var q:model.getQuads(mat,front,rand,ModelData.EMPTY,layer))
                result.add(offset(q,front,depth()/16));
        }
        return result;
    }
}
