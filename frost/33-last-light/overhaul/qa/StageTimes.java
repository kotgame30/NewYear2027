package d03;

import java.util.*;
import java.nio.file.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import static net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.*;
import static org.lwjgl.opengl.GL33C.*;
import static d03.GlassQA.*;

/**
 * Optional nonblocking render-stage observer. The sole extra GL commands are
 * timestamp queries during a timing interval. No glFinish, fences or synchronization
 * during measured frames. Times delimit all handlers on a stage, not one mod.
 * Gaps in the GPU command stream can include CPU/driver stalls and contention.
 */
final class StageTimes {
    static final Set<String> selected=Set.of("portal","garden","well","gables","wheel","lower",
        "lampTrue","alignMain","lampGallery","ignition","sunbeam","elm","apex");
    final GlassQA q;
    final StringBuilder trace=new StringBuilder("view,tick,index,interval,cpuFrame,gpuFrame,cpuBlocks,gpuBlocks,cpuParticles,gpuParticles\n");
    static final class Frame {
        final int[] queries=new int[6];
        final long[] host=new long[6],gpu=new long[6];
        long interval;
        int age,n,pos;
        String id;
        Frame(){for(int j=0;j<6;j++)queries[j]=glGenQueries();}
        void at(int j){
            if(j!=pos)throw new IllegalStateException("Stage order "+j+" / "+pos);
            host[j]=System.nanoTime();glQueryCounter(queries[j],GL_TIMESTAMP);pos++;
        }
        void close(){for(int x:queries)glDeleteQueries(x);}
    }
    final ArrayDeque<Frame> free=new ArrayDeque<>(),pending=new ArrayDeque<>();
    Frame current;
    int dropped,serial,read;
    long lastTime;
    String lastId;
    StageTimes(GlassQA qa){
        q=qa;
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,this::start);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,this::head);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,this::tail);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,this::end);
    }
    void start(RenderFrameEvent.Pre e){
        if(q.age<1||q.m==null||q.m.player==null||q.m.level==null||q.finished||q.step>=scenes.length)return;
        if(current!=null)throw new IllegalStateException("Unpaired query");
        if(free.isEmpty()&&pending.isEmpty()){
            int bits=glGetQueryi(GL_TIMESTAMP,GL_QUERY_COUNTER_BITS);
            if(bits<32)throw new IllegalStateException("No GL timestamps");
            for(int j=0;j<32;j++)free.add(new Frame());
            System.out.printf("D03 CLOCKS GL bits=%d fpsCap=%d size=%dx%d%n",bits,q.m.options.framerateLimit().get(),
                q.m.getWindow().getWidth(),q.m.getWindow().getHeight());
        }
        collect(false);
        String id=scenes[q.step];
        if(!selected.contains(id)||q.time<settle(q.step)){lastTime=0;return;}
        var v=views[q.step];
        if(q.m.player.distanceToSqr(v[0],v[1],v[2])>.01)throw new IllegalStateException("Camera drift "+id);
        if(free.isEmpty()){dropped++;return;}
        current=free.removeFirst();current.pos=0;current.id=id;current.age=q.time;current.n=++serial;
        current.at(0);
        current.interval=lastTime>0&&id.equals(lastId)?current.host[0]-lastTime:0;
        lastTime=current.host[0];lastId=id;
    }
    static int settle(int index){return index==0?160:65;}
    // In one separate, unmeasured frame read the same viewport and depth buffer
    // immediately before and after the particle-stage listeners. This never edits
    // the frame, visibility, world, lamps or shader state. No system video capture.
    boolean paired;
    java.nio.ByteBuffer before,after;
    void illumination(RenderLevelStageEvent e,boolean open){
        if(paired||q.age<1||q.finished||q.time<39||q.time>=48||q.step>=scenes.length||
            !"alignMain".equals(scenes[q.step])||e.getStage()!=AFTER_PARTICLES)return;
        if(current!=null||glGetInteger(GL_READ_FRAMEBUFFER_BINDING)!=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING))
            throw new IllegalStateException("Frame target changed");
        // Coordinates in the simultaneous 757x505 view. Native GL order is bottom up.
        int x=155,y=54,w=480,h=326,stride=w*h*4;
        var data=java.nio.ByteBuffer.allocateDirect(stride*2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        var pos=e.getCamera().getPosition();
        var mat=e.getProjectionMatrix();
        glReadPixels(375+x,720-101-y-h,w,h,GL_RGBA,GL_UNSIGNED_BYTE,data.limit(stride));
        glReadPixels(375+x,720-101-y-h,w,h,GL_DEPTH_COMPONENT,GL_FLOAT,data.limit(2*stride).position(stride));
        System.out.printf(Locale.US,"D03 OCCLUSION %s at=%d target=%d rect=%d,%d,%d,%d matrix=%s,%s,%s,%s camera=%.6f,%.6f,%.6f%n",
            open?"before":"after",q.time,glGetInteger(GL_READ_FRAMEBUFFER_BINDING),x,y,w,h,mat.m22(),mat.m23(),mat.m32(),mat.m33(),pos.x,pos.y,pos.z);
        data.clear();
        if(open)before=data;
        else{
            if(before==null)throw new IllegalStateException("Unpaired image sample");
            after=data;paired=true;
        }
    }
    void writeImages()throws Exception{
        if(!paired)throw new IllegalStateException("Missing illumination sample");
        try(var channel=java.nio.channels.FileChannel.open(out.resolve("lamp.rgba-z"),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){
            for(var bytes:List.of(before,after))while(bytes.hasRemaining())channel.write(bytes);
        }
    }
    void head(RenderLevelStageEvent e){
        if(current==null){illumination(e,true);return;}
        if(e.getStage()==AFTER_BLOCK_ENTITIES)current.at(1);
        if(e.getStage()==AFTER_PARTICLES)current.at(3);
    }
    void tail(RenderLevelStageEvent e){
        if(current==null){illumination(e,false);return;}
        if(e.getStage()==AFTER_BLOCK_ENTITIES)current.at(2);
        if(e.getStage()==AFTER_PARTICLES)current.at(4);
    }
    void end(RenderFrameEvent.Post e){
        if(current==null)return;
        current.at(5);pending.addLast(current);current=null;
    }
    void collect(boolean ended){
        while(!pending.isEmpty()){
            Frame f=pending.getFirst();
            if(!ended&&glGetQueryObjecti(f.queries[5],GL_QUERY_RESULT_AVAILABLE)==GL_FALSE)return;
            pending.removeFirst();
            for(int j=0;j<6;j++)f.gpu[j]=glGetQueryObjecti64(f.queries[j],GL_QUERY_RESULT);
            trace.append(f.id).append(',').append(f.age).append(',').append(f.n).append(',').append(f.interval);
            for(int i=0;i<5;i+=2){
                int a=i==0?0:i-1,b=i==0?5:i;
                trace.append(',').append(f.host[b]-f.host[a]).append(',').append(f.gpu[b]-f.gpu[a]);
            }
            trace.append('\n');free.addLast(f);read++;
        }
    }
    void finish()throws Exception{
        if(current!=null)throw new IllegalStateException("unfinished samples");
        collect(true);
        for(Frame f:free)f.close();
        writeImages();
        Files.writeString(out.resolve("frames.csv"),trace,StandardOpenOption.CREATE_NEW);
        System.out.printf("D03 CLOCKS DONE views=%d read=%d dropped=%d%n",selected.size(),read,dropped);
    }
}
