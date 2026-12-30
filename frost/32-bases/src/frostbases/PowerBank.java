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
    private int stored, portion, potential;
    private PowerNode.State obstruction;
    private long sampleAt = Long.MIN_VALUE, strokeAt = Long.MIN_VALUE;
    private int in, out, fraction;
    private boolean exported;
    private int reserveMode;
    private boolean economy, paused;
    private long resumeThrough;
    int reserveMode(){return reserveMode;}
    int reserveFloor(){return type.storage()?type.volume()*reserveMode/4:0;}
    int usable(){return Math.max(0,stored-reserveFloor());}
    boolean economy(){return economy;}
    boolean paused(){return paused;}
    void cycleReserve(){reserveMode=(reserveMode+1)%3;node.persist();}
    void toggleEconomy(){economy=!economy;paused=false;resumeThrough=0;node.persist();}
    // Never toggle the player's physical enable switch. A private loaded battery circuit
    // can rest the engine, but loss of load coverage forces at least ten seconds of service.
    void economy(boolean eligible,int stored,int capacity,boolean shortage,long now){
        if(!type.engine() || !economy || !eligible || capacity<=0 || !node.enabled()){
            paused=false;return;
        }
        if(shortage){paused=false;resumeThrough=now+200;}
        else if(now>=resumeThrough){
            if(100L*stored<=30L*capacity)paused=false;
            else if(100L*stored>=80L*capacity)paused=true;
        }
    }
    int fuelEnergy(){
        return type.engine()?(int)Math.min(Integer.MAX_VALUE,stored+(long)yieldPerItem()*next().getCount()):0;
    }
    private long coastUntil, nextClick, nextHint;

    PowerBank(PowerNode node) {
        this.node = node;
        type = node.type();
        hopper = type.engine() ? new SimpleContainer(1) : null;
        if (hopper != null) hopper.addListener(c -> node.persist());
    }

    SimpleContainer hopper() { return hopper; }
    private ItemStack next() { return hopper == null ? ItemStack.EMPTY : hopper.getItem(0); }
    private int yieldPerItem() {
        ItemStack fuel = next();
        if (fuel.isEmpty()) return 0;
        int energy = Rules.COAL.get();
        if (type == PowerType.TURBO) energy = energy * Rules.TURBO_YIELD.get() / 100;
        return energy * (fuel.is(Items.COAL_BLOCK) ? 9 : 1);
    }
    int portion() { return Math.max(stored, portion); }
    int stored() { return stored; }
    int input() { return in; }
    int output() { return out; }
    int potential() { return potential; }
    PowerNode.State obstruction() { return obstruction; }
    // The vanilla client repeats an empty-hand use every four ticks. One impulse buys only
    // those four ticks. No client timer, keepalive, second hand or UI can mint future FE.
    private static final int IMPULSE = 4;
    private java.util.UUID operator;
    private int strokes;
    private void breath(long t){
        // Keep only the worker's memory of a sustained effort across
        // a missed 4-tick use. The flywheel and FE still stop on time.
        if(operator==null || t<coastUntil+6)return;
        var id=operator;operator=null;
        if(t>coastUntil+8 || strokes<12 || !node.enabled() || !node.livePort())return;
        if(node.getLevel() instanceof net.minecraft.server.level.ServerLevel level &&
           level.getPlayerByUUID(id) instanceof net.minecraft.server.level.ServerPlayer p && node.permitted(p))
            WorkshopBeat.tell(node,p,WorkshopBeat.Moment.REST);
    }
    boolean turning(long tick) { return tick < coastUntil; }
    void stroke(net.minecraft.server.level.ServerPlayer player) {
        long time = node.getLevel().getGameTime();
        if (type != PowerType.CRANK || time < strokeAt || !node.livePort() ||
                player.getCooldowns().isOnCooldown(FrostBases.kit(type))) return;
        String reason = !node.enabled() ? "stopped" : stored >= capacity() ? "packed" :
            !player.isCreative() && player.getFoodData().getFoodLevel() <= 2 ? "hungry" : null;
        if (reason != null) {
            if (time >= nextHint) {
                PhysicalPanel.hint(player, reason);
                nextHint = time + 30;
            }
            return;
        }
        int period = Rules.HAND_TIME.get();
        int effort = Rules.HAND.get() * IMPULSE + Math.min(fraction, period - 1);
        stored = Math.min(capacity(), stored + effort / period);
        fraction = stored == capacity() ? 0 : effort % period;
        if(time>=coastUntil+6 || !player.getUUID().equals(operator)){
            operator=player.getUUID();
            strokes=0;
        }
        strokes++;
        strokeAt = time + IMPULSE;
        coastUntil = time + IMPULSE + 3;
        player.getCooldowns().addCooldown(FrostBases.kit(type), IMPULSE);
        player.causeFoodExhaustion(.55f * IMPULSE / period);
        if (time >= nextClick) {
            node.sound(EquipmentSeries.Signal.CRANK);
            nextClick = time + 10;
        }
        node.persist();
    }
    boolean pendingFuel() {return !next().isEmpty();}
    boolean hasFuel() { return stored > 0 || !next().isEmpty(); }

    void begin(long time) {
        if (epoch == time) return;
        epoch = time;
        in = out = 0;exported=false;
        if(type==PowerType.CRANK)breath(time);
        if (type.ambient() && time >= sampleAt) {
            var reading = Exposure.measure(node);
            potential = reading.available();
            obstruction = reading.status();
            sampleAt = time + 20 - Math.floorMod(time + node.getBlockPos().hashCode(), 20);
        }
        if (!type.engine() && stored > capacity()) {
            stored = capacity();
            node.persist();
        }
    }

    /** Available to this tick's allocator. A cable holds at most one tick of externally pushed FE. */
    int offer() {
        if (!node.enabled() || node.exporting() || type.engine() && paused) return 0;
        return switch (type) {
            case GENERATOR, TURBO -> Math.max(0, Math.min(type.output() - out, stored + (int)Math.min(8192L, (long)yieldPerItem() * next().getCount())));
            case SOLAR, WIND -> Math.max(0, potential - out);
            case CELL, BATTERY, BANK, CRANK, CABLE, INLET -> Math.min(stored, Math.max(0, type.output() - out));
            default -> 0;
        };
    }
    int ordinaryOffer(){return type.storage()?Math.min(offer(),usable()):offer();}
    int room() {
        // A running lamp or valve must not prevent a charger behind the
        // battery from topping it up. Forbid opposite *external* transfers
        // in one tick. The circuit still skips internal storage-to-storage.
        if (!node.enabled() || type.storage() && exported) return 0;
        int rate = type == PowerType.INLET ? node.panel.limit() : type.input();
        return Math.max(0, Math.min(capacity() - stored, rate - in));
    }
    void debit(int amount) {
        if (amount <= 0) return;
        if (amount > offer()) throw new IllegalStateException("Invalid FE debit");
        // Pay for the next exact portion only once a real consumer has accepted a transfer.
        while (type.engine() && stored < amount) {
            portion = yieldPerItem();
            stored += portion;
            hopper.removeItem(0, 1);
        }
        out += amount;
        if (type.ambient()) return;
        stored -= amount;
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
        if (type.engine()) return Math.max(portion(), Math.max(Rules.COAL.get(), yieldPerItem()));
        if (type.ambient()) return type.output();
        return type.volume();
    }
    private boolean available() {
        if (!node.livePort()) return false;
        begin(node.getLevel().getGameTime());
        return node.enabled();
    }
    @Override public boolean canReceive() { return (type.storage() || type == PowerType.CABLE || type == PowerType.INLET && !node.exporting()) && available(); }
    @Override public boolean canExtract() { return type != PowerType.CABLE && type != PowerType.INLET && available(); }
    @Override public int getMaxEnergyStored() { return node.livePort() ? capacity() : 0; }
    @Override public int getEnergyStored() { return !node.livePort() ? 0 : type.ambient() ? (available() ? offer() : 0) : stored; }
    @Override public int receiveEnergy(int request, boolean simulate) {
        if (request <= 0 || !canReceive()) return 0;
        int amount = Math.min(request, room());
        if (!simulate) credit(amount);
        return amount;
    }
    @Override public int extractEnergy(int request, boolean simulate) {
        // A pushing external source must not starve lamps while a bank charges. Only the
        // internal real-load path can debit in that tick, never a second external adapter.
        if (request <= 0 || !canExtract() || type.storage() && in != 0) return 0;
        int amount = Math.min(request, ordinaryOffer());
        if (!simulate && amount>0) {
            debit(amount);
            if(type.storage())exported=true;
        }
        return amount;
    }

    /** Export last tick's escrow before the grid pass. The external receiver can change
     * its mind. Only its actual receipt leaves the terminal, the rest stays in the kit. */
    void feed(IEnergyStorage device) {
        if (!node.exporting() || !device.canReceive() || !available()) return;
        int limit=node.panel.limit();
        int send=Math.min(stored,Math.max(0,limit-out));
        if (send>0) {
            stored-=send;
            int accepted=Math.clamp(device.receiveEnergy(send,false),0,send);
            stored+=send-accepted;
            out+=accepted;
            if (accepted!=0) node.persist();
        }
        if (!node.isRemoved() && node.exporting() && node.enabled()) {
            int want=Math.min(room(),limit);
            node.panel.request=want==0?0:Math.clamp(device.receiveEnergy(want,true),0,want);
        }
    }

    void restore(int left) {
        stored = Math.clamp(left, 0, type.engine() ? 90000000 : capacity());
        if (type.engine()) portion = Math.max(stored, Rules.COAL.get());
    }
    void save(CompoundTag data, HolderLookup.Provider lookup) {
        if (type == PowerType.CRANK) {
            data.putLong("nextStroke", strokeAt);
            if (fraction > 0) data.putInt("strokeFraction", fraction);
        }
        if(type.storage() && reserveMode>0)data.putInt("reserveMode",reserveMode);
        if(type.engine() && economy)data.putBoolean("economy",true);
        if (stored > 0 && !type.ambient()) data.putInt("fe", stored);
        if (type.engine()) {
            data.putInt("portion", portion);
            if (!next().isEmpty()) data.put("fuel", next().save(lookup));
        }
    }
    void load(CompoundTag data, HolderLookup.Provider lookup) {
        // Chunk deserialization can run before a level or server config is attached.
        if (type == PowerType.CRANK) {
            strokeAt = data.getLong("nextStroke");
            fraction = Math.clamp(data.getInt("strokeFraction"), 0, 599);
        }
        reserveMode=type.storage()?Math.clamp(data.getInt("reserveMode"),0,2):0;
        economy=type.engine() && data.getBoolean("economy");
        paused=false;resumeThrough=0;
        stored = type.ambient() ? 0 : Math.clamp(data.getInt("fe"), 0, type.engine() ? 90000000 : 2000000);
        portion = Math.clamp(data.getInt("portion"), 0, 90000000);
        if (hopper != null) {
            var stack = ItemStack.parseOptional(lookup, data.getCompound("fuel"));
            hopper.setItem(0, PowerNode.fuel(stack) ? stack : ItemStack.EMPTY);
        }
        sampleAt = epoch = Long.MIN_VALUE;
    }
    void dropFuel() {
        if (hopper != null && !next().isEmpty())
            Block.popResource(node.getLevel(), node.getBlockPos(), hopper.removeItemNoUpdate(0));
    }
}
