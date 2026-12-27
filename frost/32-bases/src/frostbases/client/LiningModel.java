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
    // Crop a copy of the real wall quad to a rectangular face of a solid jamb.
    // Positions AND UV are interpolated in block space. Rotated logs retain
    // continuous grain, also on the inner returns. No shared vertex is mutated.
    private static BakedQuad crop(BakedQuad q,float[] lo,float[] hi){
        int[] old=q.getVertices(),v=old.clone();
        int stride=v.length/4;
        for(int i=0;i<4;i++){
            int index=i*stride;
            for(int axis=0;axis<3;axis++){
                float a=Float.intBitsToFloat(old[index+axis]);
                float b=lo[axis]+a*(hi[axis]-lo[axis]);
                v[index+axis]=Float.floatToRawIntBits(b);
            }
            for(int uv=4;uv<=5;uv++){
                float origin=Float.intBitsToFloat(old[index+uv]),result=origin;
                for(int j=1;j<=3;j+=2){
                    int next=(i+j)%4*stride;
                    for(int axis=0;axis<3;axis++){
                        float a=Float.intBitsToFloat(old[index+axis]);
                        float b=Float.intBitsToFloat(old[next+axis]);
                        if(Math.abs(b-a)<.00001f)continue;
                        float fraction=(Float.intBitsToFloat(v[index+axis])-a)/(b-a);
                        result+=fraction*(Float.intBitsToFloat(old[next+uv])-origin);
                    }
                }
                v[index+uv]=Float.floatToRawIntBits(result);
            }
        }
        return new BakedQuad(v,q.getTintIndex(),q.getDirection(),q.getSprite(),q.isShade(),q.hasAmbientOcclusion());
    }
    private record Well(List<BakedQuad> mesh,Direction front,RandomSource random,RenderType layer){
        private void face(BlockState block,Direction dir,float x,float y,float z,float X,float Y,float Z){
            boolean east=front.getAxis()==Direction.Axis.X;
            if(front.getAxisDirection()==Direction.AxisDirection.POSITIVE){float save=Z;Z=16-z;z=16-save;}
            float[] lo={east?z/16:x/16,y/16,east?x/16:z/16};
            float[] hi={east?Z/16:X/16,Y/16,east?X/16:Z/16};
            for(var quad:skin(block).getQuads(block,dir,random,ModelData.EMPTY,layer))mesh.add(crop(quad,lo,hi));
        }
        void rim(BlockState block,float outer,float inner,float z){
            float end=16-outer;
            face(block,front,outer,outer,z,inner,end,z);
            face(block,front,16-inner,outer,z,end,end,z);
            face(block,front,inner,outer,z,16-inner,inner,z);
            face(block,front,inner,16-inner,z,16-inner,end,z);
        }
        void returns(BlockState block,float a,float from,float to){
            boolean x=front.getAxis()==Direction.Axis.X;
            face(block,x?Direction.SOUTH:Direction.EAST,a,a,from,a,16-a,to);
            face(block,x?Direction.NORTH:Direction.WEST,16-a,a,from,16-a,16-a,to);
            face(block,Direction.UP,a,a,from,16-a,a,to);
            face(block,Direction.DOWN,a,16-a,from,16-a,16-a,to);
        }
        void fit(BlockState block,float edge,float depth){
            float lip=edge+.42f;
            var trim=Blocks.POLISHED_DEEPSLATE.defaultBlockState();
            var metal=Blocks.SMOOTH_STONE.defaultBlockState();
            rim(block,0,edge,0);
            returns(block,edge,0,.68f);
            rim(metal,edge,lip,.68f);
            returns(trim,lip,.68f,depth);
            // Square bosses on the recessed plate keep the small detectors
            // seated against the back of a heavy wall rather than floating.
            if(depth>11){
                rim(metal,lip,lip+.46f,depth-1.6f);
                returns(metal,lip+.46f,depth-1.6f,depth);
            }
            face(trim,front,lip,lip,depth,16-lip,16-lip,depth);
        }
    }
    private static BakedQuad slide(BakedQuad quad,Direction front,float shift){
        if(shift==0)return quad;
        int[] v=quad.getVertices().clone();
        for(int i=front.getAxis().ordinal();i<v.length;i+=v.length/4){
            float delta=shift/16*front.getAxisDirection().getStep();
            v[i]=Float.floatToRawIntBits(Float.intBitsToFloat(v[i])+delta);
        }
        return new BakedQuad(v,quad.getTintIndex(),quad.getDirection(),quad.getSprite(),quad.isShade(),quad.hasAmbientOcclusion());
    }
    private float shoulder(){
        return switch(type){
            case TRIP,BEAM -> 3.02f;
            case WATCH,GEOPHONE,BELL,DISPATCH -> 1.62f;
            case SEQUENCER,ESCAPE -> .72f;
            case METER -> .93f;
            default -> .52f;
        };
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
            if(!flush(q,front.getOpposite()))result.add(slide(q,front,type.insetShift()));
        if(face==null)new Well(result,front,rand,layer).fit(mat,shoulder(),depth()-type.insetShift());
        return result;
    }
}
