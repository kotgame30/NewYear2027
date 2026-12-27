package qa.skills;
import java.util.*;
import static qa.skills.Probe.*;
import net.minecraft.client.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.server.level.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Same clock, launcher, resolution, settings and anchors on both snapshots.
 * Pre..post covers server-tick event work; frametime includes presentation/throttling.
 * No recording while loading, rendering screenshots or switching dimensions. */
final class Measure {
    record Scene(String slug,double x,double y,double z,float yaw,float pitch){}
    static final Scene[] anchors={
        new Scene("stage",1662.5,73.2,-1583.5,180,13),
        new Scene("watch",3856.5,131,-49.5,180,14),
        new Scene("garden",2168.5,150,-2765.5,180,12),
        new Scene("forest",32.5,165.2,870.5,180,14)
    };
    static int index;
    static long last;
    static final List<Long> frames=new ArrayList<>();
    static volatile boolean sampling;
    static volatile boolean ready;
    static final List<Long> ticks=Collections.synchronizedList(new ArrayList<>());
    static long start;
    static void draw(RenderFrameEvent.Post e){
        if(!sampling)return;
        long now=System.nanoTime();if(last!=0)frames.add(now-last);
        last=now;
    }
    static void pre(ServerTickEvent.Pre e){start=sampling?System.nanoTime():0;}
    static void post(ServerTickEvent.Post e){if(sampling&&start!=0)ticks.add(System.nanoTime()-start);}
    static void stat(String label,String type,List<Long> times){
        var x=new ArrayList<>(times);int n=x.size();
        if(n<50)throw new IllegalStateException(label+" short sample "+n);
        Collections.sort(x);
        var runtime=Runtime.getRuntime();
        row("perf","scene",label,"side",type,"n",n,"p50",x.get(n/2)/1e6,
            "p95",x.get((int)Math.ceil(n*.95)-1)/1e6,"p99",x.get((int)Math.ceil(n*.99)-1)/1e6,
            "peak",x.getLast()/1e6,"over50",x.stream().filter(v->v>50000000).count(),
            "rate",1e9*n/x.stream().mapToLong(Long::longValue).sum(),"heapUsedMiB",(runtime.totalMemory()-runtime.freeMemory())/1048576,
            "us",times.stream().map(v->v/1000).toList());
    }
    static void step(Display d,Minecraft m,int t)throws Exception{
        if(d.broken!=null)throw new IllegalStateException(d.broken);
        var server=m.getSingleplayerServer();
        if(t==35){
            m.setScreen(null);m.options.guiScale().set(2);m.resizeDisplay();
            m.options.hideGui=true;
            m.setWindowActive(true);
            var bus=NeoForge.EVENT_BUS;bus.addListener(Measure::draw);bus.addListener(Measure::pre);bus.addListener(Measure::post);
            row("viewport","w",m.getWindow().getWidth(),"h",m.getWindow().getHeight(),
               "render",m.options.renderDistance().get(),"fpsLimit",m.options.framerateLimit().get(),
               "simulation",m.options.simulationDistance().get(),"vsync",m.options.enableVsync().get(),
               "gpu",org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_RENDERER),
               "packs",m.getResourcePackRepository().getSelectedIds());
        }
        if(t<65)return;
        int local=(t-65)%442;
        index=(t-65)/442;
        if(index>=anchors.length){end();m.stop();return;}
        var cam=anchors[index];
        if(local==0){
            sampling=false;ready=false;
            m.setWindowActive(true);
            server.execute(()->{
                try{
                    var p=server.getPlayerList().getPlayers().getFirst();var w=p.serverLevel();
                    server.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);
                    w.setDayTime(2500);w.setWeatherParameters(12000,0,false,false);
                    p.setGameMode(GameType.SPECTATOR);
                    p.teleportTo(w,cam.x,cam.y,cam.z,cam.yaw,cam.pitch);
                    ready=true;
                }catch(Throwable failure){d.broken=failure;}
            });
        }
        if(local==8&&!ready){d.t--;return;}
        if(local==158){Display.shot(m,cam.slug);}
        if(local==210){
            row("camera","scene",cam.slug,"x",m.player.getX(),"y",m.player.getY(),"z",m.player.getZ(),
                "yaw",m.player.getYRot(),"pitch",m.player.getXRot(),"active",m.isWindowActive(),
                "status",m.screen==null?"world":m.screen.getClass().getName(),"sections",m.levelRenderer.countRenderedSections());
            frames.clear();ticks.clear();last=0;sampling=true;
        }
        if(local==430){
            sampling=false;stat(cam.slug,"frame",frames);stat(cam.slug,"integrated",ticks);
        }
    }
}
