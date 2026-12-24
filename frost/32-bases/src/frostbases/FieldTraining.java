package frostbases;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;

/** Optional skill integration. Posted after physical validation. Never grants ownership or access. */
public final class FieldTraining extends Event {
    public enum Task { RELAY, DRILL, SURVEY, EVADE, BREW }
    public final Task task;
    public final ServerPlayer player;
    public final BlockPos target;
    private int bonus;
    FieldTraining(Task task,ServerPlayer player,BlockPos target) {
        this.task=task; this.player=player; this.target=target.immutable();
    }
    /** One point adds a puzzle move, saves 5% time/scan FE or softens distant motion detection by 5%. Three BREW points grant one extra manual serving when space permits. */
    public void add(int amount) { bonus=(int)Math.clamp((long)bonus+amount,0,5); }
    static int points(Task task,ServerPlayer p,BlockPos pos) {
        // A deployer can carry a real profile. A personal training query must never be
        // emitted on its behalf, even if a future adapter skips a device-level check.
        if(p==null || p instanceof net.neoforged.neoforge.common.util.FakePlayer)return 0;
        var service=ShelterService.forLevel(p.level());
        if(service==null || !service.player(p))return 0;
        return NeoForge.EVENT_BUS.post(new FieldTraining(task,p,pos)).bonus;
    }
}
