package frostbases;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server-side prototype values. A registered volume, vault size and active raid cap are snapshots. */
final class Rules {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    static final ModConfigSpec.IntValue SMALL = number("hutRadius", 16, 2, 24, "Horizontal half-width of a hut in blocks.");
    static final ModConfigSpec.IntValue LARGE = number("bunkerRadius", 24, 2, 24, "Horizontal half-width of a bunker.");
    static final ModConfigSpec.IntValue HEIGHT = number("verticalRadius", 12, 2, 16, "Blocks above and below a standard core.");
    static final ModConfigSpec.IntValue TALL_HEIGHT = number("bunkerVerticalRadius", 16, 2, 16, "Blocks above and below an expanded core.");
    static int heightFor(int r) {
        return r==LARGE.get() && !LARGE.get().equals(SMALL.get()) ? TALL_HEIGHT.get() : HEIGHT.get();
    }
    static final ModConfigSpec.IntValue SPAWN = number("spawnBuffer", 24, 0, 256, "Extra buffer around shared world spawn.");
    static final ModConfigSpec.IntValue PREVIEW = number("surveySeconds", 45, 5, 120, "Private in-world boundary overlay lifetime.");
    static final ModConfigSpec.IntValue REACH = number("reach", 5, 2, 7, "Upper bound for local actions in blocks.");
    static final ModConfigSpec.IntValue SLOTS = number("vaultSlots", 9, 1, 9, "Storage slots when a new vault is installed.");
    static final ModConfigSpec.IntValue SHORT = number("guestMinutes", 5, 1, 1440, "Short pass, active campaign minutes.");
    static final ModConfigSpec.IntValue LONG = number("longGuestMinutes", 30, 1, 1440, "Long pass, active campaign minutes.");
    static final ModConfigSpec.IntValue BREACH = number("breachSeconds", 25, 1, 600, "Uninterrupted on-site work with a manual lock resonator.");
    static final ModConfigSpec.IntValue MOVEMENT = number("workRadius", 1, 1, 5, "Allowed movement from the initial breach position.");
    static final ModConfigSpec.IntValue BORING = number("poweredBreachPercent", 60, 50, 100, "Percent of manual safe work with the audible FE drill, rounded up to seconds.");
    static final ModConfigSpec.IntValue WEAR = number("pickWear", 12, 1, 256, "Manual resonator durability spent when starting, even on cancellation. Legacy setting name.");
    static final ModConfigSpec.IntValue CHOICE = number("choiceSeconds", 35, 2, 300, "Time to take permitted loot after opening.");
    static final ModConfigSpec.IntValue OFFERS = number("visibleOffers", 3, 1, 6, "Maximum number of stacks revealed to a successful raider.");
    static final ModConfigSpec.IntValue CAP = number("itemsPerWindow", 2, 1, 8, "Shared item count per vault. Each pick yields ONE item.");
    static final ModConfigSpec.IntValue WINDOW = number("raidWindowMinutes", 30, 1, 1440, "Shared cap starts with first successful withdrawal.");
    static final ModConfigSpec.IntValue REPAIR = number("repairKits", 1, 1, 16, "Service kits per controller repair.");
    static final ModConfigSpec.IntValue CAPACITY = number("controllerCapacity", 4800, 1, 1000000, "Emergency charge in FE. Never affects claims, access or safe ownership.");
    static final ModConfigSpec.IntValue STANDBY = number("controllerBackupRate",16,0,128,"Last reserve through the owner cable below a core for entrances, alarms and lighting. Zero disables.");
    static final ModConfigSpec.IntValue RATE = number("inputPerTick", 32, 1, 100000, "Total FE input per tick across all faces.");
    static { B.push("power"); }
    static final ModConfigSpec.IntValue GENERATION = number("generatorRate", 64, 1, 8192, "Maximum FE per tick, shared between all generator outlets.");
    static final ModConfigSpec.IntValue COAL = number("coalEnergy", 144000, 100, 10000000, "FE per coal or charcoal. A coal block supplies nine charges.");
    static final ModConfigSpec.IntValue STORAGE = number("batteryCapacity", 432000, 1, 2000000, "FE per battery. Reducing this limits previously stored charge.");
    static final ModConfigSpec.IntValue CHARGE = number("batteryIn", 48, 1, 8192, "Maximum FE accepted per tick across all sockets.");
    static final ModConfigSpec.IntValue DISCHARGE = number("batteryOut", 32, 1, 8192, "Maximum FE delivered per tick across all sockets.");
    static final ModConfigSpec.IntValue KNOCK_TIME = number("knockTicks", 44, 10, 200, "Maximum gap between two deliberate taps of the optional secret door latch.");
    static final ModConfigSpec.IntValue RELAY_LOW = number("relayStart", 25, 0, 49, "Release the clutch at this reserve percentage or below.");
    static final ModConfigSpec.IntValue RELAY_HIGH = number("relayStop", 75, 51, 100, "Stop the drive at this reserve percentage or above.");
    static final ModConfigSpec.IntValue LINE = number("lineRate", 128, 1, 32768, "FE per tick through each cable segment or switchboard.");
    static final ModConfigSpec.IntValue LIGHT = number("lampCost", 2, 1, 8192, "FE per tick for one lit work lamp.");
    static final ModConfigSpec.IntValue GRID = number("gridSize", 512, 16, 1024, "Maximum loaded devices including cable cells per continuous circuit. Split oversized lines.");
    static final ModConfigSpec.IntValue TURBO = number("turboRate", 128, 1, 8192, "High pressure engine output, FE/t.");
    static final ModConfigSpec.IntValue TURBO_YIELD = number("turboEfficiency", 80, 10, 100, "Percent of normal fuel energy recovered by a high pressure engine.");
    static final ModConfigSpec.IntValue SOLAR = number("solarPeak", 12, 1, 8192, "Maximum FE/t in full daylight.");
    static final ModConfigSpec.IntValue WIND = number("windPeak", 24, 1, 8192, "Peak FE/t at full exposure in a storm.");
    static final ModConfigSpec.IntValue WIND_HEIGHT = number("windFullHeight", 128, 70, 320, "Rotor altitude with the best wind.");
    static final ModConfigSpec.IntValue HAND_CAP = number("dynamoCapacity", 480, 1, 2000000, "Manual flywheel buffer in FE.");
    static final ModConfigSpec.IntValue HAND_OUT = number("dynamoOut", 6, 1, 8192, "Emergency output in FE/t.");
    static final ModConfigSpec.IntValue HAND = number("dynamoStroke", 96, 1, 8192, "Yield per full interval of hand cranking.");
    static final ModConfigSpec.IntValue HAND_TIME = number("dynamoTicks", 30, 5, 600, "Time, in ticks of continuous use, to generate a stroke's worth of FE.");
    static final ModConfigSpec.IntValue CELL_CAP = number("cellCapacity", 72000, 1, 2000000, "Compact cell capacity in FE.");
    static final ModConfigSpec.IntValue CELL_IN = number("cellIn", 12, 1, 8192, "Compact cell charge in FE/t.");
    static final ModConfigSpec.IntValue CELL_OUT = number("cellOut", 8, 1, 8192, "Compact cell output in FE/t.");
    static final ModConfigSpec.IntValue BANK_CAP = number("bankCapacity", 1440000, 1, 2000000, "Industrial storage capacity in FE.");
    static final ModConfigSpec.IntValue BANK_IN = number("bankIn", 96, 1, 8192, "Industrial charge in FE/t.");
    static final ModConfigSpec.IntValue BANK_OUT = number("bankOut", 80, 1, 8192, "Industrial output in FE/t.");
    static { B.pop(); B.push("access"); }
    static final ModConfigSpec.IntValue LOCK = number("lockCost", 1, 1, 512, "FE/t for an electric door.");
    static final ModConfigSpec.IntValue SHUTTER = number("shutterCost", 3, 1, 512, "FE/t for a pressure shutter.");
    static final ModConfigSpec.IntValue REMOTE = number("remoteCost", 1, 1, 512, "FE/t for a wired switch.");
    static final ModConfigSpec.IntValue HOLD = number("doorSeconds", 5, 2, 45, "Hold the opening before closing automatically.");
    static final ModConfigSpec.IntValue LOCKOUT = number("codeCooldown", 45, 5, 600, "Lock keypad after three mistakes for this many seconds.");
    static final ModConfigSpec.IntValue PUZZLE = number("relaySeconds", 40, 10, 180, "Time to route a signal.");
    static final ModConfigSpec.IntValue RETRY = number("relayCooldown", 60, 10, 3600, "Shared retry delay after using a tuner.");
    static { B.pop(); B.push("breaching"); }
    static final ModConfigSpec.IntValue DRILL_CAP = number("drillCapacity", 6000, 100, 1000000, "Hand drill capacitor in FE.");
    static final ModConfigSpec.IntValue DRILL_RATE = number("drillCost", 8, 1, 200, "FE/t during use.");
    static final ModConfigSpec.IntValue DRILL_TIME = number("drillDuration", 100, 25, 500, "Percent of the material drilling time.");
    static final ModConfigSpec.IntValue SECTIONS = number("specialistImpacts", 8, 1, 128, "Shared specialist impacts per registered shelter per window.");
    static final ModConfigSpec.IntValue IMPACT_TIME = number("impactMinutes", 30, 1, 1440, "Window in loaded server minutes since first successful strike.");
    static final ModConfigSpec.IntValue WEDGE = number("splitterRecovery", 8, 1, 180, "Seconds before using another single-target splitter.");
    static { B.pop(); B.push("night"); }
    static final ModConfigSpec.IntValue GUARD_IDLE=number("guardIdleFE",2,1,16,"Snow sentinel background FE per tick.");
    static final ModConfigSpec.IntValue GUARD_ACTIVE=number("guardAimingFE",6,1,32,"Extra FE per tick while the marker follows a target.");
    static final ModConfigSpec.IntValue GUARD_RANGE=number("guardRange",8,3,12,"Direct line of sight only.");
    static final ModConfigSpec.IntValue GUARD_WARNING=number("guardWindup",24,12,60,"Goal must remain valid in the cone for this many ticks.");
    static final ModConfigSpec.IntValue GUARD_COOL=number("guardRecovery",110,60,400,"Local snow sentinel recovery in active ticks.");
    static final ModConfigSpec.IntValue GUARD_SEATS=number("guardMagazine",6,1,16,"Hand-loaded snowballs.");
    static final ModConfigSpec.IntValue GUARD_SLOW=number("guardSlowTicks",38,12,70,"Short dusting of snow. Never direct player damage.");
    static final ModConfigSpec.IntValue SNOW_SPEED=number("snowSpeed",16,10,26,"Arc speed in blocks per second at 20 TPS. A missed charge is spent.");
    static final ModConfigSpec.IntValue GUARD_MOB=number("guardMobDamage",3,0,6,"Half-heart points against ordinary hostile mobs only.");
    static final ModConfigSpec.IntValue NET_SEATS=number("snareLoops",3,1,6,"Number of string loops in one footplate.");
    static final ModConfigSpec.IntValue NET_WARNING=number("snareWindup",7,4,24,"Time in contact before a snare tightens.");
    static final ModConfigSpec.IntValue NET_COOL=number("snareRecovery",160,80,480,"Minimum ticks between loops.");
    static final ModConfigSpec.IntValue NET_SLOW=number("snareSlowTicks",46,15,75,"Limited slowing effect before another chance to move.");
    static final ModConfigSpec.IntValue GAP=number("controlGap",115,90,360,"Shared window against chained immobilisation by different devices.");
    static final ModConfigSpec.IntValue GRACE=number("respawnGrace",25,5,120,"Fallback protection in active seconds after a real respawn.");
    static final ModConfigSpec.IntValue MIST_IDLE=number("diffuserIdleFE",2,1,16,"Idle or charging valve, FE per tick.");
    static final ModConfigSpec.IntValue MIST_FLOW=number("diffuserActiveFE",5,1,24,"Additional atomiser FE per tick while the valve is open.");
    static final ModConfigSpec.IntValue MIST_RADIUS=number("diffuserRadius",8,2,10,"Forward radius in loaded cells. Never ignores walls.");
    static final ModConfigSpec.IntValue MIST_WARN=number("diffuserWarning",28,16,80,"Warning ticks, abortable until release.");
    static final ModConfigSpec.IntValue MIST_LIFE=number("diffuserTicks",160,42,200,"Lifetime of one cloud in active ticks.");
    static final ModConfigSpec.IntValue MIST_TIME=number("diffuserEffect",65,20,85,"Maximum ticks of a single level-one effect.");
    static final ModConfigSpec.IntValue MIST_COOL=number("diffuserRecovery",260,140,600,"Minimum delay between two releases.");
    static final ModConfigSpec.IntValue MIST_CAP=number("diffuserCapacity",9,4,24,"Total available servings per vessel.");
    static final ModConfigSpec.IntValue MIST_DOSE=number("diffuserYield",3,1,4,"Servings per 250 mB of recognised brew.");
    static final ModConfigSpec.IntValue MIST_LIMIT=number("diffuserLimit",8,1,16,"Maximum simultaneous loaded clouds per level. No pending queue.");
    static final ModConfigSpec.IntValue JET_PRIME=number("jetChargeTicks",30,10,160,"Powered idle ticks to preload the automatic valve.");
    static final ModConfigSpec.IntValue JET_OPEN=number("jetOpenTicks",2,1,8,"Delay from a fresh sensor signal to the preloaded jet.");
    static final ModConfigSpec.IntValue JET_RECOVERY=number("jetRecoveryTicks",120,60,600,"Automatic pressure chamber recovery. Held signals never spend extra doses.");
    static final ModConfigSpec.IntValue JET_LIFE=number("jetCloudTicks",44,16,120,"Short directional automatic burst. Full manual venting has its own duration.");
    static final ModConfigSpec.IntValue RESIN_GRIP=number("resinGripTicks",34,8,60,"Brief boot drag on direct amber contact, in ticks.");
    static final ModConfigSpec.IntValue FLOOD_CAP=number("sluiceBuckets",96,4,128,"Local water storage in the valve, in buckets. Adjacent tanks expand it.");
    static final ModConfigSpec.IntValue FLOOD_RUN=number("sluiceRunningFE",6,1,16,"Total FE/t while priming or filling. A standing column and gravity return both work without FE.");
    static final ModConfigSpec.IntValue CISTERN_CAP=number("manifoldBuckets",256,16,512,"Capacity of each extra tank. An issued bucket reserves room until it returns.");
    static final ModConfigSpec.IntValue PUMP_RATE=number("hydraulicTransfer",2,1,4,"Buckets per three ticks at the valve and per powered booster.");
    static final ModConfigSpec.IntValue PUMP_RUN=number("boosterFE",10,2,64,"FE/t per additional working pump. A booster adds one course of lift.");
    static final ModConfigSpec.IntValue FLOOD_WARN=number("sluiceWarning",32,24,80,"Warning ticks before a metered release.");
    static final ModConfigSpec.IntValue TRIP_TICKS=number("escapePulse",18,6,40,"Local release in ticks. Reset by hand, no automatic re-energising.");
    static final ModConfigSpec.IntValue SEAL_COST=number("sealIdleFE",2,1,16,"Charge seal controller FE each tick.");
    static final ModConfigSpec.IntValue SEAL_RUN=number("sealPreparingFE",10,2,64,"Total FE/t from arming through the evacuation warning.");
    static final ModConfigSpec.IntValue SEAL_WAIT=number("sealEvacuationSeconds",45,20,180,"Local countdown in active seconds. Power cut before the end prevents execution.");
    static final ModConfigSpec.IntValue SEAL_IMPACT=number("structuralImpact",34,0,80,"Maximum raw damage for a full blast or dense local wave of debris. Zero disables impacts. Old jobs retain their limits.");
    static final ModConfigSpec.IntValue SEAL_SCENE=number("sealCollapseSeconds",8,4,30,"Prototype. Target duration of the falling structure. Root budget and pauses still apply.");
    static final ModConfigSpec.IntValue SEAL_BUDGET=number("sealBudget",12,1,32,"Upper limit on checked roots per server tick across all bases. Four cells max per root.");
    static final ModConfigSpec.IntValue SEAL_RESUME=number("sealResumeSeconds",10,5,20,"Visible grace after pausing or restarting a live operation.");
    static final ModConfigSpec.IntValue SEAL_ALARM=number("sealNoticeRadius",12,6,24,"Additional evacuation warning distance beyond the shelter edge.");
    static final ModConfigSpec.IntValue SEAL_OUTAGE=number("sealOutageTicks",50,15,120,"Maximum unpowered ticks during countdown before cancellation.");
    static final ModConfigSpec.IntValue BOARD_SLOTS=number("boardNotes",12,3,24,"Local spaces. A player can replace their own note only.");
    static final ModConfigSpec.IntValue BOARD_TTL=number("boardMinutes",90,10,360,"Expiry in active minutes of play.");
    static final ModConfigSpec.IntValue BOARD_COOL=number("boardPause",30,5,300,"Personal pause between publications on a board.");
    static final ModConfigSpec.IntValue RESERVE=number("reserveTrip",15,3,80,"Percent of usable FE. Five-point hysteresis.");
    static final ModConfigSpec.IntValue SCAN_RANGE=number("surveyRadius",10,4,16,"Active technical signals in a short forward cone.");
    static final ModConfigSpec.IntValue RADIO_RANGE=number("wirelessRadius",192,8,1024,"Post and contact radius with stock antennas.");
    static final ModConfigSpec.IntValue RADIO_CHOICE=number("aerialRadius",640,48,2048,"Post range with the receiver antenna.");
    static final ModConfigSpec.IntValue RADIO_MAST=number("mastRadius",1024,64,4096,"Transmitter antenna range. Two upgraded ends double this value.");
    static final ModConfigSpec.IntValue LOCAL_RANGE=number("localRadius",36,6,64,"Local data link to a specific dispatch.");
    static final ModConfigSpec.IntValue LOCAL_BOOST=number("localMastBonus",24,0,48,"Local data link extension at the mast.");
    static final ModConfigSpec.IntValue LOCAL_PORTS=number("localSubscribers",8,1,16,"Maximum field radios per dispatch.");
    static final ModConfigSpec.IntValue LOCAL_FE=number("localBoardCost",1,1,8,"Extra cost per field radio in FE/t.");
    static final ModConfigSpec.IntValue MAST_FE=number("mastCost",4,1,16,"Extra load of the high-gain mast in FE/t.");
    static final ModConfigSpec.IntValue RADIO_MEMORY=number("transmitterHold",32,4,90,"Last alarm retained in a powered transmitter in seconds.");
    static final ModConfigSpec.IntValue HAZE_PRICE=number("interferenceCharge",400,40,4000,"Prepaid FE. No direct disabling of power or access control.");
    static final ModConfigSpec.IntValue LURE_PRICE=number("decoyCharge",120,20,4000,"FE cost of a physical lure.");
    static final ModConfigSpec.IntValue BUG_PRICE=number("doorProbeCharge",240,30,4000,"FE cost of the temporary door probe.");
    static final ModConfigSpec.IntValue HAZE_SECONDS=number("interferenceSeconds",16,3,60,"Active time of one optical jammer.");
    static final ModConfigSpec.IntValue LURE_SECONDS=number("decoySeconds",25,5,60,"One pulse per five seconds.");
    static final ModConfigSpec.IntValue BUG_SECONDS=number("doorProbeSeconds",180,20,600,"Active time of one door contact.");
    static final ModConfigSpec.IntValue HAZE_RADIUS=number("interferenceRadius",4,2,7,"Coil range before attenuation by cover.");
    static final ModConfigSpec.IntValue HAZE_TARGETS=number("interferenceLimit",3,1,6,"Maximum number of optical targets per pulse.");
    static final ModConfigSpec.IntValue FINDER_CAP=number("receiverCapacity",1600,400,16000,"Handheld storage in FE.");
    static final ModConfigSpec.IntValue SCAN_COST=number("surveyCharge",8,1,100,"One sample, including negative readings.");
    static final ModConfigSpec.IntValue TAG_TIME=number("tagMinutes",25,2,90,"Duration in active campaign minutes. No retrospective readings.");
    static final ModConfigSpec.IntValue TAG_LIMIT=number("personalTags",2,1,4,"Simultaneous personal item markers.");
    static final ModConfigSpec.IntValue TAG_RANGE=number("markerRadius",192,6,1024,"Selected item on the stock receiver.");
    static final ModConfigSpec.IntValue TAG_LONG=number("markerAerialRadius",1024,36,4096,"Receiver antenna range for the selected item.");
    static final ModConfigSpec.IntValue PRINT_MINUTES=number("printMinutes",30,2,120,"Active minutes before a paper exposure fades. No film history.");
    static final ModConfigSpec.IntValue PRINT_LIMIT=number("printsPerPlayer",3,1,8,"Exposures per maker, including sold ones. Server limit 48.");
    static final ModConfigSpec.IntValue CAMERA_WIDTH=number("cameraWidth",128,64,128,"Maximum sampling width in multiples of 16. The viewer can reduce it.");
    static final ModConfigSpec.IntValue CAMERA_STEP=number("patrolStepTicks",18,10,60,"Ticks per 15 degree step of an independently sweeping periscope.");
    static final ModConfigSpec.IntValue CAMERA_PERIOD=number("cameraInterval",6,4,30,"Minimum server ticks between views.");
    static final ModConfigSpec.IntValue CAMERA_DISTANCE=number("cameraRange",16,6,22,"Loaded cells only.");
    static final ModConfigSpec.IntValue CAMERAS=number("liveScreens",3,1,6,"Concurrent live monitors per level.");
    static final ModConfigSpec.IntValue CAMERA_FE=number("opticFE",2,1,12,"Fixed camera FE/t. Motorized adds one, active optics and screen add one.");
    static final ModConfigSpec.IntValue WATCH_COST=number("detectorFE",1,1,16,"Beam, motion and vibration input FE/t.");
    static final ModConfigSpec.IntValue ALARM_COST=number("alarmFE",2,1,32,"Guard desk and mechanical siren driver FE/t.");
    static final ModConfigSpec.IntValue BEAM_RANGE=number("opticalPath",14,3,24,"Maximum distance to the reflector.");
    static final ModConfigSpec.IntValue VIEW_RANGE=number("watchRange",8,3,14,"Presence sensor reach in blocks.");
    static final ModConfigSpec.IntValue ALARM_HOLD=number("alarmSeconds",8,3,30,"Alarm hold per rising edge.");
    static final ModConfigSpec.IntValue LOG=number("logMinutes",20,1,120,"Maximum event history, active minutes.");
    static final ModConfigSpec.IntValue LINK=number("signalRange",0,0,2048,"Optional separation limit within one continuous wired group. 0 uses the loaded wire circuit. Radio limits are separate.");
    static final ModConfigSpec.IntValue PARTICLES=number("localParticles",1,0,2,"Local cosmetic particle density. Zero disables optional effects.");
    static { B.pop(); B.push("engineering"); }
    static final ModConfigSpec.IntValue PACK=number("portableCapacity",72000,800,400000,"Removable field battery in FE.");
    static final ModConfigSpec.IntValue DOCK_RATE=number("chargeRate",96,1,1024,"Maximum workbench charging FE/t.");
    static final ModConfigSpec.IntValue SOLDER_RATE=number("benchRate",32,1,256,"Soldering current in FE/t. Smaller supplies take longer.");
    static { B.pop(); }
    static final ModConfigSpec SPEC = B.build();

    private static ModConfigSpec.IntValue number(String name, int value, int min, int max, String desc) {
        return B.comment("PROTOTYPE / " + desc).defineInRange(name, value, min, max);
    }
    private Rules() {}
}
