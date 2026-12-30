package fw.aware;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public class VeilView {
 record Fade(long start,long until,float from,boolean out,float amount){
  float value(double t){float x=Indicator.ease((float)(t-start)/(out?7:11));return out?from*(1-x):from+(amount-from)*x;}
 }
 static final Map<Integer,Fade> states=new HashMap<>();
 static void receive(Cloak.Veil v){
  var l=Minecraft.getInstance().level;if(l==null)return;
  long now=l.getGameTime();var prev=states.get(v.id());
  states.put(v.id(),new Fade(now,now+(v.ticks()>0?v.ticks()+8:8),prev==null?0:prev.value(now),v.ticks()==0,v.depth()==2?1.19f:v.depth()==1?1.112f:1));
 }
 public static int tint(Entity p){
  var f=states.get(p.getId());if(f==null||p.isInvisible())return -1;
  float x=f.value(p.level().getGameTime()+Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
  return (255-Math.round(209*x))<<24|(255-Math.round(80*x))<<16|(255-Math.round(51*x))<<8|255;
 }
 @SubscribeEvent public static void clear(LevelEvent.Unload e){if(e.getLevel().isClientSide())states.clear();}
 @SubscribeEvent public static void attack(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered e){
  var p=Minecraft.getInstance().player;
  if(e.isAttack()&&p!=null&&!Shadow.blade(p)&&states.containsKey(p.getId()))PacketDistributor.sendToServer(new Cloak.Break());
 }
 @SubscribeEvent public static void tick(ClientTickEvent.Post e){
  var mc=Minecraft.getInstance();var l=mc.level;if(l==null||mc.isPaused())return;
  while(Keys.key.consumeClick())if(mc.screen==null)PacketDistributor.sendToServer(new Cloak.Cast());
  long t=l.getGameTime();states.entrySet().removeIf(x->t>=x.getValue().until);
  for(var entry:states.entrySet()){
   var p=l.getEntity(entry.getKey());var f=entry.getValue();double age=t-f.start;
   if(p==null||age>10||age<0)continue;
   for(int i=0;i<4;i++){
    double a=age*.48+i*Math.PI*.5,r=f.out?.3+age*.048:.7-age*.041;
    double x=Math.cos(a)*r,z=Math.sin(a)*r,y=.12+1.6*(f.out?1-age/10:age/10);
    var q=mc.particleEngine.createParticle(i%2==0?ParticleTypes.END_ROD:ParticleTypes.SMOKE,p.getX()+x,p.getY()+y,p.getZ()+z,0,0,0);
    if(q!=null){q.setColor(.55f,.49f,.95f);q.scale(.64f);q.setParticleSpeed(-z*.065,.024,x*.065);q.setLifetime(10);}
   }
  }
 }
 @EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
 static class Keys {
  static final KeyMapping key=new KeyMapping("key.frosteye.cloak",91,"key.categories.gameplay");
  @SubscribeEvent public static void keys(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent e){e.register(key);}
 }
}
