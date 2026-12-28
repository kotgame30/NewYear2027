package frostbases.client;

import frostbases.DyeTrail;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Depth-tested rubber tread, toe and heel. Each sole ages on its own. */
public final class SoleInk {
    private record Print(BlockPos cell,Vec3 p,org.joml.Quaternionf turn,net.minecraft.world.phys.AABB bounds,int ink,long until){}
    private static long checked=Long.MIN_VALUE;
    private static final Deque<Print> MARKS=new ArrayDeque<>();
    private static java.lang.ref.WeakReference<ClientLevel> last=new java.lang.ref.WeakReference<>(null);
    private static boolean present(ClientLevel w,BlockPos pos){
        return w.getChunkSource().hasChunk(pos.getX()>>4,pos.getZ()>>4);
    }
    private static boolean gone(ClientLevel w,Print mark){
        var at=mark.p;
        var pos=mark.cell;
        if(w.getGameTime()>=mark.until || !present(w,pos) || !w.getFluidState(pos).isEmpty())return true;
        if(((w.getGameTime()+pos.hashCode())&3)!=0)return false;
        // Don't suspend a print in mid-air after a hatch opens under it.
        var ray=w.clip(new net.minecraft.world.level.ClipContext(at.add(0,.026,0),at.add(0,-.045,0),
            net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,
            net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return ray.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK || ray.getDirection()!=net.minecraft.core.Direction.UP;
    }
    static void tick(){
        var w=Minecraft.getInstance().level;
        if(last.get()!=w || w==null){
            if(!MARKS.isEmpty())MARKS.clear();
            if(last.get()!=w)last=new java.lang.ref.WeakReference<>(w);
            checked=Long.MIN_VALUE;
            return;
        }
        // A whole trail often arrives in one burst when a door opens.
        // Validate supports at most once per game tick, not once for
        // every incoming sole in that same burst.
        long now=w.getGameTime();
        if(checked==now)return;
        checked=now;
        if(!MARKS.isEmpty())MARKS.removeIf(m->gone(w,m));
    }
    public static void add(DyeTrail trail){
        var w=Minecraft.getInstance().level;
        if(w==null || !present(w,trail.cell()))return;
        tick();
        var point=trail.position();
        MARKS.removeIf(m->m.p.distanceToSqr(point)<.0025);
        if(MARKS.size()>=384)MARKS.removeFirst();
        var turn=com.mojang.math.Axis.YP.rotation((float)(trail.bearing()*Math.PI/128));
        var bounds=new net.minecraft.world.phys.AABB(point,point).inflate(.34,.08,.34);
        MARKS.addLast(new Print(trail.cell(),point,turn,bounds,
            DyeColor.byId(trail.swatch()).getTextureDiffuseColor()&0xFFFFFF,w.getGameTime()+trail.life()));
    }
    static void draw(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || MARKS.isEmpty())return;
        var mc=Minecraft.getInstance();
        if(mc.level==null || last.get()!=mc.level || mc.player==null || mc.getCameraEntity()!=mc.player)return;
        var view=e.getCamera().getPosition();
        var poses=e.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        var frustum=e.getFrustum();
        VertexConsumer pen=null;
        long now=mc.level.getGameTime();
        for(var m:MARKS){
            if(m.p.distanceToSqr(view)>169 || frustum!=null && !frustum.isVisible(m.bounds))continue;
            long left=m.until-now;
            if(left<=0)continue;
            if(pen==null)pen=buffers.getBuffer(RenderType.debugQuads());
            int alpha=(int)(Math.min(1,left/220.)*232);
            poses.pushPose();
            poses.translate(m.p.x-view.x,m.p.y-view.y,m.p.z-view.z);
            poses.scale(1.13f,1,1.10f);
            poses.mulPose(m.turn);
            int ink=alpha<<24|m.ink;
            int edge=alpha<<24|0x20232b;
            int clean=alpha<<24|0xffebbc;
            var t=poses.last();
            // Separate heel, straight instep and three steps at the toe.
            panel(pen,t,.080f,-.218f,-.189f,0,edge);
            panel(pen,t,.110f,-.189f,-.083f,0,edge);
            panel(pen,t,.094f,-.044f,.017f,0,edge);
            panel(pen,t,.126f,.017f,.139f,0,edge);
            panel(pen,t,.105f,.139f,.182f,0,edge);
            panel(pen,t,.068f,.182f,.210f,0,edge);
            panel(pen,t,.064f,-.204f,-.173f,.001f,ink);
            panel(pen,t,.094f,-.173f,-.101f,.001f,ink);
            panel(pen,t,.079f,-.029f,.032f,.001f,ink);
            panel(pen,t,.110f,.032f,.125f,.001f,ink);
            panel(pen,t,.089f,.125f,.169f,.001f,ink);
            panel(pen,t,.054f,.169f,.194f,.001f,ink);
            panel(pen,t,.066f,-.159f,-.142f,.002f,clean);
            panel(pen,t,.084f,.049f,.065f,.002f,clean);
            panel(pen,t,.073f,.102f,.116f,.002f,clean);
            poses.popPose();
        }
        if(pen!=null)buffers.endBatch(RenderType.debugQuads());
    }
    private static void panel(VertexConsumer v,PoseStack.Pose t,float w,float a,float b,float y,int c){
        v.addVertex(t,-w,y,a).setColor(c);v.addVertex(t,-w,y,b).setColor(c);
        v.addVertex(t,w,y,b).setColor(c);v.addVertex(t,w,y,a).setColor(c);
    }
}
