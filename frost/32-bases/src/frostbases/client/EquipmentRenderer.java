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
    private enum Part { BASE, HEAD, CONTROL, CASE, LEFT, RIGHT, RING, WHEEL,
                       PISTON_LEFT, PISTON_RIGHT, INDEX, FOLLOWER, FLAG, FLAG_ON, FLAG_FAULT }
    private static final ModelResourceLocation[][][] MODELS =
        new ModelResourceLocation[3][Part.values().length][Node.Display.values().length];

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(FrostBases.NODE.get(), ctx -> new EquipmentRenderer());
        LockTravel.onDisplay(EquipmentRenderer::setNotch);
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
    private final DisplayBounds<Node> bounds=new DisplayBounds<>(EquipmentRenderer::envelope);
    @Override public AABB getRenderBoundingBox(Node n){return bounds.forNode(n);}
    private static AABB envelope(Node n) {
        var box = new AABB(n.getBlockPos());
        if (!n.tall()) return box.inflate(.20);
        var side = n.facing().getCounterClockWise();
        return box.expandTowards(n.core() ? 0 : side.getStepX(), 1, n.core() ? 0 : side.getStepZ()).inflate(.45);
    }
    private static void draw(Node n, Part part, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        var ref=MODELS[n.series().ordinal()][part.ordinal()][n.display().ordinal()];
        FacingMesh.draw(n,ref,pose.last(),buf,light,overlay);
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
            if(near(n,24))WorkshopTheatre.core(n,partial,pose,buf,light,overlay);
            draw(n, Part.BASE, pose, buf, light, overlay);
            pose.translate(0, 1, 0);
            draw(n, Part.HEAD, pose, buf, light, overlay);
            double power=PolarMotion.voltage(n,partial);
            boolean alert=n.display()==Node.Display.ALARM;
            boolean broken=n.display()==Node.Display.DAMAGED;
            float age=(n.getLevel().getGameTime()%3600)+partial;
            if(near(n,27)) {
                pose.pushPose();
                pose.translate(0,(power-1)*.92/16,0);
                draw(n,Part.FLAG,pose,buf,light,overlay);
                if(power>.93) {
                    if(broken || alert) {
                        if(broken || age%12<8)draw(n,Part.FLAG_FAULT,pose,buf,LightTexture.FULL_BRIGHT,overlay);
                    } else draw(n,Part.FLAG_ON,pose,buf,LightTexture.FULL_BRIGHT,overlay);
                }
                pose.popPose();
            }
            float target=broken?-71f:alert?31f+(float)Math.sin(age*.65)*8:5;
            float a=(float)(-45+(target+45)*power);
            double x=.5;
            if (n.series()==EquipmentSeries.STANDARD) {
                a=PolarMotion.core(n,partial,pose,buf,light,overlay,power);
                x=2.94/16;
            }
            double dial=switch(n.series()) {
                case DESPICABLE -> 12.21;
                case PHINEAS -> 6.02;
                case STANDARD -> 8.73;
            };
            pose.translate(x, dial/16, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(a));
            pose.translate(-x, -dial/16, 0);
            draw(n, Part.CONTROL, pose, buf, light, overlay);
        } else {
            if (n.tall()) pose.translate(-1, 0, 0);
            else pose.scale(.5f, .5f, 1);
            vault(n, partial, pose, buf, light, overlay);
        }
        pose.popPose();
    }
    private static boolean near(Node n,double blocks) {
        return n.getBlockPos().closerToCenterThan(
            Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(),blocks);
    }
    private static float smooth(float x) {
        x = Math.clamp(x, 0f, 1f);
        return x*x*(3-2*x);
    }
    // Nothing advances without ratchet events from a paid, live attempt. The
    // server sends at most one turn in twelve. It never sends inventory data.
    private record Spring(long changed, float from, float target) {
        float sample(long tick, float partial) {
            float t=(tick-changed+partial)/(target==0 ? 5 : 3);
            return from+(target-from)*smooth(t);
        }
    }
    private static final Map<Node, Spring> INDEX = new WeakHashMap<>();
    private static void setNotch(Node n,int step) {
        long tick=n.getLevel().getGameTime();
        Spring previous=INDEX.get(n);
        float from=previous==null ? 0 : previous.sample(tick,0);
        INDEX.put(n,new Spring(tick,from,(float)step/LockTravel.STEPS));
    }
    private static float lockLoad(Node n,float partial) {
        Spring spring=INDEX.get(n);
        if (spring==null) return 0;
        long tick=n.getLevel().getGameTime();
        if (n.open() || tick<spring.changed()) {
            INDEX.remove(n);
            return 0;
        }
        // A player who stepped away can miss the reset event. A closed
        // mechanism releases even then, on the ordinary public display change.
        if (n.display()!=Node.Display.ALARM && spring.target()>0) {
            setNotch(n,0);
            spring=INDEX.get(n);
        }
        float load=spring.sample(tick,partial);
        if (spring.target()==0 && tick-spring.changed()>=5) INDEX.remove(n);
        return load;
    }
    private static void vault(Node n, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        float t = n.phase(partial);
        float load=lockLoad(n,partial);
        float rotate=smooth(t/.28f), travel=smooth((t-.23f)/.21f), swing=smooth((t-.44f)/.56f);
        float jiggle=n.display()==Node.Display.ALARM
            ? (float)Math.sin((n.getLevel().getGameTime()%360 + partial)*1.5) : 0;
        float read=n.open() && n.display()==Node.Display.BREACHED ? 1 : Math.max(rotate,load);
        pose.pushPose();
        pose.scale(2, 2, 1);
        draw(n, Part.CASE, pose, buf, light, overlay);
        pose.popPose();
        WorkshopTheatre.vault(n,partial,pose,buf,light,overlay,read);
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
            pose.pushPose();
            float slide=switch(n.series()) {
                case STANDARD -> smooth((t-.065f)/.18f);
                case DESPICABLE -> {
                    float slidePhase=smooth((t-.085f)/.25f);
                    yield slidePhase+.1f*(float)Math.sin(slidePhase*Math.PI*4);
                }
                case PHINEAS -> smooth((t-.04f-.095f*i)/.17f);
            };
            double stroke=1.27*slide+.31*load+.038*jiggle;
            pose.translate((i==0?1:-1)*stroke/16,0,0);
            draw(n, i==0 ? Part.PISTON_RIGHT : Part.PISTON_LEFT, pose, buf, light, overlay);
            pose.popPose();
            if (i==0 && near(n,28)) {
                // Twelve steps of the one observable lock. Its secondary
                // drive turns with the notches, then runs free on opening.
                float turn=switch(n.series()){
                    case STANDARD -> -180;
                    case DESPICABLE -> 322;
                    case PHINEAS -> -360;
                };
                pose.pushPose();
                pose.translate(3.79/16,6.06/16,0);
                pose.mulPose(Axis.ZP.rotationDegrees(turn*read+jiggle*4));
                pose.translate(-3.79/16,-6.06/16,0);
                draw(n,Part.FOLLOWER,pose,buf,light,overlay);
                pose.popPose();
            }
            if (i == 1) {
                pose.translate(travel * 2.8/16, 0, 0);
                draw(n, Part.RING, pose, buf, light, overlay);
                pose.pushPose();
                pose.translate(.5,3.08/16,0);
                float needle=read*180+jiggle*(4+7*load);
                if (n.series()==EquipmentSeries.PHINEAS) needle+=12*(float)Math.sin(read*4*Math.PI);
                pose.mulPose(Axis.ZP.rotationDegrees(needle));
                pose.translate(-.5,-3.08/16,0);
                draw(n,Part.INDEX,pose,buf,light,overlay);
                pose.popPose();
                pose.translate(.5, 7.3/16, 0);
                float degrees = switch (n.series()) {
                    case STANDARD -> 112*rotate;
                    case DESPICABLE -> 152*rotate + 13*(float)Math.sin(rotate*Math.PI*3);
                    case PHINEAS -> -189*rotate;
                };
                degrees += 4f*jiggle+12*load;
                pose.mulPose(Axis.ZP.rotationDegrees(degrees));
                pose.translate(-.5, -7.3/16, 0);
                draw(n, Part.WHEEL, pose, buf, light, overlay);
            }
            pose.popPose();
        }
    }
}
