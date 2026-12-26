package frostbases.client;

import frostbases.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** A private, short snapshot. One click, no polling and no see-through overlay. */
final class ProbeRenderer {
    private static final int COLD=0xffd7e3ed, LIVE=0xff4cebe3, BREAK=0xffff6349;
    private static final long LIFE=100;
    private static final class Cue {
        final long start;
        final int kind;
        final BlockState state;
        final boolean disconnected;
        int load=-1, contacts;
        Cue(PowerNode node,int value){
            start=node.getLevel().getGameTime()+2L*(value&15);
            kind=value>>4;state=node.getBlockState();disconnected=node.disconnected();
        }
        Direction gap(){return kind<2?null:Direction.from3DDataValue(kind-(kind>=8?8:2));}
    }
    private record Surface(BlockPos pos,Direction normal,Vec3 point) {}
    private record Shown(PowerNode node,Cue cue,Surface surface) {}
    private record Stroke(Vec3 a,Vec3 b,int color) {}
    private static List<Stroke> strokes=List.of();
    private static final Map<PowerNode,Cue> cues=new LinkedHashMap<>();
    private static List<Shown> shown=List.of();
    private static ClientLevel scene;
    private static boolean active(Minecraft mc){
        return mc.level!=null && mc.player!=null && mc.getCameraEntity()==mc.player &&
            mc.player.isAlive() && !mc.player.isSpectator() && LineProbe.selector(mc.player.getMainHandItem());
    }
    private static void clear(){cues.clear();shown=List.of();strokes=List.of();scene=null;}
    static void register() {
        LineProbe.onDisplay((n,value)->{
            var mc=Minecraft.getInstance();
            if(!active(mc)||n.getLevel()!=mc.level)return;
            if(scene!=mc.level || (value&15)==0)clear();
            scene=mc.level;cues.put(n,new Cue(n,value));
        },(n,value)->{var c=cues.get(n);if(c!=null)c.load=value;},
          (n,value)->{var c=cues.get(n);if(c!=null)c.contacts=value;});
    }
    private static Vec3 axis(Direction side){return Vec3.atLowerCornerOf(side.getNormal());}
    /** A covered cable uses its own face. A buried cable can project onto one
     * adjacent ordinary solid cover, only when that outside face is visible.
     * Never project onto a different device, secret entrance, or through multiple walls. */
    private static Surface surface(Minecraft mc,PowerNode n){
        var level=mc.level;var eye=mc.player.getEyePosition();var pos=n.getBlockPos();
        var center=Vec3.atCenterOf(pos);Surface best=null;double score=Double.MAX_VALUE;
        if(n.type()==PowerType.CABLE){
            for(var side:Direction.values()){
                var normal=axis(side);
                if(eye.subtract(center).dot(normal)<=.55)continue;
                for(int depth=n.lined()?0:1;depth<=1;depth++){
                    var cover=pos.relative(side,depth);
                    if(!level.hasChunkAt(cover) || !level.hasChunkAt(cover.relative(side)))continue;
                    if(depth==1 && (level.getBlockEntity(cover)!=null ||
                        !level.getBlockState(cover).isFaceSturdy(level,cover,side)))continue;
                    if(!level.getBlockState(cover.relative(side)).getCollisionShape(level,cover.relative(side)).isEmpty())continue;
                    var point=Vec3.atCenterOf(cover).add(normal.scale(.527));
                    var hit=level.clip(new ClipContext(eye,point.subtract(normal.scale(.07)),
                        ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,mc.player));
                    if(hit.getType()!=HitResult.Type.BLOCK || !hit.getBlockPos().equals(cover) || hit.getDirection()!=side)continue;
                    double d=eye.distanceToSqr(point)+depth*.6;
                    if(d<score){score=d;best=new Surface(cover,side,point);}
                }
            }
        }
        if(best!=null)return best;
        if(n.lined())return null;
        return new Surface(pos,null,center);
    }
    private static void segment(List<Stroke> strokes,int color,Vec3 a,Vec3 b){
        if(a.distanceToSqr(b)>.00001)strokes.add(new Stroke(a,b,color));
    }
    static void render(RenderLevelStageEvent e){
        var mc=Minecraft.getInstance();
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS||!active(mc)||
            mc.level!=scene||strokes.isEmpty())return;
        var pose=e.getPoseStack();var eye=e.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();var pen=buffers.getBuffer(RenderType.lines());
        pose.pushPose();pose.translate(-eye.x,-eye.y,-eye.z);
        for(var line:strokes){
            var n=line.b.subtract(line.a).normalize();
            for(var p:new Vec3[]{line.a,line.b})pen.addVertex(pose.last(),(float)p.x,(float)p.y,(float)p.z)
                .setColor(line.color).setNormal(pose.last(),(float)n.x,(float)n.y,(float)n.z);
        }
        pose.popPose();buffers.endBatch(RenderType.lines());
    }
    static void tick() {
        var mc=Minecraft.getInstance();
        if(!active(mc)||mc.level!=scene){clear();return;}
        if(cues.isEmpty()||mc.isPaused())return;
        if(cues.entrySet().stream().anyMatch(e->e.getKey().isRemoved()||
            e.getKey().getLevel()!=scene||e.getKey().getBlockState()!=e.getValue().state||
            e.getKey().disconnected()!=e.getValue().disconnected)){
            clear();return;
        }
        long now=scene.getGameTime();
        cues.entrySet().removeIf(e->now-e.getValue().start>=LIFE);
        if(cues.isEmpty()){clear();return;}
        if(now%5!=0)return;
        var current=new ArrayList<Shown>();
        for(var e:cues.entrySet()){
            if(now<e.getValue().start)continue;
            var at=surface(mc,e.getKey());if(at!=null)current.add(new Shown(e.getKey(),e.getValue(),at));
        }
        shown=List.copyOf(current);
        var lines=new ArrayList<Stroke>();
        for(var marker:shown){
            var n=marker.node;var c=marker.cue;var at=marker.surface;
            var color=c.load>0?LIVE:COLD;var p=at.point;
            if(at.normal!=null){
                // Small decal-like cross and continuous trace to adjacent sampled nodes.
                var u=axis(at.normal.getAxis().isVertical()?Direction.EAST:at.normal.getClockWise());
                var v=axis(at.normal).cross(u);
                segment(lines,color,p.add(u.scale(-.10)),p.add(u.scale(.10)));
                segment(lines,color,p.add(v.scale(-.10)),p.add(v.scale(.10)));
                for(var other:shown){
                    if(other.node.getBlockPos().compareTo(n.getBlockPos())<=0 ||
                        n.getBlockPos().distManhattan(other.node.getBlockPos())!=1 ||
                        at.normal!=other.surface.normal || p.distanceToSqr(other.surface.point)>1.21)continue;
                    var shift=other.node.getBlockPos().subtract(n.getBlockPos());
                    var toward=Direction.getNearest(shift.getX(),shift.getY(),shift.getZ());
                    if((c.contacts & 1<<toward.ordinal())==0||
                        (other.cue.contacts & 1<<toward.getOpposite().ordinal())==0)continue;
                    segment(lines,color,p,other.surface.point);
                }
            }else{
                segment(lines,color,p.add(-.10,.28,0),p.add(.10,.28,0));
                segment(lines,color,p.add(0,.28,-.10),p.add(0,.28,.10));
            }
            if(c.gap()!=null){
                var direction=c.gap();var normal=at.normal;
                Vec3 end=p.add(axis(direction).scale(normal==null?.5:normal.getAxis()==direction.getAxis()?0:.43));
                var u=axis(normal==null||normal.getAxis().isVertical()?Direction.EAST:normal.getClockWise());
                var v=normal==null?new Vec3(0,0,1):axis(normal).cross(u);
                segment(lines,BREAK,end.add(u.scale(-.13)).add(v.scale(-.13)),end.add(u.scale(.13)).add(v.scale(.13)));
                segment(lines,BREAK,end.add(u.scale(-.13)).add(v.scale(.13)),end.add(u.scale(.13)).add(v.scale(-.13)));
            }
        }
        strokes=List.copyOf(lines);
    }
    static boolean tracing(){var mc=Minecraft.getInstance();return active(mc) && mc.level==scene && !cues.isEmpty();}
    static void hud(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(!active(mc)||mc.level!=scene||mc.options.hideGui||mc.screen!=null||
            !(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return;
        Shown focus=null;double best=1;
        for(var marker:shown){
            if(!marker.surface.pos.equals(hit.getBlockPos()))continue;
            double distance=marker.surface.point.distanceToSqr(hit.getLocation());
            if(distance<best){best=distance;focus=marker;}
        }
        if(focus==null)return;
        var c=focus.cue;var g=event.getGuiGraphics();var font=mc.font;
        String line=c.load<0?"Своя линия · без показаний":
            "Нагрузка: "+(c.load==254?"254+":Integer.toString(c.load))+" FE/т";
        String sub=c.gap()==null?"Снимок мультиметра":c.kind>=8?"Разрыв: нет секции":"Разрыв: проверь стык / рычаг";
        int w=Math.max(font.width(line),font.width(sub))+14,x=(g.guiWidth()-w)/2,y=g.guiHeight()/2+30;
        g.fill(x,y,x+w,y+26,0xd018242b);g.fill(x,y,x+w,y+1,c.gap()!=null?0xffff683d:0xff4ad6d4);
        g.drawCenteredString(font,line,x+w/2,y+5,0xffe6f5f2);
        g.drawCenteredString(font,sub,x+w/2,y+15,c.gap()!=null?0xffff9a80:0xffb3c9c7);
    }
}
