package map;

import java.nio.file.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.Rotatable;
import org.bukkit.block.sign.Side;
import net.kyori.adventure.text.Component;
import static org.bukkit.Material.*;

final class WinterStreet {
    private final VillageMap map;
    private final List<String> changes=new ArrayList<>(List.of("x\ty\tz\tbefore\tafter"));
    WinterStreet(VillageMap map) { this.map=map; }

    private void put(int x,int y,int z,Material material) {
        Block block=map.block(x,y,z);
        if (block.getType()==material) return;
        changes.add(block.getX()+"\t"+y+"\t"+block.getZ()+"\t"+block.getType()+"\t"+material);
        block.setType(material,false);
    }

    private int floor(int x,int z) { return map.floor(new VillageMap.Pos(x,z)); }

    private void sign(int x,int z,String... lines) {
        int y=floor(x,z)+1;
        put(x,y,z,SPRUCE_SIGN);
        Block b=map.block(x,y,z);
        Rotatable data=(Rotatable)b.getBlockData();
        data.setRotation(BlockFace.NORTH);
        b.setBlockData(data,false);
        Sign sign=(Sign)b.getState();
        for (Side side:Side.values()) {
            var face=sign.getSide(side);
            face.setColor(DyeColor.WHITE);
            face.setGlowingText(true);
            for (int i=0;i<4;i++) face.line(i,Component.text(i<lines.length ? lines[i] : ""));
        }
        sign.setWaxed(true);
        sign.update(true,false);
    }

    private void awning(int cx,int y,int z,int radius) {
        for(int x=-radius;x<=radius;x++) {
            for(int dz=-2;dz<=2;dz++)
                put(cx+x,y+5-Math.abs(x)/2,z+dz,x%3==0 ? WHITE_WOOL : RED_WOOL);
            put(cx+x,y+6-Math.abs(x)/2,z,SNOW_BLOCK);
        }
        for(int side:new int[]{-1,1}) {
            int x=cx+side*radius;
            for(int h=1;h<=3;h++) put(x,y+h,z+2,STRIPPED_SPRUCE_LOG);
            put(x,y+3,z-2,SHROOMLIGHT);
            put(x,y+2,z-2,RED_WOOL);
        }
    }

    void build() throws Exception {
        if(map.world.getSeed()!=20270101L || map.cx!=1680 || map.cz!=-1576) throw new IllegalStateException();
        awning(0,69,-151,3);
        sign(-5,-158,"ЗИМНИЙ ГОРОД","Распорядитель","под навесом","ПКМ · Готов");
        sign(5,-158,"ПЕРВАЯ ДОРОГА","Прямо к арке","За ней — ель","и рынок");
        sign(-5,-130,"ВОРОТА","Жди колокола","Дальше прямо","к большой ели");
        for(int side:new int[]{-1,1}) {
            for(int x=3;x<=9;x++) {
                put(side*x,74,-129,x%2==0 ? RED_WOOL : DARK_OAK_PLANKS);
                put(side*x,75,-129,SNOW_BLOCK);
            }
            put(side*7,72,-129,SHROOMLIGHT);
            put(side*7,73,-129,GOLD_BLOCK);
            for(int z=-119;z<=-19;z+=10) {
                int x=side*3, y=Math.max(floor(x,z),floor(side*2,z));
                for(int h=floor(x,z)+1;h<=y+4;h++) put(x,h,z,h==floor(x,z)+1 ? STONE_BRICKS : STRIPPED_SPRUCE_LOG);
                put(x,y+5,z,SNOW_BLOCK);
                put(side*2,y+4,z,SPRUCE_PLANKS);
                put(side*2,y+3,z,SHROOMLIGHT);
                put(side*2,y+5,z,RED_WOOL);
            }
        }
        for(int z=-158;z<=-12;z++) {
            if(Math.abs(z+126)<=3) continue;
            for(int x:new int[]{-1,1}) {
                int y=floor(x,z);
                if(map.block(x,y,z).getType().isSolid())
                    put(x,y,z,z%6==0 ? OCHRE_FROGLIGHT : STRIPPED_SPRUCE_WOOD);
            }
        }
        for(int y=76;y<=92;y++) for(int x=-7;x<=7;x++) for(int z=-7;z<=7;z++) {
            Material old=map.block(x,y,z).getType();
            if(old==SPRUCE_LEAVES || old==SPRUCE_LOG || old.isAir() || old==SNOW) continue;
            if(old==GLOWSTONE || old.name().endsWith("CONCRETE") || old.name().endsWith("WOOL"))
                put(x,y,z,(x+z+y)%3==0 ? RED_WOOL : SHROOMLIGHT);
        }
        for(int y:new int[]{77,80,83,86,89}) {
            int r=Math.min(7,(93-y)/2);
            for(int i=-r;i<=r;i++) for(int side:new int[]{-1,1}) {
                int z=side*(r+1-Math.abs(i));
                put(i,y+(Math.abs(i)%3==0 ? 1 : 0),z,i%2==0 ? OCHRE_FROGLIGHT : GOLD_BLOCK);
            }
        }
        awning(12,71,9,3);
        for(int cx:new int[]{33,43,53}) for(int x=-3;x<=3;x++)
            for(int z=-8;z<=10;z++) if(z<=-2 || z>=6)
                put(cx+x,78,z,x%3==0 ? WHITE_WOOL : RED_WOOL);
        sign(7,-10,"РЫНОК","Обойди ель","с востока","Лавка · ПКМ");
        sign(-9,-12,"ЛИСЬЯ СЛОБОДА","На запад","Лаки 3.1","Под навесом");
        sign(15,5,"ЛАВКА","Торговец · ПКМ","Обмен монет","дальше на восток");
        for(int x=-131;x<=-125;x++) for(int z=-31;z<=-25;z++)
            if(map.block(x,75,z).getType().name().endsWith("WOOL"))
                put(x,75,z,x%2==0 ? RED_WOOL : WHITE_WOOL);
        sign(-126,-27,"ЛАКИ 3.1","Обычный","Монеты","ПКМ · открыть");
        Files.write(Path.of("changes.tsv"),changes);
        Bukkit.getLogger().info("MAP PATCH recorded "+(changes.size()-1)+" changes");
    }
}
