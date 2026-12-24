package frostbases;

import java.util.Objects;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Receive-only device buffer. Called by the logical server thread. */
public final class DeviceEnergy implements IEnergyStorage {
    private final int capacity;
    private final int receiveLimit;
    private final Runnable changed;
    private int stored;

    public DeviceEnergy(int capacity, int receiveLimit, Runnable changed) {
        if (capacity < 1 || receiveLimit < 1 || receiveLimit > capacity) {
            throw new IllegalArgumentException("Invalid FE buffer limits");
        }
        this.capacity = capacity;
        this.receiveLimit = receiveLimit;
        this.changed = Objects.requireNonNull(changed);
    }

    @Override
    public int receiveEnergy(int amount, boolean simulate) {
        int accepted = Math.min(Math.min(Math.max(0, amount), receiveLimit), capacity - stored);
        if (!simulate && accepted > 0) {
            stored += accepted;
            changed.run();
        }
        return accepted;
    }

    @Override
    public int extractEnergy(int amount, boolean simulate) {
        return 0;
    }

    @Override
    public int getEnergyStored() {
        return stored;
    }

    @Override
    public int getMaxEnergyStored() {
        return capacity;
    }

    @Override
    public boolean canExtract() {
        return false;
    }

    @Override
    public boolean canReceive() {
        return true;
    }

    /** All-or-nothing device debit. Do not perform the action when this returns false. */
    public boolean spend(int cost) {
        if (cost <= 0) {
            throw new IllegalArgumentException("Expected a positive FE cost");
        }
        if (stored < cost) {
            return false;
        }
        stored -= cost;
        changed.run();
        return true;
    }

    /** Set from server-side persistence before exposing the capability. */
    public void loadSavedEnergy(int saved) {
        stored = Math.clamp(saved, 0, capacity);
    }
}
