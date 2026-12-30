package frostbases;

import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.*;

/** Optional prop on the laboratory shell. Zero FE, no redstone and no state changes:
 * just a rate-limited vanilla block event to the players who can see this machine.
 * X runs from the viewer's left across the front of the assembly, in model units. */
public final class InatorButton {
    private static final int CUE=147, SCAN=166, STOP=167;
    private static Consumer<PowerNode> scanner=ignored -> {};
    private static Consumer<PowerNode> shutdown=ignored -> {};
    private static final WeakHashMap<PowerNode,Long> REPLY = new WeakHashMap<>();
    public static void onScan(Consumer<PowerNode> listener) { scanner=listener; }
    public static void onStop(Consumer<PowerNode> listener) { shutdown=listener; }
    static void stop(PowerNode n) {
        // Called only for a successful, direct physical switch. Its public
        // display still has the last tick of motion until the next grid pass.
        if (n.isRemoved() || n.series()!=EquipmentSeries.PHINEAS || !n.type().engine()
                || n.enabled() || !n.moving() || !(n.getLevel() instanceof net.minecraft.server.level.ServerLevel level))return;
        long now=level.getGameTime();
        if (now<REPLY.getOrDefault(n,0L))return;
        REPLY.put(n,now+1200);
        level.blockEvent(n.getBlockPos(),n.getBlockState().getBlock(),STOP,0);
    }
    public static boolean visibleScanner(PowerNode n) {
        return (n.type()==PowerType.LOCK || n.type()==PowerType.SHUTTER || n.type()==PowerType.HATCH)
            && n.series()==EquipmentSeries.DESPICABLE && GateBlock.skin(n.getBlockState())==0;
    }
    static void scan(PowerNode n) {
        if (n.isRemoved() || !(n.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
                || !visibleScanner(n))return;
        // DoorControl only reaches this point for an already granted, local
        // opening. No actor, access method or denial is sent to the audience.
        level.blockEvent(n.getBlockPos(),n.getBlockState().getBlock(),SCAN,0);
    }
    private static final WeakHashMap<BlockEntity,Long> NEXT = new WeakHashMap<>();
    private static Consumer<BlockEntity> display = ignored -> {};
    public static void onDisplay(Consumer<BlockEntity> listener) { display=listener; }
    public record Fitting(double x,double y,double z,double size,int gag) {}
    private static final Fitting CORE=new Fitting(3.2,5.6,.9,1,1);
    private static final Fitting SAFE=new Fitting(3.4,26.8,1.02,1.06,4);

    private static final Fitting[] FITTINGS = java.util.Arrays.stream(PowerType.values())
        .map(InatorButton::make).toArray(Fitting[]::new);
    public static Fitting fitting(BlockEntity be) {
        if (be instanceof Node n) return n.series()!=EquipmentSeries.PHINEAS || !n.tall()?null:n.core()?CORE:SAFE;
        if (!(be instanceof PowerNode n) || n.series()!=EquipmentSeries.PHINEAS) return null;
        if (n.type().door() && GateBlock.skin(n.getBlockState())!=0) return null;
        var fitting=FITTINGS[n.type().ordinal()];
        if(fitting!=null && n.lined() && n.type().insetShift()>0)
            return new Fitting(fitting.x,fitting.y,fitting.z-n.type().insetShift(),fitting.size,fitting.gag);
        return fitting;
    }
    private static Fitting make(PowerType type) {
        return switch (type) {
            case GENERATOR -> new Fitting(4.23,6.52,2.1,1,0);
            // The right-hand knife switch spans x22..31. Keep the prop on
            // the opposite cheek, with a clear throw all the way to its stop.
            case TURBO -> new Fitting(3.18,6.52,1.75,1.02,2);
            case CRANK -> new Fitting(13.13,12.41,3.83,.77,3);
            case WIND -> new Fitting(4.03,7.92,1.47,1,2);
            case SOLAR -> new Fitting(11.91,5.08,1.56,.86,1);
            case INLET -> new Fitting(13.89,8.85,2.52,.765,5);
            case DISTRIBUTOR -> new Fitting(3.11,12.41,3.19,.94,2);
            // The real relay ends at x=11.54, including its pickup margin.
            case METER -> new Fitting(13.24,4.15,10.05,.74,4);
            case LAMP -> new Fitting(3.05,10.36,3.98,.735,1);
            case CELL -> new Fitting(2.51,9.7,1.8,.78,4);
            case BATTERY -> new Fitting(13.68,11.61,1.19,.84,3);
            case BANK -> new Fitting(16,13.43,.93,1.055,1);
            case HATCH, LOCK, SHUTTER -> new Fitting(1.63,9.9,4.59,.66,4);
            case REMOTE -> new Fitting(12.86,3.93,9.4,.81,5);
            // Never disclose a secret entrance; fittings/cables have no joke action.
            default -> null;
        };
    }
    public static Direction facing(BlockEntity be) { return be instanceof Node n?n.facing():((PowerNode)be).front(); }
    public static boolean pointsAt(BlockEntity be,Vec3 eye,BlockHitResult hit) {
        var fit=fitting(be);
        if (fit==null || hit.getDirection()!=facing(be)) return false;
        // Front face of the unpressed cap, including the scale of this particular shell.
        var point=ControlFace.project(be.getBlockPos(),facing(be),eye,hit.getLocation(),fit.z()-1.89*fit.size());
        return Math.abs(point.x()-fit.x())<=2.18*fit.size() && Math.abs(point.y()-fit.y())<=2.18*fit.size();
    }
    static boolean press(BlockEntity be,ServerPlayer p,BlockHitResult hit) {
        if (be.isRemoved() || be.getLevel()!=p.serverLevel() || p.isShiftKeyDown() ||
                !p.getMainHandItem().isEmpty() || !p.containerMenu.getCarried().isEmpty()) return false;
        if (!pointsAt(be,p.getEyePosition(),hit)) return false;
        // Consume a hit on the prop even if the actor lacks access. In particular
        // it must never fall through to a real switch, door or vault action.
        if (p.isSpectator() || be instanceof PowerNode n && !n.permitted(p)) return true;
        if (be instanceof Node n) {
            var service=ShelterService.forLevel(be.getLevel());
            if (service==null || !YardPractice.owns(p,n.installer())) return true;
            var home=service.store.at(n.getBlockPos());
            // Anchors are permanently held against movement. A cosmetic click
            // uses the ordinary live owner/identity checks, including a pause.
            if (!service.live(p,n,home) || home!=null &&
                    (!home.matches(n) || !YardPractice.owns(p,home.owner()))) return true;
        }
        var level=p.serverLevel();
        long now=level.getGameTime();
        if (now>=NEXT.getOrDefault(be,0L)) {
            NEXT.put(be,now+(fitting(be).gag()==1?110:90));
            level.blockEvent(be.getBlockPos(),be.getBlockState().getBlock(),CUE,0);
        }
        return true;
    }
    static boolean event(BlockEntity be,int id) {
        if (id==STOP && be instanceof PowerNode n && !n.isRemoved() && n.getLevel()!=null
                && n.series()==EquipmentSeries.PHINEAS && n.type().engine()) {
            if (n.getLevel().isClientSide)shutdown.accept(n);
            return true;
        }
        if (id==SCAN && be instanceof PowerNode n && !n.isRemoved() && n.getLevel()!=null && visibleScanner(n)) {
            if (n.getLevel().isClientSide)scanner.accept(n);
            return true;
        }
        if (LockTravel.event(be,id)) return true;
        if (id!=CUE || be==null || be.isRemoved() || be.getLevel()==null || fitting(be)==null) return false;
        if (be.getLevel().isClientSide) display.accept(be);
        return true;
    }
}
