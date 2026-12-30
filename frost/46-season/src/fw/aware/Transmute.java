package fw.aware;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionResult;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import static fw.aware.Alchemy.*;

@EventBusSubscriber(modid="frosteye")
public class Transmute {
 static int spent(ServerPlayer p){int sum=0;for(int i=1;i<=15;i++)sum+=northatlas.SeasonRates.value(i+90,r(p,i));return sum;}
 static boolean learnRank(ServerPlayer p){
  int lv=r(p,16);
  if(!state(p).getBoolean("tome")||lv>=2||!SeasonProgress.canStudy(p,143)||r(p,2)<1||r(p,10)<1||lv==1&&r(p,3)<1)return false;
  if(!northatlas.AtlasPoints.chargeAlchemy(p,3))return false;
  state(p).putInt("r16",lv+1);p.playNotifySound(SoundEvents.PLAYER_LEVELUP,SoundSource.PLAYERS,.35f,1.35f);return true;
 }
 static int researchProgress(ServerPlayer p){
  if(state(p).getBoolean("tome")||book(p.getOffhandItem())||find(p,Transmute::book)>=0)return 3;
  return Math.min(2,Integer.bitCount(state(p).getInt("research")));
 }
 static void research(ServerPlayer p,int recipe){
  var d=state(p);if(d.getBoolean("tome"))return;
  int mask=d.getInt("research")|(1<<recipe);d.putInt("research",mask);
  if(Integer.bitCount(mask)<3){Cloak.msg(p,"Исследование составов · "+Integer.bitCount(mask)+"/3");return;}
  if(find(p,Transmute::book)>=0||book(p.getOffhandItem()))return;
  d.remove("research");
  var s=label(new ItemStack(Items.BOOK),"Трансмутационный алхимик","ПКМ · открыть специализацию в атласе");
  CustomData.update(DataComponents.CUSTOM_DATA,s,t->t.putBoolean("fwTome",true));
  s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
  p.getInventory().placeItemBackInInventory(s);
 }
 static boolean book(ItemStack s){return s.is(Items.BOOK)&&data(s).getBoolean("fwTome");}
 @SubscribeEvent public static void read(PlayerInteractEvent.RightClickItem e){
  if(!book(e.getItemStack()))return;
  e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
  if(e.getEntity() instanceof ServerPlayer p&&p.isAlive()&&!p.isSpectator()){
   if(state(p).getBoolean("tome")){Cloak.msg(p,"Книга уже прочитана");return;}
   state(p).putBoolean("tome",true);e.getItemStack().shrink(1);
   open(p,null);
   if(p.containerMenu instanceof LabMenu m){m.revealTome=true;m.lastT=-1;m.syncPoints();m.broadcastChanges();}
  }
 }
 static int loadFor(ItemStack s){
  var d=data(s);int other=d.getInt("second")-1;
  int base=recipes[id(s)].load()+(other>=0&&other<8?recipes[other].load():0);
  return (int)Math.ceil(base*(1-.25*Math.clamp(d.getInt("refined"),0,2)));
 }
 static boolean standAction(ServerPlayer p,net.minecraft.core.BlockPos pos){
  var s=p.getMainHandItem();var off=p.getOffhandItem();int lv=r(p,16);
  if(lv<=0)return false;
  if(plain(s,Items.AMETHYST_SHARD)){
   boolean amber=off.is(Supplies.DUST.get());
   int fuel=amber?0:find(p,x->plain(x,Items.BLAZE_POWDER));
   if(fuel<0){Cloak.msg(p,"Для реактива нужен огненный порошок");return true;}
   var out=label(new ItemStack(Items.GLOWSTONE_DUST),"Лунный реактив","Во вторую руку, питьевое зелье в основную","Shift + ПКМ по стойке · нагрузка −"+25*lv+"%");
   CustomData.update(DataComponents.CUSTOM_DATA,out,t->{t.putInt("fwReagent",lv);if(amber)t.putBoolean("fwAmber",true);});
   out.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
   if(amber)off.shrink(1);else p.getInventory().getItem(fuel).shrink(1);s.shrink(1);p.getInventory().placeItemBackInInventory(out);
  }else if(id(s)>=0&&off.is(Items.GLOWSTONE_DUST)&&data(off).getInt("fwReagent")>0){
   if(id(s)>=8||data(s).getInt("refined")>0){Cloak.msg(p,"Нужно необработанное питьевое зелье");return true;}
   int strength=Math.min(lv,data(off).getInt("fwReagent"));
   var out=s.copyWithCount(1);CustomData.update(DataComponents.CUSTOM_DATA,out,t->t.putInt("refined",strength));
   var lore=out.getOrDefault(DataComponents.LORE,net.minecraft.world.item.component.ItemLore.EMPTY);
   var lines=new java.util.ArrayList<>(lore.lines());
   lines.removeIf(c->c.getString().startsWith("Нагрузка"));
   lines.add(net.minecraft.network.chat.Component.literal("Лунная очистка · нагрузка "+loadFor(out)).withStyle(net.minecraft.ChatFormatting.AQUA));
   out.set(DataComponents.LORE,new net.minecraft.world.item.component.ItemLore(lines));
   if(!data(off).getBoolean("fwAmber"))Workshop.sediment(p,pos);
   off.shrink(1);s.shrink(1);if(s.isEmpty())p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,out);else p.getInventory().placeItemBackInInventory(out);
  }else return false;
  p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.7f,1.2f);
  p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,p.getX(),p.getY()+1,p.getZ(),9,.25,.15,.25,.03);
  return true;
 }
}
