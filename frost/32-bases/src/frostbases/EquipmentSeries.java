package frostbases;

import net.minecraft.util.StringRepresentable;

/** Presentation only. IDs are also shared by the local sound overlay. */
public enum EquipmentSeries implements StringRepresentable {
    STANDARD("standard"), DESPICABLE("despicable"), PHINEAS("phineas");

    /** Separate keys: clips can never replace an alarm or a safety warning. */
    public enum Cue {
        BEACONS(DESPICABLE,6,0.43f,80),
        CHEER(DESPICABLE,6,0.56f,60),
        SCAN(DESPICABLE,6,0.49f,60),
        LAUNDRY(DESPICABLE,5,0.62f,200),
        PUFF(DESPICABLE,7,0.71f,60),
        BULB(DESPICABLE,7,0.5f,60),
        FREEZE(DESPICABLE,8,0.39f,60),
        PANIC(DESPICABLE,7,0.38f,60),
        HAT(PHINEAS,7,0.63f,100),
        REVENGE(PHINEAS,7,0.56f,80),
        WELCOME(PHINEAS,8,0.66f,160);
        public final EquipmentSeries series;
        public final int reach,ticks;
        public final float volume;
        Cue(EquipmentSeries series,int reach,float volume,int ticks){
            this.series=series;this.reach=reach;this.volume=volume;this.ticks=ticks;
        }
        public String path(){return "device."+series.id+"."+name().toLowerCase(java.util.Locale.ROOT);}
    }
    public enum Signal {
        ACCESS_GRANTED("access_granted"), ACCESS_DENIED("access_denied"), SENSOR_TRIP("sensor_trip"),
        ALARM("alarm"), POWER_LOST("power_lost"), INSTALL("install"), OPEN("open"), CLOSE("close"),
        BREACHED("breached"), ON("on"), OFF("off"),
        ENGINE_START("engine_start"), ENGINE_WORK("engine_work"), ENGINE_STOP("engine_stop"),
        CONTACT("contact"), FUEL("fuel"), RESERVE("reserve"), LOW("low"), LOAD_LOST("load_lost"),
        CRANK("crank"), ROTOR("rotor"), LATCH("latch"), SEAL("seal"), LINK("link"), DRILL("drill"), SPLIT("split"),
        WATCH_ALARM("watch_alarm", 32), WATCH_ANSWER("watch_answer", 32),
        GRATE_PULL("grate_pull", 10), PRESSURE_LOCK("pressure_lock", 13),
        NOOSE_DRAW("noose_draw",12), RAM_HIT("ram_hit",12), GRATE_FREE("grate_free",12),
        INK_STEP("ink_step",5), WATCH_CLEAR("watch_clear",18), FILTER_REST("filter_rest",10),
        CONTACT_BELL("contact_bell", 20),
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
        PAPER_PIN("paper_pin", 7), PAPER_PRINT("paper_print", 6),
        SLUICE_FILL("sluice_fill", 13), SLUICE_RETURN("sluice_return", 12), VALVE("valve", 10),
        SOLDER("solder", 7), CHARGED("charged", 7), PAPER_CUT("paper_cut", 9),
        CARTRIDGE("cartridge", 8), RADIO_LOCK("radio_lock", 6),
        PLUME_SMOKE("plume_smoke", 11), PLUME_RESIN("plume_resin", 11),
        PLUME_FROST("plume_frost", 11), PLUME_WEAK("plume_weak", 11),
        AIM("aim",17), FIX("fix",18), FIRE("fire",23), BURST("burst",19), BURST_FOLLOW("burst_follow",19),
        SHIELD("shield",15), IMPACT("impact",14), EMPTY_FEED("empty_feed",10), COOL("cool",11), GUST("gust",13),
        AIR_CHANGE("air_change",12), AIR_HISS("air_hiss",9), AIR_SCRAPE("air_scrape",8), AIR_FLAP("air_flap",11),
        FOOTFALL("footfall",12), SPRING("spring",8), CANOPY("canopy",8),
        FINAL_CALL("final_call",21), SETTLE("settle",22), PAWL("pawl",9),
        SAFE_DIAL("safe_dial",5), SAFE_UNLOCK("safe_unlock"), SAFE_CLOSE("safe_close"),
        SHELF_SLIDE("shelf_slide"), DOOR_STOP("door_stop"), SEAL_STOP("seal_stop"), BREAKER_CUT("breaker_cut"),
        CRT_ON("crt_on",7), CRT_OFF("crt_off",7), TUNER("tuner",6),
        AIR_WORK("air_work",12), TRANSFORMER("transformer",7), BLEED("bleed",10), CORE_BLAST("core_blast",29),
        FLOW_START("flow_start",13), DRAIN_START("drain_start",12),
        FREEZE_SHOT_1("freeze_shot_1",16), FREEZE_SHOT_2("freeze_shot_2",16), FREEZE_SHOT_3("freeze_shot_3",16),
        FREEZE_HIT("freeze_hit",14),
        TRAP_CATCH("trap_catch",11), TRAP_FLOOR("trap_floor",13), TRAP_LIFT("trap_lift",11),
        TRAP_COMPRESS("trap_compress",12), TRAP_RAM("trap_ram",14), TRAP_RETRACT("trap_retract",11),
        TRAP_GATE_WARN("trap_gate_warn",13), TRAP_GATE("trap_gate",14), TRAP_GATE_STOP("trap_gate_stop",14),
        TRAP_WINCH("trap_winch",12), TRAP_PAINT("trap_paint",13), TRAP_SPLAT("trap_splat",12), TRAP_SPIKES("trap_spikes",12),
        JET_VALVE("jet_valve",15), JET_BURST("jet_burst",16),
        RAIL_CHARGE("rail_charge",26), RAIL_SHOT("rail_shot",29),
        AIR_REVERSE("air_reverse",12), AIR_STOP("air_stop",8);

        // Local overlays can recognise the physical event without reading device data.
        private static final java.util.Map<String,Signal> BY_PATH = new java.util.HashMap<>();
        static {
            for (var series : EquipmentSeries.values())
                for (Signal signal : values()) BY_PATH.put(series.soundPath(signal),signal);
        }
        public static Signal byPath(String path) { return BY_PATH.get(path); }
        public boolean danger() {
            return switch (this) {
                case JET_VALVE, JET_BURST, RAIL_CHARGE, RAIL_SHOT, WATCH_ALARM, WATCH_ANSWER, ALARM, SENSOR_TRIP, POWER_LOST, EVACUATION, ESCAPE_TRIP,
                     FINAL_CALL, SETTLE, CORE_BLAST, BREACHED,
                     NOOSE_DRAW, RAM_HIT, TRIP_WARNING, MIST_PRIME, PLUME_SMOKE, PLUME_RESIN, PLUME_FROST, PLUME_WEAK,
                     FIX, FIRE, BURST, BURST_FOLLOW, GUST, IMPACT, SHIELD, FREEZE_SHOT_1, FREEZE_SHOT_2,
                     FREEZE_SHOT_3, FREEZE_HIT, TRAP_CATCH, TRAP_FLOOR, TRAP_COMPRESS, TRAP_RAM,
                     TRAP_GATE_WARN, TRAP_GATE, TRAP_GATE_STOP, TRAP_PAINT, TRAP_SPLAT, TRAP_SPIKES -> true;
                default -> false;
            };
        }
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
