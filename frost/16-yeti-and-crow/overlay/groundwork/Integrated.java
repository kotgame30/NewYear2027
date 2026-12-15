package groundwork;

import java.io.IOException;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundInitializeBorderPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class Integrated {
    private boolean crowTowerPending=Boolean.getBoolean("frost.crowTower");
    private boolean banyaPending=Boolean.getBoolean("frost.banya"), banyaReady;
    private static final String VENDOR = "lucky_shelter_vendor";
    private static Integrated current;
    private final Map<BlockPos,String> sites = new HashMap<>();
    private final Map<BlockPos,Broken> candidates = new HashMap<>();
    private record Broken(int tier,UUID player) {}
    MinecraftServer server;
    SurvivalStore store;
    Settings settings;
    final Arena arena = new Arena(this);
    final Recovery recovery = new Recovery(this);
    final MapWarmup warmup = new MapWarmup(this);
    final WinterEvents winter = new WinterEvents(this);
    final WinterStats stats = new WinterStats(this);
    final WildLuck wild = new WildLuck(this);
    final Pacts pacts = new Pacts(this);
    final Relics relics = new Relics(this);
    final Fortune fortune = new Fortune();
    private boolean failed;
    private BlockPos pendingShop;
    private final Map<BlockPos,Integer> fireworks = new HashMap<>();

    Integrated() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(this::start);
        bus.addListener(this::stop);
        bus.addListener(this::tick);
        bus.addListener(this::join);
        bus.addListener(this::dimensionChanged);
        bus.addListener(this::respawned);
        bus.addListener(this::leave);
        bus.addListener(this::interact);
        bus.addListener(this::interactSpecific);
        bus.addListener(this::useBench);
        bus.addListener(EventPriority.LOWEST,this::broken);
        bus.addListener(EventPriority.LOWEST,this::placed);
        bus.addListener(arena::commands);
        bus.addListener(warmup::commands);
        bus.addListener(winter::commands);
        bus.addListener(stats::commands);
        bus.addListener(wild::commands);
        bus.addListener(pacts::commands);
        bus.addListener(relics::use);
        bus.addListener(EventPriority.HIGH,relics::balance);
        bus.addListener(arena::damage);
        bus.addListener(arena::place);
        bus.addListener(arena::breakBlock);
        bus.addListener(arena::useBlock);
        bus.addListener(arena::useItem);
        bus.addListener(arena::hit);
        bus.addListener(recovery::damage);
        bus.addListener(recovery::death);
        bus.addListener(recovery::respawn);
    }

    private void start(ServerStartedEvent event) {
        server = event.getServer();
        var root = server.getWorldPath(LevelResource.ROOT);
        var manifest = root.resolve("lucky-sites.tsv");
        if (server.overworld().getSeed() != 20270101L || server.overworld().getWorldBorder().getSize() != 1700
                || !Files.isRegularFile(manifest)) {
            if (Files.exists(root.resolve("lucky-integrated.nbt"))) fail(new IOException("Map and journal do not match"));
            return;
        }
        try {
            for (String row : Files.readAllLines(manifest).stream().skip(1).toList()) {
                var fields = row.split("\t");
                var pos = new BlockPos(Integer.parseInt(fields[0]),Integer.parseInt(fields[1]),Integer.parseInt(fields[2]));
                if (!server.overworld().getWorldBorder().isWithinBounds(pos) || sites.put(pos,Long.toString(pos.asLong())) != null)
                    throw new IOException("Invalid mapped site");
                if (Integer.parseInt(fields[5])>=3) winter.addSite(pos);
            }
            if (sites.size() != 288) throw new IOException("Expected all 288 mapped sites");
            settings = Settings.load(root.resolve("lucky-integrated.properties"));
            var debug = server.overworld().getGameRules().getRule(GameRules.RULE_REDUCEDDEBUGINFO);
            if (debug.get()!=settings.reducedDebugInfo()) debug.set(settings.reducedDebugInfo(),server);
            boolean freshWorld=Files.notExists(root.resolve("lucky-integrated.nbt"));
            store = new SurvivalStore(server);
            current = this;
            prepareShop();
            arena.start(freshWorld);
            winter.load();
            wild.load();
            // Vanilla mirrors the offset overworld border into the End and the lobby.
            // Keep its diameter but include the End arrival platform, lodge and ice track.
            arena.level().getWorldBorder().setCenter(0,0);
            var end=server.getLevel(Level.END);
            if (end!=null) end.getWorldBorder().setCenter(0,0);
            System.out.println("LUCKY INTEGRATED READY sites="+sites.size()+" offers="+settings.offers().size());
        } catch (Exception failure) {
            // Refuse to load players into a possibly staged arena when its journal cannot be read.
            failed = true;
            server.halt(false);
            error("Startup disabled",failure);
        }
    }

    private void prepareShop() {
        var level = server.overworld();
        var spawn = level.getSharedSpawnPos();
        var pos = new BlockPos(1682,spawn.getY(),-1577);
        level.getChunkAt(pos);
        if (!Groundwork.protects(level,pos) || !level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()
                || !level.getBlockState(pos.below()).isSolidRender(level,pos.below())) throw new IllegalStateException("Shop position obstructed");
        pendingShop=pos;
    }

    private void spawnTrader(BlockPos pos) {
        var level=server.overworld();
        // Loading the terrain does not guarantee that the saved vendor has joined the level yet.
        if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(pos))) return;
        if (Boolean.getBoolean("frost.greenMerchant")) {
            level.getChunkAt(MerchantDock.ANCHOR);
            if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(MerchantDock.ANCHOR))) return;
            level.getChunkAt(MerchantDock.PREVIEW_DOCK);
            if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(MerchantDock.PREVIEW_DOCK))) return;
            try {
                MerchantDock.install(level,VENDOR);
                pendingShop=null;
                return;
            } catch (RuntimeException problem) {
                System.out.println("FROST GREEN MERCHANT unavailable; retaining legacy trader: "+problem.getMessage());
            }
        }
        pendingShop=null;
        for (var entity : level.getEntitiesOfClass(Villager.class,new net.minecraft.world.phys.AABB(pos).inflate(8),
                v -> v.getTags().contains(VENDOR))) {
            entity.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
            return;
        }
        var trader = new Villager(EntityType.VILLAGER,level);
        trader.setUUID(UUID.fromString("ca10cf61-592a-4f69-bee0-8d362925f3fc"));
        trader.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        trader.addTag(VENDOR);
        trader.setNoAi(true);
        trader.setInvulnerable(true);
        trader.setPersistenceRequired();
        trader.setCustomName(Component.literal("Торговец • ПКМ"));
        trader.setCustomNameVisible(true);
        if (!level.addFreshEntity(trader)) throw new IllegalStateException("Shop could not spawn");
    }

    boolean mapped(BlockPos pos) { return sites.containsKey(pos); }

    private void broken(BlockEvent.BreakEvent event) {
        if (!ready() || arena.active() || event.isCanceled() || event.getLevel()!=server.overworld()
                || !(event.getPlayer() instanceof ServerPlayer player) || !survival(player)
                || Fortune.tier(event.getState())<0) return;
        var pos=event.getPos().immutable();
        if (mapped(pos) || wild.site(pos)!=null)
            candidates.putIfAbsent(pos,new Broken(Fortune.tier(event.getState()),player.getUUID()));
    }

    private void placed(BlockEvent.EntityPlaceEvent event) {
        if (!ready() || event.isCanceled() || event.getLevel()!=server.overworld()
                || Fortune.tier(event.getPlacedBlock())<0) return;
        String site = sites.get(event.getPos());
        if (site==null) site=wild.site(event.getPos());
        if (site == null || store.view().getCompound("used").contains(site)) return;
        try {
            var next = store.edit();
            SurvivalStore.child(next,"used").putBoolean(site,true);
            store.commit(next);
            candidates.remove(event.getPos());
        } catch (IOException failure) {
            event.setCanceled(true);
            error("Could not retire replaced lucky site",failure);
        }
    }

    private void rolls() {
        if (candidates.isEmpty()) return;
        var broken = new HashMap<>(candidates);
        candidates.clear();
        for (var entry : broken.entrySet()) {
            var pos = entry.getKey();
            var hit = entry.getValue();
            if (Fortune.tier(server.overworld().getBlockState(pos))>=0) continue;
            String site = sites.get(pos);
            boolean fresh=site==null;
            if (fresh) site=wild.site(pos);
            if (site==null) continue;
            if (store.view().getCompound("used").contains(site)) continue;
            var next = store.edit();
            SurvivalStore.child(next,"used").putBoolean(site,true);
            stats.add(next,hit.player(),WinterStats.Score.BLOCKS,1);
            // Count all rows so changing a cap later cannot reset this world's history.
            var history=SurvivalStore.child(next,"luckyOutcomes");
            var level=server.overworld();
            var outcome=settings.outcomes().pick(hit.tier(),fresh,level.canSeeSky(pos),
                history::getInt,level.random::nextInt);
            history.putInt(outcome.id(),history.getInt(outcome.id())+1);
            boolean won = server.overworld().random.nextInt(1000)<settings.coinOdds();
            if (won) grant(next,"site-"+site,hit.player(),1);
            boolean bonus=!fresh && winter.rush(next,pos,hit.player());
            var progress=pacts.opened(next,hit.player());
            try { store.commit(next); }
            catch (IOException failure) { fail(failure); return; }
            fortune.open(level,pos,hit.tier(),hit.player(),outcome,settings.luckWarning());
            if (bonus) winter.bonusMessage(hit.player());
            if (progress!=null) pacts.report(progress);
            int extra=fresh?settings.wild().newExtra():settings.wild().extra();
            if (outcome.bonus() && level.random.nextInt(100)<extra) relics.drop(pos);
            if (ThreadLocalRandom.current().nextInt(100)<settings.fireworkPercent()) fireworks.put(pos,0);
        }
    }

    // Visual only. Force long-distance particles even outside normal entity tracking range.
    private void tickFireworks() {
        if (fireworks.isEmpty()) return;
        var level=server.overworld();
        fireworks.entrySet().removeIf(entry -> {
            var pos=entry.getKey();
            int step=entry.getValue()+1;
            double x=pos.getX()+0.5, y=pos.getY()+step*3, z=pos.getZ()+0.5;
            for (var viewer:level.players()) level.sendParticles(viewer,ParticleTypes.FIREWORK,true,x,y,z,8,0.12,0.8,0.12,0.03);
            if (step<12) {
                entry.setValue(step);
                return false;
            }
            for (var viewer:level.players()) level.sendParticles(viewer,ParticleTypes.FIREWORK,true,x,y,z,120,0.5,0.5,0.5,0.65);
            for (var viewer:level.players()) level.sendParticles(viewer,new DustParticleOptions(net.minecraft.world.phys.Vec3.fromRGB24(0xffcc33).toVector3f(),3f),true,x,y,z,60,3,3,3,0.1);
            for (var viewer:level.players()) level.sendParticles(viewer,new DustParticleOptions(net.minecraft.world.phys.Vec3.fromRGB24(0x44eeff).toVector3f(),3f),true,x,y,z,60,5,5,5,0.1);
            level.playSound(null,x,y,z,SoundEvents.FIREWORK_ROCKET_BLAST,SoundSource.AMBIENT,5f,1f);
            return true;
        });
    }

    void grant(CompoundTag root,String id,UUID player,int count) {
        stats.add(root,player,WinterStats.Score.COINS,count);
        var grant = new CompoundTag();
        grant.putString("player",player.toString());
        grant.putInt("coins",count);
        SurvivalStore.child(root,"grants").put(id,grant);
    }

    private void deliver(ServerPlayer p) {
        var grants = store.view().getCompound("grants");
        for (String id : Set.copyOf(grants.getAllKeys())) {
            var grant = grants.getCompound(id);
            if (!grant.getString("player").equals(p.getStringUUID())) continue;
            var applied = SurvivalStore.child(p.getPersistentData(),"lucky_paid");
            if (!applied.getBoolean(id)) {
                int count = grant.getInt("coins");
                boolean paid = inventoryTransaction(p, () -> {
                    if (!insert(p,coin(count))) return false;
                    applied.putBoolean(id,true);
                    return true;
                },() -> applied.remove(id));
                if (!paid) continue;
                p.sendSystemMessage(Component.literal("Получено монет: "+count+". Торговец ждёт под красным навесом в центре."));
                System.out.println("LUCKY COIN GRANT "+p.getGameProfile().getName()+" count="+count);
            }
            var next = store.edit();
            SurvivalStore.child(next,"grants").remove(id);
            try { store.commit(next); }
            catch (IOException failure) { error("Grant remains queued",failure); }
        }
    }

    static ItemStack coin(int count) {
        var coin = new ItemStack(Items.GOLD_NUGGET,count);
        var mark = new CompoundTag();
        mark.putBoolean("lucky_coin",true);
        coin.set(DataComponents.CUSTOM_DATA,CustomData.of(mark));
        coin.set(DataComponents.CUSTOM_NAME,Component.literal("Монета удачи"));
        return coin;
    }

    private static boolean isCoin(ItemStack item) {
        return item.is(Items.GOLD_NUGGET) && item.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY)
            .copyTag().getBoolean("lucky_coin");
    }

    static boolean insert(ServerPlayer p,ItemStack item) {
        p.getInventory().add(item);
        return item.isEmpty();
    }

    boolean inventoryTransaction(ServerPlayer p,java.util.function.BooleanSupplier mutate,Runnable undoData) {
        var originals = new ItemStack[Inventory.INVENTORY_SIZE];
        var inventory = p.getInventory();
        var offhand = inventory.getItem(Inventory.SLOT_OFFHAND).copy();
        for (int i=0;i<originals.length;i++) originals[i] = inventory.getItem(i).copy();
        boolean committed = false;
        try {
            if (!mutate.getAsBoolean()) return false;
            SurvivalStore.persist(server,p);
            committed = true;
            return true;
        } catch (IOException failure) {
            error("Player transaction rolled back",failure);
            return false;
        } finally {
            if (!committed) {
                for (int i=0;i<originals.length;i++) inventory.setItem(i,originals[i]);
                inventory.setItem(Inventory.SLOT_OFFHAND,offhand);
                undoData.run();
            }
            p.containerMenu.broadcastFullState();
        }
    }

    private static int balance(ServerPlayer p) {
        int total = 0;
        for (int i=0;i<=Inventory.INVENTORY_SIZE;i++) {
            var stack = spendableSlot(p.getInventory(),i);
            if (isCoin(stack)) total += stack.getCount();
        }
        return total;
    }

    private static ItemStack spendableSlot(Inventory inventory,int index) {
        return inventory.getItem(index==Inventory.INVENTORY_SIZE?Inventory.SLOT_OFFHAND:index);
    }

    private void interact(PlayerInteractEvent.EntityInteract event) {
        if (openShop(event.getEntity(),event.getTarget())) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    private void useBench(PlayerInteractEvent.RightClickBlock event) {
        if(banyaReady && !arena.active() && event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND &&
           event.getEntity() instanceof ServerPlayer p && p.level()==server.overworld() && BathHouse.sit(p,event.getPos())){
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
        }
    }

    private void interactSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (openShop(event.getEntity(),event.getTarget())) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    private boolean openShop(Player actor,net.minecraft.world.entity.Entity target) {
        if (!target.getTags().contains(VENDOR) || !(actor instanceof ServerPlayer p)) return false;
        if (ready() && !arena.active() && survival(p) && p.distanceToSqr(target)<=36 && p.hasLineOfSight(target)
                && !(p.containerMenu instanceof ShopMenu)) {
            if(target instanceof GreenMerchant merchant)merchant.greet();
            p.openMenu(new SimpleMenuProvider((id,inventory,ignored) -> new ShopMenu(id,p,target),
                Component.literal("Лавка • монеты удачи")));
        }
        return true;
    }

    private final class ShopMenu extends ChestMenu {
        private final ServerPlayer player;
        private final net.minecraft.world.entity.Entity trader;
        private long permittedAt;

        ShopMenu(int id,ServerPlayer player,net.minecraft.world.entity.Entity trader) {
            super(MenuType.GENERIC_9x3,id,player.getInventory(),new net.minecraft.world.SimpleContainer(27),3);
            this.player=player;
            this.trader=trader;
            refresh();
        }

        private void refresh() {
            for (int i=0;i<settings.offers().size();i++) {
                var offer = settings.offers().get(i);
                var icon = offer.item().copy();
                icon.set(DataComponents.LORE,new ItemLore(List.of(Component.literal("Цена: "+offer.price()+" монет. ЛКМ — купить."))));
                getContainer().setItem(10+i,icon);
            }
            var purse = new ItemStack(Items.SUNFLOWER);
            purse.set(DataComponents.CUSTOM_NAME,Component.literal("У вас монет: "+balance(player)));
            getContainer().setItem(22,purse);
        }

        @Override public boolean stillValid(Player p) {
            return ready() && !arena.active() && p==player && survival(player)
                && trader.isAlive() && p.level()==trader.level() && p.distanceToSqr(trader)<=36;
        }

        @Override public ItemStack quickMoveStack(Player p,int slot) { return ItemStack.EMPTY; }

        @Override public void clicked(int slot,int button,ClickType type,Player p) {
            if (!stillValid(p) || p.containerMenu!=this || type!=ClickType.PICKUP || button!=0
                    || slot<10 || slot>=10+settings.offers().size()) return;
            long tick = server.overworld().getGameTime();
            if (tick<permittedAt) return;
            permittedAt = tick+8;
            var offer = settings.offers().get(slot-10);
            if (balance(player)<offer.price()) {
                player.sendSystemMessage(Component.literal("Недостаточно монет. Нужно: "+offer.price()+"."));
                return;
            }
            boolean ok = inventoryTransaction(player,() -> {
                int due = offer.price();
                for (int i=0;i<=Inventory.INVENTORY_SIZE && due>0;i++) {
                    var item = spendableSlot(player.getInventory(),i);
                    if (!isCoin(item)) continue;
                    int amount = Math.min(due,item.getCount());
                    item.shrink(amount);
                    due -= amount;
                }
                return insert(player,offer.item().copy());
            },() -> {});
            player.sendSystemMessage(Component.literal(ok?"Куплено: "+offer.item().getHoverName().getString(): "Покупка не прошла. Проверь место в инвентаре."));
            if (ok) System.out.println("LUCKY SHOP PURCHASE "+player.getGameProfile().getName()+" remaining="+balance(player));
            refresh();
            broadcastFullState();
        }
    }

    private void tick(ServerTickEvent.Post event) {
        warmup.tick();
        if (!ready()) return;
        if(crowTowerPending&&!arena.active()){
            try{
                if(CrowTower.ensure(server.overworld()))crowTowerPending=false;
            }catch(RuntimeException refused){
                crowTowerPending=false;
                System.err.println("FROST CROW TOWER unavailable: "+refused.getMessage());
            }
        }
        if(banyaPending&&!arena.active()){
            try{
                if(BathHouse.ensure(server.overworld())){banyaReady=true;banyaPending=false;}
            }catch(RuntimeException refused){
                banyaPending=false;
                System.err.println("FROST BANYA unavailable: "+refused.getMessage());
            }
        }
        if(banyaReady&&!arena.active())BathHouse.warmth(server.overworld());
        if (pendingShop!=null && !arena.active()) {
            try { spawnTrader(pendingShop); }
            catch (RuntimeException failure) { fail(failure); return; }
        }
        rolls();
        if (!ready()) return;
        tickFireworks();
        arena.tick();
        if (ready()) winter.tick();
        if (ready() && !arena.active()) {
            fortune.tick(server.overworld());
            wild.tick();
            pacts.tick();
        }
        if (!arena.active() && !store.view().getCompound("grants").isEmpty() && server.getTickCount()%20==0)
            for (var p : server.getPlayerList().getPlayers()) if (survival(p) && p.isAlive() && !arena.pending(p)) deliver(p);
    }

    private void dimensionChanged(PlayerEvent.PlayerChangedDimensionEvent event) {
        syncBorder(event.getEntity());
    }

    private void respawned(PlayerEvent.PlayerRespawnEvent event) {
        syncBorder(event.getEntity());
    }

    private void syncBorder(Player player) {
        // PlayerList.sendLevelInfo always initializes clients with the overworld border.
        // Leave the Nether alone: both client and server already scale its center by 8.
        if (ready() && player instanceof ServerPlayer p &&
                (p.level()==arena.level() || p.level().dimension()==Level.END))
            p.connection.send(new ClientboundInitializeBorderPacket(p.level().getWorldBorder()));
    }

    private void join(PlayerEvent.PlayerLoggedInEvent event) {
        warmup.cancel("joined");
        if (ready() && event.getEntity() instanceof ServerPlayer p && arena.join(p)) {
            syncBorder(p);
            p.sendSystemMessage(Component.literal("FROST WAR • Укрытие под красным навесом защищено. "+
                "За каменной дорожкой свободная стройка и PvP. Ломай блоки «?» на месте. Бирюзовый чаще даёт сияние, фиолетовый рискованнее. "+
                "Состояние игры — /frost. Личные итоги — /frost stats. Договор на двоих — /pact."));
            recovery.tryKit(p);
            winter.welcome(p);
        }
    }

    private void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (ready() && event.getEntity() instanceof ServerPlayer p) {
            winter.leave(p);
            arena.leave(p);
        }
    }

    private void stop(ServerStoppingEvent event) {
        fireworks.clear();
        fortune.clear();
        warmup.cancel("shutdown");
        if (ready()) arena.shutdown();
        if (ready()) winter.save();
        if (current==this) current=null;
    }

    boolean ready() { return store!=null && !failed; }
    static boolean operational() { return current!=null && current.ready(); }
    static boolean survival(ServerPlayer p) { return p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL; }
    public static boolean freezes(Level level) {
        return current!=null && current.arena.active() && level!=current.arena.level();
    }
    void fail(Exception e) {
        failed=true;
        error("Stopping to protect journal and restore on next startup",e);
        server.halt(false);
    }
    static void error(String message,Exception error) {
        System.err.println("LUCKY INTEGRATED "+message+": "+error);
    }
}
