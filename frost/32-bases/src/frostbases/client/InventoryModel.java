package frostbases.client;

import com.google.common.collect.ImmutableList;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import frostbases.FrostBases;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import org.joml.Matrix4f;

/**
 * An ordinary slot always sees the same side of an item. Discard only the
 * triangles that its culling render type would reject after full submission.
 * No icon texture, atlas copy, item components or world state are retained.
 */
final class InventoryModel extends BakedModelWrapper<BakedModel> {
    private final ItemOverrides variants;
    private BakedModel icon;

    static void bake(ModelEvent.ModifyBakingResult event){
        event.getModels().replaceAll((key,model)->
            ModelResourceLocation.INVENTORY_VARIANT.equals(key.variant()) &&
            FrostBases.ID.equals(key.id().getNamespace()) && eligible(model) ?
                new InventoryModel(model) : model);
    }
    private static boolean eligible(BakedModel m){
        return m!=null && m.getClass()==SimpleBakedModel.class && m.isGui3d()
            && m.getOverrides().getClass()==ItemOverrides.class;
    }
    private InventoryModel(BakedModel base){
        super(base);
        var original=base.getOverrides();
        // Keep exactly the game's predicate resolution, including charge
        // levels, antennas and series. Never key a cache by a mutable stack.
        variants=original.getOverrides().isEmpty()?original:new ItemOverrides(){
            private final IdentityHashMap<BakedModel,InventoryModel> choices=new IdentityHashMap<>();
            @Override public ImmutableList<BakedOverride> getOverrides(){return original.getOverrides();}
            @Override public BakedModel resolve(BakedModel model,ItemStack stack,ClientLevel world,LivingEntity entity,int seed){
                var chosen=original.resolve(model,stack,world,entity,seed);
                if(chosen==model || !RenderSystem.isOnRenderThread() || !eligible(chosen))return chosen;
                return choices.computeIfAbsent(chosen,InventoryModel::new);
            }
        };
    }
    @Override public ItemOverrides getOverrides(){return variants;}

    private static boolean aligned(Matrix4f m,boolean flip){
        return m.m00()>0 && (flip?m.m11()<0:m.m11()>0) &&
            m.m01()==0 && m.m02()==0 && m.m10()==0 && m.m12()==0 &&
            m.m20()==0 && m.m21()==0 && m.m03()==0 && m.m13()==0 && m.m23()==0 && m.m33()==1;
    }
    @Override public BakedModel applyTransform(ItemDisplayContext context,PoseStack pose,boolean left){
        // GuiGraphics and the orthographic projection both flip Y. Other
        // callers (including spinning world previews) retain the full model.
        boolean slot=context==ItemDisplayContext.GUI && !left && RenderSystem.isOnRenderThread() &&
            aligned(pose.last().pose(),true) && aligned(RenderSystem.getProjectionMatrix(),true) &&
            aligned(RenderSystem.getModelViewMatrix(),false);
        var drawn=originalModel.applyTransform(context,pose,left);
        if(!slot || drawn!=originalModel)return drawn;
        if(icon==null){
            var pass=new Visible(drawn);
            icon=pass.saved>=12?pass:drawn;
        }
        return icon;
    }

    private static final class Visible extends BakedModelWrapper<BakedModel> {
        private final List<BakedModel> passes=List.of(this);
        private final List<List<BakedQuad>> buckets=new ArrayList<>(7);
        private int saved;
        Visible(BakedModel base){
            super(base);
            var view=new PoseStack();
            base.getTransforms().getTransform(ItemDisplayContext.GUI).apply(false,view);
            var random=RandomSource.create(42);
            for(var side:Direction.values())collect(side,view.last().pose(),random);
            collect(null,view.last().pose(),random);
        }
        private void collect(Direction side,Matrix4f m,RandomSource random){
            var original=originalModel.getQuads(null,side,random);
            if(original.isEmpty()){buckets.add(original);return;}
            var kept=new ArrayList<BakedQuad>();
            for(var q:original){
                var v=q.getVertices();
                if(q.getClass()==BakedQuad.class && v.length==32 &&
                    behind(m,v,8,16) && behind(m,v,16,24))saved++;
                else kept.add(q);
            }
            buckets.add(kept.size()==original.size()?original:List.copyOf(kept));
        }
        private static float delta(int[] v,int pos,int axis){
            return Float.intBitsToFloat(v[pos+axis])-Float.intBitsToFloat(v[axis]);
        }
        private static boolean behind(Matrix4f m,int[] v,int b,int c){
            float x=delta(v,b,0),y=delta(v,b,1),z=delta(v,b,2);
            float u=delta(v,c,0),w=delta(v,c,1),s=delta(v,c,2);
            float bx=m.m00()*x+m.m10()*y+m.m20()*z, by=m.m01()*x+m.m11()*y+m.m21()*z;
            float cx=m.m00()*u+m.m10()*w+m.m20()*s, cy=m.m01()*u+m.m11()*w+m.m21()*s;
            // Keep slivers and edge-on faces, even with subpixel rounding.
            return bx*cy-by*cx < -0.000002f;
        }
        @Override public List<BakedModel> getRenderPasses(ItemStack stack,boolean fabulous){
            if(!stack.hasFoil()){
                var types=originalModel.getRenderTypes(stack,fabulous);
                if(types.size()==1){
                    var type=types.getFirst();
                    if(type==Sheets.cutoutBlockSheet() || type==Sheets.solidBlockSheet() ||
                        type==Sheets.translucentCullBlockSheet() || type==Sheets.translucentItemSheet())return passes;
                }
            }
            return originalModel.getRenderPasses(stack,fabulous);
        }
        @Override public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource random){
            return state==null?buckets.get(side==null?6:side.ordinal()):originalModel.getQuads(state,side,random);
        }
    }
}
