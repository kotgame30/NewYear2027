package frostbases;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/** An immutable registry entry. Physical nodes identify it, they never carry a second inventory. */
record Base(UUID id, UUID owner, UUID core, BlockPos origin, int radius, int height,
            boolean disabled, Vault vault, List<Grant> grants, long revision) {
    Base {
        origin = origin.immutable();
        grants = List.copyOf(grants);
        if (radius < 2 || radius > 24 || height < 2 || height > 16 || revision < 0 ||
            (vault != null && (!inside(origin, radius, height, vault.pos()) || origin.equals(vault.pos()))))
            throw new IllegalStateException("Invalid shelter bounds or anchor");
    }

    static Base create(UUID owner, UUID core, BlockPos pos, int radius) {
        return new Base(UUID.randomUUID(), owner, core, pos, radius, Rules.HEIGHT.get(),
                        false, null, List.of(), 0);
    }

    private static boolean inside(BlockPos center, int r, int h, BlockPos p) {
        return Math.abs(p.getX() - center.getX()) <= r && Math.abs(p.getZ() - center.getZ()) <= r
                && Math.abs(p.getY() - center.getY()) <= h;
    }
    boolean contains(BlockPos p) { return inside(origin, radius, height, p); }
    boolean overlaps(Base b) { return inside(origin, radius + b.radius, height + b.height, b.origin); }
    BlockPos min() { return origin.offset(-radius, -height, -radius); }
    BlockPos max() { return origin.offset(radius, height, radius); }
    void chunks(java.util.function.LongConsumer visitor) {
        for (int x = min().getX() >> 4; x <= max().getX() >> 4; x++)
            for (int z = min().getZ() >> 4; z <= max().getZ() >> 4; z++) visitor.accept(ChunkPos.asLong(x, z));
    }
    boolean anchor(BlockPos p) { return origin.equals(p) || vault != null && vault.pos.equals(p); }
    boolean matches(Node n) {
        if (n == null || n.isRemoved()) return false;
        if (n.core()) return origin.equals(n.getBlockPos()) && core.equals(n.id());
        return vault != null && vault.pos.equals(n.getBlockPos()) && vault.id.equals(n.id());
    }
    Base withVault(Vault v) {
        return new Base(id, owner, core, origin, radius, height, disabled, v, grants, revision + 1);
    }
    Base disabled(boolean off) {
        return new Base(id, owner, core, origin, radius, height, off, vault, grants, revision + 1);
    }
    boolean permit(UUID who, UUID device, Access access, long now) {
        return owner.equals(who) || grants.stream().anyMatch(g -> g.subject.equals(who) &&
            g.device.equals(device) && g.access == access && now < g.until);
    }
    Base change(UUID who, String name, UUID device, Access right, long until, long now) {
        List<Grant> next = new ArrayList<>();
        for (Grant g : grants) {
            if (g.until > now && !(g.subject.equals(who) && g.device.equals(device) && g.access == right))
                next.add(g);
        }
        if (until > now) next.add(new Grant(who, name, device, right, until));
        return new Base(id, owner, core, origin, radius, height, disabled, vault, next, revision + 1);
    }

    enum Access { STATUS, DEPOSIT, WITHDRAW }
    record Grant(UUID subject, String name, UUID device, Access access, long until) {}
    record Vault(UUID id, BlockPos pos, List<ItemStack> slots, long until, int remaining) {
        Vault {
            pos = pos.immutable();
            slots = List.copyOf(slots);
            if (slots.isEmpty() || slots.size() > 9 || remaining < 0 || remaining > 8 || until < 0)
                throw new IllegalStateException("Invalid vault");
        }
        static Vault empty(UUID id, BlockPos pos) {
            return new Vault(id, pos, Collections.nCopies(Rules.SLOTS.get(), ItemStack.EMPTY), 0, 0);
        }
        int budget(long now) { return now >= until ? Rules.CAP.get() : remaining; }
        Vault updated(int slot, ItemStack stack, boolean raid, long now) {
            if (raid && budget(now) == 0) throw new IllegalStateException("Raid budget exhausted");
            var next = new ArrayList<>(slots);
            next.set(slot, stack.copy());
            return new Vault(id, pos, next, raid && now >= until ? now + Rules.WINDOW.get() * 1200L : until,
                raid ? budget(now) - 1 : remaining);
        }
    }

    CompoundTag save(HolderLookup.Provider lookup) {
        CompoundTag t = new CompoundTag();
        t.putString("dimension", Level.OVERWORLD.location().toString());
        t.putUUID("id", id); t.putUUID("owner", owner); t.putUUID("core", core);
        t.putLong("origin", origin.asLong()); t.putInt("radius", radius); t.putInt("height", height);
        t.putBoolean("disabled", disabled); t.putLong("revision", revision);
        ListTag acl = new ListTag();
        for (Grant g : grants) {
            var x = new CompoundTag();
            x.putUUID("subject", g.subject); x.putString("name", g.name); x.putUUID("device", g.device);
            x.putString("access", g.access.name()); x.putLong("until", g.until); acl.add(x);
        }
        t.put("grants", acl);
        if (vault != null) {
            CompoundTag v = new CompoundTag();
            v.putUUID("id", vault.id); v.putLong("pos", vault.pos.asLong());
            v.putLong("until", vault.until); v.putInt("remaining", vault.remaining);
            ListTag slots = new ListTag();
            for (ItemStack stack : vault.slots) slots.add(stack.saveOptional(lookup));
            v.put("slots", slots); t.put("vault", v);
        }
        return t;
    }

    static Base read(CompoundTag t, HolderLookup.Provider lookup) {
        if (!Level.OVERWORLD.location().toString().equals(t.getString("dimension")))
            throw new IllegalStateException("Unknown FrostBases dimension");
        List<Grant> grants = new ArrayList<>();
        for (Tag row : t.getList("grants", Tag.TAG_COMPOUND)) {
            var g = (CompoundTag) row;
            grants.add(new Grant(g.getUUID("subject"), g.getString("name"), g.getUUID("device"),
                Access.valueOf(g.getString("access")), g.getLong("until")));
        }
        Vault vault = null;
        if (t.contains("vault")) {
            CompoundTag v = t.getCompound("vault");
            List<ItemStack> slots = new ArrayList<>();
            for (Tag entry : v.getList("slots", Tag.TAG_COMPOUND)) {
                var encoded = (CompoundTag) entry;
                ItemStack stack = encoded.isEmpty() ? ItemStack.EMPTY :
                    ItemStack.parse(lookup, encoded).orElseThrow(() -> new IllegalStateException("Unreadable vault item"));
                slots.add(stack);
            }
            vault = new Vault(v.getUUID("id"), BlockPos.of(v.getLong("pos")), slots,
                v.getLong("until"), v.getInt("remaining"));
        }
        return new Base(t.getUUID("id"), t.getUUID("owner"), t.getUUID("core"), BlockPos.of(t.getLong("origin")),
            t.getInt("radius"), t.getInt("height"), t.getBoolean("disabled"), vault, grants, t.getLong("revision"));
    }
}
