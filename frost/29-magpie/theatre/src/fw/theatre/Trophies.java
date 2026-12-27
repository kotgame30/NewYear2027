package fw.theatre;

import fw.entracte.EntrActe;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.saveddata.SavedData;

/** Server-thread journal scoped to the local test world. A final blow, not a command, earns a prize. */
final class Trophies extends SavedData {
 private final Set<UUID> winners=new HashSet<>(), delivered=new HashSet<>();
 private static final ResourceLocation BLADE=ResourceLocation.fromNamespaceAndPath("stitch","scissors");
 static Trophies of(ServerLevel l){
  return l.getDataStorage().computeIfAbsent(new Factory<>(Trophies::new,Trophies::open),"theatre_prizes");
 }
 private static Trophies open(CompoundTag n,HolderLookup.Provider access){
  Trophies book=new Trophies();
  for(Tag entry:n.getList("Victories",Tag.TAG_COMPOUND)){
   var record=(CompoundTag)entry; var id=record.getUUID("Winner");
   book.winners.add(id);
   if(record.getBoolean("Delivered"))book.delivered.add(id);
  }
  return book;
 }
 public CompoundTag save(CompoundTag n,HolderLookup.Provider access){
  ListTag rows=new ListTag();
  for(UUID id:winners){
   CompoundTag record=new CompoundTag();
   record.putUUID("Winner",id);
   record.putBoolean("Delivered",delivered.contains(id));
   rows.add(record);
  }
  n.put("Victories",rows);return n;
 }
 UUID first(){return winners.stream().sorted().findFirst().orElse(null);}
 void reserve(UUID id){if(winners.add(id))setDirty();}
 void win(ServerPlayer p){
  if(winners.add(p.getUUID()))setDirty();
  else if(delivered.contains(p.getUUID())){
   p.sendSystemMessage(Component.literal("§6Реванш выигран! §fНаграды за Сороку уже получены."));
   return;
  }
  grant(p);
 }
 boolean waiting(ServerPlayer p){
  return winners.contains(p.getUUID())&&!delivered.contains(p.getUUID());
 }
 void grant(ServerPlayer p){
  if(!waiting(p)||p.isCreative()||groundwork.Integrated.freezes(Theatre.world)||!p.isAlive()||p.isRemoved()||p.isSpectator()||p.level()!=Theatre.world)return;
  var inv=p.getInventory();
  Item tool=BuiltInRegistries.ITEM.get(BLADE);
  if(tool==Items.AIR)throw new IllegalStateException("Stitch item missing");
  ItemStack existing=ItemStack.EMPTY;
  for(int i=0;i<inv.getContainerSize();i++)if(inv.getItem(i).is(tool)){existing=inv.getItem(i);break;}
  if(existing.isEmpty()&&inv.getFreeSlot()<0){
   p.displayClientMessage(Component.literal("§6Награды Сороки сохранены. Освободи две ячейки."),true);
   return;
  }
  // CaseLedger owns the sole physical case and also handles a full hotbar and folding.
  EntrActe.reward(p);
  boolean renew=!existing.isEmpty();
  if(renew)existing.setDamageValue(0);
  else if(inv.getFreeSlot()>=0)inv.setItem(inv.getFreeSlot(),new ItemStack(tool));
  else{
   p.sendSystemMessage(Component.literal("§6Ножницы ждут тебя. Освободи ещё одну ячейку."));
   return;
  }
  delivered.add(p.getUUID());setDirty();
  inv.setChanged();p.inventoryMenu.broadcastChanges();
  if(p.containerMenu!=p.inventoryMenu)p.containerMenu.broadcastChanges();
  p.sendSystemMessage(Component.literal(renew?"§6Последний стежок §f· твои ножницы полностью восстановлены.":"§6Последний стежок §f· ножницы Сороки в инвентаре."));
  Theatre.LOG.info("THEATRE REWARD delivered actor={} blade={}",p.getId(),renew?"repaired":"new");
 }
}
