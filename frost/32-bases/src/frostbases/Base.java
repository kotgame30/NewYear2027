package frostbases;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/** An immutable registry entry. Physical nodes identify it, they never carry a second inventory. */
record Base(UUID id, UUID owner, UUID core, BlockPos origin, int radius, int height,
            boolean disabled, Vault vault, List<Grant> grants, long revision, boolean detached, boolean switchedOff, boolean tall) {
    Base {
        origin = origin.immutable();
        grants = List.copyOf(grants);
        if (radius < 2 || radius > 24 || height < 2 || height > 16 || revision < 0 ||
            (vault != null && (!inside(origin, radius, height, vault.min()) || !inside(origin, radius, height, vault.max())
                || vault.contains(origin) || tall && vault.contains(origin.above()))))
            throw new IllegalStateException("Invalid shelter bounds or anchor");
    }

    static Base create(UUID owner, UUID core, BlockPos pos, int radius, boolean tall) {
        return new Base(UUID.randomUUID(), owner, core, pos, radius, Rules.heightFor(radius),
                        false, null, List.of(), 0, false, false, tall);
    }

    private static boolean inside(BlockPos center, int r, int h, BlockPos p) {
        return Math.abs(p.getX() - center.getX()) <= r && Math.abs(p.getZ() - center.getZ()) <= r
                && Math.abs(p.getY() - center.getY()) <= h;
    }
    // Creative teardown releases the region. A filled safe keeps only its physical footprint.
    boolean released() { return detached && (vault == null || vault.slots.stream().allMatch(ItemStack::isEmpty)); }
    boolean contains(BlockPos p) { return detached ? vault != null && vault.contains(p) : inside(origin, radius, height, p); }
    Base dismantled() {
        return new Base(id, owner, core, origin, radius, height, true, vault, List.of(), revision + 1, true, true, tall);
    }
    Base withoutVault() {
        return new Base(id, owner, core, origin, radius, height, disabled, null,
            grants.stream().filter(g -> g.device.equals(core)).toList(), revision + 1, detached, switchedOff, tall);
    }
    Base reclaim(Vault previous) {
        return new Base(id, owner, core, origin, radius, height, false, previous, List.of(), 0, false, false, tall);
    }
    boolean overlaps(Base b) {
        if (detached) return vault.positions().stream().anyMatch(b::contains);
        return b.detached ? b.overlaps(this) : inside(origin, radius + b.radius, height + b.height, b.origin);
    }
    BlockPos min() { return detached ? vault.min() : origin.offset(-radius, -height, -radius); }
    BlockPos max() { return detached ? vault.max() : origin.offset(radius, height, radius); }
    void chunks(java.util.function.LongConsumer visitor) {
        var first=min();
        var last=max();
        for (int x = first.getX() >> 4; x <= last.getX() >> 4; x++)
            for (int z = first.getZ() >> 4; z <= last.getZ() >> 4; z++) visitor.accept(ChunkPos.asLong(x, z));
    }
    boolean anchor(BlockPos p) {
        if(!detached && p.getX()==origin.getX() && p.getZ()==origin.getZ() &&
            (p.getY()==origin.getY() || tall && p.getY()==origin.getY()+1))return true;
        return vault!=null && vault.contains(p);
    }
    boolean matches(Node n) {
        if (n == null || n.isRemoved()) return false;
        if (n.core()) return !detached && origin.equals(n.getBlockPos()) && core.equals(n.id()) && tall == n.tall();
        return vault != null && vault.pos.equals(n.getBlockPos()) && vault.id.equals(n.id()) && vault.facing == (n.tall() ? n.facing() : null);
    }
    Base withVault(Vault v) {
        return new Base(id, owner, core, origin, radius, height, disabled, v, grants, revision + 1, detached, switchedOff, tall);
    }
    Base disabled(boolean off) {
        return new Base(id, owner, core, origin, radius, height, off, vault, grants, revision + 1, detached, switchedOff, tall);
    }
    Base switchPower(boolean off) {
        return new Base(id, owner, core, origin, radius, height, disabled, vault, grants, revision + 1, detached, off, tall);
    }
    Base resized(int r) {
        return new Base(id, owner, core, origin, r, Rules.heightFor(r), disabled, vault, grants, revision + 1, detached, switchedOff, tall);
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
        return new Base(id, owner, core, origin, radius, height, disabled, vault, next, revision + 1, detached, switchedOff, tall);
    }

    enum Access { STATUS, DEPOSIT, WITHDRAW }
    record Grant(UUID subject, String name, UUID device, Access access, long until) {}
    record Vault(UUID id, BlockPos pos, List<ItemStack> slots, long until, int remaining, Direction facing, RaidSeal tariff) {
        Vault(UUID id,BlockPos pos,List<ItemStack> slots,long until,int remaining,Direction facing){
            this(id,pos,slots,until,remaining,facing,null);
        }
        Vault {
            pos = pos.immutable();
            if (facing != null && facing.getAxis().isVertical()) throw new IllegalStateException("Vertical vault");
            slots = List.copyOf(slots);
            if (tariff!=null && (until==0 || remaining>tariff.cap())) throw new IllegalStateException("Bad tariff");
            if (slots.isEmpty() || slots.size() > 9 || remaining < 0 || remaining > 8 || until < 0)
                throw new IllegalStateException("Invalid vault");
        }
        List<BlockPos> positions() { return Assembly.cells(pos, facing, false); }
        boolean contains(BlockPos p) {
            if (facing == null) return pos.equals(p);
            int dy = p.getY() - pos.getY();
            if (dy < 0 || dy > 1) return false;
            int dx = p.getX() - pos.getX(), dz = p.getZ() - pos.getZ();
            var side = facing.getCounterClockWise();
            return dx == 0 && dz == 0 || dx == side.getStepX() && dz == side.getStepZ();
        }
        BlockPos min() { return facing == null ? pos : BlockPos.min(pos, pos.relative(facing.getCounterClockWise())); }
        BlockPos max() { return facing == null ? pos : BlockPos.max(pos, pos.relative(facing.getCounterClockWise()).above()); }
        static Vault empty(Node n) {
            return new Vault(n.id(), n.getBlockPos(), Collections.nCopies(Rules.SLOTS.get(), ItemStack.EMPTY),
                0, 0, n.tall() ? n.facing() : null);
        }
        // A paid window retains the original mode, even after a config switch.
        boolean metered(long now) {return now>=until ? RaidSeal.enabled() : tariff!=null;}
        RaidSeal quote(long now) {
            if (!metered(now)) return null;
            return now>=until ? RaidSeal.quote(slots,VaultActions::depositable) : tariff;
        }
        int budget(long now) {
            if (now<until) return tariff!=null&&!tariff.usable()?0:remaining;
            return RaidSeal.enabled() ? quote(now).cap() : Rules.CAP.get();
        }
        Vault spend(int slot, ItemStack stack, RaidSeal quote, int price, long now) {
            if (quote==null || !metered(now) || now<until && tariff!=quote ||
                price<1 || price>(now>=until ? quote.cap() : remaining)) throw new IllegalStateException("Vault changed");
            var next=new ArrayList<>(slots);
            next.set(slot,stack.copy());
            return new Vault(id,pos,next,now>=until ? now+Rules.WINDOW.get()*1200L : until,
                (now>=until ? quote.cap() : remaining)-price,facing,quote);
        }
        Vault updated(int slot, ItemStack stack, boolean raid, long now) {
            if (raid && (metered(now) || budget(now) == 0)) throw new IllegalStateException("Raid budget exhausted");
            var next = new ArrayList<>(slots);
            next.set(slot, stack.copy());
            return new Vault(id, pos, next, raid && now >= until ? now + Rules.WINDOW.get() * 1200L : until,
                raid ? budget(now) - 1 : remaining, facing,
                !raid && now<until && tariff!=null ? tariff.exclude(slot) : null);
        }
    }

    CompoundTag save(HolderLookup.Provider lookup) {
        CompoundTag t = new CompoundTag();
        t.putString("dimension", Level.OVERWORLD.location().toString());
        t.putUUID("id", id); t.putUUID("owner", owner); t.putUUID("core", core);
        t.putLong("origin", origin.asLong()); t.putInt("radius", radius); t.putInt("height", height);
        t.putBoolean("tall", tall); t.putBoolean("off", switchedOff);
        if (detached) t.putBoolean("detached", true);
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
            if (vault.facing != null) v.putString("facing", vault.facing.getName());
            v.putUUID("id", vault.id); v.putLong("pos", vault.pos.asLong());
            v.putLong("until", vault.until); v.putInt("remaining", vault.remaining);
            ListTag slots = new ListTag();
            for (ItemStack stack : vault.slots) slots.add(stack.saveOptional(lookup));
            if(vault.tariff!=null)vault.tariff.save(v);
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
                v.getLong("until"), v.getInt("remaining"), v.contains("facing") ?
                Objects.requireNonNull(Direction.byName(v.getString("facing"))) : null, RaidSeal.load(v));
        }
        return new Base(t.getUUID("id"), t.getUUID("owner"), t.getUUID("core"), BlockPos.of(t.getLong("origin")),
            t.getInt("radius"), t.getInt("height"), t.getBoolean("disabled"), vault, grants, t.getLong("revision"), t.getBoolean("detached"), t.getBoolean("off"), t.getBoolean("tall"));
    }
}
