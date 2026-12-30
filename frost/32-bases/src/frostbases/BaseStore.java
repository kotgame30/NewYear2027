package frostbases;

import frostbases.mixin.HostStorageAccess;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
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
    // v1 readers would interpret a recovery-only vault as an entire claim. Refuse downgrade.
    private static final int FORMAT = 2;
    private final MinecraftServer server;
    private final Path file;
    private final Map<UUID, Base> bases = new LinkedHashMap<>();
    // The energy grid and movement hooks ask for this on every live
    // cell. Keep immutable IDs, never a stale pre-transfer Base object.
    private final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<List<UUID>> chunks =
        new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    private boolean writing, failed;
    long now;
    // Timed permits on a freestanding gate also use active session time, even without a claim.
    private long deadline;
    long until(long ticks) {
        long end=now+ticks;
        if (end>deadline) {
            deadline=end;
            lastPersisted=-1;
        }
        return end;
    }
    private long lastPersisted = -1;

    BaseStore(MinecraftServer server) throws IOException {
        this.server = server;
        file = server.getWorldPath(LevelResource.ROOT).resolve("data/frostbases.nbt");
        if (Files.notExists(file)) return;
        CompoundTag root = read(file);
        if ((root.getInt("format") != 1 && root.getInt("format") != FORMAT) || !root.contains("bases", Tag.TAG_LIST))
            throw new IOException("Unsupported or damaged FrostBases ledger");
        now = root.getLong("clock");
        deadline = root.getLong("timedUntil");
        for (Tag row : root.getList("bases", Tag.TAG_COMPOUND)) {
            Base b = Base.read((CompoundTag) row, server.registryAccess());
            if (b.released() || bases.containsKey(b.id()) || bases.values().stream().anyMatch(old -> old.overlaps(b) ||
                !b.detached() && !old.detached() && old.owner().equals(b.owner())))
                throw new IOException("Duplicate or invalid shelter");
            install(b);
        }
        if (root.contains("intent")) recover(root.getCompound("intent"));
    }

    boolean locked() { return failed || writing; }

    // Moving storage is managed by Create as one inventory. Query the same bucket
    // index used for ordinary blocks, including the front edge of the next stroke.
    boolean intersectsFrozen(net.minecraft.world.phys.AABB box,ShelterService service){
        if(bases.isEmpty())return false;
        int left=net.minecraft.util.Mth.floor(box.minX)>>4,right=net.minecraft.util.Mth.floor(box.maxX)>>4;
        int front=net.minecraft.util.Mth.floor(box.minZ)>>4,back=net.minecraft.util.Mth.floor(box.maxZ)>>4;
        // Very large structures do not get to fan out across thousands of empty buckets.
        if(right-left>6 || back-front>6){
            for(var b:bases.values())if(frozenPart(box,b,service))return true;
            return false;
        }
        for(int x=left;x<=right;x++)for(int z=front;z<=back;z++){
            var ids=chunks.get(ChunkPos.asLong(x,z));
            if(ids==null)continue;
            for(var id:ids)if(frozenPart(box,bases.get(id),service))return true;
        }
        return false;
    }
    private static boolean frozenPart(net.minecraft.world.phys.AABB box,Base b,ShelterService service){
        BlockPos a=b.min(),z=b.max();
        return box.intersects(a.getX(),a.getY(),a.getZ(),z.getX()+1,z.getY()+1,z.getZ()+1) && !service.online(b);
    }

    // A report may give a direction in open country, never a hint about the interior of a shelter.
    // Include a horizontal apron and all floors. No owners, block states or coordinates leave this query.
    boolean privateApproach(BlockPos pos) {
        for(var b:bases.values()){
            BlockPos lo=b.min(),hi=b.max();
            if(pos.getX()>=lo.getX()-24&&pos.getX()<=hi.getX()+24&&
               pos.getZ()>=lo.getZ()-24&&pos.getZ()<=hi.getZ()+24)return true;
        }
        return false;
    }

    Base at(BlockPos pos) {
        List<UUID> ids = chunks.get(ChunkPos.asLong(pos));
        if (ids != null) for (int i=0;i<ids.size();i++) {
            Base b = bases.get(ids.get(i));
            if (b.contains(pos)) return b;
        }
        return null;
    }
    Base owned(UUID user) {
        for (Base b : bases.values()) if (!b.detached() && b.owner().equals(user)) return b;
        return null;
    }
    boolean free(Base candidate) {
        if (candidate.detached() || owned(candidate.owner()) != null) return false;
        int returning = 0;
        for (Base b : bases.values()) {
            if (!b.overlaps(candidate)) continue;
            if (!b.detached() || !candidate.owner().equals(b.owner()) || !b.vault().positions().stream().allMatch(candidate::contains) || ++returning > 1) return false;
        }
        return true;
    }
    boolean clearForResize(Base candidate) {
        return !candidate.detached() && bases.values().stream()
            .noneMatch(b -> !b.id().equals(candidate.id()) && b.overlaps(candidate));
    }
    /** Atomically re-adopt at most one physical safe. No old grants, same contents and raid budget. */
    Base register(Base candidate) {
        ensureNext(candidate);
        Base old = bases.values().stream().filter(b -> b.overlaps(candidate)).findFirst().orElse(null);
        Base registered = old == null ? candidate : candidate.reclaim(old.vault());
        try {
            persist(registered, null, old);
            if (old != null) uninstall(old);
            install(registered);
            return registered;
        } catch (IOException e) { throw fail(e); }
    }
    void forEach(Consumer<Base> visitor) { bases.values().forEach(visitor); }
    private void uninstall(Base b) {
        bases.remove(b.id());
        b.chunks(chunk -> {
            var ids = chunks.get(chunk);
            ids.remove(b.id());
            if (ids.isEmpty()) chunks.remove(chunk);
        });
    }
    private void install(Base b) {
        Base prior = bases.get(b.id());
        if (prior != null && (b.released() || prior.detached() != b.detached() || prior.radius() != b.radius())) uninstall(prior);
        if (b.released()) return;
        if (bases.put(b.id(), b) == null)
            b.chunks(chunk -> {
                var ids=chunks.get(chunk);
                if(ids==null){ids=new ArrayList<>(1);chunks.put(chunk,ids);}
                ids.add(b.id());
            });
    }

    private void recover(CompoundTag intent) throws IOException {
        UUID actor = intent.getUUID("player");
        Base after = Base.read(intent.getCompound("after"), server.registryAccess());
        Base before = bases.get(after.id());
        if (before == null || before.revision() + 1 != after.revision() ||
            !before.core().equals(after.core()) || !before.owner().equals(after.owner()))
            throw new IOException("Invalid FrostBases transfer revision");
        if (intent.getBoolean("sealed")) {
            if (after.vault()==null || before.vault()==null || !before.vault().id().equals(after.vault().id()))
                throw new IOException("Missing vault in sealed transfer");
            if (RaidSeal.sealed(server,intent.getUUID("op"),after.owner(),after.vault().id(),actor))
                install(after);
            persist(null,null);
            return;
        }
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
        if (locked() || lastPersisted == now || bases.isEmpty() && (deadline<=0 || lastPersisted>=deadline)) return;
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
            persistPlayer(p, local, slot);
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
            persistPlayer(p, local, slot);
            persist(next, null);
            install(next);
            // Container zero is ignored for ordinary backpack slots while a custom menu is on screen.
            // Update this exact player inventory slot after durable commit, even during consecutive views.
            p.connection.send(new ClientboundContainerSetSlotPacket(
                ClientboundContainerSetSlotPacket.PLAYER_INVENTORY, 0, slot, replacement.copy()));
            p.inventoryMenu.broadcastChanges();
            return op;
        } catch (Exception e) { throw fail(e); }
        finally { writing = false; }
    }

    // A restart before the ledger rename keeps the stock, a restart after it installs the after-image.
    // The intent never contains a second live payment or another inventory reachable by a player.
    UUID dispatch(ServerPlayer p, Base next, java.util.function.Predicate<UUID> issue) {
        ensureNext(next);
        UUID op = UUID.randomUUID();
        writing = true;
        try {
            var intent = new CompoundTag();
            intent.putUUID("op",op);
            intent.putUUID("player",p.getUUID());
            intent.putBoolean("sealed",true);
            intent.put("after",next.save(server.registryAccess()));
            persist(null,intent);
            if (!issue.test(op)) { persist(null,null); return null; }
            persist(next,null);
            install(next);
            return op;
        } catch (Exception e) { throw fail(e); }
        finally { writing = false; }
    }

    private void persistPlayer(ServerPlayer p, boolean local, int slot) throws IOException {
        // Vanilla preferentially reads level.dat/Player for the integrated host, not playerdata.
        if (local) {
            // Only the host snapshot belongs to this transaction. Calling saveEverything
            // twice even in autosave mode made each click iterate every loaded region.
            var players = server.getPlayerList();
            players.saveAll();
            CompoundTag host = players.getSingleplayerData();
            if (host == null || !host.hasUUID("UUID") || !p.getUUID().equals(host.getUUID("UUID")))
                throw new IOException("Missing integrated owner snapshot");
            ((HostStorageAccess)server).frostbases$storageSource()
                .saveDataTag(server.registryAccess(), server.getWorldData(), host);
            CompoundTag player = read(server.getWorldPath(LevelResource.ROOT).resolve("level.dat"))
                .getCompound("Data").getCompound("Player");
            ItemStack saved = ItemStack.EMPTY;
            for (Tag entry : player.getList("Inventory", Tag.TAG_COMPOUND)) {
                var item = (CompoundTag)entry;
                if (item.getByte("Slot") == slot) {
                    saved = ItemStack.parseOptional(server.registryAccess(), item);
                    break;
                }
            }
            if (!player.hasUUID("UUID") || !p.getUUID().equals(player.getUUID("UUID")) ||
                !ItemStack.matches(saved, p.getInventory().getItem(slot)) ||
                !Objects.equals(receipt(player), receipt(p.saveWithoutId(new CompoundTag()))))
                throw new IOException("Integrated owner save not acknowledged");
        } else {
            write(playerFile(p.getUUID()), p.saveWithoutId(new CompoundTag()));
        }
    }

    private Path playerFile(UUID id) { return server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id + ".dat"); }
    private void persist(Base replacement, CompoundTag intent) throws IOException { persist(replacement, intent, null); }
    private void persist(Base replacement, CompoundTag intent, Base retired) throws IOException {
        var root = new CompoundTag();
        root.putInt("format", FORMAT); root.putLong("clock", now);
        if (deadline>now) root.putLong("timedUntil",deadline);
        var list = new ListTag();
        for (Base b : bases.values())
            if (b != retired && (replacement == null || !b.id().equals(replacement.id()))) list.add(b.save(server.registryAccess()));
        if (replacement != null && !replacement.released()) list.add(replacement.save(server.registryAccess()));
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
