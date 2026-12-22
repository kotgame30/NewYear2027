package privateatlas;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;

/**
 * Data for one physical carrier. Only the server stores complete sealed routes.
 * The wire representation is deliberately constructed separately from the save format.
 */
final class Folio {
    static final int TILES=262144, PINS=256, PLANS=80, ROUTES=32, WAYPOINTS=24, AREA=32;
    static final long NO_HEIGHT=0x8000800080008000L;
    static final String[] KINDS={"Место","Лагерь","Опасность","Ресурсы","Вход","Тайник"};
    static final UUID NONE=new UUID(0,0);
    final Map<ResourceLocation,Page> pages=new LinkedHashMap<>();
    final boolean sheet;
    String name;
    boolean archive;
    int revision;
    Folio(boolean sheet,String name){this.sheet=sheet;this.name=name;}
    Page page(ResourceLocation dim){return pages.computeIfAbsent(dim,k->new Page());}
    Folio copy(){
        var v=new Folio(sheet,name);
        v.archive=archive;
        pages.forEach((dim,p)->v.pages.put(dim,p.copy()));
        return v;
    }
    boolean empty(){return pages.values().stream().allMatch(Page::empty);}
    int tiles(){return pages.values().stream().mapToInt(p->p.land.size()).sum();}
    static boolean clean(String s,int n){
        return s!=null&&s.length()<=n&&s.codePoints().noneMatch(c->Character.isISOControl(c)
            ||Character.getType(c)==Character.FORMAT||Character.getType(c)==Character.SURROGATE||c==167);
    }
    static boolean name(String s){return clean(s,80)&&!s.isBlank();}
    static boolean position(int x,int z){return Math.abs((long)x)<30_000_000&&Math.abs((long)z)<30_000_000;}
    static UUID id(CompoundTag t,String key){return t.hasUUID(key)?t.getUUID(key):NONE;}
    static CompoundTag ref(UUID id){var t=new CompoundTag();t.putUUID("id",id);return t;}
    static void require(boolean condition){if(!condition)throw new IllegalArgumentException("Invalid atlas entry");}
    // CompoundTag getters default to empty or zero for a missing/mistyped field. That is
    // acceptable for explicitly optional data only, never for a required saved collection.
    static ListTag list(CompoundTag parent,String key,int element){
        if(parent.get(key) instanceof ListTag list&&(list.isEmpty()||list.getElementType()==element))return list;
        throw new IllegalArgumentException("Invalid atlas list "+key);
    }
    static void integers(CompoundTag t,String... keys){
        for(var key:keys)require(t.contains(key,Tag.TAG_INT));
    }
    record Terrain(ResourceLocation tile,long height){}
    record Bounds(int x,int z,int w,int h){
        boolean valid(){return w>0&&h>0&&w<=AREA&&h<=AREA&&x>=-1875000&&x<=1875000-w&&z>=-1875000&&z<=1875000-h;}
        boolean hasChunk(int a,int b){return a>=x&&a<x+w&&b>=z&&b<z+h;}
        boolean contains(int a,int b){return hasChunk(a>>4,b>>4);}
        CompoundTag tag(){var t=new CompoundTag();t.putInt("x",x);t.putInt("z",z);t.putInt("w",w);t.putInt("h",h);return t;}
        static Bounds read(CompoundTag t){
            integers(t,"x","z","w","h");
            var b=new Bounds(t.getInt("x"),t.getInt("z"),t.getInt("w"),t.getInt("h"));
            require(b.valid());return b;
        }
    }
    record Ink(String seen,String guess,String answer){
        static final Ink EMPTY=new Ink("","","");
        boolean valid(){return clean(seen,160)&&clean(guess,160)&&clean(answer,160);}
        boolean empty(){return seen.isBlank()&&guess.isBlank()&&answer.isBlank();}
        Ink publicPart(){return new Ink(seen,"","");}
        void write(CompoundTag t){
            if(!seen.isBlank())t.putString("seen",seen);
            if(!guess.isBlank())t.putString("guess",guess);
            if(!answer.isBlank())t.putString("answer",answer);
        }
        static Ink read(CompoundTag t){
            for(String key:List.of("seen","guess","answer"))require(!t.contains(key)||t.contains(key,Tag.TAG_STRING));
            var ink=new Ink(t.getString("seen"),t.getString("guess"),t.getString("answer"));
            require(ink.valid());return ink;
        }
    }
    record Pin(UUID id,int kind,String title,int x,int z,boolean star,Ink ink,UUID plan){
        boolean valid(){return !id.equals(NONE)&&kind>=0&&kind<KINDS.length&&name(title)&&position(x,z)&&ink.valid();}
        Pin identity(UUID key,UUID link){return new Pin(key,kind,title,x,z,star,ink,link);}
        boolean same(Pin p){return kind==p.kind&&x==p.x&&z==p.z&&title.equals(p.title)&&ink.equals(p.ink)&&plan.equals(p.plan);}
        CompoundTag tag(){
            var t=ref(id);
            t.putInt("kind",kind);t.putString("title",title);t.putInt("x",x);t.putInt("z",z);
            if(star)t.putBoolean("star",true);
            ink.write(t);if(!plan.equals(NONE))t.putUUID("plan",plan);return t;
        }
        static Pin read(CompoundTag t){
            require(!t.contains("plan")||t.hasUUID("plan"));
            require(!t.contains("star")||t.contains("star",Tag.TAG_BYTE));
            integers(t,"kind","x","z");
            var pin=new Pin(Folio.id(t,"id"),t.getInt("kind"),t.getString("title"),t.getInt("x"),t.getInt("z"),
                t.getBoolean("star"),Ink.read(t),Folio.id(t,"plan"));
            require(pin.valid());return pin;
        }
    }
    record Stop(int x,int z,String title){
        boolean valid(){return position(x,z)&&name(title);}
        boolean reached(int px,int pz){return (x>>4)==(px>>4)&&(z>>4)==(pz>>4);}
        CompoundTag tag(){var t=new CompoundTag();t.putInt("x",x);t.putInt("z",z);t.putString("label",title);return t;}
        static Stop read(CompoundTag t){
            var s=new Stop(t.getInt("x"),t.getInt("z"),t.getString("label"));
            require(s.valid()&&t.contains("x",Tag.TAG_INT)&&t.contains("z",Tag.TAG_INT));return s;
        }
    }
    // stage=-1 is an editable line. Otherwise the server has all stops, clients have at most one.
    record Route(UUID id,String title,List<Stop> points,int stage,int total,Trail course,String description){
        Route(UUID id,String title,List<Stop> points,int stage,int total){this(id,title,points,stage,total,null,"");}
        boolean exact(){return course!=null;}
        static Route recorded(UUID id,String title,String description,Trail path,int stage){
            return recorded(id,title,description,path,stage,path.gates.size(),false);
        }
        private static Route recorded(UUID id,String title,String description,Trail path,int stage,int total,boolean wire){
            require(!id.equals(NONE)&&name(title)&&clean(description,120)&&total>=2&&total<=Trail.LIMIT&&stage>=-1&&stage<=total);
            List<Stop> points;
            if(wire&&stage>=0){
                require(stage==total?path.size()==0:path.size()>0&&path.size()<=Trail.STAGE+1);
                points=stage==total?List.of():List.of(path.stop(path.last()));
            }else{
                require(path.size()>=2&&path.gates.size()==total);
                points=path.gates.stream().map(path::stop).toList();
            }
            return new Route(id,title,points,stage,total,path,description);
        }
        Route redact(UUID id,CompoundTag edit,boolean copy){
            require(exact()&&!sealed());
            return recorded(id,edit.getString("title").strip(),edit.getString("about").strip(),course.edit(edit,copy),-1);
        }
        Route{points=List.copyOf(points);}
        boolean sealed(){return stage>=0;}
        boolean done(){return sealed()&&stage==total;}
        Stop visible(){return done()||points.isEmpty()?null:points.get(sealed()&&points.size()==total?stage:0);}
        boolean valid(boolean wire){
            if(exact())return !id.equals(NONE)&&name(title)&&clean(description,120)&&total>=2&&total<=Trail.LIMIT;
            if(id.equals(NONE)||!name(title)||total<1||total>WAYPOINTS||stage< -1||stage>total)return false;
            if(points.size()!=(wire&&sealed()?(done()?0:1):total))return false;
            Stop last=null;
            for(var stop:points){
                if(!stop.valid()||last!=null&&last.reached(stop.x,stop.z))return false;
                last=stop;
            }
            return true;
        }
        Route key(UUID key){return new Route(key,title,points,stage,total,course,description);}
        Route advance(){return new Route(id,title,points,stage+1,total,course,description);}
        boolean same(Route other){return title.equals(other.title)&&points.equals(other.points)&&stage==other.stage
            &&Objects.equals(course,other.course)&&description.equals(other.description);}
        CompoundTag tag(boolean wire){
            var t=ref(id);t.putString("title",title);t.putInt("stage",stage);t.putInt("total",total);
            if(exact()){
                t.putString("about",description);
                t.put("trail",(wire&&sealed()?course.leg(stage):course).tag());
                return t;
            }
            var list=new ListTag();
            if(wire&&sealed()){
                if(visible()!=null)list.add(visible().tag());
            }else for(var point:points)list.add(point.tag());
            t.put("points",list);return t;
        }
        static Route read(CompoundTag t,boolean wire){
            integers(t,"stage","total");
            if(t.contains("trail"))return recorded(Folio.id(t,"id"),t.getString("title"),t.getString("about"),
                Trail.read(t.getCompound("trail")),t.getInt("stage"),t.getInt("total"),wire);
            var rows=list(t,"points",Tag.TAG_COMPOUND);require(rows.size()<=WAYPOINTS);
            var stops=new ArrayList<Stop>();
            for(int i=0;i<rows.size();i++)stops.add(Stop.read(rows.getCompound(i)));
            var r=new Route(Folio.id(t,"id"),t.getString("title"),stops,t.getInt("stage"),t.getInt("total"));
            require(r.valid(wire));return r;
        }
    }
    static final class Page {
        final LinkedHashMap<Long,Terrain> land=new LinkedHashMap<>();
        final LinkedHashMap<UUID,Pin> pins=new LinkedHashMap<>();
        final LinkedHashMap<UUID,Survey> plans=new LinkedHashMap<>();
        final LinkedHashMap<UUID,Route> routes=new LinkedHashMap<>();
        final Journey journal=new Journey();
        final Streets streets=new Streets();
        Bounds bounds;
        Page copy(){
            var p=new Page();
            p.land.putAll(land);p.pins.putAll(pins);p.routes.putAll(routes);
            plans.forEach((id,plan)->p.plans.put(id,plan.copy(id)));
            journal.copyTo(p.journal);streets.copyTo(p.streets,null);
            p.bounds=bounds;return p;
        }
        boolean empty(){return land.isEmpty()&&pins.isEmpty()&&plans.isEmpty()&&routes.isEmpty()&&journal.size()==0&&streets.isEmpty();}
        boolean fits(){return land.size()<=TILES&&pins.size()<=PINS&&plans.size()<=PLANS&&routes.size()<=ROUTES;}
        CompoundTag index(boolean wire){return index(wire,false);}
        CompoundTag index(boolean wire,boolean separate){
            var t=new CompoundTag();
            var markers=new ListTag();pins.values().forEach(p->markers.add(p.tag()));t.put("pins",markers);
            var paths=new ListTag();if(!separate)routes.values().forEach(r->paths.add(r.tag(wire)));t.put("paths",paths);
            if(bounds!=null)t.put("bounds",bounds.tag());
            t.putInt("n",land.size());return t;
        }
        void index(CompoundTag t,boolean wire){
            var markers=list(t,"pins",Tag.TAG_COMPOUND);var paths=list(t,"paths",Tag.TAG_COMPOUND);
            require(markers.size()<=PINS&&paths.size()<=ROUTES);
            pins.clear();routes.clear();
            for(int i=0;i<markers.size();i++){var p=Pin.read(markers.getCompound(i));require(pins.put(p.id,p)==null);}
            for(int i=0;i<paths.size();i++){var r=Route.read(paths.getCompound(i),wire);require(routes.put(r.id,r)==null);}
            bounds=t.contains("bounds")?Bounds.read(t.getCompound("bounds")):null;
        }
    }
    /** Palette plus three primitive arrays. The same encoding is paged on the network. */
    static CompoundTag ground(Map<Long,Terrain> cells){
        var t=new CompoundTag();var types=new ListTag();var lookup=new HashMap<ResourceLocation,Integer>();
        long[] pos=new long[cells.size()],height=new long[cells.size()];int[] idx=new int[cells.size()];int i=0;
        for(var e:cells.entrySet()){
            pos[i]=e.getKey();height[i]=e.getValue().height;
            idx[i++]=lookup.computeIfAbsent(e.getValue().tile,k->{types.add(StringTag.valueOf(k.toString()));return types.size()-1;});
        }
        t.putLongArray("p",pos);t.putLongArray("h",height);t.putIntArray("i",idx);t.put("t",types);return t;
    }
    static Map<Long,Terrain> ground(CompoundTag t){
        require(t.contains("p",Tag.TAG_LONG_ARRAY)&&t.contains("h",Tag.TAG_LONG_ARRAY)&&t.contains("i",Tag.TAG_INT_ARRAY));
        long[] pos=t.getLongArray("p"),height=t.getLongArray("h");int[] idx=t.getIntArray("i");
        var types=list(t,"t",Tag.TAG_STRING);var palette=new ArrayList<ResourceLocation>();
        require(pos.length==height.length&&pos.length==idx.length&&pos.length<=TILES&&types.size()<=TILES);
        for(int i=0;i<types.size();i++)palette.add(ResourceLocation.parse(types.getString(i)));
        var out=new LinkedHashMap<Long,Terrain>();
        for(int i=0;i<pos.length;i++){
            require(Math.abs((long)ChunkPos.getX(pos[i]))<=1875000&&Math.abs((long)ChunkPos.getZ(pos[i]))<=1875000);
            require(out.put(pos[i],new Terrain(palette.get(idx[i]),height[i]))==null);
        }
        return out;
    }
    CompoundTag save(){
        var t=new CompoundTag();t.putBoolean("sheet",sheet);t.putString("name",name);t.putBoolean("archive",archive);
        var list=new ListTag();
        pages.forEach((dim,p)->{
            var row=p.index(false);row.putString("dim",dim.toString());
            row.put("land",ground(p.land));
            if(!sheet&&p.journal.size()>0)row.put("walk",p.journal.tag());
            if(!p.streets.isEmpty())row.put("streets",p.streets.tag());
            var plans=new ListTag();p.plans.values().forEach(plan->plans.add(plan.tag()));row.put("plans",plans);
            list.add(row);
        });t.put("pages",list);return t;
    }
    static Folio load(CompoundTag t){
        require(t.contains("sheet",Tag.TAG_BYTE)&&t.contains("archive",Tag.TAG_BYTE));
        var f=new Folio(t.getBoolean("sheet"),t.getString("name"));require(name(f.name));
        f.archive=t.getBoolean("archive");
        var rows=list(t,"pages",Tag.TAG_COMPOUND);
        for(int i=0;i<rows.size();i++){
            var row=rows.getCompound(i);var dim=ResourceLocation.parse(row.getString("dim"));require(!f.pages.containsKey(dim));
            integers(row,"n");var p=f.page(dim);p.index(row,false);
            if(row.contains("walk")){require(!f.sheet);p.journal.read(row.getCompound("walk"));}
            if(row.contains("streets"))p.streets.read(row.getCompound("streets"));
            p.land.putAll(ground(row.getCompound("land")));require(p.land.size()==row.getInt("n"));
            var plans=list(row,"plans",Tag.TAG_COMPOUND);require(plans.size()<=PLANS);
            for(int j=0;j<plans.size();j++){var s=Survey.read(plans.getCompound(j));require(p.plans.put(s.id,s)==null);}
            for(var pin:p.pins.values())require(pin.plan().equals(NONE)||p.plans.containsKey(pin.plan()));
            require(p.fits());
        }
        return f;
    }
}
