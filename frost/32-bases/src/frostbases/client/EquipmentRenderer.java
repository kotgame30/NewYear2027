package frostbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import frostbases.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

@EventBusSubscriber(modid = FrostBases.ID, value = Dist.CLIENT)
public final class EquipmentRenderer implements BlockEntityRenderer<Node> {
    private enum Part { BASE, HEAD, CONTROL, CASE, LEFT, RIGHT, RING, WHEEL }
    private static final ModelResourceLocation[][][] MODELS =
        new ModelResourceLocation[3][Part.values().length][Node.Display.values().length];

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(FrostBases.NODE.get(), ctx -> new EquipmentRenderer());
    }
    @SubscribeEvent public static void parts(ModelEvent.RegisterAdditional event) {
        Set<ModelResourceLocation> unique = new LinkedHashSet<>();
        for (EquipmentSeries series : EquipmentSeries.values()) for (Part part : Part.values()) {
            for (Node.Display display : Node.Display.values()) {
                String suffix = switch (part) {
                    case HEAD -> switch (display) {
                        case OFF -> "_off"; case DAMAGED -> "_fault"; case ALARM -> "_alarm"; default -> "";
                    };
                    case CASE -> switch (display) {
                        case ALARM -> "_alarm"; case BREACHED -> "_breached"; case SEALED -> "_sealed";
                        case OPEN -> "_open"; default -> "";
                    };
                    default -> "";
                };
                var path = "block/device/" + series.getSerializedName() + "_" +
                    part.name().toLowerCase(Locale.ROOT) + suffix;
                var loc = ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(FrostBases.ID, path));
                MODELS[series.ordinal()][part.ordinal()][display.ordinal()] = loc;
                unique.add(loc);
            }
        }
        unique.forEach(event::register);
    }
    @Override public int getViewDistance() { return 56; }
    @Override public AABB getRenderBoundingBox(Node n) {
        var box = new AABB(n.getBlockPos());
        if (!n.tall()) return box;
        var side = n.facing().getCounterClockWise();
        return box.expandTowards(n.core() ? 0 : side.getStepX(), 1, n.core() ? 0 : side.getStepZ());
    }
    private static void draw(Node n, Part part, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        var mc = Minecraft.getInstance();
        var ref = MODELS[n.series().ordinal()][part.ordinal()][n.display().ordinal()];
        var model = mc.getModelManager().getModel(ref);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buf.getBuffer(Sheets.cutoutBlockSheet()),
            n.getBlockState(), model, 1f, 1f, 1f, light, overlay);
    }
    @Override public void render(Node n, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        if (n.getLevel() == null || n.isRemoved()) return;
        InatorRenderer.draw(n,partial,pose,buf,light,overlay);
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180f - n.facing().toYRot()));
        pose.translate(-.5, 0, -.5);
        if (n.core()) {
            if (!n.tall()) pose.scale(1, .5f, 1);
            draw(n, Part.BASE, pose, buf, light, overlay);
            pose.translate(0, 1, 0);
            draw(n, Part.HEAD, pose, buf, light, overlay);
            float age = ((n.getLevel().getGameTime() + n.getBlockPos().asLong()) & 4095) + partial;
            float a = switch (n.display()) {
                case OFF -> -45f;
                case DAMAGED -> -71f;
                case ALARM -> 32f * (float)Math.sin(age * .65);
                default -> 9f * (float)Math.sin(age * .066);
            };
            if (n.series() == EquipmentSeries.DESPICABLE) {
                pose.translate(0, .014 * Math.sin(age * .23) * Math.min(1, Math.abs(a) / 10), 0);
            } else {
                pose.translate(.5, .456, 0);
                pose.mulPose(Axis.ZP.rotationDegrees(a));
                pose.translate(-.5, -.456, 0);
            }
            draw(n, Part.CONTROL, pose, buf, light, overlay);
        } else {
            if (n.tall()) pose.translate(-1, 0, 0);
            else pose.scale(.5f, .5f, 1);
            vault(n, partial, pose, buf, light, overlay);
        }
        pose.popPose();
    }
    private static float smooth(float x) {
        x = Math.clamp(x, 0f, 1f);
        return x*x*(3-2*x);
    }
    private static void vault(Node n, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        float t = n.phase(partial);
        float rotate = smooth(t / .28f), travel = smooth((t-.18f)/.24f), swing = smooth((t-.4f)/.6f);
        pose.pushPose();
        pose.scale(2, 2, 1);
        draw(n, Part.CASE, pose, buf, light, overlay);
        pose.popPose();
        // A centre wheel travels onto one leaf before the two rigid doors fold INWARD.
        // Even at full extension the entire mechanism remains inside the 2 x 2 x 1 box.
        for (int i = 0; i < 2; i++) {
            float pivot = (i == 0 ? 2.2f : 13.8f) / 8;
            pose.pushPose();
            pose.translate(pivot, 0, 3.6/16);
            pose.mulPose(Axis.YP.rotationDegrees((i == 0 ? -53f : 53f)*swing));
            pose.translate(-pivot, 0, -3.6/16);
            pose.scale(2, 2, 1);
            draw(n, i == 0 ? Part.RIGHT : Part.LEFT, pose, buf, light, overlay);
            if (i == 1) {
                pose.translate(travel * 2.8/16, 0, 0);
                draw(n, Part.RING, pose, buf, light, overlay);
                pose.translate(.5, 7.3/16, 0);
                float degrees = switch (n.series()) {
                    case STANDARD -> 112*rotate;
                    case DESPICABLE -> 152*rotate + 13*(float)Math.sin(rotate*Math.PI*3);
                    case PHINEAS -> -189*rotate;
                };
                if (n.display() == Node.Display.ALARM)
                    degrees += 4f * (float)Math.sin((n.getLevel().getGameTime()%360 + partial)*1.5);
                pose.mulPose(Axis.ZP.rotationDegrees(degrees));
                pose.translate(-.5, -7.3/16, 0);
                draw(n, Part.WHEEL, pose, buf, light, overlay);
            }
            pose.popPose();
        }
    }
}
