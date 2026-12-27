package magpieqa;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.opengl.GL11;

/** Repeated 2x2 crossover in one client. Detach just the public additive subscriber
 * between windows. The same build, pose collection, block lighting and camera remain.
 * Confirm the condition using one same-frame readback during each untimed warmup. */
final class Crossover {
    static boolean wanted(){return Gallery.run.startsWith("crossmeter");}
    private final Gallery gallery;
    private static final String PATTERN="10010110";
    private boolean lit=true,probe;
    private String interval;
    private int[] before;
    private RenderLevelStageEvent event;
    private long clock;
    private int writes;
    Crossover(Gallery g){gallery=g;}
    boolean enabled(){return lit;}
    private int[] pixels()throws Exception{
        var m=Minecraft.getInstance();
        int prev=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try(var im=Screenshot.takeScreenshot(m.getMainRenderTarget())){return im.getPixelsRGBA();}
        finally{RenderSystem.bindTexture(prev);}
    }
    void start(RenderLevelStageEvent e){
        if(!probe||e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        try{
            if(event!=null)throw new IllegalStateException("Nested frame");
            event=e;
            before=pixels();
        }catch(Throwable ex){gallery.error=ex;probe=false;}
    }
    void end(RenderLevelStageEvent e){
        if(!probe||e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        try{
            if(event!=e)throw new IllegalStateException("Frame changed");
            int[] after=pixels();
            if(after.length!=before.length||before.length!=1280*720)throw new IllegalStateException("Dimensions");
            writes=0;
            for(int i=0;i<after.length;i++)if(((before[i]^after[i])&0xffffff)!=0)writes++;
            if(!lit&&writes!=0)throw new IllegalStateException("Pass still lit "+interval+" pixels="+writes);
            if(lit&&interval.startsWith("glow_")&&writes<150)throw new IllegalStateException("Pass missing");
        }catch(Throwable ex){gallery.error=ex;}
        finally{event=null;before=null;probe=false;}
    }
    boolean window(String key,int view,int frame)throws Exception{
        int repeat=frame/40,elapsed=frame%40;
        if(elapsed==0){
            interval=key+"_"+repeat;
            lit=(PATTERN.charAt(repeat)=='1')^(view%2==1);
        }
        if(elapsed==2)probe=true;
        if(elapsed==10){
            if(probe)throw new IllegalStateException("Readback overdue");
            clock=System.nanoTime();
            gallery.meter.start(interval);
        }
        if(elapsed!=39)return false;
        gallery.meter.end();
        var cam=Minecraft.getInstance().gameRenderer.getMainCamera();
        System.out.println("CROSS "+interval+" lit="+lit+" pixels="+writes+" timeNs="+(System.nanoTime()-clock)+
            " yaw="+cam.getYRot()+" pitch="+cam.getXRot()+" eye="+cam.getPosition());
        if(repeat+1<PATTERN.length())return false;
        lit=true;
        return true;
    }
}
