package frostbases;

import java.util.Locale;
import net.minecraft.core.Direction;

/** One family per function. All devices share their prices, ports and logic across finishes. */
public enum PowerType {
    GENERATOR, BATTERY, CABLE, DISTRIBUTOR, METER, LAMP,
    TURBO, SOLAR, WIND, CRANK, CELL, BANK,
    HATCH, LOCK, SHUTTER, SECRET, REMOTE, INLET, CALL,
    TRIP, BEAM, WATCH, GEOPHONE, BELL, HORN, PATROL, LENS, PERISCOPE, VIEWER, MOTH, DISPATCH, SEQUENCER, SNARE, SENTRY, DIFFUSER, ESCAPE, LAST_SEAL, NOTICES, SLUICE,
    FABRICATOR, CHARGER, SHREDDER, CISTERN, BOOSTER,
    BLOWER, DUCT, DAMPER, GRILLE,
    LANCER, RATCHET, SQUALL, DUMMY,
    DROP_FLOOR, SHOVE, CUT_GATE, PAINT_JET, TINES,
    TORCHJET, RAILGUN;

    public boolean trap(){return switch(this){case DROP_FLOOR, SHOVE, CUT_GATE, PAINT_JET, TINES -> true;default -> false;};}

    public boolean turret(){return this==LANCER || this==RATCHET || this==SQUALL || this==DUMMY || this==TORCHJET || this==RAILGUN;}

    public boolean air(){return this==BLOWER || airway();}
    public boolean airway(){return this==DUCT || this==DAMPER || this==GRILLE;}

    public boolean guard(){return this==SNARE || this==SENTRY;}
    /** Flush backing keeps controls facing the room. A loose trap, spy decoy
     * or moving gate must never become an invisible solid obstruction. */
    public boolean recess(){
        return switch(this){
            case CABLE,SEQUENCER,TRIP,BEAM,WATCH,GEOPHONE,BELL,HORN,LENS,PERISCOPE,
                 PATROL,VIEWER,DISPATCH,ESCAPE,DIFFUSER,SLUICE,METER -> true;
            default -> false;
        };
    }
    /** Existing 0.8 block states retain LINED, even where new installations
     * belong on a wall bracket or on the floor. Old liners can be removed. */
    public boolean embedded(){
        return switch(this){
            case CABLE,TRIP,BEAM,WATCH,GEOPHONE,BELL,METER,ESCAPE,DISPATCH,SEQUENCER -> true;
            default -> false;
        };
    }
    /** Front setback of the original wall bracket, compensated when the
     * housing is recessed. Keep the whole live instrument at the reveal. */
    public float insetShift(){
        return switch(this){
            case TRIP -> 8.86f;
            case BEAM -> 8.02f;
            case WATCH -> 5.86f;
            case GEOPHONE -> 8.33f;
            case BELL -> 5.72f;
            case DISPATCH -> 6.72f;
            case METER -> 7.19f;
            default -> 0;
        };
    }
    public boolean portable(){return this==BEAM || this==WATCH || this==GEOPHONE || this==HORN || this==LENS;}
    public boolean camera() { return this==LENS || this==PERISCOPE; }
    public boolean sabotageable(){return turret() && this!=DUMMY || this==BLOWER || this==DAMPER || camera() || detector() || this==BELL || this==HORN;}
    /** Bracket-mounted instruments, not floor-standing machinery or traps. */
    public boolean bracket() {
        return switch(this){
            case LENS,PERISCOPE,TRIP,BEAM,WATCH,GEOPHONE,BELL,HORN,DISPATCH,METER,REMOTE,SEQUENCER,ESCAPE,NOTICES -> true;
            default -> false;
        };
    }
    public boolean station() { return ordinal()>=TRIP.ordinal() && ordinal()<=SLUICE.ordinal() || extension() || air() || turret() || trap(); }
    public boolean hydraulic(){return this==SLUICE || extension();}
    public boolean extension(){return this==CISTERN || this==BOOSTER;}
    public boolean plant(){return this==FABRICATOR || this==CHARGER || this==SHREDDER;}
    public boolean detector() { return this==TRIP || this==BEAM || this==WATCH || this==GEOPHONE; }
    public boolean mechanical() { return airway() || this==CISTERN || this==TRIP || this==BELL || this==MOTH || this==SNARE || this==ESCAPE || this==NOTICES; }
    public boolean sourceSignal() { return detector() || this==PATROL || this==SEQUENCER || this==ESCAPE; }
    public boolean wall() { return trap() ? this==SHOVE || this==PAINT_JET : station() && !air() && !turret() && !hydraulic() && this!=LAST_SEAL && this!=PATROL && this!=VIEWER && this!=SNARE; }
    int priority() { return this==PATROL ? 0 : detector() ? 1 : this==HORN || this==SEQUENCER || this==DISPATCH ? 2 : 3; }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public boolean engine() { return this == GENERATOR || this == TURBO; }
    public boolean ambient() { return this == SOLAR || this == WIND; }
    public boolean source() { return engine() || ambient() || this == CRANK || this == INLET; }
    public boolean storage() { return this == CELL || this == BATTERY || this == BANK; }
    public boolean door() { return this == HATCH || this == LOCK || this == SHUTTER || this == SECRET; }
    public boolean electric() { return this == LOCK || this == SHUTTER; }
    public boolean access() { return door() || this == REMOTE; }
    int upkeep() {
        return switch (this) {
            case LOCK -> Rules.LOCK.get();
            case SHUTTER -> Rules.SHUTTER.get();
            case REMOTE -> Rules.REMOTE.get();
            default -> 0;
        };
    }
    /** Draw at the terminals when armed. Used by the server's allocation and
     * the owner's pre-build estimate. A disconnected device has no demand. */
    int operatingDraw(boolean busy) {
        if(trap())return Ambush.draw(this,busy);
        if(turret())return Combat.draw(this,busy);
        if(this==LAMP)return Rules.LIGHT.get();
        if(plant())return !busy?0:this==FABRICATOR?Rules.SOLDER_RATE.get():this==CHARGER?Rules.DOCK_RATE.get():16;
        if(!station())return upkeep();
        if(mechanical())return 0;
        return switch(this){
            case BLOWER -> busy?Rules.AIR_RUN.get():Rules.AIR_IDLE.get();
            case BOOSTER -> busy?Rules.PUMP_RUN.get():0;
            case SLUICE -> busy?Rules.FLOOD_RUN.get():1;
            case LAST_SEAL -> busy?Rules.SEAL_RUN.get():Rules.SEAL_COST.get();
            case DIFFUSER -> Rules.MIST_IDLE.get()+(busy?Rules.MIST_FLOW.get():0);
            case SENTRY -> Rules.GUARD_IDLE.get()+(busy?Rules.GUARD_ACTIVE.get():0);
            case DISPATCH -> Rules.ALARM_COST.get()+(busy?2:1);
            case LENS,PERISCOPE,VIEWER -> Rules.CAMERA_FE.get()+(this==PERISCOPE?1:0)+(busy?1:0);
            default -> detector()?Rules.WATCH_COST.get():Rules.ALARM_COST.get();
        };
    }
    boolean lifeSupport(){
        return switch(this){
            case LOCK,SHUTTER,REMOTE,LAMP,TRIP,BEAM,WATCH,GEOPHONE,PATROL,HORN,DISPATCH,SEQUENCER,ESCAPE -> true;
            default -> false;
        };
    }
    boolean buffer() { return engine() || storage() || this == CRANK || this == CABLE || this == INLET; }
    public boolean wide() { return engine() || this == BANK || this == SHUTTER; }
    int cells() { return this == BANK || this == WIND || this == SHUTTER ? 4 : engine() || this == BATTERY || this==CUT_GATE || door() ? 2 : 1; }
    boolean paired() { return cells() > 1; }
    boolean switchable() { return source() || storage() || this == LAMP; }
    int volume() {
        return switch (this) {
            case CELL -> Rules.CELL_CAP.get();
            case BATTERY -> Rules.STORAGE.get();
            case BANK -> Rules.BANK_CAP.get();
            case CRANK -> Rules.HAND_CAP.get();
            case CABLE, INLET -> Rules.LINE.get();
            default -> 0;
        };
    }
    int input() {
        return switch (this) {
            case CELL -> Rules.CELL_IN.get();
            case BATTERY -> Rules.CHARGE.get();
            case BANK -> Rules.BANK_IN.get();
            case CABLE, INLET -> Rules.LINE.get();
            default -> 0;
        };
    }
    int output() {
        return switch (this) {
            case CELL -> Rules.CELL_OUT.get();
            case BATTERY -> Rules.DISCHARGE.get();
            case BANK -> Rules.BANK_OUT.get();
            case CRANK -> Rules.HAND_OUT.get();
            case GENERATOR -> Rules.GENERATION.get();
            case TURBO -> Rules.TURBO.get();
            case SOLAR -> Rules.SOLAR.get();
            case WIND -> Rules.WIND.get();
            default -> Rules.LINE.get();
        };
    }
    public boolean comparator(){
        return this==PAINT_JET || this==LANCER || this==RATCHET || this==TORCHJET || this==RAILGUN || this==BLOWER || storage() || this==FABRICATOR || this==CHARGER || this==SLUICE ||
            this==CISTERN || this==DIFFUSER || this==SENTRY || this==SNARE;
    }
    public boolean socket(Direction front, Direction side) {
        if (airway() || this==CISTERN || this==MOTH || this==NOTICES)return false;
        if(this==DROP_FLOOR || this==CUT_GATE)return side!=Direction.UP;
        if(this==TINES)return side==Direction.DOWN || side==front.getClockWise() || side==front.getCounterClockWise();
        if (plant() || station()) return side==Direction.DOWN || side==front.getOpposite();
        return switch (this) {
            default -> false;
            case GENERATOR, TURBO, BANK -> side == Direction.DOWN && this == BANK || side == front.getOpposite() || side == front.getClockWise();
            case BATTERY, CELL, WIND, SOLAR, CRANK -> side != front && side != Direction.UP;
            case CABLE -> true;
            case INLET -> side != front && side != front.getOpposite();
            case CALL -> false;
            case DISTRIBUTOR -> side != front && side != Direction.DOWN;
            case LOCK, SHUTTER -> side == Direction.DOWN;
            case HATCH, SECRET -> false;
            case METER, LAMP, REMOTE -> side == front.getOpposite();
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
