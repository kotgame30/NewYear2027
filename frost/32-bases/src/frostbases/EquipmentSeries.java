package frostbases;

import net.minecraft.util.StringRepresentable;

/** Presentation only. IDs are also shared by the local sound overlay. */
public enum EquipmentSeries implements StringRepresentable {
    STANDARD("standard"), DESPICABLE("despicable"), PHINEAS("phineas");

    public enum Signal {
        ACCESS_GRANTED("access_granted"), ACCESS_DENIED("access_denied"), SENSOR_TRIP("sensor_trip"),
        ALARM("alarm"), POWER_LOST("power_lost"), INSTALL("install"), OPEN("open"), CLOSE("close"),
        BREACHED("breached"), ON("on"), OFF("off"),
        ENGINE_START("engine_start"), ENGINE_WORK("engine_work"), ENGINE_STOP("engine_stop"),
        CONTACT("contact"), FUEL("fuel"), RESERVE("reserve"), LOW("low"), LOAD_LOST("load_lost"),
        CRANK("crank"), ROTOR("rotor"), LATCH("latch"), SEAL("seal"), LINK("link"), DRILL("drill"), SPLIT("split"),
        WATCH_ALARM("watch_alarm", 23),
        CONTACT_BELL("contact_bell", 13),
        QUIET_TAP("quiet_tap", 5),
        DRILL_CALL("drill_call", 12),
        LINE_FAULT("line_fault", 10),
        LINE_LIVE("line_live", 9),
        BLACK_OUT("black_out", 9),
        TRIP_READY("trip_ready", 8),
        TRIP_WARNING("trip_warning", 12),
        RELOAD("reload", 9),
        MIST_PRIME("mist_prime", 10),
        INTERFERENCE("interference", 8),
        ESCAPE_TRIP("escape_trip", 14),
        EVACUATION("evacuation", 24),
        PAPER_PIN("paper_pin", 7), PAPER_PRINT("paper_print", 6);

        private final String path;
        final int range;
        Signal(String path) { this(path,0); }
        Signal(String path,int range) { this.path = path; this.range = range; }
    }
    private final String id;
    EquipmentSeries(String id) { this.id = id; }
    @Override public String getSerializedName() { return id; }
    public String soundPath(Signal signal) { return "device." + id + "." + signal.path; }
}
