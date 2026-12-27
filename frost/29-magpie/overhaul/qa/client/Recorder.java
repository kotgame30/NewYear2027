package magpieqa;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.*;

/** Capture only the game render target. A raw pixel pipe to a local encoder; no desktop,
 * microphone, other applications, frame dumps or launcher changes. */
final class Recorder implements Closeable {
    private final Process encoder;
    private final OutputStream pipe;
    private final byte[] rgba;
    private final IntBuffer pixels;
    private int frames;
    Recorder(Minecraft client,Path folder) throws Exception {
        Files.createDirectories(folder);
        var target=client.getMainRenderTarget();
        int w=target.width,h=target.height;
        if(w%2!=0||h%2!=0)throw new IOException("Odd dimensions");
        rgba=new byte[w*h*4];
        pixels=ByteBuffer.wrap(rgba).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
        encoder=new ProcessBuilder(System.getProperty("magpie.encoder"),"-hide_banner","-loglevel","error","-nostdin",
                "-f","rawvideo","-pixel_format","rgba","-video_size",w+"x"+h,"-framerate","20","-i","pipe:0","-an",
                "-c:v","libx264","-threads","3","-pix_fmt","yuv420p","-preset","veryfast","-crf",Journey.wanted()?"21":"15",
                "-maxrate",Journey.wanted()?"6200k":"40000k","-bufsize",Journey.wanted()?"12400k":"80000k",
                "-movflags","+faststart","-y",folder.resolve("theatre.mp4").toAbsolutePath().toString())
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        pipe=encoder.getOutputStream();
        System.out.println("FILM "+w+"x"+h+" @20");
    }
    void frame(Minecraft client,Path still) throws IOException {
        try(var im=Screenshot.takeScreenshot(client.getMainRenderTarget())){
            int[] src=im.getPixelsRGBA();
            if(src.length!=pixels.capacity())throw new IOException("Resolution changed");
            pixels.clear();pixels.put(src);
            pipe.write(rgba);
            if(still!=null)im.writeToFile(still);
            frames++;
        }
    }
    @Override public void close()throws IOException {
        try{
            pipe.close();
            if(!encoder.waitFor(40,TimeUnit.SECONDS)||encoder.exitValue()!=0)throw new IOException("Encoder stopped");
            System.out.println("FILM frames="+frames);
        }catch(InterruptedException ex){throw new IOException(ex);}
    }
}
