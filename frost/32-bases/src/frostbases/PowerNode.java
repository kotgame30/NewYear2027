package frostbases;

import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.energy.IEnergyStorage;
import static frostbases.EquipmentSeries.Signal.*;
import static frostbases.PowerType.*;

/** The root of a single machine. Only coarse physical indicators travel in block updates. */
public final class PowerNode extends BlockEntity {
    public enum Face { DARK, LIVE, LOW }
    public enum State {
        OFF, UNPLUGGED, ISOLATED, NO_SOURCE, NO_FUEL, IDLE, RUNNING, CHARGING, FULL, BACKUP,
        READY, EMPTY, LOW, INSUFFICIENT, OVERSIZE, CLOSED, RECEIVING, NO_LOAD, SOURCE_OFF
    }

    private UUID owner;
    private final PowerType type;
    final PowerBank bank;
    private boolean enabled;
    private int switches = 7;
    private int visual;
    private long touched = Long.MIN_VALUE, lastCue = Long.MIN_VALUE, lastHum = Long.MIN_VALUE;
    private boolean sounded;
    private boolean working;
    private State state = State.UNPLUGGED;
    private int rate;
    private int physical, unlatched;
    boolean active;
    PowerGrid grid;
    PowerCircuit circuit;
    int allocated;
    final PowerFlow.Point point = new PowerFlow.Point();

    PowerNode(BlockPos pos, BlockState block) {
        super(FrostBases.MACHINE.get(), pos, block);
        type = ((PowerBlock)block.getBlock()).type;
        enabled = type != GENERATOR;
        bank = type.paired() || type == CABLE ? new PowerBank(this) : null;
    }
    public PowerType type() { return type; }
    public EquipmentSeries series() { return getBlockState().getValue(Equipment.SERIES); }
    public Direction front() {
        return type == CABLE ? Direction.NORTH :
            getBlockState().getValue(((PowerBlock)getBlockState().getBlock()).facingKey());
    }
    public Face face() { return switch (visual & 3) { case 1 -> Face.LIVE; case 2 -> Face.LOW; default -> Face.DARK; }; }
    public int segments() { return (visual >> 2) & 15; }
    public int contacts() { return (visual >> 6) & 7; }
    public boolean moving() { return (visual & 512) != 0; }
    public boolean armed() { return (visual & 1024) != 0; }
    public boolean disconnected() { return (visual & 2048) != 0; }
    public int connectedBranches() { return (visual >> 12) & 7; }
    public State status() { return state; }
    public int localRate() { return rate; }
    public int charge() { return bank == null ? 0 : bank.stored(); }

    UUID owner() { return owner; }
    boolean enabled() { return enabled; }
    int switches() { return switches; }
    int physical() { return physical; }
    int branchMask() {
        if (type != DISTRIBUTOR) return 0;
        int linked = 0;
        for (Direction side : PowerGrid.SIDES)
            if ((physical & (1 << side.ordinal())) != 0) linked |= PowerType.contact(front(), side);
        return linked;
    }
    boolean socket(Direction side) { return type.socket(front(), side); }
    boolean conducts(Direction side) {
        if (type != DISTRIBUTOR) return true;
        int contact = PowerType.contact(front(), side);
        return contact == 0 || (switches & contact) != 0;
    }
    void links(int mask, int cut) {
        physical = mask;
        unlatched = cut;
    }
    boolean isolated() { return unlatched != 0; }

    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel w) PowerGrid.attach(w, this);
    }
    private void leave() {
        if (grid != null) grid.detach(this);
        active = false;
        circuit = null;
        grid = null;
    }
    @Override public void setRemoved() { leave(); super.setRemoved(); }
    @Override public void onChunkUnloaded() { leave(); super.onChunkUnloaded(); }
    void neighbor(BlockPos from) {
        if (grid != null && (type == CABLE || type.paired() || type == DISTRIBUTOR))
            grid.neighbor(this, from);
    }
    void install(ServerPlayer p, int left) {
        owner = p.getUUID();
        if (bank != null) bank.restore(left);
        if (grid != null) grid.dirty();
        setChanged();
        if (type != CABLE) sound(INSTALL);
    }
    ItemStack kit(boolean transfer) {
        return FrostBases.kit(type).stack(series(), transfer && bank != null ? bank.stored() : 0);
    }
    void releaseFuel() {
        if (type == GENERATOR) bank.dropFuel();
    }
    static boolean fuel(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(Items.COAL) || stack.is(Items.CHARCOAL) || stack.is(Items.COAL_BLOCK)) &&
            ItemStack.isSameItemSameComponents(stack, stack.getItem().getDefaultInstance());
    }

    /** Do not send comparator updates on every small FE debit. No synchronous chunk fetches. */
    void persist() {
        if (!(level instanceof ServerLevel w) || isRemoved() || touched == w.getGameTime() || !w.getServer().isSameThread()) return;
        var chunk = w.getChunkSource().getChunkNow(worldPosition.getX() >> 4, worldPosition.getZ() >> 4);
        if (chunk != null) {
            chunk.setUnsaved(true);
            touched = w.getGameTime();
        }
    }

    boolean editableFootprint() {
        if (!(level instanceof ServerLevel w) || RaidPolicy.held(w, worldPosition)) return false;
        if (!type.paired()) return true;
        var other = PowerFoot.other(getBlockState(), worldPosition);
        return w.hasChunkAt(other) && !RaidPolicy.held(w, other);
    }
    boolean complete(ServerLevel w) {
        if (isRemoved() || !w.hasChunkAt(worldPosition) || w.getBlockEntity(worldPosition) != this) return false;
        if (!type.paired()) return true;
        BlockPos second = PowerFoot.other(getBlockState(), worldPosition);
        return w.hasChunkAt(second) && w.getBlockState(second) == PowerFoot.part(getBlockState());
    }

    boolean livePort() {
        if (!(level instanceof ServerLevel w) || !w.getServer().isSameThread() || isRemoved() || grid == null) return false;
        var s = ShelterService.forLevel(w);
        return s != null && !s.paused() && w.shouldTickBlocksAt(ChunkPos.asLong(worldPosition)) &&
            complete(w) && editableFootprint() && (circuit == null || !circuit.oversize);
    }
    IEnergyStorage port(Direction side) { return side != null && socket(side) ? bank : null; }

    private boolean withinReach(ServerPlayer p, BlockPos pos) {
        double max = Math.min(Rules.REACH.get(), p.blockInteractionRange() + .5);
        var aim = Vec3.atCenterOf(pos);
        if (type == METER) aim = aim.subtract(Vec3.atLowerCornerOf(front().getNormal()).scale(.32));
        if (aim.distanceToSqr(p.getEyePosition()) > max*max) return false;
        var hit = level.clip(new ClipContext(p.getEyePosition(), aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK && (hit.getBlockPos().equals(worldPosition) ||
            type.paired() && hit.getBlockPos().equals(PowerFoot.other(getBlockState(), worldPosition)));
    }
    boolean permitted(ServerPlayer p) {
        var service = ShelterService.forLevel(level);
        return service != null && service.player(p) && p.getUUID().equals(owner) &&
            complete(p.serverLevel()) && editableFootprint() &&
            (withinReach(p, worldPosition) || type.paired() && withinReach(p, PowerFoot.other(getBlockState(), worldPosition)));
    }
    void open(ServerPlayer p) {
        if (!p.containerMenu.getCarried().isEmpty()) return;
        if (type == CABLE) {
            if (!(level instanceof ServerLevel w) || !complete(w) || !withinReach(p, worldPosition)) return;
            p.displayClientMessage(Component.translatable("power.frostbases.line_info", Integer.bitCount(physical),
                Rules.LINE.get(), Component.translatable(PowerMenu.stateKey(state))), true);
            return;
        }
        if (!permitted(p)) {
            ShelterService.hint(p, "Нет доступа к прибору. Проверьте сборку и подойдите ближе.");
            return;
        }
        var name = kit(false).getHoverName();
        p.openMenu(new SimpleMenuProvider((id, inv, who) -> new PowerMenu(id, inv, this), name), buf -> {
            buf.writeEnum(type);
            buf.writeEnum(series());
        });
    }
    boolean toggle(int button) {
        if (button == 0 && type.switchable()) enabled = !enabled;
        else if (button >= 1 && button <= 3 && type == DISTRIBUTOR) switches ^= 1 << (button - 1);
        else return false;
        if (grid != null && type == DISTRIBUTOR) grid.dirty();
        persist();
        if (type == DISTRIBUTOR || type == GENERATOR) sound(CONTACT);
        else sound(enabled ? ON : OFF);
        return true;
    }

    void sound(EquipmentSeries.Signal cue) {
        var sound = BuiltInRegistries.SOUND_EVENT.get(FrostBases.key(series().soundPath(cue)));
        float volume = cue == ENGINE_WORK ? .28f : .52f;
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, 1f);
    }
    private void sounds(State next, boolean run, long now) {
        if (type == GENERATOR && run && (lastHum == Long.MIN_VALUE || now - lastHum >= 44)) {
            if (working) sound(ENGINE_WORK);
            lastHum = now;
        }
        if (!sounded) {
            sounded = true;
            if (!(type == GENERATOR && run)) return;
        }
        if (lastCue != Long.MIN_VALUE && now - lastCue < 12) return;
        if (type == GENERATOR && working != run) sound(run ? ENGINE_START : ENGINE_STOP);
        else if (next != state && next == State.BACKUP && type == BATTERY) sound(RESERVE);
        else if (next != state && (next == State.LOW || next == State.NO_FUEL || next == State.INSUFFICIENT)) sound(LOW);
        else if (working && !run && type == LAMP && enabled) sound(POWER_LOST);
        else if (!working && run && type == LAMP) sound(CONTACT);
        else return;
        lastCue = now;
    }

    /** Only transitions change block states. Animated motion itself is client-side. */
    void show(State next, Face face, int steps, boolean run, int local, long time) {
        var current = getBlockState();
        BlockState update = current;
        rate = local;
        if (type == CABLE) {
            var line = switch (face) {
                case LIVE -> PowerBlock.Line.LIVE;
                case LOW -> PowerBlock.Line.LOW;
                case DARK -> PowerBlock.Line.COLD;
            };
            if (current.getValue(PowerBlock.Wire.LINE) != line || lastWire != physical) {
                update = PowerBlock.Wire.wire(current, physical, line);
                lastWire = physical;
            }
        } else {
            sounds(next, run, time);
            if (type == LAMP) update = current.setValue(BlockStateProperties.LIT, run);
        }
        state = next;
        working = run;
        int previous = visual;
        visual = face.ordinal() | (Math.clamp(steps, 0, 10) << 2) | (switches << 6) | (run ? 512 : 0) |
            (enabled ? 1024 : 0) | (next == State.UNPLUGGED || next == State.ISOLATED || next == State.NO_SOURCE ? 2048 : 0) |
            (branchMask() << 12);
        if (current != update) level.setBlock(worldPosition, update, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        else if (type != CABLE && previous != visual) level.sendBlockUpdated(worldPosition, current, current, Block.UPDATE_CLIENTS);
    }
    private int lastWire = -1;

    @Override protected void saveAdditional(CompoundTag data, HolderLookup.Provider lookup) {
        super.saveAdditional(data, lookup);
        if (type != CABLE && owner != null) data.putUUID("owner", owner);
        data.putBoolean("enabled", enabled);
        if (type == DISTRIBUTOR) data.putInt("contacts", switches);
        if (bank != null) bank.save(data, lookup);
    }
    @Override protected void loadAdditional(CompoundTag data, HolderLookup.Provider lookup) {
        super.loadAdditional(data, lookup);
        owner = data.hasUUID("owner") ? data.getUUID("owner") : null;
        if (data.contains("enabled") && type.switchable()) enabled = data.getBoolean("enabled");
        if (data.contains("contacts") && type == DISTRIBUTOR) switches = data.getInt("contacts") & 7;
        if (bank != null) bank.load(data, lookup);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        CompoundTag tag = new CompoundTag();
        if (type != CABLE) tag.putInt("dials", visual);
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return type == CABLE ? null : ClientboundBlockEntityDataPacket.create(this);
    }
    @Override public void handleUpdateTag(CompoundTag data, HolderLookup.Provider lookup) { visual = data.getInt("dials"); }
    @Override public void onDataPacket(net.minecraft.network.Connection c, ClientboundBlockEntityDataPacket data,
            HolderLookup.Provider lookup) { handleUpdateTag(data.getTag(), lookup); }
}
