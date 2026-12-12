package ny;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.Set;
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.inventory.Book;

public final class GatePlugin extends JavaPlugin implements Listener {
    private static final int LIFT_TICKS = 40;
    private static final int CACHE_REVEAL_RADIUS = 9;
    private static final String MAP_RIDDLE =
        "Крыша бела, стены зеленеют от мха. От большой ели иди по дороге к Лисьей слободе. "
        + "У указателя «ЛИСЬЯ / ПЛОЩАДЬ» сверни на узкую тропу в сторону ворот. "
        + "Под низким навесом тебя ждёт сундук.";
    private static final String SEARCH_RIDDLE =
        "Снег на крыше, мох на стенах. От большой ели иди в сторону Лисьей слободы "
        + "до указателя «ЛИСЬЯ / ПЛОЩАДЬ». Там сверни с широкой дороги на узкую тропу в сторону ворот. "
        + "Ищи низкий еловый навес. Вблизи загорится морозный огонёк и тихо звякнет кристалл.";
    private static final double RADIUS_SQUARED = 48 * 48;
    private final List<BlockDisplay> flashes = new ArrayList<>();
    private final List<BukkitTask> cues = new ArrayList<>();
    private Location anchor;
    private BlockDisplay gate;
    private final GiftRound round = new GiftRound();
    private final Map<UUID, Integer> scores = new HashMap<>();
    private NamespacedKey shardKey;
    private Location cache;
    private Location delivery;
    private CommandSender host;
    private Festival festival;
    FestivalEvents cityEvents;
    private BunkerMode bunker;
    private MafiaMode mafia;
    private SnowballMode snowballs;
    private HostPanel hostPanel;
    private final InteractiveMarkers markers = new InteractiveMarkers();
    private final Set<UUID> cacheChimes = new HashSet<>();
    private final QuestClickGuard clicks = new QuestClickGuard();
    private BukkitTask markerRefresh;
    private QuestSigns signs;
    private boolean festivalOpening;
    private Location festivalTicket;

    @Override public void onEnable() {
        shardKey = new NamespacedKey(this, "round_shard");
        Bukkit.getPluginManager().registerEvents(this, this);
        festival = new Festival(this, () -> round.phase() != GiftRound.Phase.IDLE);
        for (Player player : Bukkit.getOnlinePlayers()) cleanShards(player);
        var config = getConfig();
        String worldName = config.getString("gate.world");
        var world = worldName == null ? null : Bukkit.getWorld(worldName);
        if (world != null) {
            anchor = new Location(world, config.getDouble("gate.x"), config.getDouble("gate.y"),
                config.getDouble("gate.z"), (float) config.getDouble("gate.yaw"), 0);
        }
        bunker = new BunkerMode(this);
        mafia = new MafiaMode(this);
        snowballs = new SnowballMode(this);
        hostPanel = new HostPanel(this);
        refreshMarkers();
        signs = new QuestSigns(this);
        markerRefresh = Bukkit.getScheduler().runTaskTimer(this, () -> {
            refreshMarkers();
            festival.refreshLobby();
            hostPanel.refresh();
        }, 10L, 10L);
    }

    @Override public void onDisable() {
        if (hostPanel != null) hostPanel.close();
        if (snowballs != null) snowballs.shutdown();
        if (mafia != null) mafia.shutdown();
        if (bunker != null) bunker.shutdown();
        if (festival != null) festival.shutdown();
        if (markerRefresh != null) markerRefresh.cancel();
        if (signs != null) signs.restore();
        markers.remove();
        clear();
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (hostPanel != null) hostPanel.observe();
        try { return runNy(sender,args); }
        finally { if (hostPanel != null) hostPanel.observe(); }
    }

    private boolean runNy(CommandSender sender,String[] args) {
        if (args.length == 0) return false;
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "tree" -> {
                if (args.length!=1) return false;
                if (control(sender)) cityEvents.startTree(sender);
                return true;
            }
            case "event" -> { return festival.control(sender, args); }
            case "bunker" -> { return bunker.control(sender,java.util.Arrays.copyOfRange(args,1,args.length)); }
            case "mafia" -> { return mafia.control(sender,java.util.Arrays.copyOfRange(args,1,args.length)); }
            case "snowballs" -> { return snowballs.control(sender,java.util.Arrays.copyOfRange(args,1,args.length)); }
            case "vote" -> {
                if (args.length != 2) return false;
                if (sender instanceof Player player) festival.vote(player, args[1]);
                else msg(sender, "Голосовать может только игрок.");
            }
            case "claim", "submit", "score", "join", "play" -> {
                if (args.length != 1) return false;
                if (!(sender instanceof Player player)) {
                    msg(sender, "Эта команда доступна игроку в мире.");
                    break;
                }
                switch (args[0].toLowerCase(Locale.ROOT)) {
                    case "claim" -> claim(player);
                    case "submit" -> submit(player);
                    case "score" -> {
                        if (round.phase() != GiftRound.Phase.IDLE || !festival.showScore(player)) {
                            msg(player, "Твой счёт: " + scores.getOrDefault(player.getUniqueId(), 0) + ".");
                        }
                    }
                    case "join" -> festival.join(player);
                    case "play" -> festival.play(player);
                }
            }
            case "setgate" -> {
                if (args.length > 2) return false;
                if (!control(sender)) break;
                if (festival.launchPending()) {
                    msg(sender,"Сначала отмени старт: /ny event cancel.");
                    break;
                }
                Player p = selectedPlayer(sender, args);
                if (p == null) { msg(sender, "Укажи ник игрока, который сейчас на сервере: ny setgate <ник>."); break; }
                Location base = p.getLocation();
                float yaw = Math.round(base.getYaw() / 90f) * 90f;
                base.setYaw(yaw);
                base.setPitch(0);
                base.add(base.getDirection().multiply(4));
                // Accept the anchor before replacing an existing scene.
                if (!base.getWorld().isChunkLoaded(base.getBlockX() >> 4, base.getBlockZ() >> 4)) {
                    msg(sender, "Подойди к площадке: нужный чанк ещё не загружен."); break;
                }
                clear();
                anchor = base;
                var c = getConfig();
                c.set("gate.world", base.getWorld().getName()); c.set("gate.x", base.getX());
                c.set("gate.y", base.getY()); c.set("gate.z", base.getZ()); c.set("gate.yaw", (double) yaw);
                saveConfig();
                createGate();
                refreshMarkers();
                msg(sender, "Ворота поставлены в четырёх блоках перед игроком, по ближайшей стороне света.");
            }
            case "setcache", "setdelivery" -> {
                if (args.length > 2) return false;
                if (!control(sender)) break;
                if (round.phase() != GiftRound.Phase.IDLE) {
                    msg(sender, "Чтобы перенести точку, сначала выполни /ny reset.");
                    break;
                }
                Player player = selectedPlayer(sender, args);
                if (player == null) {
                    msg(sender, "Укажи ник игрока, который сейчас на сервере.");
                    break;
                }
                boolean settingCache = args[0].equalsIgnoreCase("setcache");
                Location at = player.getLocation();
                String path = settingCache ? "cache." : "delivery.";
                var config = getConfig();
                config.set(path + "world", at.getWorld().getName());
                config.set(path + "x", at.getX());
                config.set(path + "y", at.getY());
                config.set(path + "z", at.getZ());
                saveConfig();
                refreshMarkers();
                msg(sender, (settingCache ? "Тайник" : "Точка сдачи") + " на позиции " + player.getName()
                    + " (" + at.getWorld().getName() + ", " + at.getBlockX() + ", "
                    + at.getBlockY() + ", " + at.getBlockZ() + ").");
            }
            case "start" -> {
                if (args.length != 1) return false;
                if (!control(sender)) break;
                if (snowballsBusy()) { msg(sender,"Сначала заверши Снежки."); break; }
                if (bunkerBusy() || mafiaBusy()) {
                    msg(sender,bunkerBusy() ? "Сначала заверши Бункер." : "Сначала заверши Мафию.");
                    break;
                }
                if (festival.busy() && !festival.paused()) {
                    msg(sender, "Перед раундом у ворот поставь фестиваль на паузу: /ny event lobby.");
                    break;
                }
                if (!ready(sender)) break;
                if (round.phase() != GiftRound.Phase.IDLE) {
                    msg(sender, "Для нового раунда сначала выполни /ny reset."); break;
                }
                cache = loadPoint("cache");
                delivery = loadPoint("delivery");
                if (cache == null || delivery == null) {
                    msg(sender, "Назначь тайник и сдачу в загруженных мирах: /ny setcache и /ny setdelivery.");
                    break;
                }
                round.start();
                host = sender;
                playOpening(audience(), () -> {
                    round.open();
                    for (Player p : audience()) {
                        title(p, "Раунд начался", "Найдите осколок подарка");
                        msg(p, riddle());
                        msg(p, "Загадку можно перечитать в книге у ворот. У сундука нажми ПКМ.");
                    }
                });
                msg(sender, "Сцена запущена.");
            }
            case "reset" -> {
                if (args.length != 1) return false;
                if (!control(sender)) break;
                if (festival.launchPending()) {
                    msg(sender,"Сначала отмени старт: /ny event cancel.");
                    break;
                }
                clear();
                if (!ready(sender)) {
                    msg(sender, "Раунд сброшен. Ворота появятся при следующем запуске.");
                    break;
                }
                for (Player p : audience()) p.clearTitle();
                createGate();
                msg(sender, "Ворота закрыты. Можно запускать снова.");
            }
            default -> { return false; }
        }
        return true;
    }

    private static Player selectedPlayer(CommandSender sender, String[] args) {
        return args.length == 2 ? Bukkit.getPlayerExact(args[1])
            : sender instanceof Player player ? player : null;
    }

    private static boolean control(CommandSender sender) {
        if (sender.hasPermission("newyeargate.control")) return true;
        msg(sender, "Эта команда доступна ведущему.");
        return false;
    }

    private Location loadPoint(String name) {
        var config = getConfig();
        String path = name + ".";
        String worldName = config.getString(path + "world");
        World world = worldName == null ? null : Bukkit.getWorld(worldName);
        return world == null ? null : new Location(world, config.getDouble(path + "x"),
            config.getDouble(path + "y"), config.getDouble(path + "z"));
    }


    void openHostPanel(Player player) { hostPanel.open(player); }


    HostPanelState.View hostView() {
        int ready=festival.readyCount();
        if (bunkerBusy()) {
            int queued=bunker.numberQueued();
            String blocked=queued>0 && !bunker.botPolicy().fits(queued)
                ? "Текущий состав с ботами должен быть от 3 до 15." : null;
            return miniView(HostPanelState.Mode.BUNKER,bunker.match()!=null,queued,ready,blocked);
        }
        if (mafiaBusy()) return miniView(HostPanelState.Mode.MAFIA,mafia.playing(),mafia.numberQueued(),ready,null);
        if (snowballsBusy()) return miniView(HostPanelState.Mode.SNOWBALLS,snowballs.playing(),snowballs.numberQueued(),ready,null);
        var phase = round.phase()==GiftRound.Phase.IDLE ? festival.panelPhase() : HostPanelState.Phase.QUEST;
        return new HostPanelState.View(phase,null,ready,0,null);
    }

    private static HostPanelState.View miniView(HostPanelState.Mode mode,boolean running,int queued,int ready,String blocked) {
        return new HostPanelState.View(running ? HostPanelState.Phase.MINI_MATCH : HostPanelState.Phase.MINI_QUEUE,mode,ready,queued,blocked);
    }

    boolean bunkerAllowed() { return !snowballsBusy() && !mafiaBusy() && round.phase() == GiftRound.Phase.IDLE && festival.canPlayBunker(); }
    boolean mafiaAllowed() { return !snowballsBusy() && !bunkerBusy() && round.phase() == GiftRound.Phase.IDLE && festival.canPlayBunker(); }
    boolean snowballsAllowed() {
        return !bunkerBusy() && !mafiaBusy() && round.phase()==GiftRound.Phase.IDLE && festival.canPlayBunker();
    }
    boolean snowballsBusy() { return snowballs!=null && snowballs.busy(); }
    boolean snowballsContains(Player player) { return snowballs!=null && snowballs.playing(player); }
    void openSnowballMenu(Player player) { snowballs.menu(player); }
    void resetSnowballs() { if (snowballs!=null) snowballs.reset(); }
    boolean mafiaBusy() { return mafia!=null && mafia.busy(); }
    boolean mafiaContains(Player player) { return mafia!=null && mafia.contains(player); }
    void openMafiaMenu(Player player) { mafia.menu(player); }
    boolean openMafiaRegistration(CommandSender sender) { return mafia.control(sender,new String[]{"open"}); }
    boolean bunkerBusy() { return bunker != null && bunker.busy(); }
    boolean bunkerContains(Player player) { return bunker != null && bunker.contains(player.getUniqueId()); }
    boolean festivalPaused() { return festival.paused(); }
    Location bunkerPoint(String path) { return loadPoint(path); }
    void openBunkerMenu(Player player) { bunker.openMenu(player); }
    boolean openBunkerRegistration(CommandSender sender) { return bunker.control(sender,new String[]{"open"}); }

    private static boolean near(Player player, Location point) {
        return point.isWorldLoaded() && player.getWorld().equals(point.getWorld())
            && player.getLocation().distanceSquared(point) <= 9;
    }

    private void refreshMarkers() {
        Location hint = loadPoint("quest.hint");
        if (hint == null && anchor != null && anchor.isWorldLoaded()) {
            Vector3f offset = new Quaternionf().rotateY((float) Math.toRadians(-anchor.getYaw()))
                .transform(new Vector3f(3, 0, -4));
            hint = anchor.clone().add(offset.x(), offset.y(), offset.z());
            hint.setYaw(0);
        }
        markers.configure(InteractiveMarkers.Point.HINT, hint);
        boolean searching = round.phase() == GiftRound.Phase.SEARCHING;
        markers.configure(InteractiveMarkers.Point.CACHE, searching ? cache : null);
        markers.configure(InteractiveMarkers.Point.DELIVERY, delivery != null ? delivery : loadPoint("delivery"));
        markers.refresh();
        if (searching) revealCache();
    }

    private void revealCache() {
        if (cache == null || !cache.isWorldLoaded()) return;
        for (Player player : cache.getWorld().getPlayers()) {
            boolean close = player.getGameMode() != GameMode.SPECTATOR
                && player.getLocation().distanceSquared(cache) <= CACHE_REVEAL_RADIUS * CACHE_REVEAL_RADIUS;
            markers.showCache(this, player, close);
            if (!close) continue;
            Location crystal = cache.clone().add(0, 0.9, 0);
            player.spawnParticle(Particle.END_ROD, crystal, 2, 0.23, 0.17, 0.23, 0.01);
            if (cacheChimes.add(player.getUniqueId())) {
                player.playSound(crystal, Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.BLOCKS, 0.4f, 1.15f);
            }
        }
    }

    boolean searchingForGift() { return round.phase() == GiftRound.Phase.SEARCHING; }

    Location marketHintTarget() {
        return searchingForGift() && originalCache() ? cache : null;
    }

    UUID giftRoundId() { return round.id(); }

    private boolean originalCache() {
        return cache != null && cache.getX() == 1628.5 && cache.getY() == 66 && cache.getZ() == -1607.5;
    }

    private String riddle() {
        String custom = getConfig().getString("quest.riddle");
        if (originalCache() && (custom == null || custom.equals(MAP_RIDDLE))) return SEARCH_RIDDLE;
        if (custom != null) return custom;
        return "Найди спрятанный подарочный сундук. Осмотри укрытия: вблизи появится огонёк.";
    }


    private void readHint(Player player) {
        if (round.phase() == GiftRound.Phase.IDLE || round.phase() == GiftRound.Phase.OPENING
            || round.phase() == GiftRound.Phase.COMPLETE) {
            msg(player, "Загадка откроется после подъёма ворот в новом раунде.");
            return;
        }
        player.openBook(Book.book(Component.text("Зимняя загадка"), Component.text("Хранитель ворот"),
            Component.text(riddle())));
    }

    private void claim(Player player) {
        if (round.phase() != GiftRound.Phase.SEARCHING) {
            msg(player, round.phase() == GiftRound.Phase.CARRYING
                ? "Осколок в этом раунде уже забрали." : "Тайник сейчас закрыт.");
            return;
        }
        if (!near(player, cache)) {
            msg(player, "Подойди к тайнику на расстояние до трёх блоков.");
            return;
        }
        var inventory = player.getInventory();
        int slot = inventory.firstEmpty();
        if (slot < 0) {
            msg(player, "Освободи одно место в инвентаре и снова нажми на сундук.");
            return;
        }
        ItemStack shard = new ItemStack(Material.AMETHYST_SHARD);
        shard.editMeta(meta -> {
            meta.displayName(Component.text("Осколок подарка", NamedTextColor.LIGHT_PURPLE));
            meta.getPersistentDataContainer().set(shardKey, PersistentDataType.STRING, round.id().toString());
        });
        if (!round.claim(player.getUniqueId())) return;
        markers.configure(InteractiveMarkers.Point.CACHE, null);
        inventory.setItem(slot, shard);
        msg(player, getConfig().getString("quest.deliveryHint",
            "Осколок у тебя. Нажми ПКМ по золотой стойке сдачи."));
        player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, SoundCategory.BLOCKS, 0.8f, 1f);
    }

    private void submit(Player player) {
        if (round.phase() != GiftRound.Phase.CARRYING) {
            msg(player, round.phase() == GiftRound.Phase.COMPLETE
                ? "Раунд завершён. Жди нового запуска." : "Сначала нужно забрать осколок из тайника.");
            return;
        }
        if (!near(player, delivery)) {
            msg(player, "Подойди к точке сдачи на расстояние до трёх блоков.");
            return;
        }
        UUID playerId = player.getUniqueId();
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (!round.submit(playerId, shardId(item))) continue;
            int score = scores.merge(playerId, 1, Integer::sum);
            festival.recordCache(playerId);
            for (Player online : Bukkit.getOnlinePlayers()) cleanShards(online);
            msg(player, "Осколок сдан. +1 очко. Твой счёт: " + score + ".");
            title(player, "+1 очко", "Твой счёт: " + score);
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.8f, 1f);
            if (host != player) msg(host, player.getName() + " сдал осколок. Счёт игрока: " + score + ".");
            msg(host, "Раунд завершён. Для повтора выполни /ny reset, затем /ny start.");
            return;
        }
        msg(player, "У тебя нет осколка этого раунда.");
    }

    private String shardId(ItemStack item) {
        return item == null || item.getType() != Material.AMETHYST_SHARD || !item.hasItemMeta()
            ? null : item.getItemMeta().getPersistentDataContainer().get(shardKey, PersistentDataType.STRING);
    }

    private boolean isShard(ItemStack item) { return shardId(item) != null; }

    private void cleanShards(Player player) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            String token = shardId(inventory.getItem(slot));
            if (token != null && !round.accepts(player.getUniqueId(), token)) inventory.clear(slot);
        }
        if (isShard(player.getItemOnCursor())) player.setItemOnCursor(null);
    }

    @EventHandler public void onJoin(PlayerJoinEvent event) { cleanShards(event.getPlayer()); }
    @EventHandler public void onQuit(PlayerQuitEvent event) { clicks.forget(event.getPlayer().getUniqueId()); }

    @EventHandler public void onDrop(PlayerDropItemEvent event) {
        if (isShard(event.getItemDrop().getItemStack())) event.setCancelled(true);
    }

    @EventHandler public void onSwap(PlayerSwapHandItemsEvent event) {
        if (isShard(event.getMainHandItem()) || isShard(event.getOffHandItem())) event.setCancelled(true);
    }

    @EventHandler public void onInteract(PlayerInteractEvent event) {
        if (isShard(event.getItem())) event.setCancelled(true);
    }

    @EventHandler public void onInteractEntity(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        InteractiveMarkers.Point point = markers.identify(event.getRightClicked());
        if (point == null) {
            if (isShard(player.getInventory().getItem(event.getHand()))) event.setCancelled(true);
            return;
        }
        event.setCancelled(true);
        if (!clicks.accept(player.getUniqueId(), event.getHand() == EquipmentSlot.HAND, Bukkit.getCurrentTick())) return;
        switch (point) {
            case HINT -> {
                if (near(player, event.getRightClicked().getLocation())) readHint(player);
                else msg(player, "Подойди ближе к книге загадок.");
            }
            case CACHE -> claim(player);
            case DELIVERY -> submit(player);
        }
    }

    @EventHandler public void onInteractAtEntity(PlayerInteractAtEntityEvent event) {
        onInteractEntity(event);
    }

    @EventHandler public void onInventoryClick(InventoryClickEvent event) {
        if (isShard(event.getCurrentItem()) || isShard(event.getCursor())
            || (event.getHotbarButton() >= 0
                && isShard(event.getWhoClicked().getInventory().getItem(event.getHotbarButton())))) {
            event.setCancelled(true);
        }
    }

    @EventHandler public void onInventoryDrag(InventoryDragEvent event) {
        if (isShard(event.getOldCursor())) event.setCancelled(true);
    }

    @EventHandler public void onDeath(PlayerDeathEvent event) {
        event.getDrops().removeIf(item -> {
            String token = shardId(item);
            if (token == null) return false;
            if (!event.getKeepInventory() && round.accepts(event.getEntity().getUniqueId(), token)) {
                event.getItemsToKeep().add(item);
            }
            return true;
        });
    }

    private boolean ready(CommandSender sender) {
        if (anchor == null || !anchor.isWorldLoaded()) {
            msg(sender, "Сначала поставь ворота: ny setgate <ник>.");
            return false;
        }
        if (!anchor.getWorld().isChunkLoaded(anchor.getBlockX() >> 4, anchor.getBlockZ() >> 4)) {
            msg(sender, "Подойди к воротам: площадка не загружена.");
            return false;
        }
        return true;
    }

    boolean canStageFestival(CommandSender sender, Location view) {
        if (round.phase() != GiftRound.Phase.IDLE) {
            msg(sender,"Сначала сбрось квест: /ny reset.");
            return false;
        }
        if (anchor == null || !anchor.isWorldLoaded() || view == null || !view.isWorldLoaded()
            || !anchor.getWorld().equals(view.getWorld()) || view.distanceSquared(anchor) > RADIUS_SQUARED) {
            msg(sender,"Проверь ворота и точку festival.winterLobby.view рядом с ними.");
            return false;
        }
        return true;
    }

    boolean openFestivalGate(CommandSender sender, Location view, Collection<Player> guests, Runnable complete) {
        if (festivalOpening || !canStageFestival(sender,view)) return false;
        World world = anchor.getWorld();
        int x = anchor.getBlockX() >> 4, z = anchor.getBlockZ() >> 4;
        if (!world.isChunkLoaded(x,z) && !world.loadChunk(x,z,false)) {
            msg(sender,"Чанк ворот недоступен.");
            return false;
        }
        if (world.addPluginChunkTicket(x,z,this)) festivalTicket=anchor.clone();
        festivalOpening=true;
        playOpening(guests,() -> {
            festivalOpening=false;
            releaseFestivalTicket();
            complete.run();
        });
        return true;
    }

    void cancelFestivalOpening() {
        if (!festivalOpening) return;
        festivalOpening=false;
        cancelCues();
        removeGate();
        if (anchor != null && anchor.isWorldLoaded()
            && anchor.getWorld().isChunkLoaded(anchor.getBlockX() >> 4,anchor.getBlockZ() >> 4)) createGate();
        releaseFestivalTicket();
    }

    private void releaseFestivalTicket() {
        Location ticket=festivalTicket;
        festivalTicket=null;
        if (ticket != null && ticket.isWorldLoaded()) {
            ticket.getWorld().removePluginChunkTicket(ticket.getBlockX() >> 4,ticket.getBlockZ() >> 4,this);
        }
    }

    private void playOpening(Collection<Player> viewers, Runnable complete) {
        cancelCues();
        removeGate();
        createGate();
        for (Player player : viewers) {
            FestivalVoice.GATE.play(player);
            title(player,"Ворота открываются","Новогодний ивент");
        }
        for (int tick : new int[]{12,24,36,48}) {
            cues.add(Bukkit.getScheduler().runTaskLater(this,() -> {
                for (Player player : viewers) if (player.isOnline())
                    player.playSound(anchor,Sound.BLOCK_PISTON_EXTEND,0.55f,0.75f+tick/100f);
            },tick));
        }
        if (anchor.getWorld().getSeed()==20270101L && anchor.getBlockX()==1680 && anchor.getBlockZ()==-1702) {
            for (int i=0;i<11;i++) {
                int row=i;
                cues.add(Bukkit.getScheduler().runTaskLater(this,() -> glowRow(row),50L+5L*i));
            }
        }
        cues.add(Bukkit.getScheduler().runTaskLater(this,() -> {
            if (gate != null && gate.isValid()) {
                gate.setInterpolationDelay(0);
                gate.setInterpolationDuration(LIFT_TICKS);
                gate.setTransformation(transform(3.2f));
            }
        },20L));
        cues.add(Bukkit.getScheduler().runTaskLater(this,() -> {
            clearFlashes();
            cues.clear();
            complete.run();
        },120L));
    }

    private void clear() {
        cancelCues();
        removeGate();
        round.reset();
        cacheChimes.clear();
        markers.configure(InteractiveMarkers.Point.CACHE, null);
        clicks.clear();
        cache = null;
        delivery = null;
        host = null;
        for (Player player : Bukkit.getOnlinePlayers()) cleanShards(player);
    }

    private void glowRow(int row) {
        clearFlashes();
        int z=-1695+10*row;
        World world=anchor.getWorld();
        for (int x : new int[]{1678,1682}) {
            for (int y=66;y<=76;y++) {
                if (world.getBlockAt(x,y,z).getType()!=Material.SHROOMLIGHT) continue;
                Location center=new Location(world,x+0.5,y+0.5,z+0.5);
                flashes.add(world.spawn(center,BlockDisplay.class,light -> {
                    light.setPersistent(false);
                    light.setBlock(Material.OCHRE_FROGLIGHT.createBlockData());
                    light.setBrightness(new Display.Brightness(15,15));
                    light.setTransformation(new Transformation(new Vector3f(-0.58f),new Quaternionf(),
                        new Vector3f(1.16f),new Quaternionf()));
                }));
                world.spawnParticle(Particle.END_ROD,center,6,0.42,0.36,0.42,0.015,null,true);
                break;
            }
        }
    }

    private void clearFlashes() {
        flashes.forEach(Entity::remove);
        flashes.clear();
    }

    private void cancelCues() {
        clearFlashes();
        for (BukkitTask cue : cues) cue.cancel();
        cues.clear();
    }

    private void removeGate() {
        if (gate != null) gate.remove();
        gate = null;
    }

    private void createGate() {
        Location at = anchor.clone();
        at.setYaw(0); at.setPitch(0);
        BlockData iron = Material.IRON_BLOCK.createBlockData();
        gate = at.getWorld().spawn(at, BlockDisplay.class, display -> {
            display.setPersistent(false);
            display.setBlock(iron);
            display.setTransformation(transform(0f));
        });
    }

    private Transformation transform(float lift) {
        Quaternionf rotation = new Quaternionf().rotateY((float) Math.toRadians(-anchor.getYaw()));
        Vector3f corner = rotation.transform(new Vector3f(-1.5f, lift, -0.125f));
        return new Transformation(corner, rotation, new Vector3f(3f, 3f, 0.25f), new Quaternionf());
    }

    private List<Player> audience() {
        if (!anchor.isWorldLoaded()) return List.of();
        return anchor.getWorld().getPlayers().stream()
            .filter(p -> p.getLocation().distanceSquared(anchor) <= RADIUS_SQUARED).toList();
    }

    private static void title(Player p, String main, String sub) {
        p.showTitle(Title.title(Component.text(main, NamedTextColor.GOLD),
            Component.text(sub, NamedTextColor.WHITE),
            Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(1650), Duration.ofMillis(250))));
    }

    private static void msg(CommandSender sender, String text) { sender.sendMessage(Component.text(text)); }
}

