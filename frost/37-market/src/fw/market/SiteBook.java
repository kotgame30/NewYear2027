package fw.market;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

import static fw.market.SitePlan.*;

/** One book per actual save. Logical ids are independent of coordinates and actor entity ids.
 * The world token is not part of an exported plan. It prevents mounting a live undo/history in
 * a different world. This class never imports player data or the market ledger. */
public final class SiteBook {
    static volatile SiteBook current;
    final ServerLevel level;
    final Path root,dir,live,journal;
    final boolean original,roma31;
    final Map<String,SitePlan> designs=new LinkedHashMap<>();
    private final Map<String,SitePlan> northern=new LinkedHashMap<>();
    // The version belongs to a placement, never to the ledger. During apply
    // and undo the old and proposed footprints may have different shapes.
    SitePlan design(SiteFrame frame){
        if(NorthHouses.ARCHIVE.equals(frame.design())&&frame.id().equals("crow"))return northern.get("crow.archive");
        if(NorthHouses.LOOM.equals(frame.design())&&frame.id().equals("sable"))return northern.get("sable.loom");
        if(NorthHouses.HOIST.equals(frame.design())&&frame.id().equals("beaver"))return northern.get("beaver.hoist");
        if(NorthHouses.DRY.equals(frame.design())&&frame.id().equals("walrus"))return northern.get("walrus.dry");
        return (NorthHouses.VERSION.equals(frame.design())||Grove.active(frame)?northern:designs).get(frame.id());
    }
    final Map<String,Course> paths=new LinkedHashMap<>();
    final Map<String,SiteFrame> defaults=new LinkedHashMap<>();
    final Set<String> moving=new LinkedHashSet<>();
    private Map<String,SiteFrame> frames=Map.of();
    CompoundTag document;
    UUID token;
    String issue="";
    long edition;
    boolean ready;
    private static CompoundTag read(Path path)throws IOException{
        return NbtIo.readCompressed(path,NbtAccounter.create(98L*1024*1024));
    }
    static void start(ServerLevel level)throws IOException {
        current=null;
        if(level.dimension()!=Level.OVERWORLD)return;
        var b=new SiteBook(level);
        current=b;
        if(Files.isRegularFile(b.journal))b.issue="Остался незавершённый перенос. Используй /frostmarket sites recover.";
    }
    static void stop(){current=null;}
    private SiteBook(ServerLevel level)throws IOException{
        this.level=level;root=level.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        dir=root.resolve("frost-market-sites");live=dir.resolve("live.nbt");journal=dir.resolve("pending.nbt");
        original=level.getSeed()==20270101L&&(level.getWorldBorder().getSize()==1700||Boolean.getBoolean("frost.expand5500")&&level.getWorldBorder().getSize()==5500)&&Files.isRegularFile(root.resolve("lucky-sites.tsv"));
        roma31=RomaLayout.shifted();
        String standard=original?"legacy":"off";
        Path key=root.resolve("frost-market-map.nbt");
        if(Files.exists(key))token=read(key).getUUID("world");
        document=Files.exists(live)?read(live):new CompoundTag();
        if(roma31&&document.contains("boardOrigin")&&!BlockPos.of(document.getLong("boardOrigin")).equals(RomaLayout.board()))
            throw new IOException("Roma31: placement book belongs to earlier native layout. Never copy live.nbt from it.");
        if(!document.isEmpty()&&(!document.hasUUID("world")||!document.getUUID("world").equals(token)))
            throw new IOException("Книга размещений от другой карты. Для новой карты используй только plan.tsv.");
        BlockPos board=document.contains("boardOrigin")?BlockPos.of(document.getLong("boardOrigin")):RomaLayout.board();
        for(String id:HOMES){
            var site=SitePlan.house(id,board);designs.put(id,site);
            if(NorthHouses.ids().contains(id))northern.put(id,NorthHouses.make(SitePlan.house(id,board)));
            if(id.equals("crow"))northern.put("crow.archive",NorthHouses.tower(SitePlan.house(id,board)));
            if(id.equals("sable"))northern.put("sable.loom",NorthHouses.seamstress(SitePlan.house(id,board)));
            if(id.equals("beaver"))northern.put("beaver.hoist",NorthHouses.hoist(SitePlan.house(id,board)));
            if(id.equals("walrus"))northern.put("walrus.dry",NorthHouses.dryStore(SitePlan.house(id,board)));
            defaults.put(id,site.home(standard));
        }
        for(String keyName:ROUTES){
            String id="foma."+keyName;var path=Course.read(keyName);
            paths.put(id,path);
            var anchor=path.stops.getFirst().pos();
            // The old optional meadow survey is outside some world borders.
            var mode=original&&!roma31&&(level.getWorldBorder().isWithinBounds(path.box().area())||Boolean.getBoolean("frost.expand5500"))?"legacy":"off";
            defaults.put(id,new SiteFrame(id,anchor,anchor,0,0,mode,VERSION));
        }
        load(document);
    }
    void prepared()throws IOException{
        long board=Ledger.data().getLong("plaza");
        if(board!=0&&!document.contains("boardOrigin")&&original){
            var d=SitePlan.house("board",BlockPos.of(board));designs.put("board",d);
            defaults.put("board",d.home("legacy"));
        }
        if(!issue.isEmpty()){
            var old=read(journal);
            if(!old.hasUUID("world")||!old.getUUID("world").equals(token))throw new IOException("Журнал от другой карты");
            moving.addAll(old.getCompound("changes").getAllKeys());
        }
        ready=true;
        if(!original&&frames.isEmpty()&&!Files.exists(journal))return;
        export();
    }
    void load(CompoundTag data)throws IOException{
        if(!data.isEmpty()&&data.getInt("format")!=1)throw new IOException("Неизвестная версия книги мест");
        Map<String,SiteFrame> map=new LinkedHashMap<>();
        var sites=data.getCompound("sites");
        for(String id:sites.getAllKeys()){
            var t=sites.getCompound(id);var d=defaults.get(id);
            if(d==null||!t.getString("dimension").equals("minecraft:overworld"))throw new IOException("Неизвестная точка "+id);
            var f=new SiteFrame(id,d.origin(),BlockPos.of(t.getLong("anchor")),t.getInt("yaw"),t.getLong("revision"),
                t.getString("mode"),t.getString("design"));
            validate(f);map.put(id,f);
        }
        edition=data.getLong("edition");frames=Map.copyOf(map);document=data;
    }
    static CompoundTag row(SiteFrame f){
        var t=new CompoundTag();t.putString("id",f.id());t.putString("dimension","minecraft:overworld");
        t.putLong("anchor",f.anchor().asLong());t.putInt("yaw",f.degrees());t.putLong("revision",f.revision());
        t.putString("mode",f.mode());t.putString("design",f.design());return t;
    }
    void authorize()throws IOException{
        Files.createDirectories(dir);
        if(token==null){
            token=UUID.randomUUID();var key=new CompoundTag();key.putUUID("world",token);
            Ledger.write(root.resolve("frost-market-map.nbt"),key);
        }
    }
    CompoundTag next(){
        var v=document.copy();v.putInt("format",1);if(token!=null)v.putUUID("world",token);
        v.putLong("edition",edition+1);v.putLong("boardOrigin",defaults.get("board").origin().asLong());
        if(!v.contains("sites"))v.put("sites",new CompoundTag());
        return v;
    }
    SiteFrame get(String id){return frames.getOrDefault(id,defaults.get(id));}
    static SiteFrame here(String id){
        var b=current;return b==null?null:b.get(id);
    }
    /** Public bridge for the optional mixins, null keeps every stock hook untouched. */
    public static SiteFrame moved(String id){
        var f=here(id);
        return f==null||f.mode().equals("legacy")||f.mode().equals("off")?null:f;
    }
    static boolean locked(String id){return current!=null&&current.moving.contains(id);}
    static boolean permitted(ServerPlayer p){
        var b=current;
        return b!=null&&b.ready&&!b.original&&b.level==p.serverLevel()&&b.frames.values().stream().anyMatch(f->!f.mode().equals("off"))
            &&!groundwork.Integrated.freezes(p.level());
    }
    static boolean visible(String id){
        var f=here(id);return f==null||!locked(id)&&!f.mode().equals("off");
    }
    static boolean enabled(String id){return moved(id)!=null&&!locked(id);}
    static boolean managed(){return current!=null;}
    static Set<String> known(){return current==null?Set.of():Set.copyOf(current.defaults.keySet());}
    static void validate(SiteFrame f)throws IOException{
        String m=f.mode(),v=f.design();
        boolean ok=f.road()?(Set.of("legacy","off","route").contains(m)&&(v.equals(VERSION)||v.equals("loop")||m.equals("route")&&v.equals("inlet")||v.matches("file-[a-z0-9_-]{1,24}"))):
            Grove.active(f)||Set.of("legacy","off","build","bind").contains(m)&&v.equals(VERSION)||
                (m.equals("build")||m.equals("bind"))&&(v.equals(NorthHouses.VERSION)&&NorthHouses.ids().contains(f.id())||
                    v.equals(NorthHouses.ARCHIVE)&&f.id().equals("crow")||
                    v.equals(NorthHouses.LOOM)&&f.id().equals("sable")||
                    v.equals(NorthHouses.HOIST)&&f.id().equals("beaver")||
                    v.equals(NorthHouses.DRY)&&f.id().equals("walrus"));
        if(!ok||Math.abs((long)f.anchor().getX())>=29999000||Math.abs((long)f.anchor().getZ())>=29999000||
            f.anchor().getY()<-63||f.anchor().getY()>318)throw new IOException("Проверь шаблон, режим и опору "+f.id());
    }
    SiteFrame parse(String line)throws IOException{
        String[] parts=line.strip().split("\\s+");
        if(parts.length!=8||!parts[1].equals("minecraft:overworld")||!defaults.containsKey(parts[0]))
            throw new IOException("Нужны ID minecraft:overworld X Y Z поворот режим шаблон");
        var prev=get(parts[0]);
        SiteFrame f;
        try{
            f=new SiteFrame(prev.id(),prev.origin(),new BlockPos(Integer.parseInt(parts[2]),Integer.parseInt(parts[3]),Integer.parseInt(parts[4])),
                Integer.parseInt(parts[5]),edition+1,parts[6],parts[7]);
        }catch(IllegalArgumentException ex){throw new IOException("Опора целая, поворот 0/90/180/270");}
        validate(f);
        if((f.mode().equals("legacy")||f.mode().equals("off"))&&!f.same(prev))
            throw new IOException("Вернуть старую привязку можно только через откат · "+f.id());
        return f;
    }
    Map<String,SiteFrame> proposals()throws IOException{
        var lines=Files.readAllLines(dir.resolve("plan.tsv"),StandardCharsets.UTF_8);
        var map=new LinkedHashMap<String,SiteFrame>();
        for(String line:lines){
            line=line.replace("\uFEFF","").split("#",-1)[0].strip();
            if(line.isEmpty())continue;
            SiteFrame f=parse(line);if(map.put(f.id(),f)!=null)throw new IOException("Повтор ID "+f.id());
        }
        return map;
    }
    static String custom(CompoundTag row){return new String(row.getByteArray("course"),StandardCharsets.UTF_8);}
    String survey(SiteFrame f)throws IOException{
        // The archive stores only local offsets. Operators choose an anchor, face
        // and dry-run on their own terrain. Freeze the exact bytes with the site
        // so an update to the packaged course cannot move an approved road.
        if(f.design().equals("inlet")){
            try(var source=SiteBook.class.getResourceAsStream("/catalog/inlet.csv")){
                if(source==null)throw new IOException("Не найден зимник в архиве рынка");
                return new String(source.readAllBytes(),StandardCharsets.UTF_8);
            }
        }
        if(!f.design().startsWith("file-"))return "";
        Path file=dir.resolve(f.design().substring(5)+".csv");
        if(Files.size(file)>1_000_000)throw new IOException("Слишком большой маршрут");
        return Files.readString(file,StandardCharsets.UTF_8);
    }
    Course path(SiteFrame f,String csv)throws IOException{
        if(f.mode().equals("off"))return null;
        if(f.mode().equals("legacy"))return paths.get(f.id());
        var base=switch(f.design()){
            case "loop"->Course.circuit();
            case VERSION->paths.get(f.id());
            default->Course.editable(csv);
        };
        return base.place(f);
    }
    Course road(String id)throws IOException{
        var f=get(id);return path(f,custom(document.getCompound("sites").getCompound(id)));
    }
    Box box(SiteFrame f)throws IOException{
        return f.road()?road(f.id()).box():design(f).box(f);
    }
    void examples()throws IOException{
        Files.createDirectories(dir);
        var file=dir.resolve("plan.tsv");
        StringBuilder text=new StringBuilder("# id dimension x y z clockwise mode design\n");
        for(String id:defaults.keySet())text.append("# ").append(get(id).line()).append('\n');
        text.append("# Активны только строки без решётки. Типы build / bind / route.\n");
        if(Files.notExists(file))Files.writeString(file,text.toString(),StandardOpenOption.CREATE_NEW);
        var csv=dir.resolve("loop.csv");if(Files.notExists(csv))Files.writeString(csv,Course.circuit().localFile(),StandardOpenOption.CREATE_NEW);
        export();
    }
    void export()throws IOException{
        var notes=new StringBuilder("# Only for the host. Bounds are inclusive in the overworld.\n");
        var sockets=new SiteSockets();
        StringBuilder list=new StringBuilder("# id dimension x y z clockwise mode design # revision\n");
        for(String id:defaults.keySet()){
            var f=get(id);list.append(f.line()).append(" # ").append(f.revision()).append('\n');
            if(f.mode().equals("off"))continue;
            if(f.road()){
                var c=road(id);
                sockets.lane(f,c);
                // No route disclosure to players. Use small segments for garage exclusions
                // instead of blocking all bases in the entire interior of a long loop.
                int i=0;
                for(var b:SiteCheck.segments(c))
                    notes.append(id.replace('.','_')).append('_').append(i++).append(" ")
                        .append(b.line()).append('\n');
            }else{
                notes.append(id).append(" ").append(box(f).line()).append('\n');
                sockets.home(f,design(f));
            }
        }
        putText("bounds.txt",notes.toString());putText("sockets.tsv",sockets.file());
        putText("current.tsv",list.toString());
    }
    void putText(String name,String s)throws IOException{
        Files.createDirectories(dir);
        Path tmp=Files.createTempFile(dir,".sites-",".tmp");
        try{
            Files.writeString(tmp,s,StandardCharsets.UTF_8);
            Files.move(tmp,dir.resolve(name),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(tmp);}
    }
}
