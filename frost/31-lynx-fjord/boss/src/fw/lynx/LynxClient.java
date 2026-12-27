package fw.lynx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@EventBusSubscriber(modid="frostlynx", bus=EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class LynxClient {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Lynx.TYPE.get(), Renderer::new);
    }

    private static boolean attack(String clip) {
        return Night.special(clip)||switch (clip) {
            case "arc", "pendulum", "vault", "snag" -> true;
            default -> false;
        };
    }

    private static final class Model extends DefaultedEntityGeoModel<Lynx> {
        Model() { super(ResourceLocation.fromNamespaceAndPath("frostlynx", "lynx_lamplighter")); }

        @Override public void setCustomAnimations(Lynx entity, long id, AnimationState<Lynx> state) {
            super.setCustomAnimations(entity, id, state);
            String clip=entity.clip();
            float p=state.getPartialTick();
            var bones=getAnimationProcessor();
            for(int i=0;i<3;i++){
                var badge=bones.getBone("clasp"+i);
                if(badge!=null)badge.setHidden(i>=entity.locks());
            }
            boolean cyclic=Footfall.cycle(clip);
            if(cyclic||attack(clip)||"defeat".equals(clip)){
                var baked=getAnimation(entity,"animation.lynx_lamplighter."+clip);
                if (baked==null)return;
                double key=cyclic?entity.stride.tick(clip,p):Combat.pose(clip,entity.clipTicks()+p);
                LynxClientPose.seek(baked,key,bones.getRegisteredBones(),bones::getBone);
                if(!cyclic)return;
                float air=entity.stride.hem(p),turn=entity.stride.sway(p);
                drag(bones.getBone("hem_l"),air*.59f,0,turn*.19f);
                drag(bones.getBone("hem_r"),air*.59f,0,turn*.19f);
                drag(bones.getBone("scarf_0"),0,air*.4f-turn*.55f,turn*.21f);
                drag(bones.getBone("scarf_1"),air*.25f,air*.52f-turn*.34f,turn*.38f);
            }
        }
        private void drag(GeoBone b,float x,float y,float z){
            if(b!=null)b.updateRotation(b.getRotX()+x,b.getRotY()+y,b.getRotZ()+z);
        }
    }

    private static final class Renderer extends GeoEntityRenderer<Lynx> {
        Renderer(EntityRendererProvider.Context context) {
            super(context, new Model());
            shadowRadius = .47f;
        }

        // A camera pointed at the landing zone may lose sight of the body.
        @Override public boolean shouldRender(Lynx entity, Frustum frustum, double x, double y, double z) {
            if(Hunt.active(entity.clip()))return true;
            double radius=Night.rush(entity.clip())?9:attack(entity.clip()) ? Combat.LAND_Z+Combat.LAND_R+.25 : 1.6;
            return super.shouldRender(entity, frustum, x, y, z) ||
                    entity.shouldRender(x, y, z) && frustum.isVisible(entity.getBoundingBoxForCulling()
                            .inflate(radius, 1.5, radius));
        }

        @Override public void render(Lynx entity, float yaw, float partial, PoseStack stack,
                                     MultiBufferSource source, int packedLight) {
            String clip=entity.clip();
            Vec3 start=attack(clip) ? entity.attackOrigin() : null;
            // Do not render stale pose offsets from incomplete spawn data.
            if (start==null || (!Hunt.active(clip)&&start.distanceToSqr(entity.position())>90) || entity.isInvisible()) {
                super.render(entity, yaw, partial, stack, source, packedLight);
                return;
            }
            float facing=entity.getYRot();
            // Warnings run on server ticks. Only the authored pose and trajectory use retimed ticks.
            double ticks=entity.clipTicks()+partial;
            // Remove only the network lerp for this draw. The server still owns all movement.
            stack.pushPose();
            try {
                stack.translate(start.x-Mth.lerp((double)partial,entity.xOld,entity.getX()),
                                start.y-Mth.lerp((double)partial,entity.yOld,entity.getY()),
                                start.z-Mth.lerp((double)partial,entity.zOld,entity.getZ()));
                if(Hunt.active(clip)){
                    Vec3 to=entity.destination();
                    HuntFX.draw(stack,source,entity,start,to,ticks);
                    Vec3 q=Hunt.path(clip,start,to,ticks).subtract(start);
                    stack.translate(q.x,q.y,q.z);
                    if(clip.equals("flurry")&&ticks>5&&ticks<31 || clip.equals("stalk")&&ticks<18)return;
                }
                if(!Hunt.active(clip)) HuntFX.draw(stack,source,entity,start,entity.destination(),ticks);
                if (LynxClientMarks.visible(clip, ticks))
                    LynxClientMarks.draw(stack, source.getBuffer(RenderType.debugQuads()), clip, facing, ticks, entity.level(), start,entity.charge());
                if("bound".equals(clip)){
                    Vec3 back=new Vec3(0,Night.lift(ticks),Night.back(ticks)).yRot(-facing*Mth.DEG_TO_RAD);
                    stack.translate(back.x,back.y,back.z);
                }
                if(Night.rush(clip)){
                    Vec3 q=new Vec3(0,0,entity.charge().at(ticks)).yRot(-facing*Mth.DEG_TO_RAD);
                    stack.translate(q.x,0,q.z);
                }
                if ("vault".equals(clip)) {
                    Vec3 offset=Lynx.vaultOffset(Combat.pose(clip, ticks)/20.0).yRot(-facing*Mth.DEG_TO_RAD);
                    stack.translate(offset.x, offset.y, offset.z);
                }
                super.render(entity, yaw, partial, stack, source, packedLight);
            } finally {
                stack.popPose();
            }
        }

        @Override protected void applyRotations(Lynx entity, PoseStack stack, float age,
                                                 float ignored, float partial, float scale) {
            float yaw=attack(entity.clip()) ? entity.getYRot() :
                    Mth.rotLerp(partial, entity.yRotO, entity.getYRot());
            super.applyRotations(entity, stack, age, yaw, partial, scale);
        }

        // The fall is authored into the animation. Do not apply a second vanilla death roll.
        @Override protected float getDeathMaxRotation(Lynx entity) { return 0; }

        @Override public void renderRecursively(PoseStack stack, Lynx entity, GeoBone bone, RenderType type,
                                                MultiBufferSource source, VertexConsumer vertices, boolean rerender,
                                                float partial, int light, int overlay, int tint) {
            // Child sparks inherit the flame's full brightness. Keep the cage and body shaded.
            if ("flame".equals(bone.getName())) {
                light=LightTexture.FULL_BRIGHT;
                if(!rerender && !bone.isHidden() && net.neoforged.fml.ModList.get().isLoaded("fwnorth")) {
                    stack.pushPose();
                    try {
                        software.bernie.geckolib.util.RenderUtil.prepMatrixForBone(stack,bone);
                        software.bernie.geckolib.util.RenderUtil.translateToPivotPoint(stack,bone);
                        var lens=new org.joml.Vector3f(0,.106f,0);
                        fw.north.FrostGlass.carried(stack.last().pose().transformPosition(lens),true);
                    } finally {
                        stack.popPose();
                    }
                }
            }
            super.renderRecursively(stack, entity, bone, type, source, vertices, rerender, partial, light, overlay, tint);
        }
    }
}
