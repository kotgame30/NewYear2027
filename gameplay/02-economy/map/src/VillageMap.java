package map;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;

import static org.bukkit.Material.*;

final class VillageMap {
    static final int LOW = -202;
    static final int HIGH = 202;
    static final int SIZE = HIGH - LOW + 1;
    record Pos(int x, int z) {}
    record Pad(String id, Pos center, int rx, int rz, Material surface) {}
    record Road(boolean required, int radius, List<Pos> nodes) {}
    record Spot(String id, String label, Pos at, float yaw, boolean required) {}
    record Sector(String id, String label, Pos hub, List<Pos> lucky, List<Pos> bases) {}

    final World world;
    final int cx;
    final int cz;
    final List<Pad> pads = new ArrayList<>();
    final List<Road> roads = new ArrayList<>();
    final List<Spot> spots = new ArrayList<>();
    final int[] natural = new int[SIZE * SIZE];
    final int[] surface = new int[SIZE * SIZE];
    final boolean[] paved = new boolean[SIZE * SIZE];
    final boolean[] required = new boolean[SIZE * SIZE];
    final Material[] finish = new Material[SIZE * SIZE];
    static final int RAID = 43;
    static final Pos RAID_CENTER = new Pos(123, 112);
    static final List<Sector> SECTORS = List.of(
        new Sector("berry", "Брусничная опушка", new Pos(-123,-104),
            List.of(new Pos(-176,-98), new Pos(-124,-77), new Pos(-88,-103)),
            List.of(new Pos(-158,-133), new Pos(-128,-155), new Pos(-96,-126))),
        new Sector("pine", "Сосновый яр", new Pos(126,-103),
            List.of(new Pos(170,-98), new Pos(89,-96), new Pos(132,-72)),
            List.of(new Pos(94,-139), new Pos(135,-150), new Pos(163,-124))),
        new Sector("fox", "Лисья слобода", new Pos(-151,0),
            List.of(new Pos(-128,-28), new Pos(-114,14), new Pos(-167,-20)),
            List.of(new Pos(-177,-44), new Pos(-179,14), new Pos(-158,43))),
        new Sector("star", "Звёздный бор", new Pos(-119,112),
            List.of(new Pos(-171,97), new Pos(-127,84), new Pos(-81,110)),
            List.of(new Pos(-151,133), new Pos(-139,156), new Pos(-95,139))),
        new Sector("bell", "Колокольный край", new Pos(174,118),
            List.of(new Pos(178,72), new Pos(180,141), new Pos(140,179)),
            List.of(new Pos(100,122), new Pos(130,137), new Pos(146,92)))
    );

    VillageMap(World world, int cx, int cz) {
        this.world = world;
        this.cx = cx;
        this.cz = cz;
        layout();
    }

    private void layout() {
        area("lobby", 0,-153,25,17, SPRUCE_PLANKS);
        area("gate", 0,-126,11,7, STONE_BRICKS);
        area("plaza", 0,0,24,24, POLISHED_ANDESITE);
        area("shop", 43,0,15,12, SPRUCE_PLANKS);
        area("mafia", 64,-47,21,17, SPRUCE_PLANKS);
        area("bunker", -57,49,22,17, POLISHED_DEEPSLATE);
        area("stage", 0,111,25,19, SPRUCE_PLANKS);
        area("cache", -52,-32,7,6, MOSSY_COBBLESTONE);
        area("delivery", -34,4,6,5, STONE_BRICKS);
        area("raid", RAID_CENTER.x,RAID_CENTER.z,12,11, COBBLED_DEEPSLATE);
        districtHouse("bakery", -43,-67,10,8, -39,-92);
        districtHouse("weaver", -18,-48,8,7, 0,-51);
        districtHouse("carver", 27,-35,9,7, 28,-61);
        districtHouse("guesthouse", 35,28,10,8, 24,19);
        districtHouse("smith", 73,27,9,7, 74,0);
        districtHouse("watch", -34,86,8,7, -47,119);
        districtHouse("post", 39,77,9,7, 0,77);
        spot("spawn", "Спавн и регистрация", 0,-159,0,true);
        spot("lobby", "Лобби", 0,-151,0,true);
        spot("gate", "Якорь дисплея ворот", 0,-126,0,true);
        spot("gate-setup", "Позиция команды setgate", 0,-130,0,true);
        spot("plaza", "Площадь у ёлки", 0,-12,0,true);
        spot("shop", "Обмен монет", 43,3,180,true);
        spot("mafia", "Зал «Мафии»", 64,-47,0,true);
        spot("bunker", "Убежище «Бункер»", -57,49,0,true);
        spot("stage", "Финальная сцена", 0,110,0,true);
        spot("cache", "Тайник осколка", -52,-32,180,true);
        spot("delivery", "Пункт сдачи осколка", -34,4,180,true);
        spot("raid", "Центр рейда", RAID_CENTER.x,RAID_CENTER.z,0,false);
        street(true, 3, 0,-170, 0,-24);
        street(true, 3, 0,18, 0,130);
        street(true, 2, -143,-18, -115,-18, -80,-1, -24,-1);
        street(true, 2, -151,0, -151,-15, -143,-18);
        street(true, 2, 20,0, 81,0, 119,20, 167,20, 174,72, 174,141, 168,166, 140,179, 52,179, 0,146, 0,126);
        street(true, 2, -123,-104, -85,-104, -39,-92, 0,-92, 38,-92, 89,-102, 126,-103, 167,-99, 174,-61, 174,20);
        street(true, 2, -124,-104, -141,-69, -165,-31, -151,0, -168,62, -171,97, -119,112, -81,110, -47,124, -22,121, 0,121);
        street(true, 2, -119,112, -113,70, -83,59, -57,66, -57,53);
        street(true, 2, -45,54, -10,46, 0,46);
        street(true, 2, 4,-62, 35,-64, 64,-64, 64,-47);
        street(true, 2, 64,-31, 64,-12, 72,0);
        street(true, 1, -77,0, -61,-16, -52,-22, -52,-32);
        street(true, 1, -40,-1, -34,4);
        street(false, 2, 174,118, 157,112, 123,112);
        street(false, 2, 140,179, 128,154, 123,131, 123,112);

        for (Sector sector : SECTORS) {
            Pos hub = sector.hub;
            area(sector.id, hub.x,hub.z,8,6, STONE_BRICKS);
            spot("sector-" + sector.id, sector.label, hub.x,hub.z,0,true);
            for (int i = 0; i < 3; i++) {
                Pos luckyPoint = sector.lucky.get(i);
                String luckyId = sector.id + "-" + (i + 1);
                area("lucky-" + luckyId, luckyPoint.x,luckyPoint.z,4,4, ANDESITE);
                spot("lucky-" + luckyId, "Лаки-блок · " + sector.label, luckyPoint.x,luckyPoint.z,0,true);
                street(true, 1, hub.x,hub.z, luckyPoint.x,luckyPoint.z);
                Pos base = sector.bases.get(i);
                String baseId = sector.id + "-" + (i + 1);
                area("base-" + baseId, base.x,base.z,8,7, SPRUCE_PLANKS);
                spot("base-" + baseId, "Место базы · " + sector.label, base.x,base.z,180,!sector.id.equals("bell"));
                Pos approach = sector.id.equals("bell") ? RAID_CENTER : hub;
                street(!sector.id.equals("bell"), 1, approach.x,approach.z, base.x,base.z+6, base.x,base.z);
            }
        }
    }

    private void area(String id, int x, int z, int rx, int rz, Material surface) {
        pads.add(new Pad(id, new Pos(x,z), rx,rz,surface));
    }

    private void districtHouse(String id, int x, int z, int rx, int rz, int roadX, int roadZ) {
        area("house-" + id,x,z,rx,rz,STONE_BRICKS);
        street(true,1,roadX,roadZ,x,z+rz,x,z);
    }

    private void spot(String id, String label, int x, int z, float yaw, boolean main) {
        spots.add(new Spot(id,label,new Pos(x,z),yaw,main));
    }

    private void street(boolean main, int radius, int... coords) {
        List<Pos> nodes = new ArrayList<>();
        for (int i = 0; i < coords.length; i += 2) nodes.add(new Pos(coords[i],coords[i+1]));
        roads.add(new Road(main, radius, nodes));
    }

    int index(int x, int z) { return (z - LOW) * SIZE + x - LOW; }
    int x(int i) { return i % SIZE + LOW; }
    int z(int i) { return i / SIZE + LOW; }
    boolean inside(int x, int z) { return x >= LOW && x <= HIGH && z >= LOW && z <= HIGH; }
    int floor(Pos at) { return surface[index(at.x,at.z)]; }
    Block block(int x, int y, int z) { return world.getBlockAt(cx+x,y,cz+z); }
    Location location(Spot spot) {
        Pos p = spot.at;
        return new Location(world,cx+p.x+0.5,floor(p)+1,cz+p.z+0.5,spot.yaw,0);
    }
    Spot spot(String id) { return spots.stream().filter(s -> s.id.equals(id)).findFirst().orElseThrow(); }
    Pad pad(String id) { return pads.stream().filter(p -> p.id.equals(id)).findFirst().orElseThrow(); }

    int ground(int x, int z) {
        int high = world.getHighestBlockYAt(cx+x,cz+z,HeightMap.MOTION_BLOCKING_NO_LEAVES);
        for (int y = high; y >= world.getMinHeight(); y--) {
            Material m = block(x,y,z).getType();
            if (m == WATER || m == ICE || (m.isSolid() && !Tag.LOGS.isTagged(m)
                && !Tag.LEAVES.isTagged(m) && m != SNOW && m != POWDER_SNOW && m != PACKED_ICE)) return y;
        }
        throw new IllegalStateException("No solid ground");
    }

    void drawRoadMask() {
        for (Road r : roads) {
            for (int i = 1; i < r.nodes.size(); i++) {
                Pos a = r.nodes.get(i-1), b = r.nodes.get(i);
                int steps = Math.max(Math.abs(a.x-b.x), Math.abs(a.z-b.z));
                for (int j = 0; j <= steps; j++) {
                    int x = a.x + Math.round((float)(b.x-a.x)*j/steps);
                    int z = a.z + Math.round((float)(b.z-a.z)*j/steps);
                    for (int u = -r.radius; u <= r.radius; u++) {
                        for (int v = -r.radius; v <= r.radius; v++) {
                            int id = index(x+u,z+v);
                            paved[id] = true;
                            required[id] |= r.required;
                        }
                    }
                }
            }
        }
        for (Pad p : pads) {
            boolean main = !p.id.equals("raid") && !p.id.startsWith("base-bell");
            for (int x = p.center.x-p.rx; x <= p.center.x+p.rx; x++) {
                for (int z = p.center.z-p.rz; z <= p.center.z+p.rz; z++) {
                    int i = index(x,z);
                    if (finish[i] != null) throw new IllegalStateException("Overlapping pads: " + p.id + " @" + x + "," + z);
                    finish[i] = p.surface;
                    paved[i] = true;
                    required[i] |= main;
                }
            }
        }
    }

    void buildGround() {
        drawRoadMask();
        Arrays.fill(natural, Integer.MIN_VALUE);
        for (int i = 0; i < paved.length; i++) {
            if (paved[i]) natural[i] = ground(x(i), z(i));
        }
        int[] fixed = new int[paved.length];
        Arrays.fill(fixed, Integer.MAX_VALUE);
        int[] heights = padHeights();
        for (int padId = 0; padId < pads.size(); padId++) {
            Pad p = pads.get(padId);
            Pos c = p.center;
            for (int x = c.x-p.rx; x <= c.x+p.rx; x++) {
                for (int z = c.z-p.rz; z <= c.z+p.rz; z++) fixed[index(x,z)] = heights[padId];
            }
        }
        // The two envelopes constrain every connected road to one-block steps at the pads.
        int[] ceiling = envelope(fixed);
        int[] inverted = Arrays.stream(fixed).map(y -> y == Integer.MAX_VALUE ? y : -y).toArray();
        int[] lower = envelope(inverted);
        int[] desired = new int[paved.length];
        Arrays.fill(desired, Integer.MAX_VALUE);
        for (int i = 0; i < paved.length; i++) {
            if (!paved[i]) continue;
            if (-lower[i] > ceiling[i]) throw new IllegalStateException("Pads grade conflict @" + x(i) + "," + z(i));
            desired[i] = Math.clamp(Math.max(64,natural[i]), -lower[i], ceiling[i]);
        }
        int[] grade = envelope(desired);
        System.arraycopy(grade,0,surface,0,grade.length);
        for (int i = 0; i < paved.length; i++) {
            if (!paved[i]) continue;
            int x = x(i), z = z(i), y = surface[i];
            int oldTop = world.getHighestBlockYAt(cx+x,cz+z,HeightMap.MOTION_BLOCKING);
            for (int j = y+1; j <= Math.max(y+5,oldTop); j++) set(x,j,z,AIR);
            for (int j = Math.min(natural[i]+1,y-2); j < y; j++) set(x,j,z,STONE_BRICKS);
            Material material = finish[i];
            if (material == null) material = Math.floorMod(x*31+z*13,7) == 0 ? GRAVEL : ANDESITE;
            set(x,y,z,material);
        }
    }

    private int[] padHeights() {
        int[] low = pads.stream().mapToInt(p -> Math.max(65,ground(p.center.x,p.center.z))).toArray();
        int[] high = low.clone();
        // Adjacent terraces meet halfway when their natural levels are too far apart.
        for (int pass = 0; pass < pads.size(); pass++) {
            boolean changed = false;
            for (int i = 0; i < pads.size(); i++) for (int j = i+1; j < pads.size(); j++) {
                Pad a = pads.get(i), b = pads.get(j);
                int gap = Math.max(0,Math.abs(a.center.x-b.center.x)-a.rx-b.rx)
                    + Math.max(0,Math.abs(a.center.z-b.center.z)-a.rz-b.rz);
                int li = Math.min(low[i],low[j]+gap), lj = Math.min(low[j],low[i]+gap);
                int hi = Math.max(high[i],high[j]-gap), hj = Math.max(high[j],high[i]-gap);
                changed |= li!=low[i] || lj!=low[j] || hi!=high[i] || hj!=high[j];
                low[i]=li; low[j]=lj; high[i]=hi; high[j]=hj;
            }
            if (!changed) break;
        }
        for (int i = 0; i < low.length; i++) low[i] = (low[i]+high[i])/2;
        return low;
    }

    private record Height(int index, int y) {}
    private int[] envelope(int[] seeds) {
        int[] result = seeds.clone();
        PriorityQueue<Height> queue = new PriorityQueue<>(Comparator.comparingInt(Height::y));
        for (int i = 0; i < seeds.length; i++) if (seeds[i] != Integer.MAX_VALUE) queue.add(new Height(i,seeds[i]));
        while (!queue.isEmpty()) {
            Height n = queue.remove();
            if (n.y != result[n.index]) continue;
            for (int[] d : DIRECTIONS) {
                int x = x(n.index)+d[0], z = z(n.index)+d[1];
                if (!inside(x,z)) continue;
                int next = index(x,z);
                if (paved[next] && result[next] > n.y+1) {
                    result[next] = n.y+1;
                    queue.add(new Height(next,n.y+1));
                }
            }
        }
        return result;
    }

    static final int[][] DIRECTIONS = {{1,0},{-1,0},{0,1},{0,-1}};

    void set(int x, int y, int z, Material m) { block(x,y,z).setType(m,false); }

    void fill(int x1,int y1,int z1,int x2,int y2,int z2,Material m) {
        for (int x = x1; x <= x2; x++)
            for (int z = z1; z <= z2; z++)
                for (int y = y1; y <= y2; y++) set(x,y,z,m);
    }
}
