package groundwork;

import java.io.IOException;
import java.util.*;
import net.minecraft.commands.Commands;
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
    private ServerLevel arena;
    private long scheduled, announcement, started;
    private boolean running;

    Arena(Integrated mod) { this.mod=mod; }
    ServerLevel level() { return arena; }
    boolean active() { return running; }
    private long now() { return mod.server.getTickCount(); }
    private List<ServerPlayer> players() { return mod.server.getPlayerList().getPlayers(); }

    void start() throws IOException {
        arena = mod.server.getLevel(KEY);
        if (arena==null) throw new IOException("Missing ice sprint dimension");
        var old = mod.store.view().getCompoundOrEmpty("event");
        if (old.getStringOr("phase","").equals("active")) {
            endState(null);
            System.out.println("LUCKY EVENT interrupted; queued original states for return");
        }
        schedule();
    }

    private CompoundTag event() { return mod.store.view().getCompoundOrEmpty("event"); }
    private CompoundTag states() { return event().getCompoundOrEmpty("players"); }
    boolean pending(ServerPlayer p) { return states().contains(p.getStringUUID()); }

    void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("luckyevent")
            .requires(source -> source.source==source.getServer())
            .then(Commands.literal("start").executes(context -> mod.ready() && announce()?1:0))
            .then(Commands.literal("cancel").executes(context -> {
                if (!mod.ready()) return 0;
                announcement=0;
                if (running) finish(null,"Ледовый забег отменён.");
                schedule();
                return 1;
            })));
    }

    private List<ServerPlayer> roster() {
        return players().stream().filter(Integrated::survival).filter(p -> !p.isRemoved()).toList();
    }

    private boolean announce() {
        if (running || announcement>0 || roster().size()<mod.settings.minimum()) return false;
        announcement = now()+20L*mod.settings.warning();
        chat("Ледовый забег через "+mod.settings.warning()+" сек. Все выжившие отправятся на лёд; вещи и место сохранятся.");
        return true;
    }

    private void schedule() {
        scheduled = mod.settings.interval()==0?Long.MAX_VALUE:now()+mod.settings.interval()*20L;
    }

    void tick() {
        if (running) {
            score();
            return;
        }
        if (announcement>0 && now()>=announcement) {
            announcement=0;
            begin();
        } else if (announcement==0 && now()>=scheduled) {
            if (!announce()) scheduled=now()+20*60;
        }
    }

    private void begin() {
        var participants = roster();
        if (participants.size()<mod.settings.minimum() || participants.size()>12 || participants.stream().anyMatch(p ->
                !p.isAlive() || p.isSleeping() || p.isPassenger() || p.isChangingDimension() || pending(p)
                || combat.getOrDefault(p.getUUID(),-100000L)+mod.settings.combatDelay()*20L>now())) {
            chat("Забег отложен. Нужны готовые игроки вне боя.");
            schedule();
            return;
        }
        var next = mod.store.edit();
        var state = new CompoundTag();
        state.putString("id",UUID.randomUUID().toString());
        state.putString("phase","active");
        var saved = states().copy(); // Offline participants of earlier events retain their original snapshots.
        state.put("players",saved);
        next.put("event",state);
        for (var p : participants) {
            p.closeContainer();
            var record = new CompoundTag();
            record.putString("id",state.getStringOr("id",""));
            record.putString("dimension",p.level().dimension().location().toString());
            record.putDouble("x",p.getX());
            record.putDouble("y",p.getY());
            record.putDouble("z",p.getZ());
            record.putFloat("yaw",p.getYRot());
            record.putFloat("pitch",p.getXRot());
            record.put("snapshot",SurvivalStore.snapshot(p));
            saved.put(p.getStringUUID(),record);
        }
        try {
            course(participants.size());
            mod.store.commit(next);
            running=true;
            started=now();
            crossed.clear();
            withdrew.clear();
            int lane=0;
            for (var p : participants) {
                p.getInventory().clearContent();
                p.removeAllEffects();
                p.setHealth(p.getMaxHealth());
                p.setGameMode(GameType.ADVENTURE);
                p.teleportTo(arena,lane++*3+1.5,FLOOR+1,1.5,Set.of(),0,0,true);
                p.inventoryMenu.broadcastFullState();
            }
            chat("Старт! Беги по своей полосе через голубую черту к золотому финишу.");
            System.out.println("LUCKY EVENT START runners="+participants.size());
        } catch (IOException | RuntimeException failure) {
            mod.fail(failure);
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
        state.putString("phase","return");
        if (winner!=null && mod.settings.prize()>0)
            Integrated.grant(next,"event-"+state.getStringOr("id",""),winner.getUUID(),mod.settings.prize());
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

    private void restore(ServerPlayer p) throws IOException {
        var record = states().getCompoundOrEmpty(p.getStringUUID());
        String id = record.getStringOr("id","");
        if (id.isEmpty()) throw new IOException("Invalid recovery id");
        if (!p.getPersistentData().getStringOr("lucky_restored","").equals(id)) {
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
        if (pending(p)) try { restore(p); } catch (Exception failure) {
            p.connection.disconnect(Component.literal("Возврат сохранён. Администратор проверяет хранилище."));
            mod.fail(failure);
            return false;
        }
        return true;
    }

    void leave(ServerPlayer p) { if(running) withdrew.add(p.getUUID()); }
    void shutdown() { if (running) finish(null,"Забег прерван остановкой сервера."); }

    private void chat(String text) {
        mod.server.getPlayerList().broadcastSystemMessage(Component.literal(text),false);
    }
    void damage(LivingIncomingDamageEvent event) {
        if (!mod.ready()) return;
        if (running || event.getEntity().level()==arena) event.setCanceled(true);
        else if (!event.isCanceled() && event.getSource().getEntity() instanceof ServerPlayer a
                && event.getEntity() instanceof ServerPlayer b && a!=b) {
            combat.put(a.getUUID(),now());
            combat.put(b.getUUID(),now());
        }
    }
    void breakBlock(BlockEvent.BreakEvent event) { if (mod.ready() && (running || event.getLevel()==arena)) event.setCanceled(true); }
    void place(BlockEvent.EntityPlaceEvent event) { if (mod.ready() && (running || event.getLevel()==arena)) event.setCanceled(true); }
    void useBlock(PlayerInteractEvent.RightClickBlock event) { if (mod.ready() && running) event.setCanceled(true); }
    void useItem(PlayerInteractEvent.RightClickItem event) { if (mod.ready() && running) event.setCanceled(true); }
    void hit(AttackEntityEvent event) { if (mod.ready() && running) event.setCanceled(true); }
}
