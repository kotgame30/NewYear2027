package frostbases.client;

import com.mojang.math.Axis;
import frostbases.Shock;
import frostbases.FrostBases;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

/** Short-lived, purely optical fragments. They have no game entity, drops or
 * pushes. Normal world depth and collision, no tickets or forced rendering. */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class Fragments {
    private static final ArrayList<Chip> AIR=new ArrayList<>(56);
    private static ClientLevel scene;
    private static final class Chip {
        Vec3 at,old,v;
        final Block surface;
        final float size,spin,flat;
        int age;
        Chip(Vec3 at,Vec3 v,float size,float spin,float flat,Block surface){
            this.old=this.at=at;this.v=v;this.size=size;this.spin=spin;this.flat=flat;this.surface=surface;
        }
        boolean move(){
            if(++age>=34)return false;
            old=at;
            if(v==Vec3.ZERO)return true;
            Vec3 to=at.add(v);
            if(!scene.hasChunkAt(BlockPos.containing(to)))return false;
            var hit=scene.clip(new ClipContext(at,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,Minecraft.getInstance().player));
            if(hit.getType()==HitResult.Type.MISS){
                at=to;v=v.scale(.966).add(0,-.045,0);
            }else{
                var n=Vec3.atLowerCornerOf(hit.getDirection().getNormal());
                at=hit.getLocation().add(n.scale(size*.39));
                double speed=v.dot(n);
                v=v.subtract(n.scale(1.43*speed)).scale(.62);
                if(v.lengthSqr()<.007 || age>23){v=Vec3.ZERO;age=Math.max(24,age);}
            }
            return true;
        }
    }
    public static void burst(Shock event){
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || mc.player.distanceToSqr(Vec3.atCenterOf(event.origin()))>33*33 ||
                !mc.level.hasChunkAt(event.origin()))return;
        if(scene!=mc.level){AIR.clear();scene=mc.level;}
        int count=switch(mc.options.particles().get()){
            case ALL->9;case DECREASED->5;case MINIMAL->0;
        };
        var r=scene.random;
        for(int i=0;i<count && AIR.size()<54;i++){
            boolean beam=event.material()==1 && (i&1)==0;
            Block mat=switch(event.material()){
                case 1->beam?Blocks.STRIPPED_DARK_OAK_LOG:Blocks.BLACKSTONE;
                case 2->(i&1)==0?Blocks.WEATHERED_COPPER:Blocks.POLISHED_BLACKSTONE;
                case 3->Blocks.LIGHT_BLUE_TERRACOTTA;
                default->(i&1)==0?Blocks.CRACKED_DEEPSLATE_BRICKS:Blocks.TUFF;
            };
            var center=Vec3.atCenterOf(event.origin()).add((r.nextFloat()-.5)*.8,.45,(r.nextFloat()-.5)*.8);
            var vel=new Vec3(.55*(r.nextFloat()-.5),.09+.24*r.nextFloat(),.55*(r.nextFloat()-.5));
            AIR.add(new Chip(center,vel,.12f+r.nextFloat()*.21f,(r.nextFloat()-.5f)*42,beam?.34f:.73f,mat));
        }
    }
    @SubscribeEvent public static void step(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();
        if(scene!=mc.level || mc.player==null){AIR.clear();scene=null;return;}
        if(!mc.isPaused())AIR.removeIf(chip->!chip.move());
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(AIR.isEmpty() || e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.level!=scene)return;
        var eye=e.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        var pose=e.getPoseStack();
        float partial=e.getPartialTick().getGameTimeDeltaPartialTick(true);
        for(var c:AIR){
            var v=c.old.lerp(c.at,partial);
            var p=BlockPos.containing(v);
            if(!scene.hasChunkAt(p) || eye.distanceToSqr(v)<.42)continue;
            var delta=v.subtract(eye);
            float scale=c.size*Math.min(1,(34-c.age-partial)/9f);
            pose.pushPose();
            pose.translate(delta.x,delta.y,delta.z);
            pose.mulPose(Axis.YP.rotationDegrees((c.age+partial)*c.spin));
            pose.mulPose(Axis.XP.rotationDegrees((c.age+partial)*13));
            pose.scale(scale,c.flat*scale,c.flat<.5f?scale*1.55f:scale);
            pose.translate(-.5,-.5,-.5);
            int light=c.age<4?LightTexture.FULL_BRIGHT:LevelRenderer.getLightColor(scene,p);
            mc.getBlockRenderer().renderSingleBlock(c.surface.defaultBlockState(),pose,buffers,light,OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}
