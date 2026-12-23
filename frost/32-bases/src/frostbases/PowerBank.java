package frostbases;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * The only debit/credit point for a generator, battery or external FE inlet. A cached capability
 * must revalidate the machine on every call. Simulations never burn fuel or reserve capacity.
 */
final class PowerBank implements IEnergyStorage {
    private final PowerNode node;
    private final PowerType type;
    private final SimpleContainer hopper;
    private long epoch = Long.MIN_VALUE;
    private int stored, portion;
    private int in, out;

    PowerBank(PowerNode node) {
        this.node = node;
        type = node.type();
        hopper = type == PowerType.GENERATOR ? new SimpleContainer(1) : null;
        if (hopper != null) hopper.addListener(c -> node.persist());
    }

    SimpleContainer hopper() { return hopper; }
    private ItemStack next() { return hopper == null ? ItemStack.EMPTY : hopper.getItem(0); }
    private int yieldPerItem() {
        ItemStack fuel = next();
        if (fuel.isEmpty()) return 0;
        return Rules.COAL.get() * (fuel.is(Items.COAL_BLOCK) ? 9 : 1);
    }
    int portion() { return Math.max(stored, portion); }
    int stored() { return stored; }
    int input() { return in; }
    int output() { return out; }
    boolean hasFuel() { return stored > 0 || !next().isEmpty(); }

    void begin(long time) {
        if (epoch == time) return;
        epoch = time;
        in = out = 0;
        if (type != PowerType.GENERATOR && stored > capacity()) {
            stored = capacity();
            node.persist();
        }
    }

    /** Available to this tick's allocator. A cable holds at most one tick of externally pushed FE. */
    int offer() {
        if (!node.enabled()) return 0;
        return switch (type) {
            case GENERATOR -> Math.max(0, Math.min(Rules.GENERATION.get() - out, stored + (int)Math.min(8192L, (long)yieldPerItem() * next().getCount())));
            case BATTERY -> Math.min(stored, Math.max(0, Rules.DISCHARGE.get() - out));
            case CABLE -> Math.min(stored, Math.max(0, Rules.LINE.get() - out));
            default -> 0;
        };
    }
    int room() {
        if (!node.enabled() || type == PowerType.BATTERY && out != 0) return 0;
        int rate = type == PowerType.BATTERY ? Rules.CHARGE.get() : Rules.LINE.get();
        return Math.max(0, Math.min(capacity() - stored, rate - in));
    }
    void debit(int amount) {
        if (amount <= 0) return;
        if (amount > offer()) throw new IllegalStateException("Invalid FE debit");
        // Pay for the next exact portion only once a real consumer has accepted a transfer.
        while (type == PowerType.GENERATOR && stored < amount) {
            portion = yieldPerItem();
            stored += portion;
            hopper.removeItem(0, 1);
        }
        stored -= amount;
        out += amount;
        node.persist();
    }
    void credit(int amount) {
        if (amount <= 0) return;
        if (amount > room()) throw new IllegalStateException("Invalid FE credit");
        stored += amount;
        in += amount;
        node.persist();
    }
    private int capacity() {
        return switch (type) {
            case GENERATOR -> Math.max(portion(), Math.max(Rules.COAL.get(), yieldPerItem()));
            case BATTERY -> Rules.STORAGE.get();
            case CABLE -> Rules.LINE.get();
            default -> 0;
        };
    }
    private boolean available() {
        if (!node.livePort()) return false;
        begin(node.getLevel().getGameTime());
        return node.enabled();
    }
    @Override public boolean canReceive() { return type != PowerType.GENERATOR && available(); }
    @Override public boolean canExtract() { return type != PowerType.CABLE && available(); }
    @Override public int getMaxEnergyStored() { return node.livePort() ? capacity() : 0; }
    @Override public int getEnergyStored() { return node.livePort() ? stored : 0; }
    @Override public int receiveEnergy(int request, boolean simulate) {
        if (request <= 0 || !canReceive()) return 0;
        int amount = Math.min(request, room());
        if (!simulate) credit(amount);
        return amount;
    }
    @Override public int extractEnergy(int request, boolean simulate) {
        // A pushing external source must not starve lamps while a bank charges. Only the
        // internal real-load path can debit in that tick, never a second external adapter.
        if (request <= 0 || !canExtract() || type == PowerType.BATTERY && in != 0) return 0;
        int amount = Math.min(request, offer());
        if (!simulate) debit(amount);
        return amount;
    }

    void restore(int left) {
        stored = Math.clamp(left, 0, type == PowerType.GENERATOR ? 90000000 : capacity());
        if (type == PowerType.GENERATOR) portion = Math.max(stored, Rules.COAL.get());
    }
    void save(CompoundTag data, HolderLookup.Provider lookup) {
        if (stored > 0) data.putInt("fe", stored);
        if (type == PowerType.GENERATOR) {
            data.putInt("portion", portion);
            if (!next().isEmpty()) data.put("fuel", next().save(lookup));
        }
    }
    void load(CompoundTag data, HolderLookup.Provider lookup) {
        // Chunk deserialization can run before a level or server config is attached.
        stored = Math.clamp(data.getInt("fe"), 0, type == PowerType.GENERATOR ? 90000000 : 2000000);
        portion = Math.clamp(data.getInt("portion"), 0, 90000000);
        if (hopper != null) {
            var stack = ItemStack.parseOptional(lookup, data.getCompound("fuel"));
            hopper.setItem(0, PowerNode.fuel(stack) ? stack : ItemStack.EMPTY);
        }
        epoch = Long.MIN_VALUE;
    }
    void dropFuel() {
        if (hopper != null && !next().isEmpty())
            Block.popResource(node.getLevel(), node.getBlockPos(), hopper.removeItemNoUpdate(0));
    }
}
