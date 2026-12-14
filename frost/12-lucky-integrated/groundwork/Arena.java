package groundwork;

import java.io.IOException;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

final class Arena {
    private static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION,
        ResourceLocation.parse("luckygroundwork:arena"));
    private static final int FLOOR = 100;
    private static final int TURN = 17;
    private static final int FINISH = 31;
    private final Integrated mod;
    private final Map<UUID,Long> combat = new HashMap<>();
    private final Set<UUID> crossed = new HashSet<>();
    private final Set<UUID> withdrew = new HashSet<>();
    private final Set<UUID> signedUp = new HashSet<>();
    private final Set<UUID> readyGuests = new HashSet<>();
    private ServerLevel arena;
    private long scheduled, announcement, started;
    private boolean running, paused;

    Arena(Integrated mod) { this.mod=mod; }
    ServerLevel level() { return arena; }
    boolean active() { return running || paused; }
    boolean inviting() { return announcement>0; }
    private long now() { return mod.server.getTickCount(); }
    private List<ServerPlayer> players() { return mod.server.getPlayerList().getPlayers(); }

    void start(boolean freshWorld) throws IOException {
        arena = mod.server.getLevel(KEY);
        if (arena==null) throw new IOException("Missing ice sprint dimension");
        schedule();
        var old = mod.store.view().getCompoundOrEmpty("event");
        WinterLodge.build(arena);
        paused = old.getStringOr("phase","").equals("pause");
        if (paused) System.out.println("FROST PAUSE RESTORED");
        if (old.getStringOr("phase","").equals("active")) {
            endState(null);
            System.out.println("LUCKY EVENT interrupted; queued original states for return");
        }
        if (freshWorld && mod.settings.startInLobby()) {
            saveGroup(List.of(),"pause");
            paused=true;
            System.out.println("FROST PAUSE START guests=0");
        }
    }

    private CompoundTag event() { return mod.store.view().getCompoundOrEmpty("event"); }
    private CompoundTag states() { return event().getCompoundOrEmpty("players"); }
    boolean pending(ServerPlayer p) { return states().contains(p.getStringUUID()); }

    void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("luckyevent")
            .requires(source -> source.source==source.getServer() && source.getEntity()==null)
            .then(Commands.literal("start").executes(context -> {
                if (mod.ready() && announce()) return 1;
                context.getSource().sendFailure(Component.literal("Нужны свободная арена и достаточно игроков в выживании."));
                return 0;
            }))
            .then(Commands.literal("cancel").executes(context -> {
                if (!mod.ready() || paused) return 0;
                if (announcement>0) chat("Запись на забег отменена.");
                clearInvitation();
                if (running) finish(null,"Ледовый забег отменён.");
                schedule();
                return 1;
            })));
        event.getDispatcher().register(Commands.literal("race")
            .then(Commands.literal("join").executes(context -> signUp(context.getSource().getPlayerOrException(),true)))
            .then(Commands.literal("leave").executes(context -> signUp(context.getSource().getPlayerOrException(),false))));
        event.getDispatcher().register(Commands.literal("frost")
            .executes(context -> {
                context.getSource().sendSuccess(() -> Component.literal(status()),false);
                return 1;
            })
            .then(Commands.literal("status").executes(context -> {
                context.getSource().sendSuccess(() -> Component.literal(status()),false);
                return 1;
            }))
            .then(Commands.literal("pause").requires(source -> source.source==source.getServer() && source.getEntity()==null)
                .executes(context -> pause()))
            .then(Commands.literal("resume").requires(source -> source.source==source.getServer() && source.getEntity()==null)
                .executes(context -> resume()))
            .then(Commands.literal("ready").executes(context -> toggleReady(context.getSource().getPlayerOrException()))));
    }

    private static MutableComponent button(String label,String command) {
        return Component.literal(" ["+label+"]").withStyle(style -> style.withColor(ChatFormatting.AQUA)
            .withUnderlined(true).withClickEvent(new ClickEvent.RunCommand(command)));
    }

    private String status() {
        if (!mod.ready()) return "FROST WAR • сервер ещё не готов.";
        if (paused) return "Общий перерыв • готовы "+readyGuests.size()+" из "+players().size()+". /frost ready";
        if (running) return "Ледовый забег • осталось "+Math.max(0,mod.settings.limit()-(now()-started)/20)+" сек.";
        if (announcement>0) return "Забег • записались "+signedUp.size()+" из "+roster().size()+". /race join или /race leave";
        if (mod.winter.active()) return mod.winter.summary();
        return "Выживание • в игре "+players().size()+". Монеты из Lucky Blocks принимает торговец под красным навесом.";
    }

    private int signUp(ServerPlayer player,boolean join) {
        if (!mod.ready() || announcement==0 || !Integrated.survival(player)) {
            player.sendSystemMessage(Component.literal("Запись на забег сейчас недоступна."));
            return 0;
        }
        if (join) signedUp.add(player.getUUID());
        else signedUp.remove(player.getUUID());
        player.sendSystemMessage(Component.literal(join ? "Ты в списке участников. Отменить запись — /race leave."
            : "Запись отменена. Ты остаёшься в выживании."));
        System.out.println("LUCKY EVENT SIGNED count="+signedUp.size());
        return 1;
    }

    private void clearInvitation() {
        announcement=0;
        signedUp.clear();
    }

    private List<ServerPlayer> roster() {
        return players().stream().filter(Integrated::survival).filter(p -> !p.isRemoved()).toList();
    }

    private boolean announce() {
        if (active() || announcement>0 || mod.winter.active() || roster().size()<mod.settings.minimum()) return false;
        announcement = now()+20L*mod.settings.warning();
        var invite=Component.literal("Ледовый забег через "+mod.settings.warning()+
            " сек. Выживание приостановится только с согласия всех. /race join")
            .append(button("Участвовать","/race join")).append(button("Отозвать согласие","/race leave"));
        mod.server.getPlayerList().broadcastSystemMessage(invite,false);
        System.out.println("LUCKY EVENT INVITE");
        return true;
    }

    private void schedule() {
        scheduled = mod.settings.interval()==0?Long.MAX_VALUE:now()+mod.settings.interval()*20L;
    }

    void tick() {
        if (paused) {
            if (now()%20==0) checkLodge();
            return;
        }
        if (running) {
            score();
            return;
        }
        if (announcement>0 && now()>=announcement) {
            begin();
        } else if (announcement==0 && now()>=scheduled) {
            if (!announce()) scheduled=now()+20*60;
        }
    }

    private void begin() {
        var participants = roster();
        boolean unanimous = participants.stream().allMatch(p -> signedUp.contains(p.getUUID()));
        clearInvitation();
        if (!unanimous) {
            chat("Забег пропускаем. Не все записались, выживание продолжается.");
            System.out.println("LUCKY EVENT SKIPPED");
            schedule();
            return;
        }
        if (participants.size()<mod.settings.minimum() || participants.size()>12 || participants.stream().anyMatch(p ->
                !canTransfer(p)
                || combat.getOrDefault(p.getUUID(),-100000L)+mod.settings.combatDelay()*20L>now())) {
            chat("Забег отложен. Нужны готовые игроки вне боя.");
            schedule();
            return;
        }
        try {
            course(participants.size());
            saveGroup(participants,"active");
            running=true;
            started=now();
            crossed.clear();
            withdrew.clear();
            int lane=0;
            for (var p : participants) {
                prepareGuest(p);
                if (!p.teleportTo(arena,lane++*3+1.5,FLOOR+1,1.5,Set.of(),0,0,true))
                    throw new IOException("Could not enter sprint");
                p.resetFallDistance();
            }
            chat("Старт! Беги по своей полосе через голубую черту к золотому финишу.");
            System.out.println("LUCKY EVENT START runners="+participants.size());
        } catch (IOException | RuntimeException failure) {
            mod.fail(failure);
        }
    }

    private boolean canTransfer(ServerPlayer player) {
        return Integrated.survival(player) && player.isAlive() && !player.isRemoved() && !player.isSleeping()
            && !player.isPassenger() && !player.isVehicle() && !player.isChangingDimension()
            && player.level()!=arena && !pending(player);
    }

    private void saveGroup(List<ServerPlayer> participants,String phase) throws IOException {
        var next = mod.store.edit();
        var state = SurvivalStore.child(next,"event");
        state.putString("id",UUID.randomUUID().toString());
        state.putString("phase",phase);
        state.putLong("startedAt",System.currentTimeMillis()/1000);
        if (phase.equals("pause")) {
            long remaining = announcement>0 ? mod.settings.interval()*20L : Math.max(1,scheduled-now());
            state.putLong("remaining",remaining);
        }
        // Retain original snapshots of disconnected players from earlier sessions.
        for (var player : participants) saveGuest(state,player);
        // Closing a menu can move the carried stack into the world. Flush that world and
        // the player files before publishing the snapshots and clearing inventories.
        if (!participants.isEmpty() && !mod.server.saveEverything(false,true,true))
            throw new IOException("Unable to save survival world before transfer");
        mod.store.commit(next);
    }

    private void saveGuest(CompoundTag state,ServerPlayer player) throws IOException {
        if (!canTransfer(player)) throw new IOException("Player not available for transfer");
        player.closeContainer();
        var record = new CompoundTag();
        record.putString("id",state.getStringOr("id",""));
        record.putString("dimension",player.level().dimension().location().toString());
        record.putDouble("x",player.getX());
        record.putDouble("y",player.getY());
        record.putDouble("z",player.getZ());
        record.putFloat("yaw",player.getYRot());
        record.putFloat("pitch",player.getXRot());
        record.put("snapshot",SurvivalStore.snapshot(player));
        SurvivalStore.child(state,"players").put(player.getStringUUID(),record);
    }

    private void prepareGuest(ServerPlayer player) throws IOException {
        if (!pending(player)) throw new IOException("Missing guest snapshot");
        player.getInventory().clearContent();
        player.removeAllEffects();
        player.clearFire();
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.setGameMode(GameType.ADVENTURE);
        if (player.gameMode()!=GameType.ADVENTURE) throw new IOException("Could not isolate guest");
        player.inventoryMenu.broadcastFullState();
    }

    private int pause() {
        if (!mod.ready() || paused) return 0;
        var group=List.copyOf(players());
        boolean available = running ? group.stream().allMatch(this::pending) : group.stream().allMatch(this::canTransfer);
        if (!available) {
            System.out.println("FROST PAUSE WAIT: players must be alive, awake, in survival and off vehicles or portals");
            return 0;
        }
        try {
            if (running) {
                // Never replace a survival snapshot with the runner's empty arena inventory.
                var next=mod.store.edit();
                var state=SurvivalStore.child(next,"event");
                state.putString("phase","pause");
                state.putLong("remaining",mod.settings.interval()*20L);
                mod.store.commit(next);
                running=false;
                chat("Общий перерыв. Забег завершён без приза.");
            } else {
                saveGroup(group,"pause");
            }
            clearInvitation();
            readyGuests.clear();
            paused=true;
            for (var player : group) enterLodge(player);
            System.out.println("FROST PAUSE START guests="+group.size());
            return 1;
        } catch (IOException | RuntimeException failure) {
            mod.fail(failure);
            return 0;
        }
    }

    private void enterLodge(ServerPlayer player) throws IOException {
        prepareGuest(player);
        WinterLodge.enter(player,arena);
        player.sendSystemMessage(Component.literal("Зимняя резиденция • выживание на паузе. Вещи и место сохранены. "+
            "До старта можно пройти ледовую дорожку слева от ёлки. Готовность — /frost ready.")
            .append(button("Готов","/frost ready")));
    }

    private void checkLodge() {
        try {
            for (var guest : players()) {
                if (!pending(guest) || guest.hasDisconnected()) continue;
                if (!WinterLodge.contains(guest)) WinterLodge.enter(guest,arena);
                guest.getFoodData().setFoodLevel(20);
                guest.displayClientMessage(Component.literal("Общий перерыв • готовы "+readyGuests.size()+"/"+players().size()
                    +(readyGuests.contains(guest.getUUID()) ? " • вы готовы" : " • /frost ready")),true);
            }
        } catch (IOException | RuntimeException failure) {
            mod.fail(failure);
        }
    }

    private int toggleReady(ServerPlayer player) {
        if (!paused || !pending(player)) {
            player.sendSystemMessage(Component.literal("Готовность отмечают во время общего перерыва."));
            return 0;
        }
        boolean ready=readyGuests.add(player.getUUID());
        if (!ready) readyGuests.remove(player.getUUID());
        chat(player.getGameProfile().getName()+(ready ? " готов." : " снял готовность.")+
            " Готовы "+readyGuests.size()+" из "+players().size()+".");
        System.out.println("FROST READY count="+readyGuests.size());
        return 1;
    }

    private int resume() {
        if (!mod.ready() || !paused) return 0;
        try {
            long remaining=event().getLongOr("remaining",mod.settings.interval()*20L);
            endState(null);
            paused=false;
            readyGuests.clear();
            for (var guest : List.copyOf(players())) {
                if (pending(guest)) {
                    restore(guest);
                    mod.recovery.tryKit(guest);
                }
            }
            scheduled=mod.settings.interval()==0 ? Long.MAX_VALUE : now()+Math.clamp(remaining,1,mod.settings.interval()*20L);
            chat("Выживание возобновлено! За каменной кромкой укрытия можно строить и сражаться.");
            System.out.println("FROST PAUSE END");
            return 1;
        } catch (IOException | RuntimeException failure) {
            mod.fail(failure);
            return 0;
        }
    }

    private void course(int lanes) {
        for (int x=0;x<=lanes*3;x++)for (int z=0;z<=FINISH+2;z++) {
            var floor = z==FINISH ? Blocks.GOLD_BLOCK : z==TURN ? Blocks.CYAN_CONCRETE : Blocks.PACKED_ICE;
            arena.setBlockAndUpdate(new BlockPos(x,FLOOR,z),floor.defaultBlockState());
            if (x%3==0 || z==0 || z==FINISH+2)
                for (int y=1;y<=3;y++) arena.setBlockAndUpdate(new BlockPos(x,FLOOR+y,z),Blocks.GLASS.defaultBlockState());
            else if ((z+3)%7==0 && z!=TURN && z<FINISH) {
                arena.setBlockAndUpdate(new BlockPos(x,FLOOR+1,z),Blocks.SNOW_BLOCK.defaultBlockState());
            }
        }
    }

    private void score() {
        var eligible = players().stream().filter(p -> p.level()==arena && pending(p)
            && !withdrew.contains(p.getUUID())).toList();
        if (eligible.isEmpty()) { finish(null,"Забег остановлен: участники вышли."); return; }
        var finished = new ArrayList<ServerPlayer>();
        for (var p : eligible) {
            if (p.getY()<FLOOR || p.getZ()<0 || p.getZ()>FINISH+3) {
                int lane = Math.max(0,Math.min(11,p.blockPosition().getX()/3));
                p.teleportTo(arena,lane*3+1.5,FLOOR+1,1.5,Set.of(),0,0,true);
                crossed.remove(p.getUUID());
            }
            if (p.getZ()>=TURN && p.getZ()<TURN+2 && p.getY()<FLOOR+5) crossed.add(p.getUUID());
            if (crossed.contains(p.getUUID()) && p.getZ()>=FINISH && p.getY()<FLOOR+5) finished.add(p);
        }
        if (finished.size()==1)
            finish(finished.getFirst(),"Победитель забега — "+finished.getFirst().getGameProfile().getName()+".");
        else if (finished.size()>1) finish(null,"Ничья: несколько участников финишировали одновременно.");
        else if (now()-started>=mod.settings.limit()*20L) finish(null,"Время вышло. Все возвращаются.");
        else if ((now()-started)%20==0) {
            long seconds=mod.settings.limit()-(now()-started)/20;
            for (var p:eligible) p.displayClientMessage(Component.literal("Ледовый забег • "+seconds+" сек."),true);
        }
    }

    private void endState(ServerPlayer winner) throws IOException {
        var next = mod.store.edit();
        var state = SurvivalStore.child(next,"event");
        long start=state.getLongOr("startedAt",0);
        if (start>0) {
            long elapsed=Math.max(0,System.currentTimeMillis()/1000-start);
            next.putLong("frozenSeconds",next.getLongOr("frozenSeconds",0)+elapsed);
        }
        state.putString("phase","return");
        if (winner!=null) {
            mod.stats.add(next,winner.getUUID(),WinterStats.Score.RACES,1);
            if (mod.settings.prize()>0)
                mod.grant(next,"event-"+state.getStringOr("id",""),winner.getUUID(),mod.settings.prize());
        }
        mod.store.commit(next);
    }

    private void finish(ServerPlayer winner,String message) {
        try {
            endState(winner);
            running=false;
            for (var p : List.copyOf(players())) if (pending(p)) restore(p);
            chat(message);
            System.out.println("LUCKY EVENT RETURN winner="+(winner==null?"none":winner.getGameProfile().getName()));
            schedule();
        } catch (IOException | RuntimeException failure) {
            mod.fail(failure);
        }
    }

    private boolean alreadyRestored(ServerPlayer player) {
        String id=states().getCompoundOrEmpty(player.getStringUUID()).getStringOr("id","");
        return !id.isEmpty() && id.equals(player.getPersistentData().getStringOr("lucky_restored",""));
    }

    private void restore(ServerPlayer p) throws IOException {
        var record = states().getCompoundOrEmpty(p.getStringUUID());
        String id = record.getStringOr("id","");
        if (id.isEmpty()) throw new IOException("Invalid recovery id");
        if (!alreadyRestored(p)) {
            var key = ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(record.getStringOr("dimension","")));
            var destination = mod.server.getLevel(key);
            if (destination==null || destination==arena) throw new IOException("Original dimension unavailable");
            p.load(TagValueInput.create(ProblemReporter.DISCARDING,p.registryAccess(),
                record.getCompoundOrEmpty("snapshot")));
            p.setGameMode(GameType.SURVIVAL);
            if (!p.teleportTo(destination,record.getDoubleOr("x",0),record.getDoubleOr("y",64),record.getDoubleOr("z",0),
                    Set.of(),record.getFloatOr("yaw",0),record.getFloatOr("pitch",0),true))
                throw new IOException("Could not return player");
            p.getPersistentData().putString("lucky_restored",id);
            try { SurvivalStore.persist(mod.server,p); }
            catch(IOException failure) {
                p.getPersistentData().remove("lucky_restored");
                throw failure;
            }
            p.inventoryMenu.broadcastFullState();
            p.connection.send(new ClientboundSetHealthPacket(p.getHealth(),p.getFoodData().getFoodLevel(),
                p.getFoodData().getSaturationLevel()));
        }
        var next=mod.store.edit();
        SurvivalStore.child(SurvivalStore.child(next,"event"),"players").remove(p.getStringUUID());
        mod.store.commit(next);
    }

    boolean join(ServerPlayer p) {
        if (running) {
            p.connection.disconnect(Component.literal("Идёт ледовый забег. Войди после его окончания."));
            return false;
        }
        try {
            if (paused) {
                // A crash may leave an older journal entry after the player file was restored.
                // Retire that completed return before taking the snapshot for this break.
                if (alreadyRestored(p)) restore(p);
                if (!pending(p)) {
                    if (!canTransfer(p)) {
                        p.connection.disconnect(Component.literal("Вход в этом состоянии доступен после перерыва."));
                        return false;
                    }
                    var next = mod.store.edit();
                    saveGuest(SurvivalStore.child(next,"event"),p);
                    mod.store.commit(next);
                }
                enterLodge(p);
                return false;
            }
            if (pending(p)) restore(p);
        } catch (Exception failure) {
            p.connection.disconnect(Component.literal("Возврат сохранён. Администратор проверяет хранилище."));
            mod.fail(failure);
            return false;
        }
        return true;
    }

    void leave(ServerPlayer p) {
        if (running) withdrew.add(p.getUUID());
        signedUp.remove(p.getUUID());
        readyGuests.remove(p.getUUID());
    }
    void shutdown() { if (running) finish(null,"Забег прерван остановкой сервера."); }

    private void chat(String text) {
        mod.server.getPlayerList().broadcastSystemMessage(Component.literal(text),false);
    }
    void damage(LivingIncomingDamageEvent event) {
        if (!mod.ready()) return;
        if (active() || event.getEntity().level()==arena) event.setCanceled(true);
        else if (!event.isCanceled() && event.getSource().getEntity() instanceof ServerPlayer a
                && event.getEntity() instanceof ServerPlayer b && a!=b) {
            combat.put(a.getUUID(),now());
            combat.put(b.getUUID(),now());
        }
    }
    void breakBlock(BlockEvent.BreakEvent event) { if (mod.ready() && (active() || event.getLevel()==arena)) event.setCanceled(true); }
    void place(BlockEvent.EntityPlaceEvent event) { if (mod.ready() && (active() || event.getLevel()==arena)) event.setCanceled(true); }
    void useBlock(PlayerInteractEvent.RightClickBlock event) { if (mod.ready() && active()) event.setCanceled(true); }
    void useItem(PlayerInteractEvent.RightClickItem event) { if (mod.ready() && active()) event.setCanceled(true); }
    void hit(AttackEntityEvent event) { if (mod.ready() && active()) event.setCanceled(true); }
}
