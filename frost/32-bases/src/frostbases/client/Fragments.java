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
import net.minecraft.core.particles.ParticleTypes;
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
                // A short dust wake makes the trajectory legible at the edge
                // of a shelter. No persistent emitters or extra network traffic.
                if(size>.44f && age<12 && (age&1)==0)
                    scene.addParticle(ParticleTypes.LARGE_SMOKE,at.x,at.y,at.z,0,.025,0);
                at=to;v=v.scale(.974).add(0,-.049,0);
            }else{
                var n=Vec3.atLowerCornerOf(hit.getDirection().getNormal());
                at=hit.getLocation().add(n.scale(size*.39));
                double speed=v.dot(n);
                if(size>.44f && age<19 && speed<-.24)
                    scene.addParticle(ParticleTypes.POOF,at.x,at.y,at.z,n.x*.09,n.y*.09,n.z*.09);
                v=v.subtract(n.scale(1.48*speed)).scale(.64);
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
        // A broad slab and a torn strip lead the spray. Vary directions
        // around the impact instead of throwing a flat ball of gravel.
        double start=r.nextDouble()*Math.PI*2;
        for(int i=0;i<count && AIR.size()<54;i++){
            boolean slab=i<2;
            boolean beam=event.material()==1 && (i&1)==0;
            Block mat=switch(event.material()){
                case 1->beam?Blocks.STRIPPED_DARK_OAK_LOG:Blocks.BLACKSTONE;
                case 2->(i&1)==0?Blocks.WEATHERED_COPPER:Blocks.POLISHED_BLACKSTONE;
                case 3->Blocks.LIGHT_BLUE_TERRACOTTA;
                default->(i&1)==0?Blocks.CRACKED_DEEPSLATE_BRICKS:Blocks.TUFF;
            };
            double angle=start+i*2.39996+r.nextDouble()*.22;
            double vx=Math.cos(angle),vz=Math.sin(angle);
            double speed=slab?.23+r.nextDouble()*.18:.12+r.nextDouble()*.34;
            double lift=slab?.49+r.nextDouble()*.21:.19+r.nextDouble()*.3;
            var center=Vec3.atCenterOf(event.origin()).add(vx*.29,.44,vz*.29);
            var vel=new Vec3(vx*speed,lift,vz*speed);
            float size=slab?.5f+r.nextFloat()*.28f:.16f+r.nextFloat()*.22f;
            float spin=(i%2==0?1:-1)*((slab?5:12)+r.nextFloat()*17f);
            AIR.add(new Chip(center,vel,size,spin,beam?.31f:slab?.42f:.76f,mat));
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
            float phase=c.v==Vec3.ZERO?0:c.age+partial;
            pose.mulPose(Axis.YP.rotationDegrees(phase*c.spin));
            pose.mulPose(Axis.XP.rotationDegrees(phase*(c.size>.42f?8:15)));
            pose.scale(scale,c.flat*scale,c.flat<.5f?scale*1.55f:scale);
            pose.translate(-.5,-.5,-.5);
            int light=c.age<4?LightTexture.FULL_BRIGHT:LevelRenderer.getLightColor(scene,p);
            mc.getBlockRenderer().renderSingleBlock(c.surface.defaultBlockState(),pose,buffers,light,OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}
