package frostbases;

import java.util.Locale;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import static frostbases.PowerMenu.Reading.*;
import static frostbases.PowerType.*;

/** Private, live dials. Clients request fixed switch numbers, never FE amounts, coordinates or item edits. */
public final class PowerMenu extends AbstractContainerMenu {
    public enum Reading {
        ENABLED, CONTACTS, BRANCHES, BACK, BYPASS, WEST, TOP, EAST, STATE, LEVEL, MAX, FLOW, RATE_IN, RATE_OUT, COST, DISCHARGE,
        PRIVATE, MADE, USED, LEFT, TOTAL, DEMAND, LIT, LOADS, BALANCE, ENGINES, BATTERIES, DEFICIT, POTENTIAL, EXPORT, AUTOMATIC, CUT, LOW_MARK, HIGH_MARK, CORE_DRAW, CORE_LEFT, NET_TENTHS, RESERVED, USABLE, RESERVE_MODE, ENGINE_AUTO, ENGINE_PAUSED, FUEL_ENERGY
    }
    public enum Load {
        DOORS("Входы"), ALARM("Сигнализация"), CAMERAS("Наблюдение"),
        DEFENCE("Оборона"), LIGHTS("Освещение"), WORKSHOP("Ядро и машины");
        public final String label;
        Load(String label){this.label=label;}
    }
    public static final java.util.List<Load> LOADS_SHOWN=java.util.List.of(Load.values());
    private static final int OFFSET=Reading.values().length*2;
    private final int[] data = new int[OFFSET + LOADS_SHOWN.size()*4];
    public int load(Load load,boolean paid){
        int i=OFFSET+4*load.ordinal()+(paid?2:0);
        return (data[i]&65535) | data[i+1]<<16;
    }
    private void report(Load load,boolean paid,int value){
        int i=OFFSET+4*load.ordinal()+(paid?2:0);
        data[i]=value&65535;
        data[i+1]=value>>>16;
    }
    private final PowerNode node;
    private final Player viewer;
    public final PowerType type;
    public final EquipmentSeries series;
    private long refreshed = Long.MIN_VALUE, pressed = Long.MIN_VALUE;

    public PowerMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, null, buf.readEnum(PowerType.class), buf.readEnum(EquipmentSeries.class));
    }
    PowerMenu(int id, Inventory inv, PowerNode node) { this(id, inv, node, node.type(), node.series()); }
    private PowerMenu(int id, Inventory inv, PowerNode node, PowerType type, EquipmentSeries series) {
        super(FrostBases.INSTRUMENT.get(), id);
        this.type = type;
        this.series = series;
        this.node = node;
        viewer = inv.player;
        if (type.engine()) {
            Container fuel = node == null ? new SimpleContainer(1) : node.bank.hopper();
            addSlot(new Slot(fuel, 0, 23, 60) {
                @Override public boolean mayPlace(ItemStack stack) { return PowerNode.fuel(stack); }
            });
            for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
                addSlot(new Slot(inv, col + row * 9 + 9, 52 + col * 18, 131 + row * 18));
            for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, 52 + col * 18, 190));
        }
        refresh();
        for (int i = 0; i < data.length; i++) addDataSlot(DataSlot.shared(data, i));
    }

    public static String stateKey(PowerNode.State state) {
        return "power.frostbases.state." + state.name().toLowerCase(Locale.ROOT);
    }
    public PowerNode.State state() {
        var values = PowerNode.State.values();
        return values[Math.clamp(read(STATE), 0, values.length-1)];
    }
    public int read(Reading key) {
        int i = key.ordinal()*2;
        return (data[i] & 65535) | data[i+1] << 16;
    }
    private void write(Reading key, int value) {
        int i = key.ordinal()*2;
        data[i] = value & 65535;
        data[i+1] = value >>> 16;
    }
    private void refresh() {
        if (node == null) return;
        refreshed = node.getLevel().getGameTime();
        write(STATE, node.status().ordinal());
        write(ENABLED, node.enabled() ? 1 : 0);
        write(CONTACTS, node.switches());
        write(BRANCHES, node.branchMask());
        write(BYPASS,node.bypass);
        write(BACK, (node.physical() & 1 << node.front().getOpposite().ordinal()) != 0 ? 1 : 0);
        if (type == DISTRIBUTOR) {
            write(WEST, node.point.reading(node.front().getClockWise().ordinal()));
            write(TOP, node.point.reading(net.minecraft.core.Direction.UP.ordinal()));
            write(EAST, node.point.reading(node.front().getCounterClockWise().ordinal()));
        }
        write(LEVEL, node.charge());
        write(MAX, type.engine() ? node.bank.portion() : type.ambient() ? type.output() : type.volume());
        write(FLOW, node.localRate());
        write(EXPORT, node.exporting()?1:0);
        write(RATE_IN, type == INLET ? node.panel.limit() : type.input());
        write(RATE_OUT, type.output());
        write(POTENTIAL, type.ambient() ? node.bank.potential() : 0);
        if (type == METER) {
            write(AUTOMATIC, node.panel.auto ? 1 : 0);
            write(CUT, node.panel.cut ? 1 : 0);
            write(LOW_MARK, Rules.RELAY_LOW.get());
            write(HIGH_MARK, Rules.RELAY_HIGH.get());
        }
        write(RESERVE_MODE,type.storage()?node.bank.reserveMode():0);
        write(ENGINE_AUTO,type.engine() && node.bank.economy()?1:0);
        write(ENGINE_PAUSED,type.engine() && node.bank.paused()?1:0);
        write(FUEL_ENERGY,type.engine()?node.bank.fuelEnergy():0);
        write(COST, Rules.LIGHT.get());
        var c = node.circuit;
        boolean shared = node.active && node.grid!=null && node.grid.current() && c!=null && c.readable(node);
        for (var load:LOADS_SHOWN) {
            report(load,false,shared?c.load(load,false):0);
            report(load,true,shared?c.load(load,true):0);
        }
        write(DISCHARGE, shared ? c.discharge : 0);
        write(PRIVATE, shared ? 0 : 1);
        write(MADE, shared ? c.produced : 0);
        write(CORE_DRAW, shared ? c.standbyDraw : 0);
        write(CORE_LEFT, shared ? c.standbyLeft : 0);
        write(USED, shared ? c.consumed : 0);
        write(LEFT, shared ? c.stored : 0);
        write(TOTAL, shared ? c.capacity : 0);
        write(DEMAND, shared ? c.demand : 0);
        write(LIT, shared ? c.lit : 0);
        write(LOADS, shared ? c.loads : 0);
        write(BALANCE, shared ? c.balance : 0);
        write(NET_TENTHS,shared?c.netTenths:0);
        write(RESERVED,shared?c.reserved:0);
        write(USABLE,shared?c.usable:0);
        write(ENGINES, shared ? c.generators : 0);
        write(BATTERIES, shared ? c.reserveCount : 0);
        write(DEFICIT, shared ? c.shortfall : 0);
    }
    @Override public void broadcastChanges() {
        if (node != null && node.getLevel().getGameTime() - refreshed >= 4) refresh();
        super.broadcastChanges();
    }
    @Override public boolean stillValid(Player p) {
        return p == viewer && (node == null || p instanceof ServerPlayer sp && node.permitted(sp));
    }
    @Override public boolean clickMenuButton(Player p, int id) {
        if (node == null || p.containerMenu != this || !getCarried().isEmpty() || !stillValid(p)) return false;
        long time = node.getLevel().getGameTime();
        if (time == pressed) return false;
        if (!node.toggle(id)) return false;
        if(p instanceof ServerPlayer player)WorkshopBeat.adjusted(node,player,id);
        pressed = time;
        refresh();
        broadcastChanges();
        return true;
    }
    @Override public void clicked(int id, int button, ClickType click, Player p) {
        if (!type.engine() || !stillValid(p) || p.containerMenu != this) return;
        int previous = getSlot(0).getItem().getCount();
        super.clicked(id, button, click, p);
        if (node != null && getSlot(0).getItem().getCount() > previous) node.sound(EquipmentSeries.Signal.FUEL);
    }
    @Override public ItemStack quickMoveStack(Player p, int i) {
        if (!type.engine() || !stillValid(p) || p.containerMenu != this || i < 0 || i >= slots.size()) return ItemStack.EMPTY;
        var slot = slots.get(i);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var held = slot.getItem();
        var copy = held.copy();
        if (i == 0) {
            if (!moveItemStackTo(held, 1, 37, true)) return ItemStack.EMPTY;
        } else if (!PowerNode.fuel(held) || !moveItemStackTo(held, 0, 1, false)) return ItemStack.EMPTY;
        if (held.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(p, held);
        return copy;
    }
}
