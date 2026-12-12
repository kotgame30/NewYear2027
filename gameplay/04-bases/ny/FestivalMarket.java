package ny;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.*;

import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import org.bukkit.scheduler.BukkitTask;

final class FestivalMarket implements Listener {
    private static final int BALANCE_SLOT = 22;
    private static final int POINTS_SLOT = 23;
    private static final int COMPASS_SLOT=21, TEA_SLOT=15;
    private static final int HINT_SLOT = 19;
    private static final int SHIELD_SLOT = 25;
    private static final String CACHE_HINT =
        "Подсказка: под заснеженным навесом горит фонарь. Ищи фиолетовый камень в полу и искры над ним.";
    private enum Product {
        PIE(13, FestivalGame.Supply.PIE, Material.PUMPKIN_PIE, 1, "Праздничный пирог",
            "Восстанавливает сытость.", "Пирог куплен.", "Ты уже купил пирог в этом фестивале."),
        SNOWBALLS(11, FestivalGame.Supply.SNOWBALLS, Material.SNOWBALL, 4, "Снежки",
            "Четыре снежка для игры.", "Снежки куплены.", "Ты уже купил снежки в этом фестивале.");
        final int slot;
        final FestivalGame.Supply supply;
        final Material material;
        final int amount;
        final String label;
        final String description;
        final String success;
        final String sold;

        Product(int slot, FestivalGame.Supply supply, Material material, int amount, String label,
                String description, String success, String sold) {
            this.slot=slot;
            this.supply=supply;
            this.material=material;
            this.amount=amount;
            this.label=label;
            this.description=description;
            this.success=success;
            this.sold=sold;
        }

        ItemStack item() {
            ItemStack item = FestivalItems.named(material,amount,label);
            return item;
        }

        static Product at(int slot) {
            for (Product product : values()) if (product.slot == slot) return product;
            return null;
        }
    }
    private final GatePlugin plugin;
    private final FestivalGame game;
    private final BooleanSupplier active;
    private final Consumer<Player> enroll;
    private final BooleanSupplier questMarket;
    private final Function<Player,UUID> hintRound;
    private final Predicate<UUID> raidBase;
    private boolean questMarketShown;
    private final Random random = new Random();
    private final InteractiveMarkers markers = new InteractiveMarkers();
    private final QuestClickGuard clicks = new QuestClickGuard();
    private final List<BukkitTask> cues = new ArrayList<>();
    private Map<String, Location> lucky = Map.of();
    private Location merchant;
    private List<String> routeInfo = List.of();
    private Location raidReward;
    UUID solo;
    private boolean raidOpen;
    private String raidStatus;

    private static final class Menu implements InventoryHolder {
        final UUID owner;
        final Inventory inventory;
        boolean pending;
        String displayedRaid;
        int lastClick;
        int displayedBalance = -1;
        int displayedPoints = -1;
        int displayedVouchers = -1;
        FestivalGame.Tactic displayedCompass;
        boolean teaReady;
        FestivalGame.Tactic displayedHint;
        FestivalGame.Tactic displayedShield;
        boolean displayedQuestMarket;
        EnumSet<FestivalGame.Supply> displayedSold = EnumSet.noneOf(FestivalGame.Supply.class);

        Menu(Player player) {
            owner = player.getUniqueId();
            inventory = Bukkit.createInventory(this, 27, WinterUi.title("Зимняя лавка"));
            WinterUi.frame(inventory);
            lastClick = Bukkit.getCurrentTick() - 6;
        }

        @Override public Inventory getInventory() { return inventory; }
    }

    FestivalMarket(GatePlugin plugin, FestivalGame game, BooleanSupplier active,
                   Consumer<Player> enroll, BooleanSupplier questMarket,
                   Function<Player,UUID> hintRound, Predicate<UUID> raidBase) {
        this.plugin = plugin;
        this.game = game;
        this.active = active;
        this.enroll = enroll;
        this.questMarket = questMarket;
        this.hintRound = hintRound;
        this.raidBase = raidBase;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    void configure(Map<String,Location> lucky, Location merchant,List<String> routeInfo) {
        this.lucky = Map.copyOf(lucky);
        this.merchant = merchant;
        this.routeInfo = routeInfo;
    }

    void raid(Location location,boolean open,String status) {
        raidStatus=status;
        raidReward=location;
        raidOpen=open && location!=null;
        markers.configureLucky(FestivalZones.RAID_REWARD,raidOpen ? location : null);
    }

    void refresh() {
        boolean main = active.getAsBoolean();
        boolean searching = questMarket.getAsBoolean();
        if (!main && !searching) {
            if (questMarketShown) clear();
            return;
        }
        questMarketShown = searching;
        if (main) lucky.forEach(markers::configureLucky);
        markers.configure(InteractiveMarkers.Point.MERCHANT, merchant);
        markers.refresh();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Menu menu = menu(player.getOpenInventory());
            if (menu != null) render(player,menu);
        }
    }

    void clear() {
        questMarketShown = false;
        markers.remove();
        clicks.clear();
        cues.forEach(BukkitTask::cancel);
        cues.clear();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (menu(player.getOpenInventory()) != null) player.closeInventory();
        }
    }

    @EventHandler public void onQuit(PlayerQuitEvent event) { clicks.forget(event.getPlayer().getUniqueId()); }

    @EventHandler public void onInteractAt(PlayerInteractAtEntityEvent event) { interact(event); }
    @EventHandler public void onInteract(PlayerInteractEntityEvent event) { interact(event); }

    private void interact(PlayerInteractEntityEvent event) {
        String key = markers.identifyKey(event.getRightClicked());
        if (key == null) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!clicks.accept(player.getUniqueId(), event.getHand() == EquipmentSlot.HAND, Bukkit.getCurrentTick())) return;
        if (player.getGameMode() == GameMode.SPECTATOR) return;
        boolean trade = key.equals(InteractiveMarkers.Point.MERCHANT.name());
        if (!active.getAsBoolean() && !(trade && questMarket.getAsBoolean())) return;
        Location point = trade ? merchant : FestivalZones.RAID_REWARD.equals(key) ? raidReward : lucky.get(key);
        if (!Festival.matches(player, point, null)) {
            say(player, "Подойди ближе.");
            return;
        }
        if (active.getAsBoolean()) enroll.accept(player);
        if (!game.joined(player.getUniqueId())) {
            say(player,"Подсказки на паузе доступны участникам фестиваля.");
            return;
        }
        if (trade) open(player);
        else openLucky(player,key);
    }

    void openLucky(Player player, String id) {
        LuckyStyle style = LuckyStyle.forPoint(id);
        if (style==LuckyStyle.RAID && !raidOpen) return;
        LuckyStyle.Reward reward = style.reward(id);
        int coins = switch (reward) {
            case COINS -> style.minimumCoins(id)+random.nextInt(2);
            case FROST -> LuckyStyle.FROST_COINS;
            default -> 0;
        };
        UUID guest = player.getUniqueId();
        var result = reward == LuckyStyle.Reward.VOUCHER ? game.claimHintVoucher(guest,id)
            : game.claimLucky(guest,id,coins,() -> switch (reward) {
                case COINS -> true;
                case SUPPLIES -> FestivalItems.deliver(player.getInventory(),
                    FestivalItems.named(Material.BREAD,style.bread(id),"Хлеб из пекарни"));
                case FROST -> !player.hasPotionEffect(PotionEffectType.SLOWNESS)
                    && player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,LuckyStyle.FROST_SECONDS*20,0));
                case VOUCHER -> throw new IllegalStateException("Voucher uses its own grant");
            });
        if (result != FestivalGame.Opening.GRANTED) {
            say(player,switch (result) {
                case OPENED -> "Ты уже открыл этот лаки-блок.";
                case CLOSED -> "Лаки-блок сейчас закрыт.";
                case BLOCKED -> reward == LuckyStyle.Reward.SUPPLIES
                    ? "В инвентаре нет места для припасов. Попытка сохранена."
                    : "Замедление уже действует. Попытка сохранена.";
                case GRANTED -> throw new IllegalStateException();
            });
            return;
        }
        if(style==LuckyStyle.RAID && guest.equals(solo) && game.grantEventCoins(guest,1))
            say(player,"Сигнал передан · +1 монета за соло.");
        String message = switch (reward) {
            case COINS -> "+" + coins + (coins < 5 ? " монеты." : " монет.");
            case SUPPLIES -> "получено "+style.bread(id)+" хлеба.";
            case VOUCHER -> "талон на одну подсказку тайника или компас разведчика в лавке.";
            case FROST -> "+" + coins + " монет. Замедление I на " + LuckyStyle.FROST_SECONDS + " с.";
        };
        animate(player,style==LuckyStyle.RAID ? raidReward : lucky.get(id),style.category(id),style.title(id) + ": " + message);
    }

    private void animate(Player player, Location at, LuckyStyle.Category category, String message) {
        Location burst = at.clone().add(0,0.8,0);
        say(player,message);
        player.sendActionBar(Component.text("Распаковываем…", NamedTextColor.AQUA));
        player.spawnParticle(Particle.SNOWFLAKE, burst, 6, 0.4, 0.45, 0.4, 0.03);
        player.playSound(burst, Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.PLAYERS, 0.65f, 1f);
        cues.removeIf(task -> !Bukkit.getScheduler().isQueued(task.getTaskId()));
        cues.add(Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || !player.getWorld().equals(burst.getWorld())) return;
            Particle accent = switch (category) {
                case ORDINARY -> Particle.END_ROD;
                case RARE -> Particle.ELECTRIC_SPARK;
                case RISKY -> Particle.WHITE_SMOKE;
            };
            player.spawnParticle(accent, burst, 6, 0.35, 0.4, 0.35, 0.03);
            player.playSound(burst, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.65f, 1.4f);
            player.sendActionBar(Component.text(message, NamedTextColor.GOLD));
        }, 8L));
    }

    private void open(Player player) {
        if (menu(player.getOpenInventory()) != null) return;
        Menu menu = new Menu(player);
        render(player,menu);
        player.openInventory(menu.inventory);
    }

    private void render(Player player,Menu menu) {
        FestivalGame.Score score = game.score(menu.owner);
        if (score == null) return;
        EnumSet<FestivalGame.Supply> sold = EnumSet.noneOf(FestivalGame.Supply.class);
        for (Product product : Product.values()) {
            if (game.boughtSupply(menu.owner,product.supply)) sold.add(product.supply);
        }
        boolean searching = questMarket.getAsBoolean();
        ItemStack route = FestivalItems.named(Material.CLOCK,1,routeInfo.getFirst());
        var lines=new ArrayList<>(routeInfo.subList(1,routeInfo.size()));
        lines.add(0,plugin.cityEvents.phaseLine());
        route.editMeta(meta -> meta.lore(lines.stream().map(FestivalMarket::description).toList()));
        menu.inventory.setItem(8,route);
        int vouchers = game.hintVouchers(menu.owner);
        boolean teaReady=plugin.cityEvents.teaAvailable(player);
        FestivalGame.Tactic compass=game.compassOffer(menu.owner,plugin.cityEvents.contracts.canGuide(player));
        FestivalGame.Tactic hint = game.hintOffer(menu.owner,hintRound.apply(player));
        FestivalGame.Tactic shield = game.shieldOffer(menu.owner,raidBase.test(menu.owner));
        if (menu.displayedBalance == score.coins() && menu.displayedPoints == score.points()
            && menu.displayedVouchers == vouchers && menu.teaReady==teaReady && menu.displayedCompass==compass
            && menu.displayedHint == hint && menu.displayedShield == shield
            && menu.displayedQuestMarket == searching && menu.displayedSold.equals(sold)
            && Objects.equals(menu.displayedRaid,raidStatus)) return;
        menu.displayedRaid=raidStatus;
        menu.displayedPoints = score.points();
        menu.displayedVouchers = vouchers;
        menu.displayedCompass=compass;
        menu.teaReady=teaReady;
        menu.displayedHint = hint;
        menu.displayedShield = shield;
        menu.displayedQuestMarket = searching;
        ItemStack guide=FestivalItems.named(Material.COMPASS,1,"Рынок · безопасная зона");
        guide.editMeta(meta->meta.lore(List.of(description("Ближние точки: на тропах от площади."),
            description("Дальние районы: награды выше."),description("Юго-восток: рейд по синим меткам."),
            description(raidStatus))));
        menu.inventory.setItem(4,guide);
        menu.displayedBalance = score.coins();
        menu.displayedSold = sold;
        for (Product product : Product.values()) {
            ItemStack icon = product.item();
            icon.editMeta(meta -> { meta.displayName(WinterUi.label(product.label)); meta.lore(List.of(
                description(product.description),
                description(searching ? "Обычные товары после продолжения фестиваля." : sold.contains(product.supply) ? "Куплено в этом фестивале" : "Цена: " + product.supply.price + " монеты · ПКМ или ЛКМ"))); });
            menu.inventory.setItem(product.slot,icon);
        }
        ItemStack wallet = FestivalItems.named(Material.GOLD_NUGGET,1,"Баланс: " + score.coins() + " монет");
        wallet.editMeta(meta -> meta.lore(List.of(description("Монеты фестиваля: можно сохранить."),
            description("На стойке обмена 3 монеты дают 1 очко победы."),
            description("Талоны на подсказки: " + vouchers))));
        menu.inventory.setItem(BALANCE_SLOT,wallet);
        menu.inventory.setItem(POINTS_SLOT,FestivalItems.named(Material.GOLD_INGOT,1,"Очки победы: " + score.points()));
        menu.inventory.setItem(TEA_SLOT,tactic(Material.HONEY_BOTTLE,"Горячий чай · метель","Цена: 1 монета · сразу, один раз за фестиваль",
            "Личная огненная тропа до схрона или конца метели.",
            sold.contains(FestivalGame.Supply.TEA)?"Чай уже выпит.":teaReady?"Купить · иди за огоньками от лавки":"Нужна метель, от 15 с и нетронутый схрон."));
        menu.inventory.setItem(COMPASS_SLOT,tactic(Material.COMPASS,"Компас разведчика",
            vouchers>0?"Цена: 1 талон · монеты сохранятся":"Цена: 2 монеты",
            "Стрелка и расстояние до текущего этапа разведки.",
            offerText(compass,"Нужен активный контракт разведчика.","Компас уже работает до сдачи.")));
        menu.inventory.setItem(HINT_SLOT,tactic(Material.WRITTEN_BOOK,"Подсказка тайника",
            vouchers > 0 ? "Цена: 1 талон · монеты сохранятся" : "Цена: " + FestivalGame.HINT_PRICE + " монеты",
            "Личная примета рядом с сундуком. Одна покупка на раунд.",
            offerText(hint,"Нужен безопасный открытый тайник на паузе.","Уже куплено · перечитать бесплатно.")));
        menu.inventory.setItem(SHIELD_SLOT,tactic(Material.SHIELD,"Взвести щит базы","Цена: " + FestivalGame.SHIELD_PRICE + " монеты",
            "Отразит одну кражу. Тот же щит можно взвести у базы.",
            offerText(shield,searching ? "Щит доступен после продолжения." : "Нужна своя база внутри рейдовой зоны.",
                "Щит уже взведён, использован или база уже потеряла монету.")));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        Menu menu = menu(event.getView());
        if (menu == null) return;
        event.setCancelled(true);
        int slot = event.getRawSlot();
        Product product = Product.at(slot);
        if (!(event.getWhoClicked() instanceof Player player) || !menu.owner.equals(player.getUniqueId())
            || product == null && slot!=COMPASS_SLOT && slot!=TEA_SLOT && slot != HINT_SLOT && slot != SHIELD_SLOT || menu.pending
            || event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) return;
        int tick = Bukkit.getCurrentTick();
        if (tick - menu.lastClick < 6) return;
        menu.lastClick = tick;
        menu.pending = true;
        Bukkit.getScheduler().runTask(plugin, () -> settle(player,menu,slot,product));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (menu(event.getView()) != null) event.setCancelled(true);
    }

    private void settle(Player player, Menu menu, int slot, Product product) {
        if (!player.isOnline() || menu(player.getOpenInventory()) != menu) return;
        menu.pending = false;
        if ((!active.getAsBoolean() && !questMarket.getAsBoolean()) || !Festival.matches(player,merchant,null)
            || player.getGameMode() == GameMode.SPECTATOR) {
            player.closeInventory();
            say(player, "Лавка закрыта или торговец слишком далеко.");
            return;
        }
        if (slot == HINT_SLOT || slot == SHIELD_SLOT) {
            settleTactic(player,menu,slot);
            return;
        }
        if (!active.getAsBoolean()) {
            say(player,"Обычные товары после продолжения фестиваля. Монеты сохранены.");
            return;
        }
        if(slot==COMPASS_SLOT){
            boolean voucher=game.hintVouchers(menu.owner)>0;
            if(voucher!=(menu.displayedVouchers>0)){
                render(player,menu);
                say(player,"Цена изменилась. Проверь условие оплаты.");
                return;
            }
            var offer=game.buyCompass(menu.owner,plugin.cityEvents.contracts.canGuide(player));
            say(player,switch(offer){
                case BOUGHT -> "Компас включён. "+(voucher?"Списан талон. ":"")+"Баланс: "+game.score(menu.owner).coins()+" монет.";
                case OWNED -> "Компас уже работает.";
                case FUNDS -> "Не хватает монет или талона.";
                default -> "Компас нужен только разведчику с активным маршрутом.";
            });
            if(offer==FestivalGame.Tactic.BOUGHT)WinterUi.confirm(player);
            render(player,menu);
            return;
        }
        if(slot==TEA_SLOT){
            if(game.boughtSupply(menu.owner,FestivalGame.Supply.TEA)){
                say(player,"Чай уже выпит. Монеты сохранены.");
            }else if(!menu.teaReady || !plugin.cityEvents.teaAvailable(player)){
                say(player,"Чай доступен только в метель до взятия схрона, когда осталось от 15 с.");
            }else{
                var result=game.buySupply(menu.owner,FestivalGame.Supply.TEA,()->plugin.cityEvents.serveTea(player));
                if(result==FestivalGame.Purchase.BOUGHT){
                    WinterUi.confirm(player);
                    say(player,"Чай выпит. Иди за огоньками от лавки на запад. Баланс: "+game.score(menu.owner).coins()+" монет.");
                }else say(player,result==FestivalGame.Purchase.FUNDS?"Не хватает монет.":"Чай недоступен. Монеты сохранены.");
            }
            render(player,menu);
            return;
        }
        FestivalGame.Purchase result = game.buySupply(menu.owner,product.supply,
            () -> FestivalItems.deliver(player.getInventory(),product.item()));
        render(player,menu);
        say(player, switch (result) {
            case CLOSED -> "Лавка сейчас закрыта.";
            case OWNED -> product.sold;
            case FUNDS -> "Не хватает монет. Цена: " + product.supply.price + " монеты.";
            case SPACE -> "В инвентаре нет места. Монеты сохранены.";
            case BOUGHT -> product.success + " Баланс: " + game.score(menu.owner).coins() + " монет.";
        });
        if (result == FestivalGame.Purchase.BOUGHT) {
            WinterUi.confirm(player);
        }
    }

    private void settleTactic(Player player,Menu menu,int slot) {
        boolean hint = slot == HINT_SLOT;
        boolean redeem = hint && game.hintVouchers(menu.owner) > 0;
        FestivalGame.Tactic result = hint ? game.buyHint(menu.owner,hintRound.apply(player))
            : game.buyShield(menu.owner,raidBase.test(menu.owner));
        render(player,menu);
        String message = switch (result) {
            case BOUGHT -> hint ? CACHE_HINT : "Щит базы оплачен и взведён. Он отразит одну кражу.";
            case CLOSED -> "Лавка сейчас закрыта. Монеты сохранены.";
            case FUNDS -> "Не хватает монет. Баланс не изменился.";
            case OWNED -> hint ? CACHE_HINT : "Щит уже взведён, использован или база уже потеряла монету. Монеты сохранены.";
            case UNAVAILABLE -> hint ? "Подсказка доступна только при поиске штатного тайника на паузе. Монеты сохранены."
                : "Щит доступен в основном фестивале владельцу базы внутри рейдовой зоны. Монеты сохранены.";
            case READY -> throw new IllegalStateException("Uncommitted tactic");
        };
        say(player,message);
        if (result == FestivalGame.Tactic.BOUGHT) {
            say(player,(redeem ? "Талон использован. " : "Покупка подтверждена. ")
                + "Баланс: " + game.score(menu.owner).coins() + " монет.");
            WinterUi.confirm(player);
        }
    }

    private static ItemStack tactic(Material type,String name,String price,String consequence,String state) {
        ItemStack item = FestivalItems.named(type,1,name);
        item.editMeta(meta -> meta.lore(List.of(description(price),
            description(consequence),description(state))));
        return item;
    }

    private static String offerText(FestivalGame.Tactic offer,String unavailable,String owned) {
        return switch (offer) {
            case OWNED -> owned;
            case UNAVAILABLE, CLOSED -> unavailable;
            case FUNDS -> "Не хватает монет.";
            case READY -> "ПКМ или ЛКМ · купить";
            case BOUGHT -> throw new IllegalStateException("Committed offer");
        };
    }

    private static Menu menu(InventoryView view) {
        return view.getTopInventory().getHolder(false) instanceof Menu holder ? holder : null;
    }

    private static Component description(String text) {
        return WinterUi.detail(text);
    }

    private static void say(Player player, String text) { player.sendMessage(Component.text(text)); }
}



