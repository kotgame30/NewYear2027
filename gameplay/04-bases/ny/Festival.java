package ny;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Tameable;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.LingeringPotionSplashEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.*;
import org.bukkit.event.inventory.*;
import org.bukkit.scheduler.BukkitTask;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import java.time.Duration;

final class Festival implements Listener {
    private record Site(String name,double x,double y,double z) {}
    private static final List<Site> SITES=List.of(
        new Site("Брусничная опушка 1",1522.5,66.0,-1708.5),
        new Site("Брусничная опушка 2",1552.5,76.0,-1730.5),
        new Site("Брусничная опушка 3",1584.5,77.0,-1701.5),
        new Site("Сосновый яр 1",1774.5,69.0,-1714.5),
        new Site("Сосновый яр 2",1815.5,80.0,-1725.5),
        new Site("Сосновый яр 3",1843.5,93.0,-1699.5),
        new Site("Лисья слобода 1",1503.5,80.0,-1619.5),
        new Site("Лисья слобода 2",1501.5,94.0,-1561.5),
        new Site("Лисья слобода 3",1522.5,96.0,-1532.5),
        new Site("Звёздный бор 1",1529.5,77.0,-1442.5),
        new Site("Звёздный бор 2",1541.5,74.0,-1419.5),
        new Site("Звёздный бор 3",1585.5,89.0,-1436.5),
        new Site("Колокольный край 1",1780.5,86.0,-1453.5),
        new Site("Колокольный край 2",1810.5,92.0,-1438.5),
        new Site("Колокольный край 3",1826.5,82.0,-1483.5)
    );
    private final Map<UUID,Location> reserved=new HashMap<>();
    private int generation;
    private UUID solo;
    private static final class Homes implements InventoryHolder {
        final UUID id;
        final int generation;
        final Inventory inventory;
        Homes(UUID id,int generation){
            this.id=id;
            this.generation=generation;
            inventory=Bukkit.createInventory(this,27,WinterUi.title("Базы · одно место"));
        }
        public Inventory getInventory(){return inventory;}
    }
    private Location site(int i){
        Location shop=point("shop");
        if(shop==null || shop.getWorld().getSeed()!=20270101L)return null;
        Site s=SITES.get(i);
        return new Location(shop.getWorld(),s.x,s.y,s.z);
    }
    private boolean nearby(Location a,Location b){
        return a!=null && b!=null && a.getWorld().equals(b.getWorld()) && a.distanceSquared(b)<16;
    }
    private boolean occupied(Location at){
        return reserved.values().stream().anyMatch(loc->nearby(at,loc))
            || keys("bases").stream().anyMatch(key->nearby(at,point("bases."+key)));
    }
    private Location home(UUID id){
        if(game.running())return bases.get(id);
        Location fixed=point("bases."+id);
        return fixed!=null?fixed:reserved.get(id);
    }
    private String direction(Player p,Location at){
        if(at==null || !p.getWorld().equals(at.getWorld()))return "";
        Location from=p.getLocation();
        double x=at.getX()-from.getX(),z=at.getZ()-from.getZ();
        int angle=Math.floorMod((int)Math.round(Math.atan2(x,-z)*4/Math.PI),8);
        return "Дом "+new String[]{"С","СВ","В","ЮВ","Ю","ЮЗ","З","СЗ"}[angle]+" "+Math.round(from.distance(at))+" м";
    }
    private boolean steward(Inventory inv){
        InventoryHolder h=inv.getHolder(false);
        return h!=null && h.getClass().getEnclosingClass()==FestivalLobby.class;
    }
    @EventHandler public void homeButton(InventoryOpenEvent e){
        if(!steward(e.getInventory()) || !(e.getPlayer() instanceof Player p))return;
        Location target=home(p.getUniqueId());
        e.getInventory().setItem(12,WinterUi.card(Material.SPRUCE_DOOR,"Моя база",
            target!=null?direction(p,target):"Выбери одно место до старта.",
            "ПКМ дома · +2 монеты один раз.","В рейде Shift + ПКМ · щит на одну кражу."));
    }
    private void drawHomes(Homes menu){
        Location target=home(menu.id);
        Location center=point("raid");
        int radius=plugin.getConfig().getInt("festival.raid.radius");
        for(int i=0;i<SITES.size();i++){
            Location at=site(i);
            boolean mine=nearby(target,at);
            boolean locked=at==null || occupied(at);
            boolean risk=at!=null && center!=null && center.getWorld().equals(at.getWorld()) && at.distance(center)<=radius;
            menu.inventory.setItem(i,WinterUi.card(mine?Material.EMERALD:locked?Material.BARRIER:risk?Material.RED_BANNER:Material.SPRUCE_SAPLING,
                SITES.get(i).name,mine?"Твоя база":locked?"Занято":target!=null?"У тебя уже есть база":"Свободно · выбрать до сброса",
                risk?"Рейд · риск потери 1 монеты":"Вне рейда", "Припасы · +2 монеты за матч"));
        }
        menu.inventory.setItem(22,WinterUi.card(Material.ARROW,"Закрыть","Вернись к Распорядителю и нажми «Готов»."));
    }
    @EventHandler public void homesDrag(InventoryDragEvent e){
        if(e.getView().getTopInventory().getHolder(false) instanceof Homes)e.setCancelled(true);
    }
    @EventHandler public void homesClick(InventoryClickEvent e){
        Inventory inv=e.getView().getTopInventory();
        boolean entry=steward(inv) && e.getRawSlot()==12;
        if(!entry && !(inv.getHolder(false) instanceof Homes))return;
        e.setCancelled(true);
        if(!(e.getWhoClicked() instanceof Player p) || e.getClick()!=ClickType.LEFT && e.getClick()!=ClickType.RIGHT)return;
        UUID id=p.getUniqueId();
        int slot=e.getRawSlot();
        Bukkit.getScheduler().runTask(plugin,()->{
            if(!p.isOnline() || p.getOpenInventory().getTopInventory().getHolder(false)!=inv.getHolder(false) || p.getGameMode()==GameMode.SPECTATOR
                || !matches(p,point("winterLobby.npc"),null))return;
            if(!acceptReady() || site(0)==null){say(p,"Выбор доступен до старта на зимней карте. "+direction(p,home(id)));return;}
            if(entry){
                Homes menu=new Homes(id,generation);
                drawHomes(menu);
                p.openInventory(menu.inventory);
                return;
            }
            Homes menu=(Homes)inv.getHolder(false);
            if(!id.equals(menu.id) || generation!=menu.generation || slot==22){p.closeInventory();return;}
            if(slot<0 || slot>=SITES.size())return;
            Location at=site(slot);
            if(home(id)!=null)say(p,"У тебя уже есть база. "+direction(p,home(id)));
            else if(occupied(at))say(p,"Место занято. Выбери другое.");
            else{
                reserved.put(id,at);
                WinterUi.confirm(p);
                say(p,"База выбрана · "+SITES.get(slot).name+". "+direction(p,at)+". Отметь готовность у Распорядителя.");
            }
            drawHomes(menu);
        });
    }
    private static final int RAID_WARNING_SECONDS = 10;
    private static final Pattern POINT_ID = Pattern.compile("[a-z0-9_-]{1,24}");
    private final GatePlugin plugin;
    private final BooleanSupplier giftActive;
    private final FestivalGame game = new FestivalGame();
    private final Random random = new Random();
    private final Map<String, Location> lucky = new TreeMap<>();
    private final Map<UUID, Location> bases = new HashMap<>();
    private final InteractiveMarkers baseMarkers = new InteractiveMarkers();
    private final QuestClickGuard baseClicks = new QuestClickGuard();
    private Location shop;
    private Location raidCenter;
    private final FestivalZones zones = new FestivalZones();
    private int raidRadius;
    private BukkitTask clock;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private int duration;
    private FestivalScale scale = FestivalScale.FULL;
    private List<String> routeInfo = List.of();
    private boolean lobby;
    private SocialGame social;
    private final FestivalEffects effects;
    private final FestivalFinale finale;
    private final FestivalMarket market;
    private final FestivalEvents events;
    private final FestivalLobby winterLobby;
    private Launch launch;

    private static final class Launch {
        final CommandSender host;
        final Set<UUID> guests;
        final int duration;
        final FestivalScale scale;
        int remaining = 5;
        boolean atGate;
        BukkitTask task;

        Launch(CommandSender host, Set<UUID> guests, int duration,FestivalScale scale) {
            this.host = host;
            this.guests = guests;
            this.duration = duration;
            this.scale = scale;
        }
    }

    Festival(GatePlugin plugin, BooleanSupplier giftActive) {
        this.plugin = plugin;
        this.giftActive = giftActive;
        effects = new FestivalEffects(plugin);
        finale = new FestivalFinale(plugin,this::mayReturnFromFinale);
        events = new FestivalEvents(plugin,game,this::mainOpen,this::enrollVisitor,this::announce,this::inRaid);
        market = new FestivalMarket(plugin,game,this::mainOpen,this::enrollVisitor,
            this::questMarket, this::hintRound, this::raidBase);
        winterLobby = new FestivalLobby(plugin,point("winterLobby.npc"),this::acceptReady,this::lobbyStatus,
            this::raidStatus,finale::hasResult,this::routeInfo);
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    HostPanelState.Phase panelPhase() {
        if (launchPending()) return HostPanelState.Phase.COUNTDOWN;
        if (finale.ceremony()) return HostPanelState.Phase.CEREMONY;
        if (social!=null) return HostPanelState.Phase.LEGACY;
        if (game.running()) return lobby ? HostPanelState.Phase.PAUSED : HostPanelState.Phase.RUNNING;
        return finale.hasResult() ? HostPanelState.Phase.RESULTS : HostPanelState.Phase.LOBBY;
    }

    int readyCount() { return winterLobby.readyGuests().size(); }
    boolean busy() { return clock != null || launchPending(); }
    boolean launchPending() { return launch != null; }
    boolean canPlayBunker() { return !finale.ceremony() && !launchPending() && social == null && (!game.running() || lobby); }
    boolean paused() { return lobby && game.running(); }
    void refreshLobby() { winterLobby.refresh(); finale.refresh(); }
    void recordCache(UUID id) { if (paused()) game.recordCache(id); }
    private boolean mainOpen() { return clock != null && game.running() && !lobby && social == null; }
    private boolean questMarket() { return paused() && plugin.searchingForGift(); }

    private UUID hintRound(Player player) {
        if (!questMarket()) return null;
        Location target = plugin.marketHintTarget();
        return target != null && target.isWorldLoaded() && target.getWorld().equals(player.getWorld()) && !inRaid(target)
            ? plugin.giftRoundId() : null;
    }

    private boolean raidBase(UUID owner) {
        Location base = bases.get(owner);
        return mainOpen() && base != null && inRaid(base) && !(solo!=null && (game.raidWarning()>0 || raidOpen()));
    }

    private boolean mayReturnFromFinale() {
        return !game.running() && !launchPending() && social == null && !giftActive.getAsBoolean()
            && !plugin.bunkerBusy() && !plugin.mafiaBusy() && !plugin.snowballsBusy();
    }

    private List<String> routeInfo() {
        if (game.running()) {
            var lines=new ArrayList<>(routeInfo);
            lines.add(1,events.phaseLine());
            lines.add(2,new MatchPhases(duration).at(game.remaining()).instruction);
            var leader=game.ranking().stream().findFirst();
            leader.ifPresent(g->lines.add("Лидер: "+g.name()+" ("+g.points()+")"));
            return lines;
        }
        if(launchPending())return routeInfo;
        int ready = winterLobby.readyGuests().size();
        FestivalScale preview = FestivalScale.forReady(ready);
        return List.of("Если запустить сейчас · "+preview.label+" · "+preview.seconds+" с",
            "Готовых гостей: "+ready,preview.districts);
    }

    private boolean acceptReady() {
        return !finale.ceremony() && !launchPending() && !plugin.snowballsBusy() && !plugin.bunkerBusy() && !plugin.mafiaBusy() && !giftActive.getAsBoolean() && !game.running() && social == null;
    }

    private String lobbyStatus() {
        if (finale.ceremony()) return "Идёт финал у ёлки";
        if (launchPending()) return "Старт уже идёт";
        if (plugin.snowballsBusy()) return "Идут Снежки";
        if (plugin.bunkerBusy()) return "Идёт запись или матч Бункера";
        if (plugin.mafiaBusy()) return "Идёт запись или матч Мафии";
        if (giftActive.getAsBoolean()) return "Идёт квест у ворот";
        if (social != null) return "Идёт мини-игра";
        return lobby ? "Фестиваль на паузе" : "Фестиваль идёт";
    }

    void shutdown() {
        cancelLaunch(false);
        reset();
        winterLobby.remove();
    }

    void reset() {
        reserved.clear(); generation++; solo=null;
        events.reset();
        finale.clear();
        cancelLaunch(true);
        stopClock();
        effects.cancel();
        clearMarket();
        for (Player player : Bukkit.getOnlinePlayers()) hideBar(player);
        game.reset();
        lucky.clear();
        bases.clear();
        shop = null;
        raidCenter = null;
        social = null;
        lobby = false;
        winterLobby.forgetReady();
    }

    boolean control(CommandSender sender, String[] args) {
        if (!sender.hasPermission("newyeargate.control")) {
            say(sender, "Эта команда доступна ведущему.");
            return true;
        }
        if (args.length < 2) return false;
        String action = args[1].toLowerCase(Locale.ROOT);
        if (plugin.snowballsBusy()) {
            if (action.equals("reset") && args.length==2) plugin.resetSnowballs();
            else { say(sender,"Сначала заверши Снежки: /ny snowballs cancel."); return true; }
        }
        if (action.equals("mode") && args.length == 3 && args[2].equalsIgnoreCase("bunker"))
            return plugin.openBunkerRegistration(sender);
        if (action.equals("mode") && args.length == 3 && args[2].equalsIgnoreCase("mafia"))
            return plugin.openMafiaRegistration(sender);
        if (plugin.mafiaBusy()) {
            say(sender,"Сначала заверши Мафию: /ny mafia cancel или дождись итогов.");
            return true;
        }
        if (plugin.bunkerBusy()) {
            say(sender,"Сначала заверши Бункер: /ny bunker cancel или дождись итогов.");
            return true;
        }
        if (action.equals("reset") && args.length == 2) {
            reset();
            say(sender, "Фестиваль сброшен.");
            return true;
        }
        if (action.equals("cancel") && args.length == 2) {
            if (launchPending()) {
                cancelLaunch(true);
                say(sender,"Старт отменён.");
            } else say(sender,"Активного отсчёта или открытия ворот нет.");
            return true;
        }
        if (action.equals("launch") && args.length <= 3) return launch(sender,args);
        if (launchPending()) {
            say(sender,"Старт уже идёт. Чтобы отменить, введи /ny event cancel.");
            return true;
        }
        if (action.equals("sound") && args.length == 3) return effects.control(sender, args[2]);
        if (action.equals("lobby") && args.length == 2) return openLobby(sender);
        if (action.equals("mode") && args.length == 3) return openSocial(sender, args[2]);
        if (action.equals("next") && args.length == 2) return advanceSocial(sender);
        if (action.equals("start") && args.length <= 3) {
            int seconds = args.length == 3 ? boundedNumber(args[2], 30, 1800) : 300;
            if (seconds == 0) {
                say(sender, "Продолжительность фестиваля: 30–1800 секунд.");
                return true;
            }
            if (giftActive.getAsBoolean() || social != null || busy() && !lobby) {
                say(sender, "Сначала закончи текущую сцену или вернись в лобби.");
            } else if (lobby && game.running()) {
                lobby = false;
                returnGuests(onlineGuests(),sender);
                refreshMarket();
                events.refresh();
                winterLobby.updateMenus();
                announce("Фестиваль продолжается. /ny play — действие у точки.");
                say(sender, "Фестиваль продолжен.");
            } else if (load(FestivalScale.FULL,seconds)) {
                if (!busy()) game.reset();
                startMain(sender,seconds,FestivalScale.FULL,List.of());
            } else {
                say(sender, "Для фестиваля нужны магазин и хотя бы один лаки-блок в загруженных мирах.");
            }
            return true;
        }
        if (action.equals("end") && args.length == 2) {
            if (busy()) finish();
            else say(sender, "Фестиваль сейчас закрыт.");
            return true;
        }
        if (action.equals("raid") && args.length == 3) return raidControl(sender, args[2]);
        if (action.equals("scenario")) return scenario(sender,args);
        if (action.equals("setraid") && (args.length == 3 || args.length == 4)) {
            if (busy()) {
                say(sender, "Зону рейда можно изменить после завершения фестиваля.");
                return true;
            }
            int radius = boundedNumber(args[2], 4, 64);
            Player selected = args.length == 4 ? Bukkit.getPlayerExact(args[3])
                : sender instanceof Player player ? player : null;
            if (radius == 0 || selected == null) {
                say(sender, "Укажи радиус 4–64 блока и позицию игрока онлайн.");
                return true;
            }
            savePoint("raid", selected.getLocation());
            plugin.getConfig().set("festival.raid.radius", radius);
            plugin.saveConfig();
            say(sender, "Зона рейда сохранена. Открывается только по команде ведущего.");
            return true;
        }
        if (!Set.of("setshop", "setlucky", "setbase", "setlobby", "remove").contains(action)) return false;
        if (busy()) {
            say(sender, "Настройки площадки меняются после /ny event reset.");
            return true;
        }
        if (action.equals("remove") && args.length == 4) {
            return remove(sender, args[2], args[3]);
        }
        int targetIndex = action.equals("setlucky") ? 3 : 2;
        if (args.length < targetIndex || args.length > targetIndex + 1) return false;
        String id = action.equals("setlucky") ? args[2].toLowerCase(Locale.ROOT) : "";
        if (action.equals("setlucky") && !POINT_ID.matcher(id).matches()) {
            say(sender, "Имя лаки-блока: 1–24 символа a–z, 0–9, _ или -.");
            return true;
        }
        Player selected = args.length == targetIndex + 1 ? Bukkit.getPlayerExact(args[targetIndex])
            : sender instanceof Player player ? player : null;
        if (selected == null) {
            say(sender, "Укажи ник игрока онлайн.");
            return true;
        }
        String path = switch (action) {
            case "setshop" -> "shop";
            case "setlobby" -> "lobby";
            case "setlucky" -> "lucky." + id;
            default -> "bases." + selected.getUniqueId();
        };
        Location at = selected.getLocation();
        if(action.equals("setbase") && reserved.entrySet().stream().anyMatch(e->!e.getKey().equals(selected.getUniqueId()) && nearby(at,e.getValue()))){
            say(sender,"Место занято гостем. Сначала сбрось выбор.");return true;
        }
        if(action.equals("setbase"))reserved.remove(selected.getUniqueId());
        savePoint(path, at);
        say(sender, "Точка сохранена: " + path + ".");
        if (action.equals("setbase")) say(selected, "На твоей позиции назначена секретная база.");
        return true;
    }

    private boolean launch(CommandSender sender, String[] args) {
        int requested = args.length == 3 ? boundedNumber(args[2],30,1800) : -1;
        if (requested == 0) {
            say(sender,"Продолжительность фестиваля: 30–1800 секунд.");
            return true;
        }
        if (launchPending()) {
            say(sender,"Старт уже идёт. Чтобы отменить, введи /ny event cancel.");
            return true;
        }
        if (game.running() || social != null || giftActive.getAsBoolean()) {
            say(sender,"Сначала заверши фестиваль или мини-игру либо сбрось квест. Для продолжения после паузы: /ny event start.");
            return true;
        }
        Location view = point("winterLobby.view");
        if (!plugin.canStageFestival(sender,view)) return true;
        Set<UUID> guests = winterLobby.readyGuests();
        Location npc = point("winterLobby.npc");
        Location target = point("winterLobby.return");
        if (npc == null || target == null || !npc.getWorld().equals(view.getWorld())
            || !target.getWorld().equals(npc.getWorld())) {
            say(sender,"Проверь, что распорядитель, возврат и просмотр ворот настроены в одном мире.");
            return true;
        }
        if (guests.isEmpty()) {
            say(sender,"Нужен хотя бы один гость, отметивший готовность у распорядителя.");
            return true;
        }
        if (FestivalLobby.safeSpots(target).isEmpty() || FestivalLobby.safeSpots(view).isEmpty()) {
            say(sender,"Проверь безопасные площадки возврата и просмотра ворот.");
            return true;
        }
        FestivalScale chosen = FestivalScale.forReady(guests.size());
        int seconds = requested<0 ? chosen.seconds : requested;
        if (!load(chosen,seconds)) {
            say(sender,"Для фестиваля нужны магазин и хотя бы один лаки-блок в загруженных мирах.");
            return true;
        }
        Launch next = new Launch(sender,guests,seconds,chosen);
        launch = next;
        for (Player guest : players(guests)) winterLobby.closeMenu(guest);
        winterLobby.updateMenus();
        count(next);
        next.task = Bukkit.getScheduler().runTaskTimer(plugin,() -> {
            if (--next.remaining > 0) count(next);
            else stage(next,view);
        },20L,20L);
        say(sender,"Отсчёт запущен: 5 секунд. Готовых гостей: " + guests.size() + ".");
        return true;
    }

    private void count(Launch next) {
        for (Player guest : players(next.guests)) {
            guest.showTitle(Title.title(Component.text(next.remaining,NamedTextColor.AQUA),
                Component.text("До открытия ворот"),Title.Times.times(Duration.ZERO,Duration.ofMillis(850),Duration.ofMillis(100))));
        }
    }

    private void stage(Launch next, Location view) {
        next.task.cancel();
        next.task = null;
        List<Player> guests = movePlayers(players(next.guests),FestivalLobby.safeSpots(view));
        next.guests.clear();
        for (Player player : guests) next.guests.add(player.getUniqueId());
        next.atGate = !guests.isEmpty();
        if (guests.isEmpty() || !plugin.openFestivalGate(next.host,view,guests,() -> {
            if (launch != next) return;
            List<Player> online = players(next.guests);
            if (online.isEmpty()) {
                cancelLaunch(false);
                return;
            }
            launch = null;
            game.reset();
            startMain(next.host,next.duration,next.scale,online);
            for (Player player : online) player.showTitle(Title.title(Component.text("Фестиваль открыт!",NamedTextColor.GOLD),
                Component.text("Лаки-блоки · зимняя лавка")));
        })) {
            cancelLaunch(true);
            say(next.host,"Старт отменён: не удалось провести сцену ворот.");
            return;
        }
        say(next.host,"Сцена фестивальных ворот запущена.");
    }

    private void cancelLaunch(boolean returnToLobby) {
        if (!launchPending()) return;
        Launch previous = launch;
        launch = null;
        if (previous.task != null) previous.task.cancel();
        plugin.cancelFestivalOpening();
        List<Player> guests = players(previous.guests);
        for (Player player : guests) {
            player.clearTitle();
            say(player,"Старт отменён. Жди сигнала ведущего.");
        }
        if (returnToLobby && previous.atGate) returnGuests(guests,previous.host);
        winterLobby.updateMenus();
    }

    private void startMain(CommandSender sender, int seconds,FestivalScale chosen,List<Player> guests) {
        if (finale.hasResult()) game.reset();
        finale.clear();
        effects.cancel();
        generation++; solo=null;
        game.start(seconds);
        lobby = false;
        duration = seconds;
        scale = chosen;
        events.begin(seconds);
        startClock();
        for (Player guest : guests) enrollVisitor(guest);
        winterLobby.forgetReady();
        refreshMarket();
        announce("Разведка · "+MatchPhases.Phase.SCOUT.instruction);
        Bukkit.getServer().sendMessage(Component.text(
            "Фестиваль открыт! Нажми ПКМ по лаки-блоку или зимнему торговцу, чтобы присоединиться."));
        say(sender,"Фестиваль запущен.");
    }

    private static List<Player> players(Set<UUID> ids) {
        List<Player> players = new ArrayList<>();
        for (UUID id : ids) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.isOnline() && !player.isDead() && player.getGameMode() != GameMode.SPECTATOR)
                players.add(player);
        }
        return players;
    }

    private static List<Player> movePlayers(Collection<? extends Player> guests,List<Location> spots) {
        List<Player> moved = new ArrayList<>();
        if (spots.isEmpty()) return moved;
        int i = 0;
        for (Player player : guests) {
            if (FestivalLobby.move(player,spots.get(i % spots.size()))) {
                moved.add(player);
                i++;
            } else say(player,"Перемещение не удалось. Подойди к месту сбора.");
        }
        return moved;
    }

    private void returnGuests(Collection<? extends Player> guests, CommandSender sender) {
        Location target = point("winterLobby.return");
        if (target == null || guests.isEmpty()) return;
        List<Location> spots = FestivalLobby.safeSpots(target);
        if (spots.isEmpty()) {
            say(sender,"Точка возврата у ёлки недоступна.");
            return;
        }
        movePlayers(guests,spots);
    }

    private boolean remove(CommandSender sender, String kind, String id) {
        String path;
        switch (kind) {
            case "lucky" -> {
                if (!POINT_ID.matcher(id).matches()) return false;
                path = "lucky." + id;
            }
            case "base" -> {
                Player target = Bukkit.getPlayerExact(id);
                if (target == null) {
                    say(sender, "Укажи владельца базы онлайн.");
                    return true;
                }
                path = "bases." + target.getUniqueId();
            }
            default -> { return false; }
        }
        plugin.getConfig().set("festival." + path, null);
        plugin.saveConfig();
        say(sender, "Точка удалена.");
        return true;
    }

    private void savePoint(String path, Location at) {
        var config = plugin.getConfig();
        String key = "festival." + path + ".";
        config.set(key + "world", at.getWorld().getName());
        config.set(key + "x", at.getX());
        config.set(key + "y", at.getY());
        config.set(key + "z", at.getZ());
        plugin.saveConfig();
    }

    private Location point(String path) {
        var config = plugin.getConfig();
        String key = "festival." + path + ".";
        String name = config.getString(key + "world");
        World world = name == null ? null : Bukkit.getWorld(name);
        return world == null ? null : new Location(world, config.getDouble(key + "x"),
            config.getDouble(key + "y"), config.getDouble(key + "z"),(float) config.getDouble(key + "yaw"),0);
    }

    private Set<String> keys(String path) {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("festival." + path);
        return section == null ? Set.of() : section.getKeys(false);
    }

    private boolean load(FestivalScale chosen,int seconds) {
        shop = point("shop");
        raidCenter = point("raid");
        raidRadius = plugin.getConfig().getInt("festival.raid.radius");
        lucky.clear();
        bases.clear();
        for (String id : keys("lucky")) {
            Location at = point("lucky." + id);
            if (at != null) lucky.put(id, at);
        }
        boolean stock = shop!=null && shop.isWorldLoaded() && shop.getWorld().getSeed()==20270101L
            && shop.getX()==1723.5 && shop.getZ()==-1572.5;
        if (stock && lucky.keySet().stream().anyMatch(chosen::includes)) {
            lucky.keySet().removeIf(id -> !chosen.includes(id));
        }
        routeInfo = List.of(chosen.heading(lucky.size(),seconds),
            stock ? chosen.districts : "Районы по настройке карты",
            "Рынок, рейд и цели событий остаются доступны.");
        for (String id : keys("bases")) {
            try {
                Location at = point("bases." + id);
                if (at != null) bases.put(UUID.fromString(id), at);
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Invalid festival base owner: " + id);
            }
        }
        reserved.forEach(bases::putIfAbsent);
        Location merchant = point("market.merchant");
        if (merchant == null) merchant = point("pilot.merchant");
        if (merchant == null) merchant = shop;
        market.configure(lucky,merchant,routeInfo);
        zones.configure(shop,merchant,raidCenter,point("winterLobby.npc"));
        events.configure(shop,plugin.bunkerPoint("cache"));
        return shop != null && !lucky.isEmpty();
    }

    private void enrollVisitor(Player player) {
        if (game.joined(player.getUniqueId())) return;
        game.join(player.getUniqueId(),player.getName());
        say(player,"Маршрут · "+routeInfo().getFirst()+".");
        events.brief(player);
        updateBar(player);
    }

    void join(Player player) {
        if (plugin.snowballsContains(player)) {
            say(player,"Ты участвуешь в Снежках. Колокол на площадке возвращает назад.");
            return;
        }
        if (plugin.mafiaContains(player)) {
            say(player,"Ты участвуешь в Мафии."); return;
        }
        if (plugin.bunkerContains(player)) {
            say(player,"Ты участвуешь в Бункере. Терминал находится в убежище.");
            return;
        }
        if (launchPending()) {
            say(player,"Старт уже идёт. Дождись объявления.");
            return;
        }
        if (!busy()) {
            say(player, "Подожди, пока ведущий откроет фестиваль.");
            return;
        }
        game.join(player.getUniqueId(), player.getName());
        updateBar(player);
        if (lobby) {
            Location spawn = point("lobby");
            if (point("winterLobby.return") != null) returnGuests(List.of(player),player);
            else if (spawn != null && spawn.getWorld().isChunkLoaded(spawn.getBlockX() >> 4, spawn.getBlockZ() >> 4)) {
                player.teleport(spawn);
            }
            say(player, "Ты в лобби. Дождись объявления ведущего.");
            effects.cue("lobby", List.of(player));
        } else if (social != null) {
            giveRole(player);
        } else {
            say(player, "Открывай лаки-блоки и обменивай 3 монеты на очко в магазине. /ny play — действие, /ny score — счёт.");
        }
    }

    boolean showScore(Player player) {
        FestivalGame.Score score = game.score(player.getUniqueId());
        if (score == null) return false;
        say(player, "Фестиваль · очки: " + score.points() + " · монеты: " + score.coins() + ".");
        return true;
    }

    void play(Player player) {
        if (!busy() || !game.joined(player.getUniqueId())) {
            say(player, "Для участия в фестивале введи /ny join.");
        } else if (lobby || social != null) {
            say(player, "Магазин и лаки-блоки откроются в основном режиме.");
        } else if (!act(player, null)) {
            say(player, "Подойди к лаки-блоку, магазину или своей базе на расстояние до трёх блоков.");
        }
    }

    @EventHandler
    public void onClick(PlayerInteractEvent event) {
        if (busy() && !lobby && social == null
            && event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getHand() == EquipmentSlot.HAND
            && game.joined(event.getPlayer().getUniqueId())
            && act(event.getPlayer(), event.getClickedBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    private boolean act(Player player, Location clicked) {
        UUID id = player.getUniqueId();
        if (matches(player, shop, clicked)) {
            say(player, game.buy(id) ? "Обмен: −3 монеты, +1 очко." : "Для обмена нужно 3 монеты.");
            return true;
        }
        for (var entry : lucky.entrySet()) {
            if (!matches(player, entry.getValue(), clicked)) continue;
            market.openLucky(player,entry.getKey());
            return true;
        }
        for (var entry : bases.entrySet()) {
            if (!matches(player, entry.getValue(), clicked)) continue;
            if (baseClicks.accept(id,true,Bukkit.getCurrentTick())) useBase(player,entry.getKey(),entry.getValue());
            return true;
        }
        return false;
    }

    @EventHandler public void onBaseInteract(PlayerInteractEntityEvent event) {
        if (baseMarkers.identify(event.getRightClicked()) != InteractiveMarkers.Point.BASE) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!mainOpen() || player.getGameMode() == GameMode.SPECTATOR
            || !baseClicks.accept(player.getUniqueId(),event.getHand() == EquipmentSlot.HAND,Bukkit.getCurrentTick())) return;
        UUID owner = UUID.fromString(baseMarkers.identifyKey(event.getRightClicked()));
        Location at = bases.get(owner);
        if (matches(player,at,null)) useBase(player,owner,at);
    }

    @EventHandler public void onBaseInteractAt(PlayerInteractAtEntityEvent event) { onBaseInteract(event); }

    private void useBase(Player player,UUID owner,Location at) {
        UUID id = player.getUniqueId();
        if (id.equals(owner)) {
            enrollVisitor(player);
            if (player.isSneaking()) {
                if (!inRaid(at)) {
                    say(player,"Твоя база вне рейда. Щит здесь не нужен.");
                    return;
                }
                say(player,game.armShield(id) == FestivalGame.Shield.ARMED
                    ? "Щит базы взведён: отразит одну попытку кражи."
                    : "Защита базы на этот фестиваль уже использована.");
            } else {
                say(player,(game.useBase(id) ? "Тайник базы: +2 монеты." : "Припасы базы уже собраны.")
                    + (inRaid(at) ? " Щит: Shift + ПКМ." : " База вне рейда."));
            }
            return;
        }
        if (!inRaid(at) || !inRaid(player.getLocation())) {
            say(player,"Кража возможна только у базы внутри синей линии рейда.");
            return;
        }
        if (!raidOpen()) {
            say(player,raidStatus() + ". Можно украсть одну фестивальную монету.");
            return;
        }
        if(solo!=null){say(player,"Соло · кражи выключены.");return;}
        Player defender = Bukkit.getPlayer(owner);
        if (defender == null || !game.joined(owner)) {
            say(player,"Владелец базы должен быть онлайн и участвовать в фестивале.");
            return;
        }
        enrollVisitor(player);
        switch (game.raid(id,owner,true,true)) {
            case CLOSED -> say(player,"Рейд закрыт.");
            case USED -> say(player,"Лимит кражи достигнут: одна попытка на окно, одна потеря базы за фестиваль.");
            case NO_COINS -> say(player,"У владельца нет фестивальной монеты для кражи.");
            case PROTECTED -> {
                say(player,"Щит базы отразил кражу. Твоя попытка на это окно использована.");
                say(defender,"Твой щит отразил кражу монеты.");
            }
            case STOLEN -> {
                say(player,"Рейд базы: +1 монета.");
                say(defender,"У твоей базы украли одну фестивальную монету. Больше в этом фестивале не потеряешь.");
            }
        }
        updateBar(player);
        updateBar(defender);
    }

    private boolean scenario(CommandSender sender,String[] args) {
        if (args.length < 3 || args.length > 4) return false;
        FestivalEvent.Kind kind;
        try {
            kind = FestivalEvent.Kind.valueOf(args[2].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            say(sender,"События: blizzard, caravan, tower. Длительность: 5–120 секунд.");
            return true;
        }
        int seconds = args.length == 4 ? boundedNumber(args[3],5,120) : kind.seconds;
        if (seconds==0 || seconds>game.remaining() || !events.start(kind,seconds)) {
            say(sender,"Событие недоступно: нужна свободная площадка и время в активном фестивале без рейда или другого события.");
            return true;
        }
        say(sender,"Событие запущено: "+kind.label+".");
        return true;
    }

    private boolean raidControl(CommandSender sender, String argument) {
        if (argument.equalsIgnoreCase("off")) {
            game.closeRaid();
            refreshMarket();
            winterLobby.updateMenus();
            say(sender, "Рейд закрыт.");
            announce("Рейд закрыт. PvP выключено.");
            return true;
        }
        int seconds = boundedNumber(argument, 5, 120);
        if (seconds == 0 || !mainOpen() || events.busy() || game.remaining()<RAID_WARNING_SECONDS+seconds || raidCenter == null || !raidCenter.isWorldLoaded()
            || zones.safeStarter(raidCenter) || raidRadius < 4 || raidRadius > 64
            || !game.planRaid(RAID_WARNING_SECONDS,seconds)) {
            say(sender, "Нужны активный фестиваль, свободная зона без события и время на предупреждение и весь рейд. Окно: 5–120 секунд.");
            return true;
        }
        solo=game.ranking().size()==1?game.ranking().getFirst().id():null;
        refreshMarket();
        winterLobby.updateMenus();
        if(solo!=null)announce("Соло через 10 с · без PvP. Колокольный край, синий круг: передай сигнал ПКМ по лаки в центре. Бонус +1 монета один раз.");
        else announce("Рейд через 10 с. Внутри синей линии можно украсть одну фестивальную монету. Владельцам: Shift + ПКМ у базы взводит щит.");
        say(sender, "Рейд запланирован.");
        return true;
    }

    private boolean raidOpen() { return mainOpen() && game.raidRemaining() > 0; }

    private String raidStatus() {
        if(solo!=null && mainOpen() && (game.raidWarning()>0 || raidOpen()))return "Соло · без PvP · "+(raidOpen()?"осталось "+game.raidRemaining():"через "+game.raidWarning())+" с";
        return FestivalZones.raidState(mainOpen() ? game.raidWarning() : 0, raidOpen() ? game.raidRemaining() : 0);
    }

    private void refreshMarket() {
        boolean open = raidOpen();
        market.solo=solo;
        market.raid(raidCenter,open,raidStatus());
        market.refresh();
        zones.refresh(raidStatus(),open);
        if (mainOpen()) {
            bases.forEach(baseMarkers::configureBase);
            baseMarkers.refresh();
        }
    }

    private void clearMarket() {
        events.hide();
        baseClicks.clear();
        baseMarkers.remove();
        market.clear();
        zones.clear();
    }

    private void tick() {
        if (lobby || social != null) {
            market.refresh();
            for (Player player : Bukkit.getOnlinePlayers()) updateBar(player);
            return;
        }
        int previousRaid = game.raidRemaining();
        int previousWarning = game.raidWarning();
        if (game.tick()) {
            finish();
            return;
        }
        refreshMarket();
        if (previousWarning > 0 || previousRaid > 0) winterLobby.updateMenus();
        if (previousWarning == 1) {
            if(solo!=null)announce("Соло · ПКМ по лаки в синем круге. Без PvP, "+game.raidRemaining()+" с.");
            else announce("Рейд открыт. До закрытия: " + game.raidRemaining() + " с.");
            for (Player guest : onlineGuests()) FestivalVoice.RAID.play(guest);
        }
        if (previousRaid == 1) {
            announce("Время рейда вышло. PvP выключено.");
        }
        events.tick(game.remaining(),previousRaid>0 || previousWarning>0);
        for (Player player : Bukkit.getOnlinePlayers()) updateBar(player);
    }

    private void finish() {
        events.reset();
        stopClock();
        reserved.clear(); generation++; solo=null;
        game.finish();
        effects.cancel();
        clearMarket();
        social = null;
        lobby = false;
        winterLobby.forgetReady();
        var result = FestivalResult.from(game.ranking());
        for (Player player : onlineGuests()) hideBar(player);
        Location square = point("winterLobby.return");
        if (square == null) square = point("lobby");
        finale.begin(result,square,point("winterLobby.npc"));
        winterLobby.updateMenus();
        plugin.getLogger().info("Фестиваль завершён. Участников: " + result.entries().size()
            + ". Первых мест: " + result.winners().size() + ".");
    }

    private void stopClock() {
        if (clock == null) return;
        clock.cancel();
        clock = null;
    }

    private void startClock() {
        if (clock == null) clock = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    private void updateBar(Player player) {
        FestivalGame.Score score = game.score(player.getUniqueId());
        if (score == null) return;
        String summary = "Очки: "+score.points()+" · Монеты: "+score.coins();
        int raid=game.raidRemaining(), warning=game.raidWarning();
        String phase=game.running()?new MatchPhases(duration).at(game.remaining()).label:"";
        String pause=lobby?"Лобби · ":social!=null?socialName(social.mode())+" · ":"";
        String timing=game.running()?pause+phase+" · До финала: "+game.remaining()+" с":pause+"Ожидание";
        BossBar bar = bars.computeIfAbsent(player.getUniqueId(), ignored -> {
            BossBar created = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.GREEN, BossBar.Overlay.PROGRESS);
            player.showBossBar(created);
            return created;
        });
        String eventTime=warning>0?"Рейд через "+warning+" с":raid>0?"Рейд · "+raid+" с":events.clockText();
        String extra=eventTime.isEmpty()?(game.running()?" · "+scale.label:""):" · "+eventTime;
        if(solo!=null && (warning>0 || raid>0))extra=" · "+raidStatus();
        if(mainOpen() && bases.containsKey(player.getUniqueId()))extra+=" · "+direction(player,bases.get(player.getUniqueId()));
        bar.name(Component.text(timing+" · "+summary+extra));
        bar.color(!mainOpen()?BossBar.Color.WHITE:raid>0?BossBar.Color.RED:warning>0?BossBar.Color.YELLOW:
            switch(new MatchPhases(duration).at(game.remaining())){
                case SCOUT -> BossBar.Color.GREEN;
                case MIDDLE -> BossBar.Color.BLUE;
                case LAST -> BossBar.Color.YELLOW;
            });
        bar.progress(game.running() ? (float) game.remaining() / duration : 1f);
    }

    private void hideBar(Player player) {
        BossBar bar = bars.remove(player.getUniqueId());
        if (bar != null) player.hideBossBar(bar);
    }

    @EventHandler public void onQuit(PlayerQuitEvent event) {
        hideBar(event.getPlayer());
        if (launchPending() && launch.guests.remove(event.getPlayer().getUniqueId()) && launch.guests.isEmpty()) {
            CommandSender host = launch.host;
            cancelLaunch(false);
            say(host,"Старт отменён: все готовые гости вышли.");
        }
    }

    @EventHandler public void onJoin(PlayerJoinEvent event) {
        if (plugin.bunkerContains(event.getPlayer()) || plugin.mafiaContains(event.getPlayer())) return;
        if (!game.running() && finale.hasResult()) {
            Player player = event.getPlayer();
            Bukkit.getScheduler().runTask(plugin,() -> finale.rejoin(player));
            return;
        }
        if (busy() && game.joined(event.getPlayer().getUniqueId())) {
            updateBar(event.getPlayer());
            events.brief(event.getPlayer());
            if (social != null) giveRole(event.getPlayer());
            if (lobby && game.running()) Bukkit.getScheduler().runTask(plugin,() -> {
                if (lobby && game.running() && game.joined(event.getPlayer().getUniqueId()))
                    returnGuests(List.of(event.getPlayer()),event.getPlayer());
            });
        }
    }

    private boolean openLobby(CommandSender sender) {
        if (giftActive.getAsBoolean()) {
            say(sender, "Сначала сбрось раунд у ворот.");
            return true;
        }
        boolean pause = mainOpen();
        if (!busy()) game.reset();
        effects.cancel();
        clearMarket();
        game.openLobby();
        social = null;
        lobby = true;
        startClock();
        if (pause) returnGuests(onlineGuests(),sender);
        winterLobby.updateMenus();
        Bukkit.getServer().sendMessage(Component.text(point("winterLobby.npc") == null
            ? "Лобби открыто. Введи /ny join, чтобы участвовать."
            : "Лобби открыто. Готовность отмечается у Распорядителя."));
        say(sender, "Лобби открыто.");
        return true;
    }

    private boolean openSocial(CommandSender sender, String argument) {
        SocialGame.Mode mode = switch (argument.toLowerCase(Locale.ROOT)) {
            case "mafia" -> SocialGame.Mode.MAFIA;
            default -> null;
        };
        if (mode == null) return false;
        if (!busy() || social != null) {
            say(sender, "Открой лобби или дождись конца текущей мини-игры.");
            return true;
        }
        Map<UUID, String> roster = new LinkedHashMap<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (game.joined(player.getUniqueId())) roster.put(player.getUniqueId(), player.getName());
        }
        if (roster.size() < 3) {
            say(sender, "Для мини-игры нужны хотя бы три участника онлайн. Попроси их ввести /ny join.");
            return true;
        }
        lobby = false;
        social = new SocialGame(mode, roster, random);
        clearMarket();
        announce(socialName(mode) + " · участники: " + social.roster() + ".");
        announce(mode == SocialGame.Mode.MAFIA
            ? "Обсудите, кто мафия. Мирные выиграют, если голосование выберет мафию."
            : "После метели в убежище осталось одно место. Расскажите, чем ваш навык поможет общине.");
        for (UUID id : roster.keySet()) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) giveRole(player);
        }
        say(sender, "После обсуждения открой голосование командой /ny event next.");
        return true;
    }

    private void giveRole(Player player) {
        String role = social.role(player.getUniqueId());
        if (role == null) {
            say(player, "Мини-игра уже началась. Ты сможешь участвовать в следующем раунде.");
            return;
        }
        say(player, "Твоя карточка: " + role + ". Участники: " + social.roster() + ".");
        if (social.voting()) say(player, "Голосование открыто: /ny vote <ник>.");
    }

    private boolean advanceSocial(CommandSender sender) {
        if (social == null) {
            say(sender, "Мини-игра не запущена.");
        } else if (social.voting()) {
            finishSocial();
        } else {
            social.openVote();
            announce("Голосование открыто: /ny vote <ник>. У каждого один голос, за себя голосовать нельзя.");
            effects.cue("vote", onlineGuests());
            say(sender, "Повтори /ny event next, чтобы подвести итог досрочно.");
        }
        return true;
    }

    void vote(Player player, String target) {
        if (social == null) {
            say(player, "Сейчас нет мини-игры с голосованием.");
            return;
        }
        var result = social.vote(player.getUniqueId(), target);
        say(player, switch (result) {
            case OK -> "Голос принят.";
            case NOT_OPEN -> "Голосование пока закрыто.";
            case NOT_ELIGIBLE -> "Тебя нет в списке этого раунда.";
            case UNKNOWN -> "Такого участника нет. Участники: " + social.roster() + ".";
            case SELF -> "За себя голосовать нельзя.";
            case ALREADY_VOTED -> "Твой голос уже принят.";
        });
        if (result == SocialGame.Vote.OK && social.allVoted()) finishSocial();
    }

    private void finishSocial() {
        announce(social.resolve().message());
        announce("Возвращаемся в лобби. Следующий этап откроет ведущий.");
        social = null;
        lobby = true;
    }

    private static String socialName(SocialGame.Mode mode) {
        return mode == SocialGame.Mode.MAFIA ? "Мафия" : "Бункер";
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!busy() || !(event.getEntity() instanceof Player target)) return;
        Player attacker = owner(event.getDamageSource().getCausingEntity());
        if (attacker == null) attacker = owner(event.getDamageSource().getDirectEntity());
        if (attacker == null || attacker.equals(target)) return;
        if (!allowedFight(attacker, target)) {
            event.setCancelled(true);
        } else if (event.getFinalDamage() >= target.getHealth()) {
            event.setCancelled(true);
            target.setNoDamageTicks(20);
            Location refuge = point("winterLobby.return");
            if (refuge == null) refuge = point("lobby");
            if (refuge != null && !inRaid(refuge)) {
                var spots = FestivalLobby.safeSpots(refuge);
                if (!spots.isEmpty() && target.teleport(spots.getFirst())) {
                    target.setFallDistance(0);
                    say(target,"Последний удар остановлен. Ты в безопасной зоне и можешь продолжать фестиваль.");
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSplash(PotionSplashEvent event) {
        if (!busy()) return;
        Player attacker = owner(event.getPotion());
        if (attacker == null) return;
        for (var target : event.getAffectedEntities()) {
            if (target instanceof Player player && !allowedFight(attacker, player)) event.setIntensity(player, 0);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLingering(LingeringPotionSplashEvent event) {
        if (busy() && owner(event.getEntity()) != null) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCombust(EntityCombustByEntityEvent event) {
        if (busy() && event.getEntity() instanceof Player target) {
            Player attacker = owner(event.getCombuster());
            if (attacker != null && !attacker.equals(target)) event.setCancelled(true);
        }
    }

    private boolean allowedFight(Player attacker, Player target) {
        return attacker.equals(target) || raidOpen() && solo==null && game.canFight(attacker.getUniqueId(), target.getUniqueId(),
            inRaid(attacker.getLocation()), inRaid(target.getLocation()));
    }

    private static Player owner(Entity source) {
        return switch (source) {
            case Player player -> player;
            case Projectile projectile when projectile.getShooter() instanceof Player player -> player;
            case TNTPrimed tnt when tnt.getSource() instanceof Player player -> player;
            case Tameable pet when pet.getOwner() instanceof Player player -> player;
            case null, default -> null;
        };
    }

    private boolean inRaid(Location at) {
        return raidCenter != null && raidCenter.isWorldLoaded() && raidCenter.getWorld().equals(at.getWorld())
            && !zones.safeStarter(at) && raidCenter.distanceSquared(at) <= raidRadius * raidRadius;
    }

    private void announce(String message) {
        for (Player player : onlineGuests()) say(player, message);
    }

    private List<? extends Player> onlineGuests() {
        return Bukkit.getOnlinePlayers().stream().filter(player -> game.joined(player.getUniqueId())).toList();
    }

    private static int boundedNumber(String argument, int min, int max) {
        try {
            int number = Integer.parseInt(argument);
            return number >= min && number <= max ? number : 0;
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    static boolean matches(Player player, Location point, Location clicked) {
        return point != null && point.isWorldLoaded() && player.getWorld().equals(point.getWorld())
            && player.getLocation().distanceSquared(point) <= 9
            && (clicked == null || clicked.getBlockX() == point.getBlockX()
                && clicked.getBlockY() == point.getBlockY() - 1 && clicked.getBlockZ() == point.getBlockZ());
    }

    private static void say(CommandSender sender, String message) { sender.sendMessage(Component.text(message)); }
}




