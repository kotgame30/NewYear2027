package magpieqa;

import java.lang.invoke.*;
import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Test-only bracket, never used for films or actual play. Other mods also draw
 * at AFTER_PARTICLES. A priority pair would include their weather and foliage,
 * so wrap just the unmodified public subscriber on this disposable demo.
 */
final class DrawGate {
    private final Gallery gallery;
    private MethodHandle draw;
    DrawGate(Gallery g){gallery=g;}
    void arm()throws Exception{
        if(draw!=null||!(gallery.pairs.active()||Crossover.wanted()))return;
        var m=Minecraft.getInstance();
        if(!m.isDemo()||m.getSingleplayerServer()==null||!Files.isRegularFile(Path.of("gallery.qa")))
            throw new IllegalStateException("Lab only");
        Class<?> lamp=Class.forName("fw.theatre.LanternLight");
        var method=lamp.getMethod("scatter",RenderLevelStageEvent.class);
        method.setAccessible(true);
        draw=MethodHandles.lookup().unreflect(method);
        NeoForge.EVENT_BUS.unregister(lamp);
        NeoForge.EVENT_BUS.addListener(this::render);
        System.out.println("OPTICAL BRACKET "+lamp.getName()+"."+method.getName());
    }
    private void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||gallery.error!=null)return;
        try{
            if(Crossover.wanted()){
                gallery.cross.start(e);
                if(gallery.cross.enabled())draw.invokeExact(e);
                gallery.cross.end(e);
            }else{
                gallery.pairs.before(e);
                draw.invokeExact(e);
                gallery.pairs.after(e);
            }
        }catch(Throwable failure){gallery.error=failure;}
    }
}
