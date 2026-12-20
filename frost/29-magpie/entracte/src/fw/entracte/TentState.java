package fw.entracte;

import java.util.UUID;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class TentState extends BlockEntity {
    public static final int DEPLOY = 56, SLIDE = 14;
    private static final int WALLS = 46, CURTAIN = 51;
    private String phase = "deploy";
    private Direction facing = Direction.SOUTH;
    private long started;
    // 0 = unfolded fabric not solid yet, 1 = walls, 2 = curtains too.
    private int assembled;
    private int lastSafe = SLIDE;
    private long clockCorrection;
    private boolean initialized;
    // Server-only data. Keep the actual case (including any item components).
    private UUID owner;
    private ItemStack packedItem = ItemStack.EMPTY;
    private int originalSlot = -1;
    private boolean foldAfterClose;
    private byte[] cover = new byte[9]; // local ground at the nine base positions; never sent to clients
    private boolean retiring;

    TentState(BlockPos pos, BlockState state) { super(Tent.type(), pos, state); }

    public Direction dir() { return facing; }
    public String phase() { return phase; }

    public double progress(float partial) {
        if (level == null || !initialized) return 0;
        int length = switch (phase) {
            case "deploy", "fold" -> DEPLOY;
            case "open", "close" -> SLIDE;
            default -> 0;
        };
        return Math.clamp(level.getGameTime() + clockCorrection - started + (double)partial, 0.0, length);
    }

    private double slideTick(float partial) {
        return switch (phase) {
            case "opened" -> SLIDE;
            case "open" -> progress(partial);
            case "close" -> SLIDE - progress(partial);
            default -> 0;
        };
    }

    public double openness(float partial) { return TentGeometry.openAmount(slideTick(partial)); }

    VoxelShape shape(int index, boolean outline) {
        if (assembled == 0) return Shapes.empty();
        // Keep a thin clickable plane across the front when open. It is not
        // part of collision. Both close and open work from either side.
        int pose = assembled == 1 ? TentGeometry.NO_CURTAIN : (outline ? 0 : (int)slideTick(0));
        if (!outline && phase.equals("close") && !level.isClientSide)
            pose = Math.max(lastSafe, pose);
        return TentGeometry.shape(facing, index, pose);
    }

    private void update() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    boolean belongsTo(Player p) { return p.getUUID().equals(owner); }

    void register(ServerLevel server) {
        if (owner!=null && !packedItem.isEmpty()) CaseLedger.of(server).remember(server,owner,worldPosition);
    }

    void deploy(Direction dir, Player player, byte[] floor) {
        cover = floor;
        owner = player.getUUID();
        originalSlot = player.getInventory().selected;
        packedItem = player.getMainHandItem().split(1);
        register((ServerLevel)level);
        facing = dir;
        initialized = true;
        start("deploy", 0);
        level.playSound(null, worldPosition, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, .65f, .8f);
    }

    private void start(String label, int offset) {
        phase = label;
        started = level.getGameTime() - offset;
        update();
        Tent.LOG.info("ENTRACTE STATE center={} facing={} phase={} tick={} offset={}",
            worldPosition.toShortString(), facing, label, level.getGameTime(), offset);
    }

    private boolean blocked() {
        return Tent.occupied(level, TentGeometry.crossing(worldPosition, facing));
    }

    private boolean occupied() {
        return Tent.occupied(level,TentGeometry.interior(worldPosition,facing)) ||
               (phase.equals("opened") && blocked());
    }

    private void deny(Player player, String reason, String text) {
        player.displayClientMessage(Component.literal(text),true);
        Tent.LOG.info("ENTRACTE FOLD blocked={} tick={}",reason,level.getGameTime());
    }

    private void requestFold(Player player) {
        if (!belongsTo(player) || packedItem.isEmpty()) {
            deny(player,"owner",owner==null ? "Старая пробная модель. Убери её через /tent reset." :
                                                "Убрать палатку может тот, кто её поставил.");
            return;
        }
        if (occupied()) {
            deny(player,"occupied","Сначала выйдите из палатки и освободите вход.");
            return;
        }
        if (player.getInventory().getFreeSlot()<0) {
            deny(player,"full","Освободи одно место для чехла.");
            return;
        }
        if (phase.equals("opened")) {
            foldAfterClose = true;
            lastSafe = SLIDE;
            start("close",0);
            level.playSound(null,worldPosition,SoundEvents.WOOL_STEP,SoundSource.BLOCKS,.8f,.91f);
        } else beginFold();
    }

    private void beginFold() {
        foldAfterClose=false;
        start("fold",0);
        level.playSound(null,worldPosition,SoundEvents.WOOL_BREAK,SoundSource.BLOCKS,.65f,.85f);
    }

    // One terminal path for cancellation, reset and the last animation tick.
    // Once the hub is removed stale clicks and tickers cannot return it again.
    private boolean finish(ServerLevel server, String reason) {
        if (isRemoved() || server.getBlockEntity(worldPosition)!=this) return false;
        retiring=true;
        boolean removed;
        try {removed=Tent.remove(server,worldPosition);}
        finally {retiring=false;}
        if (!removed || server.getBlockEntity(worldPosition)==this) return false;
        if (owner!=null) CaseLedger.of(server).release(server,owner,worldPosition);
        Tent.uncover(server,worldPosition,cover);
        refund(server,reason);
        return true;
    }

    void detached(ServerLevel server) {
        if (owner!=null) CaseLedger.of(server).release(server,owner,worldPosition);
        // NeoForge restores the player's stack itself on a rejected placement.
        if (!server.restoringBlockSnapshots && !retiring) refund(server,"removed");
    }

    private void refund(ServerLevel server,String reason) {
        if (owner!=null && !packedItem.isEmpty()) {
            ItemStack item=packedItem;
            packedItem=ItemStack.EMPTY;
            boolean given=CaseLedger.of(server).giveBack(server,owner,originalSlot,item);
            Tent.LOG.info("ENTRACTE RETURN reason={} tick={} delivered={}",reason,server.getGameTime(),given);
            if ("fold".equals(reason)) {
                server.playSound(null,worldPosition,SoundEvents.ITEM_PICKUP,SoundSource.PLAYERS,.55f,1.1f);
                var player=server.getServer().getPlayerList().getPlayer(owner);
                if (given && player!=null) player.displayClientMessage(Component.literal("Антракт · Чехол в инвентаре"),true);
            }
        }
    }

    boolean reset(ServerLevel server,Player player) {
        if (owner!=null && !belongsTo(player)) return false;
        return finish(server,"reset");
    }

    private void syncShell(int deploymentTick) {
        int stage=deploymentTick<WALLS ? 0 : (deploymentTick<CURTAIN ? 1 : 2);
        if (assembled!=stage) {
            assembled=stage;
            update();
        }
    }

    void interact(Player player, Vec3 hit) {
        if (!(level instanceof ServerLevel server) || !EntrActe.active(server) || isRemoved() || !player.isAlive()) return;
        if (!phase.equals("opened") && !phase.equals("closed")) return;
        if (player.isShiftKeyDown()) {
            requestFold(player);
            return;
        }
        Vec3 delta = hit.subtract(Vec3.atBottomCenterOf(worldPosition));
        double z = delta.x * facing.getStepX() + delta.z * facing.getStepZ();
        double x = delta.x * facing.getStepZ() - delta.z * facing.getStepX();
        if (Math.abs(z - TentGeometry.FRONT) > .051 || Math.abs(x) > 1.34 ||
            delta.y < -.01 || delta.y > TentGeometry.HEIGHT + .01) return;
        if (phase.equals("opened") && blocked()) {
            player.displayClientMessage(Component.literal("Проход занят. Шторки остаются открыты."), true);
            Tent.LOG.info("ENTRACTE BLOCKED actor={} tick={}", player.getId(), level.getGameTime());
            return;
        }
        Vec3 v = player.position().subtract(Vec3.atBottomCenterOf(worldPosition));
        boolean outside = v.x * facing.getStepX() + v.z * facing.getStepZ() > TentGeometry.FRONT;
        Tent.LOG.info("ENTRACTE USE actor={} side={} tick={}", player.getId(),
            outside ? "outside" : "inside", level.getGameTime());
        foldAfterClose = false;
        lastSafe = SLIDE;
        start(phase.equals("closed") ? "open" : "close", 0);
        level.playSound(null, worldPosition, SoundEvents.WOOL_STEP, SoundSource.BLOCKS, .8f,
            phase.equals("open") ? 1.25f : .91f);
    }

    void tick(ServerLevel server) {
        if (!initialized) return;
        switch (phase) {
            case "deploy" -> {
                int t = (int)progress(0);
                if (assembled < 2 && Tent.occupied(level, Tent.footprint(worldPosition))) {
                    // A player walked into the unfolding frame. Never activate
                    // a wall through them, even during the last drop of fabric.
                    Tent.LOG.info("ENTRACTE DEPLOY cancelled occupied tick={}", level.getGameTime());
                    finish(server,"cancel");
                    return;
                }
                syncShell(t);
                if (t >= DEPLOY) start("closed", 0);
            }
            case "fold" -> {
                int remaining=DEPLOY-(int)progress(0);
                syncShell(remaining);
                if (remaining==0) finish(server,"fold");
            }
            case "open" -> {
                if (progress(0) >= SLIDE) start("opened", 0);
            }
            case "close" -> {
                // Commit each narrower aperture only AFTER checking the whole
                // doorway. Reverse the same curve from its last safe sample.
                if (blocked() || (foldAfterClose && occupied())) {
                    foldAfterClose = false;
                    Tent.LOG.info("ENTRACTE REVERSE tick={} safeSlide={}", level.getGameTime(), lastSafe);
                    start("open", lastSafe);
                    return;
                }
                lastSafe = (int)slideTick(0);
                if (lastSafe == 0) {
                    if (foldAfterClose) beginFold();
                    else start("closed",0);
                } else setChanged();
            }
        }
    }

    @Override protected void saveAdditional(CompoundTag nbt, HolderLookup.Provider access) {
        super.saveAdditional(nbt, access);
        if (owner!=null && !packedItem.isEmpty()) {
            nbt.putByteArray("GroundCover",cover);
            nbt.putUUID("CaseOwner",owner);
            nbt.put("HeldCase",packedItem.save(access));
            nbt.putInt("CaseSlot",originalSlot);
            nbt.putBoolean("FoldAfterClose",foldAfterClose);
        }
        writePose(nbt);
    }

    private void writePose(CompoundTag nbt) {
        nbt.putString("Phase", phase);
        nbt.putLong("Started", started);
        nbt.putInt("Facing", facing.get3DDataValue());
        nbt.putInt("Assembled", assembled);
        nbt.putInt("LastSafe", lastSafe);
    }

    @Override protected void loadAdditional(CompoundTag nbt, HolderLookup.Provider access) {
        super.loadAdditional(nbt, access);
        if (!nbt.contains("Started")) return;
        initialized = true;
        if (nbt.hasUUID("CaseOwner")) {
            byte[] floor=nbt.getByteArray("GroundCover");
            cover=floor.length==9 ? floor : new byte[9];
            owner=nbt.getUUID("CaseOwner");
            originalSlot=nbt.getInt("CaseSlot");
            foldAfterClose=nbt.getBoolean("FoldAfterClose");
            packedItem=ItemStack.parse(access,nbt.get("HeldCase")).orElseThrow();
            if (!packedItem.is(Tent.item()) || packedItem.getCount()!=1) throw new IllegalStateException("Invalid stored case");
        }
        phase = nbt.getString("Phase");
        started = nbt.getLong("Started");
        facing = Direction.from3DDataValue(nbt.getInt("Facing"));
        assembled = nbt.getInt("Assembled");
        lastSafe = nbt.getInt("LastSafe");
        clockCorrection = level != null && level.isClientSide && nbt.contains("Clock")
            ? nbt.getLong("Clock") - level.getGameTime() : 0;
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider access) {
        CompoundTag tag=new CompoundTag();
        writePose(tag);
        if (level != null) tag.putLong("Clock", level.getGameTime());
        return tag;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
