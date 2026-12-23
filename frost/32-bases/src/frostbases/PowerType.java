package frostbases;

import java.util.Locale;
import net.minecraft.core.Direction;

/** One family per function. All six share their prices, ports and logic across finishes. */
public enum PowerType {
    GENERATOR, BATTERY, CABLE, DISTRIBUTOR, METER, LAMP;

    public String id() { return name().toLowerCase(Locale.ROOT); }
    boolean paired() { return this == GENERATOR || this == BATTERY; }
    boolean switchable() { return this == GENERATOR || this == BATTERY || this == LAMP; }
    boolean socket(Direction front, Direction side) {
        return switch (this) {
            case GENERATOR -> side == front.getOpposite() || side == front.getClockWise();
            case BATTERY -> side != front && side != Direction.UP;
            case CABLE -> true;
            case DISTRIBUTOR -> side != front && side != Direction.DOWN;
            case METER, LAMP -> side == front.getOpposite();
        };
    }

    /** Viewed from the front of the cabinet. The rear bus has no switch. */
    static int contact(Direction front, Direction side) {
        if (side == front.getClockWise()) return 1;
        if (side == Direction.UP) return 2;
        if (side == front.getCounterClockWise()) return 4;
        return 0;
    }
}
