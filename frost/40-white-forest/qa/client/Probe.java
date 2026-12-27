package fw.forestproof;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;

final class Probe {
    static final IntegerProperty BEAT=(IntegerProperty)of("mount").getStateDefinition().getProperty("beat");
    record Key(BlockPos at,Vec3 center,Set<BlockPos> motion) {}
    static final Map<Long,String> click=new HashMap<>();
    static final Map<String,Key> keys=new LinkedHashMap<>();
    static final Map<String,Vec3> spots=new LinkedHashMap<>();
    static Vec3 shift;
    static List<String> rows(ZipFile jar,String k)throws Exception{
        try(var in=new BufferedReader(new InputStreamReader(jar.getInputStream(jar.getEntry("data/snowroot/"+k))))){
            return in.lines().filter(line->!line.isBlank()).toList();
        }
    }
    static int i(String s){return Integer.parseInt(s);}
    static BlockPos block(int x,int y,int z){return BlockPos.containing(x+shift.x,y==-62?-62:y+shift.y,z+shift.z);}
    static BlockPos xyz(String[] r,int v){return block(i(r[v]),i(r[v+1]),i(r[v+2]));}
    static Vec3 at(double x,double y,double z){return shift.add(x,y,z);}
    static Vec3 at(String[] r,int v){return at(Double.parseDouble(r[v]),Double.parseDouble(r[v+1]),Double.parseDouble(r[v+2]));}
    static {
        try(var jar=new ZipFile("mods/Snowroot.jar")){
            String[] site=rows(jar,"site.txt").getFirst().split("[|]");
            shift=new Vec3(i(site[0]),i(site[1]),i(site[2]));
            for(String row:rows(jar,"keys.txt")){
                String[] r=row.split("[|]");keys.put(r[0],new Key(xyz(r,1),at(r,4),new HashSet<>()));
            }
            for(String row:rows(jar,"interact.txt")){
                String[] r=row.split("[|]");click.put(xyz(r,0).asLong(),r[3]);
            }
            for(String row:rows(jar,"locations.txt")){
                String[] r=row.split("[|]");spots.put(r[0],at(r,1));
            }
            try(var in=new DataInputStream(new BufferedInputStream(jar.getInputStream(jar.getEntry("data/snowroot/shape.bin"))))){
                int n=in.readInt();
                for(int j=0;j<n;j++){
                    var bp=block(in.readInt(),in.readInt(),in.readInt());
                    String use=in.readUTF(),moving=in.readUTF();
                    if(!use.isEmpty())click.put(bp.asLong(),use);
                    if(!moving.isEmpty())keys.get(moving).motion().add(bp);
                    for(int t=0;t<(moving.isEmpty()?1:16);t++)in.skipNBytes(24L*in.readInt());
                }
            }
        }catch(Exception e){throw new RuntimeException(e);}
    }
    static int value(Level level,String key){
        var at=keys.get(key).at();
        var state=level.getBlockState(at);
        return state.hasProperty(BEAT)?state.getValue(BEAT):-1;
    }
    static Block of(String id){return BuiltInRegistries.BLOCK.get(ResourceLocation.parse("snowroot:"+id));}
}
