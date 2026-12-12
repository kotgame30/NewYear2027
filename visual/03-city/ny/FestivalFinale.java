package ny;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

final class FestivalFinale implements Listener {
    private static final int RETURN_SLOT = 49;
    private static final int CEREMONY_TICKS = 72;
    private final GatePlugin plugin;
    private final BooleanSupplier mayReturn;
    private final InteractiveMarkers markers = new InteractiveMarkers();
    private final QuestClickGuard clicks = new QuestClickGuard();
    private final Set<UUID> gathered = new HashSet<>();
    private final List<BukkitTask> cues = new ArrayList<>();
    private FestivalResult result;
    private Location square;
    private Location board;
    private Location steward;
    private boolean ceremony;

    private static final class Menu implements InventoryHolder {
        final FestivalResult result;
        final UUID owner;
        final Inventory inventory;

        Menu(FestivalResult result,UUID owner) {
            this.result = result;
            this.owner = owner;
            inventory = Bukkit.createInventory(this,54,WinterUi.title("Итоги у ёлки"));
        }

        @Override public Inventory getInventory() { return inventory; }
    }

    FestivalFinale(GatePlugin plugin,BooleanSupplier mayReturn) {
        this.plugin = plugin;
        this.mayReturn = mayReturn;
        Bukkit.getPluginManager().registerEvents(this,plugin);
    }

    boolean hasResult() { return result != null; }
    boolean ceremony() { return ceremony; }

    void begin(FestivalResult snapshot,Location square,Location steward) {
        clear();
        this.result = snapshot;
        this.square = square;
        this.steward = steward;
        var boardSpots = FestivalLobby.safeSpots(square == null ? null : square.clone().add(0,0,-5));
        board = boardSpots.isEmpty() ? null : boardSpots.getFirst();
        markers.configure(InteractiveMarkers.Point.FINALE,board);
        refresh();
        List<Location> spots = FestivalLobby.safeSpots(square);
        var audience = new ArrayList<Player>();
        for (var entry : result.entries()) {
            Player player = Bukkit.getPlayer(entry.score().id());
            if (!eligible(player)) continue;
            present(player,entry,spots);
            FestivalVoice.FINALE.play(player);
            audience.add(player);
        }
        if (audience.isEmpty()) return;
        ceremony = true;
        for (int wave=0; wave<3; wave++) {
            int radius = wave+1;
            cues.add(Bukkit.getScheduler().runTaskLater(plugin,() -> sparkle(audience,radius),8L + wave*14L));
        }
        cues.add(Bukkit.getScheduler().runTaskLater(plugin,() -> {
            ceremony = false;
            for (Player player : audience) {
                if (player.isOnline()) say(player,"Лобби открыто. У книги итогов можно вернуться к Распорядителю.");
            }
            cues.clear();
        },CEREMONY_TICKS));
    }

    void refresh() { markers.refresh(); }

    void rejoin(Player player) {
        if (result == null || !eligible(player)) return;
        var entry = result.entry(player.getUniqueId());
        if (entry == null) return;
        if (!gathered.contains(player.getUniqueId()) && mayReturn.getAsBoolean()) {
            present(player,entry,FestivalLobby.safeSpots(square));
        } else {
            say(player,"Итоги прошлого фестиваля · твои очки победы: " + entry.score().points() + ".");
        }
    }

    private void present(Player player,FestivalResult.Entry entry,List<Location> spots) {
        boolean moved = move(player,spots);
        if (moved) gathered.add(player.getUniqueId());
        player.showTitle(Title.title(Component.text("Итоги фестиваля",NamedTextColor.GOLD),
            Component.text(summary(),NamedTextColor.WHITE),
            Title.Times.times(Duration.ofMillis(250),Duration.ofMillis(1950),Duration.ofMillis(400))));
        say(player,"Фестиваль завершён. " + summary() + ".");
        say(player,"Фестиваль · очки: " + entry.score().points() + " · монеты: " + entry.score().coins() + ". "
            + (board == null ? "Место сбора недоступно." : "Полный топ — ПКМ по книге у ёлки."));
        for (var award : List.of(result.scout(),result.guardian())) {
            if (award.recipients().stream().anyMatch(score -> score.id().equals(player.getUniqueId()))) {
                say(player,"Твоя награда: «" + award.title() + "» · " + award.count() + ".");
            }
        }
    }

    private String summary() {
        var winners = result.winners();
        if (result.entries().isEmpty()) return "Участников не было";
        if (winners.isEmpty()) return "Очков победы нет · победитель не определён";
        String names = String.join(", ",winners.stream().limit(2).map(e -> e.score().name()).toList());
        if (winners.size()>2) names += " и ещё " + (winners.size()-2);
        return (winners.size()==1 ? "Первое место: " : "Ничья на первом: ") + names
            + " · " + winners.getFirst().score().points() + " очк.";
    }

    private static boolean eligible(Player player) {
        return player != null && player.isOnline() && !player.isDead() && player.getGameMode()!=GameMode.SPECTATOR;
    }

    private boolean move(Player player,List<Location> spots) {
        for (Location spot : spots) {
            if (board != null && spot.getWorld().equals(board.getWorld()) && spot.distanceSquared(board)<1) continue;
            boolean occupied = spot.getWorld().getNearbyPlayers(spot,0.65,1.2,0.65).stream()
                .anyMatch(other -> !other.equals(player) && other.getGameMode()!=GameMode.SPECTATOR);
            if (occupied || !FestivalLobby.move(player,spot)) continue;
            player.setVelocity(new Vector());
            player.setFallDistance(0);
            return true;
        }
        return false;
    }

    private void sparkle(List<Player> audience,int radius) {
        if (board == null || !board.isWorldLoaded()) return;
        for (Player player : audience) {
            if (!eligible(player) || !player.getWorld().equals(board.getWorld())
                || player.getLocation().distanceSquared(board)>400) continue;
            for (int i=0;i<8;i++) {
                double angle = i*Math.PI/4 + radius*0.25;
                var point = board.clone().add(Math.cos(angle)*radius,1.1 + radius*0.25,Math.sin(angle)*radius);
                player.spawnParticle(Particle.SNOWFLAKE,point.clone().add(0,1.6,0),1,0.1,0.1,0.1,0.012);
                player.spawnParticle(Particle.END_ROD,point,1,0,0,0,0);
            }
        }
    }

    @EventHandler public void onInteract(PlayerInteractEntityEvent event) {
        if (markers.identify(event.getRightClicked()) != InteractiveMarkers.Point.FINALE) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (result != null && Festival.matches(player,board,null)
            && clicks.accept(player.getUniqueId(),event.getHand()==EquipmentSlot.HAND,Bukkit.getCurrentTick())) open(player);
    }

    @EventHandler public void onInteractAt(PlayerInteractAtEntityEvent event) { onInteract(event); }

    private void open(Player player) {
        Menu menu = new Menu(result,player.getUniqueId());
        Inventory inventory = menu.inventory;
        WinterUi.frame(inventory);
        var self = result.entry(player.getUniqueId());
        var header = new ArrayList<String>();
        header.add("Места определяют очки победы. Равные очки делят место.");
        if (self != null) header.add("Твои очки победы: " + self.score().points());
        inventory.setItem(4,card(Material.GOLD_INGOT,summary(),header));
        int slot = 9;
        for (var entry : result.entries().stream().limit(27).toList()) {
            var score = entry.score();
            String place = entry.place()>0 ? entry.place() + ". " : "";
            inventory.setItem(slot++,card(Material.PAPER,place + score.name(),
                List.of("Очки победы: " + score.points(),"Остаток монет: " + score.coins())));
        }
        inventory.setItem(38,awardCard(Material.SPYGLASS,result.scout(),"Сданные осколки на паузе фестиваля"));
        inventory.setItem(42,awardCard(Material.SHIELD,result.guardian(),"Отражённые кражи монет"));
        if (self != null && steward != null) {
            inventory.setItem(RETURN_SLOT,card(Material.SPRUCE_DOOR,"В лобби к Распорядителю",
                List.of("ПКМ или ЛКМ · вернуться к готовности")));
        }
        player.openInventory(inventory);
    }

    private static ItemStack awardCard(Material material,FestivalResult.Award award,String detail) {
        var lore = new ArrayList<String>();
        lore.add(detail);
        if (award.recipients().isEmpty()) lore.add("Награда не присуждена");
        else for (var score : award.recipients()) lore.add(score.name() + " · " + award.count());
        return card(material,award.title(),lore);
    }

    private static ItemStack card(Material material,String name,List<String> lore) {
        return WinterUi.card(material,name,lore);
    }

    @EventHandler(priority = EventPriority.HIGHEST) public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof Menu menu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getRawSlot()!=RETURN_SLOT
            || event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT
            || !menu.owner.equals(player.getUniqueId()) || !mayReturn.getAsBoolean()) return;
        Bukkit.getScheduler().runTask(plugin,() -> {
            if (!eligible(player) || result == null || menu.result!=result || !mayReturn.getAsBoolean()
                || player.getOpenInventory().getTopInventory().getHolder(false)!=menu
                || result.entry(player.getUniqueId())==null || !Festival.matches(player,board,null)) return;
            if (move(player,FestivalLobby.safeSpots(steward==null ? null : steward.clone().add(0,0,2)))) {
                player.closeInventory();
                player.clearTitle();
                say(player,"Ты в лобби. Отметь готовность у Распорядителя.");
            } else say(player,"У Распорядителя пока нет свободного безопасного места.");
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST) public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof Menu) event.setCancelled(true);
    }

    void clear() {
        cues.forEach(BukkitTask::cancel);
        cues.clear();
        if (result != null) for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu) player.closeInventory();
            if (ceremony && result.entry(player.getUniqueId())!=null) player.clearTitle();
        }
        ceremony = false;
        markers.remove();
        clicks.clear();
        gathered.clear();
        result = null;
        board = null;
        square = null;
        steward = null;
    }

    private static void say(Player player,String message) { player.sendMessage(Component.text(message)); }
}

