package ny;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import static ny.FestivalEvent.Kind;
import static ny.InteractiveMarkers.Point;

final class FestivalEvents implements Listener {
    private static final long MAP_SEED = 20270101L;
    private static final int CARAVAN_BREAD = 3;
    private static final int CACHE_COINS = 3;

    private record Site(Point marker,Location location,String direction,String risk,String news) {}

    private final FestivalGame game;
    private final TreeNight tree;
    final Contracts contracts;
    private final java.util.List<org.bukkit.entity.BlockDisplay> flags=new ArrayList<>();
    private final BooleanSupplier active;
    private final Consumer<Player> enroll;
    private final Consumer<String> announce;
    private final Predicate<Location> raid;
    private final FestivalEvent state = new FestivalEvent();
    private final Random random = new Random();
    private final InteractiveMarkers markers = new InteractiveMarkers();
    private final QuestClickGuard clicks = new QuestClickGuard();
    private final EnumMap<Kind,Site> sites = new EnumMap<>(Kind.class);
    private final List<Location> tracks = new ArrayList<>();
    private MatchPhases phases;


    FestivalEvents(GatePlugin plugin,FestivalGame game,BooleanSupplier active,Consumer<Player> enroll,
                   Consumer<String> announce,Predicate<Location> raid) {
        this.game=game;
        tree=new TreeNight(game);
        contracts=new Contracts(plugin,game,active,enroll,raid);
        plugin.cityEvents=this;
        this.active=active;
        this.enroll=enroll;
        this.announce=announce;
        this.raid=raid;
        Bukkit.getPluginManager().registerEvents(this,plugin);
    }

    void configure(Location shop,Location cache) {
        reset();
        contracts.configure(null);
        sites.clear();
        tracks.clear();
        if (shop==null || !shop.isWorldLoaded() || shop.getWorld().getSeed()!=MAP_SEED
            || shop.getX()!=1723.5 || shop.getZ()!=-1572.5) return;
        World world = shop.getWorld();
        contracts.configure(world);
        sites.put(Kind.CARAVAN,new Site(Point.EVENT_CARAVAN,new Location(world,1720.5,75,-1566.5),
            "От ёлки к рынку, к южному ряду навесов","Без PvP · 3 хлеба за 1 монету",
            "Караван успел пройти до снегопада. На рынке разгружают свежий хлеб."));
        sites.put(Kind.TOWER,new Site(Point.EVENT_TOWER,new Location(world,1774.5,69,-1707.5),
            "С аллеи по указателю «Сосновый яр», к башне на северной тропе","Без PvP · одна награда на всех",
            "На башне зажгли аметистовый огонь. Смотритель оставил один талон у подхода."));
        if (cache!=null && cache.getWorld().equals(world) && cache.getX()==1628.5
            && cache.getY()==66 && cache.getZ()==-1607.5) {
            sites.put(Kind.BLIZZARD,new Site(Point.EVENT_CACHE,cache,
                "От ёлки к Лисьей слободе, у развилки ищите следы на узкой тропе",
                "Без PvP · снег скрывает поворот · 3 монеты",
                "Метель замела широкую дорогу, а на узкой тропе проступили следы к снежному схрону. Чай в лавке подсветит путь."));
            tracks.addAll(List.of(new Location(world,1604.5,71,-1575.5),
                new Location(world,1609.5,69,-1579.5),new Location(world,1615.5,67,-1586.5),
                new Location(world,1619.5,67,-1589.5),new Location(world,1623.5,65,-1592.5),
                new Location(world,1627.5,65,-1595.5),new Location(world,1628.5,66,-1601.5)));
        }
    }

    boolean available(Kind kind) {
        Site site = sites.get(kind);
        return site!=null && site.location().isWorldLoaded() && !raid.test(site.location())
            && (kind!=Kind.BLIZZARD || tracks.stream().noneMatch(raid));
    }

    void startTree(org.bukkit.command.CommandSender sender) {
        Site market=sites.get(Kind.CARAVAN);
        if(active.getAsBoolean() && !raidBusy() && market!=null && state.kind()==null && tree.start(market.location().getWorld(),raid))
            sender.sendMessage("Сцена ёлки запущена на 180 с.");
        else sender.sendMessage("Сцена недоступна. Нужен активный фестиваль, участник, без рейда и другого события, более 180 с. Один раз за сеанс.");
    }

    boolean start(Kind kind,int seconds) {
        if(tree.live() || raidBusy()) return false;
        if (!active.getAsBoolean() || !available(kind) || !state.start(kind,seconds)) return false;
        Site site = sites.get(kind);
        if(kind==Kind.CARAVAN) site.location().getWorld().playSound(site.location(),org.bukkit.Sound.BLOCK_BELL_USE,0.8f,1.35f);
        announce.accept(site.news()+" "+description());
        refresh();
        return true;
    }

    private final java.util.Set<java.util.UUID> warm=new java.util.HashSet<>(), found=new java.util.HashSet<>();
    boolean teaAvailable(Player player) {
        return active.getAsBoolean() && state.kind()==Kind.BLIZZARD && state.remaining()>=15
            && available(Kind.BLIZZARD) && player.getWorld()==sites.get(Kind.BLIZZARD).location().getWorld()
            && !found.contains(player.getUniqueId()) && !raid.test(player.getLocation());
    }

    boolean serveTea(Player player) {
        return teaAvailable(player) && warm.add(player.getUniqueId());
    }

    private void guideGuests() {
        for(Player player:Bukkit.getOnlinePlayers()){
            if(!game.joined(player.getUniqueId()) || player.isDead() || player.getGameMode()==GameMode.SPECTATOR)continue;
            contracts.guide(player);
            if(!warm.contains(player.getUniqueId()) || state.kind()!=Kind.BLIZZARD || !available(Kind.BLIZZARD)
                || player.getWorld()!=sites.get(Kind.BLIZZARD).location().getWorld() || raid.test(player.getLocation()))continue;
            Location here=player.getLocation();
            for(double[] xyz:TeaTrail.PATH){
                Location mark=new Location(here.getWorld(),xyz[0],xyz[1]+0.3,xyz[2]);
                if(here.distanceSquared(mark)<=144 && !raid.test(mark))
                    player.spawnParticle(Particle.FLAME,mark,3,0.12,0.09,0.12,0);
            }
        }
    }

    boolean busy(){return tree.live() || state.kind()!=null;}
    private boolean raidBusy(){return game.raidWarning()>0 || game.raidRemaining()>0;}

    String phaseLine(){
        return phases==null || !game.running() ? "" : (active.getAsBoolean()?"":"Пауза · ")+phases.line(game.remaining());
    }

    private void middle(int window){
        var options=sites.keySet().stream().filter(this::available).filter(k->k.seconds<=window).toList();
        if(!options.isEmpty()){
            Kind selected=options.get(random.nextInt(options.size()));
            start(selected,selected.seconds);
        } else if(available(Kind.CARAVAN)){
            start(Kind.CARAVAN,window);
        } else announce.accept("Середина · продолжай контракт, площадки событий недоступны.");
    }

    void tick(int festivalRemaining,boolean raidAtStart) {
        if(state.kind()!=Kind.BLIZZARD || state.remaining()>1)guideGuests();
        contracts.refresh();
        if(festivalRemaining==phases.middleAt() && !busy() && !raidAtStart && !raidBusy()){
            middle(phases.phaseLeft(festivalRemaining));
            return;
        }
        if(festivalRemaining==phases.lastAt())announce.accept("К ёлке · "+MatchPhases.Phase.LAST.instruction);
        if(tree.live()) { tree.tick(); return; }
        Kind current = state.kind();
        if (current!=null) {
            if (state.tick()) {
                warm.clear();
                found.clear();
                hide();

                announce.accept(current.label+" · время вышло.");
            } else {
                refresh();
                if (state.remaining()%2==0) {
                    if (current==Kind.BLIZZARD) showTracks();
                    if (current==Kind.TOWER && !state.towerTaken()) showSignal();
                }
            }
            return;
        }
    }

    String clockText() {
        if(tree.live()) return tree.timer();
        Kind kind = state.kind();
        if (kind==null) return "";
        return kind.label+" · "+state.remaining()+" с";
    }

    private String description() {
        Site site = sites.get(state.kind());
        return clockText()+". "+site.direction()+". "+site.risk()+".";
    }

    void brief(Player player) {
        contracts.brief(player);
        if(tree.live()) tree.brief(player);
        if (state.kind()!=null) say(player,description());
    }

    void refresh() {
        contracts.refresh();
        if(tree.live()) { if(active.getAsBoolean()) tree.refresh(); return; }
        Kind kind = state.kind();
        if (!active.getAsBoolean() || kind==null) return;
        Site site = sites.get(kind);
        if(kind==Kind.CARAVAN) {
            flags.removeIf(flag -> !flag.isValid());
            if(flags.isEmpty() && site.location().getChunk().isLoaded()) {
                for(int i=-2;i<=2;i++) {
                    var color=i%2==0 ? Material.RED_WOOL : Material.WHITE_WOOL;
                    flags.add(site.location().getWorld().spawn(site.location().clone().add(i*0.63,2.4,-0.5),
                        org.bukkit.entity.BlockDisplay.class,flag -> {
                            flag.setPersistent(false);
                            flag.setBlock(color.createBlockData());
                            flag.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(),
                                new org.joml.Quaternionf(),new org.joml.Vector3f(0.5f,0.6f,0.08f),new org.joml.Quaternionf()));
                        }));
                }
            }
        }
        Point point = site.marker();
        markers.configure(point,site.location());
        markers.refresh();
        Component label = point.label.append(Component.newline())
            .append(Component.text(state.towerTaken() ? "Талон уже забрали" : site.risk(),NamedTextColor.WHITE))
            .append(Component.newline()).append(Component.text(clockText(),NamedTextColor.AQUA));
        markers.eventLabel(point,label);
    }

    void hide() {
        contracts.hide();
        tree.hide();
        flags.forEach(org.bukkit.entity.Entity::remove);
        flags.clear();
        markers.remove();
        clicks.clear();
    }

    void reset() {
        contracts.reset();
        warm.clear();
        found.clear();
        hide();
        tree.reset();
        state.reset();
        phases=null;
    }

    void begin(int duration) {
        reset();
        phases=new MatchPhases(duration);
    }

    private void showSignal() {
        World world = sites.get(Kind.TOWER).location().getWorld();
        Location signal = new Location(world,1774.5,81.7,-1714.5);
        for (Player player : world.getNearbyPlayers(signal,35)) {
            for(int h=1;h<=6;h++) player.spawnParticle(Particle.END_ROD,signal.clone().add(0,h,0),1,0,0,0,0);
            player.spawnParticle(Particle.END_ROD,signal,5,0.12,1.0,0.12,0.005);
        }
    }

    private void showTracks() {
        for (Location track : tracks) {
            World world = track.getWorld();
            for (Player player : world.getNearbyPlayers(track,14)) {
                if (player.getGameMode()==GameMode.SPECTATOR) continue;
                Location snow = track.clone().add(0,0.17,0);
                player.spawnParticle(Particle.SNOWFLAKE,snow,2,0.18,0.09,0.18,0);
            }
        }
    }

    @EventHandler public void onInteract(PlayerInteractEntityEvent event) {
        if(tree.live() && active.getAsBoolean() && event.getHand()==EquipmentSlot.HAND
            && event.getPlayer().getGameMode()!=GameMode.SPECTATOR && !(event instanceof PlayerInteractAtEntityEvent)
            && tree.click(event.getPlayer(),event.getRightClicked())) { event.setCancelled(true); return; }
        Point marker = markers.identify(event.getRightClicked());
        if (marker==null) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        Kind kind = state.kind();
        if (kind==null || !active.getAsBoolean() || !available(kind)
            || player.getGameMode()==GameMode.SPECTATOR
            || !clicks.accept(player.getUniqueId(),event.getHand()==EquipmentSlot.HAND,Bukkit.getCurrentTick())) return;
        Site site = sites.get(kind);
        if (!Festival.matches(player,site.location(),null) || raid.test(player.getLocation())) return;
        enroll.accept(player);
        var result = state.claim(player.getUniqueId(),() -> deliver(player,kind));
        switch (result) {
            case CLOSED -> say(player,"Событие закончилось.");
            case USED -> say(player,"Ты уже получил награду этого события.");
            case TAKEN -> say(player,"Талон башни уже забрали.");
            case GRANTED -> {
                if(kind==Kind.BLIZZARD){
                    found.add(player.getUniqueId());
                    warm.remove(player.getUniqueId());
                }
                say(player,switch (kind) {
                    case BLIZZARD -> "Снежный схрон: +3 монеты.";
                    case CARAVAN -> "Караван: 3 хлеба за 1 монету.";
                    case TOWER -> "Сигнал башни: редкий талон на подсказку.";
                });
                if (kind==Kind.TOWER) {
                    announce.accept("Огонь башни гаснет. Единственный талон уже нашли.");
                    refresh();
                }
            }
            case BLOCKED -> { } // The caravan explains the rejected trade.
        }
    }

    @EventHandler public void onInteractAt(PlayerInteractAtEntityEvent event) { onInteract(event); }

    private boolean deliver(Player player,Kind kind) {
        var id = player.getUniqueId();
        return switch (kind) {
            case BLIZZARD -> game.grantEventCoins(id,CACHE_COINS);
            case TOWER -> game.grantEventVoucher(id);
            case CARAVAN -> {
                var purchase = game.buyCaravan(id,() -> FestivalItems.deliver(player.getInventory(),
                    FestivalItems.named(Material.BREAD,CARAVAN_BREAD,"Хлеб из пекарни")));
                if (purchase==FestivalGame.Purchase.FUNDS) say(player,"Каравану нужна одна монета.");
                if (purchase==FestivalGame.Purchase.SPACE) say(player,"Нет места для хлеба. Монета сохранена.");
                yield purchase==FestivalGame.Purchase.BOUGHT;
            }
        };
    }

    private static void say(Player player,String text) { player.sendMessage(Component.text(text)); }
}





