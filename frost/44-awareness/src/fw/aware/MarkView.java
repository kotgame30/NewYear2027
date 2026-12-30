package fw.aware;
import net.minecraft.client.*;
import net.minecraft.world.entity.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class MarkView {
 static LivingEntity target;
 static long until;static int duration;
 static void receive(Shadow.Fx fx){
  var l=Minecraft.getInstance().level;
  target=l!=null&&fx.ticks()>0&&l.getEntity(fx.id()) instanceof LivingEntity t?t:null;
  duration=20*fx.ticks();until=target==null?0:l.getGameTime()+duration;
 }
 public static boolean marked(Entity e){
  return e!=null&&e==target&&target.isAlive()&&e.level().getGameTime()<until;
 }
 @SubscribeEvent public static void tick(ClientTickEvent.Post e){
  var mc=Minecraft.getInstance();
  if(target!=null&&(mc.player==null||!mc.player.isAlive()||target.level()!=mc.level||!marked(target)))target=null;
  while(Keys.mark.consumeClick())if(mc.screen==null&&mc.player!=null)PacketDistributor.sendToServer(new Mark.Request());
 }
 @SubscribeEvent public static void hud(RenderGuiEvent.Post e){
  if(!marked(target)||Minecraft.getInstance().options.hideGui)return;
  var g=e.getGuiGraphics();int x=g.guiWidth()/2,y=g.guiHeight()/2+15;
  int n=(int)(until-target.level().getGameTime());
  int w=Math.clamp(n,0,20);
  g.fill(x-12,y-1,x+13,y+2,0xaa190e33);

  int half=(11*n+duration-1)/duration;
  g.fill(x-half,y,x+half+1,y+1,w<20?0xffffebbc:0xffdeb0ff);
 }
 @EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
 static class Keys {
  static final KeyMapping mark=new KeyMapping("key.frosteye.mark",59,"key.categories.gameplay");
  @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(mark);}
 }
}
