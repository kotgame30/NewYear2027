package privateatlas;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import static privateatlas.Folio.*;

/** No terrain, plan geometry, answers or unopened clue can be supplied by a client. */
final class Transfers {
    static final class Refusal extends RuntimeException { Refusal(String message){super(message);} }
    static void check(boolean ok,String message){if(!ok)throw new Refusal(message);}
    static Set<UUID> keys(CompoundTag request,String key,int limit){
        var rows=request.getList(key,Tag.TAG_COMPOUND);require(rows.size()<=limit);
        var ids=new LinkedHashSet<UUID>();
        for(int i=0;i<rows.size();i++)require(ids.add(id(rows.getCompound(i),"id")));
        return ids;
    }
    static void select(CompoundTag t,String key,Collection<UUID> ids){
        var rows=new ListTag();ids.forEach(k->rows.add(ref(k)));t.put(key,rows);
    }
    static String label(Page p){
        if(!p.land.isEmpty())return "Карта района";
        if(!p.routes.isEmpty())return p.routes.values().iterator().next().sealed()?"Путь под печатью":"Дорожный лист";
        if(!p.plans.isEmpty())return "План подземелья";
        return p.pins.size()==1?"Путевая отметка":"Полевые записи";
    }
    static Folio print(Page p,ResourceLocation dim,CompoundTag request){
        var copy=new Folio(true,"Лист");var out=copy.page(dim);
        var b=request.contains("area")?Bounds.read(request.getCompound("area")):null;
        var pins=keys(request,"pins",PINS);var plans=keys(request,"plans",PLANS);
        var notes=Observation.read(request,p);
        if(b!=null){
            out.bounds=b;
            for(int z=b.z();z<b.z()+b.h();z++)for(int x=b.x();x<b.x()+b.w();x++){
                long k=ChunkPos.asLong(x,z);var cell=p.land.get(k);
                if(cell!=null)out.land.put(k,cell);
            }
            if(request.getBoolean("allPins"))for(var pin:p.pins.values())if(b.contains(pin.x(),pin.z()))pins.add(pin.id());
            if(request.getBoolean("allPlans"))plans.addAll(p.plans.keySet());
        }
        var remap=new HashMap<UUID,UUID>();
        for(var id:plans){
            var original=p.plans.get(id);check(original!=null,"План уже изменён");
            var excerpt=original.excerpt(UUID.randomUUID(),b,notes);
            if(excerpt.cells.isEmpty())continue;
            remap.put(id,excerpt.id);out.plans.put(excerpt.id,excerpt);
        }
        var draft=request.contains("edit")?Pin.read(request.getCompound("edit")):null;
        for(var id:pins){
            var original=p.pins.get(id);check(original!=null,"Метка уже изменена");
            check(b==null||b.contains(original.x(),original.z()),"Метка за границей участка");
            var v=draft!=null&&id.equals(draft.id())?draft:original;
            check(b==null||b.contains(v.x(),v.z()),"Выбери место в рамке");
            // A rewritten place carries neither a link to the real plan nor a private note.
            var pin=new Pin(UUID.randomUUID(),v.kind(),v.title(),v.x(),v.z(),false,
                v==original&&notes.contains(Observation.pin(original))?original.ink().publicPart():Ink.EMPTY,
                v==original?remap.getOrDefault(original.plan(),NONE):NONE);
            out.pins.put(pin.id(),pin);
        }
        if(request.contains("route")){
            var original=p.routes.get(id(request,"route"));
            check(original!=null&&!original.sealed(),"Чужую печать нельзя перепечатать");
            var draftRoute=request.contains("routeEdit")?Route.read(request.getCompound("routeEdit"),false):original;
            require(!draftRoute.sealed()&&draftRoute.id().equals(original.id()));
            if(b!=null)for(var s:draftRoute.points())check(b.contains(s.x(),s.z()),"Путь выходит за рамку");
            boolean seal=request.getBoolean("seal");
            check(!seal||draftRoute.total()>=2,"Для печати нужны две разные цели");
            var r=new Route(UUID.randomUUID(),draftRoute.title(),draftRoute.points(),seal?0:-1,draftRoute.total());
            out.routes.put(r.id(),r);
        }
        check(!out.empty(),"В этом месте пока нет разведки");
        check(out.fits(),"Слишком много записей на листе");
        copy.name=label(out);return copy;
    }
    static final class Report {
        int land,marks,plans,routes,known,conflicts,advanced;
        String sample="";
        void conflict(String s){conflicts++;if(sample.isEmpty())sample=s;}
        int added(){return land+marks+plans+routes;}
        CompoundTag tag(){
            var t=new CompoundTag();t.putInt("land",land);t.putInt("pins",marks);t.putInt("plans",plans);
            if(advanced>0)t.putInt("advanced",advanced);
            t.putInt("routes",routes);t.putInt("known",known);t.putInt("conflicts",conflicts);t.putString("sample",sample);return t;
        }
    }
    record Merge(Folio volume,Report report){}
    static Merge merge(Folio dest,Folio source,boolean replace){
        check(!dest.sheet,"Нужна книга");
        var report=new Report();
        Folio result;
        if(!source.sheet&&(replace||dest.empty())){
            // A whole-book snapshot keeps deliberately identical entries, stars and distinct annotations.
            // Deduplicating the source against itself here would silently change an archive.
            result=source.copy();
            result.name=dest.name;
            for(var page:result.pages.values()){
                report.land+=page.land.size();report.marks+=page.pins.size();
                report.plans+=page.plans.size();report.routes+=page.routes.size();
            }
        }else{
            result=dest.copy();
            source.pages.forEach((dim,page)->combine(result.page(dim),page,report));
        }
        result.archive=dest.archive;
        return new Merge(result,report);
    }
    /** Each difference is staged in a separate snapshot. Existing facts win. */
    private static void combine(Page dest,Page add,Report r){
        add.land.forEach((key,cell)->{
            var prior=dest.land.putIfAbsent(key,cell);
            if(prior==null){r.land++;return;}
            long combined=prior.height();
            // Legacy impressions have no heights. Fill gaps only where the biome stamp agrees.
            if(prior.tile().equals(cell.tile())&&combined!=cell.height()){
                for(int bit=0;bit<64;bit+=16)if((short)(combined>>>bit)==ReliefField.NO_HEIGHT){
                    long mask=0xffffL<<bit;
                    combined=combined&~mask|cell.height()&mask;
                }
            }
            if(combined!=prior.height()){
                dest.land.put(key,new Terrain(prior.tile(),combined));r.land++;
            }else r.known++;
        });
        var aliases=new HashMap<UUID,UUID>();
        for(var plan:add.plans.values()){
            var old=dest.plans.values().stream().filter(plan::same).findFirst().orElse(null);
            if(old!=null){aliases.put(plan.id,old.id);r.known++;continue;}
            if(dest.plans.values().stream().anyMatch(a->a.title.equalsIgnoreCase(plan.title)))r.conflict(plan.title);
            UUID id=dest.plans.containsKey(plan.id)?UUID.randomUUID():plan.id;
            dest.plans.put(id,plan.copy(id));aliases.put(plan.id,id);r.plans++;
        }
        for(var original:add.pins.values()){
            var pin=original.identity(original.id(),aliases.getOrDefault(original.plan(),NONE));
            if(dest.pins.values().stream().anyMatch(pin::same)){r.known++;continue;}
            if(dest.pins.values().stream().anyMatch(o->o.title().equalsIgnoreCase(pin.title())||o.x()==pin.x()&&o.z()==pin.z()))r.conflict(pin.title());
            var key=dest.pins.containsKey(pin.id())?UUID.randomUUID():pin.id();
            dest.pins.put(key,pin.identity(key,pin.plan()));r.marks++;
        }
        for(var route:add.routes.values()){
            // A seal is a single issued chain. Never use undisclosed stops for a content comparison.
            var earlier=dest.routes.get(route.id());
            if(route.sealed()&&earlier!=null&&earlier.sealed()){
                if(earlier.stage()<route.stage()){
                    dest.routes.put(route.id(),route);r.routes++;r.advanced++;
                }else r.known++;
                continue;
            }
            if(!route.sealed()&&dest.routes.values().stream().anyMatch(route::same)){r.known++;continue;}
            if(dest.routes.values().stream().anyMatch(o->o.title().equalsIgnoreCase(route.title())))r.conflict(route.title());
            var key=dest.routes.containsKey(route.id())?UUID.randomUUID():route.id();
            dest.routes.put(key,route.key(key));r.routes++;
        }
        check(dest.fits(),"В книге мало места. Выбери другую");
    }
    private Transfers(){}
}
