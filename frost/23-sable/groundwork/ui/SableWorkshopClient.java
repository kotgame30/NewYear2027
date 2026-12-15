package groundwork.ui;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import groundwork.SableTailor;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Scenery is decorative only. Collision and scene actions remain server-owned. */
@EventBusSubscriber(modid="luckygroundwork",value=Dist.CLIENT)
public final class SableWorkshopClient {
    private static final double BX=1702.5,BZ=-1548.55,SX=1706,SZ=-1549.5,FLOOR=80,BENCH=81.058,SHELF=80.906;
    private static final AABB WORKSHOP=new AABB(1699,78,-1553,1710,88,-1542);
    private static final ResourceLocation EMPTY=id("animations/sable_workshop/static.animation.json");
    private record Placement(String id,double x,double y,double z,float yaw,float scale,float pitch){
        Placement(String id,double x,double y,double z,float yaw,float scale){this(id,x,y,z,yaw,scale,0);}
    }
    private static final Placement[] DECORATIONS={
        new Placement("workbench",BX,FLOOR,BZ,0,.70f),new Placement("stool",1702.5,FLOOR,-1547.5,0,1),
        new Placement("shelf",SX,FLOOR,SZ,0,1),new Placement("stove",1707.5,FLOOR,-1544.5,-90,1),
        new Placement("kettle",1707.5,FLOOR+13.77/16,-1544.5,-90,.9f),
        new Placement("runner",1704.7,FLOOR+.025,-1546,0,1),
        new Placement("spool_sage",1701.98,BENCH,-1548.70,0,.68f),
        new Placement("spool_russet",1701.75,BENCH,-1548.72,0,.6f),
        new Placement("spool_cream",1701.77,BENCH,-1548.48,16,.68f),
        new Placement("scissors",1703.01,BENCH,-1548.36,45,.61f),
        new Placement("sewing_pattern",1702.8,81.97,-1550.98,0,1.3f,90),
        new Placement("folded_cloth",1701.67,BENCH,-1548.59,8,.50f),
        new Placement("cloth_roll",1702.03,BENCH,-1548.85,18,.56f),
        new Placement("leather_swatch",1703.04,BENCH,-1548.74,-12,.60f),
        new Placement("bag_expanded",1706.49,SHELF,-1549.47,12,.75f),
        new Placement("lantern",1701.37,81.56,-1549.61,0,.78f)
    };
    private static final Map<String,PropRenderer> MODELS=new HashMap<>();
    private static final ByteBufferBuilder BUFFER=new ByteBufferBuilder(262144);
    private static final MultiBufferSource.BufferSource SOURCE=MultiBufferSource.immediate(BUFFER);
    private static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath("luckygroundwork",path);}
    private static final class Prop implements GeoAnimatable {
        private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
        @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
        @Override public void registerControllers(AnimatableManager.ControllerRegistrar registrar){}
        @Override public double getTick(Object object){return 0;}
    }
    private static final class PropModel extends GeoModel<Prop> {
        private final ResourceLocation geo,tex;
        private PropModel(String name){geo=id("geo/sable_workshop/"+name+".geo.json");tex=id("textures/sable_workshop/"+name+"_albedo.png");}
        @Override public ResourceLocation getModelResource(Prop p){return geo;}
        @Override public ResourceLocation getTextureResource(Prop p){return tex;}
        @Override public ResourceLocation getAnimationResource(Prop p){return EMPTY;}
    }
    private static final class PropRenderer extends GeoObjectRenderer<Prop> {
        final Prop prop=new Prop();
        final PropModel assets;
        private PropRenderer(String name){this(new PropModel(name));}
        private PropRenderer(PropModel model){super(model);assets=model;}
    }
    private static void draw(PoseStack stack,Minecraft mc,Vec3 camera,Placement p,float partial){
        var renderer=MODELS.computeIfAbsent(p.id,PropRenderer::new);
        if(!GeckoLibCache.getBakedModels().containsKey(renderer.assets.geo))return;
        stack.pushPose();
        try {
            stack.translate(p.x-camera.x,p.y-camera.y,p.z-camera.z);
            stack.mulPose(Axis.YP.rotationDegrees(p.yaw));
            if(p.pitch!=0)stack.mulPose(Axis.XP.rotationDegrees(p.pitch));
            stack.scale(p.scale,p.scale,p.scale);
            // GeoObjectRenderer centers standalone items at (.5,.51,.5); our anchors already use world coordinates.
            stack.translate(-.5,-.51,-.5);
            int light=LevelRenderer.getLightColor(mc.level,BlockPos.containing(p.x,p.y+.25,p.z));
            renderer.render(stack,renderer.prop,SOURCE,null,null,light,partial);
        } finally {stack.popPose();}
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||mc.level.dimension()!=Level.OVERWORLD)return;
        Vec3 camera=e.getCamera().getPosition();
        if(camera.distanceToSqr(BX,FLOOR,BZ)>38*38)return;
        var actors=mc.level.getEntitiesOfClass(SableTailor.class,WORKSHOP,SableTailor::isAlive);
        if(actors.isEmpty())return;
        SableTailor npc=actors.get(0);
        PoseStack stack=e.getPoseStack();
        float partial=e.getPartialTick().getGameTimeDeltaPartialTick(false);
        try {
            for(var p:DECORATIONS)draw(stack,mc,camera,p,partial);
            int scene=npc.scene();
            if(scene!=3)draw(stack,mc,camera,new Placement("bag_closed",1705.56,SHELF,-1549.5,-10,.74f),partial);
            boolean stitching=scene==0||scene==5||scene==10;
            String benchBag=scene==9?"bag_expanded":((stitching||scene==7)?"bag_open":"bag_closed");
            if(scene!=4)draw(stack,mc,camera,new Placement(benchBag,1702.5,BENCH,-1548.57,8,.78f),partial);
            double needleY=BENCH+.11+(stitching?.075+.075*Math.sin((npc.tickCount+partial)*.30):0);
            draw(stack,mc,camera,new Placement("needle_thread",1702.34,needleY,-1548.36,8,.53f),partial);
            if(scene==3||scene==4){
                float yaw=Mth.rotLerp(partial,npc.yRotO,npc.getYRot());
                double a=Math.toRadians(yaw);
                double x=Mth.lerp(partial,npc.xo,npc.getX())-Math.sin(a)*.59;
                double z=Mth.lerp(partial,npc.zo,npc.getZ())+Math.cos(a)*.59;
                double y=Mth.lerp(partial,npc.yo,npc.getY())+.83;
                draw(stack,mc,camera,new Placement(scene==3?"bag_closed":"bag_expanded",x,y,z,-yaw,.65f),partial);
            }
        }finally{SOURCE.endBatch();}
    }
}