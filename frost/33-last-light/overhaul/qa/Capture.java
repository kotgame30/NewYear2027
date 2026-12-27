package d03;

import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.*;
import net.minecraft.resources.*;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

import static d03.GlassQA.*;

/** In-client test recorder. No desktop, microphone, system audio or unrelated windows. */
final class Capture implements AutoCloseable {
    private Process encoder;
    private OutputStream pipe;
    private byte[] rgba;
    private BufferedWriter survey;
    private int w,h,frames;
    private String previous="";
    private boolean closed;
    void frame(Minecraft mc,String scene,int age)throws Exception{
        if(closed)return;
        try(var im=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            if(encoder==null){
                w=im.getWidth();h=im.getHeight();
                rgba=new byte[w*h*4];
                if(Vignette.active){
                    survey=Files.newBufferedWriter(out.resolve("lenses.csv"));
                    survey.write("frame,scene,x,y,z,yaw,pitch\n");
                }
                var ff=Path.of(System.getProperty("d03.ffmpeg"));
                if(!Files.isRegularFile(ff))throw new IOException("missing encoder");
                encoder=new ProcessBuilder(ff.toString(),"-hide_banner","-loglevel","error","-nostdin","-y",
                    "-f","rawvideo","-pix_fmt","rgba","-video_size",w+"x"+h,"-framerate","20","-i","pipe:0",
                    "-an","-vf","pad=ceil(iw/2)*2:ceil(ih/2)*2","-c:v","libx264","-preset","veryfast",
                    "-threads","3","-crf","17","-pix_fmt","yuv420p","-movflags","+faststart",out.resolve("play.mp4").toString())
                    .redirectError(out.resolve("encoder.log").toFile()).start();
                pipe=encoder.getOutputStream();
            }
            if(w!=im.getWidth()||h!=im.getHeight())throw new IOException("render target resized");
            if(!previous.equals(scene)){
                System.out.println("D03 VIDEO frame="+frames+" scene="+scene+" age="+age+" time="+mc.level.getGameTime());
                previous=scene;
            }
            ByteBuffer.wrap(rgba).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().put(im.getPixelsRGBA());
            if(survey!=null){
                // Record the actual view attached to this render target. In particular,
                // preserve a repeated frame if the game itself missed a presentation.
                var cam=mc.gameRenderer.getMainCamera();
                var eye=cam.getPosition();
                survey.write(String.format(Locale.ROOT,"%d,%s,%.8f,%.8f,%.8f,%.6f,%.6f%n",
                    frames,scene,eye.x,eye.y,eye.z,cam.getYRot(),cam.getXRot()));
            }
            pipe.write(rgba);
            frames++;
        }
    }
    private record Pending(net.minecraft.client.resources.sounds.SoundInstance instance,int frame,long tick,double distance){}
    private final Queue<Pending> pending=new java.util.concurrent.ConcurrentLinkedQueue<>();
    // PlaySoundEvent precedes the sound engine's resource lookup. Inspect it only after dispatch.
    void flush(){
        for(Pending p;(p=pending.poll())!=null;){
            var s=p.instance;
            boolean resolved=s.getSound()!=null;
            float volume=resolved?s.getVolume():1,pitch=resolved?s.getPitch():1;
            System.out.printf(Locale.US,"D03 SFX %d %d %s %.2f %.2f %.2f resolved=%b%n",p.frame,p.tick,s.getLocation().getPath(),volume,pitch,p.distance,resolved);
        }
    }
    void sound(PlaySoundEvent event){
        var s=event.getOriginalSound();
        if(s==null||!s.getLocation().getNamespace().equals("fwnocturne"))return;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null)return;
        double d=s.isRelative()?0:mc.player.getEyePosition().distanceTo(new net.minecraft.world.phys.Vec3(s.getX(),s.getY(),s.getZ()));
        pending.add(new Pending(s,frames,mc.level.getGameTime(),d));
    }
    public void close()throws IOException{
        if(encoder==null||closed)return;
        closed=true;
        if(survey!=null)survey.close();
        pipe.close();
        try{
            if(!encoder.waitFor(45,TimeUnit.SECONDS)||encoder.exitValue()!=0)throw new IOException("encoder failed");
        }catch(InterruptedException ex){throw new IOException(ex);}
        System.out.println("D03 VIDEO DONE "+frames+" frames "+w+"x"+h);
    }
}
