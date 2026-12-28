package frostbases;

import java.util.*;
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
import net.neoforged.neoforge.attachment.AttachmentType;

@Mod(FrostBases.ID)
public final class FrostBases {
    public static final String ID = "frostbases";
    private static final DeferredRegister<net.minecraft.world.level.material.Fluid> FLUIDS=DeferredRegister.create(Registries.FLUID, ID);
    static final DeferredHolder<net.minecraft.world.level.material.Fluid,FloodWater.Flow> FLOW=FLUIDS.register("headwater",FloodWater.Flow::new);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS=DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,ID);
    static final DeferredHolder<AttachmentType<?>,AttachmentType<BuildLedger>> BUILD_BOOK=ATTACHMENTS.register("build_ledger",
        ()->AttachmentType.builder(BuildLedger::new).serialize(BuildLedger.CODEC).build());
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ID);
    private static final DeferredRegister<BlockEntityType<?>> NODES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,ID);
    static final DeferredHolder<Block, Equipment> CORE = BLOCKS.register("core", () -> new Equipment(true));
    static final DeferredHolder<Block, Equipment> VAULT = BLOCKS.register("vault", () -> new Equipment(false));
    static final DeferredHolder<Block, Assembly> FRAME = BLOCKS.register("frame", Assembly::new);
    static final DeferredHolder<Item, Equipment.Kit> CORE_KIT = ITEMS.register("core", () -> new Equipment.Kit(CORE.get()));
    static final DeferredHolder<Item, Equipment.Kit> VAULT_KIT = ITEMS.register("vault", () -> new Equipment.Kit(VAULT.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Node>> NODE =
        NODES.register("node", () -> new BlockEntityType<>(Node::new, Set.of(CORE.get(), VAULT.get()), null));
    public static final DeferredHolder<MenuType<?>, MenuType<Panel>> PANEL =
        MENUS.register("panel", () -> IMenuTypeExtension.create(Panel::new));

    private static final Map<PowerType, DeferredHolder<Block, PowerBlock>> MACHINES = new EnumMap<>(PowerType.class);
    private static final Map<PowerType, DeferredHolder<Item, PowerKit>> KITS = new EnumMap<>(PowerType.class);
    static {
        Fort.register(BLOCKS, ITEMS);
        Part.register(ITEMS);
        for (PowerType type : PowerType.values()) {
            var block = BLOCKS.register(type.id(), () -> PowerBlock.create(type));
            MACHINES.put(type, block);
            KITS.put(type, ITEMS.register(type.id(), () -> new PowerKit(block.get())));
        }
    }
    static PowerKit kit(PowerType type) { return KITS.get(type).get(); }
    /** An unowned, empty example with exactly the components of the real
     * equipment kit. Used for the handbook and the local exhibition board. */
    public static ItemStack illustration(String key,EquipmentSeries series) {
        return switch(key) {
            case "core" -> CORE_KIT.get().stack(series);
            case "vault" -> VAULT_KIT.get().stack(series);
            case "decoy_lens" -> DECOY_LENS_KIT.get().stack(series);
            default -> {
                for(var t:PowerType.values())if(t.id().equals(key))yield kit(t).stack(series,0);
                yield ItemStack.EMPTY;
            }
        };
    }
    static final DeferredHolder<Block,FloodWater> BASIN=BLOCKS.register("basin",FloodWater::new);
    static final DeferredHolder<BlockEntityType<?>,BlockEntityType<FloodWater.Cell>> PRESSURE=NODES.register("pressure",
        ()->new BlockEntityType<>(FloodWater.Cell::new,Set.of(BASIN.get()),null));
    static final DeferredHolder<Block,Rubble> RUBBLE=BLOCKS.register("rubble",Rubble::new);
    static final DeferredHolder<Block,MechanicalSeal> MECHANICAL_SEAL=BLOCKS.register("mechanical_seal",MechanicalSeal::new);
    static final DeferredHolder<Item,MechanicalSeal.Kit> MECHANICAL_SEAL_KIT=ITEMS.register("mechanical_seal",
        ()->new MechanicalSeal.Kit(MECHANICAL_SEAL.get()));
    static final DeferredHolder<BlockEntityType<?>,BlockEntityType<MechanicalSeal.Witness>> MECHANICAL_WITNESS=
        NODES.register("mechanical_witness",()->new BlockEntityType<>(MechanicalSeal.Witness::new,Set.of(MECHANICAL_SEAL.get()),null));
    static final DeferredHolder<Block,DecoyLens> DECOY_LENS=BLOCKS.register("decoy_lens",DecoyLens::new);
    static final DeferredHolder<Item,DecoyLens.Kit> DECOY_LENS_KIT=ITEMS.register("decoy_lens",()->new DecoyLens.Kit(DECOY_LENS.get()));
    static final DeferredHolder<Block, GateLeaf> LEAF = BLOCKS.register("gate_leaf", GateLeaf::new);
    static final DeferredHolder<Item, Chalk> CHALK = ITEMS.register("builders_chalk",Chalk::new);
    private static final DeferredHolder<Item, Portion> AMBER_DOSE = ITEMS.register("resin_dose",()->new Portion("resin_dose"));
    private static final DeferredHolder<Item, Portion> WHITE_DOSE = ITEMS.register("mist_dose",()->new Portion("mist_dose"));
    private static final DeferredHolder<Item, Portion> FROST_DOSE = ITEMS.register("frost_dose",()->new Portion("frost_dose"));
    static final DeferredHolder<Item, Respirator> MASK=ITEMS.register("respirator",Respirator::new);
    static final DeferredHolder<Item, Respirator.Cartridge> FILTER=ITEMS.register("air_filter",Respirator.Cartridge::new);
    public static boolean portion(ItemStack stack){return dose(stack)!=0;}
    static int dose(ItemStack stack){
        if(stack.is(AMBER_DOSE.get()))return Still.AMBER;
        if(stack.is(WHITE_DOSE.get()))return Still.WHITE;
        return stack.is(FROST_DOSE.get())?Still.SNOW:Still.EMPTY;
    }
    static ItemStack packet(int id){
        return switch(id){
            case Still.SNOW->new ItemStack(FROST_DOSE.get());
            case Still.AMBER->new ItemStack(AMBER_DOSE.get());
            case Still.WHITE->new ItemStack(WHITE_DOSE.get());
            default->ItemStack.EMPTY;
        };
    }
    static final DeferredHolder<Item, Finder> FINDER = ITEMS.register("finder",Finder::new);
    static final DeferredHolder<Item, Impressions.Sheet> IMPRESSION = ITEMS.register("impression",Impressions.Sheet::new);
    static final DeferredHolder<Item, Marks.Seal> MARK = ITEMS.register("mark",Marks.Seal::new);
    static final DeferredHolder<Item, FieldTools> DRILL = ITEMS.register("drill", () -> new FieldTools(true));
    static final DeferredHolder<Item, FieldTools> WEDGE = ITEMS.register("wedge", () -> new FieldTools(false));
    static final DeferredHolder<Item, FieldItem> PASS = ITEMS.register("pass", () -> new FieldItem("pass"));
    static final DeferredHolder<Item, FieldItem> TUNER = ITEMS.register("tuner", () -> new FieldItem("tuner"));
    public static final DeferredHolder<MenuType<?>, MenuType<AccessMenu>> ACCESS =
        MENUS.register("access", () -> IMenuTypeExtension.create(AccessMenu::new));
    public static final DeferredHolder<MenuType<?>,MenuType<SabotageMenu>> SABOTAGE =
        MENUS.register("sabotage",()->IMenuTypeExtension.create(SabotageMenu::new));
    static final DeferredHolder<Block, PowerFoot> POWER_FOOT = BLOCKS.register("power_foot", PowerFoot::new);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PowerNode>> MACHINE =
        NODES.register("machine", () -> {
            Set<Block> all = new HashSet<>();
            MACHINES.forEach((type, block) -> { if (type != PowerType.CABLE) all.add(block.get()); });
            return new BlockEntityType<>(PowerNode::new, all, null);
        });
    // A long line has zero per-frame block entity renderers.
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PowerNode>> WIRE =
        NODES.register("wire", () -> new BlockEntityType<>(PowerNode::new, Set.of(MACHINES.get(PowerType.CABLE).get()), null));
    public static final DeferredHolder<MenuType<?>, MenuType<PowerMenu>> INSTRUMENT =
        MENUS.register("instrument", () -> IMenuTypeExtension.create(PowerMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<PrintMenu>> PRINT_MENU =
        MENUS.register("paper_print", () -> IMenuTypeExtension.create(PrintMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<StationMenu>> STATION =
        MENUS.register("station", () -> IMenuTypeExtension.create(StationMenu::new));
    public static final DeferredHolder<MenuType<?>,MenuType<PlantMenu>> PLANT =
        MENUS.register("workshop_bench", () -> IMenuTypeExtension.create(PlantMenu::new));
    public static final DeferredHolder<MenuType<?>,MenuType<SupplyMenu>> SUPPLY =
        MENUS.register("supply", () -> IMenuTypeExtension.create(SupplyMenu::new));
    public static final DeferredHolder<MenuType<?>,MenuType<ReceiverMenu>> RECEIVER =
        MENUS.register("receiver", () -> IMenuTypeExtension.create(ReceiverMenu::new));
    public static final DeferredHolder<MenuType<?>,MenuType<FittingMenu>> FITTINGS =
        MENUS.register("service", () -> IMenuTypeExtension.create(FittingMenu::new));
    public FrostBases(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, Rules.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, LocalSound.SPEC);
        TABS.register("workshop",()->CreativeModeTab.builder()
            .icon(()->CORE_KIT.get().stack(EquipmentSeries.STANDARD))
            .title(net.minecraft.network.chat.Component.literal("Мастерская убежища"))
            .build());
        TABS.register(modBus);
        DeferredRegister<SoundEvent> sounds = DeferredRegister.create(Registries.SOUND_EVENT, ID);
        for (EquipmentSeries series : EquipmentSeries.values()) {
            for (EquipmentSeries.Signal signal : EquipmentSeries.Signal.values()) {
                String path = series.soundPath(signal);
                sounds.register(path, () -> signal.range>0?SoundEvent.createFixedRangeEvent(key(path),signal.range):
                    SoundEvent.createVariableRangeEvent(key(path)));
            }
        }
        for(var cue:EquipmentSeries.Cue.values())
            sounds.register(cue.path(),()->SoundEvent.createFixedRangeEvent(key(cue.path()),cue.reach));
        sounds.register(modBus);
        FLUIDS.register(modBus);
        BLOCKS.register(modBus);
        ATTACHMENTS.register(modBus);
        ITEMS.register(modBus);
        NODES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(StationMenu::register);
        modBus.addListener(LineKey::register);
        modBus.addListener(Survey::register);
        modBus.addListener(Shock::register);
        modBus.addListener(MistPuffs::register);
        modBus.addListener(DyeTrail::register);
        modBus.addListener(FieldPing::register);
        modBus.addListener(ToolPulse::register);
        modBus.addListener(WorkshopBeat::register);
        modBus.addListener(ShotVisual::register);
        modBus.addListener(CloseLeaf::register);
        modBus.addListener(this::ports);
        modBus.addListener(this::tab);
        NeoForge.EVENT_BUS.register(new ShelterService());
        NeoForge.EVENT_BUS.register(new Protection());
        NeoForge.EVENT_BUS.register(new LineKey());
        NeoForge.EVENT_BUS.register(PowerGrid.class);
        NeoForge.EVENT_BUS.register(AirBlock.class);
        NeoForge.EVENT_BUS.register(Marks.class);
        NeoForge.EVENT_BUS.register(BuildLedger.class);
        NeoForge.EVENT_BUS.register(MechanicalSeal.class);
    }

    static ResourceLocation key(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }

    private void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(ResourceLocation.withDefaultNamespace("building_blocks"))) {
            Fort.tab(event);
            return;
        }
        var tab=event.getTabKey().location();
        if(tab.equals(ResourceLocation.withDefaultNamespace("functional_blocks"))){
            // Preserve a small entry point in vanilla. All three finishes and all
            // tools are offered together in the workshop below.
            event.accept(CORE_KIT.get().stack(EquipmentSeries.STANDARD));
            event.accept(VAULT_KIT.get().stack(EquipmentSeries.STANDARD));
            event.accept(MECHANICAL_SEAL_KIT.get());
            event.accept(DECOY_LENS_KIT.get().stack(EquipmentSeries.STANDARD));
            for(var t:List.of(PowerType.HATCH,PowerType.TRIP,PowerType.BELL,PowerType.CABLE,
                    PowerType.CRANK,PowerType.LAMP))event.accept(kit(t).stack(EquipmentSeries.STANDARD,0));
            return;
        }
        if(!tab.equals(key("workshop")))return;
        for(var series:EquipmentSeries.values()){
            boolean first=series==EquipmentSeries.STANDARD;
            event.accept(CORE_KIT.get().stack(series));
            event.accept(VAULT_KIT.get().stack(series));
            event.accept(DECOY_LENS_KIT.get().stack(series));
            if(first){
                event.accept(CHALK.get());
                event.accept(MASK.get());event.accept(FILTER.get());
                event.accept(MECHANICAL_SEAL_KIT.get());
                for(Part part:Part.values())event.accept(part.item());
            }
            show(event,series,PowerType.FABRICATOR,PowerType.CHARGER,PowerType.SHREDDER);
            show(event,series,PowerType.HATCH,PowerType.TRIP,PowerType.BELL,PowerType.CABLE,PowerType.CRANK,PowerType.LAMP);
            show(event,series,PowerType.GENERATOR,PowerType.CELL,PowerType.BATTERY,PowerType.DISTRIBUTOR,
                PowerType.METER,PowerType.SOLAR,PowerType.WIND,PowerType.TURBO,PowerType.BANK);
            show(event,series,PowerType.LOCK);
            if(first)event.accept(PASS.get());
            show(event,series,PowerType.REMOTE,PowerType.SHUTTER,PowerType.SECRET);
            if(first)event.accept(TUNER.get());
            show(event,series,PowerType.INLET,PowerType.ESCAPE,PowerType.CALL);
            show(event,series,PowerType.WATCH,PowerType.BEAM,PowerType.GEOPHONE,PowerType.PATROL,PowerType.HORN,
                PowerType.SEQUENCER,PowerType.DISPATCH,PowerType.LENS,PowerType.VIEWER);
            show(event,series,PowerType.PERISCOPE,PowerType.SNARE,PowerType.SENTRY,PowerType.DIFFUSER,
                PowerType.SLUICE,PowerType.CISTERN,PowerType.BOOSTER,PowerType.LAST_SEAL,PowerType.MOTH);
            show(event,series,PowerType.DROP_FLOOR,PowerType.SHOVE,PowerType.CUT_GATE,PowerType.PAINT_JET,PowerType.TINES);
            if(first){event.accept(FROST_DOSE.get());event.accept(WHITE_DOSE.get());event.accept(AMBER_DOSE.get());}
            if(first){event.accept(FINDER.get());event.accept(MARK.get());}
            show(event,series,PowerType.BLOWER,PowerType.DUCT,PowerType.DAMPER,PowerType.GRILLE);
            show(event,series,PowerType.LANCER,PowerType.RATCHET,PowerType.SQUALL,PowerType.DUMMY,
                PowerType.TORCHJET,PowerType.RAILGUN);
            show(event,series,PowerType.NOTICES);
            if(first){
                event.accept(DRILL.get());event.accept(WEDGE.get());Fort.tab(event);
            }
        }
    }
    private static void show(BuildCreativeModeTabContentsEvent event,EquipmentSeries series,PowerType... types){
        for(var type:types)event.accept(kit(type).stack(series,0));
    }

    private void ports(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, NODE.get(),
            (node, side) -> node.core() ? node.input() : null);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK,MACHINE.get(),
            (n,side)->side==net.minecraft.core.Direction.UP && n.station!=null?
                (n.station.water!=null?(n.type()==PowerType.BOOSTER?null:n.station.water):n.station.still):null);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, MACHINE.get(), PowerNode::port);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, WIRE.get(), PowerNode::port);
        event.registerItem(Capabilities.EnergyStorage.ITEM,(stack,ctx)->new Part.Charge(stack),
            FINDER.get(),DRILL.get(),Part.PACK.item());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK,MACHINE.get(),
            (node,side)->node.plant==null?null:node.plant.items(side));
        // A vault is deliberately absent from the automation registrations.
    }
}
