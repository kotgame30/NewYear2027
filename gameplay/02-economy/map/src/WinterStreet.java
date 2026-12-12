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

    private void districts() {
        Material[] crests={RED_WOOL,EMERALD_BLOCK,PACKED_ICE,AMETHYST_BLOCK,GOLD_BLOCK};
        String[] names={"Ягодный маяк","Еловая башня","Ледяная арка","Полярная звезда","Звонница"};
        String[] exits={"Юг · Лисья","Юг · восток","Юг · Звёздный","Север · Лисья","Юг · сцена"};
        int n=0;
        for(var sector:VillageMap.SECTORS) {
            int x=sector.hub().x(), z=sector.hub().z(), y=floor(x,z);
            for(int i=-5;i<=5;i++) for(int j=-4;j<=4;j++)
                put(x+i,y+4,z+j,i%3==0 ? SNOW_BLOCK : n==2 ? PACKED_ICE : CYAN_TERRACOTTA);
            for(int h=5;h<=11;h++) {
                int width=switch(n) {
                    case 0 -> h==9 ? 2 : 1;
                    case 1 -> (11-h)/2;
                    case 2 -> h==11 ? 3 : 0;
                    case 3 -> h==8 ? 3 : 0;
                    default -> h<8 ? 2 : 1;
                };
                for(int i=-width;i<=width;i++) {
                    if(n==2 && h<11) {
                        put(x-3,y+h,z,PACKED_ICE);
                        put(x+3,y+h,z,PACKED_ICE);
                    } else put(x+i,y+h,z,i==0 && h%2==0 ? SEA_LANTERN : crests[n]);
                }
            }
            put(x,y+12,z,SEA_LANTERN);
            sign(x+2,z-1,names[n],"Кольцевая тропа",exits[n],"К центру · ель");
            for(var p:sector.lucky()) {
                int a=p.x(), b=p.z(), base=floor(a,b);
                if(a==-128 && b==-28) continue;
                for(int i=-3;i<=3;i++) {
                    put(a+i,base+5,b,i%2==0 ? SNOW_BLOCK : crests[n]);
                    if(Math.abs(i)==3) put(a+i,base+4,b-2,SEA_LANTERN);
                }
                sign(a+2,b+1,names[n],"ЛАКИ","ПКМ · открыть");
            }
            for(var p:sector.bases()) {
                int a=p.x(), b=p.z(), base=floor(a,b);
                for(int i=-2;i<=2;i++) put(a+i,base,b-3,i==0 ? crests[n] : POLISHED_DEEPSLATE);
                for(int side:new int[]{-1,1}) put(a+side*2,base,b+2,OCHRE_FROGLIGHT);
            }
            n++;
        }
    }

    private void arenas() {
        for(int x=-23;x<=23;x++) for(int z=93;z<=115;z++) {
            boolean stripe=Math.abs(x)==23 || z==93 || z==115 || x==0;
            Material color=x<0 ? LIGHT_BLUE_CONCRETE : RED_CONCRETE;
            if(x==0 || Math.abs(x)==20 && z%4==0) color=SEA_LANTERN;
            put(x,71,z,stripe ? color : (x*x+(z-100)*(z-100)<=16 ? LIGHT_BLUE_TERRACOTTA : SNOW_BLOCK));
        }
        for(int side:new int[]{-1,1}) for(int z:new int[]{94,114}) {
            int x=side*24;
            for(int h=1;h<=8;h++) put(x,71+h,z,QUARTZ_PILLAR);
            for(int i=-2;i<=2;i++) put(x,79,z+i,SEA_LANTERN);
        }
        sign(-7,95,"СНЕЖКИ","Лёд · запад","Клюква · восток","Взмах · бросок");
        for(int side:new int[]{-1,1}) {
            for(int i=-17;i<=17;i++) {
                if(Math.abs(i)<3) continue;
                for(int h=1;h<=5;h++) {
                    put(-57+i,75+h,49+14*side,h==4 && i%4==0 ? OCHRE_FROGLIGHT :
                        Math.abs(i)==3 ? IRON_BLOCK : h==2 ? GRAY_CONCRETE : LIGHT_GRAY_CONCRETE);
                    put(64+i,77+h,-47+14*side,i%4==0 ? DARK_OAK_LOG : h==4 ? RED_WOOL : DARK_OAK_PLANKS);
                }
            }
            for(int i=-2;i<=2;i++) {
                put(-57+i,80,49+14*side,i%2==0 ? YELLOW_CONCRETE : BLACK_CONCRETE);
                put(-57+i,81,49+14*side,IRON_BLOCK);
            }
            for(int i=-10;i<=10;i++) put(-57+i,75,49+side*7,i%5==0 ? OCHRE_FROGLIGHT : GRAY_CONCRETE);
            for(int i=-7;i<=7;i++) put(64+i,77,-47+side*6,RED_TERRACOTTA);
            for(int x:new int[]{52,76}) for(int z:new int[]{-54,-40}) put(x,81,z,SOUL_LANTERN);
        }
        sign(-52,65,"БУНКЕР","Шлюз открыт","Карточки · ПКМ");
        sign(67,-31,"ЗАЛ МАФИИ","Личная роль","Голос · в меню");
    }

    private void border() {
        int flags=0;
        for(int x=80;x<=166;x++) for(int z=69;z<=155;z++) {
            int i=map.index(x,z);
            int y=map.paved[i] ? map.surface[i] : map.ground(x,z);
            if(map.block(x,y,z).getType()!=BLUE_CONCRETE) continue;
            if((x+z)%4==0) put(x,y,z,SEA_LANTERN);
            if(map.paved[i] || Math.floorMod(x*11+z*7,19)!=0) continue;
            if(!map.block(x,y+1,z).getType().isAir()) continue;
            for(int h=1;h<=6;h++) put(x,y+h,z,DARK_OAK_FENCE);
            for(int j=1;j<=3;j++) {
                put(x+j,y+6,z,RED_WOOL);
                put(x+j,y+5,z,j==2 ? WHITE_WOOL : RED_WOOL);
            }
            flags++;
        }
        if(flags<4) throw new IllegalStateException("Flags: "+flags);
        Bukkit.getLogger().info("MAP PASS border flags="+flags);
        sign(126,115,"РЕЙДОВЫЙ ДВОР","PvP по сигналу","Синяя граница","Выход · восток");
    }

    void build() throws Exception {
        if(map.world.getSeed()!=20270101L || map.cx!=1680 || map.cz!=-1576) throw new IllegalStateException();
        for(int x=170;x<=171;x++) for(int z=19;z<=21;z++) put(x,64,z,SPRUCE_PLANKS);
        districts();
        arenas();
        border();
        for(int x:new int[]{33,43,53}) for(int z:new int[]{-5,8}) {
            for(int i=-3;i<=3;i++) put(x+i,79,z,i%3==0 ? SHROOMLIGHT : STRIPPED_SPRUCE_WOOD);
            for(int i:new int[]{-2,2}) put(x+i,78,z, OCHRE_FROGLIGHT);
        }
        Files.write(Path.of("changes.tsv"),changes);
        Bukkit.getLogger().info("MAP PATCH recorded "+(changes.size()-1)+" changes");
    }
}

