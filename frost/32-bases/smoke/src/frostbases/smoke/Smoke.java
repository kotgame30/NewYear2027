package frostbases.smoke;

import frostbases.DeviceEnergy;
import frostbases.EquipmentSeries;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("frostbases_smoke")
public final class Smoke {
    private int ticks;
    private BlockPos batteryPos;
    private BlockPos chestPos;

    public Smoke(IEventBus bus) {
        NeoForge.EVENT_BUS.addListener(this::run);
    }

    private void run(ServerTickEvent.Post event) {
        var server = event.getServer();
        var world = server.overworld();
        try {
            if (++ticks == 1) {
                batteryPos = world.getSharedSpawnPos().above(3);
                chestPos = batteryPos.east(2);
                require(world.isEmptyBlock(batteryPos) && world.isEmptyBlock(chestPos), "Use an empty test world");
                place(world, batteryPos, "powah", "energy_cell_starter");
                place(world, chestPos, "securitycraft", "keypad_chest");
            }
            if (ticks != 20) {
                return;
            }
            var source = world.getCapability(Capabilities.EnergyStorage.BLOCK, batteryPos, null);
            require(source != null && source.canReceive() && source.canExtract(), "Powah FE capability");
            require(source.receiveEnergy(120, false) == 120, "Seed test power");
            var changes = new AtomicInteger();
            DeviceEnergy sink = new DeviceEnergy(100, 64, changes::incrementAndGet);
            int offered = source.extractEnergy(100, true);
            int accepted = sink.receiveEnergy(offered, true);
            require(accepted == 64 && sink.getEnergyStored() == 0 && changes.get() == 0, "Simulated transfer");
            require(source.extractEnergy(accepted, false) == accepted, "Debit source");
            require(sink.receiveEnergy(accepted, false) == accepted, "Credit sink");
            require(source.getEnergyStored() == 56 && sink.getEnergyStored() == 64, "Conserve FE");
            require(!sink.spend(65), "Brownout cannot partially debit");
            require(sink.spend(20) && sink.getEnergyStored() == 44, "Device spending");
            require(sink.extractEnergy(9, false) == 0 && changes.get() == 2, "Input-only FE");
            sink.loadSavedEnergy(44);
            require(sink.getEnergyStored() == 44 && changes.get() == 2, "Restore buffer");

            var inventory = world.getCapability(Capabilities.ItemHandler.BLOCK, chestPos, null);
            require(inventory != null, "SecurityCraft inventory capability");
            var stack = new ItemStack(Items.PAPER);
            require(inventory.insertItem(0, stack, false).isEmpty(), "Keypad chest accepts automated insert");
            require(inventory.extractItem(0, 1, true).isEmpty(), "Default capability denies extraction");

            int sounds = 0;
            for (var series : EquipmentSeries.values()) {
                for (var signal : EquipmentSeries.Signal.values()) {
                    require(BuiltInRegistries.SOUND_EVENT.containsKey(
                        ResourceLocation.fromNamespaceAndPath("frostbases", series.soundPath(signal))), "Sound registration");
                    sounds++;
                }
            }
            System.out.println("FROSTBASES SMOKE PASS: FE 120 -> 56 + 64; debit 20 -> 44; keypad insert only; sounds=" + sounds);
        } catch (RuntimeException ex) {
            System.err.println("FROSTBASES SMOKE FAIL: " + ex.getMessage());
            ex.printStackTrace();
            server.halt(false);
            return;
        }
        server.halt(false);
    }

    private static void place(net.minecraft.server.level.ServerLevel world, BlockPos pos, String mod, String id) {
        var key = ResourceLocation.fromNamespaceAndPath(mod, id);
        require(BuiltInRegistries.BLOCK.containsKey(key), "Missing test block " + key);
        Block block = BuiltInRegistries.BLOCK.get(key);
        require(world.setBlockAndUpdate(pos, block.defaultBlockState()), "Place test block " + key);
    }

    private static void require(boolean ok, String message) {
        if (!ok) {
            throw new IllegalStateException(message);
        }
    }
}
