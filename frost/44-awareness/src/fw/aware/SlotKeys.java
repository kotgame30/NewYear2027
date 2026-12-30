package fw.aware;
import net.minecraft.client.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public class SlotKeys {
 static final KeyMapping[] keys={key(1,90),key(2,88),key(3,67)};
 static KeyMapping key(int n,int code){return new KeyMapping("key.frosteye.slot"+n,code,"key.categories.gameplay");}
 @SubscribeEvent public static void register(RegisterKeyMappingsEvent e){for(var key:keys)e.register(key);}
 @SubscribeEvent public static void tick(ClientTickEvent.Post e){
  var mc=Minecraft.getInstance();
  dispatch(mc.options,mc.screen==null&&mc.player!=null&&mc.level!=null,PacketDistributor::sendToServer);
 }
 static void dispatch(Options o,boolean inGame,java.util.function.Consumer<Loadout.Request> sender){
  for(int j=0;j<3;j++)while(keys[j].consumeClick())if(inGame)
   sender.accept(new Loadout.Request(-1,j,(o.keyUp.isDown()?1:0)-(o.keyDown.isDown()?1:0),(o.keyLeft.isDown()?1:0)-(o.keyRight.isDown()?1:0)));
 }
}
