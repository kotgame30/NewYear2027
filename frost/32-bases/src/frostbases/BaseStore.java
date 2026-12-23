package frostbases;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;

/**
 * One canonical ledger for anchored vaults. Same snapshot/force/atomic-replace protocol as
 * Groundwork SurvivalStore. Never write its journal and never keep a second copy in a node.
 * Every method runs on the server thread. A transfer holds one durable intent until receipt.
 */
final class BaseStore {
    private static final String RECEIPT = "frostbases:last_transfer";
    private static final int FORMAT = 1;
    private final MinecraftServer server;
    private final Path file;
    private final Map<UUID, Base> bases = new LinkedHashMap<>();
    private final Map<Long, List<UUID>> chunks = new HashMap<>();
    private boolean writing, failed;
    long now;
    private long lastPersisted = -1;

    BaseStore(MinecraftServer server) throws IOException {
        this.server = server;
        file = server.getWorldPath(LevelResource.ROOT).resolve("data/frostbases.nbt");
        if (Files.notExists(file)) return;
        CompoundTag root = read(file);
        if (root.getInt("format") != FORMAT || !root.contains("bases", Tag.TAG_LIST))
            throw new IOException("Unsupported or damaged FrostBases ledger");
        now = root.getLong("clock");
        for (Tag row : root.getList("bases", Tag.TAG_COMPOUND)) {
            Base b = Base.read((CompoundTag) row, server.registryAccess());
            if (bases.containsKey(b.id()) || !free(b)) throw new IOException("Duplicate shelter");
            install(b);
        }
        if (root.contains("intent")) recover(root.getCompound("intent"));
    }

    boolean locked() { return failed || writing; }

    Base at(BlockPos pos) {
        List<UUID> ids = chunks.get(ChunkPos.asLong(pos));
        if (ids != null) for (UUID id : ids) {
            Base b = bases.get(id);
            if (b.contains(pos)) return b;
        }
        return null;
    }
    Base owned(UUID user) {
        for (Base b : bases.values()) if (b.owner().equals(user)) return b;
        return null;
    }
    boolean free(Base candidate) {
        return bases.values().stream().noneMatch(b -> b.owner().equals(candidate.owner()) || b.overlaps(candidate));
    }
    void forEach(Consumer<Base> visitor) { bases.values().forEach(visitor); }
    private void install(Base b) {
        if (bases.put(b.id(), b) == null)
            b.chunks(chunk -> chunks.computeIfAbsent(chunk, key -> new ArrayList<>()).add(b.id()));
    }

    private void recover(CompoundTag intent) throws IOException {
        UUID actor = intent.getUUID("player");
        Base after = Base.read(intent.getCompound("after"), server.registryAccess());
        Base before = bases.get(after.id());
        if (before == null || before.revision() + 1 != after.revision() ||
            !before.core().equals(after.core()) || !before.owner().equals(after.owner()))
            throw new IOException("Invalid FrostBases transfer revision");
        CompoundTag player = intent.getBoolean("local") ? server.getWorldData().getLoadedPlayerTag() : read(playerFile(actor));
        if (player == null || !player.getUUID("UUID").equals(actor)) throw new IOException("Missing transfer participant");
        UUID receipt = receipt(player);
        if (intent.getUUID("op").equals(receipt)) install(after);
        else if (!Objects.equals(receipt, receipt(intent))) throw new IOException("Ambiguous FrostBases transfer");
        persist(null, null);
    }

    private static UUID receipt(CompoundTag player) {
        CompoundTag data = player.getCompound("NeoForgeData");
        return data.hasUUID(RECEIPT) ? data.getUUID(RECEIPT) : null;
    }

    void flush() {
        if (locked() || bases.isEmpty() || lastPersisted == now) return;
        try { persist(null, null); }
        catch (IOException e) { throw fail(e); }
    }

    void put(Base next) {
        ensureNext(next);
        try {
            persist(next, null);
            install(next);
        } catch (IOException e) { throw fail(e); }
    }

    private void ensureNext(Base b) {
        Base old = bases.get(b.id());
        if (locked() || !server.isSameThread() || (old == null ? b.revision() != 0 || !free(b)
                : old.revision() + 1 != b.revision() || !old.core().equals(b.core()) || !old.owner().equals(b.owner())))
            throw new IllegalStateException("Stale or concurrent FrostBases operation");
    }

    /** The actor's one affected slot has been checked by the caller. No callbacks or loot drops mid-transfer. */
    UUID transfer(ServerPlayer p, int slot, ItemStack expected, ItemStack replacement, Base next) {
        ensureNext(next);
        if (!ItemStack.matches(expected, p.getInventory().getItem(slot))) throw new IllegalStateException("Stale player slot");
        boolean local = server.isSingleplayerOwner(p.getGameProfile());
        UUID op = UUID.randomUUID();
        writing = true;
        try {
            // Make the preimage durable before exposing the intent, even if the latest autosave was old.
            persistPlayer(p, local);
            CompoundTag intent = new CompoundTag();
            intent.putUUID("op", op); intent.putUUID("player", p.getUUID()); intent.putBoolean("local", local);
            CompoundTag prior = new CompoundTag();
            if (p.getPersistentData().hasUUID(RECEIPT)) prior.putUUID(RECEIPT, p.getPersistentData().getUUID(RECEIPT));
            intent.put("NeoForgeData", prior);
            intent.put("after", next.save(server.registryAccess()));
            persist(null, intent);
            p.getInventory().setItem(slot, replacement.copy());
            p.getInventory().setChanged();
            p.getPersistentData().putUUID(RECEIPT, op);
            persistPlayer(p, local);
            persist(next, null);
            install(next);
            p.inventoryMenu.broadcastChanges();
            return op;
        } catch (Exception e) { throw fail(e); }
        finally { writing = false; }
    }

    private void persistPlayer(ServerPlayer p, boolean local) throws IOException {
        // Vanilla preferentially reads level.dat/Player for the integrated host, not playerdata.
        if (local) {
            server.saveEverything(true, true, true);
            CompoundTag player = read(server.getWorldPath(LevelResource.ROOT).resolve("level.dat"))
                .getCompound("Data").getCompound("Player");
            if (!player.hasUUID("UUID") || !p.getUUID().equals(player.getUUID("UUID")) ||
                !Objects.equals(receipt(player), receipt(p.saveWithoutId(new CompoundTag()))))
                throw new IOException("Integrated owner save not acknowledged");
        } else {
            write(playerFile(p.getUUID()), p.saveWithoutId(new CompoundTag()));
        }
    }

    private Path playerFile(UUID id) { return server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id + ".dat"); }
    private void persist(Base replacement, CompoundTag intent) throws IOException {
        var root = new CompoundTag();
        root.putInt("format", FORMAT); root.putLong("clock", now);
        var list = new ListTag();
        for (Base b : bases.values())
            if (replacement == null || !b.id().equals(replacement.id())) list.add(b.save(server.registryAccess()));
        if (replacement != null) list.add(replacement.save(server.registryAccess()));
        root.put("bases", list);
        if (intent != null) root.put("intent", intent);
        write(file, root);
        lastPersisted = now;
    }
    private IllegalStateException fail(Exception e) {
        failed = true;
        server.halt(false);
        return new IllegalStateException("FrostBases storage unavailable. Stopping to recover the pending transfer.", e);
    }
    private static CompoundTag read(Path file) throws IOException {
        return NbtIo.readCompressed(file, NbtAccounter.create(64L * 1024 * 1024));
    }
    private static void write(Path file, CompoundTag data) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = Files.createTempFile(file.getParent(), ".frostbases-", ".tmp");
        try {
            // Compress in memory first. One write-through block avoids repeatedly flushing the
            // entire Windows volume for tiny NBT fragments while preserving write ordering.
            var compressed = new ByteArrayOutputStream();
            NbtIo.writeCompressed(data, compressed);
            ByteBuffer bytes = ByteBuffer.wrap(compressed.toByteArray());
            try (var channel = FileChannel.open(tmp, StandardOpenOption.WRITE, StandardOpenOption.SYNC)) {
                while (bytes.hasRemaining()) channel.write(bytes);
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally { Files.deleteIfExists(tmp); }
    }
}
