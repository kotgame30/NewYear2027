package d03;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.lang.reflect.Field;
import fw.ll.Actor;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import static java.lang.Math.*;

/** Read-only observer on the QA client, opt in with --feet. Inspects the interpolated
 * pose retained by the entity renderer, in both W11 and D03. No state modifications.
 * We keep only consecutive eligible entity renders at full mesh detail. Each row
 * contains the REAL actor travel and the world-space travel of one planted foot.
 */
final class Grounding {
    private static final Set<String> gait=Set.of("walk","run","rush","hunt");
    private record Pad(int index,float[] g,double x,double y,double z) {
        Pad(int j,float[] g){this(j,g,mean(g,0),mean(g,1),mean(g,2));}
        static double mean(float[] v,int n){
            if(v.length<24||v.length%8!=0)throw new IllegalArgumentException("Invalid sole");
            double x=0;
            for(int i=n;i<v.length;i+=8)x+=v[i];
            return x*8/v.length;
        }
        Vec3 ground(float[] matrix,Vec3 at,double yaw){
            int k=index*12;
            // z is up in the source rig. Use the same contact band as the mesh tests.
            double low=Double.POSITIVE_INFINITY;
            for(int i=0;i<g.length;i+=8)low=min(low,
                matrix[k+8]*g[i]+matrix[k+9]*g[i+1]+matrix[k+10]*g[i+2]+matrix[k+11]);
            if(low>=.006)return null;
            double u=matrix[k]*x+matrix[k+1]*y+matrix[k+2]*z+matrix[k+3];
            double v=matrix[k+4]*x+matrix[k+5]*y+matrix[k+6]*z+matrix[k+7];
            return at.add(u*cos(yaw)+v*sin(yaw),low,u*sin(yaw)-v*cos(yaw));
        }
    }
    private record State(long serial,double tick,String gait,Vec3 at,double yaw,Vec3[] planted,int floorMask){}
    // Include a stricter sample set with a solid collision surface no more than
    // 4 cm below or above the observed sole centre. Slabs and stairs keep their own shapes.
    private static boolean floorBelow(Minecraft mc,Vec3 p){
        var at=BlockPos.containing(p.x,p.y-.04,p.z);
        double x=p.x-at.getX(),z=p.z-at.getZ(),y=p.y-at.getY();
        var shape=mc.level.getBlockState(at).getCollisionShape(mc.level,at);
        if(shape.isEmpty())return false;
        for(var part:shape.toAabbs())if(part.minX<=x&&part.maxX>x&&part.minZ<=z&&part.maxZ>z&&abs(part.maxY-y)<=.04)return true;
        return false;
    }
    // W11 kept a row-major matrix. D03 retains a quaternion and translation
    // between renders. Decode only the foot slots through the engine's pure
    // transform function, into a separate QA buffer. Never mutate the rig.
    private final java.lang.reflect.Method decode=decoder();
    private final Map<Object,float[]> scratch=new IdentityHashMap<>();
    private static java.lang.reflect.Method decoder(){
        try{
            var type=Class.forName("fw.ll.RigidPose",false,Actor.class.getClassLoader());
            var d=type.getDeclaredMethod("decode",float[].class,float[].class,int.class);
            d.setAccessible(true);
            return d;
        }catch(ClassNotFoundException e){return null;}
        catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private float[] rendered(Object b,List<Pad> feet,Object renderer){
        float[] current=(float[])field(b,"current");
        if(decode==null)return current;
        var pose=scratch.computeIfAbsent(renderer,k->new float[current.length]);
        for(Pad pad:feet){
            int k=pad.index*12;
            double norm=0;
            for(int i=0;i<4;i++)norm+=current[k+i]*current[k+i];
            if(!(abs(norm-1)<.00001&&current[k+4]>0))throw new AssertionError("Invalid quaternion "+norm);
            try{decode.invoke(null,current,pose,k);}
            catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
        }
        return pose;
    }
    private final Map<Object,List<Pad>> rigs=new IdentityHashMap<>();
    private final Map<Class<?>,Map<String,Field>> fields=new IdentityHashMap<>();
    private final Map<Actor,State> samples=new WeakHashMap<>();
    private long serial,visible,pairs,rows;
    private BufferedWriter log;
    private final GlassQA q;
    private Object field(Object o,String name){
        var type=o.getClass();
        var table=fields.computeIfAbsent(type,k->new HashMap<>());
        try{
            Field f=table.get(name);
            if(f==null){f=type.getDeclaredField(name);f.setAccessible(true);table.put(name,f);}
            return f.get(o);
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private List<Pad> rig(Object renderer,int kind){
        var bank=field(renderer,"bank");
        var names=(String[])field(bank,"names");
        var parts=(float[][])field(bank,"parts");
        var pads=new ArrayList<Pad>();
        for(int i=0;i<names.length;i++){
            boolean foot=kind==1?names[i].matches("Support[1-4][.]Ankle"):
                kind==0?names[i].matches("Foot[.](Front|Back)[.][RL]"):
                kind==4?names[i].matches("Foot[.][1-4][.][RL]"):names[i].matches("Foot[.][RL]");
            if(foot)pads.add(new Pad(i,parts[i]));
        }
        if(pads.size()!=(kind==4?8:kind==5?2:4))throw new AssertionError("Unexpected feet "+kind+" "+pads.size());
        return pads;
    }
    Grounding(GlassQA qa){
        q=qa;
        System.out.println("D03 SOLES layout="+(decode==null?"matrix":"quaternion"));
        try{
            var dest=GlassQA.out.resolve("support.csv.gz");
            log=new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(
                    Files.newOutputStream(dest,StandardOpenOption.CREATE_NEW),65536),StandardCharsets.US_ASCII),131072);
            log.write("render,actor,kind,clip,foot,dt,dy,turn,move,forward,footDX,footDZ,axial,slip,level\n");
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    void close()throws IOException{
        log.close();log=null;
        System.out.println("D03 GROUNDING visible="+visible+" pairs="+pairs+" contacts="+rows);
    }
    private static String num(double v){return Double.toString(round(v*1000000.)/1000000.);}
    void visit(RenderLevelStageEvent event){
        if(log==null||q.walk==null||q.finished||q.walk.started==0||event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        Minecraft mc=q.m;
        if(mc==null||mc.level==null||mc.player==null)return;
        serial++;
        final Vec3 eye=event.getCamera().getPosition();
        final float sub=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for(var e:mc.level.entitiesForRendering()){
            if(!(e instanceof Actor a)||a.isInvisible()||!a.isAlive()||a.distanceToSqr(eye)>16*16)continue;
            int kind=(int)field(a,"kind");
            if(kind==2||kind==3)continue;
            var renderer=mc.getEntityRenderDispatcher().getRenderer(a);
            if(!renderer.shouldRender(a,event.getFrustum(),eye.x,eye.y,eye.z))continue;
            var b=((Map<?,?>)field(renderer,"blends")).get(a);
            if(b==null)continue;
            String k=(String)field(b,"k");
            double tick=a.tickCount+sub;
            if(!gait.contains(k)||tick-(float)field(b,"start")<4)continue;
            var feet=rigs.computeIfAbsent(renderer,r->rig(r,kind));
            Vec3 at=a.getPosition(sub);
            double angle=toRadians((float)field(b,"angle"));
            float[] pose=rendered(b,feet,renderer);
            Vec3[] support=new Vec3[feet.size()];
            for(int i=0;i<support.length;i++)support[i]=feet.get(i).ground(pose,at,angle);
            int floor=0;
            for(int i=0;i<support.length;i++)if(support[i]!=null&&floorBelow(mc,support[i]))floor|=1<<i;
            visible++;
            var prev=samples.put(a,new State(serial,tick,k,at,angle,support,floor));
            if(prev==null||prev.serial!=serial-1||!prev.gait.equals(k))continue;
            double dt=tick-prev.tick;
            Vec3 delta=at.subtract(prev.at);double d=delta.horizontalDistance();
            if(dt<=0||d<.005||d>.8)continue;
            double turn=Mth.wrapDegrees(toDegrees(angle-prev.yaw));
            double mid=angle-toRadians(turn)*.5;
            Vec3 look=new Vec3(-sin(mid),0,cos(mid));
            pairs++;
            for(int i=0;i<feet.size();i++){
                if(support[i]==null||prev.planted[i]==null)continue;
                Vec3 slide=support[i].subtract(prev.planted[i]);
                rows++;
                try{
                    log.write(serial+","+a.getId()+","+kind+","+k+","+i+","+num(dt)+","+num(delta.y)+","+num(turn)+","+
                        num(d)+","+num(delta.dot(look))+","+num(slide.x)+","+num(slide.z)+","+num(slide.dot(look))+","+num(slide.horizontalDistance())+","+((prev.floorMask&floor)>>i&1)+"\n");
                }catch(IOException ex){throw new UncheckedIOException(ex);}
            }
        }
    }
}
