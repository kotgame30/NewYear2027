package groundwork;

import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class AtlasItem extends Item {
    private static final String KEY = "FrostAtlas";
    private static final DeferredRegister.Items BOOKS = DeferredRegister.createItems("luckygroundwork");

    static void register(IEventBus bus) {
        BOOKS.register("field_atlas", AtlasItem::new);
        BOOKS.register(bus);
        bus.addListener(AtlasNetwork::register);
    }

    private AtlasItem() { super(new Properties().stacksTo(1)); }

    static UUID id(ItemStack stack) {
        if (!(stack.getItem() instanceof AtlasItem)) return null;
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.hasUUID(KEY) ? tag.getUUID(KEY) : null;
    }

    private static void bind(ItemStack stack, UUID id) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putUUID(KEY, id));
    }

    static boolean allowed(ServerPlayer player) {
        return Integrated.operational() && Integrated.survival(player) && player.isAlive()
            && player.level().dimension() == Level.OVERWORLD && !Integrated.freezes(player.level())
            && player.level().getWorldBorder().isWithinBounds(player.blockPosition());
    }

    private static void hint(Player player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack book = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(book);
        if (level.isClientSide) return InteractionResultHolder.success(book);
        if (!(player instanceof ServerPlayer p) || !allowed(p)) {
            hint(player, "Атлас доступен в выживании внутри границ Верхнего мира.");
            return InteractionResultHolder.fail(book);
        }
        AtlasLibrary pages = AtlasLibrary.get(p.serverLevel());
        UUID source = id(book);
        if (source != null && !pages.exists(source)) {
            hint(p, "В этом мире нет записей для этой книги.");
            return InteractionResultHolder.fail(book);
        }
        if (p.isShiftKeyDown()) {
            ItemStack blank = p.getOffhandItem();
            if (source == null || !blank.is(this) || id(blank) != null || blank.getCount() != 1) {
                hint(p, "Для копии возьми изученный атлас в основную руку, а чистый — во вторую.");
                return InteractionResultHolder.fail(book);
            }
            UUID copy = pages.duplicate(source);
            if (copy == null) return full(p, book);
            bind(blank, copy);
            p.getInventory().setChanged();
            p.inventoryMenu.broadcastChanges();
            p.sendSystemMessage(Component.literal("Копия №"+AtlasLibrary.stamp(copy)+" во второй руке. Оригинал №"
                +AtlasLibrary.stamp(source)+" остался в основной. Проверь метки перед передачей."));
        } else {
            if (source == null) {
                source = pages.create();
                if (source == null) return full(p, book);
                bind(book, source);
                p.getInventory().setChanged();
                p.inventoryMenu.broadcastChanges();
            }
            pages.reveal(source, p.serverLevel(), p.blockPosition());
            AtlasNetwork.show(p, source, pages, true);
        }
        level.playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, .45f, 1f);
        p.getCooldowns().addCooldown(this, 5);
        return InteractionResultHolder.consume(book);
    }

    private static InteractionResultHolder<ItemStack> full(ServerPlayer player, ItemStack book) {
        hint(player, "В этом мире достигнут предел записей. Чистая книга сохранена.");
        return InteractionResultHolder.fail(book);
    }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!selected || !(holder instanceof ServerPlayer p) || p.tickCount % 10 != 0 || !allowed(p)) return;
        UUID page = id(stack);
        if (page != null) AtlasLibrary.get(p.serverLevel()).reveal(page, p.serverLevel(), p.blockPosition());
    }

    @Override public Component getName(ItemStack stack) {
        UUID page = id(stack);
        var title = super.getName(stack);
        return page == null ? title : title.copy().append(Component.literal(" №" + AtlasLibrary.stamp(page))
            .withStyle(ChatFormatting.GOLD));
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        boolean blank = id(stack) == null;
        lines.add(Component.literal(blank ? "Чистый • ПКМ в основной руке" : "Запись пути в основной руке • ПКМ для просмотра")
            .withStyle(blank ? ChatFormatting.GRAY : ChatFormatting.AQUA));
        lines.add(Component.literal("Копия • чистый атлас во второй руке и Shift + ПКМ").withStyle(ChatFormatting.GRAY));
    }
}
