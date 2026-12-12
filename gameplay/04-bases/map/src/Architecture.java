package map;

import java.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.data.Rotatable;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.block.data.type.Lantern;

import static org.bukkit.Material.*;

final class Architecture {
    private final VillageMap map;
    private final Random random;
    private static final Material[] ACCENTS = {RED_WOOL, LIGHT_BLUE_WOOL, ORANGE_WOOL, PURPLE_WOOL, YELLOW_WOOL};
    private static final Material[] TENTS = {RED_CARPET, LIGHT_BLUE_CARPET, ORANGE_CARPET, PURPLE_CARPET, YELLOW_CARPET};
    private final Leaves needles = (Leaves) SPRUCE_LEAVES.createBlockData();
    private final List<VillageMap.Pos> lamps = new ArrayList<>();

    Architecture(VillageMap map) {
        this.map = map;
        this.random = new Random(map.world.getSeed() ^ ((long) map.cx << 32) ^ map.cz);
        needles.setPersistent(true);
    }

    void build() {
        lobby();
        gate();
        plaza();
        market();
        socialHalls();
        stage();
        quest();
        sectors();
        district();
        raid();
        wayfinding();
        roadLights();
        forest();
    }

    private void lobby() {
        int y = map.floor(new VillageMap.Pos(0,-153));
        fill(-23,y,-166,23,y,-140,STRIPPED_SPRUCE_WOOD);
        fill(-22,y,-165,22,y,-141,SPRUCE_PLANKS);
        fill(-3,y,-169,3,y,-138,POLISHED_ANDESITE);
        lodge(-13,y,-153,7,9,STRIPPED_SPRUCE_LOG,DARK_OAK_PLANKS,RED_WOOL);
        lodge(13,y,-153,7,9,STRIPPED_SPRUCE_LOG,DARK_OAK_PLANKS,LIGHT_BLUE_WOOL);
        sign(-5,y+1,-158,"ЛОББИ","/ny join","К воротам ↓");
        sign(5,y+1,-158,"ФЕСТИВАЛЬ","/ny play","/ny score");
        sign(-5,y+1,-147,"СЛЕВА","Пункт сбора","По тропе ↓");
        sign(5,y+1,-147,"НА ПЛОЩАДЬ","Ёлка · рынок","Пять секторов");
        for (int x : new int[]{-21,-6,6,21}) {
            lamp(x,y,-166);
            lamp(x,y,-141);
        }
        for (int x : new int[]{-4,4}) {
            for (int z : new int[]{-166,-143}) {
                spruce(x,y,z,6,false);
            }
        }
    }

    private void gate() {
        int y = map.floor(map.spot("gate").at());
        int z = -126;
        for (int x : new int[]{-2,2}) {
            fill(x,y+1,z-1,x,y+5,z+1,STONE_BRICKS);
            put(x,y+2,z-2,STONE_BRICKS);
            put(x,y+3,z-2,LANTERN);
        }
        fill(-2,y+5,z-1,2,y+5,z+1,STRIPPED_SPRUCE_LOG);
        fill(-3,y+6,z-1,3,y+6,z+1,DARK_OAK_PLANKS);
        fill(-4,y+7,z-2,4,y+7,z+2,SPRUCE_PLANKS);
        fill(-2,y+8,z-1,2,y+8,z+1,SNOW_BLOCK);
        put(0,y+9,z,GOLD_BLOCK);
        for (int x : new int[]{-7,7}) {
            fill(x-1,y+1,z-2,x+1,y+4,z+2,MOSSY_STONE_BRICKS);
            fill(x-2,y+5,z-3,x+2,y+5,z+3,DARK_OAK_PLANKS);
            fill(x-1,y+6,z-2,x+1,y+6,z+2,SNOW_BLOCK);
            lamp(x,y,z+4);
        }
        fill(-5,y+1,z,-3,y+1,z,SPRUCE_FENCE);
        fill(3,y+1,z,5,y+1,z,SPRUCE_FENCE);
        sign(-5,y+1,z-4,"ЗИМНИЕ ВОРОТА","Слушай колокол");
    }

    private void plaza() {
        int y = map.floor(new VillageMap.Pos(0,0));
        for (int x = -24; x <= 24; x++) {
            for (int z = -24; z <= 24; z++) {
                int d = x*x+z*z;
                if (d >= 18*18 && d <= 20*20) put(x,y,z,STONE_BRICKS);
                if (x==0 || z==0) put(x,y,z,POLISHED_DIORITE);
            }
        }
        fill(-6,y, -6,6,y,6,STONE_BRICKS);
        fill(-4,y+1,-4,4,y+1,4,SPRUCE_PLANKS);
        spruce(0,y+1,0,21,true);
        for (int x : new int[]{-14,14}) for (int z : new int[]{-14,14}) {
            lamp(x,y,z);
            stairs(x+1,y+1,z,BlockFace.SOUTH);
            stairs(x+2,y+1,z,BlockFace.SOUTH);
        }
        for (int x : new int[]{-5,5}) for (int z : new int[]{-6,6}) {
            put(x,y+1,z,x < 0 ? RED_WOOL : LIGHT_BLUE_WOOL);
            put(x,y+2,z,GOLD_BLOCK);
        }
        sign(-7,y+1,-10,"РЫНОК →","← СДАЧА","СЦЕНА ↓");
        sign(7,y+1,-10,"ЛОББИ ↑","ПЛОЩАДЬ","ТАЙНИК: ищи!");
    }

    private void market() {
        int y = map.floor(new VillageMap.Pos(43,0));
        fill(30,y,-10,56,y,10,STRIPPED_SPRUCE_WOOD);
        fill(33,y,-8,53,y,9,SPRUCE_PLANKS);
        for (int i = 0; i < 3; i++) {
            int x = 33+i*10;
            fill(x-3,y+1,-8,x+3,y+1,-8,BARREL);
            canopy(x,y,-5,3,3,ACCENTS[i]);
            fill(x-3,y+1,8,x+3,y+1,8,SPRUCE_TRAPDOOR);
            canopy(x,y,8,3,2,ACCENTS[(i+2)%5]);
        }
        put(43,y,3,GOLD_BLOCK);
        sign(43,y+1,5,"ОБМЕН","3 монеты","за 1 очко","/ny play");
        for (int x : new int[]{29,57}) for (int z : new int[]{-10,10}) lamp(x,y,z);
    }

    private void quest() {
        int y = map.floor(map.spot("cache").at());
        int x = -52, z = -32;
        fill(x-5,y+1,z-4,x+5,y+3,z-4,MOSSY_COBBLESTONE);
        fill(x-5,y+1,z-4,x-5,y+3,z+2,MOSSY_STONE_BRICKS);
        fill(x+5,y+1,z-4,x+5,y+3,z+2,MOSSY_STONE_BRICKS);
        fill(x-5,y+4,z-4,x+5,y+4,z+2,SPRUCE_PLANKS);
        fill(x-4,y+5,z-3,x+4,y+5,z+1,SNOW_BLOCK);
        put(x,y,z,AMETHYST_BLOCK);
        put(x-2,y+1,z-2,BARREL);
        put(x+3,y+1,z-2,LANTERN);
        sign(x-2,y+1,z,"ТАЙНИК","/ny claim");
        y = map.floor(map.spot("delivery").at());
        canopy(-34,y,4,4,3,AMETHYST_BLOCK);
        put(-34,y,4,AMETHYST_BLOCK);
        sign(-32,y+1,5,"ПРИЁМ ОСКОЛКА","/ny submit");
    }

    private void socialHalls() {
        int y = map.floor(map.spot("mafia").at());
        lodge(64,y,-47,18,14,STRIPPED_SPRUCE_LOG,DARK_OAK_PLANKS,RED_WOOL);
        fill(56,y,-55,72,y,-40,BLACKSTONE);
        for (int i = -7; i <= 7; i += 2) {
            stairs(64+i,y+1,-57,BlockFace.SOUTH);
            stairs(64+i,y+1,-37,BlockFace.NORTH);
        }
        fill(58,y+1,-51,70,y+1,-50,SPRUCE_SLAB);
        fill(58,y+1,-45,70,y+1,-44,SPRUCE_SLAB);
        sign(67,y+1,-31,"ЗАЛ «МАФИИ»","Обсудите роли","/ny vote <ник>");
        sign(61,y+1,-63,"ЗАЛ «МАФИИ»","Вход с галереи");
        for (int x : new int[]{52,76}) for (int z : new int[]{-54,-40}) lamp(x,y,z);

        y = map.floor(map.spot("bunker").at());
        int x = -57, z = 49;
        lodge(x,y,z,19,14,POLISHED_DEEPSLATE,DEEPSLATE_BRICKS,YELLOW_WOOL);
        fill(x-19,y+6,z-14,x-16,y+7,z+14,SNOW_BLOCK);
        fill(x+16,y+6,z-14,x+19,y+7,z+14,SNOW_BLOCK);
        for (int i = -12; i <= 12; i += 3) {
            stairs(x+i,y+1,z+9,BlockFace.NORTH);
            stairs(x+i,y+1,z-9,BlockFace.SOUTH);
        }
        for (int dz : new int[]{-5,5}) {
            fill(x-13,y+1,z+dz,x-9,y+1,z+dz+1,IRON_BLOCK);
            fill(x+9,y+1,z+dz,x+13,y+1,z+dz+1,BARREL);
            put(x-12,y+2,z+dz,RED_CARPET);
            put(x+11,y+2,z+dz,LANTERN);
        }
        sign(x+5,y+1,z+16,"БУНКЕР","Обсудите навыки","/ny vote <ник>");
        sign(x-5,y+1,z-16,"БУНКЕР","Голосование");
    }

    private void stage() {
        int y = map.floor(map.spot("stage").at());
        fill(-21,y,117,21,y+1,127,STRIPPED_SPRUCE_WOOD);
        fill(-20,y+1,118,20,y+1,126,DARK_OAK_PLANKS);
        for (int x = -11; x <= 11; x++) stairs(x,y+1,116,BlockFace.SOUTH);
        fill(-19,y+2,127,19,y+9,127,SPRUCE_PLANKS);
        fill(-15,y+3,126,15,y+8,126,RED_WOOL);
        fill(-1,y+3,125,1,y+8,125,GOLD_BLOCK);
        fill(-4,y+5,125,4,y+6,125,GOLD_BLOCK);
        fill(-21,y+10,124,21,y+10,128,DARK_OAK_PLANKS);
        fill(-19,y+11,125,19,y+11,127,SNOW_BLOCK);
        for (int x : new int[]{-20,-13,13,20}) lamp(x,y+1,118);
        // Two seating banks leave the central aisle free.
        for (int z : new int[]{102,106,110}) {
            for (int x = 6; x <= 17; x++) {
                stairs(-x,y+1,z,BlockFace.SOUTH);
                stairs(x,y+1,z,BlockFace.SOUTH);
            }
        }
        sign(-7,y+1,95,"ФИНАЛ","Места по бокам","Сцена ↓");
    }

    private void sectors() {
        int sectorIndex = 0;
        for (var sector : VillageMap.SECTORS) {
            var h = sector.hub();
            int y = map.floor(h);
            Material accent = ACCENTS[sectorIndex];
            canopy(h.x(),y,h.z(),5,4,accent);
            sign(h.x()+2,y+1,h.z()-1,"СЕКТОР " + (sectorIndex+1),
                switch (sector.id()) {
                    case "berry" -> "Брусничная";
                    case "pine" -> "Сосновый яр";
                    case "fox" -> "Лисья слобода";
                    case "star" -> "Звёздный бор";
                    default -> "Колокольный";
                }, "Метки: 1 · 2 · 3");
            for (int i = 0; i < 3; i++) {
                var p = sector.lucky().get(i);
                int ground = map.floor(p);
                canopy(p.x(),ground,p.z(),3,2,accent);
                put(p.x(),ground,p.z(),GOLD_BLOCK);
                put(p.x()-2,ground+1,p.z()+1,accent);
                put(p.x()+2,ground+1,p.z()-1,LANTERN);
                sign(p.x()+2,ground+1,p.z()+1,"ЛАКИ " + (sectorIndex+1) + "." + (i+1),"/ny play");
                var b = sector.bases().get(i);
                base(b.x(),map.floor(b),b.z(),(i+sectorIndex)%3,accent,TENTS[sectorIndex]);
            }
            sectorIndex++;
        }
    }

    private void base(int x,int y,int z,int variant,Material accent,Material carpet) {
        switch (variant) {
            case 0 -> lodge(x,y,z,6,5,SPRUCE_LOG,DARK_OAK_PLANKS,accent);
            case 1 -> {
                lodge(x,y,z,5,5,STRIPPED_DARK_OAK_LOG,SPRUCE_PLANKS,accent);
                for (int yy = y+6; yy <= y+10; yy++) {
                    for (int a : new int[]{-2,2}) for (int b : new int[]{-2,2}) put(x+a,yy,z+b,SPRUCE_LOG);
                }
                fill(x-3,y+10,z-3,x+3,y+10,z+3,DARK_OAK_PLANKS);
                fill(x-2,y+11,z-2,x+2,y+11,z+2,SNOW_BLOCK);
                put(x,y+12,z,LANTERN);
            }
            default -> {
                lodge(x,y,z,6,5,MOSSY_COBBLESTONE,STONE_BRICKS,accent);
                fill(x-6,y+5,z-4,x+6,y+6,z+4,SNOW_BLOCK);
                fill(x-5,y+7,z-3,x+5,y+7,z+3,SNOW_BLOCK);
                put(x-5,y+1,z+6,LANTERN);
            }
        }
        put(x,y,z,accent);
        fill(x-1,y+1,z-2,x+1,y+1,z-2,carpet);
        put(x-3,y+1,z-2,BARREL);
        put(x+3,y+1,z-2,LANTERN);
    }

    private void district() {
        int i = 0;
        String[] names = {"ПЕКАРНЯ","ТКАЦКАЯ","МАСТЕРСКАЯ","ГОСТЕВОЙ ДОМ","КУЗНЯ","КАРАУЛ","ПОЧТА"};
        for (var pad : map.pads) {
            if (!pad.id().startsWith("house-")) continue;
            var c = pad.center();
            int y = map.floor(c);
            lodge(c.x(),y,c.z(),pad.rx()-2,pad.rz()-2,STRIPPED_SPRUCE_LOG,DARK_OAK_PLANKS,ACCENTS[i%5]);
            sign(c.x()+2,y+1,c.z()+pad.rz()-1,names[i]);
            put(c.x()-4,y+1,c.z()-2,BARREL);
            put(c.x()+4,y+1,c.z()-2,BOOKSHELF);
            i++;
        }
    }

    private void raid() {
        var c = VillageMap.RAID_CENTER;
        int y = map.floor(c);
        for (int x : new int[]{c.x()-10,c.x()+10}) {
            for (int z : new int[]{c.z()-8,c.z()+8}) {
                fill(x-1,y+1,z-1,x+1,y+4,z+1,DEEPSLATE_BRICKS);
                put(x,y+5,z,LANTERN);
            }
        }
        sign(c.x()+3,y+1,c.z()+3,"РЕЙДОВЫЙ ДВОР","PvP по сигналу","Синяя граница");
        for (int x = c.x()-VillageMap.RAID; x <= c.x()+VillageMap.RAID; x++) {
            for (int z = c.z()-VillageMap.RAID; z <= c.z()+VillageMap.RAID; z++) {
                int i = map.index(x,z);
                int ground = map.paved[i] ? map.surface[i] : map.ground(x,z);
                int dx=x-c.x(), dz=z-c.z(), dy=ground-y;
                double d = Math.sqrt(dx*dx+dz*dz+dy*dy);
                if (d < VillageMap.RAID-0.8 || d > VillageMap.RAID+0.8) continue;
                Material existing = map.block(x,ground,z).getType();
                if (existing == WATER) continue;
                put(x,ground,z, Math.floorMod(x+z,9) == 0 ? SEA_LANTERN : BLUE_CONCRETE);
                if (map.block(x,ground+1,z).getType() == SNOW) put(x,ground+1,z,AIR);
            }
        }
        int eastY = map.floor(new VillageMap.Pos(170,117));
        sign(170,eastY+1,117,"← К РЕЙДУ","Только по сигналу");
    }

    private void roadLights() {
        int count = 0;
        for (int z = -177; z <= 181; z += 13) {
            for (int x = -188 + Math.floorMod(z,7); x <= 189; x += 13) {
                int id = map.index(x,z);
                if (!map.paved[id] || map.finish[id] != null) continue;
                for (int[] d : VillageMap.DIRECTIONS) {
                    int xx=x+d[0]*2, zz=z+d[1]*2;
                    if (map.paved[map.index(xx,zz)]) continue;
                    int y = map.ground(xx,zz);
                    if (Math.abs(y-map.surface[id]) > 2 || !space(xx,y,zz)) continue;
                    if (lamps.stream().anyMatch(p -> Math.abs(p.x()-xx)+Math.abs(p.z()-zz) < 11)) continue;
                    lamp(xx,y,zz);
                    count++;
                    break;
                }
            }
        }
        if (count < 12) throw new IllegalStateException("Few road lamps: " + count);
    }

    private void wayfinding() {
        trailSign(-2,-92,"← БРУСНИЧНАЯ","СОСНОВЫЙ ЯР →","ЁЛКА ↓");
        trailSign(-77,1,"← ЛИСЬЯ","ПЛОЩАДЬ →");
        trailSign(-150,-14,"БРУСНИЧНАЯ ↑","ЗВЁЗДНЫЙ БОР ↓");
        trailSign(-83,61,"БУНКЕР →","← ЗВЁЗДНЫЙ БОР");
        trailSign(73,1,"← РЫНОК","МАФИЯ ↑");
        trailSign(169,21,"СОСНОВЫЙ ЯР ↑","КОЛОКОЛЬНЫЙ ↓");
        trailSign(3,78,"ПЛОЩАДЬ ↑","ФИНАЛ ↓");
        trailSign(138,178,"← СЦЕНА","РЕЙД ↑");
    }

    private void trailSign(int x,int z,String... lines) {
        for (int radius=0; radius<=2; radius++) {
            for (int dx=-radius; dx<=radius; dx++) for (int dz=-radius; dz<=radius; dz++) {
                if (Math.abs(dx)+Math.abs(dz)!=radius) continue;
                int xx=x+dx, zz=z+dz;
                int i = map.index(xx,zz);
                if (map.paved[i] && map.required[i] && map.block(xx,map.surface[i]+1,zz).isEmpty()) {
                    sign(xx,map.surface[i]+1,zz,lines);
                    return;
                }
            }
        }
        throw new IllegalStateException("No shoulder for wayfinding sign: " + x + "," + z);
    }

    private void forest() {
        int planted = 0;
        for (int attempt = 0; attempt < 400 && planted < 95; attempt++) {
            int x = random.nextInt(-190,191), z = random.nextInt(-172,186);
            if (Math.hypot(x-VillageMap.RAID_CENTER.x(),z-VillageMap.RAID_CENTER.z()) < VillageMap.RAID+3) continue;
            boolean clear = true;
            for (int dx = -4; dx <= 4 && clear; dx++) for (int dz = -4; dz <= 4; dz++) {
                if (map.paved[map.index(x+dx,z+dz)]) { clear = false; break; }
            }
            if (!clear) continue;
            int y = map.ground(x,z);
            Material top = map.block(x,y,z).getType();
            if (top != GRASS_BLOCK && top != DIRT && top != PODZOL && top != SNOW_BLOCK) continue;
            if (!space(x,y,z)) continue;
            spruce(x,y,z,random.nextInt(7,12),false);
            planted++;
        }
    }

    private boolean space(int x,int y,int z) {
        for (int dy = 1; dy <= 4; dy++) {
            Material type = map.block(x,y+dy,z).getType();
            if (!type.isAir() && type != SNOW && type != SHORT_GRASS && type != FERN) return false;
        }
        return true;
    }

    private void spruce(int x,int y,int z,int height,boolean festive) {
        fill(x,y+1,z,x,y+height,z,SPRUCE_LOG);
        for (int t = festive ? 4 : 3; t <= height; t++) {
            int r = Math.max(0,(height-t)/(festive ? 2 : 3) - (t % 3 == 2 ? 1 : 0));
            if (festive) r = Math.min(7,r);
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (dx == 0 && dz == 0 || Math.abs(dx)+Math.abs(dz) > r+1) continue;
                int hash = Math.floorMod(x+dx*37+z+dz*23+t*17,23);
                if (festive && hash < 4) {
                    put(x+dx,y+t,z+dz,hash == 0 ? GLOWSTONE : ACCENTS[hash-1]);
                } else {
                    map.block(x+dx,y+t,z+dz).setBlockData(needles,false);
                }
            }
        }
        if (festive) {
            fill(x,y+height+1,z,x,y+height+4,z,GOLD_BLOCK);
            fill(x-2,y+height+2,z,x+2,y+height+2,z,GOLD_BLOCK);
            put(x,y+height+2,z,GLOWSTONE);
        }
    }

    private void lodge(int x,int y,int z,int rx,int rz,Material beam,Material roof,Material accent) {
        for (int dx = -rx; dx <= rx; dx++) for (int dz = -rz; dz <= rz; dz++) {
            boolean side = Math.abs(dx)==rx, end = Math.abs(dz)==rz;
            if (!side && !end) continue;
            if (end && Math.abs(dx)<=2) {
                put(x+dx,y+4,z+dz,beam);
                continue;
            }
            boolean post = side && end || Math.floorMod(side ? dz : dx,5)==0;
            put(x+dx,y+1,z+dz,MOSSY_STONE_BRICKS);
            for (int dy = 2; dy <= 4; dy++) {
                Material m = post ? beam : dy == 4 ? accent : dy == 3 ? YELLOW_STAINED_GLASS : SPRUCE_PLANKS;
                put(x+dx,y+dy,z+dz,m);
            }
        }
        int tiers = Math.min(6,rx);
        for (int dx = -rx-1; dx <= rx+1; dx++) {
            int rise = Math.round((float)(rx+1-Math.abs(dx))*tiers/(rx+1));
            int yy = y+5+rise;
            fill(x+dx,yy,z-rz-1,x+dx,yy,z+rz+1,roof);
            if (dx % 3 == 0 || Math.abs(dx) == rx+1) fill(x+dx,yy+1,z-rz-1,x+dx,yy+1,z+rz+1,SNOW);
            if (rise > 0) for (int edge : new int[]{-rz,rz}) fill(x+dx,y+5,z+edge,x+dx,yy-1,z+edge,beam);
        }
        for (int dz : new int[]{-rz+1,rz-1}) {
            fill(x-4,y+5,z+dz,x+4,y+5,z+dz,beam);
            hanging(x-3,y+4,z+dz);
            hanging(x+3,y+4,z+dz);
        }
    }

    private void canopy(int x,int y,int z,int rx,int rz,Material accent) {
        for (int a : new int[]{-rx,rx}) for (int b : new int[]{-rz,rz}) {
            fill(x+a,y+1,z+b,x+a,y+3,z+b,STRIPPED_SPRUCE_LOG);
        }
        for (int a=-rx; a<=rx; a++) fill(x+a,y+4,z-rz,x+a,y+4,z+rz,a%2==0?accent:WHITE_WOOL);
        hanging(x,y+3,z);
    }

    private void lamp(int x,int y,int z) {
        lamps.add(new VillageMap.Pos(x,z));
        put(x,y+1,z,STONE_BRICK_WALL);
        fill(x,y+2,z,x,y+3,z,SPRUCE_FENCE);
        put(x,y+4,z,LANTERN);
    }

    private void hanging(int x,int y,int z) {
        Lantern lantern = (Lantern) LANTERN.createBlockData();
        lantern.setHanging(true);
        map.block(x,y,z).setBlockData(lantern,false);
    }

    private void stairs(int x,int y,int z,BlockFace face) {
        Stairs stair = (Stairs) SPRUCE_STAIRS.createBlockData();
        stair.setFacing(face);
        map.block(x,y,z).setBlockData(stair,false);
    }

    private void sign(int x,int y,int z,String... lines) {
        var block = map.block(x,y,z);
        Rotatable data = (Rotatable) SPRUCE_SIGN.createBlockData();
        data.setRotation(BlockFace.NORTH);
        block.setBlockData(data,false);
        Sign sign = (Sign) block.getState();
        for (Side side : Side.values()) {
            for (int n=0; n<lines.length; n++) sign.getSide(side).line(n,Component.text(lines[n]));
            sign.getSide(side).setGlowingText(true);
        }
        sign.setWaxed(true);
        sign.update(true,false);
    }

    private void put(int x,int y,int z,Material material) { map.set(x,y,z,material); }
    private void fill(int x1,int y1,int z1,int x2,int y2,int z2,Material m) { map.fill(x1,y1,z1,x2,y2,z2,m); }
}
