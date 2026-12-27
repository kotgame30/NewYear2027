package lynx.qa;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.*;

/** Local demo video. Every frame is read back from Minecraft's main render target.
 * One reusable transfer buffer; no loose images and no desktop/audio capture. */
final class Recorder {
    final String tool=System.getProperty("lynx.ffmpeg","");
    final boolean enabled=!tool.isEmpty();
    Process encoder;
    OutputStream pipe;
    String key;
    int frames,width,height;
    ByteBuffer frame;
    // Log just our mod's sound events. Neither the system mixer nor the
    // player's microphone, songs or any other application's output is read.
    void request(net.neoforged.neoforge.client.event.sound.PlaySoundEvent event){
        if(!enabled||key==null)return;
        var s=event.getOriginalSound();
        if(s==null||!s.getLocation().getNamespace().equals("bluetrace"))return;
        var mc=Minecraft.getInstance();
        if(mc.player==null)return;
        double range=mc.player.getEyePosition().distanceTo(new net.minecraft.world.phys.Vec3(s.getX(),s.getY(),s.getZ()));
        // This event precedes SoundInstance.resolve. Volume and pitch
        // accessors can dereference a missing sample or advance its RNG.
        System.out.println("LYS SOUND "+key+" "+frames+" "+s.getLocation().getPath()+" "+(s.isRelative()?0:range));
    }
    void write(Minecraft mc,String id){
        if(!enabled)return;
        try{
            if(!id.equals(key)){
                close();
                if(!id.matches("[A-Za-z0-9_-]+"))throw new IllegalArgumentException(id);
                key=id;frames=0;
                var target=mc.getMainRenderTarget();
                width=target.width;height=target.height;
                frame=ByteBuffer.allocate(width*height*4).order(ByteOrder.LITTLE_ENDIAN);
                encoder=new ProcessBuilder(tool,"-nostdin","-hide_banner","-loglevel","error",
                    "-f","rawvideo","-pix_fmt","rgba","-video_size",width+"x"+height,"-framerate","20","-i","pipe:0",
                    "-an","-c:v","libx264","-preset","veryfast","-threads","2","-pix_fmt","yuv420p","-crf","17",
                    "-movflags","+faststart","-n","shots/"+key+".mp4").redirectError(ProcessBuilder.Redirect.INHERIT).start();
                pipe=encoder.getOutputStream();
                System.out.println("LYS RECORD "+key+" "+width+" "+height);
            }
            try(var pixels=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
                if(pixels.getWidth()!=width||pixels.getHeight()!=height)throw new IOException("render size changed");
                frame.asIntBuffer().put(pixels.getPixelsRGBA());
                pipe.write(frame.array());
                frames++;
            }
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    void close(){
        if(encoder==null)return;
        try{
            pipe.close();
            if(!encoder.waitFor(20,TimeUnit.SECONDS)||encoder.exitValue()!=0)throw new IOException("encoder error");
            System.out.println("LYS RECORDED "+key+" "+frames+" frames");
            encoder=null;pipe=null;key=null;frame=null;
        }catch(Exception e){throw new IllegalStateException(e);}
    }
}
