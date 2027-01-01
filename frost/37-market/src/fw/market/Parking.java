package fw.market;

import java.io.IOException;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;

/** Only the selected stop exists in the world journal. No tickets, terrain edits or saved entities. */
final class Parking {
    private static final String KEY="fomaRoad";
    private static final String OLD_SITES="1568 64 -1813 0, 1778 65 -1587 1, 1656 64 -1641 0, 1778 80 -1632 1, 1701 70 -1636 0";
    record Site(BlockPos pos,int turn){
        BlockPos at(int x,int z){
            return pos.offset(switch(turn){case 1->z;case 2->-x;case 3->-z;default->x;},0,
                switch(turn){case 1->-x;case 2->-z;case 3->x;default->z;});
        }
    }
    static final List<Site> sites=new ArrayList<>();
    private static int restEvery,quietRange,delay,stopSeconds;
    static int duration(){return stopSeconds;}
    private static long retry;
    private static final List<Method> dungeons=new ArrayList<>();
    private static boolean compatible,routeEnabled;
    static boolean routesEnabled(){return routeEnabled;}
    static boolean rest(long n){return restEvery>0&&n%restEvery==restEvery-1;}
    static long rareTurn(long shift){return restEvery>0?shift-shift/restEvery:shift;}

    static void config(Path dir)throws IOException{
        Path file=dir.resolve("foma-road.properties");
        if(Files.notExists(file)) Files.writeString(file,"""
            # Карта 0.9.16. X Y Z (уровень ног) и четверти оборота от кормы на юг.
            sites=1568 64 -1813 0, 1778 65 -1587 1, 1656 64 -1641 0, 1778 80 -1632 1, 1701 70 -1636 0
            # На штатной карте Фома меняет районы, когда уезжает из поля зрения.
            # При route=false или замене списка sites действуют отдельные стоянки.
            route=true
            # Длительность торговой стоянки. Пустая площадка освобождается раньше.
            stopSeconds=180
            # В каждую третью смену нет особой партии. 0 — она есть всегда.
            rareRestEvery=3
            # Радиус свидетелей в блоках. Пауза до закрытия в секундах.
            witnesses=32
            closeSeconds=7
            """,StandardOpenOption.CREATE_NEW);
        var cfg=new Properties();
        try(var r=Files.newBufferedReader(file)){cfg.load(r);}
        sites.clear();retry=0;
        for(String text:cfg.getProperty("sites","").split(",")){
            try{
                var a=Arrays.stream(text.strip().split("\\s+")).mapToInt(Integer::parseInt).toArray();
                if(a.length!=4||a[3]<0||a[3]>3||a[1]<-60||a[1]>310)throw new IllegalArgumentException();
                Site site=new Site(new BlockPos(a[0],a[1],a[2]),a[3]);
                if(sites.size()<32&&sites.stream().noneMatch(s->s.pos.closerThan(site.pos,10)))sites.add(site);
            }catch(RuntimeException invalid){System.err.println("[Foma] Invalid parking site. Skipping.");}
        }
        restEvery=number(cfg,"rareRestEvery",3,0,100);
        quietRange=number(cfg,"witnesses",32,16,64);
        delay=number(cfg,"closeSeconds",7,3,60)*20;
        compatible=true;dungeons.clear();
        for(String name:List.of("trace.Trace","fw.theatre.SnowPlay")){
            try{
                var method=Class.forName(name,false,Parking.class.getClassLoader()).getDeclaredMethod("inside",BlockPos.class);
                method.setAccessible(true);dungeons.add(method);
            }catch(ClassNotFoundException absent){}catch(ReflectiveOperationException|RuntimeException e){compatible=false;}
        }
        stopSeconds=number(cfg,"stopSeconds",180,90,3600);
        boolean bound=SiteBook.current!=null&&SitePlan.ROUTES.stream().anyMatch(k->SiteBook.moved("foma."+k)!=null);
        // An explicitly disabled route must remain disabled even for a moved binding.
        routeEnabled=Boolean.parseBoolean(cfg.getProperty("route","true"));
        Journey.configure(routeEnabled&&
            (bound||!(SiteBook.current!=null&&SiteBook.current.roma31)&&OLD_SITES.equals(cfg.getProperty("sites","").strip())),stopSeconds);
        if(!Journey.enabled()&&SiteBook.current!=null&&!SiteBook.current.original)sites.clear();
    }
    private static int number(Properties p,String k,int fallback,int min,int max){
        try{return Math.clamp(Integer.parseInt(p.getProperty(k)),min,max);}
        catch(NumberFormatException e){return fallback;}
    }
    private static Object bases(ServerLevel w)throws ReflectiveOperationException{
        if(!ModList.get().isLoaded("frostbases"))return null;
        var type=Class.forName("frostbases.ShelterService");
        var factory=type.getDeclaredMethod("forLevel",Level.class);factory.setAccessible(true);
        var field=type.getDeclaredField("store");field.setAccessible(true);
        return Objects.requireNonNull(field.get(Objects.requireNonNull(factory.invoke(null,w))));
    }
    // A strict level rectangle covers tyres, bumpers, the spare wheel's whole arc and bystanders.
    static String check(ServerLevel w,Site site){return check(w,site,false);}
    static String blocked(BlockPos p){
        if(!compatible)return "dungeon API unavailable";
        try{for(Method m:dungeons)if((boolean)m.invoke(null,p))return "подземелье";}
        catch(ReflectiveOperationException|LinkageError|RuntimeException e){return "неизвестная защита подземелья";}
        return null;
    }
    static String check(ServerLevel w,Site site,boolean survey){
        if(!compatible)return "dungeon API unavailable";
        // The surveyed road bays require three clear blocks over the whole
        // protected apron. Branches or builds higher up cannot obstruct a car.
        boolean lineBay=false;
        if(Journey.linked())for(int i=0;i<=RoadLine.LAST;i++)if(site.equals(Journey.bay(i))){lineBay=true;break;}
        try{
            Object store=bases(w);
            Method at=store==null?null:store.getClass().getDeclaredMethod("at",BlockPos.class);
            if(at!=null)at.setAccessible(true);
            for(int x=-2;x<=2;x++)for(int z=-3;z<=4;z++){
                BlockPos p=site.at(x,z),g=p.below();
                if(!w.getWorldBorder().isWithinBounds(p)||groundwork.Groundwork.protects(w,p)
                    ||w.getSharedSpawnPos().closerThan(p,32))return "protected";
                for(Method m:dungeons)if((boolean)m.invoke(null,p)||(boolean)m.invoke(null,g))return "dungeon";
                if(at!=null&&(at.invoke(store,p)!=null||at.invoke(store,g)!=null))return "shelter";
                var base=w.getBlockState(g);
                boolean frozen=(survey||Journey.iceStop(site))&&base.is(Blocks.ICE)&&w.getBlockState(g.below()).is(Blocks.WATER);
                if(!frozen&&(!(base.is(BlockTags.DIRT)||base.is(Blocks.STONE)||base.is(Blocks.GRAVEL)||base.is(Blocks.SNOW_BLOCK)||base.is(Blocks.SMOOTH_STONE)||base.is(Blocks.STONE_BRICKS)||base.is(Blocks.COBBLESTONE))
                    ||!base.isFaceSturdy(w,g,Direction.UP)||!base.getFluidState().isEmpty()
                    ||!w.getBlockState(g.below()).isFaceSturdy(w,g.below(),Direction.UP)))return "ground";
                var feet=w.getBlockState(p);
                if(!(feet.isAir()||feet.is(Blocks.SHORT_GRASS)||feet.is(Blocks.FERN)
                    ||feet.is(Blocks.SNOW)&&feet.getValue(SnowLayerBlock.LAYERS)==1)
                    ||!w.isEmptyBlock(p.above())||!w.isEmptyBlock(p.above(2))||!lineBay&&!w.canSeeSky(p.above(2)))return "clearance";
            }
            return null;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException bad){
            return "protection unavailable ("+bad.getClass().getSimpleName()+")";
        }
    }
    private static boolean near(ServerLevel w,Site site,int r){
        return w.players().stream().anyMatch(p->!p.isSpectator()&&site.pos.closerToCenterThan(p.position(),r));
    }
    private static Site read(CompoundTag data){
        if(!data.contains("pos"))return null;
        return new Site(BlockPos.of(data.getLong("pos")),data.getInt("turn"));
    }
    /** Public merchant stop, not an actor or a player location. Never warms chunks. */
    static BlockPos publicStop(){
        if(Journey.enabled()||Dispute.closed())return null;
        Site site=read(Ledger.data().getCompound(KEY));
        return site!=null&&sites.contains(site)?site.pos():null;
    }
    static String location(){
        Site site=read(Ledger.data().getCompound(KEY));
        return "Рейс выключен · "+(site==null?"стоянка ещё не выбрана":site.pos.toShortString());
    }
    static boolean save(Site site,long shift){
        return Ledger.update(root->{
            var data=new CompoundTag();
            data.putLong("shift",shift);data.putLong("pos",site.pos.asLong());data.putInt("turn",site.turn);
            root.put(KEY,data);return null;
        })==null;
    }
    private static Site choose(ServerLevel world,Site old,long shift){
        var choices=new ArrayList<>(sites);
        Collections.shuffle(choices,new Random(world.getRandom().nextLong()));
        if(choices.remove(old))choices.add(old);
        String why="no sites";
        for(var site:choices){
            why=check(world,site);
            if(why!=null)continue;
            if(near(world,site,6)){why="occupied";continue;}
            if(save(site,shift))return site;
        }
        retry=Ledger.now()+1200;
        System.err.println("[Foma] Parking postponed: "+why);
        return null;
    }
    static void tick(ServerLevel w){
        if(SiteBook.locked(Journey.currentSite()))return;
        if(Journey.enabled()){Journey.tick(w,delay);return;}
        long shift=Shops.active(),now=Ledger.now();
        Foma f=Foma.live;
        if(f!=null&&f.dispute.down){f.dispute.recover();return;}
        if(f!=null)f.dispute.reopen();
        if(Dispute.closed()){
            if(f!=null){
                if(!f.intact()||!near(w,f.site,112)&&!Gelik.occupied(f))Foma.stop();
                else f.dispute.rest();
            }
            return;
        }
        if(f!=null&&(!f.intact()||!near(w,f.site,96))){Foma.stop();f=null;}
        if(f!=null&&shift!=f.shift())f.restock(shift);
        if(now>=retry&&(now%20==1||f!=null&&f.pendingMove)){
            boolean enabled=Shops.catalog.lists().entrySet().stream()
                .anyMatch(e->e.getKey().face.equals("foma")&&!e.getValue().isEmpty());
            if(!enabled||sites.isEmpty()){Foma.stop();return;}
            var data=Ledger.data().getCompound(KEY);
            Site site=read(data);
            boolean valid=sites.contains(site);
            boolean changed=site==null||data.getLong("shift")!=shift;
            boolean watched=valid&&near(w,site,quietRange);
            if(f!=null)f.pendingMove=false;
            if(valid&&(f!=null&&now%200==1||f==null&&near(w,site,72))){
                String reason=check(w,site);
                if(reason!=null){valid=false;System.err.println("[Foma] Obstruction: "+reason);}
            }
            if(f!=null&&watched)f.parking.stay();
            if(!valid||changed&&!watched&&(f==null||f.parking.departed())){
                Foma.stop();f=null;
                site=choose(w,site,shift);
            }
            if(f==null&&site!=null&&near(w,site,72)&&w.hasChunksAt(site.pos.offset(-4,0,-4),site.pos.offset(4,0,4))){
                var room=new AABB(site.at(-1,-2)).minmax(new AABB(site.at(1,2))).expandTowards(0,1,0);
                if(w.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,room).isEmpty()){
                    f=Foma.spawn(w,site,shift);
                    if(f!=null&&!near(w,site,7))f.parking.arrive();
                }
            }
        }
        if(f!=null)f.direct(w,delay);
    }
}
