package frostbases;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** No update tag with UUID, permissions or loot. A moved/copied node cannot address a vault. */
public final class Node extends BlockEntity {
    private UUID id = UUID.randomUUID();
    private UUID installer;
    private DeviceEnergy buffer;
    private long tick = Long.MIN_VALUE;
    private int received;
    private long contact=Long.MIN_VALUE,discharged=Long.MIN_VALUE;
    private int standbyDraw;
    // This is a private last-resort circuit, never an extractable FE
    // capability. One physical contact exclusively below a registered core.
    int offer(PowerNode lead,long now,boolean ownLine){
        if(!port.canReceive() || installer==null || !installer.equals(lead.owner()) || !lead.livePort() ||
            Rules.STANDBY.get()==0 || discharged==now)return 0;
        var s=ShelterService.forLevel(level);
        var b=s.store.at(worldPosition);
        if(b==null || !installer.equals(b.owner()) || b.detached() || s.reserved(worldPosition))return 0;
        contact=now;
        standbyDraw=ownLine?0:-2;
        if(!ownLine)return 0;
        int available=storage().getEnergyStored()-(tick==now?received:0);
        return Math.min(Rules.STANDBY.get(),Math.max(0,available));
    }
    void discharge(int amount,long now){
        if(amount<=0 || contact!=now || discharged==now || !storage().spend(amount))
            throw new IllegalStateException("Invalid emergency debit");
        discharged=now;standbyDraw=amount;
    }
    int standby(){
        return level!=null && contact>=level.getGameTime()-1?standbyDraw:-1;
    }
    private int saved;
    private final Port port = new Port();

    /** Placement-only geometry. No access to other devices, owners or the server ledger. */
    public static boolean shelterKit(net.minecraft.world.item.ItemStack item){return item.getItem() instanceof Equipment.Kit;}
    public static java.util.List<BlockPos> footprint(net.minecraft.world.item.context.BlockPlaceContext ctx){
        if(!(ctx.getItemInHand().getItem() instanceof Equipment.Kit item) || !ctx.canPlace())return java.util.List.of();
        return Assembly.cells(ctx.getClickedPos().immutable(),ctx.getHorizontalDirection().getOpposite(),
            ((Equipment)item.getBlock()).core);
    }

    // Only this coarse physical posture travels to nearby clients. No ACL, loot, owner or charge.
    public enum Display { NORMAL, OFF, DAMAGED, ALARM, OPEN, BREACHED, SEALED }
    private Display display = Display.NORMAL;
    private long changedAt;
    private float lidStart;
    // A spring test on the unbound shell never enters a menu and never
    // changes display, the storage revision or any state persisted to disk.
    private long checkedAt=-1000L;
    boolean tryStroke(){
        if(level==null || display!=Display.NORMAL || core())return false;
        long now=level.getGameTime();
        if(now>=checkedAt && now-checkedAt<74)return false;
        checkedAt=now;
        return true;
    }
    public boolean testing(){
        if(level==null || !level.isClientSide || display!=Display.NORMAL)return false;
        long elapsed=level.getGameTime()-checkedAt;
        return elapsed>=0 && elapsed<62;
    }
    public Display display() { return display; }
    public boolean open() { return display == Display.OPEN || display == Display.BREACHED; }
    public float phase(float partial) {
        if (level == null) return 0f;
        if(testing()){
            float t=level.getGameTime()-checkedAt+partial;
            return Math.clamp(Math.min(t,62f-t)/15f,0f,1f);
        }
        float t = Math.clamp((level.getGameTime() - changedAt + partial) / 15f, 0f, 1f);
        return lidStart + ((open() ? 1f : 0f) - lidStart) * t;
    }
    void indicate(Display next) {
        if (next == display || !(level instanceof ServerLevel w) || isRemoved()) return;
        display = next;
        w.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }
    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel w) {
            var s = ShelterService.forLevel(w);
            if (s != null) display = s.rest(this);
        }
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        CompoundTag t = new CompoundTag();
        t.putByte("display", (byte)display.ordinal());
        if (exhibit!=null)t.putByte("exhibit",(byte)exhibit.ordinal());
        return t;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider lookup) {
        if (level!=null && level.isClientSide && (exhibit!=null || tag.contains("exhibit"))) {
            int value=tag.contains("exhibit")?tag.getByte("exhibit"):-1;
            exhibit=value>=0 && value<EquipmentSeries.values().length ? EquipmentSeries.values()[value] : null;
        }
        int index = tag.getByte("display");
        if (index < 0 || index >= Display.values().length || display.ordinal() == index) return;
        lidStart = phase(0);
        checkedAt=-1000L;
        changedAt = level == null ? 0 : level.getGameTime();
        display = Display.values()[index];
    }
    @Override public void onDataPacket(net.minecraft.network.Connection connection, ClientboundBlockEntityDataPacket data,
                                       HolderLookup.Provider lookup) {
        handleUpdateTag(data.getTag(), lookup);
    }

    Node(BlockPos pos, BlockState state) { super(FrostBases.NODE.get(), pos, state); }
    public boolean tall() { return getBlockState().getValue(Equipment.TALL); }
    public net.minecraft.core.Direction facing() { return getBlockState().getValue(Equipment.FACING); }
    net.minecraft.world.item.ItemStack kit() {
        return (core() ? FrostBases.CORE_KIT : FrostBases.VAULT_KIT).get().stack(getBlockState().getValue(Equipment.SERIES));
    }
    public boolean core() { return getBlockState().is(FrostBases.CORE.get()); }
    UUID id() { return id; }
    UUID installer() { return installer; }
    // The local training world uses a transient finish. Never write into a
    // registered anchor, change its kit, or persist the preview in the save.
    private EquipmentSeries exhibit;
    void exhibit(EquipmentSeries requested) {
        if(!(level instanceof ServerLevel w) || isRemoved())return;
        var style=requested==getBlockState().getValue(Equipment.SERIES)?null:requested;
        if(style==exhibit)return;
        exhibit=style;
        w.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    }
    public EquipmentSeries series() { return exhibit!=null?exhibit:getBlockState().getValue(Equipment.SERIES); }
    void place(UUID installer) {
        this.installer = installer;
        id = UUID.randomUUID();
        setChanged();
    }
    void rebind(UUID original) { id = original; setChanged(); }
    IEnergyStorage input() { return port; }
    int charge() { return buffer == null ? saved : buffer.getEnergyStored(); }
    private DeviceEnergy storage() {
        if (buffer == null) {
            int cap = Rules.CAPACITY.get();
            buffer = new DeviceEnergy(cap, cap, this::setChanged);
            buffer.loadSavedEnergy(saved);
        }
        return buffer;
    }

    @Override protected void saveAdditional(CompoundTag data, HolderLookup.Provider lookup) {
        super.saveAdditional(data, lookup);
        data.putUUID("node", id);
        if (installer != null) data.putUUID("installer", installer);
        if (core()) data.putInt("fe", charge());
    }
    @Override protected void loadAdditional(CompoundTag data, HolderLookup.Provider lookup) {
        super.loadAdditional(data, lookup);
        if (data.hasUUID("node")) id = data.getUUID("node");
        installer = data.hasUUID("installer") ? data.getUUID("installer") : null;
        saved = Math.max(0, data.getInt("fe"));
        buffer = null;
    }

    private final class Port implements IEnergyStorage {
        @Override public boolean canReceive() {
            if (!(level instanceof ServerLevel w) || !w.getServer().isSameThread() || isRemoved() || !core()) return false;
            ShelterService s = ShelterService.forLevel(w);
            return s != null && s.acceptsPower(Node.this);
        }
        @Override public int receiveEnergy(int amount, boolean simulate) {
            if (!canReceive() || amount < 1) return 0;
            long now = level.getGameTime();
            if(discharged==now)return 0;
            if (tick != now) { tick = now; received = 0; }
            int actual = storage().receiveEnergy(Math.min(amount, Rules.RATE.get() - received), simulate);
            if (!simulate) received += actual;
            return actual;
        }
        @Override public int getEnergyStored() { return charge(); }
        @Override public int getMaxEnergyStored() { return Rules.CAPACITY.get(); }
        @Override public int extractEnergy(int amount, boolean simulate) { return 0; }
        @Override public boolean canExtract() { return false; }
    }
}
