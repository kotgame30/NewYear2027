package map;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.configuration.file.YamlConfiguration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import static org.bukkit.Material.*;

final class MapReport {
    private static final Path GRID = Path.of("route-grid.bin");
    private final VillageMap map;

    MapReport(VillageMap map) { this.map = map; }

    void export() throws IOException {
        try (var stream = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(GRID)))) {
            stream.writeInt(map.cx);
            stream.writeInt(map.cz);
            for (int i = 0; i < map.surface.length; i++) stream.writeInt(map.surface[i]);
        }
        StringBuilder points = new StringBuilder("id\tточка\tмир\tx\ty\tz\tyaw\tсектор\n");
        for (var point : map.spots) {
            Location at = map.location(point);
            String band = point.required() ? "основная сеть" : "рейдовая ветка";
            points.append(String.format(Locale.ROOT,"%s\t%s\t%s\t%.1f\t%.1f\t%.1f\t%.0f\t%s%n",
                point.id(),point.label(),map.world.getName(),at.getX(),at.getY(),at.getZ(),at.getYaw(),band));
        }
        Files.writeString(Path.of("POINTS.tsv"),points);
        Files.writeString(Path.of("config-0.5.0.yml"),config());
        scheme();
    }

    private String config() {
        var config = new StringBuilder("# NewYearGate 0.5.0. Карта загружается с именем NewYear2027.\n");
        for (String id : List.of("gate","cache","delivery")) config.append(id).append(": ").append(yaml(id)).append('\n');
        config.append("festival:\n  sounds: false\n");
        for (String id : List.of("lobby","shop","raid")) config.append("  ").append(id).append(": ").append(yaml(id)).append('\n');
        config.append("  lucky:\n");
        for (var point : map.spots) {
            if (point.id().startsWith("lucky-")) config.append("    ").append(point.id().substring(6)).append(": ")
                .append(yaml(point.id())).append('\n');
        }
        config.append("  # Ведущий назначает владельцев на готовых местах командой /ny event setbase <ник>.\n  bases: {}\n");
        return config.toString();
    }

    private String yaml(String id) {
        var point = map.location(map.spot(id));
        String extra = id.equals("gate") ? ", yaw: " + (int)point.getYaw()
            : id.equals("raid") ? ", radius: " + VillageMap.RAID : "";
        return String.format(Locale.ROOT,"{world: %s, x: %.1f, y: %.1f, z: %.1f%s}",
            point.getWorld().getName(),point.getX(),point.getY(),point.getZ(),extra);
    }

    void readGrid() throws IOException {
        try (var stream = new DataInputStream(new BufferedInputStream(Files.newInputStream(GRID)))) {
            require(stream.readInt()==map.cx && stream.readInt()==map.cz,"Wrong survey center");
            for (int i = 0; i < map.surface.length; i++) map.surface[i] = stream.readInt();
        }
    }

    void verify(String phase) throws IOException {
        Set<String> ids = new HashSet<>();
        Set<VillageMap.Pos> positions = new HashSet<>();
        List<VillageMap.Spot> interactive = map.spots.stream().filter(s -> s.id().startsWith("base-")
            || s.id().startsWith("lucky-") || Set.of("shop","cache","delivery").contains(s.id())).toList();
        for (var s : map.spots) {
            require(ids.add(s.id()),"Duplicate ID: " + s.id());
            require(positions.add(s.at()),"Duplicate position: " + s.id());
            require(safe(s.at().x(),s.at().z()),"Blocked or unsafe point: " + s.id() + " " + map.location(s));
        }
        int minimumSeparation = Integer.MAX_VALUE;
        for (int i = 0; i < interactive.size(); i++) for (int j = i+1; j < interactive.size(); j++) {
            var a = interactive.get(i);
            var b = interactive.get(j);
            int gap = (int)Math.floor(map.location(a).distance(map.location(b)));
            require(gap >= 7,"Overlapping interaction radii: " + a.id() + "/" + b.id());
            minimumSeparation = Math.min(minimumSeparation,gap);
        }
        var spawn = map.location(map.spot("spawn"));
        require(Objects.equals(map.world.getGameRuleValue(GameRules.RESPAWN_RADIUS),0),"Spawn radius must be zero");
        require(map.world.getSpawnLocation().getBlockX() == spawn.getBlockX()
            && map.world.getSpawnLocation().getBlockY() == spawn.getBlockY()
            && map.world.getSpawnLocation().getBlockZ() == spawn.getBlockZ(),"Unexpected saved spawn");
        for (int dx=-2; dx<=2; dx++) for (int dz=-2; dz<=2; dz++) {
            require(safe(dx,-159+dz),"Spawn clearance");
        }
        var raid = map.location(map.spot("raid"));
        int overlap = 0;
        int markerCount = 0;
        int passable = 0;
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int i=0; i<map.paved.length; i++) {
            int x = map.x(i), z = map.z(i), y = map.surface[i];
            if (!map.paved[i]) continue;
            lo = Math.min(lo,y);
            hi = Math.max(hi,y);
            if (map.required[i] && distance(x,y,z,raid) <= VillageMap.RAID) overlap++;
            if (safe(x,z)) passable++;
        }
        require(overlap==0,"Mandatory surface intersects raid: " + overlap + " cells");
        require(raid.distance(map.location(map.spot("lobby"))) > VillageMap.RAID+24,"Lobby intersects raid");
        for (int x=VillageMap.RAID_CENTER.x()-VillageMap.RAID; x<=VillageMap.RAID_CENTER.x()+VillageMap.RAID; x++) {
            for (int z=VillageMap.RAID_CENTER.z()-VillageMap.RAID; z<=VillageMap.RAID_CENTER.z()+VillageMap.RAID; z++) {
                int id = map.index(x,z);
                int y = map.paved[id] ? map.surface[id] : map.ground(x,z);
                Material m = map.block(x,y,z).getType();
                if (m != BLUE_CONCRETE && m != SEA_LANTERN) continue;
                require(Math.abs(distance(x,y,z,raid)-VillageMap.RAID) <= 0.81,"Misplaced raid marker");
                markerCount++;
            }
        }
        require(markerCount >= 100,"Raid border is too sparse");
        int[] primary = distances(true);
        int[] all = distances(false);
        int longestRoute = 0;
        List<String> disconnected = new ArrayList<>();
        for (var p : map.spots) {
            int i = map.index(p.at().x(),p.at().z());
            int steps = (p.required() ? primary : all)[i];
            if (steps < 0) disconnected.add(p.id());
            longestRoute = Math.max(steps,longestRoute);
        }
        require(disconnected.isEmpty(),"No walkable route to " + disconnected);
        expect(0,map.floor(map.spot("plaza").at())+26,0,GOLD_BLOCK,"tree star");
        expect(-2,map.floor(map.spot("gate").at())+3,-126,STONE_BRICKS,"gate arch");
        expect(43,map.floor(map.spot("shop").at()),3,GOLD_BLOCK,"exchange marker");
        expect(64,map.floor(map.spot("mafia").at())+11,-47,DARK_OAK_PLANKS,"Mafia hall roof");
        expect(-57,map.floor(map.spot("bunker").at())+11,49,DEEPSLATE_BRICKS,"Bunker roof");
        expect(0,map.floor(map.spot("stage").at())+5,125,GOLD_BLOCK,"stage star");
        for (var p : map.spots) if (p.id().startsWith("lucky-")) expect(p.at().x(),map.floor(p.at()),p.at().z(),GOLD_BLOCK,p.id());
        for (var p : map.spots) if (p.id().startsWith("base-")) require(map.block(p.at().x(),
            map.floor(p.at())+3,p.at().z()).getType().isAir(),"Base interior: " + p.id());
        Map<String,Integer> biomes = new TreeMap<>();
        int winter = 0;
        for (int x=-196; x<=196; x+=49) for (int z=-196; z<=196; z+=49) {
            int y = map.ground(x,z);
            var biome = map.world.getBiome(map.cx+x,y,map.cz+z);
            biomes.merge(biome.getKey().getKey(),1,Integer::sum);
            if (VillageBuilder.WINTER.contains(biome)) winter++;
        }
        require(winter >= 65,"Winter coverage fell: " + winter);
        require(VillageBuilder.WINTER.contains(map.world.getBiome(spawn)),"Spawn is outside suitable winter biome");
        String report = "Проверка: " + phase + "\nМир: " + map.world.getName() + ", сид " + map.world.getSeed()
            + "\nЗимние пробы: " + winter + "/81 " + biomes
            + "\nТочек: " + ids.size() + "; лаки-блоков: 15; баз: 15"
            + "\nМинимальное расстояние интерактивных точек: " + minimumSeparation + " блоков"
            + "\nПроходимых клеток на размеченных поверхностях: " + passable + "; высота пола: " + lo + "–" + hi
            + "\nСамый длинный проверенный маршрут от спавна: " + longestRoute + " шагов по сетке"
            + "\nМетки рейда: " + markerCount + "; пересечений обязательной сети со сферой: " + overlap + "\n";
        require(ids.stream().filter(id -> id.startsWith("lucky-")).count()==15,"Wrong number of lucky spots");
        require(ids.stream().filter(id -> id.startsWith("base-")).count()==15,"Wrong number of base slots");
        Files.writeString(Path.of("VERIFY-" + phase + ".txt"),report);
        Bukkit.getLogger().info("MAP PASS " + phase + " spots=" + ids.size() + " winter=" + winter + "/81 markers="
            + markerCount + " required/raid=" + overlap + " longest-route=" + longestRoute);
    }

    void verifyConfig() throws IOException {
        var actual = YamlConfiguration.loadConfiguration(Path.of("plugins","NewYearGate","config.yml").toFile());
        var wanted = new YamlConfiguration();
        try {
            wanted.loadFromString(config());
        } catch (org.bukkit.configuration.InvalidConfigurationException ex) {
            throw new IOException(ex);
        }
        require(actual.getValues(true).keySet().equals(wanted.getValues(true).keySet()),"Unexpected config key set");
        for (String key : wanted.getKeys(true)) if (!wanted.isConfigurationSection(key))
            require(Objects.equals(actual.get(key),wanted.get(key)),"Config mismatch: " + key);
        Bukkit.getLogger().info("MAP PASS config matches manifest");
    }

    void questRoute() throws IOException {
        var config = YamlConfiguration.loadConfiguration(Path.of("plugins","NewYearGate","config.yml").toFile());
        var from = map.spot("spawn").at();
        StringBuilder route = new StringBuilder("leg\tx\ty\tz\n");
        int length = 0;
        var fork = new VillageMap.Pos(-77,0);
        boolean forkSign = false;
        for (int x=-79;x<=-75;x++) for (int z=-1;z<=3;z++) {
            if (!(map.block(x,map.floor(new VillageMap.Pos(x,z))+1,z).getState() instanceof Sign sign)) continue;
            var text = sign.getSide(Side.FRONT).lines().stream()
                .map(PlainTextComponentSerializer.plainText()::serialize).toList();
            forkSign |= text.stream().anyMatch(line -> line.contains("ЛИСЬЯ"))
                && text.stream().anyMatch(line -> line.contains("ПЛОЩАДЬ"));
        }
        require(forkSign,"Missing Lisyaya / Ploshchad fork sign");
        var cacheTile = map.spot("cache").at();
        int roofBase = map.floor(cacheTile);
        require(map.block(cacheTile.x(),roofBase+5,cacheTile.z()).getType()==SNOW_BLOCK
            && map.block(cacheTile.x(),roofBase+1,cacheTile.z()-4).getType()==MOSSY_COBBLESTONE,
            "Missing the snowy moss-covered shelter from the riddle");
        var raid = map.location(map.spot("raid"));
        for (String id : List.of("quest.hint","plaza","fork","cache","delivery")) {
            double x = config.getDouble(id + ".x"), y = config.getDouble(id + ".y");
            double z = config.getDouble(id + ".z");
            var landmark = switch (id) {
                case "plaza" -> map.spot("plaza").at();
                case "fork" -> fork;
                default -> null;
            };
            if (landmark != null) {
                x = map.cx+landmark.x()+0.5;
                y = map.floor(landmark)+1;
                z = map.cz+landmark.z()+0.5;
            } else require(config.getString(id + ".world","").equals(map.world.getName()),"Wrong quest world for " + id);
            var to = new VillageMap.Pos((int)Math.floor(x)-map.cx,(int)Math.floor(z)-map.cz);
            require(map.inside(to.x(),to.z()) && map.required[map.index(to.x(),to.z())]
                && map.floor(to)+1 == y && safe(to.x(),to.z()),"Wrong quest position for " + id);
            require(x == Math.floor(x)+0.5 && z == Math.floor(z)+0.5,"Quest position must be centered");
            int[] previous = new int[map.surface.length];
            Arrays.fill(previous,-1);
            distances(true,from,previous);
            int end = map.index(to.x(),to.z());
            int origin = map.index(from.x(),from.z());
            require(previous[end] >= 0,"Quest point unreachable: " + id);
            var path = new ArrayList<Integer>();
            for (int i=end; i!=origin; i=previous[i]) path.add(i);
            Collections.reverse(path);
            for (int i : path) {
                var feet = new Location(map.world,map.cx+map.x(i)+0.5,map.surface[i]+1,map.cz+map.z(i)+0.5);
                require(raid.distance(feet)>VillageMap.RAID,"Quest route crosses raid");
                route.append(String.format(Locale.ROOT,"%s	%.1f	%d	%.1f%n",id,feet.getX(),feet.getBlockY(),feet.getZ()));
            }
            from = to;
            length += path.size();
        }
        Files.writeString(Path.of("quest-route.tsv"),route);
        var signs = config.getConfigurationSection("quest.signs");
        if (signs != null) for (String id : signs.getKeys(false)) {
            var entry = signs.getConfigurationSection(id);
            var state = map.world.getBlockAt(entry.getInt("x"),entry.getInt("y"),entry.getInt("z")).getState();
            require(state instanceof Sign sign && sign.getSide(Side.FRONT).lines().stream()
                .map(PlainTextComponentSerializer.plainText()::serialize)
                .anyMatch(entry.getString("expect","")::equals),"Map sign changed: " + id);
        }
        Bukkit.getLogger().info("MAP PASS quest route " + length + " walkable steps · spawn → book → plaza → fork → chest → stand");
    }

    void pilotRoute() throws IOException {
        var config = YamlConfiguration.loadConfiguration(Path.of("plugins","NewYearGate","config.yml").toFile());
        String lucky = config.getString("festival.pilot.lucky");
        require("fox-1".equals(lucky),"Expected the approved pilot point");
        int[] fromPlaza = distances(true,map.spot("plaza").at(),null);
        var spot = map.spot("lucky-" + lucky).at();
        int distance = fromPlaza[map.index(spot.x(),spot.z())];
        require(distance > 0,"Pilot point is unreachable from the plaza");
        StringBuilder route = new StringBuilder("leg\tx\ty\tz\n");
        var from = map.spot("spawn").at();
        int length = 0;
        Location merchant = null;
        for (String id : List.of("festival.pilot.merchant","festival.lucky." + lucky,"festival.pilot.merchant")) {
            double x = config.getDouble(id + ".x"), y = config.getDouble(id + ".y");
            double z = config.getDouble(id + ".z");
            require(config.getString(id + ".world","").equals(map.world.getName()),"Wrong pilot world");
            var to = new VillageMap.Pos((int)Math.floor(x)-map.cx,(int)Math.floor(z)-map.cz);
            require(map.inside(to.x(),to.z()) && map.required[map.index(to.x(),to.z())]
                && map.floor(to)+1 == y && safe(to.x(),to.z()),"Wrong pilot position for " + id);
            if (id.equals("festival.pilot.merchant")) merchant = new Location(map.world,x,y,z);
            else {
                var existing = map.location(map.spot("lucky-" + lucky));
                require(existing.distance(new Location(map.world,x,y,z)) < 0.01,"Pilot must reuse the saved lucky spot");
                expect(to.x(),map.floor(to),to.z(),GOLD_BLOCK,"existing lucky pedestal");
            }
            int[] previous = new int[map.surface.length];
            Arrays.fill(previous,-1);
            distances(true,from,previous);
            int end = map.index(to.x(),to.z()), origin = map.index(from.x(),from.z());
            require(previous[end] >= 0,"Unreachable pilot point: " + id);
            var path = new ArrayList<Integer>();
            for (int i=end; i!=origin; i=previous[i]) path.add(i);
            Collections.reverse(path);
            for (int i : path) route.append(String.format(Locale.ROOT,"%s\t%.1f\t%d\t%.1f%n",
                id,map.cx+map.x(i)+0.5,map.surface[i]+1,map.cz+map.z(i)+0.5));
            from = to;
            length += path.size();
        }
        Location delivery = new Location(map.world,config.getDouble("delivery.x"),config.getDouble("delivery.y"),
            config.getDouble("delivery.z"));
        require(merchant.distance(delivery) >= 7,"Merchant overlaps the quest stand");
        Files.writeString(Path.of("pilot-route.tsv"),route);
        Bukkit.getLogger().info("MAP PASS pilot route " + length + " walkable steps · spawn → merchant → "
            + lucky + " → merchant · plaza-to-lucky=" + distance);
    }

    void zonePoints() throws IOException {
        var config = YamlConfiguration.loadConfiguration(Path.of("plugins","NewYearGate","config.yml").toFile());
        String key = "festival.raid.";
        Location raid = new Location(map.world,config.getDouble(key+"x"),config.getDouble(key+"y"),config.getDouble(key+"z"));
        int radius = config.getInt(key+"radius");
        require(map.world.getName().equals(config.getString(key+"world")) && radius==VillageMap.RAID
            && raid.distance(map.location(map.spot("raid"))) < 0.01,"Raid differs from the saved border");
        int[] walks = distances(false,map.spot("plaza").at(),null);
        for (Location point : List.of(raid,new Location(map.world,1850.5,102,-1458.5),
            new Location(map.world,1818.5,78,-1397.5))) {
            var tile = new VillageMap.Pos(point.getBlockX()-map.cx,point.getBlockZ()-map.cz);
            require(safe(tile.x(),tile.z()) && map.floor(tile)+1==point.getY()
                && walks[map.index(tile.x(),tile.z())]>=0,"Raid point unreachable: "+point);
        }
        for (int i=0;i<map.required.length;i++) {
            if (!map.required[i]) continue;
            var feet = new Location(map.world,map.cx+map.x(i)+0.5,map.surface[i]+1,map.cz+map.z(i)+0.5);
            require(raid.distance(feet)>radius,"Mandatory route crosses raid at "+feet);
        }
        Bukkit.getLogger().info("MAP PASS raid center and both approaches reachable, mandatory route outside raid");
    }

    void marketPoints() throws IOException {
        var config = YamlConfiguration.loadConfiguration(Path.of("plugins","NewYearGate","config.yml").toFile());
        var lucky = config.getConfigurationSection("festival.lucky");
        require(lucky != null && lucky.getKeys(false).size() == 15,"Expected fifteen existing points");
        var plaza = map.spot("plaza").at();
        int[] walks = distances(true,plaza,null);
        StringBuilder points = new StringBuilder("id\tx\ty\tz\n");
        List<String> ids = new ArrayList<>(lucky.getKeys(false));
        List<String> routeLengths = new ArrayList<>();
        ids.add("pilot.merchant");
        ids.add("shop");
        for (String id : ids) {
            String key = "festival." + (lucky.contains(id) ? "lucky." : "") + id + ".";
            require(map.world.getName().equals(config.getString(key + "world")),"Wrong market world: " + id);
            double x = config.getDouble(key + "x"), y = config.getDouble(key + "y"), z = config.getDouble(key + "z");
            Location at = new Location(map.world,x,y,z);
            var tile = new VillageMap.Pos(at.getBlockX()-map.cx,at.getBlockZ()-map.cz);
            require(map.inside(tile.x(),tile.z()) && walks[map.index(tile.x(),tile.z())]>=0
                && map.floor(tile)+1==y && safe(tile.x(),tile.z()),"Market point unreachable: " + id);
            if (lucky.contains(id)) {
                require(at.distance(map.location(map.spot("lucky-" + id))) < 0.01,"Moved lucky point: " + id);
                expect(tile.x(),map.floor(tile),tile.z(),GOLD_BLOCK,id);
                routeLengths.add(id + "\t" + walks[map.index(tile.x(),tile.z())]);
            }
            points.append(String.format(Locale.ROOT,"%s\t%.1f\t%.1f\t%.1f%n",id,x,y,z));
        }
        Files.writeString(Path.of("market-points.tsv"),points);
        Files.write(Path.of("lucky-walks.tsv"),routeLengths);
        Bukkit.getLogger().info("MAP PASS all 15 existing lucky points and both shop locations reachable from the plaza");
        if (config.contains("festival.winterLobby.return")) finalePoints(config,walks);
        eventPoints(walks);
        snowballPoints(walks);
    }

    private void snowballPoints(int[] walks) {
        var raid=map.location(map.spot("raid"));
        double[] exit={1680.5,72,-1480.5};
        assertEventPoint(walks,raid,exit);
        for (int side : new int[]{-19,19}) for (int x=-2;x<=2;x++) for (int z=-1;z<=1;z++) {
            double[] p={1680.5+side+x,72,-1476.5+z};
            assertEventPoint(walks,raid,p);
        }
        Bukkit.getLogger().info("MAP PASS snowball arena at the southern stage, accessible exit and 30 safe team positions");
    }

    private void eventPoints(int[] walks) throws IOException {
        var raid = map.location(map.spot("raid"));
        double[][] eventSites = {{1628.5,66,-1607.5},{1720.5,75,-1566.5},{1774.5,69,-1707.5}};
        double[][] trail = {{1604.5,71,-1575.5},{1609.5,69,-1579.5},{1615.5,67,-1586.5},
            {1619.5,67,-1589.5},{1623.5,65,-1592.5},{1627.5,65,-1595.5},{1628.5,66,-1601.5}};
        StringBuilder points = new StringBuilder("id\tx\ty\tz\n");
        String[] names = {"blizzard","caravan","tower"};
        for (int i=0;i<eventSites.length;i++) {
            double[] p = eventSites[i];
            assertEventPoint(walks,raid,p);
            points.append(String.format(Locale.ROOT,"%s	%.1f	%.1f	%.1f%n",names[i],p[0],p[1],p[2]));
        }
        for (double[] p : trail) assertEventPoint(walks,raid,p);
        require(raid.distance(map.location(map.spot("shop")))>VillageMap.RAID,"Event market overlaps PvP");
        var tower = map.spot("base-pine-1").at();
        expect(tower.x(),map.floor(tower)+12,tower.z(),LANTERN,"existing lantern tower");
        Files.writeString(Path.of("event-points.tsv"),points);
        Bukkit.getLogger().info("MAP PASS all three event sites and seven footprints accessible and outside raid, real lantern tower");
    }

    private void assertEventPoint(int[] walks,Location raid,double[] p) {
        var at = new Location(map.world,p[0],p[1],p[2]);
        var tile = new VillageMap.Pos(at.getBlockX()-map.cx,at.getBlockZ()-map.cz);
        require(safe(tile.x(),tile.z()) && map.floor(tile)+1==at.getY()
            && walks[map.index(tile.x(),tile.z())]>=0 && raid.distance(at)>VillageMap.RAID,
            "Unsafe event point "+at);
    }

    private void finalePoints(YamlConfiguration config,int[] walks) throws IOException {
        String key = "festival.winterLobby.return.";
        double x = config.getDouble(key+"x"), y = config.getDouble(key+"y"), z = config.getDouble(key+"z");
        int x0 = (int)Math.floor(x)-map.cx, z0 = (int)Math.floor(z)-map.cz;
        int available = 0;
        for (int dx=-2;dx<=2;dx++) for (int dz=-1;dz<=1;dz++) {
            var tile = new VillageMap.Pos(x0+dx,z0+dz);
            if (safe(tile.x(),tile.z()) && map.floor(tile)+1==y && walks[map.index(tile.x(),tile.z())]>=0) available++;
        }
        require(available==15,"Finale square has fewer than 15 safe places");
        for (int dz : new int[]{0,1,-1}) for (int dx : new int[]{0,1,-1,2,-2}) {
            var tile = new VillageMap.Pos(x0+dx,z0-5+dz);
            if (!safe(tile.x(),tile.z()) || map.floor(tile)+1!=y || walks[map.index(tile.x(),tile.z())]<0) continue;
            Files.writeString(Path.of("finale-point.tsv"),String.format(Locale.ROOT,"%.1f\t%.1f\t%.1f%n",x+dx,y,z-5+dz));
            Bukkit.getLogger().info("MAP PASS finale lectern and 15 separate safe positions by the tree");
            return;
        }
        throw new IllegalStateException("No safe reachable finale lectern position");
    }

    void lobbyPoints() throws IOException {
        var config = YamlConfiguration.loadConfiguration(Path.of("plugins","NewYearGate","config.yml").toFile());
        int[] fromSpawn = distances(true);
        StringBuilder points = new StringBuilder("id\tx\ty\tz\n");
        for (String id : List.of("npc","return","view")) {
            String key = "festival.winterLobby." + id + ".";
            require(map.world.getName().equals(config.getString(key + "world")),"Wrong lobby world: " + id);
            double x = config.getDouble(key + "x"), y = config.getDouble(key + "y"), z = config.getDouble(key + "z");
            Location at = new Location(map.world,x,y,z);
            int u = at.getBlockX()-map.cx, v = at.getBlockZ()-map.cz;
            int width = id.equals("npc") ? 0 : 2, depth = id.equals("npc") ? 0 : 1;
            for (int dx=-width; dx<=width; dx++) for (int dz=-depth; dz<=depth; dz++) {
                var cell = new VillageMap.Pos(u+dx,v+dz);
                require(map.inside(cell.x(),cell.z()) && fromSpawn[map.index(cell.x(),cell.z())]>=0
                    && map.floor(cell)+1==y && safe(cell.x(),cell.z()),"Unsafe lobby location " + id + " " + cell);
            }
            if (id.equals("view")) {
                Location gate = map.location(map.spot("gate"));
                require(at.distance(gate) >= 5 && at.distance(gate) <= 16,"Gate viewing distance");
                require(config.getDouble(key+"yaw")==gate.getYaw(),"Players must face the gate");
            }
            points.append(String.format(Locale.ROOT,"%s\t%.1f\t%.1f\t%.1f%n",id,x,y,z));
        }
        Files.writeString(Path.of("lobby-points.tsv"),points);
        Bukkit.getLogger().info("MAP PASS reachable steward and 15 safe positions at both plaza and gate viewpoint");
    }

    void bunkerPoints() throws IOException {
        VillageMap.Pos room=map.spot("bunker").at();
        int[] walks=distances(true);
        for (int x=-2;x<=2;x++) for (int z=-1;z<=1;z++) {
            var seat=new VillageMap.Pos(room.x()+x,room.z()+z);
            require(map.floor(seat)==map.floor(room) && safe(seat.x(),seat.z())
                && walks[map.index(seat.x(),seat.z())]>=0,"Unsafe bunker seat: "+seat);
        }
        var terminal=new VillageMap.Pos(room.x()+4,room.z());
        require(map.floor(terminal)==map.floor(room) && safe(terminal.x(),terminal.z())
            && walks[map.index(terminal.x(),terminal.z())]>=0,"Unsafe bunker terminal");
        Bukkit.getLogger().info("MAP PASS bunker room, 15 safe places and reachable terminal");
    }

    void cityExits() throws IOException {
        for(int a=170;a<=171;a++) for(int b=19;b<=21;b++){int j=map.index(a,b);map.surface[j]=64;map.paved[j]=map.required[j]=true;}
        var plaza=map.spot("plaza").at();
        int[] open=distances(true,plaza,null);
        var lines=new ArrayList<String>();
        lines.add("sector\tdirect_steps\talternate_steps\tblocked_x\tblocked_z");
        for(var sector:VillageMap.SECTORS) {
            var hub=sector.hub();
            int goal=map.index(hub.x(),hub.z());
            int[] previous=new int[map.surface.length];
            Arrays.fill(previous,-1);
            distances(true,plaza,previous);
            int cut=goal;
            for(int step=0;step<24;step++) cut=previous[cut];
            int x=map.x(cut), z=map.z(cut);
            boolean[] saved=map.required.clone();
            try {
                for(int i=0;i<saved.length;i++)
                    if(Math.abs(map.x(i)-x)<=7 && Math.abs(map.z(i)-z)<=7) map.required[i]=false;
                int alternate=distances(true,plaza,null)[goal];
                require(alternate>0,"No second exit: "+sector.id());
                lines.add(sector.id()+"\t"+open[goal]+"\t"+alternate+"\t"+(map.cx+x)+"\t"+(map.cz+z));
            } finally {
                System.arraycopy(saved,0,map.required,0,saved.length);
            }
        }
        for(int[] at:new int[][]{{13,-10,72},{0,-12,72},{-2,-21,72},{-151,0,86},{-123,-104,77}}) {
            int index=map.index(at[0],at[1]);
            require(open[index]>=0 && safe(at[0],at[1]) && map.surface[index]+1==at[2],"Tree site blocked: "+Arrays.toString(at));
        }
        for(int[][] path:new int[][][]{{{-77,-1,70},{-154,0,86}},{{43,0,75},{126,-103,89}}}){
            var from=plaza;
            int total=0;
            for(var pos:path){
                int steps=distances(true,from,null)[map.index(pos[0],pos[1])];
                require(steps>0 && safe(pos[0],pos[1]) && map.floor(new VillageMap.Pos(pos[0],pos[1]))+1==pos[2],"Contract site blocked: "+Arrays.toString(pos));
                total+=steps;
                from=new VillageMap.Pos(pos[0],pos[1]);
            }
            Bukkit.getLogger().info("MAP PASS contract from plaza via "+Arrays.toString(path[0])+" steps="+total);
        }
        Files.write(Path.of("city-exits.tsv"),lines);
        Bukkit.getLogger().info("MAP PASS 5 secondary exits with direct road blocked and 5 safe tree sites");
    }

    private int[] distances(boolean main) {
        return distances(main,map.spot("spawn").at(),null);
    }

    private int[] distances(boolean main, VillageMap.Pos origin, int[] previous) {
        int[] distance = new int[map.paved.length];
        Arrays.fill(distance,-1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        int first = map.index(origin.x(),origin.z());
        var raid = map.location(map.spot("raid"));
        distance[first] = 0;
        queue.add(first);
        while (!queue.isEmpty()) {
            int i = queue.removeFirst(), y = map.surface[i];
            for (int[] d : VillageMap.DIRECTIONS) {
                int x = map.x(i)+d[0], z = map.z(i)+d[1];
                if (!map.inside(x,z)) continue;
                int j = map.index(x,z);
                if (distance[j] >= 0 || !map.paved[j] || main && !map.required[j]) continue;
                int ny = map.surface[j];
                if (Math.abs(ny-y)>1 || !safe(x,z) || main && distance(x,ny,z,raid) <= VillageMap.RAID) continue;
                if (ny>y && !map.block(map.x(i),y+3,map.z(i)).isPassable()) continue;
                if (ny<y && !map.block(x,ny+3,z).isPassable()) continue;
                distance[j] = distance[i]+1;
                if (previous != null) previous[j] = i;
                queue.addLast(j);
            }
        }
        return distance;
    }

    private double distance(int x,int y,int z,Location center) {
        return Math.sqrt(Math.pow(map.cx+x+0.5-center.getX(),2) + Math.pow(y+1-center.getY(),2)
            + Math.pow(map.cz+z+0.5-center.getZ(),2));
    }

    private boolean safe(int x,int z) {
        int y = map.surface[map.index(x,z)];
        Block support = map.block(x,y,z), feet = map.block(x,y+1,z), head = map.block(x,y+2,z);
        return support.getType().isSolid() && support.getType() != POWDER_SNOW
            && space(feet) && space(head);
    }

    private static boolean space(Block b) {
        return b.isPassable() && !b.isLiquid() && b.getType() != POWDER_SNOW && b.getType() != FIRE;
    }

    private void expect(int x,int y,int z,Material expected,String what) {
        require(map.block(x,y,z).getType()==expected,what + " expected " + expected);
    }

    private static void require(boolean valid,String message) {
        if (!valid) throw new IllegalStateException(message);
    }

    private void scheme() throws IOException {
        StringBuilder svg = new StringBuilder("""
            <svg xmlns="http://www.w3.org/2000/svg" width="1000" height="780" viewBox="0 0 1000 780">
            <rect width="1000" height="780" fill="#132638"/>
            <text x="36" y="46" fill="#f3f6fa" font-family="sans-serif" font-size="29" font-weight="bold">NewYear2027 · зимняя деревня</text>
            <text x="37" y="72" fill="#c6d6e5" font-family="sans-serif" font-size="14">Схема площадки · север вверху · один квадрат сетки = 50 блоков</text>
            <g transform="translate(346 422) scale(1.48)" font-family="sans-serif">
            <rect x="-203" y="-203" width="406" height="406" rx="4" fill="#e1e9ed"/>
            """);
        for (int z=-200;z<=200;z+=8) for (int x=-200;x<=200;x+=8) {
            int y = map.ground(x,z);
            var biome = map.world.getBiome(map.cx+x,y,map.cz+z);
            String color = biome == org.bukkit.block.Biome.SNOWY_TAIGA ? "#afc8c0"
                : biome == org.bukkit.block.Biome.FROZEN_RIVER ? "#a3c7dd"
                : biome == org.bukkit.block.Biome.TAIGA ? "#b9ccc0" : "#e4ecef";
            svg.append("<path fill=\"").append(color).append("\" d=\"M").append(x-4).append(' ').append(z-4)
                .append(" h8 v8 h-8z\"/>\n");
        }
        for (int z=-200;z<=200;z+=50) svg.append("<path d=\"M-203 ").append(z).append("h406\" stroke=\"#8298a755\"/>\n");
        for (int x=-200;x<=200;x+=50) svg.append("<path d=\"M").append(x).append(" -203v406\" stroke=\"#8298a755\"/>\n");
        svg.append("<circle cx=\"123\" cy=\"112\" r=\"43\" fill=\"#287db932\" stroke=\"#23689b\" stroke-dasharray=\"3 2\"/>\n");
        for (var r : map.roads) {
            svg.append("<polyline fill=\"none\" stroke-linejoin=\"round\" stroke-linecap=\"round\" stroke=\"")
                .append(r.required() ? "#78634d" : "#3e83aa").append("\" stroke-width=\"").append(r.radius()+1)
                .append("\" points=\"");
            for (var node : r.nodes()) svg.append(node.x()).append(',').append(node.z()).append(' ');
            svg.append("\"/>\n");
        }
        for (var pad : map.pads) {
            int x=pad.center().x(),z=pad.center().z();
            if (pad.id().startsWith("lucky-") || pad.id().startsWith("base-")) continue;
            svg.append("<rect fill=\"").append(pad.id().startsWith("house-") ? "#a96342" : "#485b64")
                .append("\" x=\"").append(x-pad.rx()).append("\" y=\"").append(z-pad.rz())
                .append("\" width=\"").append(pad.rx()*2).append("\" height=\"").append(pad.rz()*2).append("\" rx=\"2\"/>\n");
        }
        for (var p : map.spots) {
            int x=p.at().x(),z=p.at().z();
            if (p.id().startsWith("lucky-")) svg.append("<circle fill=\"#fbce51\" stroke=\"#825b22\" r=\"4\" cx=\"")
                .append(x).append("\" cy=\"").append(z).append("\"/>\n");
            if (p.id().startsWith("base-")) svg.append("<path fill=\"#8d508e\" d=\"M").append(x-4).append(' ').append(z+3)
                .append(" l4 -7 l4 7z\"/>\n");
        }
        label(svg,0,-153,"Лобби");
        label(svg,0,-126,"Ворота");
        label(svg,0,9,"Ёлка");
        label(svg,43,0,"Рынок");
        label(svg,64,-47,"Мафия");
        label(svg,-57,49,"Бункер");
        label(svg,0,111,"Финал");
        label(svg,123,112,"Рейд");
        for (var sector : VillageMap.SECTORS) label(svg,sector.hub().x(),sector.hub().z(),
            sector.label().split(" ")[0]);
        svg.append("""
            </g>
            <g fill="#e8f1f7" font-family="sans-serif" font-size="16">
              <text x="683" y="154" font-size="21" font-weight="bold">Пять секторов</text>
              <text x="683" y="184">Брусничная опушка</text>
              <text x="683" y="209">Сосновый яр</text>
              <text x="683" y="234">Лисья слобода</text>
              <text x="683" y="259">Звёздный бор</text>
              <text x="683" y="284">Колокольный край</text>
              <circle cx="690" cy="339" r="6" fill="#fbce51"/>
              <text x="706" y="344">Лаки-блок · 15 точек</text>
              <path d="M683 378 l7 -13 l7 13z" fill="#be80bb"/>
              <text x="706" y="377">Место базы · 15 слотов</text>
              <path d="M683 406 h15" stroke="#ae9578" stroke-width="4"/>
              <text x="706" y="411">Основные маршруты</text>
              <path d="M683 438 h15" stroke="#64b4df" stroke-width="3" stroke-dasharray="3 2"/>
              <text x="706" y="443">Рейдовая ветка</text>
              <text x="683" y="512">Граница рейда показана сверху.</text>
              <text x="683" y="539">В мире действует сфера R = 43.</text>
              <text x="683" y="607" fill="#b9cedd">Координаты точек — в POINTS.tsv.</text>
            </g></svg>
            """);
        Files.writeString(Path.of("SCHEME.svg"),svg);
    }

    private void label(StringBuilder svg,int x,int z,String text) {
        svg.append("<text x=\"").append(x).append("\" y=\"").append(z+2).append("\" fill=\"#ffffff\" ")
            .append("text-anchor=\"middle\" font-size=\"7\" font-weight=\"bold\" stroke=\"#354958\" stroke-width=\"2\" paint-order=\"stroke\">")
            .append(text).append("</text>\n");
    }
}


