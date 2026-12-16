package groundwork;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

public final class QuestBridge {
 public static Consumer<ServerPlayer> luckyOpened=p->{}, crowTrade=p->{}, bathSat=p->{};
 public static java.util.function.BiPredicate<ServerPlayer,Entity> merchantConversation=(p,e)->false;
 public static boolean merchantTarget(Entity e){return Integrated.questMerchantTarget(e);}
 public static boolean acceptsCrowPayment(net.minecraft.world.item.ItemStack stack){return CrowCounter.acceptsPayment(stack);}
 private QuestBridge(){}
 public static boolean transferring(ServerPlayer p){return !Integrated.questAvailable(p);}
 // Save inventory and its quest receipt in the same atomic player snapshot.
 public static void persistReward(ServerPlayer p) throws java.io.IOException {
  if(!Integrated.operational() || Integrated.freezes(p.level()) || p.hasDisconnected())
   throw new java.io.IOException("Quest reward unavailable");
  SurvivalStore.persist(p.serverLevel().getServer(),p);
 }
 public static void service(ServerPlayer p,int npc,Entity target){
  if(p==null||target==null||p.level()!=target.level()||p.level().dimension()!=Level.OVERWORLD
      ||!p.isAlive()||p.isSpectator()||!target.isAlive()||p.distanceToSqr(target)>36||!p.hasLineOfSight(target))return;
  switch(npc){
   case 0 -> {if(merchantTarget(target))Integrated.questShop(p,target);}
   case 1 -> {if(target instanceof YetiBanschik yeti)yeti.interact(p,InteractionHand.MAIN_HAND);}
   case 2 -> {
    if(target instanceof CrowCounter counter)counter.interact(p,InteractionHand.MAIN_HAND);
    else if(target instanceof CrowHoarder&&p.serverLevel().getEntity(CrowTower.COUNTER_ID) instanceof CrowCounter counter)
      counter.interact(p,InteractionHand.MAIN_HAND);
   }
   case 3 -> {if(target instanceof WalrusFisherman)FishingPier.questGreeting(p);}
   case 4 -> {if(target instanceof BeaverMiner miner)BeaverMine.questChoose(p,miner);}
   default -> {}
  }
 }
 public static int beaverEntrance(ServerPlayer p){return BeaverMine.questEntrance(p);}
 public static boolean isPier(BlockPos bobber){return FishingPier.questHole(bobber);}
}
