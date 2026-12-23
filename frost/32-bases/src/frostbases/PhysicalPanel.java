package frostbases;

import java.util.WeakHashMap;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import static frostbases.PowerType.*;

/** Direct actions arrive through vanilla use-on-block, on the same BE and with the same
 * permission check as the service panel. A held key repeats only on the hand generator. */
final class PhysicalPanel {
    private static final WeakHashMap<ServerPlayer, Press> held = new WeakHashMap<>();
    private record Press(PowerNode node, int switchId, long expires) {}

    private final PowerNode n;
    private int tap = 3, reading;
    private long settle, start = Long.MIN_VALUE, nextCall;
    boolean auto, cut, export;
    int request;
    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> WRENCH = net.minecraft.tags.TagKey.create(
        net.minecraft.core.registries.Registries.ITEM,
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c","tools/wrench"));
    static boolean selector(ItemStack stack) {
        return stack.is(net.minecraft.world.item.Items.COPPER_INGOT) || stack.is(WRENCH);
    }
    void reverse(ServerPlayer p) {
        if (n.type()!=INLET || !p.containerMenu.getCarried().isEmpty() || !n.permitted(p)) { hint(p,"denied"); return; }
        if (repeating(n,p,6)) return;
        reverse();
        hint(p,export?"outbound":"inbound");
    }
    void reverse() {
        export=!export;
        request=reading=0;
        if (n.grid!=null) n.grid.dirty();
        n.getLevel().invalidateCapabilities(n.getBlockPos());
        n.persist();
        n.sound(EquipmentSeries.Signal.CONTACT);
    }
    private boolean published;

    PhysicalPanel(PowerNode n) { this.n = n; }
    static void hint(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable("power.frostbases.action." + key,args),true);
    }
    static void use(PowerNode n, ServerPlayer p, BlockHitResult hit) {
        if (InatorButton.press(n,p,hit)) return;
        if (p.isShiftKeyDown() && n.type() != CALL || !p.getMainHandItem().isEmpty() && n.type() != CALL) {
            n.open(p);
            return;
        }
        if (n.type().access() || n.type() == CABLE) { n.open(p); return; }
        if (!p.containerMenu.getCarried().isEmpty() || !n.permitted(p)) {
            hint(p,"denied");
            return;
        }
        if (n.type() == CRANK) { n.bank.stroke(p); return; }
        var front = n.front();
        Vec3 delta = hit.getLocation().subtract(Vec3.atCenterOf(n.getBlockPos()));
        double y = 8 + 16 * delta.y;
        boolean face = hit.getDirection() == front;
        int button = switch (n.type()) {
            case LAMP, CALL -> 0;
            // Only a breaker needs horizontal coordinates. Floor and ceiling lamps have no yaw.
            case DISTRIBUTOR -> face ? breaker(n.series(),
                8 - 16 * delta.dot(Vec3.atLowerCornerOf(front.getClockWise().getNormal())),y) : -1;
            case METER -> face && y < 5.8 ? 5 : -1;
            case INLET -> face ? (y < 6 ? 0 : 5) : -1;
            case GENERATOR, TURBO -> face && y < 6 ? 0 : -1;
            case BATTERY, CELL, BANK, SOLAR, WIND -> face && y < 4 ? 0 : -1;
            default -> -1;
        };
        if (button < 0) { n.open(p); return; }
        if (repeating(n,p,button)) return;
        if (n.type() == CALL) { n.panel.ring(); return; }
        if (!n.toggle(button)) return;
        if (n.type() == INLET && button == 5) hint(p,"tap",n.panel.limit());
        else if (n.type() == METER) hint(p, n.panel.auto ? "couple" : "manual",Rules.RELAY_LOW.get(),Rules.RELAY_HIGH.get());
        else if (n.type() == DISTRIBUTOR) hint(p,(n.switches() & 1 << (button-1)) != 0 ? "closed" : "open",button);
        else if (n.type().engine() && n.enabled() && !n.bank.hasFuel()) hint(p,"need_fuel");
        else if (n.type() != LAMP) hint(p, n.enabled() ? "on" : "off");
    }
    static boolean repeating(PowerNode n, ServerPlayer p, int id) {
        long time = n.getLevel().getGameTime();
        Press last = held.put(p,new Press(n,id,time+6));
        return last!=null && last.node()==n && last.switchId()==id && last.expires()>=time;
    }
    // Same three contact numbers for all finishes, picked on their actual knob centres.
    private static int breaker(EquipmentSeries series, double x, double y) {
        if (series == EquipmentSeries.PHINEAS) {
            if (Math.abs(x-8) < 3.3) return y > 10 ? 2 : -1;
            if (y < 4 || y > 11) return -1;
            return x < 8 ? 1 : 3;
        }
        if (series == EquipmentSeries.STANDARD ? y < 2.4 || y > 9.3 : y < 4.7) return -1;
        return x < 6 ? 1 : x < 10 ? 2 : 3;
    }
    static void fuel(PowerNode n, ServerPlayer p, ItemStack stack) {
        if (!n.type().engine() || !PowerNode.fuel(stack) || !p.containerMenu.getCarried().isEmpty() || !n.permitted(p)) {
            hint(p,"denied"); return;
        }
        if (repeating(n,p,8)) return;
        var hopper = n.bank.hopper();
        var remaining = hopper.addItem(stack.copyWithCount(1));
        if (!remaining.isEmpty()) { hint(p,"blocked"); return; }
        stack.consume(1,p);
        n.sound(EquipmentSeries.Signal.FUEL);
        hint(p, n.enabled() ? "fed" : "loaded",hopper.getItem(0).getCount());
    }
    int limit() { return Math.max(1, Rules.LINE.get() >> (3-tap)); }
    void adjust() {
        if (n.type() == INLET) tap = (tap + 1) & 3;
        else auto = !auto;
        n.sound(EquipmentSeries.Signal.CONTACT);
        n.persist();
    }
    int dials() { return (auto ? 65536 : 0) | (cut ? 131072 : 0) | (tap << 18) | (export ? 1<<20 : 0); }
    boolean plugged() { return (n.physical() & 1 << n.front().getOpposite().ordinal()) != 0; }
    int indicate(int flow, long now) {
        // A damped, peak-holding galvanometer stays legible on a pulsed FE producer.
        int next = PowerCircuit.scale(flow,limit());
        if (!n.enabled()) reading = 0;
        else if (next >= reading || now >= settle) {
            reading = next;
            settle = now + 6;
        }
        return reading;
    }
    void regulate(int stored, int total) {
        // The relay is opt-in. A mixed installation exposes neither total nor threshold.
        boolean stop = auto && total > 0 && (cut
            ? 100L * stored > (long)total * Rules.RELAY_LOW.get()
            : 100L * stored >= (long)total * Rules.RELAY_HIGH.get());
        publish(stop);
    }
    private void publish(boolean stop) {
        if (cut != stop) {
            cut = stop;
            n.persist();
            if (n.active) n.sound(EquipmentSeries.Signal.CONTACT);
        }
        if (stop != published) {
            // Defer redstone neighbour callbacks until after power allocation. They may
            // split the network or move a machine. The next tick reads the latest state.
            published = stop;
            n.getLevel().scheduleTick(n.getBlockPos(),n.getBlockState().getBlock(),1);
        }
    }
    void sleep() {
        if (n.type() == METER) publish(false);
        start = Long.MIN_VALUE;
        reading = 0;
    }
    private void ring() {
        long now = n.getLevel().getGameTime();
        if (now < nextCall || !n.livePort()) return;
        start = now;
        nextCall = now+100;
        n.sound(EquipmentSeries.Signal.CONTACT);
    }
    // A stage prop, never an explosion, damage, loot, chat, signal or access operation.
    int countdown(long now) {
        if (start == Long.MIN_VALUE) return 0;
        int elapsed = (int)(now-start);
        if (elapsed < 0 || elapsed >= 70) { start=Long.MIN_VALUE; return 0; }
        var w = (ServerLevel)n.getLevel();
        var pos = n.getBlockPos();
        if (elapsed == 0 || elapsed == 17 || elapsed == 34)
            w.playSound(null,pos,SoundEvents.NOTE_BLOCK_PLING.value(),SoundSource.BLOCKS,.58f,.66f+elapsed/42f);
        if (elapsed == 51) {
            var v = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(n.front().getNormal()).scale(.32));
            w.playSound(null,pos,SoundEvents.FIREWORK_ROCKET_TWINKLE,SoundSource.BLOCKS,.52f,1.35f);
            w.playSound(null,pos,SoundEvents.CHICKEN_EGG,SoundSource.BLOCKS,.73f,.71f);
            w.sendParticles(ParticleTypes.POOF,v.x,v.y,v.z,12,.17,.18,.17,.08);
            w.sendParticles(ParticleTypes.FIREWORK,v.x,v.y,v.z,18,.24,.2,.24,.088);
            w.sendParticles(switch (n.series()) {
                case STANDARD -> ParticleTypes.HAPPY_VILLAGER;
                case DESPICABLE -> ParticleTypes.HEART;
                case PHINEAS -> ParticleTypes.WITCH;
            },v.x,v.y+.2,v.z,9,.23,.24,.23,.025);
        }
        return Math.max(1,4-elapsed/17);
    }
    void save(CompoundTag tag) {
        if (n.type() == INLET) { tag.putInt("tap",tap); tag.putBoolean("export",export); }
        if (n.type() == METER && auto) {
            tag.putBoolean("clutch",true);
            tag.putBoolean("cut",cut);
        }
    }
    void load(CompoundTag tag) {
        export = n.type()==INLET && tag.getBoolean("export");
        if (tag.contains("tap")) tap = Math.clamp(tag.getInt("tap"),0,3);
        auto = tag.getBoolean("clutch");
        cut = auto && tag.getBoolean("cut");
    }
}
