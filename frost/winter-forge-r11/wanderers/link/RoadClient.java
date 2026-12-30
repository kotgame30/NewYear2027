package fw.wander;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.BossEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.nio.file.*;
import java.util.*;

@EventBusSubscriber(modid="frostwanderers",value=Dist.CLIENT)
public final class RoadClient {
    static final Path folder=Path.of(System.getProperty("wander.dir"));
    static boolean started,ending,joined;
    static int ticks;
    static Set<String> seen=new HashSet<>();
    static void signal(String key)throws Exception{
        if(seen.add(key)){
            System.out.println("WANDER LINK "+key);
            Files.writeString(folder.resolve("seen-"+key),"ok");
        }
    }
    static void photo(Minecraft mc,String key)throws Exception{
        if(seen.add("pic-"+key))Screenshot.grab(folder.toFile(),key+".png",mc.getMainRenderTarget(),c->{});
    }
    @SubscribeEvent public static void onTick(ClientTickEvent.Post e){
        Minecraft mc=Minecraft.getInstance();if(ending)return;
        try{
            mc.options.pauseOnLostFocus=false;
            if(!started&&mc.screen instanceof TitleScreen&&mc.getOverlay()==null){
                started=true;org.lwjgl.glfw.GLFW.glfwHideWindow(mc.getWindow().getWindow());
                String address="127.0.0.1:"+Integer.getInteger("wander.port");
                ConnectScreen.startConnecting(mc.screen,mc,ServerAddress.parseString(address),
                    new ServerData("Roaming combat check",address,ServerData.Type.LAN),false,null);
                return;
            }
            if(!started)return;
            if(++ticks>6000)throw new AssertionError("timeout");
            if(Files.exists(folder.resolve("exit"))){ending=true;signal("done");mc.stop();return;}
            if(mc.player==null||mc.level==null){
                if(mc.screen instanceof DisconnectedScreen||joined)throw new AssertionError("disconnect");
                return;
            }
            if(!joined){joined=true;signal("joined");}
            if(mc.screen instanceof PauseScreen)mc.setScreen(null);
            if(ticks%100==0)System.out.println("WANDER LINK tick="+ticks+" at "+mc.player.position()+" screen="+(mc.screen==null?"game":mc.screen.getClass().getSimpleName()));
            var health=mc.gui.getBossOverlay();
            var field=health.getClass().getDeclaredField("events");field.setAccessible(true);
            var events=(Map<?,?>)field.get(health);
            for(var entity:mc.level.entitiesForRendering()){
                if(entity instanceof Walker m){
                    String k=m.kind.key;
                    if(m.echo){signal("reflection");continue;}
                    signal("actor-"+k);
                    for(var object:events.values()){
                        if(object instanceof BossEvent bar&&bar.getName().getString().equals(m.getName().getString())&&bar.getProgress()>0)signal("bar-"+k);
                    }
                    if(m.motion()!=Move.IDLE){
                        signal("move-"+k+"-"+m.motion());
                        if(m.phase()>=m.motion().impact-4)photo(mc,k+"-"+m.motion());
                    }
                    if(m.pace>.16)signal("stride-"+k);
                }else if(entity instanceof Comet c)signal("bolt-"+c.form());
                else if(entity instanceof ItemEntity item){
                    var id=BuiltInRegistries.ITEM.getKey(item.getItem().getItem());
                    if(id.getNamespace().equals("frosteye")&&id.getPath().startsWith("codex_"))signal("drop-"+id.getPath());
                }
            }
        }catch(Throwable failure){
            failure.printStackTrace();System.out.println("WANDER LINK FAIL "+failure);
            ending=true;mc.stop();
        }
    }
}
