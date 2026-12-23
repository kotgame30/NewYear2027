package frostbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import frostbases.FrostBases;
import frostbases.Survey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = FrostBases.ID, value = Dist.CLIENT)
public final class SurveyRenderer {
    private static Survey survey;
    private static ClientLevel world;
    private static int remaining;

    public static void show(Survey packet) {
        world = Minecraft.getInstance().level;
        remaining = Math.min(2400, packet.ticks());
        survey = packet;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (survey == null) return;
        var mc = Minecraft.getInstance();
        if (world == null || mc.level != world || mc.player == null || world.dimension() != Level.OVERWORLD ||
            !mc.player.isAlive() || !mc.isPaused() && --remaining <= 0) {
            survey = null; world = null;
        }
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (survey == null || remaining <= 0 || world == null || Minecraft.getInstance().level != world ||
            event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        int r = survey.radius(), h = survey.height();
        if (r < 2 || r > 24 || h < 2 || h > 16) return;
        var eye = event.getCamera().getPosition();
        var origin = survey.origin();
        var pose = event.getPoseStack();
        var source = Minecraft.getInstance().renderBuffers().bufferSource();
        var lines = source.getBuffer(RenderType.lines());
        pose.pushPose();
        pose.translate(origin.getX() - eye.x, origin.getY() - eye.y, origin.getZ() - eye.z);
        float alpha = Math.min(1f, remaining / 28f);
        // Exact outer faces, not block centres. A continuous waist rail and one-block graduations
        // are readable on level ground. The top/bottom rails and upright posts describe the volume.
        LevelRenderer.renderLineBox(pose, lines, new AABB(-r, -h, -r, r+1, h+1, r+1), 1f, .69f, .2f, alpha);
        LevelRenderer.renderLineBox(pose, lines, -r, .035, -r, r+1, .08, r+1, 1f, .72f, .19f, alpha);
        // A thin rail at the observer's actual storey also works in a buried engine room.
        int here = net.minecraft.util.Mth.floor(eye.y)-origin.getY()-1;
        if (here!=0 && here>=-h && here<=h)
            LevelRenderer.renderLineBox(pose, lines, -r,here+.06,-r,r+1,here+.1,r+1,.49f,.95f,.91f,alpha);
        for (int side : new int[]{-r, r+1}) {
            for (int v = -r; v <= r+1; v++) {
                boolean corner = v == -r || v == r+1;
                double top = corner ? h+1 : (v == 0 || v == 1) ? 1.4 : (v+r)%5 == 0 ? .8 : .32;
                post(pose, lines, side, v, top, alpha);
                if (!corner) post(pose, lines, v, side, top, alpha);
            }
        }
        LevelRenderer.renderLineBox(pose, lines, -.012, -.012, -.012, 1.012, 1.012, 1.012, .54f, .93f, .91f, alpha);
        pose.popPose();
        source.endBatch(RenderType.lines());
    }
    private static void post(PoseStack pose, VertexConsumer lines, int x, int z, double height, float alpha) {
        LevelRenderer.renderLineBox(pose, lines, x-.018, .06, z-.018, x+.018, height, z+.018,
            1f, height > 1 ? .69f : .92f, height > 1 ? .14f : .69f, alpha);
    }
}
