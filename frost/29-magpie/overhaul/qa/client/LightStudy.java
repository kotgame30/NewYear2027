package magpieqa;

import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.file.*;
import java.util.Set;
import net.minecraft.client.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.opengl.GL11;

/** QA only. Read back the live framebuffer either side of the normal-priority
 * light draw. A hanging lantern and its opening shutter must be in exactly the
 * same position in both screenshots. Neither tick time nor the effect is changed.
 */
final class LightStudy {
    static final Set<String> subjects=Set.of("glow","stairs","sconce","lanterns","azure",
        "tallow","print","paper","saffron","enamel");
    private final Gallery gallery;
    private String pending;
    private RenderLevelStageEvent first;
    LightStudy(Gallery gallery){this.gallery=gallery;}
    boolean active(){
        return Gallery.run.startsWith("studio")||Gallery.run.startsWith("wick")||Gallery.run.startsWith("meter");
    }
    void request(String id){
        if(!active()||!subjects.contains(id))return;
        if(pending!=null)throw new IllegalStateException("Frame still pending "+pending);
        pending=id;
    }
    boolean busy(){return pending!=null;}
    private void save(String name)throws Exception{
        var m=Minecraft.getInstance();
        if(!m.isDemo()||m.getSingleplayerServer()==null||!Files.isRegularFile(Path.of("gallery.qa")))
            throw new IllegalStateException("Wrong profile");
        var p=Path.of("shots",Gallery.run,"pair",name,pending+".png");
        Files.createDirectories(p.getParent());
        int prev=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try(var im=Screenshot.takeScreenshot(m.getMainRenderTarget())){im.writeToFile(p);}
        finally{RenderSystem.bindTexture(prev);}
    }
    void before(RenderLevelStageEvent e){
        if(pending==null||e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        try{
            if(first!=null)throw new IllegalStateException("Nested draw");
            first=e;
            save("off");
        }catch(Throwable failure){gallery.error=failure;pending=null;first=null;}
    }
    void after(RenderLevelStageEvent e){
        if(pending==null||e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        try{
            if(first!=e)throw new IllegalStateException("Frame changed");
            save("on");
            var m=Minecraft.getInstance();
            System.out.println("PAIR "+pending+" camera="+m.player.position()+" eye="+e.getCamera().getPosition()+" tick="+m.level.getGameTime());
        }catch(Throwable failure){gallery.error=failure;}
        finally{pending=null;first=null;}
    }
}
