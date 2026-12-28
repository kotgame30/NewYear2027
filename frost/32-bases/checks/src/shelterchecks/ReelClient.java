package shelterchecks;

import static com.mojang.blaze3d.platform.GlStateManager.*;
import com.mojang.blaze3d.pipeline.TextureTarget;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ArrayBlockingQueue;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

/** Optional film of a private integrated scenario. Only the Minecraft
 * colour attachment is read. OpenAL writes this instance's own mix. */
@EventBusSubscriber(modid="frostbases_checks",value=Dist.CLIENT)
public final class ReelClient {
    private static final boolean TAKES=java.util.Set.of("clip13","film14").contains(System.getProperty("frostbases.check","")) &&
        Boolean.getBoolean("frostbases.clientCheck") && Files.isRegularFile(Path.of("ALLOW-FROSTBASES-QA"));
    private static final int W=1600,H=900,FPS=30;
    private static final ArrayBlockingQueue<ByteBuffer> available=new ArrayBlockingQueue<>(8);
    private record Frame(int n,ByteBuffer rgba){}
    private static final ArrayBlockingQueue<Frame> ready=new ArrayBlockingQueue<>(10);
    private static volatile Throwable failure;
    private static TextureTarget target;
    private static Process encoder;
    private static Thread writer;
    private static long first;
    private static int written,duplicates;
    private static String last="";
    private static final File wave=new File("world.wav");

    @SubscribeEvent public static void hud(RenderGuiEvent.Pre e){
        if(TAKES && ReelTrial.started)e.setCanceled(true);
    }
    @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles e){
        if(!TAKES || !ReelTrial.started)return;
        var motion=ReelTrial.pan;
        if(motion==null)return;
        double t=Math.min(1,Math.max(0,(System.nanoTime()-motion.start())/motion.duration()));
        float f=(float)(t*t*(3-2*t)-.5);
        e.setYaw(e.getYaw()+f*motion.yaw());
        e.setPitch(e.getPitch()+f*motion.pitch());
    }
    @SubscribeEvent public static void keys(ClientTickEvent.Post e){
        if(!TAKES || !ReelTrial.started)return;
        var game=Minecraft.getInstance();
        if(game.player==null || !game.hasSingleplayerServer())return;
        if(ReelTrial.hands || "film14".equals(System.getProperty("frostbases.check")))game.getToasts().clear();
        if("swing".equals(ReelTrial.mark) && game.level!=null &&
                game.level.getBlockEntity(new net.minecraft.core.BlockPos(120,61,-25)) instanceof frostbases.Node n){
            if(!n.open() && n.testing() && n.phase(0)>.97f)ReelTrial.sawLid=true;
            if(ReelTrial.sawLid && !n.open() && !n.testing() && n.phase(0)<.01f)ReelTrial.sawClose=true;
        }
        if(ReelTrial.forward && game.player.getZ()<=ReelTrial.stopZ)ReelTrial.forward=false;
        game.options.keyDown.setDown(ReelTrial.back);
        game.options.keyJump.setDown(ReelTrial.jump);
        game.options.keyUp.setDown(ReelTrial.forward);
        game.options.keyLeft.setDown(ReelTrial.left);
        game.options.keyRight.setDown(ReelTrial.right);
        game.options.keyUse.setDown(ReelTrial.shield);
        game.options.hideGui=!ReelTrial.hands;
    }
    private static void begin() throws IOException {
        var program=Path.of(System.getProperty("frostbases.encoder"));
        if(!program.isAbsolute() || !program.getFileName().toString().startsWith("ffmpeg") || !Files.isRegularFile(program))
            throw new IOException("Missing local ffmpeg");
        for(int i=0;i<8;i++)available.add(ByteBuffer.allocateDirect(W*H*4));
        int read=_getInteger(0x8caa),draw=_getInteger(0x8ca6);
        target=new TextureTarget(W,H,false,Minecraft.ON_OSX);
        _glBindFramebuffer(0x8ca8,read);_glBindFramebuffer(0x8ca9,draw);
        encoder=new ProcessBuilder(program.toString(),"-hide_banner","-loglevel","error","-nostdin",
            "-f","rawvideo","-pix_fmt","rgba","-video_size",W+"x"+H,"-framerate","30","-i","pipe:0","-an",
            "-vf","vflip,scale=in_range=full:out_range=tv:out_color_matrix=bt709,format=yuv420p",
            "-colorspace","bt709","-color_primaries","bt709","-color_trc","bt709",
            "-threads","5","-c:v","libx264","-crf","14","-preset","ultrafast","-n","reel.mp4")
            .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(new File("encode.log")).start();
        writer=new Thread(()->{
            try(var output=Channels.newChannel(encoder.getOutputStream())){
                while(true){
                    Frame f=ready.take();if(f.n<0)return;
                    for(int i=0;i<f.n;i++){
                        f.rgba.rewind();while(f.rgba.hasRemaining())output.write(f.rgba);
                    }
                    available.put(f.rgba);
                }
            }catch(Throwable ex){failure=ex;}
        },"Yard colour buffer");
        writer.setDaemon(true);writer.start();
        first=System.nanoTime();
        System.out.println("FROSTBASES REEL source "+Minecraft.getInstance().getMainRenderTarget().viewWidth+
                "x"+Minecraft.getInstance().getMainRenderTarget().viewHeight+" -> "+W+"x"+H);
    }
    private static void finish() throws Exception {
        ready.put(new Frame(-1,null));
        writer.join(10000);
        if(writer.isAlive() || failure!=null || !encoder.waitFor(12,java.util.concurrent.TimeUnit.SECONDS) || encoder.exitValue()!=0)
            throw new IOException("Frame encoder stopped",failure);
        target.destroyBuffers();
        target=null;
        System.out.println("FROSTBASES REEL "+written+" frames, "+duplicates+" duplicated");
        ReelTrial.started=false;
        ReelTrial.done=true;
    }
    @SubscribeEvent public static void capture(RenderFrameEvent.Post e){
        if(!TAKES || !ReelTrial.started || ReelTrial.done)return;
        var game=Minecraft.getInstance();
        if(!game.hasSingleplayerServer() || game.level==null || game.player==null)return;
        try{
            if(failure!=null)throw new IOException("ffmpeg failed",failure);
            if(target==null)begin();
            var stamp=ReelTrial.mark;
            if(!stamp.equals(last)){
                last=stamp;
                System.out.printf("FROSTBASES TAKE %s %d %d %d%n",stamp,written,wave.length(),System.currentTimeMillis());
            }
            if(ReelTrial.stop){finish();return;}
            int next=1+(int)((System.nanoTime()-first)*FPS/1_000_000_000L);
            if(next<=written)return;
            ByteBuffer rgba=available.poll();if(rgba==null)return;
            var scene=game.getMainRenderTarget();
            int h=Math.min(scene.viewHeight,scene.viewWidth*9/16),w=Math.min(scene.viewWidth,scene.viewHeight*16/9);
            int x=(scene.viewWidth-w)/2,y=(scene.viewHeight-h)/2;
            int read=_getInteger(0x8caa),draw=_getInteger(0x8ca6);
            try{
                _glBindFramebuffer(0x8ca8,scene.frameBufferId);
                _glBindFramebuffer(0x8ca9,target.frameBufferId);
                _glBlitFrameBuffer(x,y,x+w,y+h,0,0,W,H,0x4000,0x2601);
                _glBindFramebuffer(0x8ca8,target.frameBufferId);
                _readPixels(0,0,W,H,0x1908,0x1401,rgba.clear());
            }finally{
                _glBindFramebuffer(0x8ca8,read);_glBindFramebuffer(0x8ca9,draw);
            }
            ready.put(new Frame(next-written,rgba));
            duplicates+=next-written-1;
            written=next;
        }catch(Exception ex){
            ReelTrial.started=false;
            if(encoder!=null)encoder.destroy();
            ex.printStackTrace();PowerTrial.blocked="isolated reel "+ex;
        }
    }
}
