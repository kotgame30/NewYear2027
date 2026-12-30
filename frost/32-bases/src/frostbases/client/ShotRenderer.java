package frostbases.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import frostbases.FrostBases;
import frostbases.ShotVisual;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * A short, client-only history, with exactly one head per continuous
 * trajectory. No extrapolation across a missed tick. Time advances with
 * the local player, so pausing the game also freezes the flash and debris.
 */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class ShotRenderer {
    private ShotRenderer(){}
    private static final int CAP=128;
    private static final ArrayDeque<Frame> LIVE=new ArrayDeque<>();
    private static WeakReference<Object> observer=new WeakReference<>(null);
    private static WeakReference<Object> world=new WeakReference<>(null);
    private static final class Frame {
        final ShotVisual v;
        final double born,until;
        final Vec3 tip;
        final AABB bounds;
        final double length;
        final Matrix4f local=new Matrix4f();
        final Quaternionf rotation;
        boolean visible;
        int detail;
        double next=Double.POSITIVE_INFINITY;
        Frame(ShotVisual v,double start){
            this.v=v;born=start;
            tip=v.form().point()?v.at():v.at().add(v.delta());
            var axis=v.delta();
            length=axis.length();
            rotation=new Quaternionf().rotateY((float)Math.atan2(axis.x,axis.z))
                .rotateX((float)-Math.atan2(axis.y,axis.horizontalDistance()));
            bounds=new AABB(v.at(),tip).inflate(1.05);
            until=born+switch(v.form()){
                case SIGHT,LATCH->3.65;
                case CAUTION->5;
                case FLAME->v.end()==ShotVisual.End.STEAM?8:4.1;
                case GALE->7;
                case VENT,BLANK->9;
                case MUZZLE->5;
                case RAIL->10;
                default->switch(v.end()){
                    case AIR->3;
                    case FADE->4;
                    default->9;
                };
            };
        }
    }
    private static boolean current(Minecraft mc){
        if(world.get()!=mc.level || observer.get()!=mc.player){
            LIVE.clear();
            world=new WeakReference<>(mc.level);
            observer=new WeakReference<>(mc.player);
        }
        return mc.level!=null && mc.player!=null && mc.getCameraEntity()==mc.player;
    }
    public static void receive(ShotVisual v){
        var mc=Minecraft.getInstance();
        if(!current(mc) || mc.player.distanceToSqr(v.at())>63*63)return;
        double now=mc.player.tickCount+mc.getTimer().getGameTimeDeltaPartialTick(false);
        double stamp=now;
        if(v.form().flight()){
            var old=LIVE.descendingIterator();
            while(old.hasNext()){
                var prior=old.next();
                if(now-prior.born>3)break;
                if(prior.v.form()!=v.form() || prior.v.series()!=v.series() ||
                   prior.v.lane()!=v.lane() || prior.v.end()!=ShotVisual.End.AIR ||
                   prior.next!=Double.POSITIVE_INFINITY || prior.tip.distanceToSqr(v.at())>.000004 ||
                   prior.v.delta().dot(v.delta())<0)continue;
                stamp=Math.clamp(prior.born+1,now-.16,now+.32);
                prior.next=stamp;
                break;
            }
        }
        if(LIVE.size()>=CAP)LIVE.removeFirst();
        LIVE.addLast(new Frame(v,stamp));
    }

    // Opaque jackets, a coloured translucent edge for contrast in snow,
    // then the luminous core. Only the metal writes to the depth buffer.
    private abstract static class Paint extends RenderType {
        private Paint(){super("fb_unused",DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,256,false,false,()->{},()->{});}
        static final RenderType SOLID=type(0),TINT=type(1),LIGHT=type(2);
        private static RenderType type(int pass){
            var b=CompositeState.builder().setShaderState(POSITION_COLOR_SHADER)
                .setCullState(NO_CULL).setDepthTestState(LEQUAL_DEPTH_TEST)
                .setOutputState(PARTICLES_TARGET);
            if(pass!=0)b.setTransparencyState(pass==1?TRANSLUCENT_TRANSPARENCY:LIGHTNING_TRANSPARENCY)
                .setWriteMaskState(COLOR_WRITE);
            String name=pass==0?"body":pass==1?"tint":"light";
            return create("frostbases_shot_"+name,DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS,65536,false,false,b.createCompositeState(false));
        }
    }
    @SubscribeEvent public static void draw(RenderLevelStageEvent e){
        if(LIVE.isEmpty())return;
        // On Fast and Fancy, the translucent glass pass writes depth. Paint
        // inside the range before the glass. Fabulous has a separate target.
        var stage=e.getLevelRenderer().getParticlesTarget()!=null ?
            RenderLevelStageEvent.Stage.AFTER_PARTICLES:RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES;
        if(e.getStage()!=stage)return;
        var mc=Minecraft.getInstance();
        if(!current(mc))return;
        double now=mc.player.tickCount+e.getPartialTick().getGameTimeDeltaPartialTick(false);
        LIVE.removeIf(f->now>f.until || now<f.born-1);
        if(LIVE.isEmpty())return;
        var eye=e.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        var frustum=e.getFrustum();
        int detail=2-mc.options.particles().get().getId();
        var model=e.getPoseStack().last().pose();
        for(var f:LIVE){
            double distance=f.bounds.distanceToSqr(eye);
            f.visible=now>=f.born && distance<=34*34 && (frustum==null || frustum.isVisible(f.bounds));
            if(!f.visible)continue;
            var at=f.v.at();
            f.local.set(model).translate((float)(at.x-eye.x),(float)(at.y-eye.y),(float)(at.z-eye.z)).rotate(f.rotation);
            f.detail=Math.min(distance>20*20?0:detail,f.v.detail());
        }
        for(int pass=0;pass<3;pass++){
            var layer=pass==0?Paint.SOLID:pass==1?Paint.TINT:Paint.LIGHT;
            ShotMesh pen=null;
            for(var f:LIVE){
                if(!f.visible)continue;
                var form=f.v.form();
                if(pass==0 && !form.flight() || pass==1 && (form.flight() || form.point()))continue;
                if(pen==null)pen=new ShotMesh(buffers.getBuffer(layer),pass);
                pen.draw(f.local,eye,now,f.v,f.length,now-f.born,now<f.next,f.detail);
            }
            if(pen!=null)buffers.endBatch(layer);
        }
    }
}
