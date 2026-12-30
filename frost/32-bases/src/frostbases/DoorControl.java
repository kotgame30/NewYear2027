package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import static frostbases.GateBlock.OPEN;
import static frostbases.GateBlock.SKIN;
import static frostbases.EquipmentSeries.Signal.*;

/** Attached to the existing power root. Only the server sees passes, grants, lock settings and limits. */
final class DoorControl {
    private static final ThreadLocal<Seal> SEALING=new ThreadLocal<>();
    private record Seal(Level level,BlockPos pos,BlockState next) {}
    record Guest(UUID id,String name,long until) {}
    final PowerNode node;
    private UUID series=UUID.randomUUID();
    // Public ink for matching a card to a lock. Never compared to authorize entry.
    int stamp=java.util.concurrent.ThreadLocalRandom.current().nextInt(1,AccessMenu.STAMPS+1);
    private final Map<UUID,Guest> guests=new LinkedHashMap<>();
    private boolean lit;
    private int code=-1, errors;
    int label;
    private long blockedUntil, relayUntil, closeAt, sliding;
    private final DoorSound stroke=new DoorSound();
    boolean closing() { return sliding!=0; }
    private long lastDenied=Long.MIN_VALUE;
    private int revision;
    WallCover swatches = WallCover.FALLBACK;
    private long nextSample;
    final Knock knock;
    FrameLatch.Setting pull;
    UUID identity() { return series; }
    void setPull(FrameLatch.Setting key) {
        node.grid.pulls.remove(this);
        pull=key;
        knock.choose(0);
        node.grid.pulls.index(this);
        changed();
        node.sound(CONTACT);
    }
    void changeKnock() {
        if (pull!=null) { setPull(null); return; }
        knock.cycle(); changed(); node.sound(CONTACT);
    }
    static final int LIMIT=12;

    DoorControl(PowerNode node) { this.node=node; knock=node.type()==PowerType.SECRET?new Knock():null; }
    ServerLevel level() { return (ServerLevel)node.getLevel(); }
    // A neighbor change elsewhere may schedule the grid for a rebuild. Keep the screen until
    // we know this particular line lost FE, but defer actual releases on an unsettled circuit.
    boolean powered() {
        return node.active && node.grid!=null && node.circuit!=null && !node.circuit.oversize &&
            node.livePort() && (node.type().upkeep()==0 || lit);
    }
    boolean live() {
        return powered() && (node.type().upkeep()==0 || node.grid.current());
    }
    boolean isOpen() { return node.type().door() && node.getBlockState().getValue(OPEN); }
    boolean acceptsCode() { return code>=0; }
    boolean owner(ServerPlayer p) { return YardPractice.owns(p,node.owner()); }
    int revision() { return revision; }
    private BaseStore clock() { return ShelterService.forLevel(level()).store; }
    long now() { return clock().now; }
    long blocked() { return Math.max(0,blockedUntil-now()); }
    long retry() { return Math.max(0,relayUntil-now()); }
    private void changed() { revision++; node.setChanged(); }
    Guest guest(UUID subject) {
        Guest g=guests.get(subject);
        return g!=null && g.until()>now()?g:null;
    }
    List<Guest> roster(ServerPlayer owner) {
        var result=new LinkedHashMap<UUID,Guest>();
        for (Guest g : guests.values()) if (g.until()>now()) result.put(g.id(),g);
        var service=ShelterService.forLevel(level());
        if (service!=null) for (var p : level().players()) {
            if (result.size()>=LIMIT) break;
            if (p!=owner && p.distanceToSqr(owner)<=100 && service.player(p))
                result.putIfAbsent(p.getUUID(),new Guest(p.getUUID(),p.getGameProfile().getName(),0));
        }
        return List.copyOf(result.values());
    }
    boolean grant(ServerPlayer owner,Guest selected,int button) {
        if (button==AccessMenu.REVOKE) {
            if (guests.remove(selected.id())==null) return false;
        } else {
            var service=ShelterService.forLevel(level());
            var target=level().getServer().getPlayerList().getPlayer(selected.id());
            if (service==null || target==null || !service.player(target) || owner==target || target.distanceToSqr(owner)>100)
                return false;
            guests.values().removeIf(g->g.until()<=now());
            if (!guests.containsKey(target.getUUID()) && guests.size()>=LIMIT) return false;
            long duration=button==AccessMenu.SHORT?Rules.SHORT.get():Rules.LONG.get();
            long until=button==AccessMenu.ALWAYS?Long.MAX_VALUE:clock().until(1200L*duration);
            guests.put(target.getUUID(),new Guest(target.getUUID(),target.getGameProfile().getName(),until));
        }
        changed();
        node.sound(CONTACT);
        return true;
    }

    /** Power loss and restart remove the open latch. No code change, ownership change or energy refund. */
    void power(boolean powered,boolean force) {
        lit=powered;
        if (!isOpen()) { closeAt=sliding=0; stroke.reset(); return; }
        if(!force && sliding==0)stroke.tick(node,now());
        if (force || (closeAt==0 && sliding==0)) set(false,true);
        else if (sliding!=0 && now()>=sliding || sliding==0 && (!powered || closeAt<=now()))
            set(false,false);
    }
    static boolean sealing(Level w,BlockPos pos,BlockState old,BlockState next) {
        var seal=SEALING.get();
        return seal!=null && seal.level()==w && seal.pos().equals(pos) && seal.next()==next &&
            (old.getBlock() instanceof GateBlock || old.getBlock() instanceof GateLeaf) &&
            old.getValue(OPEN) && old.setValue(OPEN,false)==next;
    }
    private BlockPos cell(BlockState state,int i) {
        return i==0?node.getBlockPos():PowerFoot.other(state,node.getBlockPos(),i);
    }
    private boolean occupied(BlockState state) {
        int last=node.type().cells()-1;
        AABB range=new AABB(node.getBlockPos()).minmax(new AABB(cell(state,last)));
        if (node.type()!=PowerType.SECRET)
            range=node.front().getAxis()==Direction.Axis.Z?range.deflate(0,0,.26):range.deflate(.26,0,0);
        return !level().getEntitiesOfClass(LivingEntity.class,range,e->e.isAlive() && !e.isSpectator()).isEmpty();
    }
    long openedTick;
    // Ephemeral provenance, never put in the public update tag or persist as
    // ownership. Automatic closure inherits the opening/closing action.
    UUID contactActor;
    long contactTick=Long.MIN_VALUE/2;
    private UUID openingActor,pendingActor;
    private boolean pendingSet;
    boolean mirrored;
    // At opening time prefer the side with a complete wall to cover and clear runners.
    // Count just four sweep cells per track, never ticket or displace a neighbour.
    private int parking(Direction direction) {
        int score=0;
        var w=level();
        for (int row=0;row<2;row++) {
            var edge=node.getBlockPos().relative(direction).above(row);
            if (!w.hasChunkAt(edge)) return -99;
            if (w.getBlockState(edge).isSolidRender(w,edge)) score++;
            for (int sign=-1;sign<=1;sign+=2) {
                var sweep=edge.relative(node.front(),sign);
                if (!w.hasChunkAt(sweep)) return -99;
                if (!w.getBlockState(sweep).getCollisionShape(w,sweep).isEmpty()) score-=4;
            }
        }
        return score;
    }
    boolean set(boolean open,boolean force){return move(open,force,null,false);}
    boolean setBy(boolean open,boolean force,ServerPlayer actor){return move(open,force,actor,true);}
    private boolean move(boolean open,boolean force,ServerPlayer actor,boolean explicit) {
        if (!node.type().door() || isOpen()==open || !node.complete(level()) || open && !live()) return false;
        var state=node.getBlockState();
        UUID who=YardPractice.actor(actor);
        if(!open && explicit){pendingActor=who;pendingSet=true;}
        if (!open && !force) {
            if (occupied(state)) {
                if(explicit && actor!=null && InatorButton.visibleScanner(node))
                    WorkshopBeat.tell(node,actor,WorkshopBeat.Moment.OBSTRUCTED);
                if(sliding!=0)stroke.open(node,now(),false);
                sliding=0; closeAt=now()+8; return false;
            }
            if (sliding==0) {
                sliding=now()+GateBlock.duration(node.type())+1;
                stroke.close(node);
                return true;
            }
            if (now()<sliding) return false;
        }
        sliding=0;
        if(open){
            openingActor=who;contactActor=who;
        }else{
            contactActor=pendingSet?pendingActor:openingActor;openingActor=null;
        }
        pendingSet=false;pendingActor=null;contactTick=level().getGameTime();
        openedTick=open ? level().getGameTime() : 0;
        // A powered single door keeps its stop even while it is closed. A
        // concealed facade chooses the covered side afresh on each opening.
        if (node.type()==PowerType.SECRET)
            mirrored=open && parking(node.front().getCounterClockWise())>parking(node.front().getClockWise());
        var target=state.setValue(OPEN,open);
        for (int i=node.type().cells()-1;i>=0;i--) {
            BlockPos pos=cell(state,i);
            BlockState next=i==0?target:GateLeaf.part(target,i);
            if (!open) SEALING.set(new Seal(level(),pos,next));
            boolean changed;
            try {
                changed=level().setBlock(pos,next,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
            } finally { if (!open) SEALING.remove(); }
            if(changed)MechanicalSeal.gateChanged(level(),pos,open,contactActor);
        }
        if(open && explicit && !force && actor!=null && actor.serverLevel()==level()
                && node.getBlockPos().closerToCenterThan(actor.position(),5)) InatorButton.scan(node);
        closeAt=open?now()+Rules.HOLD.get()*20L:0;
        if(force)stroke.reset();
        else if(open)stroke.open(node,now(),true);
        else stroke.stop(node);
        return true;
    }

    /** Call after validating access, reach and visibility of the frame or panel.
     * An occupied threshold already schedules a retry. Explain that single case. */
    void closeByHand(ServerPlayer p) {
        if (!isOpen() || closing()) return;
        if (!setBy(false,false,p)) PhysicalPanel.hint(p,"threshold");
    }

    boolean present(ServerPlayer p) {
        var s=ShelterService.forLevel(node.getLevel());
        return s!=null && s.player(p) && node.editableFootprint() && node.inReach(p);
    }
    boolean inside(ServerPlayer p) {
        var delta=p.position().subtract(Vec3.atCenterOf(node.getBlockPos()));
        return delta.dot(Vec3.atLowerCornerOf(node.front().getNormal()))<-.3;
    }
    static boolean exitFrozen(ServerPlayer p,BlockPos pos) {
        var n=GateBlock.root(p.serverLevel(),pos);
        return n!=null && n.access.exit(p);
    }
    /** The internal crash bar moves only its user through the leaf. The latch remains closed. */
    private boolean exit(ServerPlayer p) {
        var s=ShelterService.forLevel(node.getLevel());
        if (s==null || !s.player(p) || isOpen() || !inside(p) || !node.inReach(p) || p.isPassenger() ||
                p.isVehicle() || p.isSleeping() || p.isFallFlying() || p.isSwimming()) return false;
        BlockPos at=node.getBlockPos();
        if (node.type().wide()) {
            var right=at.relative(node.front().getCounterClockWise());
            if (right.distToCenterSqr(p.position())<at.distToCenterSqr(p.position())) at=right;
        }
        Vec3 centre=Vec3.atBottomCenterOf(at);
        Vec3 offset=p.position().subtract(centre);
        double lateral=offset.dot(Vec3.atLowerCornerOf(node.front().getClockWise().getNormal()));
        if (Math.abs(lateral)>.78 || Math.abs(offset.y)>.6 ||
                offset.dot(Vec3.atLowerCornerOf(node.front().getNormal())) < -1.72) {
            hint(p,"step_closer");
            return true;
        }
        BlockPos landing=at.relative(node.front());
        Vec3 dest=Vec3.atBottomCenterOf(landing);
        var body=p.getBoundingBox().move(dest.subtract(p.position()));
        if (!level().hasChunkAt(landing) || !level().getWorldBorder().isWithinBounds(body) ||
                !level().noCollision(p,body) || level().containsAnyLiquid(body) ||
                !level().getBlockState(landing.below()).isFaceSturdy(level(),landing.below(),Direction.UP) ||
                level().getBlockState(landing).getBlock() instanceof GateBlock) {
            hint(p,"exit_blocked");
            return true;
        }
        p.teleportTo(dest.x,dest.y,dest.z);
        node.sound(LATCH);
        hint(p,"exit");
        return true;
    }
    private boolean pass(ItemStack item) {
        if (!item.is(FrostBases.PASS.get())) return false;
        var data=item.get(DataComponents.CUSTOM_DATA);
        if (data==null) return false;
        var t=data.copyTag();
        return t.hasUUID("ticket") && t.getUUID("ticket").equals(series);
    }
    boolean issue(ServerPlayer p) {
        ItemStack item=ItemStack.EMPTY;
        var bag=p.getInventory();
        for(int i=-2;i<36;i++){
            var pass=i==-2?p.getMainHandItem():i==-1?p.getOffhandItem():bag.getItem(i);
            if(!pass.is(FrostBases.PASS.get()) || pass.getCount()!=1 || !pass.getComponentsPatch().isEmpty())continue;
            item=pass;break;
        }
        if(item.isEmpty())return false;
        CustomData.update(DataComponents.CUSTOM_DATA,item,t->{
            t.putUUID("ticket",series);
            t.putInt("ink",stamp);
        });
        item.set(DataComponents.CUSTOM_MODEL_DATA,new CustomModelData(node.series().ordinal()+1));
        node.setChanged();
        p.getInventory().setChanged();
        p.inventoryMenu.broadcastChanges();
        node.sound(LINK);
        return true;
    }
    void rotate() {
        series=UUID.randomUUID();
        stamp=1+(stamp-1+java.util.concurrent.ThreadLocalRandom.current().nextInt(1,AccessMenu.STAMPS))%AccessMenu.STAMPS;
        changed(); node.sound(CONTACT);
    }
    void name() { label=(label+1)%8; changed(); node.sound(CONTACT); }
    void facade() {
        if (!node.type().door() || isOpen()) return;
        int next = (GateBlock.skin(node.getBlockState())+1)%6;
        if (node.type()==PowerType.SECRET && next==WallCover.CUSTOM) {
            var adjacent=WallCover.nearby(node);
            if (adjacent!=null) { changeFinish(next,adjacent); return; }
            next=0;
        }
        changeFinish(next,WallCover.FALLBACK);
    }
    void paint(ServerPlayer p,ItemStack held,BlockPos hit) {
        if (knock!=null && !owner(p)) return;
        if (!node.type().door() || !p.containerMenu.getCarried().isEmpty() || !node.permitted(p)) {
            PhysicalPanel.hint(p,"denied"); return;
        }
        if (isOpen()) { PhysicalPanel.hint(p,"shut"); return; }
        long tick = level().getGameTime();
        boolean repeat = tick < nextSample;
        nextSample = tick+6;
        if (repeat) return;
        if (node.type()==PowerType.SECRET) {
            BlockState sample=WallCover.material(held);
            if (sample==null) { PhysicalPanel.hint(p,"cube"); return; }
            boolean top=hit.equals(node.getBlockPos().above());
            int old=GateBlock.skin(node.getBlockState());
            BlockState base=old==WallCover.CUSTOM?swatches.lower():WallCover.stock(old);
            changeFinish(WallCover.CUSTOM,new WallCover(top?base:sample,sample));
            PhysicalPanel.hint(p,top?"upper":"wall",sample.getBlock().getName());
        }
    }
    void installCover() {
        var adjacent=WallCover.nearby(node);
        if (adjacent!=null) changeFinish(WallCover.CUSTOM,adjacent);
    }
    private void changeFinish(int finish,WallCover material) {
        if (!node.complete(level()) || !node.editableFootprint() || isOpen()) return;
        var state=node.getBlockState();
        var next=state.setValue(SKIN,finish);
        swatches=material;
        // Preflight the entire footprint before touching any section. A repaint is not a
        // new door: owner, passes, code, damage, routing and every timer stay on this root.
        for (int i=node.type().cells()-1;i>0;i--)
            level().setBlock(cell(state,i),GateLeaf.part(next,i),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
        if (state!=next) level().setBlock(node.getBlockPos(),next,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
        else level().sendBlockUpdated(node.getBlockPos(),state,state,Block.UPDATE_CLIENTS);
        changed();
        node.sound(LATCH);
    }
    void changeCode(int digits) {
        code=digits;
        errors=0;
        blockedUntil=0;
        changed();
        node.sound(LINK);
    }
    boolean tryCode(int digits,ServerPlayer p) {
        if (blocked()>0 || code<0 || !live() || isOpen()) return false;
        boolean match=digits==code;
        if (match) errors=0;
        else if (++errors>=3) {
            blockedUntil=clock().until(Rules.LOCKOUT.get()*20L);
            if(InatorButton.visibleScanner(node))WorkshopBeat.tell(node,p,WorkshopBeat.Moment.REFUSED);
            errors=0;
        }
        node.setChanged();
        if (!match) { denied(); return false; }
        return setBy(true,false,p);
    }
    void reserveRelay() { relayUntil=clock().until(Rules.RETRY.get()*20L); node.setChanged(); }
    private void denied() {
        if (lastDenied==Long.MIN_VALUE || now()-lastDenied>15) {
            lastDenied=now();
            node.sound(ACCESS_DENIED);
            node.deniedCatch();
        }
    }
    static void hint(ServerPlayer p,String key) {
        p.displayClientMessage(Component.translatable("door.frostbases."+key),true);
    }

    boolean remote(DoorControl other) {
        return node.type()==PowerType.REMOTE && live() && other.node.type().electric() &&
            Objects.equals(node.owner(),other.node.owner()) && other.live() && node.circuit==other.node.circuit;
    }
    List<DoorControl> remotes() {
        if (node.type()!=PowerType.REMOTE || !live()) return List.of();
        return node.circuit.entrances.stream().filter(n->n.type().electric() && Objects.equals(n.owner(),node.owner()))
            .map(n->n.access).toList();
    }
    boolean invited(ServerPlayer p) {
        return owner(p) || guest(p.getUUID())!=null || pass(p.getMainHandItem()) || pass(p.getOffhandItem());
    }
    boolean reverseDoor(ServerPlayer p){
        if(node.type()!=PowerType.LOCK || !owner(p) || !node.permitted(p) || isOpen() || closing())return false;
        mirrored=!mirrored;changed();
        var state=node.getBlockState();
        level().sendBlockUpdated(node.getBlockPos(),state,state,Block.UPDATE_CLIENTS);
        node.sound(CONTACT);return true;
    }
    void interact(ServerPlayer p,InteractionHand hand) { interact(p,hand,false); }
    void interact(ServerPlayer p,InteractionHand hand,boolean upper) {
        if (!p.containerMenu.getCarried().isEmpty() || !present(p)) return;
        if (node.type()==PowerType.REMOTE) {
            if (!owner(p)) { denied(); hint(p,"denied"); return; }
            if (!live()) { hint(p,"no_power"); return; }
            AccessMenu.show(this,p,AccessMenu.Page.REMOTE);
            return;
        }
        // Sneaking with an empty main hand or a blank pass always reaches the owner's controls.
        if (owner(p) && (p.isShiftKeyDown() || Part.wrench(p.getItemInHand(hand)) || p.getItemInHand(hand).is(FrostBases.PASS.get()))) {
            AccessMenu.show(this,p,AccessMenu.Page.MANAGE);
            return;
        }
        boolean invited=invited(p);
        if (invited && live()) {
            boolean rehearsal=owner(p) && !YardPractice.privateYard(p) && p.getTags().contains("frostbases_playground") &&
                !level().getServer().isDedicatedServer() && !level().getServer().isPublished() &&
                level().getServer().isSingleplayerOwner(p.getGameProfile());
            if (knock!=null && (!owner(p) || rehearsal) && !isOpen() && !inside(p)) {
                if (pull!=null) { if (owner(p)) PhysicalPanel.hint(p,"frame_external"); return; }
                if (!knock.accept(p,upper)) return;
            }
            if (isOpen()) closeByHand(p);
            else setBy(true,false,p);
            return;
        }
        if (exit(p)) return;
        if (knock!=null && !invited) return;
        if (!live()) { hint(p,"no_power"); return; }
        if (!owner(p) && node.type().electric() && !isOpen()) {
            AccessMenu.show(this,p,AccessMenu.Page.KEYPAD);
            return;
        }
        denied();
        hint(p,"denied");
    }
    void save(CompoundTag root) {
        if (node.type()==PowerType.REMOTE) return;
        var t=new CompoundTag();
        t.putUUID("batch",series);
        t.putInt("ink",stamp);
        t.putInt("label",label);
        if (node.type()==PowerType.LOCK && mirrored) t.putBoolean("reverse",true);
        if (node.type()==PowerType.SECRET && GateBlock.skin(node.getBlockState())==WallCover.CUSTOM) swatches.write(t);
        if (pull!=null) pull.write(t);
        else if (knock!=null && knock.index()!=0) t.putInt("knock",knock.index());
        t.putInt("code",code);
        t.putInt("errors",errors);
        t.putLong("blocked",blockedUntil);
        t.putLong("relay",relayUntil);
        var list=new ListTag();
        for (Guest g : guests.values()) {
            var entry=new CompoundTag();
            entry.putUUID("id",g.id()); entry.putString("name",g.name()); entry.putLong("until",g.until());
            list.add(entry);
        }
        t.put("guests",list);
        root.put("door",t);
    }
    void load(CompoundTag root) {
        if (!root.contains("door")) return;
        var t=root.getCompound("door");
        if (node.type()==PowerType.LOCK) mirrored=t.getBoolean("reverse");
        if (node.type()==PowerType.SECRET) {
            swatches=WallCover.read(t);
            if (node.grid!=null) node.grid.pulls.remove(this);
            pull=FrameLatch.Setting.read(t);
            if (node.grid!=null) node.grid.pulls.index(this);
            knock.choose(pull==null?t.getInt("knock"):0);
        }
        if (t.hasUUID("batch")) series=t.getUUID("batch");
        if (t.contains("ink")) stamp=Math.clamp(t.getInt("ink"),1,AccessMenu.STAMPS);
        label=Math.clamp(t.getInt("label"),0,7);
        code=t.contains("code")?Math.clamp(t.getInt("code"),-1,9999):-1;
        errors=Math.clamp(t.getInt("errors"),0,2);
        blockedUntil=t.getLong("blocked"); relayUntil=t.getLong("relay");
        guests.clear();
        for (Tag data : t.getList("guests",Tag.TAG_COMPOUND)) {
            var g=(CompoundTag)data;
            if (guests.size()>=LIMIT || !g.hasUUID("id")) break;
            UUID id=g.getUUID("id");
            guests.put(id,new Guest(id,g.getString("name"),g.getLong("until")));
        }
    }
}
