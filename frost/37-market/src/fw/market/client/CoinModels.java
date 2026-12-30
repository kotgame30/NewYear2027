package fw.market.client;

import com.mojang.blaze3d.vertex.PoseStack;
import fw.market.Cash;
import fw.market.Market;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;

/** The existing LuckyGroundwork currency has an exact component contract with FrostBases.
 * Give it a separate model without changing a byte of the stack or overriding a pack's nugget art. */
@EventBusSubscriber(modid="frostmarket",value=Dist.CLIENT)
public final class CoinModels {
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("frostmarket","item/"+path);
    }
    private static final ModelResourceLocation BASE=ModelResourceLocation.inventory(ResourceLocation.withDefaultNamespace("gold_nugget"));
    private static final ModelResourceLocation COIN=ModelResourceLocation.standalone(id("lucky_coin"));

    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(()->ItemProperties.register(Market.walletItem(),
            ResourceLocation.fromNamespaceAndPath("frostmarket","fullness"),
            (stack,world,holder,seed)->Cash.fullness(Cash.inside(stack))*.25f));
    }

    private static final List<String> KEEPSAKES=List.of("bale_grinch","bale_sable","bale_beaver","bale_crow","bale_yeti","bale_walrus",
        "rainy_pack","house_reserve","paper_case","cigarette","grand_box","sealed_gift","claim_stamp");
    private static final java.util.Map<String,List<String>> MOTION=java.util.Map.of(
            "rainy_pack",List.of("pack_open"),
            "house_reserve",List.of("uncorked"),
            "cigarette",List.of("ember","ash"));
    private static int frame(String key,int t){
        return switch(key){
            case "rainy_pack"->t>=10?1:0;
            case "house_reserve"->t>=8?1:0;
            case "cigarette"->t>=26?2:t>=8?1:0;
            default->0;
        };
    }
    // A held prop can change mesh without changing its components or replacing the item in hand.
    private static BakedModel stage(BakedModel body,BakedModel icon){
        return new BakedModelWrapper<BakedModel>(body){
            @Override public BakedModel applyTransform(ItemDisplayContext context,PoseStack pose,boolean left){
                return (context==ItemDisplayContext.GUI?icon:originalModel).applyTransform(context,pose,left);
            }
        };
    }
    @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) {
        for(var group:MOTION.values())for(var name:group)event.register(ModelResourceLocation.standalone(id(name)));
        event.register(COIN);
        for(String key:KEEPSAKES)event.register(ModelResourceLocation.standalone(id(key+"_icon")));
    }
    @SubscribeEvent public static void bake(ModelEvent.ModifyBakingResult event) {
        var models=event.getModels();
        for(String key:KEEPSAKES){
            var inv=ModelResourceLocation.inventory(ResourceLocation.fromNamespaceAndPath("frostmarket",key));
            var body=models.get(inv);
            var art=models.get(ModelResourceLocation.standalone(id(key+"_icon")));
            if(body==null||art==null)continue;
            var names=MOTION.get(key);
            if(names==null){models.put(inv,stage(body,art));continue;}
            var frames=new ArrayList<BakedModel>();frames.add(stage(body,art));
            for(var name:names){
                var mesh=models.get(ModelResourceLocation.standalone(id(name)));
                frames.add(mesh==null?frames.getFirst():stage(mesh,art));
            }
            models.put(inv,new BakedModelWrapper<BakedModel>(frames.getFirst()){
                private final ItemOverrides motion=new ItemOverrides(){
                    @Override public BakedModel resolve(BakedModel ignored,ItemStack item,ClientLevel world,LivingEntity who,int seed){
                        int phase=who!=null&&who.isUsingItem()&&who.getUseItem()==item?
                            frame(key,who.getTicksUsingItem()):0;
                        return frames.get(phase);
                    }
                };
                @Override public ItemOverrides getOverrides(){return motion;}
            });
        }
        var original=models.get(BASE);
        var icon=models.get(COIN);
        if(original==null||icon==null)return;
        var mint=new Die(icon,event.getTextureGetter());
        models.put(BASE,new BakedModelWrapper<BakedModel>(original) {
            private final ItemOverrides variants=new ItemOverrides(){
                @Override public BakedModel resolve(BakedModel ignored,ItemStack stack,ClientLevel world,LivingEntity entity,int seed){
                    if(Cash.isCoin(stack))return mint;
                    return original.getOverrides().resolve(original,stack,world,entity,seed);
                }
            };
            @Override public ItemOverrides getOverrides(){return variants;}
        });
    }

    /** Bake once per resource reload. The inventory gets its own, deliberately simpler pixel silhouette.
     * Held, dropped and framed coins share the solid two-sided mesh, as does the Shift inspection. */
    private static final class Die extends BakedModelWrapper<BakedModel> {
        final BakedModel icon;
        Die(BakedModel icon,Function<Material,TextureAtlasSprite> textures) {
            super(strike(icon,textures));
            this.icon=icon;
        }
        @Override public BakedModel applyTransform(ItemDisplayContext context,PoseStack pose,boolean left) {
            return (context==ItemDisplayContext.GUI?icon:originalModel).applyTransform(context,pose,left);
        }
    }

    private static final int SIDES=32;
    private static final float STEP=(float)(2*Math.PI/SIDES);
    private record Vertex(float x,float y,float z,float u,float v) {}
    private static final class Stamp {
        private final TextureAtlasSprite face;
        private final int sign;
        private final List<BakedQuad> mesh;
        Stamp(TextureAtlasSprite face,int sign,List<BakedQuad> mesh) {
            this.face=face;this.sign=sign;this.mesh=mesh;
        }
        private Vertex at(int step,float radius,float height) {
            float a=(step%SIDES)*STEP;
            float x=radius*(float)Math.cos(a),y=radius*(float)Math.sin(a);
            return new Vertex(.5f+.49f*x,.5f+.49f*y,.5f+height*sign,.5f+sign*.498f*x,.5f-.498f*y);
        }
        void press(){
            for(int i=0;i<SIDES;i+=2)
                quad(mesh,face,at(0,0,.043f),at(i,.695f,.043f),at(i+1,.695f,.043f),at(i+2,.695f,.043f),sign);
            band(.695f,.043f,.77f,.063f);
            band(.77f,.063f,.935f,.063f);
            band(.935f,.063f,1,.038f);
        }
        private void band(float r0,float h0,float r1,float h1) {
            for(int i=0;i<SIDES;i++)
                quad(mesh,face,at(i,r0,h0),at(i,r1,h1),at(i+1,r1,h1),at(i+1,r0,h0),sign);
        }
    }

    private static BakedModel strike(BakedModel icon,Function<Material,TextureAtlasSprite> textures) {
        var faces=new ArrayList<BakedQuad>();
        var heads=textures.apply(new Material(InventoryMenu.BLOCK_ATLAS,id("mint_heads")));
        var tails=textures.apply(new Material(InventoryMenu.BLOCK_ATLAS,id("mint_tails")));
        var edge=textures.apply(new Material(InventoryMenu.BLOCK_ATLAS,id("mint_edge")));
        var front=new Stamp(heads,1,faces);
        front.press();
        new Stamp(tails,-1,faces).press();
        for(int i=0;i<SIDES;i++){
            var a=front.at(i,1,0);var b=front.at(i+1,1,0);
            quad(faces,edge,new Vertex(a.x,a.y,.538f,.003f,.006f),new Vertex(a.x,a.y,.462f,.003f,.994f),
                new Vertex(b.x,b.y,.462f,.997f,.994f),new Vertex(b.x,b.y,.538f,.997f,.006f),1);
        }
        var cull=new EnumMap<Direction,List<BakedQuad>>(Direction.class);
        for(var direction:Direction.values())cull.put(direction,List.of());
        return new SimpleBakedModel(List.copyOf(faces),cull,false,false,true,icon.getParticleIcon(),icon.getTransforms(),ItemOverrides.EMPTY);
    }

    private static void quad(List<BakedQuad> mesh,TextureAtlasSprite sprite,Vertex a,Vertex b,Vertex c,Vertex d,int side) {
        var out=new QuadBakingVertexConsumer();
        float dx=b.x-a.x,dy=b.y-a.y,dz=b.z-a.z,ex=c.x-a.x,ey=c.y-a.y,ez=c.z-a.z;
        float x=dy*ez-dz*ey,y=dz*ex-dx*ez,z=dx*ey-dy*ex;
        float k=side/(float)Math.sqrt(x*x+y*y+z*z);
        x*=k;y*=k;z*=k;
        out.setSprite(sprite);
        out.setDirection(Direction.getNearest(x,y,z));
        for(Vertex p:side>0?new Vertex[]{a,b,c,d}:new Vertex[]{d,c,b,a}){
            out.addVertex(p.x,p.y,p.z).setColor(255,255,255,255).setUv(sprite.getU(p.u),sprite.getV(p.v))
                .setUv1(0,0).setUv2(0,0).setNormal(x,y,z);
        }
        mesh.add(out.bakeQuad());
    }
}
