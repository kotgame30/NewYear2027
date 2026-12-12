package map;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Biome;
import org.bukkit.command.*;
import org.bukkit.plugin.java.JavaPlugin;

public final class VillageBuilder extends JavaPlugin {
    static final Set<Biome> WINTER = Set.of(Biome.SNOWY_PLAINS, Biome.SNOWY_TAIGA, Biome.GROVE,
        Biome.SNOWY_SLOPES, Biome.ICE_SPIKES);

    @Override public boolean onCommand(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!(sender instanceof ConsoleCommandSender) || args.length != 3) return false;
        try {
            World world = Bukkit.getWorlds().getFirst();
            int x = Integer.parseInt(args[1]);
            int z = Integer.parseInt(args[2]);
            if(args[0].equals("sample")){
                getLogger().info(String.format(Locale.ROOT,"METRIC sample=%d online=%d TPS1=%.3f MSPT=%.3f",x,Bukkit.getOnlinePlayers().size(),Bukkit.getTPS()[0],Bukkit.getAverageTickTime()));
                return true;
            }
            switch (args[0]) {
                case "scan" -> scan(world, x, z);
                case "build" -> {
                    if (java.nio.file.Files.exists(java.nio.file.Path.of("route-grid.bin"))) {
                        throw new IllegalStateException("Select a fresh build instance");
                    }
                    var village = new VillageMap(world,x,z);
                    village.buildGround();
                    getLogger().info("MAP graded paths; building landmarks");
                    new Architecture(village).build();
                    world.setDifficulty(Difficulty.PEACEFUL);
                    world.setGameRule(GameRules.SPAWN_MOBS, false);
                    world.setGameRule(GameRules.ADVANCE_TIME, false);
                    world.setGameRule(GameRules.ADVANCE_WEATHER, false);
                    world.setGameRule(GameRules.RESPAWN_RADIUS, 0);
                    world.setGameRule(GameRules.LOCATOR_BAR, false);
                    world.setTime(11800);
                    world.setStorm(false);
                    world.setThundering(false);
                    world.setSpawnLocation(village.location(village.spot("spawn")));
                    var report = new MapReport(village);
                    report.export();
                    report.verify("construction");
                    world.save();
                }
                case "verify" -> {
                    var village = new VillageMap(world,x,z);
                    village.drawRoadMask();
                    MapReport report = new MapReport(village);
                    report.readGrid();
                    report.verify("reload");
                    if (!Bukkit.getPluginManager().isPluginEnabled("NewYearGate"))
                        throw new IllegalStateException("NewYearGate must be enabled in the import check");
                    report.verifyConfig();
                    var gate = village.location(village.spot("gate"));
                    world.setChunkForceLoaded(gate.getBlockX() >> 4,gate.getBlockZ() >> 4,true);
                    getLogger().info("MAP DONE verify game=yes");
                    return true;
                }
                case "quest" -> {
                    var village = new VillageMap(world,x,z);
                    village.drawRoadMask();
                    var report = new MapReport(village);
                    report.readGrid();
                    report.questRoute();
                }
                case "pilot" -> {
                    var village = new VillageMap(world,x,z);
                    village.drawRoadMask();
                    var report = new MapReport(village);
                    report.readGrid();
                    report.pilotRoute();
                }
                case "market" -> {
                    var village = new VillageMap(world,x,z);
                    village.drawRoadMask();
                    var report = new MapReport(village);
                    report.readGrid();
                    report.marketPoints();
                    report.zonePoints();
                }
                case "lobby" -> {
                    var village = new VillageMap(world,x,z);
                    village.drawRoadMask();
                    var report = new MapReport(village);
                    report.readGrid();
                    report.marketPoints();
                    report.lobbyPoints();
                    if (java.nio.file.Files.exists(java.nio.file.Path.of("paint.flag"))) {
                        new WinterStreet(village).build();
                        report.pilotRoute();
                        report.marketPoints();
                        report.lobbyPoints();
                        world.save();
                    }
                    report.verify("city");
                    report.cityExits();
                    report.questRoute();
                    report.bunkerPoints();
                    report.zonePoints();
                }
                case "bunker" -> {
                    var village = new VillageMap(world,x,z);
                    village.drawRoadMask();
                    var report = new MapReport(village);
                    report.readGrid();
                    report.marketPoints();
                    report.lobbyPoints();
                    if (java.nio.file.Files.exists(java.nio.file.Path.of("paint.flag"))) {
                        new WinterStreet(village).build();
                        report.pilotRoute();
                        report.marketPoints();
                        report.lobbyPoints();
                        world.save();
                    }
                    report.bunkerPoints();
                }
                default -> { return false; }
            }
            getLogger().info("MAP DONE " + args[0]);
        } catch (Exception ex) {
            getLogger().log(java.util.logging.Level.SEVERE, "MAP ERROR", ex);
        }
        return true;
    }

    private void scan(World world, int x, int z) {
        getLogger().info("MAP seed " + world.getSeed());
        var result = world.locateNearestBiome(new Location(world, 0, 80, 0),
            6400, 32, 32, Biome.SNOWY_PLAINS);
        if (result == null) throw new IllegalStateException("No snowy plains in search radius");
        int baseX = x == 0 ? result.getLocation().getBlockX() : x;
        int baseZ = z == 0 ? result.getLocation().getBlockZ() : z;
        int spacing = x == 0 ? 28 : 49;
        int offset = x == 0 ? 160 : 96;
        getLogger().info("MAP nearest " + baseX + " " + baseZ);
        for (int dx : new int[]{0, -offset, offset}) {
            for (int dz : new int[]{0, -offset, offset}) {
                int cx = baseX + dx;
                int cz = baseZ + dz;
                int cold = 0;
                int wet = 0;
                int min = 320;
                int max = -64;
                Map<String, Integer> biomes = new TreeMap<>();
                for (int u = -4 * spacing; u <= 4 * spacing; u += spacing) {
                    for (int v = -4 * spacing; v <= 4 * spacing; v += spacing) {
                        var top = world.getHighestBlockAt(cx + u, cz + v, HeightMap.MOTION_BLOCKING_NO_LEAVES);
                        var ground = top;
                        while (ground.getType() == Material.SNOW || Tag.LOGS.isTagged(ground.getType())) {
                            ground = ground.getRelative(0, -1, 0);
                        }
                        Biome biome = world.getBiome(cx + u, ground.getY(), cz + v);
                        if (WINTER.contains(biome)) cold++;
                        if (top.isLiquid() || top.getType() == Material.ICE) wet++;
                        min = Math.min(min, ground.getY());
                        max = Math.max(max, ground.getY());
                        biomes.merge(biome.getKey().getKey(), 1, Integer::sum);
                    }
                }
                getLogger().info("MAP candidate " + cx + " " + cz + " winter=" + cold + "/81 wet=" + wet
                    + " y=" + min + ".." + max + " " + biomes);
            }
        }
    }
}




