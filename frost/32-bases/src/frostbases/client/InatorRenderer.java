package frostbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import frostbases.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ModelEvent;

/** The "self-destruct" gag lives entirely on clients. No fake damage, HUD or chat. */
final class InatorRenderer {
    private static final Map<String,ModelResourceLocation> PARTS = new HashMap<>();
    private static final WeakHashMap<BlockEntity,Long> FIRED = new WeakHashMap<>();
    static void register(ModelEvent.RegisterAdditional event) {
        for (String id:List.of("collar","button","spring","one","two","three","flag0","flag1","flag2","flag3","flag4")) {
            var key=ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("frostbases","block/power/gag_"+id));
            PARTS.put(id,key);
            event.register(key);
        }
        InatorButton.onDisplay(be->FIRED.put(be,be.getLevel().getGameTime()));
    }
    static void tick() {
        if (FIRED.isEmpty() || Minecraft.getInstance().isPaused()) return;
        var level=Minecraft.getInstance().level;
        if (level==null) { FIRED.clear(); return; }
        var entries=FIRED.entrySet().iterator();
        while (entries.hasNext()) {
            var e=entries.next();
            var n=e.getKey();
            var fit=InatorButton.fitting(n);
            int t=(int)(level.getGameTime()-e.getValue());
            if (n==null || n.isRemoved() || fit==null || n.getLevel()!=level || t>=74 || t<0) { entries.remove(); continue; }
            var face=InatorButton.facing(n);
            var horizontal=face.getAxis().isVertical() ? Direction.WEST : face.getCounterClockWise();
            var vertical=face.getAxis().isVertical() ? (face==Direction.UP ? Direction.SOUTH : Direction.NORTH) : Direction.UP;
            var side=Vec3.atLowerCornerOf(horizontal.getNormal());
            var v=Vec3.atCenterOf(n.getBlockPos())
                .add(Vec3.atLowerCornerOf(face.getNormal()).scale(.65-fit.z()/16))
                .add(side.scale((fit.x()-8)/16)).add(Vec3.atLowerCornerOf(vertical.getNormal()).scale((fit.y()-8)/16));
            if (t==1 || t==13 || t==25) level.playLocalSound(v.x,v.y,v.z,SoundEvents.NOTE_BLOCK_BIT.value(),
                SoundSource.BLOCKS,.56f,.59f+t*.037f,false);
            if (t==36) {
                var sound=switch(fit.gag()) {
                    case 0 -> SoundEvents.CHICKEN_EGG;
                    case 1 -> SoundEvents.FIREWORK_ROCKET_TWINKLE;
                    case 2 -> SoundEvents.SLIME_JUMP_SMALL;
                    case 3 -> SoundEvents.NOTE_BLOCK_BANJO.value();
                    default -> SoundEvents.VILLAGER_NO;
                };
                level.playLocalSound(v.x,v.y,v.z,sound,SoundSource.BLOCKS,.62f,1.14f,false);
                var particles=switch(fit.gag()) {
                    case 0 -> ParticleTypes.POOF;
                    case 1 -> ParticleTypes.ELECTRIC_SPARK;
                    case 2 -> ParticleTypes.CLOUD;
                    case 3 -> ParticleTypes.NOTE;
                    default -> ParticleTypes.WITCH;
                };
                var rng=level.getRandom();
                // Leave the punchline on the flag readable. Notes are already very large.
                int count=fit.gag()==3?2:5;
                for (int i=0;i<count;i++) {
                    var q=v.add(side.scale((i%2==0?1:-1)*(.18+rng.nextDouble()*.1)));
                    level.addParticle(particles,q.x,q.y+rng.nextDouble()*.11,q.z,
                        fit.gag()==3?.17+i*.45:rng.nextGaussian()*.04,.047+rng.nextDouble()*.045,rng.nextGaussian()*.04);
                }
            }
        }
    }
    private static void piece(BlockEntity n,String key,PoseStack pose,MultiBufferSource out,int light,int overlay) {
        var mc=Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),out.getBuffer(Sheets.cutoutBlockSheet()),
            n.getBlockState(),mc.getModelManager().getModel(PARTS.get(key)),1,1,1,light,overlay);
    }
    static void draw(BlockEntity n,float partial,PoseStack pose,MultiBufferSource out,int light,int overlay) {
        var fit=InatorButton.fitting(n);
        if (fit==null) return;
        var face=InatorButton.facing(n);
        double t=FIRED.containsKey(n) ? n.getLevel().getGameTime()-FIRED.get(n)+partial : -1;
        pose.pushPose();
        pose.translate(.5,.5,.5);
        if (face.getAxis().isVertical()) pose.mulPose(Axis.XP.rotationDegrees(face==Direction.UP?90:-90));
        else pose.mulPose(Axis.YP.rotationDegrees(180f-face.toYRot()));
        pose.translate((8-fit.x())/16,(fit.y()-8)/16,(fit.z()-8)/16);
        float s=(float)fit.size();
        pose.scale(s,s,s);
        pose.translate(-.5,-.5,-.5);
        piece(n,"collar",pose,out,light,overlay);
        pose.pushPose();
        boolean winding=t>=0 && t<36;
        if (winding) pose.translate(0,0,.048);
        piece(n,"button",pose,out,winding?LightTexture.FULL_BRIGHT:light,overlay);
        if (winding) piece(n,t<12?"three":t<24?"two":"one",pose,out,LightTexture.FULL_BRIGHT,overlay);
        pose.popPose();
        if (t>=36 && t<74) {
            double elapsed=t-36;
            float opened=(float)Math.min(1,Math.min(elapsed/4,(74-t)/7));
            pose.translate(.5,.5,.37);
            pose.mulPose(Axis.ZP.rotationDegrees((float)(-12+32*Math.sin(elapsed*.615)*Math.exp(-elapsed*.09))));
            pose.scale(1,Math.max(.01f,opened),1);
            pose.translate(-.5,-.5,-.5);
            piece(n,"spring",pose,out,light,overlay);
            piece(n,"flag"+fit.gag(),pose,out,LightTexture.FULL_BRIGHT,overlay);
        }
        pose.popPose();
    }
}
