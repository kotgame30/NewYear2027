package frostbases;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Logical server only. No subscription is necessary. A reading, an edge or
 * a batch is not a permission or proof of a player's contribution. Listeners
 * must not re-enter the grid, edit world state or replicate this event stream.
 */
public final class WorkshopEvents {
    private WorkshopEvents() {}

    /** Snapshot of one visible face. A missing FE port has zero capacity.
     * localRate is the machine's last local meter reading, never a network total. */
    public record Reading(PowerType device, PowerNode.State state, Direction side,
                          boolean receive, boolean extract, int storedFE, int capacityFE, int localRate) {}

    private static boolean present(ServerPlayer p) {
        return p!=null && !(p instanceof FakePlayer) && p.serverLevel().getServer().isSameThread()
            && p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL && p.connection!=null
            && p.connection.getConnection().isConnected() && !YardPractice.privateYard(p);
    }

    /** Recompute the hit from the server's view. No target parameter, remote lookup,
     * inventory, line traversal, capability handle or implied right to modify the block. */
    public static Optional<Reading> inspect(ServerPlayer p) {
        if(!present(p))return Optional.empty();
        ServerLevel w=p.serverLevel();
        var service=ShelterService.forLevel(w);
        if(service==null || !service.player(p))return Optional.empty();
        var hit=p.pick(Math.min(Rules.REACH.get(),p.blockInteractionRange()),1.0F,false);
        if(!(hit instanceof BlockHitResult h) || h.getType()!=HitResult.Type.BLOCK)return Optional.empty();
        BlockPos at=h.getBlockPos();
        if(!w.hasChunkAt(at))return Optional.empty();
        var state=w.getBlockState(at);
        var node=state.getBlock() instanceof PowerFoot ? PowerFoot.resolve(w,state,at)
            : w.getBlockEntity(at) instanceof PowerNode n ? n : null;
        if(node==null || !p.getUUID().equals(node.owner()) || !node.permitted(p) || !node.livePort()
            || service.reserved(node.getBlockPos()))return Optional.empty();
        var side=h.getDirection();
        var port=w.getCapability(Capabilities.EnergyStorage.BLOCK,at,side);
        return Optional.of(new Reading(node.type(),node.status(),side,port!=null && port.canReceive(),
            port!=null && port.canExtract(),port==null?0:port.getEnergyStored(),
            port==null?0:port.getMaxEnergyStored(),node.localRate()));
    }

    /** One query when the owner personally finishes loading a manual soldering jig.
     * Pure query only. No costs, progression, XP or persistent state in this callback. */
    public static final class Tuning extends Event {
        public final ServerPlayer player;
        public final BlockPos station;
        public final Pattern jig;
        private int percent;

        private Tuning(ServerPlayer p, PowerNode node, Pattern plan) {
            player=p; station=node.getBlockPos().immutable(); jig=plan;
        }
        /** Highest request wins. The limit applies across all subscribers. */
        public void savePercent(int request) { percent=Math.max(percent,Math.min(15,request)); }
        public int percent() { return percent; }
    }

    /** Transient. Invalidated by inventory edits, ports, leaving, or completion.
     * Never keeps an entity reference alive or saves a transferable discount. */
    static final class Setting {
        private final UUID owner;
        private final int actor, percent;
        private final long expires;
        private int carry, saving, next;
        private Setting(ServerPlayer p,int value) {
            owner=p.getUUID();actor=p.getId();percent=value;expires=p.level().getGameTime()+1200L;
        }
        boolean valid(Plant plant) {
            if(plant.automate || !(plant.n.getLevel() instanceof ServerLevel w) || w.getGameTime()>=expires)
                return false;
            ServerPlayer p=w.getServer().getPlayerList().getPlayer(owner);
            return present(p) && p.getId()==actor && owner.equals(plant.n.owner()) && p.level()==w
                && plant.open() && plant.n.permitted(p);
        }
        int order(int full) {
            int numerator=full*percent+carry;
            saving=Math.min(Math.max(0,full-1),numerator/100);
            next=numerator%100;
            return full-saving;
        }
        int apply(int delivered,int requested) {
            if(delivered<=0 || delivered!=requested)return 0;
            carry=next;
            return saving;
        }
    }

    static Setting tune(Plant plant, ServerPlayer p) {
        if(plant.automate || !present(p) || !p.getUUID().equals(plant.n.owner())
            || !plant.open() || !plant.n.permitted(p))return null;
        int value=NeoForge.EVENT_BUS.post(new Tuning(p,plant.n,plant.plan)).percent();
        return value==0?null:new Setting(p,value);
    }

    /** Posted once after all three inputs were consumed and output deposited.
     * The owner may be offline. No player attribution is inferred from ownership. */
    public static final class Batch extends Event {
        public final UUID operation=UUID.randomUUID(), owner;
        public final BlockPos station;
        public final Pattern jig;
        public final ResourceLocation product;
        public final int count;
        public final boolean portsOpen;
        private Batch(Plant plant) {
            station=plant.n.getBlockPos().immutable();owner=plant.n.owner();jig=plant.plan;
            count=jig.batch;product=BuiltInRegistries.ITEM.getKey(jig.product.item());
            portsOpen=plant.automate;
        }
    }
    static void finished(Plant plant) {
        if(plant.n.owner()!=null)NeoForge.EVENT_BUS.post(new Batch(plant));
    }

    /** Real sensor edge at an operating patrol console, including silent mode.
     * Never includes a target, a sensor location, an image or the owner’s log. */
    public static final class Alarm extends Event {
        public final UUID operation=UUID.randomUUID(), owner;
        public final BlockPos station;
        public final boolean confirmed, silent;
        private Alarm(Station post,boolean two) {
            station=post.n.getBlockPos().immutable();owner=post.n.owner();confirmed=two;silent=post.mode==2;
        }
    }
    static void alarm(Station post,boolean confirmed) {
        if(post.live && !post.jam && post.n.owner()!=null)
            NeoForge.EVENT_BUS.post(new Alarm(post,confirmed));
    }
}
