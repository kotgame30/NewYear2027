package frostbases;

import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.energy.IEnergyStorage;
import static frostbases.EquipmentSeries.Signal.*;
import static frostbases.PowerType.*;

/** The root of a single machine. Only coarse physical indicators travel in block updates. */
public final class PowerNode extends BlockEntity {
    public enum Face { DARK, LIVE, LOW }
    public enum State {
        OFF, UNPLUGGED, ISOLATED, NO_SOURCE, NO_FUEL, IDLE, RUNNING, CHARGING, FULL, BACKUP,
        READY, EMPTY, LOW, INSUFFICIENT, OVERSIZE, CLOSED, RECEIVING, NO_LOAD, SOURCE_OFF,
        COVERED, NIGHT, JAMMED, SHELTERED, TURN_HANDLE
    }

    private UUID owner;
    private final PowerType type;
    final PowerBank bank;
    final DoorControl access;
    final PhysicalPanel panel;
    final Station station;
    final Plant plant;
    final Fittings fittings;
    public static final int FLOWING=1<<22;
    public boolean mast(){return fittings!=null && fittings.aerial;}
    public int displayedTool(){return plant==null?0:plant.image();}
    public int dial() { return station==null?0:station.dial; }
    private boolean enabled;
    private boolean mountTracked;
    private UUID interfering;
    private int interferenceKey;
    private long interferenceStart,interferenceLast;
    /** A physical action advances only with repeated valid use on the same
     * exposed control. A single packet or rapid clicks cannot advance time. */
    boolean interference(ServerPlayer p,int key,int duration,String action){
        long now=level.getGameTime();
        if(!p.getUUID().equals(interfering) || key!=interferenceKey || now-interferenceLast>10){
            interfering=p.getUUID();interferenceKey=key;interferenceStart=now;
            sound(CONTACT);
        }
        interferenceLast=now;
        long elapsed=now-interferenceStart;
        if(elapsed<duration){
            ShelterService.hint(p,action+" · удерживай ПКМ "+((duration-elapsed+19)/20)+" с");
            return false;
        }
        interfering=null;
        return true;
    }
    // New installations and old equipment observed on a real support are managed.
    boolean trackedMount(){return mountTracked;}
    boolean unsupported() {
        return type.bracket() && !lined() && (mountTracked || type.camera()) &&
            PowerBlock.cameraMount(level,worldPosition,front())==null;
    }
    void checkMount() {
        if(!(level instanceof ServerLevel w) || !type.bracket() || owner==null || lined())return;
        if(PowerBlock.cameraMount(w,worldPosition,front())!=null || type.camera()){
            if(!mountTracked){mountTracked=true;persist();}
        }
        if(unsupported() && mountTracked && PowerBlock.mountAreaLoaded(w,worldPosition,front()))
            w.scheduleTick(worldPosition,getBlockState().getBlock(),1);
    }
    boolean maySabotage(ServerPlayer p) {
        var service=ShelterService.forLevel(level);
        return owner!=null && !YardPractice.owns(p,owner) && !p.isCreative() && p.mayBuild() &&
            service!=null && service.player(p) && !service.protectedPlayer(p) &&
            !service.reserved(worldPosition) && p.containerMenu.getCarried().isEmpty() &&
            livePort() && inReach(p);
    }
    private int switches = 7;
    private int sleeves;
    // A public texture sample only. No item or behaviour of the copied block.
    BlockState lining=Conduit.DEFAULT;
    public boolean lined(){return WallCover.lined(getBlockState());}
    int bypass;
    private int visual;
    private long touched = Long.MIN_VALUE, lastCue = Long.MIN_VALUE;
    private boolean sounded;
    private boolean working, sleeping;
    private BlockState dimming;
    private State state = State.UNPLUGGED;
    private int rate;
    private int physical, unlatched;
    boolean active;
    PowerGrid grid;
    PowerCircuit circuit;
    int allocated;
    final PowerFlow.Point point = new PowerFlow.Point();

    PowerNode(BlockPos pos, BlockState block) {
        super((((PowerBlock)block.getBlock()).type == CABLE ? FrostBases.WIRE : FrostBases.MACHINE).get(), pos, block);
        type = ((PowerBlock)block.getBlock()).type;
        fittings=type.recess() || type.portable()?new Fittings(this):null;
        station=type.station()?new Station(this):null;
        plant=type.plant()?new Plant(this):null;
        access = type.access() ? new DoorControl(this) : null;
        enabled = !type.engine();
        panel = type == INLET || type == METER || type == CALL ? new PhysicalPanel(this) : null;
        if (type == DISTRIBUTOR) point.meter();
        point.renewable = type.ambient() || type == CABLE || type == INLET;
        bank = type.buffer() || type.ambient() ? new PowerBank(this) : null;
    }
    public PowerType type() { return type; }
    public EquipmentSeries series() { return getBlockState().getValue(Equipment.SERIES); }
    public Direction front() {
        return type == CABLE || type == DUCT ? Direction.NORTH :
            getBlockState().getValue(((PowerBlock)getBlockState().getBlock()).facingKey());
    }
    public Face face() { return switch (visual & 3) { case 1 -> Face.LIVE; case 2 -> Face.LOW; default -> Face.DARK; }; }
    int warning;
    public int evacuation(){return (visual>>>21)&3;}
    public int segments() { return (visual >> 2) & 15; }
    public int contacts() { return (visual >> 6) & 7; }
    public boolean automatic() { return (visual & 65536) != 0; }
    public boolean latched() { return (visual & 131072) != 0; }
    public boolean outbound() { return (visual & 1<<20) != 0; }
    boolean exporting() { return type == INLET && panel.export; }
    public int tap() { return (visual >> 18) & 3; }
    public long openingTick() { return type.door()?access.openedTick:0; }
    public boolean mirrored() { return access!=null && access.mirrored; }
    public boolean closing() { return (visual & 32768)!=0; }
    public boolean moving() { return (visual & 512) != 0; }
    public boolean armed() { return (visual & 1024) != 0; }
    public boolean disconnected() { return (visual & 2048) != 0; }
    public int connectedBranches() { return (visual >> 12) & 7; }
    public State status() { return state; }
    // Private fault readout. A guest may see that the local device has stopped
    // but never gets another owner's fuel or battery readings.
    String diagnosis() {
        if(unsupported())return "Нет опоры · установи крепление";
        if(station!=null && station.sabotaged())return station.status();
        if(!active || grid==null || !grid.current())return "Проверяю контакты";
        if(circuit!=null && circuit.oversize)return "Линия велика · раздели её";
        if(physical==0)return switch(type){
            case GENERATOR,TURBO -> "Провод слева или сзади";
            case LAMP -> "Лампу ставь прямо на провод";
            case METER,REMOTE -> "Подведи провод сзади";
            case SHUTTER,LOCK -> "Провод под порогом";
            case INLET -> "Подведи провод сбоку";
            case DISTRIBUTOR -> "Провод сзади · ветки по бокам и сверху";
            default -> "Нет контакта · провод сзади или снизу";
        };
        if(circuit==null || !circuit.readable(this))return "Нет тока · проверь свою ветку";
        return switch(state){
            case ISOLATED,CLOSED -> "Проверь рычаг и муфту на проводе";
            case NO_SOURCE -> "Нет источника · проверь линию тестером";
            case SOURCE_OFF -> "Включи источник или резерв";
            case NO_FUEL -> "В моторе нет угля";
            case EMPTY -> "Запас пуст · включи генератор";
            case INSUFFICIENT,LOW -> "Не хватает тока · отключи часть нагрузки";
            case OFF -> "Прибор выключен";
            default -> "Нет тока · коснись провода тестером";
        };
    }
    public int localRate() { return rate; }
    public int charge() { return bank == null ? 0 : bank.stored(); }

    UUID owner() { return owner; }
    boolean enabled() { return enabled; }
    int switches() { return switches; }
    int physical() { return physical; }
    int branchMask() {
        if (type != DISTRIBUTOR) return 0;
        int linked = 0;
        for (Direction side : PowerGrid.SIDES)
            if ((physical & (1 << side.ordinal())) != 0) linked |= PowerType.contact(front(), side);
        return linked;
    }
    public boolean socket(Direction side) { return type.socket(front(), side); }
    public Direction cameraMount() {
        return type.camera() && level!=null && !lined()?PowerBlock.cameraMount(level,worldPosition,front()):null;
    }
    boolean conducts(Direction side) {
        if (type != DISTRIBUTOR) return true;
        int contact = PowerType.contact(front(), side);
        return contact == 0 || (switches & contact) != 0;
    }
    void links(int mask, int cut) {
        physical = mask;
        unlatched = cut;
    }
    boolean isolated() { return unlatched != 0; }
    boolean insulated(Direction side) { return type == CABLE && (sleeves & (1 << side.ordinal())) != 0; }

    /** Cutters work on a physical arm, including a short missing arm near the edge of a collar.
     * Only cable-to-cable junctions can be insulated. An exposed FE socket is never rewritten. */
    void adjust(ServerPlayer p, BlockHitResult hit) {
        boolean own=permitted(p);
        if (type != CABLE || !own && (lined() || !maySabotage(p))) {
            p.displayClientMessage(Component.translatable("power.frostbases.no_access"),true);
            return;
        }
        Vec3 delta = hit.getLocation().subtract(Vec3.atCenterOf(worldPosition));
        if (Math.abs(delta.x) > .501 || Math.abs(delta.y) > .501 || Math.abs(delta.z) > .501) return;
        Direction side = Direction.getNearest(delta.x,delta.y,delta.z);
        double radius = Math.max(Math.abs(delta.x),Math.max(Math.abs(delta.y),Math.abs(delta.z)));
        // A lined block is a full cube. Its clicked face normal usually points
        // out into the room, not along the cable. Pick the nearest edge on the face.
        if (lined()) {
            side=hit.getDirection();
            double edge=.18;
            for(Direction d:PowerGrid.SIDES) if(d.getAxis()!=hit.getDirection().getAxis()){
                double offset=delta.dot(Vec3.atLowerCornerOf(d.getNormal()));
                if(offset>edge){edge=offset;side=d;}
            }
            if(edge==.18 && Integer.bitCount(sleeves)==1)
                side=Direction.from3DDataValue(Integer.numberOfTrailingZeros(sleeves));
        } else if (radius < .20) {
            side = hit.getDirection();
            // The missing arm is air. A click on a collar with a single sleeve is
            // unambiguous. A click on an intact arm can still sleeve that arm.
            if (Integer.bitCount(sleeves)==1)
                side=Direction.from3DDataValue(Integer.numberOfTrailingZeros(sleeves));
            // The broad face of a collar can point at the gap above, below or beside it.
            double proximity = .11;
            for (Direction d : PowerGrid.SIDES) if (insulated(d) && d.getAxis()!=side.getAxis()) {
                double offset = delta.dot(Vec3.atLowerCornerOf(d.getNormal()));
                if (offset > proximity) { proximity = offset; side = d; }
            }
        }
        // A non-owner can sever an exposed junction, never restore it or inspect a concealed arm.
        if(!own && insulated(side)) {
            ShelterService.hint(p,"Соединение уже разомкнуто.");
            return;
        }
        if (!insulated(side)) {
            var next = worldPosition.relative(side);
            if (!level.hasChunkAt(next) || RaidPolicy.held(level,next) ||
                    !(level.getBlockEntity(next) instanceof PowerNode other) || other.type()!=CABLE ||
                    !own && (other.lined() || ShelterService.forLevel(level).reserved(next))) {
                p.displayClientMessage(Component.translatable("power.frostbases.aim_arm"),true);
                return;
            }
            if (other.insulated(side.getOpposite())) {
                p.displayClientMessage(Component.translatable("power.frostbases.other_collar"),true);
                return;
            }
        }
        if(own ? PhysicalPanel.repeating(this,p,9) :
            !interference(p,side.ordinal(),60,"Перекусывание стыка"))return;
        sleeves ^= 1 << side.ordinal();
        if(!own){
            var tool=p.getMainHandItem();
            boolean main=Part.CUTTERS.is(tool);
            if(!main)tool=p.getOffhandItem();
            if(Part.CUTTERS.is(tool))tool.hurtAndBreak(4,p,main?
                net.minecraft.world.entity.EquipmentSlot.MAINHAND:net.minecraft.world.entity.EquipmentSlot.OFFHAND);
            PowerGrid.cut(p.serverLevel(),worldPosition,p);
        }
        if (grid != null) grid.dirty();
        persist();
        sound(CONTACT);
        p.displayClientMessage(Component.translatable("power.frostbases." +
            (insulated(side) ? "insulated" : "restored")),true);
    }

    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel w) {PowerGrid.attach(w, this);checkMount();}
    }
    private void leave() {
        if (grid != null) grid.detach(this);
        active = false;
        circuit = null;
        grid = null;
    }
    @Override public void setRemoved() { leave(); super.setRemoved(); }
    @Override public void onChunkUnloaded() { leave(); super.onChunkUnloaded(); }
    void neighbor(BlockPos from) {
        if (grid != null && (bank != null || type == DISTRIBUTOR))
            grid.neighbor(this, from);
    }
    void install(ServerPlayer p, int left) {
        owner = p.getUUID();
        if(type.bracket())mountTracked=true;
        // On the floor the installer needs an upward view. A lintel mount
        // looks down. Only first placement uses this rule, never loading a save.
        if(station!=null && type.camera())station.pitch=Math.clamp(worldPosition.getY()-p.getBlockY(),0,4);
        if (bank != null) bank.restore(left);
        if (grid != null) grid.dirty();
        setChanged();
        if (type != CABLE) sound(INSTALL);
    }
    ItemStack kit(boolean transfer) {
        var result=FrostBases.kit(type).stack(series(),transfer && bank!=null?bank.stored():0);
        if(transfer && station!=null)station.pack(result);
        return result;
    }
    void releaseFuel() {
        if (type.engine()) bank.dropFuel();
    }

    // The intake is a visual receipt for one server-approved feed. Never transmit
    // slot data, and never spawn an item entity or predict an inventory debit.
    private static final int FEED=149, STRIKE=157, TAP=158;
    private long fedAt=Long.MIN_VALUE;
    private long struckAt=Long.MIN_VALUE;
    private boolean singleTap;
    void ringBell(boolean quiet){
        if(type!=BELL || level==null || level.isClientSide)return;
        sound(quiet?QUIET_TAP:CONTACT_BELL);
        level.blockEvent(worldPosition,getBlockState().getBlock(),quiet?TAP:STRIKE,0);
    }
    // Transient only. A late chunk load or a held input cannot replay a strike.
    public float hammerAngle(double time){
        double t=time-struckAt;
        if(t<0 || t>=21 || singleTap && t>=5)return 0;
        if(t>=14)t-=14;
        else if(t>=6)t-=6;
        if(t>5)return 0;
        return (float)(t<1?10*t:10*Math.cos((t-1)*1.95)*Math.exp(-(t-1)*.92));
    }
    void fed() { level.blockEvent(worldPosition,getBlockState().getBlock(),FEED,0); }
    boolean motionEvent(int event) {
        if(type==BELL && (event==STRIKE || event==TAP)){
            if(level.isClientSide){struckAt=level.getGameTime();singleTap=event==TAP;}
            return true;
        }
        if (event!=FEED || !type.engine()) return false;
        if (level.isClientSide) fedAt=level.getGameTime();
        return true;
    }
    public double feedAge(double time) { return time-fedAt; }

    public static boolean fuel(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(Items.COAL) || stack.is(Items.CHARCOAL) || stack.is(Items.COAL_BLOCK)) &&
            ItemStack.isSameItemSameComponents(stack, stack.getItem().getDefaultInstance());
    }

    /** Do not send comparator updates on every small FE debit. No synchronous chunk fetches. */
    void persist() {
        if (!(level instanceof ServerLevel w) || isRemoved() || touched == w.getGameTime() || !w.getServer().isSameThread()) return;
        var chunk = w.getChunkSource().getChunkNow(worldPosition.getX() >> 4, worldPosition.getZ() >> 4);
        if (chunk != null) {
            chunk.setUnsaved(true);
            touched = w.getGameTime();
        }
    }

    boolean editableFootprint() {
        if (!(level instanceof ServerLevel w) || RaidPolicy.held(w, worldPosition)) return false;
        for (int i = 1; i < type.cells(); i++) {
            var other = PowerFoot.other(getBlockState(), worldPosition, i);
            if (!w.hasChunkAt(other) || RaidPolicy.held(w, other)) return false;
        }
        return true;
    }
    boolean complete(ServerLevel w) {
        if (isRemoved() || !w.hasChunkAt(worldPosition) || w.getBlockEntity(worldPosition) != this) return false;
        for (int i = 1; i < type.cells(); i++) {
            BlockPos other = PowerFoot.other(getBlockState(), worldPosition, i);
            if (!w.hasChunkAt(other) || w.getBlockState(other) != PowerFoot.part(getBlockState(), i)) return false;
        }
        return true;
    }

    boolean livePort() {
        if (!(level instanceof ServerLevel w) || !w.getServer().isSameThread() || isRemoved() || grid == null) return false;
        var s = ShelterService.forLevel(w);
        if (s == null || s.paused() || w.getServer().getPlayerList().getPlayers().isEmpty() ||
                !w.shouldTickBlocksAt(ChunkPos.asLong(worldPosition)) || circuit != null && circuit.oversize) return false;
        for (int i = 1; i < type.cells(); i++)
            if (!w.shouldTickBlocksAt(ChunkPos.asLong(PowerFoot.other(getBlockState(), worldPosition, i)))) return false;
        return complete(w) && editableFootprint() && !unsupported();
    }
    IEnergyStorage port(Direction side) {
        if (plant!=null) return side!=null && socket(side)?plant:null;
        if (type == INLET) return side == front().getOpposite() ? bank : null;
        return side != null && socket(side) ? bank : null;
    }

    private boolean withinReach(ServerPlayer p, BlockPos pos) {
        double max = Math.min(Rules.REACH.get(), p.blockInteractionRange() + .5);
        var aim = Vec3.atCenterOf(pos);
        if (type.door() && access.isOpen()) {
            var jamb=front().getClockWise();
            var offset=pos.subtract(worldPosition);
            if (offset.getX()!=0 || offset.getZ()!=0) jamb=jamb.getOpposite();
            aim=aim.add(Vec3.atLowerCornerOf(jamb.getNormal()).scale(.46));
        }
        if(type==SNARE)aim=aim.add(0,-.45,0);
        if (type.wall() || type == METER || type == REMOTE || type == CALL) aim = aim.subtract(Vec3.atLowerCornerOf(front().getNormal()).scale(.32));
        if (aim.distanceToSqr(p.getEyePosition()) > max*max) return false;
        if(type.airway()){
            // A hollow duct has no selectable centre. Trace to its real rim.
            for(double x:new double[]{.032,.968})for(double y:new double[]{.032,.968})for(double z:new double[]{.032,.968}){
                var edge=Vec3.atLowerCornerOf(pos).add(x,y,z);
                if(edge.distanceToSqr(p.getEyePosition())>max*max)continue;
                var ray=level.clip(new ClipContext(p.getEyePosition(),edge,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
                if(ray.getType()==HitResult.Type.BLOCK && ray.getBlockPos().equals(pos))return true;
            }
        }
        var hit = level.clip(new ClipContext(p.getEyePosition(), aim, type.door() ? ClipContext.Block.OUTLINE : ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK) return false;
        if (hit.getBlockPos().equals(worldPosition)) return true;
        for (int i = 1; i < type.cells(); i++)
            if (hit.getBlockPos().equals(PowerFoot.other(getBlockState(), worldPosition, i))) return true;
        return false;
    }
    boolean inReach(ServerPlayer p) {
        if (p.level() != level || !complete(p.serverLevel())) return false;
        if (withinReach(p, worldPosition)) return true;
        for (int i = 1; i < type.cells(); i++)
            if (withinReach(p, PowerFoot.other(getBlockState(), worldPosition, i))) return true;
        return false;
    }
    boolean permitted(ServerPlayer p) {
        var service = ShelterService.forLevel(level);
        return service != null && service.player(p) && YardPractice.owns(p,owner) &&
            editableFootprint() && inReach(p);
    }
    void open(ServerPlayer p) {
        if (!p.containerMenu.getCarried().isEmpty()) return;
        if (plant!=null) {plant.use(p,p.getMainHandItem());return;}
        if (station!=null) { station.use(p,p.getMainHandItem(),null);return; }
        if (access != null) { access.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND); return; }
        if (type == CABLE) {
            if (!(level instanceof ServerLevel w) || !complete(w) || !withinReach(p, worldPosition)) return;
            var info=Component.translatable("power.frostbases.line_info", Integer.bitCount(physical),
                Rules.LINE.get(), Component.translatable(PowerMenu.stateKey(state)));
            if (sleeves!=0) info.append(Component.translatable("power.frostbases.sleeves",Integer.bitCount(sleeves)));
            p.displayClientMessage(info,true);
            return;
        }
        if (!permitted(p)) {
            ShelterService.hint(p, "Нет доступа к прибору. Проверьте сборку и подойдите ближе.");
            return;
        }
        var name = kit(false).getHoverName();
        p.openMenu(new SimpleMenuProvider((id, inv, who) -> new PowerMenu(id, inv, this), name), buf -> {
            buf.writeEnum(type);
            buf.writeEnum(series());
        });
    }
    boolean toggle(int button) {
        if(button==7 && type.storage()){bank.cycleReserve();sound(CONTACT);return true;}
        if(button==7 && type.engine()){bank.toggleEconomy();sound(CONTACT);return true;}
        if (button == 6 && type == INLET) { panel.reverse(); return true; }
        if (button == 5 && (type == INLET || type == METER)) { panel.adjust(); return true; }
        if (button == 0 && type.switchable()) enabled = !enabled;
        else if (button >= 1 && button <= 3 && type == DISTRIBUTOR) switches ^= 1 << (button - 1);
        else return false;
        if (grid != null && type == DISTRIBUTOR) grid.dirty();
        persist();
        if (type == DISTRIBUTOR || type.engine()) sound(CONTACT);
        else sound(enabled ? ON : OFF);
        return true;
    }

    void sound(EquipmentSeries.Signal cue) {
        var sound = BuiltInRegistries.SOUND_EVENT.get(FrostBases.key(series().soundPath(cue)));
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, cue==CONTACT_BELL?1f:.52f, 1f);
    }
    private void sounds(State next, boolean run, long now) {
        if (!sounded) {
            sounded = true;
            if (!(type.engine() && run)) return;
        }
        if (lastCue != Long.MIN_VALUE && now - lastCue < 12) return;
        if (type.engine() && working != run) sound(run ? ENGINE_START : ENGINE_STOP);
        else if (type == WIND && !working && run) sound(ROTOR);
        else if (next != state && next == State.BACKUP && type.storage()) sound(RESERVE);
        else if (next != state && (next == State.LOW || next == State.NO_FUEL || next == State.INSUFFICIENT)) sound(LOW);
        else if (working && !run && type == LAMP && enabled) sound(LOAD_LOST);
        else if (!working && run && type == LAMP) sound(CONTACT);
        else return;
        lastCue = now;
    }

    /** A loaded but protected machine is electrically absent. Keep inventory, switches and
     * contacts untouched. One cosmetic update turns off the lamp or the cable indicator. */
    void suspend() {
        if (station!=null) station.stop();
        if (access != null) access.power(false,true);
        if (panel != null) panel.sleep();
        if (sleeping) return;
        sleeping = true;
        if(type.comparator())compare(0);
        lastWire = -1;
        working = sounded = false;
        state = State.ISOLATED;
        rate = 0;
        var current = getBlockState();
        BlockState dark = switch (type) {
            case LAMP -> current.setValue(BlockStateProperties.LIT, false);
            case CABLE -> current.setValue(PowerBlock.Wire.LINE, PowerBlock.Line.COLD);
            default -> current;
        };
        int old = visual;
        visual &= ~(3 | 512 | 131072);
        if (current != dark) {
            dimming = dark;
            try { level.setBlock(worldPosition, dark, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); }
            finally { dimming = null; }
        } else if (old != visual && type != CABLE)
            level.sendBlockUpdated(worldPosition, current, current, Block.UPDATE_CLIENTS);
    }
    boolean dimming(BlockState next) { return !active && dimming != null && dimming == next; }

    /** Coarse signals at the root block only. They are readings for comparators,
     * not strong redstone outputs. Nothing reveals names, inventories or rights.
     * Reserve 15 for fully charged or a complete batch, 0 for an empty gauge. */
    private int analog=-1;
    int indication(){return active && !sleeping?Math.max(0,analog):0;}
    private static int fraction(int value,int full){
        if(full<=0 || value<=0)return 0;
        return value>=full?15:1+(int)(14L*value/full);
    }
    private int gauge(){
        if(type.storage())return fraction(bank.stored(),type.volume());
        return switch(type){
            case FABRICATOR -> plant.slots.getItem(3).isEmpty()?fraction(plant.progress(),plant.goal()):15;
            case CHARGER -> fraction(plant.progress(),plant.goal());
            case SLUICE,CISTERN -> fraction(station.water.stored(),station.water.capacity());
            case BLOWER,DIFFUSER -> fraction(station.charge,Rules.MIST_CAP.get());
            case SENTRY,SNARE -> fraction(station.charge,station.guard.capacity());
            default -> 0;
        };
    }
    private void compare(int signal){
        if(analog==signal)return;
        analog=signal;
        // Never run neighbour callbacks inside allocation or an item transfer.
        if(level instanceof ServerLevel w && !isRemoved() && w.getChunkSource().getChunkNow(
            worldPosition.getX()>>4,worldPosition.getZ()>>4)!=null)
            w.scheduleTick(worldPosition,getBlockState().getBlock(),1);
    }

    /** Only transitions change block states. Animated motion itself is client-side. */
    void show(State next, Face face, int steps, boolean run, int local, long time) {
        sleeping = false;
        if(type.comparator())compare(next==State.OVERSIZE?0:gauge());
        var current = getBlockState();
        BlockState update = current;
        rate = local;
        if (type == CABLE) {
            var line = switch (face) {
                case LIVE -> PowerBlock.Line.LIVE;
                case LOW -> PowerBlock.Line.LOW;
                case DARK -> PowerBlock.Line.COLD;
            };
            if (current.getValue(PowerBlock.Wire.LINE) != line || lastWire != physical ||
                    current.getValue(PowerBlock.Wire.BAND) != (sleeves!=0)) {
                update = PowerBlock.Wire.wire(current, physical, line).setValue(PowerBlock.Wire.BAND,sleeves!=0);
                lastWire = physical;
            }
        } else {
            sounds(next, run, time);
            if (type == LAMP) update = current.setValue(BlockStateProperties.LIT, run);
        }
        state = next;
        working = run;
        int previous = visual;
        visual = face.ordinal() | (Math.clamp(steps, 0, 10) << 2) | (switches << 6) | (run ? 512 : 0) |
            (enabled ? 1024 : 0) | (next == State.UNPLUGGED || next == State.ISOLATED || next == State.NO_SOURCE ? 2048 : 0) |
            (branchMask() << 12) | (access!=null && access.closing()?32768:0) |
            (panel == null ? 0 : panel.dials()) | ((type==LAMP && run?warning:0)<<21);
        if (current != update) level.setBlock(worldPosition, update, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        else if (type != CABLE && previous != visual) level.sendBlockUpdated(worldPosition, current, current, Block.UPDATE_CLIENTS);
    }
    private int lastWire = -1;

    @Override protected void saveAdditional(CompoundTag data, HolderLookup.Provider lookup) {
        super.saveAdditional(data, lookup);
        if (owner != null) data.putUUID("owner", owner);
        if(mountTracked)data.putBoolean("mountTracked",true);
        if(lined())Conduit.write(data,lining);
        if (sleeves != 0) data.putInt("sleeves",sleeves);
        data.putBoolean("enabled", enabled);
        if (type == DISTRIBUTOR) data.putInt("contacts", switches);
        if (bank != null) bank.save(data, lookup);
        if (panel != null) panel.save(data);
        if (access != null) access.save(data);
        if (fittings!=null) fittings.save(data,lookup);
        if (plant!=null) plant.save(data,lookup);
        if (station!=null) {station.save(data);if(station.still!=null)station.still.save(data,lookup);}
    }
    @Override protected void loadAdditional(CompoundTag data, HolderLookup.Provider lookup) {
        super.loadAdditional(data, lookup);
        owner = data.hasUUID("owner") ? data.getUUID("owner") : null;
        mountTracked=data.getBoolean("mountTracked");
        if(type.recess())lining=Conduit.read(data);
        if (type == CABLE) sleeves = data.getInt("sleeves") & 63;
        if (data.contains("enabled") && type.switchable()) enabled = data.getBoolean("enabled");
        if (data.contains("contacts") && type == DISTRIBUTOR) switches = data.getInt("contacts") & 7;
        if (bank != null) bank.load(data, lookup);
        if (panel != null) panel.load(data);
        if (access != null) access.load(data);
        if (fittings!=null) fittings.load(data,lookup);
        if (plant!=null) plant.load(data,lookup);
        if (station!=null) {station.load(data);if(station.still!=null)station.still.load(data,lookup);}
    }
    private boolean liningSynced;
    @Override public void setBlockState(BlockState next){
        boolean was=lined();
        super.setBlockState(next);
        if(type!=null && type.recess() && was!=lined()){
            liningSynced=false;
            if(level!=null && level.isClientSide){requestModelDataUpdate();wallListener.accept(this);}
        }
    }
    private static java.util.function.Consumer<PowerNode> wallListener = n -> {};
    public static void onWallDisplay(java.util.function.Consumer<PowerNode> listener) { wallListener=listener; }
    public WallCover cover() { return type==SECRET ? access.swatches : lined()?new WallCover(lining,lining):WallCover.FALLBACK; }
    @Override public net.neoforged.neoforge.client.model.data.ModelData getModelData() {
        return type==SECRET || lined() ? net.neoforged.neoforge.client.model.data.ModelData.of(WallCover.SWATCH,cover()) :
            net.neoforged.neoforge.client.model.data.ModelData.EMPTY;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        CompoundTag tag = new CompoundTag();
        if (type != CABLE) tag.putInt("dials", visual);
        if(lined())Conduit.write(tag,lining);
        if(mast())tag.putBoolean("mast",true);
        if((type==CHARGER || type==FABRICATOR) && plant.image()!=0)tag.putInt("tool",plant.image());
        if(station!=null) tag.putInt("instrument",station.dial);
        if (type == SECRET && GateBlock.skin(getBlockState())==WallCover.CUSTOM) cover().write(tag);
        if (type.door() && GateBlock.open(getBlockState())) tag.putLong("openedTick",openingTick());
        if ((type==SECRET || type==LOCK) && mirrored()) tag.putBoolean("mirror",true);
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return type == CABLE && !lined() ? null : ClientboundBlockEntityDataPacket.create(this);
    }
    private static java.util.function.Consumer<PowerNode> motorListener = n -> {};
    public static void onMotorDisplay(java.util.function.Consumer<PowerNode> listener) { motorListener = listener; }
    @Override public void handleUpdateTag(CompoundTag data, HolderLookup.Provider lookup) {
        visual = data.getInt("dials");
        if(type.recess() && data.contains("lining")){
            var next=Conduit.read(data);
            if(!next.equals(lining) || !liningSynced){
                lining=next;liningSynced=true;
                requestModelDataUpdate();wallListener.accept(this);
            }
        }
        if(type==DISPATCH)fittings.aerial=data.getBoolean("mast");
        if(type==CHARGER || type==FABRICATOR)plant.image(data.getInt("tool"));
        if(station!=null) station.dial=data.getInt("instrument");
        if (type.door()) access.openedTick=data.getLong("openedTick");
        if (type==SECRET || type==LOCK) access.mirrored=data.getBoolean("mirror");
        if (type==SECRET) {
            var next=WallCover.read(data);
            if (!next.equals(access.swatches)) {
                access.swatches=next;
                requestModelDataUpdate();
                wallListener.accept(this);
            }
        }
        if (type.engine() || type==SLUICE) motorListener.accept(this);
    }
    @Override public void onDataPacket(net.minecraft.network.Connection c, ClientboundBlockEntityDataPacket data,
            HolderLookup.Provider lookup) { handleUpdateTag(data.getTag(), lookup); }
}
