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
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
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

    @Override public InteractionResult useOn(UseOnContext ctx){
        var player=ctx.getPlayer();
        var state=ctx.getLevel().getBlockState(ctx.getClickedPos());
        if(player==null || ctx.getHand()!=InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
                || !AtlasBurn.campfire(state))return InteractionResult.PASS;
        if(player instanceof ServerPlayer server)
            AtlasBurn.start(server,ctx.getClickedPos(),ctx.getItemInHand());
        else if(ctx.getLevel().isClientSide && AtlasBurn.lit(state) && id(ctx.getItemInHand())!=null)
            player.startUsingItem(InteractionHand.MAIN_HAND);
        // A deliberate fire interaction must never fall back to the regular Shift-copy action.
        return InteractionResult.CONSUME;
    }

    @Override public int getUseDuration(ItemStack stack,LivingEntity user){
        return AtlasBurn.USE_DURATION;
    }

    @Override public void releaseUsing(ItemStack book,Level level,LivingEntity user,int ticksLeft){
        if(user instanceof ServerPlayer player)AtlasBurn.release(player,book);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack book = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(book);
        if (level.isClientSide) return InteractionResultHolder.success(book);
        if (!(player instanceof ServerPlayer p) || !allowed(p)) {
            hint(player, "Атлас доступен в выживании внутри границ Верхнего мира.");
            return InteractionResultHolder.fail(book);
        }
        if(AtlasBurn.active(p))return InteractionResultHolder.consume(book);
        AtlasLibrary pages = AtlasLibrary.get(p.serverLevel());
        UUID source = id(book);
        if (source != null && !pages.exists(source)) {
            hint(p, "В этом мире нет записей для этой книги.");
            return InteractionResultHolder.fail(book);
        }
        if (p.isShiftKeyDown()) {
            if(source!=null && pages.sealed(source)){
                hint(p,"Печать не даёт копировать путь до его завершения.");
                return InteractionResultHolder.fail(book);
            }
            if(source==null || !copyToBlank(p,pages,source,null,0,false,AtlasLibrary.PRINT_PLAIN,false,false)){
                if(source==null)hint(p,"Сначала открой основной атлас.");
                return InteractionResultHolder.fail(book);
            }
        } else {
            if (source == null) {
                source = pages.create();
                if (source == null) return full(p, book);
                bind(book, source);
                p.getInventory().setChanged();
                p.inventoryMenu.broadcastChanges();
            }
            survey(p,pages,source,false);
            AtlasNetwork.show(p, source, pages, true);
        }
        level.playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, .45f, 1f);
        p.getCooldowns().addCooldown(this, 5);
        return InteractionResultHolder.consume(book);
    }

    static void print(ServerPlayer p,UUID source,AtlasLibrary.Clip clip,long revision,boolean seal,int noteMode,boolean includeFolios,boolean editAfter){
        if(copyToBlank(p,AtlasLibrary.get(p.serverLevel()),source,clip,revision,seal,noteMode,includeFolios,editAfter))
            p.playNotifySound(SoundEvents.BOOK_PAGE_TURN,SoundSource.PLAYERS,.8f,1.15f);
    }

    private static boolean copyToBlank(ServerPlayer p,AtlasLibrary pages,UUID source,AtlasLibrary.Clip clip,long revision,boolean seal,int noteMode,boolean includeFolios,boolean editAfter){
        var original=p.getMainHandItem();
        var blank=p.getOffhandItem();
        if(!source.equals(id(p.getMainHandItem()))||!allowed(p)||AtlasBurn.active(p))return false;
        boolean preview=clip!=null;
        if(!clean(blank)){
            if(preview)AtlasNetwork.receipt(p,source,"Нужна чистая книга во второй руке",false);
            else hint(p,"Для копии возьми чистый Полевой атлас во вторую руку.");
            return false;
        }
        var issue=pages.copyIssue(source,clip,revision,seal);
        if(issue!=AtlasLibrary.CopyIssue.NONE){
            String explanation=switch(issue){
                case UNAVAILABLE->"Лист недоступен. Исходная книга не изменена.";
                case SEALED->"Сначала завершите путь под печатью.";
                case AREA->"Выберите участок карты для копии.";
                case STALE->"Лист изменился. Открой «Копию» и снова выбери метки.";
                case PATH->"Для тайного пути выбери минимум две метки «Путь».";
                case STORAGE->"Нет места для новой записи. Чистая книга сохранена.";
                case NONE->throw new IllegalStateException("Expected a copy blocker");
            };
            if(preview)AtlasNetwork.receipt(p,source,explanation,issue==AtlasLibrary.CopyIssue.STALE);
            else hint(p,explanation);
            return false;
        }
        UUID copy=seal?pages.seal(source,clip,revision):preview?pages.duplicate(source,clip,revision,noteMode,includeFolios):pages.duplicate(source);
        if(copy==null){
            if(preview)AtlasNetwork.receipt(p,source,"Копия не создана. Обе книги остались на месте.",false);
            else hint(p,"Копия не создана. Обе книги остались на месте.");
            return false;
        }
        bind(blank,copy);
        // The snapshot is committed and bound before either hand is touched.
        // Do the swap on the server in the same action, then open the exact new UUID.
        if(editAfter && preview && !seal){
            p.setItemInHand(InteractionHand.MAIN_HAND,blank);
            p.setItemInHand(InteractionHand.OFF_HAND,original);
        }
        p.getInventory().setChanged();
        p.inventoryMenu.broadcastChanges();
        if(editAfter && preview && !seal){
            AtlasNetwork.showDraft(p,copy,source,pages);
            return true;
        }
        String notice=(seal?"Тайный путь №":"Копия №")+AtlasLibrary.stamp(copy)+" во второй руке";
        if(preview){
            if(!seal && noteMode==AtlasLibrary.PRINT_CLUES)notice+=" · без разгадок";
            if(!seal && noteMode==AtlasLibrary.PRINT_ALL)notice+=" · с разгадками";
            AtlasNetwork.receipt(p,source,notice,false,true);
        }
        else p.sendSystemMessage(Component.literal(notice+". Оригинал №"+AtlasLibrary.stamp(source)
            +" остался в основной. Проверь метки перед передачей."));
        return true;
    }

    static boolean clean(ItemStack item){
        return item.getItem() instanceof AtlasItem && id(item)==null && item.getCount()==1;
    }

    private static InteractionResultHolder<ItemStack> full(ServerPlayer player, ItemStack book) {
        hint(player, "В этом мире достигнут предел записей. Чистая книга сохранена.");
        return InteractionResultHolder.fail(book);
    }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!selected || !(holder instanceof ServerPlayer p) || p.tickCount % 10 != 0 || !allowed(p)
                || AtlasBurn.active(p)) return;
        UUID page = id(stack);
        if(page!=null){
            var pages=AtlasLibrary.get(p.serverLevel());
            survey(p,pages,page,true);
            AtlasSurveyRun.tick(p,pages,page,false);
        }
    }

    private static void survey(ServerPlayer p,AtlasLibrary pages,UUID id,boolean notifyScreen){
        pages.reveal(id,p.serverLevel(),p.blockPosition());
        if(!pages.sealed(id) || !pages.arrive(id,AtlasLibrary.cellX(p.getBlockX()),AtlasLibrary.cellZ(p.getBlockZ())))return;
        boolean next=pages.sealed(id);
        String text=next?"Печать снята. Открыта следующая точка":"Путь пройден. Теперь атлас можно копировать";
        hint(p,text);
        p.playNotifySound(next?SoundEvents.BOOK_PAGE_TURN:SoundEvents.PLAYER_LEVELUP,SoundSource.PLAYERS,.65f,1.15f);
        if(notifyScreen)AtlasNetwork.receipt(p,id,text,true);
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
        lines.add(Component.literal("Копия района • открой атлас и нажми «Копия»").withStyle(ChatFormatting.GOLD));
        lines.add(Component.literal("Два атласа у стола картографа • сверка").withStyle(ChatFormatting.DARK_AQUA));
        lines.add(Component.literal("Shift + ПКМ • весь лист со всеми метками").withStyle(ChatFormatting.GRAY));
        if(!blank)lines.add(Component.literal("Костёр: удерживай Shift + ПКМ 3 с • сжечь этот экземпляр")
            .withStyle(ChatFormatting.DARK_RED));
    }
}
