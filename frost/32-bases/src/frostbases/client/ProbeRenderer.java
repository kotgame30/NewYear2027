package frostbases.client;

import frostbases.*;
import frostbases.LineProbe.Reading;
import frostbases.LineProbe.Stop;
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

/** A private five-second still. Visible face centres are measured on the
 * actual outline. Ribbons turn along common edges and are depth tested.
 * There is no client-side traversal beyond the received contact masks. */
final class ProbeRenderer {
    private static final int COLD=0xffc7d5e0, LIVE=0xff49f5db, BREAK=0xffff5d48, WARN=0xffffb13c;
    private static final int SHEATH=0xff14212c, READY=0xff85c4ff;
    private static final double LIFT=.012;
    private static final long LIFE=100;
    private static final Direction[] SIDES=Direction.values();
    private static final Reading[] STATES=Reading.values();
    private static final Stop[] FAULTS=Stop.values();
    private static final class Cue {
        final long start;
        final int kind;
        final BlockState state;
        final boolean disconnected;
        final boolean root;
        int load=-1, contacts;
        Reading reading=Reading.PRIVATE;
        Stop reason=Stop.NONE;
        Cue(PowerNode node,int value){
            root=(value&15)==0;
            start=node.getLevel().getGameTime()+2L*(value&15);
            kind=value>>4;state=node.getBlockState();disconnected=node.disconnected();
        }
        Direction gap(){return kind<2 || kind>13?null:Direction.from3DDataValue(kind-(kind>=8?8:2));}
        void status(int data){
            if((data&15)<STATES.length)reading=STATES[data&15];
            if((data>>>4)<FAULTS.length)reason=FAULTS[data>>>4];
        }
        boolean warn(){return reading==Reading.SHORT || reading==Reading.LIMIT ||
            reading==Reading.STARVED || reading==Reading.EMPTY || reading==Reading.FUEL;}
        int ink(){
            if(reading==Reading.STARVED || reading==Reading.LIMIT)return WARN;
            if(load>0)return LIVE;
            return reading==Reading.READY || reading==Reading.RESERVE?READY:COLD;
        }
    }
    private record Surface(BlockPos pos,Direction normal,Vec3 point,double rank) {}
    private record Shown(PowerNode node,Cue cue,Surface surface) {}
    private record Stroke(Vec3 a,Vec3 b,Vec3 normal,int color,double width) {}
    private record Link(Shown a,Shown b,double cost){}
    private static List<Stroke> strokes=List.of();
    private static final Map<PowerNode,Cue> cues=new LinkedHashMap<>();
    private static List<Shown> shown=List.of();
    private static ClientLevel scene;
    private static long end,refresh;
    private static Vec3 viewpoint=Vec3.ZERO;
    private static boolean active(Minecraft mc){
        return mc.level!=null && mc.player!=null && mc.getCameraEntity()==mc.player &&
            mc.player.isAlive() && !mc.player.isSpectator() && LineProbe.selector(mc.player.getMainHandItem());
    }
    private static void clear(){cues.clear();shown=List.of();strokes=List.of();scene=null;refresh=0;}
    static void register(){
        LineProbe.onDisplay((n,value)->{
            var mc=Minecraft.getInstance();
            if(!active(mc) || n.getLevel()!=mc.level)return;
            if((value&15)==0){
                clear();scene=mc.level;end=scene.getGameTime()+LIFE;
            }
            if(scene==mc.level && cues.size()<48)cues.put(n,new Cue(n,value));
        },(n,value)->{var c=cues.get(n);if(c!=null)c.load=value;},
          (n,value)->{var c=cues.get(n);if(c!=null)c.contacts=value&63;},
          (n,value)->{
              var c=cues.get(n);
              if(c==null)return;
              c.status(value);
              // Only the authorised root reading drives the handheld scale.
              if(c.root)FieldKitRenderer.action("tester",n.getBlockPos(),c.load,250);
          });
    }
    private static Vec3 axis(Direction side){return Vec3.atLowerCornerOf(side.getNormal());}

    private static Surface face(Minecraft mc,BlockPos pos,Direction side,Vec3 eye,boolean cover){
        if(!scene.hasChunkAt(pos))return null;
        var state=scene.getBlockState(pos);
        if(cover && (!LineProbe.cover(state) || !state.isCollisionShapeFullBlock(scene,pos)))return null;
        Vec3 normal=axis(side),center=pos.getCenter();
        var outline=state.getShape(scene,pos);
        if(outline.isEmpty())return null;
        var hit=outline.clip(center.add(normal.scale(.56)),center.subtract(normal.scale(.56)),pos);
        if(hit==null || hit.getDirection()!=side)return null;
        var exact=hit.getLocation();
        var ray=eye.subtract(exact);
        double front=ray.dot(normal);
        if(front<.055)return null;
        // A visible face, not just some part of that block or a block at
        // the same height. A second wall and all closed corners stay opaque.
        var seen=scene.clip(new ClipContext(eye,exact.subtract(normal.scale(.012)),
            ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,mc.player));
        if(seen.getType()!=HitResult.Type.BLOCK || !seen.getBlockPos().equals(pos) ||
            seen.getDirection()!=side || seen.getLocation().distanceToSqr(exact)>.065)return null;
        return new Surface(pos,side,exact.add(normal.scale(LIFT)),1-front/ray.length());
    }

    /** Prefer the actual casing. For a buried cable, sample at most one
     * contiguous layer of ordinary masonry facing the player. */
    private static List<Shown> surfaces(Minecraft mc,PowerNode n,Cue cue,Vec3 eye){
        var result=new ArrayList<Shown>(3);
        var pos=n.getBlockPos();
        var center=pos.getCenter();
        for(int layer=0;layer<=(n.type()==PowerType.CABLE?1:0) && result.isEmpty();layer++){
            for(var side:SIDES){
                if(eye.subtract(center).dot(axis(side))<=layer+.05)continue;
                var face=face(mc,pos.relative(side,layer),side,eye,layer!=0);
                if(face!=null)result.add(new Shown(n,cue,face));
            }
        }
        result.sort(Comparator.comparingDouble(s->s.surface.rank));
        return result;
    }

    private static void segment(List<Stroke> strokes,int color,Vec3 a,Vec3 b,Vec3 normal,double width){
        if(a.distanceToSqr(b)>.00001)strokes.add(new Stroke(a,b,normal,color,width));
    }
    private static boolean wired(Shown a,Shown b){
        var delta=b.node.getBlockPos().subtract(a.node.getBlockPos());
        var side=Direction.getNearest(delta.getX(),delta.getY(),delta.getZ());
        return (a.cue.contacts & 1<<side.ordinal())!=0 &&
            (b.cue.contacts & 1<<side.getOpposite().ordinal())!=0;
    }
    /** A face pair is admissible only if the two centres share a surface,
     * meet at one true edge, or have a single physical riser between them. */
    private static Link pair(List<Shown> aa,List<Shown> bb,boolean elbow){
        Link best=null;
        for(var a:aa)for(var b:bb){
            var x=a.surface;var y=b.surface;
            Vec3 u=axis(x.normal),v=axis(y.normal);
            var d=y.point.subtract(x.point);
            if(x.normal==y.normal){
                if(elbow)continue;
                var tangent=d.subtract(u.scale(d.dot(u)));
                if(tangent.lengthSqr()<.94 || tangent.lengthSqr()>1.06 || Math.abs(d.dot(u))>1.01)continue;
            }else{
                if(x.normal.getAxis()==y.normal.getAxis() || Math.abs(d.dot(u.cross(v)))>.012 ||
                    Math.abs(d.dot(u))>.52 || Math.abs(d.dot(v))>.52)continue;
                if(elbow && (Math.abs(d.dot(u))<.46 || Math.abs(d.dot(v))<.46))continue;
            }
            double cost=d.length()+.16*(x.rank+y.rank);
            if(best==null || cost<best.cost)best=new Link(a,b,cost);
        }
        return best;
    }
    private static void join(Link link,List<Stroke> out,Set<Shown> used){
        if(link==null)return;
        var a=link.a;var b=link.b;
        used.add(a);used.add(b);
        var x=a.surface;var y=b.surface;
        Vec3 u=axis(x.normal),v=axis(y.normal),p=x.point,q=y.point;
        Vec3 d=q.subtract(p);
        int color=a.cue.load>0 && b.cue.load>0?LIVE:
            a.cue.reading==Reading.READY && b.cue.reading==Reading.READY?READY:COLD;
        if(x.normal!=y.normal){
            Vec3 knee=p.add(v.scale(d.dot(v)));
            segment(out,color,p,knee,u,.018);
            segment(out,color,knee,q,v,.018);
            return;
        }
        Vec3 across=d.subtract(u.scale(d.dot(u))).normalize();
        if(Math.abs(d.dot(u))<.005){
            segment(out,color,p,q,u,.018);
        }else{
            // The higher cover supplies the exposed narrow side of a step.
            double sign=Math.signum(d.dot(u));
            Vec3 one=p.add(across.scale(.5-LIFT*sign));
            Vec3 two=q.subtract(across.scale(.5+LIFT*sign));
            segment(out,color,p,one,u,.018);
            segment(out,color,one,two,across.scale(-sign),.018);
            segment(out,color,two,q,v,.018);
        }
    }
    private static void terminal(List<Stroke> out,Shown marker){
        var s=marker.surface;var c=marker.cue;
        Vec3 normal=axis(s.normal),p=s.point;
        var u=axis(s.normal.getAxis().isVertical()?Direction.EAST:s.normal.getClockWise());
        var v=normal.cross(u);
        int color=c.warn()?WARN:c.ink();
        double r=c.warn()?.126:.09;
        var points=new Vec3[]{p.add(u.scale(r)),p.add(v.scale(r)),p.subtract(u.scale(r)),p.subtract(v.scale(r))};
        for(int i=0;i<4;i++)segment(out,color,points[i],points[(i+1)%4],normal,.017);
        if(c.warn() && c.gap()==null){
            var tip=p.add(v.scale(.155));
            segment(out,WARN,tip,tip.add(v.scale(.095)),normal,.023);
            segment(out,WARN,p.add(v.scale(.28)),p.add(v.scale(.29)),normal,.022);
        }
        var dir=c.gap();
        if(dir==null)return;
        Vec3 stop=p;
        if(s.normal.getAxis()!=dir.getAxis()){
            var direction=axis(dir);
            double distance=marker.node.type()==PowerType.CABLE && !marker.node.lined() &&
                marker.node.getBlockPos().equals(s.pos)?.23:.38;
            stop=p.add(direction.scale(distance));
            segment(out,BREAK,p,stop,normal,.021);
        }
        var a=u.scale(.106);var b=v.scale(.106);
        segment(out,BREAK,stop.subtract(a).subtract(b),stop.add(a).add(b),normal,.027);
        segment(out,BREAK,stop.subtract(a).add(b),stop.add(a).subtract(b),normal,.027);
    }

    private static void trace(Minecraft mc,long now){
        var faces=new LinkedHashMap<BlockPos,List<Shown>>();
        var active=new HashMap<BlockPos,Cue>();
        for(var e:cues.entrySet())if(now>=e.getValue().start){
            var n=e.getKey();
            faces.put(n.getBlockPos(),surfaces(mc,n,e.getValue(),viewpoint));
            active.put(n.getBlockPos(),e.getValue());
        }
        var used=new LinkedHashSet<Shown>();
        var paths=new ArrayList<Stroke>();
        for(var entry:faces.entrySet()){
            var pos=entry.getKey();
            var own=entry.getValue();
            if(own.isEmpty()){
                // At a concave turn the elbow itself is fully behind both
                // walls. Join the visible rims only with reciprocal proof
                // of both contacts through this very same authorised elbow.
                var cue=active.get(pos);
                var exits=new ArrayList<List<Shown>>(3);
                for(var side:SIDES){
                    if((cue.contacts&1<<side.ordinal())==0)continue;
                    var peer=faces.get(pos.relative(side));
                    if(peer!=null && !peer.isEmpty() &&
                        (peer.getFirst().cue.contacts&1<<side.getOpposite().ordinal())!=0)exits.add(peer);
                }
                for(int i=1;i<exits.size();i++)for(int j=0;j<i;j++)
                    join(pair(exits.get(i),exits.get(j),true),paths,used);
                continue;
            }
            for(var side:SIDES){
                if(side.getAxisDirection()!=Direction.AxisDirection.POSITIVE)continue;
                var peer=faces.get(pos.relative(side));
                if(peer!=null && !peer.isEmpty() && wired(own.getFirst(),peer.getFirst()))
                    join(pair(own,peer,false),paths,used);
            }
        }
        for(var list:faces.values()){
            if(list.isEmpty())continue;
            Shown first=null;
            for(var s:list)if(used.contains(s)){
                if(first==null)first=s;
                else join(pair(List.of(first),List.of(s),false),paths,used);
            }
            if(first==null)used.add(list.getFirst());
        }
        for(var marker:used)terminal(paths,marker);
        shown=List.copyOf(used);strokes=List.copyOf(paths);
    }
    private static void vertex(VertexConsumer pen,PoseStack.Pose pose,Vec3 at,int color){
        pen.addVertex(pose,(float)at.x,(float)at.y,(float)at.z).setColor(color);
    }
    static void render(RenderLevelStageEvent e){
        var mc=Minecraft.getInstance();
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || !active(mc) ||
            mc.level!=scene || strokes.isEmpty())return;
        var pose=e.getPoseStack().last();
        var eye=e.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();var pen=buffers.getBuffer(RenderType.debugQuads());
        // A dark edge separates the conductor from snow and light cladding.
        // Screen-space line width changes with GPU settings, so both widths
        // are physical and clipped against the world like other block faces.
        for(int pass=0;pass<2;pass++)for(var line:strokes){
            var along=line.b.subtract(line.a).normalize();
            var right=along.cross(line.normal).normalize().scale(line.width+(pass==0?.013:0));
            // Stop marks and warnings sit above the route at crossings.
            var lift=line.normal.scale(pass*(line.color==BREAK?.006:line.color==WARN?.0045:.003));
            var tip=along.scale(pass==0?.014:.004);
            var a=line.a.subtract(eye).add(lift).subtract(tip);
            var b=line.b.subtract(eye).add(lift).add(tip);
            int color=pass==0?SHEATH:line.color;
            vertex(pen,pose,a.subtract(right),color);
            vertex(pen,pose,a.add(right),color);
            vertex(pen,pose,b.add(right),color);
            vertex(pen,pose,b.subtract(right),color);
        }
        buffers.endBatch(RenderType.debugQuads());
    }
    static void tick(){
        var mc=Minecraft.getInstance();
        if(!active(mc) || mc.level!=scene){clear();return;}
        if(cues.isEmpty() || mc.isPaused())return;
        long now=scene.getGameTime();
        if(now>=end || cues.entrySet().stream().anyMatch(e->e.getKey().isRemoved() ||
            e.getKey().getLevel()!=scene || e.getKey().getBlockState()!=e.getValue().state ||
            e.getKey().disconnected()!=e.getValue().disconnected)){clear();return;}
        var eye=mc.player.getEyePosition();
        if(now<refresh && eye.distanceToSqr(viewpoint)<.04)return;
        viewpoint=eye;refresh=now+4;
        trace(mc,now);
    }
    static boolean tracing(){var mc=Minecraft.getInstance();return active(mc) && mc.level==scene && !cues.isEmpty();}
    private static String direction(Direction side){
        return switch(side){
            case UP -> "вверх";
            case DOWN -> "вниз";
            case NORTH -> "север";
            case SOUTH -> "юг";
            case EAST -> "восток";
            case WEST -> "запад";
        };
    }
    private static Shown focused(Minecraft mc){
        if(!active(mc)||mc.level!=scene||mc.screen!=null||
            !(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return null;
        Shown focus=null;double best=1;
        for(var marker:shown){
            if(!marker.surface.pos.equals(hit.getBlockPos()) || marker.surface.normal!=hit.getDirection())continue;
            double distance=marker.surface.point.distanceToSqr(hit.getLocation());
            if(distance<best){best=distance;focus=marker;}
        }
        return focus;
    }
    static int localReading(Minecraft mc){
        var focus=focused(mc);
        return focus==null?Integer.MIN_VALUE:focus.cue.load;
    }
    static void hud(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.options.hideGui)return;
        var focus=focused(mc);
        if(focus==null)return;
        var c=focus.cue;var g=event.getGuiGraphics();var font=mc.font;
        int accent=c.gap()!=null?BREAK:c.warn()?WARN:c.ink();
        String value=c.load<0?"Без показаний":(c.load>=254?"254+":Integer.toString(c.load))+" FE/т";
        String line=c.gap()!=null?"Стык · "+direction(c.gap())+" · "+value:"Мультиметр · "+value;
        String sub=c.gap()==null?c.reading.hint:c.reason.hint;
        int w=Math.max(font.width(line),font.width(sub))+14;
        int x=FieldDial.readoutX(mc,g.guiWidth(),w);
        int y=FieldDial.readoutY(mc,x,g.guiHeight(),28,g.guiHeight()/2+22);
        g.fill(x,y,x+w,y+28,0xee101c24);
        g.fill(x,y,x+Math.max(1,(int)(w*(end-scene.getGameTime())/LIFE)),y+2,accent);
        g.drawCenteredString(font,line,x+w/2,y+5,0xffedf6fa);
        g.drawCenteredString(font,sub,x+w/2,y+16,accent);
    }
}
