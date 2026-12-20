package fw.stitch;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
final class BlueAccess {
    static boolean canStitch(ServerPlayer player, LivingEntity target) {
        return player.level()==target.level() && player.isAlive() && target.isAlive();
    }
    private BlueAccess(){}
}
