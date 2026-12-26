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
    private static final int CUE=147;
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
            case TURBO -> new Fitting(25.24,9.17,1.69,1.24,2);
            case CRANK -> new Fitting(12.52,11.91,3.83,.77,3);
            case WIND -> new Fitting(4.03,7.92,1.47,1,2);
            case SOLAR -> new Fitting(11.45,4.23,1.56,.86,1);
            case INLET -> new Fitting(13.45,8.52,2.71,.78,0);
            case DISTRIBUTOR -> new Fitting(3.11,12.41,3.19,.94,2);
            case METER -> new Fitting(12.65,4.43,10.05,.82,4);
            case LAMP -> new Fitting(3.77,11.92,4.36,.74,1);
            case CELL -> new Fitting(2.94,9.52,1.8,.81,4);
            case BATTERY -> new Fitting(12.28,5.6,2.55,.97,3);
            case BANK -> new Fitting(25.6,6.7,.87,1.2,1);
            case HATCH, LOCK, SHUTTER -> new Fitting(1.63,9.9,4.59,.66,4);
            case REMOTE -> new Fitting(11.87,4.8,9.58,.88,0);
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
        if (p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || !p.containerMenu.getCarried().isEmpty()) return false;
        if (!pointsAt(be,p.getEyePosition(),hit)) return false;
        if (be instanceof PowerNode n && !n.permitted(p)) return false;
        if (be instanceof Node n) {
            var service=ShelterService.forLevel(be.getLevel());
            if (service==null || !p.getUUID().equals(n.installer()) || !service.near(p,n) ||
                    RaidPolicy.held(n.getLevel(),n.getBlockPos())) return false;
        }
        var level=p.serverLevel();
        long now=level.getGameTime();
        if (now>=NEXT.getOrDefault(be,0L)) {
            NEXT.put(be,now+90);
            level.blockEvent(be.getBlockPos(),be.getBlockState().getBlock(),CUE,0);
            ShelterService.hint(p,switch(fitting(be).gag()){
                case 0 -> "Бутафория · опять сработала только лампочка";
                case 1 -> "Бутафория · отмена отменена";
                case 2 -> "Бутафория · драматическая пауза";
                case 3 -> "Бутафория · нужен ещё один рычаг";
                default -> "Бутафория · самоуничтожилась инструкция";
            });
        }
        return true;
    }
    static boolean event(BlockEntity be,int id) {
        if (id!=CUE || be==null || fitting(be)==null) return false;
        if (be.getLevel().isClientSide) display.accept(be);
        return true;
    }
}
