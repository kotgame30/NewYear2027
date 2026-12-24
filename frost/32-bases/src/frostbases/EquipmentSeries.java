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
        CRANK("crank"), ROTOR("rotor"), LATCH("latch"), SEAL("seal"), LINK("link"), DRILL("drill"), SPLIT("split");

        private final String path;
        Signal(String path) { this.path = path; }
    }
    private final String id;
    EquipmentSeries(String id) { this.id = id; }
    @Override public String getSerializedName() { return id; }
    public String soundPath(Signal signal) { return "device." + id + "." + signal.path; }
}
