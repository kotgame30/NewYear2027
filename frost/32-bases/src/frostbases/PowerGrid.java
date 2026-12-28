package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import static frostbases.PowerType.*;

/** Per-level registry of loaded machines. Rebuild adjacency only on structural or protection changes.
 * All access is on the server thread. No chunk tickets, level scans or global cable searches. */
final class PowerGrid {
    static final Direction[] SIDES = Direction.values();
    private static final Map<ServerLevel, PowerGrid> LEVELS = new IdentityHashMap<>();
    private final ServerLevel level;
    final FrameLatch pulls=new FrameLatch();
    final Optics.Scratch optics=new Optics.Scratch();
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void turning(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) ||
            event.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND ||
            !(event.getTarget() instanceof net.minecraft.world.entity.decoration.ItemFrame frame)) return;
        var grid=LEVELS.get(p.serverLevel());
        if (grid!=null) grid.pulls.before(p,frame);
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void turned(net.neoforged.neoforge.event.VanillaGameEvent event) {
        if (event.getVanillaEvent()!=net.minecraft.world.level.gameevent.GameEvent.BLOCK_CHANGE ||
            !(event.getCause() instanceof net.minecraft.server.level.ServerPlayer p) || event.getLevel()!=p.serverLevel()) return;
        var grid=LEVELS.get(p.serverLevel());
        if (grid!=null) grid.pulls.changed(p,event);
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void vibrations(net.neoforged.neoforge.event.VanillaGameEvent e) {
        var k=e.getVanillaEvent();
        if(k==net.minecraft.world.level.gameevent.GameEvent.BLOCK_OPEN || k==net.minecraft.world.level.gameevent.GameEvent.BLOCK_CLOSE){
            Sensors.doorEvent(e);return;
        }
        if(k!=net.minecraft.world.level.gameevent.GameEvent.BLOCK_DESTROY && k!=net.minecraft.world.level.gameevent.GameEvent.BLOCK_PLACE &&
            k!=net.minecraft.world.level.gameevent.GameEvent.STEP && k!=net.minecraft.world.level.gameevent.GameEvent.HIT_GROUND)return;
        var grid=LEVELS.get(e.getLevel());
        if(grid!=null && !grid.pickups.isEmpty())grid.receivers(BlockPos.containing(e.getEventPosition()),s->Sensors.event(s,e));
    }
    // A rotating bit is heard before the wall breaks. Do not forge a
    // vanilla BLOCK_DESTROY (sculk, quests and other mods listen for it).
    static void boring(ServerLevel w,BlockPos p,net.minecraft.server.level.ServerPlayer actor){
        var grid=LEVELS.get(w);
        if(grid!=null)grid.receivers(p,s->Sensors.tool(s,p,"Шум бура",actor));
    }
    static void cut(ServerLevel w,BlockPos p,net.minecraft.server.level.ServerPlayer actor){
        if(actor!=null)Combat.tamper(actor,p);
        var grid=LEVELS.get(w);
        if(grid!=null)grid.receivers(p,s->Sensors.tool(s,p,"Щелчок кусачек",actor));
    }
    // STEP and HIT_GROUND also fire for nearby mobs. Only geophones
    // listen to them. Never traverse every cable in a busy chunk.
    private final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<Set<Station>> pickups=
        new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    private void receivers(BlockPos p,java.util.function.Consumer<Station> receive){
        if(pickups.isEmpty())return;
        for(int x=(p.getX()-6)>>4;x<=(p.getX()+6)>>4;x++)
            for(int z=(p.getZ()-6)>>4;z<=(p.getZ()+6)>>4;z++){
                var listeners=pickups.get(ChunkPos.asLong(x,z));
                if(listeners!=null)for(var f:listeners)receive.accept(f);
            }
    }
    void drill(PowerNode button) {
        for(var d:SIDES) {
            var n=nodes.get(button.getBlockPos().relative(d));
            if(n!=null && n.type()==PATROL && n.station.live && Objects.equals(n.owner(),button.owner())){
                n.station.testUntil=level.getGameTime()+40;
                n.station.log("Учебная кнопка");
            }
        }
    }
    private final List<PowerNode> outlets = new ArrayList<>();
    private final Map<BlockPos, PowerNode> nodes = new LinkedHashMap<>();
    private final Map<Long, Set<PowerNode>> chunks = new LinkedHashMap<>();
    private final List<PowerCircuit> circuits = new ArrayList<>();
    private final Map<Base, Boolean> online = new IdentityHashMap<>();
    private final it.unimi.dsi.fastutil.longs.LongOpenHashSet borders = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
    private final Map<PowerNode, Map<Direction, Socket>> neighbors = new IdentityHashMap<>();
    private boolean changed = true, resting;
    // A blown main fuse should not play fifty simultaneous shutdown sounds.
    private final Map<Long,Long> outages=new HashMap<>();
    boolean outage(BlockPos at) {
        long chunk=ChunkPos.asLong(at),time=level.getGameTime();
        if(outages.getOrDefault(chunk,0L)>time)return false;
        if(outages.size()>=256)outages.values().removeIf(t->t<=time);
        if(outages.size()>=256)return false;
        outages.put(chunk,time+38);return true;
    }
    private int size;
    final Set<Still> clouds=new LinkedHashSet<>();
    final AirWorks air=new AirWorks();
    boolean veil(BlockPos pos){
        if(air.veil(pos))return true;
        if(!clouds.isEmpty())for(var c:clouds)if(c.veil(pos))return true;
        return false;
    }
    private final Set<Station> coils=new LinkedHashSet<>();
    private final Map<UUID,Station> onAir=new HashMap<>();
    static PowerGrid existing(ServerLevel w){return LEVELS.get(w);}
    // Index only transmitters that have actually reported. No radius scan
    // through tens of thousands of empty or unloaded chunks for a distant post.
    private final Map<UUID,Set<Station>> transmitters=new HashMap<>();
    void registerTransmitter(Station f){
        transmitters.computeIfAbsent(f.n.owner(),k->new LinkedHashSet<>()).add(f);
    }
    void receive(UUID owner,java.util.function.Consumer<Station> sink){
        var set=transmitters.get(owner);
        if(set!=null)for(var f:set)if(f.live && f.n.active && !f.n.isRemoved())sink.accept(f);
        var coil=onAir.get(owner);
        if(coil!=null && coil.enabled && coil.n.active && !coil.n.isRemoved())sink.accept(coil);
    }
    boolean occupied(Station f){
        var old=onAir.get(f.n.owner());
        if(old!=null && old!=f && old.enabled && old.n.active && !old.n.isRemoved())return true;
        onAir.put(f.n.owner(),f);
        return false;
    }
    void local(BlockPos center,int r,int limit,java.util.function.Consumer<PowerNode> action){
        for(int x=(center.getX()-r)>>4;x<=(center.getX()+r)>>4;x++)
            for(int z=(center.getZ()-r)>>4;z<=(center.getZ()+r)>>4;z++){
                long key=ChunkPos.asLong(x,z);
                var group=chunks.get(key);
                if(group==null || !level.shouldTickBlocksAt(key))continue;
                for(var n:group) {
                    if(!n.active || n.type()==CABLE || n.isRemoved() || !center.closerThan(n.getBlockPos(),r+.5))continue;
                    if(--limit<0)return;
                    action.accept(n);
                }
            }
    }
    private final Map<WatchFeed,Long> watchers=new IdentityHashMap<>();
    private long opticsTick=Long.MIN_VALUE, opticsNanos;
    boolean allowFrame(net.minecraft.server.level.ServerPlayer player,long now,WatchFeed view){
        watchers.values().removeIf(until->until<now);
        if(!watchers.containsKey(view) && watchers.size()>=Rules.CAMERAS.get())return false;
        if(opticsTick!=now){opticsTick=now;opticsNanos=0;}
        if(frameBusy(now))return false;
        watchers.put(view,now+view.interval()+4);
        return true;
    }
    boolean frameBusy(long now){return opticsTick==now && opticsNanos>9_000_000L;}
    void measured(long nanos){opticsNanos+=nanos;}
    void release(WatchFeed view){watchers.remove(view);}

    private PowerGrid(ServerLevel level) { this.level = level; }
    static void attach(ServerLevel w, PowerNode n) {
        PowerGrid grid = LEVELS.computeIfAbsent(w, PowerGrid::new);
        var previous = grid.nodes.put(n.getBlockPos(), n);
        if (previous != null && previous != n) grid.detach(previous);
        n.grid = grid;
        if(n.type().turret())n.station.combat.pass.attach();
        if(n.type()==MOTH)grid.coils.add(n.station);
        if(n.type().air())grid.air.attach(n.station.air);
        grid.pulls.index(n.access);
        long key=ChunkPos.asLong(n.getBlockPos());
        grid.chunks.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(n);
        if(n.type()==GEOPHONE){
            var listeners=grid.pickups.get(key);
            if(listeners==null){listeners=new LinkedHashSet<>();grid.pickups.put(key,listeners);}
            listeners.add(n.station);
        }
        grid.dirty();
    }

    void detach(PowerNode n) {
        nodes.remove(n.getBlockPos(), n);
        if(n.type()==DIFFUSER)clouds.remove(n.station.still);
        if(n.type().air())air.detach(n.station.air);
        if(n.type().turret()){
            n.station.combat.pass.detach();
            n.station.combat.clear();
        }
        if(n.station!=null && n.station.guestRole==GuestRole.REPAIR)n.station.revoke();
        if(n.type()==DISPATCH){
            var group=transmitters.get(n.owner());
            if(group!=null){group.remove(n.station);if(group.isEmpty())transmitters.remove(n.owner());}
        }
        if(n.type()==MOTH){coils.remove(n.station);onAir.remove(n.owner(),n.station);}
        neighbors.remove(n);
        pulls.remove(n.access);
        long key = ChunkPos.asLong(n.getBlockPos());
        if(n.type()==GEOPHONE){
            var listeners=pickups.get(key);
            if(listeners!=null && listeners.remove(n.station) && listeners.isEmpty())pickups.remove(key);
        }
        var group = chunks.get(key);
        if (group != null) {
            group.remove(n);
            if (group.isEmpty()) chunks.remove(key);
        }
        dirty();
    }
    void dirty() { changed = true; }
    boolean current() { return !changed; }
    void neighbor(PowerNode n, BlockPos from) {
        if (n.getBlockPos().distManhattan(from) != 1 || nodes.containsKey(from)) return;
        // A lever or a redstone clock elsewhere is unrelated. Capability invalidation handles
        // changes to existing ports. Only reconsider the physical neighbor on replacement.
        var map = neighbors.get(n);
        if (map != null) for (var entry : map.values()) if (entry.pos.equals(from) &&
                entry.block == presentBlock(from)) return;
        dirty();
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel w) {LEVELS.remove(w);DyeTrail.clear(w);}
    }
    @SubscribeEvent public static void loaded(ChunkEvent.Load event) { edge(event); }
    @SubscribeEvent public static void unloading(ChunkEvent.Unload event) { edge(event); }
    private static void edge(ChunkEvent event) {
        if (event.getLevel() instanceof ServerLevel w && w.getServer().isSameThread()) {
            var grid = LEVELS.get(w);
            if (grid != null && grid.borders.contains(event.getChunk().getPos().toLong())) grid.dirty();
        }
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel w)) return;
        DyeTrail.step(w);
        PowerGrid grid = LEVELS.get(w);
        var service = ShelterService.forLevel(w);
        if (grid == null || service == null) return;
        if (service.paused() || w.getServer().getPlayerList().getPlayers().isEmpty()){
            grid.pausePosts();return;
        }
        grid.resting=false;
        grid.step(service);
    }
    private void pausePosts(){
        air.clear();
        if(resting)return;
        resting=true;
        // Force fresh topology/automation sampling on the first resumed tick.
        // The last pre-pause load and battery readings no longer justify standby.
        dirty();
        // Vanilla game time may continue during a campaign pause. Discard unfinished
        // targeting and active effects once, without changing charges, access or FE.
        watchers.clear();
        for(var n:nodes.values())if(n.station!=null && n.active && !n.isRemoved())n.station.stop();
    }
    private boolean allowed(ShelterService service, BlockPos pos) {
        Base b = service.store.at(pos);
        if (b == null) return true;
        Boolean flag = online.get(b);
        if (flag == null) online.put(b, flag = service.online(b));
        return flag && !b.anchor(pos);
    }

    private void step(ShelterService service) {
        online.clear();
        // One ticking check per occupied chunk. A frozen cell is a break in the logical line.
        for (var group : chunks.entrySet()) {
            long key = group.getKey();
            boolean ticking = level.shouldTickBlocksAt(key) &&
                level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key)) != null;
            for (var n : group.getValue()) {
                boolean ok = ticking && !n.isRemoved() && allowed(service, n.getBlockPos());
                if(ok && (n.type().bracket() || n.type().turret()))ok=n.checkMount();
                for (int i = 1; ok && i < n.type().cells(); i++) {
                    var second = PowerFoot.other(n.getBlockState(), n.getBlockPos(), i);
                    ok = level.shouldTickBlocksAt(ChunkPos.asLong(second)) && allowed(service, second) &&
                        level.hasChunkAt(second) && level.getBlockState(second) == PowerFoot.part(n.getBlockState(), i);
                }
                if (n.active != ok) {
                    changed = true;
                    n.active = ok;
                    if(!ok && !ticking && n.station!=null)n.station.stop();
                }
                if (!ok && ticking && !n.isRemoved()) n.suspend();
            }
        }
        if (changed || size != Rules.GRID.get()) rebuild();
        long time = level.getGameTime();
        // Keep all foreign callbacks outside the allocator. An adjacent machine can
        // invalidate its own capability or change topology during a real receipt.
        for (int i=0;i<outlets.size();i++) {
            var n=outlets.get(i);
            n.panel.request=0;
            if (!n.active || !n.enabled() || !n.exporting() || !n.livePort()) continue;
            var map=neighbors.get(n);
            var socket=map==null?null:map.get(n.front().getOpposite());
            if (socket==null || !level.shouldTickBlocksAt(ChunkPos.asLong(socket.pos)) ||
                !level.hasChunkAt(socket.pos) || RaidPolicy.held(level,socket.pos) ||
                level.getBlockState(socket.pos).getBlock()!=socket.block) continue;
            var cap=socket.cache.getCapability();
            if (cap!=null) n.bank.feed(cap);
            if (changed) return;
        }
        for(var f:coils)if(f.n.active && f.enabled)f.coil.step(time);
        for (int i = 0; i < circuits.size(); i++) circuits.get(i).step(time);
        for(var c:circuits)if(!c.oversize && !c.line.posts.isEmpty())c.line.prepare(time);
        for(var c:circuits)if(!c.oversize && !c.line.posts.isEmpty())c.line.sense(time);
        for(var c:circuits)if(!c.oversize && !c.line.posts.isEmpty())c.line.alert(time);
        air.step(level,service,time);
        for(var c:circuits)if(!c.oversize)c.display(time);
    }

    // hasChunkAt can be true while FULL is still a future. Fetching
    // a block through Level at that point can pump chunk-load events
    // right inside rebuild(), invalidating every unrelated firing cycle.
    // The border listener retries as soon as the neighbour is available.
    private Block presentBlock(BlockPos at) {
        if (level.isOutsideBuildHeight(at)) return null;
        var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockState(at).getBlock();
    }
    /** A cache observes adjacent FE ports only. It never polls for FE, nor loads the adjacent chunk. */
    private final class Socket {
        final BlockPos pos;
        final Block block;
        final BlockCapabilityCache<net.neoforged.neoforge.energy.IEnergyStorage, Direction> cache;

        Socket(PowerNode n, Direction d, BlockPos pos, Block block) {
            this.pos = pos;
            this.block = block;
            cache = BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, level, pos, d.getOpposite(),
                () -> n.grid == PowerGrid.this && !n.isRemoved() && currentSocket(n,d,this), PowerGrid.this::dirty);
        }
    }
    private boolean currentSocket(PowerNode n, Direction side, Socket socket) {
        var ports=neighbors.get(n);
        return ports!=null && ports.get(side)==socket;
    }
    private void forgetSocket(PowerNode n, Direction side){
        var ports=neighbors.get(n);
        if(ports!=null){ports.remove(side);if(ports.isEmpty())neighbors.remove(n);}
    }
    private boolean external(PowerNode n, Direction side, BlockPos at, Block block) {
        if (n.bank == null) return false;
        if (block == null || block instanceof PowerBlock || block instanceof PowerFoot ||
                block instanceof GateLeaf || block instanceof Assembly ||
                block instanceof Equipment) {forgetSocket(n,side);return false;}
        var ports = neighbors.computeIfAbsent(n, m -> new EnumMap<>(Direction.class));
        Socket socket = ports.get(side);
        if (socket == null || socket.block != block) {
            socket = new Socket(n, side, at, block);
            ports.put(side, socket);
        }
        var cap = socket.cache.getCapability();
        if (cap == null) return false;
        if (n.type() == INLET) return side == n.front().getOpposite() && (n.exporting()?cap.canReceive():cap.canExtract());
        return n.type() == CABLE ? cap.canExtract() : n.type().source() ? cap.canReceive() :
            cap.canReceive() || cap.canExtract();
    }

    private void rebuild() {
        changed = false;
        size = Rules.GRID.get();
        borders.clear();
        circuits.clear();
        outlets.clear();
        var index = new IdentityHashMap<PowerFlow.Point, PowerNode>();
        var controllers = new ArrayList<PowerCircuit.Tap>();
        for (var n : nodes.values()) {
            n.point.clear();
            n.circuit = null;
            if (n.active) index.put(n.point, n);
        }
        for (var n : nodes.values()) {
            if (!n.active) continue;
            if (n.exporting()) outlets.add(n);
            BlockPos pos = n.getBlockPos();
            int mask = 0, cut = 0;
            for (Direction side : SIDES) {
                if (n.type() == INLET && side == n.front().getOpposite()) {
                    // This is the external, stationary FE pickup. Never trace it as a through wire.
                    BlockPos rear = pos.relative(side);
                    borders.add(ChunkPos.asLong(rear));
                    if (external(n,side,rear,presentBlock(rear))) mask |= 1 << side.ordinal();
                    continue;
                }
                if (!n.socket(side)) continue;
                BlockPos at = pos.relative(side);
                if (ChunkPos.asLong(pos) != ChunkPos.asLong(at)) borders.add(ChunkPos.asLong(at));
                int flag = 1 << side.ordinal();
                PowerNode other = nodes.get(at);
                if (other != null) {
                    forgetSocket(n,side);
                    if (!other.socket(side.getOpposite())) continue;
                    if (n.type() == CABLE && other.type() == CABLE &&
                            (n.insulated(side) || other.insulated(side.getOpposite()))) {
                        // A sleeve is a deliberate gap. It says nothing about a switchboard
                        // elsewhere on this line and must not suggest a tripped breaker.
                        continue;
                    }
                    mask |= flag;
                    if (!other.active || !n.conducts(side)) continue;
                    if (!other.conducts(side.getOpposite())) cut |= flag;
                    else if (side.getAxisDirection() == Direction.AxisDirection.POSITIVE) {
                        n.point.join(other.point);
                        n.point.trace(side.ordinal(), other.point);
                        other.point.trace(side.getOpposite().ordinal(), n.point);
                    }
                } else {
                    var block = presentBlock(at);
                    if (block == FrostBases.CORE.get() && n.type() != LAMP && n.type() != METER && !n.type().access() && !n.type().station() && !n.type().plant() &&
                            level.getBlockEntity(at) instanceof Node core) {
                        mask |= flag;
                        if (n.conducts(side)) controllers.add(new PowerCircuit.Tap(n, core, side.ordinal()));
                    } else if (external(n, side, at, block)) mask |= flag;
                }
            }
            n.links(mask, cut);
        }
        var queue = new ArrayDeque<PowerNode>();
        for (var n : nodes.values()) {
            if (!n.active || n.circuit != null) continue;
            var circuit = new PowerCircuit();
            circuits.add(circuit);
            n.circuit = circuit;
            queue.add(n);
            while (!queue.isEmpty()) {
                var cell = queue.removeFirst();
                circuit.add(cell);
                for (var edge : cell.point.links()) {
                    var other = index.get(edge);
                    if (other.circuit != null) continue;
                    other.circuit = circuit;
                    queue.addLast(other);
                }
            }
            circuit.finish(size);
        }
        LocalRadio.link(circuits);
        // A physically open switch can still have an alternate path through neighboring cables.
        for (var n : nodes.values()) if (n.active && n.type() == DISTRIBUTOR) {
            n.bypass = 0;
            for (Direction d : SIDES) if (!n.conducts(d)) {
                PowerNode adjacent = nodes.get(n.getBlockPos().relative(d));
                if (adjacent != null && adjacent.socket(d.getOpposite()) && adjacent.circuit == n.circuit)
                    n.bypass |= PowerType.contact(n.front(),d);
            }
        }
        // No graph edge through a controller. All connections can refill
        // a core, only its own cable directly below can serve emergency loads.
        for (var tap : controllers) tap.node().circuit.tap(tap);
    }
}
