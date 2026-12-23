package frostbases;

/** Presentation only. Device stats, permissions and recipes belong to the functional device type. */
public enum EquipmentSeries {
    STANDARD("standard"),
    DESPICABLE("despicable"),
    PHINEAS("phineas");

    public enum Signal {
        ACCESS_GRANTED("access_granted"),
        ACCESS_DENIED("access_denied"),
        SENSOR_TRIP("sensor_trip"),
        ALARM("alarm"),
        POWER_LOST("power_lost");

        private final String path;

        Signal(String path) {
            this.path = path;
        }
    }

    private final String id;

    EquipmentSeries(String id) {
        this.id = id;
    }

    public String soundPath(Signal signal) {
        return "device." + id + "." + signal.path;
    }
}
