package frostbases.api;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/** Logical server events only. Never mirror this stream to a client or grant XP merely for polling. */
public final class ShelterEvents {
    private ShelterEvents() {}
    public enum Stage { REGISTERED, VAULT_INSTALLED, DISABLED, REPAIRED, BREACH_STARTED, BREACH_ABORTED, BREACHED,
                        DEPOSITED, WITHDRAWN, RAID_TAKEN, ACCESS_CHANGED, CORE_REMOVED, VAULT_REMOVED, SWITCHED_OFF, SWITCHED_ON, RESIZED }
    public static final class Action extends Event {
        public final UUID operation, shelter, actor, device;
        public final Stage stage;
        public Action(UUID operation, UUID shelter, UUID actor, UUID device, Stage stage) {
            this.operation = operation;
            this.shelter = shelter;
            this.actor = actor;
            this.device = device;
            this.stage = stage;
        }
    }
    /** Cancel to freeze local work and session timers, never to bypass a built-in restriction. */
    public static final class Session extends Event implements ICancellableEvent {
        public final MinecraftServer server;
        public Session(MinecraftServer server) { this.server = server; }
    }
    /** An optional world integration can veto registration without exposing its own boundaries. */
    public static final class Registration extends Event implements ICancellableEvent {
        public final ServerLevel level;
        public final BlockPos min, max;
        public Registration(ServerLevel level, BlockPos min, BlockPos max) {
            this.level = level;
            this.min = min;
            this.max = max;
        }
    }
}
