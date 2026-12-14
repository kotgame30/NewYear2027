package snowcheck;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
@Mod("snowcheck")
public class Check {
    public Check(){NeoForge.EVENT_BUS.addListener(this::check);}
    void check(ServerStartedEvent e){
        var level=e.getServer().overworld();
        var border=level.getWorldBorder();
        int cx=(int)border.getCenterX(),cz=(int)border.getCenterZ();
        System.out.println("CHECK center "+cx+" "+cz+" size="+border.getSize());
        var counts=new TreeMap<String,Integer>();int bad=0,inside=0,outside=0;
        var source=level.getChunkSource().getGenerator().getBiomeSource();
        for(var h:source.possibleBiomes()){
            var b=h.value();
            System.out.println("SOURCE "+h.unwrapKey().get().location()+" "+b.getBaseTemperature()+" precipitation="+b.hasPrecipitation());
        }
        for(int dx=-1156;dx<=1156;dx+=4)for(int dz=-1156;dz<=1156;dz+=4){
            int x=cx+dx,z=cz+dz;
            var holder=level.getUncachedNoiseBiome(x>>2,16,z>>2);
            var b=holder.value();String id=holder.unwrapKey().get().location().toString();
            counts.merge(id,1,Integer::sum);
            if(Math.max(Math.abs(dx),Math.abs(dz))<=850)inside++;else outside++;
            for(int y:new int[]{-64,64,128,256,319}){
                if(b.getPrecipitationAt(new BlockPos(x,y,z))!=Biome.Precipitation.SNOW){bad++;break;}
            }
        }
        System.out.println("CHECK inside="+inside+" outer="+outside+" bad="+bad+" "+counts);
        if(bad==0 && counts.keySet().containsAll(List.of("windswept:snowy_chestnut_forest","windswept:snowy_pine_barrens","minecraft:snowy_taiga","minecraft:snowy_plains")))System.out.println("CLIMATE PASS");
    }
}
