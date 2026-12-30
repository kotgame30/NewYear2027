package fw.aware;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
final class GunHook {
 static void register(){NeoForge.EVENT_BUS.addListener(GunHook::fire);}
 private static void fire(com.tacz.guns.api.event.common.GunFireEvent e){
  if(e.getShooter() instanceof ServerPlayer p)Cloak.stop(p);
 }
}
