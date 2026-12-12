package ny;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.*;

final class FestivalLobby implements Listener {
    private static final int READY_SLOT = 13;
    private static final int ROUTE_SLOT = 15;
    private static final int BUNKER_SLOT = 22;
    private static final int MAFIA_SLOT = 24;
    private static final int SNOWBALL_SLOT = 20;
    private static final int HOST_SLOT = 26;
    private final GatePlugin plugin;
    private final Map<UUID,Contracts.Job> pending=new HashMap<>();
    private final LobbyReadiness readiness = new LobbyReadiness();
    private final InteractiveMarkers markers = new InteractiveMarkers();
    private final QuestClickGuard clicks = new QuestClickGuard();
    private final QuestClickGuard choices = new QuestClickGuard();
    private final BooleanSupplier canReady;
    private final Supplier<String> status;
    private final Location npc;
    private final FirstRoute route;
    private String menuMode;
    private final Supplier<String> raidStatus;
    private final BooleanSupplier hasResult;
    private final Supplier<List<String>> routeInfo;
    private List<String> shownRoute = List.of();

    private static final class Menu implements InventoryHolder {
        final UUID owner;
        final Inventory inventory;

        Menu(Player player) {
            owner = player.getUniqueId();
            inventory = Bukkit.createInventory(this,27,WinterUi.title("Зимнее лобби"));
            WinterUi.frame(inventory);
        }

        @Override public Inventory getInventory() { return inventory; }
    }

    FestivalLobby(GatePlugin plugin, Location npc, BooleanSupplier canReady, Supplier<String> status,
                  Supplier<String> raidStatus, BooleanSupplier hasResult,Supplier<List<String>> routeInfo) {
        this.plugin=plugin;
        this.npc=npc;
        route=new FirstRoute(npc,plugin.bunkerPoint("festival.winterLobby.return"));
        this.canReady=canReady;
        this.status=status;
        this.raidStatus=raidStatus;
        this.hasResult=hasResult;
        this.routeInfo=routeInfo;
        if (npc != null) {
            markers.configure(InteractiveMarkers.Point.STEWARD,npc);
            Bukkit.getPluginManager().registerEvents(this,plugin);
        }
    }

    void refresh() {
        markers.refresh();
        route.refresh();
        if (!Objects.equals(menuMode,canReady.getAsBoolean() ? null : status.get())
            || !shownRoute.equals(routeInfo.get())) updateMenus();
    }

    void forgetReady() {
        Contracts contracts=plugin.cityEvents.contracts;
        if(contracts.open()) for(var entry:pending.entrySet()){
            Player p=Bukkit.getPlayer(entry.getKey());
            if(p!=null) contracts.accept(p,entry.getValue(),false);
        }
        pending.clear();
        readiness.clear();
        choices.clear();
        updateMenus();
    }

    void remove() {
        markers.remove();
        route.clear();
        for (Player player : Bukkit.getOnlinePlayers()) closeMenu(player);
    }

    Set<UUID> readyGuests() {
        return readiness.onlineSnapshot(id -> {
            Player player = Bukkit.getPlayer(id);
            return player != null && !player.isDead() && player.getGameMode() != GameMode.SPECTATOR
                && npc != null && player.getWorld().equals(npc.getWorld());
        });
    }

    void updateMenus() {
        menuMode = canReady.getAsBoolean() ? null : status.get();
        shownRoute = routeInfo.get();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Menu menu = menu(player.getOpenInventory());
            if (menu != null) renderReady(menu);
        }
    }

    void closeMenu(Player player) {
        if (menu(player.getOpenInventory()) != null) player.closeInventory();
    }

    @EventHandler public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (canReady.getAsBoolean() && npc != null && npc.isWorldLoaded() && player.getWorld().equals(npc.getWorld())) {
            player.sendActionBar(Component.text("Распорядитель · ПКМ: цель, правила и готовность",NamedTextColor.LIGHT_PURPLE));
        }
    }

    @EventHandler public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        pending.remove(id);
        readiness.forget(id);
        clicks.forget(id);
        choices.forget(id);
        route.forget(id);
    }

    @EventHandler public void onInteract(PlayerInteractEntityEvent event) { interact(event); }
    @EventHandler public void onInteractAt(PlayerInteractAtEntityEvent event) { interact(event); }

    private void interact(PlayerInteractEntityEvent event) {
        if (markers.identify(event.getRightClicked()) != InteractiveMarkers.Point.STEWARD) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!clicks.accept(player.getUniqueId(),event.getHand() == EquipmentSlot.HAND,Bukkit.getCurrentTick())) return;
        if (!Festival.matches(player,npc,null) || menu(player.getOpenInventory()) != null) return;
        Menu menu = new Menu(player);
        menu.inventory.setItem(11,card(Material.GOLD_INGOT,"Цель: набери больше всех очков",
            "1. Открывай лаки-блоки по ПКМ.","2. У каждого блока одна награда за фестиваль.",
            "3. На рынке 3 монеты = 1 очко."));
        menu.inventory.setItem(ROUTE_SLOT,card(Material.COMPASS,"Первый маршрут · к ёлке",
            "Главная аллея ведёт через ворота к площади.","Лаки-блоки под цветными навесами.",
            route.available() ? "Нажми, чтобы увидеть искры на дороге." : "Ориентируйся по указателям."));
        menu.inventory.setItem(BUNKER_SLOT,card(Material.IRON_DOOR,"Бункер","Отдельная игра для 1–15 гостей."));
        menu.inventory.setItem(SNOWBALL_SLOT,card(Material.SNOWBALL,"Снежки","Командный матч на 2–15 гостей."));
        menu.inventory.setItem(MAFIA_SLOT,card(Material.REDSTONE_TORCH,"Мафия","Отдельная игра для 4–15 гостей."));
        renderReady(menu);
        player.openInventory(menu.inventory);
    }

    private void renderReady(Menu menu) {
        plugin.cityEvents.contracts.draw(menu.inventory,menu.owner,pending.get(menu.owner),canReady.getAsBoolean());
        List<String> details=routeInfo.get();
        menu.inventory.setItem(8,card(Material.CLOCK,details.getFirst(),
            details.subList(1,details.size()).toArray(String[]::new)));
        menu.inventory.setItem(6,hasResult.getAsBoolean() ? card(Material.WRITTEN_BOOK,"Итоги у ёлки",
            "На площади открой книгу на кафедре по ПКМ.") : null);
        menu.inventory.setItem(4,card(Material.MAP,"Зоны фестиваля",
            "Безопасно: от ворот к ёлке и рынку.",
            "Дальние районы: от площади по указателям; добыча лучше.",
            "Рейдовый двор: юго-восток от ёлки, за синими метками.",
            raidStatus.get()));
        boolean ready = readiness.isReady(menu.owner);
        ItemStack item = canReady.getAsBoolean()
            ? ready ? card(Material.LIME_DYE,"Готов ✓","Нажми, чтобы снять готовность.")
                : card(Material.SNOWBALL,"Готов","Отметься. Старт запускает ведущий.")
            : card(Material.CLOCK,status.get(),"Дождись объявления ведущего.");
        menu.inventory.setItem(READY_SLOT,item);
        Player viewer=Bukkit.getPlayer(menu.owner);
        menu.inventory.setItem(HOST_SLOT,viewer!=null && HostPanel.permitted(viewer)
            ? card(Material.REPEATER,"Пульт ведущего","Управление фестивалем и перерывами.") : null);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        Menu menu = menu(event.getView());
        if (menu == null) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !menu.owner.equals(player.getUniqueId())
            || (event.getRawSlot()!=10 && event.getRawSlot()!=16 && event.getRawSlot()!=17 && event.getRawSlot() != READY_SLOT && event.getRawSlot() != ROUTE_SLOT
                && event.getRawSlot() != BUNKER_SLOT && event.getRawSlot()!=MAFIA_SLOT && event.getRawSlot()!=SNOWBALL_SLOT && event.getRawSlot()!=HOST_SLOT)
            || event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT
            || !choices.accept(menu.owner,true,Bukkit.getCurrentTick())) return;
        int pick=event.getRawSlot();
        if(pick==10 || pick==16 || pick==17){
            if(!Festival.matches(player,npc,null) || player.getGameMode()==GameMode.SPECTATOR)return;
            Contracts.Job job=pick==10?Contracts.Job.SCOUT:Contracts.Job.COURIER;
            if(canReady.getAsBoolean()){
                if(pick==17)pending.remove(menu.owner);
                else pending.put(menu.owner,job);
                player.sendMessage(pick==17?"Контракт снят.":"Выбран контракт «"+job.name+"». "+(readiness.isReady(menu.owner)?"Жди старта.":"Нажми «Готов»."));
                WinterUi.confirm(player);
            }else if(pick!=17)plugin.cityEvents.contracts.accept(player,job,true);
            renderReady(menu);
            return;
        }
        if (event.getRawSlot()==HOST_SLOT) {
            Bukkit.getScheduler().runTask(plugin,() -> {
                if (player.isOnline() && menu(player.getOpenInventory())==menu) plugin.openHostPanel(player);
            });
            return;
        }
        if (event.getRawSlot()==ROUTE_SLOT) {
            Bukkit.getScheduler().runTask(plugin,()-> {
                if (player.isOnline() && menu(player.getOpenInventory())==menu && Festival.matches(player,npc,null)
                    && route.available()) {
                    player.closeInventory();
                    route.show(player);
                }
            });
            return;
        }
        if (event.getRawSlot() == BUNKER_SLOT || event.getRawSlot()==MAFIA_SLOT || event.getRawSlot()==SNOWBALL_SLOT) {
            int slot = event.getRawSlot();
            Bukkit.getScheduler().runTask(plugin,() -> {
                if (player.isOnline() && menu(player.getOpenInventory()) == menu && Festival.matches(player,npc,null)) {
                    if (slot==SNOWBALL_SLOT) plugin.openSnowballMenu(player);
                    else if (slot==MAFIA_SLOT) plugin.openMafiaMenu(player);
                    else plugin.openBunkerMenu(player);
                    route.forget(player.getUniqueId());
                }
            });
            return;
        }
        if (!canReady.getAsBoolean()) {
            say(player,status.get()+".");
            return;
        }
        if (!Festival.matches(player,npc,null) || player.getGameMode() == GameMode.SPECTATOR) return;
        menu.inventory.setItem(4,card(Material.MAP,"Зоны фестиваля",
            "Безопасно: от ворот к ёлке и рынку.",
            "Дальние районы: от площади по указателям; добыча лучше.",
            "Рейдовый двор: юго-восток от ёлки, за синими метками.",
            raidStatus.get()));
        boolean ready = readiness.toggle(menu.owner);
        WinterUi.confirm(player);
        say(player,ready ? "Готовность отмечена. Старт запускает ведущий." : "Готовность снята.");
        if (ready) route.show(player);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && menu(player.getOpenInventory()) == menu) renderReady(menu);
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (menu(event.getView()) != null) event.setCancelled(true);
    }

    static List<Location> safeSpots(Location center) {
        List<Location> spots = new ArrayList<>();
        if (center == null || !center.isWorldLoaded()) return spots;
        World world = center.getWorld();
        for (int z : new int[]{0,1,-1}) for (int x : new int[]{0,1,-1,2,-2}) {
            Location at = center.clone().add(x,0,z);
            int cx=at.getBlockX() >> 4, cz=at.getBlockZ() >> 4;
            if (!world.isChunkLoaded(cx,cz) && !world.loadChunk(cx,cz,false)) continue;
            Block feet = at.getBlock();
            Material support = feet.getRelative(0,-1,0).getType();
            if (support.isSolid() && support != Material.MAGMA_BLOCK && support != Material.CACTUS
                && open(feet) && open(feet.getRelative(0,1,0))) spots.add(at);
        }
        return spots;
    }

    static boolean move(Player player, Location at) {
        return player.isOnline() && !player.isDead() && player.teleport(at,PlayerTeleportEvent.TeleportCause.PLUGIN);
    }

    private static boolean open(Block block) {
        return block.isPassable() && !block.isLiquid() && block.getType() != Material.POWDER_SNOW
            && block.getType() != Material.FIRE && block.getType() != Material.SOUL_FIRE;
    }

    private static Menu menu(InventoryView view) {
        return view.getTopInventory().getHolder(false) instanceof Menu holder ? holder : null;
    }

    private static ItemStack card(Material material,String title,String... lines) {
        return WinterUi.card(material,title,lines);
    }

    private static void say(Player player,String message) { player.sendMessage(Component.text(message)); }
}


