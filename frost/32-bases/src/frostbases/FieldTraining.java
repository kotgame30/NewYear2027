package frostbases;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;

/** Optional skill integration. Posted after physical validation. Never grants ownership or access. */
public final class FieldTraining extends Event {
    public enum Task { RELAY, DRILL }
    public final Task task;
    public final ServerPlayer player;
    public final BlockPos target;
    private int bonus;
    FieldTraining(Task task,ServerPlayer player,BlockPos target) {
        this.task=task; this.player=player; this.target=target.immutable();
    }
    /** One point adds a puzzle move or reduces drilling time by five percent. */
    public void add(int amount) { bonus=(int)Math.clamp((long)bonus+amount,0,5); }
    static int points(Task task,ServerPlayer p,BlockPos pos) {
        return NeoForge.EVENT_BUS.post(new FieldTraining(task,p,pos)).bonus;
    }
}
