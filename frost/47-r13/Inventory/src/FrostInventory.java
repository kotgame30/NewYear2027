package fw.inventory;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.Arrays;
import java.util.Map;
import java.util.IdentityHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "frostinventory", dist = Dist.CLIENT)
public final class FrostInventory {
    private static final int MARK_TICKS = 160;
    private static final int NOTICE_TICKS = 75;
    private static final EquipmentSlot[] GEAR = {
        EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD,
        EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static LocalPlayer owner;
    private static int clock;
    private static final ArrayDeque<Pickup> pending = new ArrayDeque<>();
    private static final ItemStack[] previous = new ItemStack[Inventory.INVENTORY_SIZE];
    private static final int[] counts = new int[previous.length];
    private static final Mark[] marks = new Mark[previous.length];
    private static final Map<EquipmentSlot, Item> low = new EnumMap<>(EquipmentSlot.class);
    private static final Map<Item, Integer> lastAlert = new IdentityHashMap<>();
    private static final ArrayDeque<EquipmentSlot> queue = new ArrayDeque<>();
    private static int remaining;
    private record Pickup(ItemStack stack, int until) {}
    private record Mark(ItemStack stack, int until) {}

    public FrostInventory(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(FrostInventory::tick);
        NeoForge.EVENT_BUS.addListener(FrostInventory::foreground);
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath("frostinventory", "durability"), (g, delta) -> hud(g)));
    }

    private static void reset(LocalPlayer player) {
        owner = player;
        clock = remaining = 0;
        pending.clear();
        queue.clear();
        low.clear();
        lastAlert.clear();
        Arrays.fill(previous, ItemStack.EMPTY);
        Arrays.fill(counts, 0);
        Arrays.fill(marks, null);
    }

    public static void pickedUp(ItemStack item, int amount) {
        var me = Minecraft.getInstance().player;
        if (me == null || item.isEmpty() || amount <= 0) return;
        if (me != owner) reset(me);
        // Packet delivery and inventory sync can be separated by multiple ticks.
        if (pending.size() >= 64) pending.removeFirst();
        pending.addLast(new Pickup(item.copyWithCount(amount), clock + 30));
    }

    private static void loot(Inventory inventory) {
        while (!pending.isEmpty() && pending.peekFirst().until() <= clock) pending.removeFirst();
        for (int i = 0; i < previous.length; i++) {
            ItemStack now = inventory.items.get(i);
            Mark mark = marks[i];
            if (mark != null && (mark.until() <= clock || !ItemStack.isSameItemSameComponents(mark.stack(), now))) {
                marks[i] = null;
            }
            if (!pending.isEmpty() && !now.isEmpty()) {
                int gain = now.getCount() - (ItemStack.isSameItemSameComponents(now, previous[i]) ? counts[i] : 0);
                // A single pickup can top off a partial stack and fill a second slot.
                for (var it = pending.iterator(); gain > 0 && it.hasNext();) {
                    var take = it.next();
                    if (ItemStack.isSameItemSameComponents(now, take.stack())) {
                        marks[i] = new Mark(now.copyWithCount(1), clock + MARK_TICKS);
                        int used = Math.min(take.stack().getCount(), gain);
                        gain -= used;
                        take.stack().shrink(used);
                        if (take.stack().isEmpty()) it.remove();
                    }
                }
            }
            previous[i] = now;
            counts[i] = now.getCount();
        }
    }

    public static boolean worn(ItemStack stack) {
        return !stack.isEmpty() && stack.isDamageableItem()
            && 10L * (stack.getMaxDamage() - stack.getDamageValue()) < stack.getMaxDamage();
    }

    private static void gear(LocalPlayer player, boolean visible) {
        for (EquipmentSlot slot : GEAR) {
            ItemStack now = player.getItemBySlot(slot);
            if (low.get(slot) == now.getItem() && worn(now)) continue;
            if (low.remove(slot) != null) {
                if (queue.peekFirst() == slot) remaining = 0;
                queue.remove(slot);
            }
            if (!worn(now)) continue;
            low.put(slot, now.getItem());
            Integer before = lastAlert.get(now.getItem());
            if (before == null || clock - before > 240) {
                lastAlert.put(now.getItem(), clock);
                queue.addLast(slot);
            }
        }
        if (!visible || queue.isEmpty()) return;
        if (remaining == 0) remaining = NOTICE_TICKS;
        else if (--remaining == 0) queue.removeFirst();
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != owner) reset(mc.player);
        if (owner == null || mc.isPaused()) return;
        clock++;
        loot(owner.getInventory());
        gear(owner, mc.screen == null && !mc.options.hideGui);
    }

    public static boolean highlighted(int index) {
        return index >= 0 && index < marks.length && marks[index] != null;
    }

    private static void foreground(ContainerScreenEvent.Render.Foreground event) {
        if (owner == null) return;
        GuiGraphics g = event.getGuiGraphics();
        g.pose().pushPose();
        g.pose().translate(0, 0, 220);
        for (var slot : event.getContainerScreen().getMenu().slots) {
            int index = slot.getContainerSlot();
            if (slot.container != owner.getInventory() || !slot.isActive() || !highlighted(index)) continue;
            var mark = marks[index];
            if (!ItemStack.isSameItemSameComponents(mark.stack(), slot.getItem())) continue;
            int x = slot.x, y = slot.y;
            int fade = Math.min(20, mark.until() - clock);
            int ice = (fade * 12 << 24) | 0x85f9ff;
            int shine = (fade * 2 << 24) | 0x3dccff;
            g.fill(x, y, x + 16, y + 16, shine);
            for (int i = 0; i < 2; i++) {
                int left = x + 12 * i;
                g.fill(left, y, left + 4, y + 1, ice);
                g.fill(x + 15 * i, y, x + 15 * i + 1, y + 4, ice);
            }
        }
        g.pose().popPose();
    }

    public static EquipmentSlot warning() {
        return remaining > 0 ? queue.peekFirst() : null;
    }

    private static void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (owner == null || mc.screen != null || mc.options.hideGui || queue.isEmpty() || remaining <= 0) return;
        ItemStack stack = owner.getItemBySlot(queue.peekFirst());
        if (!worn(stack)) return;
        int pct = (int) (100L * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage());
        String label = Component.translatable("frostinventory.wear", (pct == 0 ? "<1" : pct) + "%").getString();
        String name = mc.font.plainSubstrByWidth(stack.getHoverName().getString(), Math.min(150, g.guiWidth() - 48));
        int width = 32 + Math.max(mc.font.width(name), mc.font.width(label));
        int x = (g.guiWidth() - width) / 2;
        int y = Math.min(44, g.guiHeight() / 7);
        g.fill(x, y, x + width, y + 26, 0xdb101925);
        g.fill(x, y, x + 2, y + 26, 0xffff9151);
        g.fill(x + 2, y + 25, x + 2 + (width - 2) * remaining / NOTICE_TICKS, y + 26, 0x99ffbc6b);
        g.renderItem(stack, x + 6, y + 5);
        g.drawString(mc.font, name, x + 26, y + 4, 0xfff0f8ff);
        g.drawString(mc.font, label, x + 26, y + 15, 0xffffb16d);
    }
}
