package groundwork;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.neoforge.event.AddPackFindersEvent;
final class SableGate {
 static void worldReady(net.neoforged.neoforge.event.server.ServerStartedEvent e){
  try{
   Class<?> cfg=Class.forName("com.tiviacz.travelersbackpack.config.TravelersBackpackConfig");
   Object server=cfg.getField("SERVER").get(null);
   Object world=server.getClass().getField("world").get(server);
   if(world.getClass().getField("spawnEntitiesWithBackpack").get(world) instanceof net.neoforged.neoforge.common.ModConfigSpec.BooleanValue flag){
    if(flag.get())flag.set(false);
    System.out.println("FROST SABLE: mob backpacks disabled="+(!flag.get()));
   }
  }catch(Exception failure){
   System.err.println("FROST SABLE: could not enforce mob backpack setting: "+failure);
  }
 }
 static void pack(AddPackFindersEvent e){
  e.addPackFinders(ResourceLocation.fromNamespaceAndPath("luckygroundwork","data/frost_sable_gate"),
      PackType.SERVER_DATA,Component.literal("FROST WAR: Sable Workshop"),PackSource.BUILT_IN,true,Pack.Position.TOP);
 }
}
