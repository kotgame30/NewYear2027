package fw.season;

import groundwork.Integrated;
import java.io.IOException;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Campaign integration. Only receipt ids and server-confirmed actors enter the journal. */
@Mod("frostseason")
public final class Season {
    public enum Source { MARKET, FURNACE }
    public record Receipt(UUID id, UUID actor, Source source, long sequence) {}
    public interface Extension {
        /** Idempotent. Also called after a restart to deliver any remaining receipts. */
        void accept(MinecraftServer server, Receipt receipt);
        void open(ServerPlayer viewer);
        default boolean reserved(){return false;}
        default boolean conflicts(int seconds){return reserved();}
    }
    private static final class Book {
        int version=1;
        long cursor;
        Map<UUID,Receipt> receipts=new LinkedHashMap<>();
        boolean has(UUID who, Source kind) {
            for (var entry : receipts.values()) if (entry.actor.equals(who) && entry.source == kind) return true;
            return false;
        }
        void verify() {
            if (version!=1 || cursor<0 || receipts==null || receipts.size()>1024) throw new IllegalStateException("FW30 R01");
            Set<String> used=new HashSet<>();
            receipts.forEach((id,r) -> {
                if (id==null || !id.equals(r.id) || r.actor==null || r.source==null || r.sequence<0 ||
                    r.sequence>cursor || !used.add(r.actor+"/"+r.source)) throw new IllegalStateException("FW30 R02");
            });
        }
    }

    private static final Set<String> warnings=new HashSet<>();
    private static Season instance;
    private static Extension provider;
    private final Map<UUID,Integer> lastPage=new HashMap<>();
    private RecordStore<Book> store;
    private MinecraftServer server;
    private boolean market, bound, pending;
    public Season(IEventBus mod) {
        Pieces.register(mod);
        Bounds.install();
        mod.addListener(Pages::register);
        Games.install(mod);
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOW, this::start);
        bus.addListener(EventPriority.LOW, this::tick);
        bus.addListener(this::smelted);
        bus.addListener(this::commands);
        bus.addListener(this::logout);
        bus.addListener(EventPriority.LOWEST, this::stop);
    }
    public static boolean running(MinecraftServer server) {
        return instance!=null && instance.server==server && !instance.store.failed() &&
            !Boolean.getBoolean("frost.lodge") && Integrated.privateAwards() &&
            !Integrated.freezes(server.overworld()) && server.tickRateManager().runsNormally();
    }
    public static boolean weatherAt(net.minecraft.server.level.ServerLevel level,net.minecraft.world.phys.Vec3 at){
        return RouteGuard.snow(level,at);
    }
    public static net.minecraft.world.phys.Vec3 windAt(net.minecraft.server.level.ServerLevel level,net.minecraft.core.BlockPos at){
        return RouteGuard.airflow(level,at);
    }
    public static boolean free(MinecraftServer server){
        return running(server)&&!groundwork.CampaignLine.occupied(server);
    }
    public static boolean openWindow(MinecraftServer server) {
        if(!free(server))return false;
        for(var p:server.getPlayerList().getPlayers())if(active(p)&&RouteGuard.closedRoute(server.overworld(),p.position()))return false;
        return true;
    }
    static boolean conflicts(int seconds){return provider!=null && provider.conflicts(seconds);}
    static boolean reserved() {
        return provider!=null && provider.reserved();
    }
    public static boolean active(ServerPlayer p) {
        return p!=null && !(p instanceof FakePlayer) && p.getServer()!=null && running(p.getServer()) &&
            p.getServer().getPlayerList().getPlayer(p.getUUID())==p && p.isAlive() && !p.isRemoved() &&
            !p.hasDisconnected() && p.level()==p.getServer().overworld() &&
            p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL && Integrated.questAvailable(p);
    }
    public static void attach(MinecraftServer server, Extension extension) {
        if (instance==null || instance.server!=server || !server.isSameThread() || provider!=null)
            throw new IllegalStateException("FW30 R03");
        provider=Objects.requireNonNull(extension);
        instance.replay();
    }
    public static boolean has(ServerPlayer viewer, Source source) {
        return active(viewer) && instance.store.value().has(viewer.getUUID(),source);
    }
    private void replay() {
        if (provider==null) return;
        try { for (var r : store.value().receipts.values()) provider.accept(server,r); }
        catch (RuntimeException | LinkageError bad) { warn("R04"); }
    }
    private void start(ServerStartedEvent e) {
        if (!e.getServer().isDedicatedServer() || Boolean.getBoolean("frost.lodge") ||
            Boolean.getBoolean("frost.season.off")) return;
        server=e.getServer();
        try {
            store=new RecordStore<>(server.getWorldPath(LevelResource.ROOT),"receipts",Book.class,Book::new,Book::verify);
        } catch (IOException | RuntimeException e1) { warn("R05"); return; }
        instance=this;
        if(Integrated.privateAwards())try{RouteGuard.attach(server);}catch(LinkageError|RuntimeException bad){warn("R12");}
        market=ModList.get().isLoaded("frostmarket");
        bound=false;
        pending=market;
        System.out.println("FW30 READY");
    }
    private void stop(ServerStoppingEvent e) {
        if (server!=e.getServer()) return;
        if (store!=null) {
            store.close();
            if (store.failed()) warn("R06");
        }
        Pages.clear();
        instance=null;
        provider=null;
        server=null;
        store=null;
        lastPage.clear();
        warnings.clear();
    }
    private void tick(ServerTickEvent.Post e) {
        if (e.getServer()!=server || store==null) return;
        store.pump();
        if (store.failed()) { warn("R07"); return; }
        int tick=server.getTickCount();
        if (market && (pending || tick%200==0) && store.writable()) {
            pending=false;
            try {
                if (!bound) {
                    MarketTap.bind(server,()->pending=true);
                    bound=true;
                }
                List<Receipt> page=MarketTap.page(server,store.tail().cursor);
                if (!page.isEmpty()) importPage(page);
            } catch (RuntimeException | LinkageError problem) { warn("R08"); }
        }
        if (tick%200==0) replay();
    }
    private void importPage(List<Receipt> page) {
        Book next=store.edit();
        for (Receipt fact:page) {
            if (fact.sequence!=next.cursor+1) { warn("R09"); return; }
            next.cursor=fact.sequence;
            if (fact.source!=null && !next.has(fact.actor,fact.source) && next.receipts.size()<1024)
                next.receipts.putIfAbsent(fact.id,fact);
        }
        if (store.submit(next,this::replay)) pending=page.size()>=64;
    }
    private void smelted(PlayerEvent.ItemSmeltedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !active(p) || !(p.containerMenu instanceof AbstractFurnaceMenu) ||
            !e.getSmelting().is(Items.COPPER_INGOT) || e.getSmelting().isEmpty() || !store.writable() ||
            store.tail().has(p.getUUID(),Source.FURNACE) || store.tail().receipts.size()>=1024) return;
        Book next=store.edit();
        UUID key=UUID.randomUUID();
        next.receipts.put(key,new Receipt(key,p.getUUID(),Source.FURNACE,0));
        store.submit(next,this::replay);
    }
    static void warn(String code) {
        if (warnings.add(code)) System.err.println("FW30 CHECK "+code);
    }
    private void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            Pages.leave(p);
            lastPage.remove(p.getUUID());
        }
    }
    public static void open(ServerPlayer p) {
        if (!active(p) || p.containerMenu!=p.inventoryMenu || !p.inventoryMenu.getCarried().isEmpty()) return;
        if (provider!=null) {
            try { provider.open(p); }
            catch (RuntimeException | LinkageError problem) { warn("R10"); }
            return;
        }
        neutral(p);
    }
    public static void neutral(ServerPlayer p) {
        if (!active(p)) return;
        String m=has(p,Source.MARKET) ? "Подтверждена" : "Пока нет";
        String f=has(p,Source.FURNACE) ? "Подтверждено" : "Пока нет";
        Pages.show(p,"Путевой лист","Личная сверка\n\nПокупка в лавке     ·     "+m+
            "\nМедный слиток из печи     ·     "+f+
            "\n\nЗдесь отмечается первое действие каждого вида. Закрой лист и продолжай выживание.",
            new Pages.Button("Обновить",Season::neutral));
    }
    private void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("season").executes(c -> {
            var p=c.getSource().getPlayerOrException();
            if (!active(p)) return 0;
            int now=p.getServer().getTickCount();
            if (lastPage.getOrDefault(p.getUUID(),now-10)>now-6) return 0;
            lastPage.put(p.getUUID(),now);
            open(p);
            return 1;
        }));
    }
}
