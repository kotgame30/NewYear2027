package frostbases;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** No update tag with UUID, permissions or loot. A moved/copied node cannot address a vault. */
final class Node extends BlockEntity {
    private UUID id = UUID.randomUUID();
    private UUID installer;
    private DeviceEnergy buffer;
    private long tick = Long.MIN_VALUE;
    private int received;
    private int saved;
    private final Port port = new Port();

    Node(BlockPos pos, BlockState state) { super(FrostBases.NODE.get(), pos, state); }
    boolean core() { return getBlockState().is(FrostBases.CORE.get()); }
    UUID id() { return id; }
    UUID installer() { return installer; }
    EquipmentSeries series() { return getBlockState().getValue(Equipment.SERIES); }
    void place(UUID installer) {
        this.installer = installer;
        id = UUID.randomUUID();
        setChanged();
    }
    void rebind(UUID original) { id = original; setChanged(); }
    IEnergyStorage input() { return port; }
    int charge() { return buffer == null ? saved : buffer.getEnergyStored(); }
    private DeviceEnergy storage() {
        if (buffer == null) {
            int cap = Rules.CAPACITY.get();
            buffer = new DeviceEnergy(cap, cap, this::setChanged);
            buffer.loadSavedEnergy(saved);
        }
        return buffer;
    }

    @Override protected void saveAdditional(CompoundTag data, HolderLookup.Provider lookup) {
        super.saveAdditional(data, lookup);
        data.putUUID("node", id);
        if (installer != null) data.putUUID("installer", installer);
        if (core()) data.putInt("fe", charge());
    }
    @Override protected void loadAdditional(CompoundTag data, HolderLookup.Provider lookup) {
        super.loadAdditional(data, lookup);
        if (data.hasUUID("node")) id = data.getUUID("node");
        installer = data.hasUUID("installer") ? data.getUUID("installer") : null;
        saved = Math.max(0, data.getInt("fe"));
        buffer = null;
    }

    private final class Port implements IEnergyStorage {
        @Override public boolean canReceive() {
            if (!(level instanceof ServerLevel w) || !w.getServer().isSameThread() || isRemoved() || !core()) return false;
            ShelterService s = ShelterService.forLevel(w);
            return s != null && s.acceptsPower(Node.this);
        }
        @Override public int receiveEnergy(int amount, boolean simulate) {
            if (!canReceive() || amount < 1) return 0;
            long now = level.getGameTime();
            if (tick != now) { tick = now; received = 0; }
            int actual = storage().receiveEnergy(Math.min(amount, Rules.RATE.get() - received), simulate);
            if (!simulate) received += actual;
            return actual;
        }
        @Override public int getEnergyStored() { return charge(); }
        @Override public int getMaxEnergyStored() { return Rules.CAPACITY.get(); }
        @Override public int extractEnergy(int amount, boolean simulate) { return 0; }
        @Override public boolean canExtract() { return false; }
    }
}
