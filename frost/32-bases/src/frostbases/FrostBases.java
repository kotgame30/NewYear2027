package frostbases;

import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.*;

@Mod(FrostBases.ID)
public final class FrostBases {
    public static final String ID = "frostbases";
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ID);
    private static final DeferredRegister<BlockEntityType<?>> NODES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    static final DeferredHolder<Block, Equipment> CORE = BLOCKS.register("core", () -> new Equipment(true));
    static final DeferredHolder<Block, Equipment> VAULT = BLOCKS.register("vault", () -> new Equipment(false));
    static final DeferredHolder<Block, Assembly> FRAME = BLOCKS.register("frame", Assembly::new);
    static final DeferredHolder<Item, Equipment.Kit> CORE_KIT = ITEMS.register("core", () -> new Equipment.Kit(CORE.get()));
    static final DeferredHolder<Item, Equipment.Kit> VAULT_KIT = ITEMS.register("vault", () -> new Equipment.Kit(VAULT.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Node>> NODE =
        NODES.register("node", () -> new BlockEntityType<>(Node::new, Set.of(CORE.get(), VAULT.get()), null));
    public static final DeferredHolder<MenuType<?>, MenuType<Panel>> PANEL =
        MENUS.register("panel", () -> IMenuTypeExtension.create(Panel::new));

    public FrostBases(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, Rules.SPEC);
        DeferredRegister<SoundEvent> sounds = DeferredRegister.create(Registries.SOUND_EVENT, ID);
        for (EquipmentSeries series : EquipmentSeries.values()) {
            for (EquipmentSeries.Signal signal : EquipmentSeries.Signal.values()) {
                String path = series.soundPath(signal);
                sounds.register(path, () -> SoundEvent.createVariableRangeEvent(key(path)));
            }
        }
        sounds.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        NODES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(Survey::register);
        modBus.addListener(this::ports);
        modBus.addListener(this::tab);
        NeoForge.EVENT_BUS.register(new ShelterService());
        NeoForge.EVENT_BUS.register(new Protection());
    }

    static ResourceLocation key(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }

    private void tab(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().location().equals(ResourceLocation.withDefaultNamespace("functional_blocks"))) return;
        for (var series : EquipmentSeries.values()) {
            event.accept(CORE_KIT.get().stack(series));
            event.accept(VAULT_KIT.get().stack(series));
        }
    }

    private void ports(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, NODE.get(),
            (node, side) -> node.core() ? node.input() : null);
        // No item capability: a vault is never an automation inventory.
    }
}
