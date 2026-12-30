package fw.season;

import groundwork.CampaignLine;
import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Read-only placement veto. Discard the NBT document immediately, keep only the footprint of each base. */
final class RouteGuard {
    private record Square(int x,int z,int radius) {
        boolean near(BlockPos p,int pad){
            int d=radius+pad;
            return Math.abs((long)x-p.getX())<=d && Math.abs((long)z-p.getZ())<=d;
        }
    }
    private final Path file;
    private List<Square> occupied=List.of();
    private FileTime known;
    private int tick=-1;
    private boolean error;
    private RouteGuard(MinecraftServer server){
        file=server.getWorldPath(LevelResource.ROOT).resolve("data/frostbases.nbt");
    }
    static void attach(MinecraftServer server){
        var test=new RouteGuard(server);
        CampaignLine.watch(server,Season::reserved,new CampaignLine.Weather(){
            public boolean unsafe(ServerLevel world,Vec3 at){return closedRoute(world,at);}
            public Vec3 wind(ServerLevel world,BlockPos at){return airflow(world,at);}
            public boolean snowing(ServerLevel world,Vec3 at){return snow(world,at);}
        },test::blocked);
        PublicOrders.attach(server);
    }
    private static final class Forecast {
        static boolean white(ServerLevel w,Vec3 at,int margin){
            var manager=weather2.ServerTickHandler.getWeatherManagerFor(w);
            return manager!=null && visibleSnow(manager.getStormObjects(),at,margin);
        }
        private static boolean visibleSnow(Iterable<?> storms,Vec3 at,int margin){
            // A smaller, nearer cell must not hide a larger overlapping front.
            for(var object:storms)
                if(object instanceof weather2.weathersystem.storm.WeatherObjectParticleStorm storm &&
                   !storm.isDead && storm.getType()==weather2.weathersystem.storm.WeatherObjectParticleStorm.StormType.SNOWSTORM &&
                   storm.getIntensity()>.18f && storm.pos.subtract(at).horizontalDistance()<=storm.getSize()+margin)return true;
            return false;
        }
        static Vec3 force(ServerLevel world,BlockPos point){
            var manager=weather2.ServerTickHandler.getWeatherManagerFor(world);
            if(manager==null || manager.getWindManager()==null)return Vec3.ZERO;
            var wind=manager.getWindManager().getWindForce(point);
            return wind!=null && Double.isFinite(wind.x) && Double.isFinite(wind.z)?new Vec3(wind.x,0,wind.z):Vec3.ZERO;
        }
    }
    static Vec3 airflow(ServerLevel world,BlockPos point){
        if(!ModList.get().isLoaded("weather2")||!world.getChunkSource().hasChunk(point.getX()>>4,point.getZ()>>4))return Vec3.ZERO;
        try{return Forecast.force(world,point);}
        catch(LinkageError|RuntimeException bad){Season.warn("B14");return Vec3.ZERO;}
    }
    // Match the shared local Weather2 reading. Thunder is a route veto, never evidence of snow.
    static boolean snow(ServerLevel world,Vec3 at){return white(world,at,6);}
    static boolean closedRoute(ServerLevel world,Vec3 at){return world.isThundering()||white(world,at,18);}
    private static boolean white(ServerLevel world,Vec3 at,int margin){
        if(!ModList.get().isLoaded("weather2"))return false;
        try{return Forecast.white(world,at,margin);}
        catch(RuntimeException|LinkageError bad){Season.warn("B11");return false;}
    }
    private void update()throws IOException {
        if(Files.notExists(file)){
            if(known!=null)throw new IOException();
            occupied=List.of();return;
        }
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>16*1024*1024L)throw new IOException();
        FileTime stamp=Files.getLastModifiedTime(file);
        if(stamp.equals(known)&&!error)return;
        CompoundTag root=NbtIo.readCompressed(file,NbtAccounter.create(64L*1024*1024));
        if(root.getInt("format")<1||root.getInt("format")>2||!root.contains("bases",Tag.TAG_LIST))throw new IOException();
        List<Square> squares=new ArrayList<>();
        var bases=root.getList("bases",Tag.TAG_COMPOUND);
        for(int i=0;i<bases.size();i++){
            var base=bases.getCompound(i);
            if(!base.contains("origin",Tag.TAG_LONG))throw new IOException();
            BlockPos center=BlockPos.of(base.getLong("origin"));
            int r=base.getInt("radius");
            if(r<2||r>24)throw new IOException();
            squares.add(new Square(center.getX(),center.getZ(),r));
        }
        occupied=List.copyOf(squares);
        known=stamp;
    }
    private boolean blocked(ServerLevel world,BlockPos feet,int radius){
        int now=world.getServer().getTickCount();
        if(tick!=now){
            tick=now;
            try{update();error=false;}
            catch(IOException|RuntimeException bad){Season.warn("B12");error=true;}
        }
        if(error)return true;
        for(var area:occupied)if(area.near(feet,radius))return true;
        return false;
    }
}
