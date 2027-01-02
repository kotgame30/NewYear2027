package fw.market;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import static fw.market.SitePlan.*;

/** Only warm() may request terrain. Validation never generates a chunk, places a block,
 * moves an entity, signs a receipt or scans a player's equipment. */
final class SiteCheck {
    private static final TicketType<ChunkPos> WARM=TicketType.create("frostmarket_preview",
        Comparator.comparingLong(ChunkPos::toLong),1200);
    record Candidate(SiteFrame frame,String csv,Course road,Box box){
        String id(){return frame.id();}
    }
    final SiteBook book;
    final ServerLevel level;
    final Territory.Check bases;
    final Set<ChunkPos> chunks=new LinkedHashSet<>();
    final Map<String,Candidate> proposed=new LinkedHashMap<>();
    private final Map<String,List<AABB>> others=new LinkedHashMap<>();
    private final Map<String,Course> existingRoads=new HashMap<>();
    SiteCheck(SiteBook book){this.book=book;level=book.level;bases=Territory.bases(level,true);}
    static void chunkRange(Set<ChunkPos> out,Box box,int margin)throws IOException{
        int x0=(box.low().getX()-margin)>>4,x1=(box.high().getX()+margin)>>4;
        int z0=(box.low().getZ()-margin)>>4,z1=(box.high().getZ()+margin)>>4;
        if((long)(x1-x0+1)*(z1-z0+1)>128)throw new IOException("Слишком большая область");
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)out.add(new ChunkPos(x,z));
    }
    static List<Box> segments(Course road){
        var out=new ArrayList<Box>();
        // A 10 m bounding box across a hairpin can fill the space between
        // arms of the road. Keep the 4 m margin around every sample and the
        // same half-block resolution. Tighten only the boxes on curves.
        for(double s=0;s<road.length;s+=10){
            var a=BlockPos.containing(road.at(s).pos());var b=Box.between(a,a);
            for(double k=s+.5;k<=s+10;k+=.5)b=b.include(BlockPos.containing(road.at(Math.min(k,road.length)).pos()));
            if(b.low().getX()==b.high().getX()||b.low().getZ()==b.high().getZ()){
                out.add(new Box(b.low().offset(-4,-2,-4),b.high().offset(4,4,4)));
                continue;
            }
            for(double k=s;k<s+10&&k<road.length;k+=2){
                var p=BlockPos.containing(road.at(k).pos());var bend=Box.between(p,p);
                for(double d=k+.5;d<=k+2;d+=.5)
                    bend=bend.include(BlockPos.containing(road.at(Math.min(d,road.length)).pos()));
                out.add(new Box(bend.low().offset(-4,-2,-4),bend.high().offset(4,4,4)));
            }
        }
        return out;
    }
    static List<Box> areas(Candidate c){return c.road()==null?List.of(c.box()):segments(c.road());}
    Candidate candidate(SiteFrame frame,String csv)throws IOException{
        String id=frame.id();
        if(frame.road()){
            var route=book.path(frame,csv);
            if(route==null)return new Candidate(frame,csv,null,Box.between(frame.anchor(),frame.anchor()));
            return new Candidate(frame,csv,route,route.box());
        }
        return new Candidate(frame,"",null,book.design(frame).box(frame));
    }
    void add(SiteFrame frame,String csv)throws IOException{
        var old=book.get(frame.id());
        if(frame.same(old)&&(!frame.road()||SiteBook.custom(book.document.getCompound("sites").getCompound(frame.id())).equals(csv)))return;
        if(book.roma31&&frame.road()&&!frame.mode().equals("off")&&RoadLine.index(frame)<0)
            throw new IOException("Для этой карты нужна съёмка соответствующего участка линии. Старые зимники отключены.");
        Candidate c=candidate(frame,csv);
        if(!frame.mode().equals("off")){
            for(var area:areas(c)){
                edges(area,c.id());chunkRange(chunks,area,0);
            }
        }
        if(!old.mode().equals("off")&&!old.road())chunkRange(chunks,book.box(old),0);
        proposed.put(frame.id(),c);
        if(chunks.size()>128)throw new IOException("Более 128 чанков. Раздели перенос на участки.");
    }
    private void edges(Box box,String id)throws IOException{
        if(box.low().getY()<=level.getMinBuildHeight()||box.high().getY()+1>=level.getMaxBuildHeight()||
           !level.getWorldBorder().isWithinBounds(box.low())||!level.getWorldBorder().isWithinBounds(box.high()))
            throw new IOException(id+" вне границ мира · "+box.line());
    }
    int warm(){
        for(var c:chunks)level.getChunkSource().addRegionTicket(WARM,c,2,c);
        return chunks.size();
    }
    void requireChunks()throws IOException{
        for(var c:chunks)if(!level.hasChunk(c.x,c.z)||!level.areEntitiesLoaded(c.toLong()))
            throw new IOException("Чанк "+c.x+" "+c.z+" ещё не загружен. Сначала sites warm, затем повтори check.");
    }
    private void exclude(String id,Box box){others.computeIfAbsent(id,k->new ArrayList<>()).add(box.area());}
    private void outside(Path path)throws IOException{
        if(Files.notExists(path))return;
        for(String raw:Files.readAllLines(path)){
            String l=raw.replace("\uFEFF","").split("#",-1)[0].strip();if(l.isEmpty())continue;
            String[] a=l.split("\\s+");
            try{
                if(a.length!=7)throw new NumberFormatException();
                int[] v=Arrays.stream(a,1,7).mapToInt(Integer::parseInt).toArray();
                exclude("external."+a[0],Box.between(new BlockPos(v[0],v[1],v[2]),new BlockPos(v[3],v[4],v[5])));
            }catch(NumberFormatException e){throw new IOException("Нельзя прочитать границы · "+path.getFileName());}
        }
    }
    // Survey margins overlap along the old pier road and in the village square.
    // A return to that exact pair of original frames restores
    // a known relationship. A new or external frame is never grandfathered.
    private boolean originalPair(Candidate goal,String other){
        if(!book.original||!goal.frame().mode().equals("legacy")
            ||!goal.frame().same(book.defaults.get(goal.id()))||!book.defaults.containsKey(other))return false;
        var target=proposed.get(other);
        var otherFrame=target==null?book.get(other):target.frame();
        return otherFrame.mode().equals("legacy")&&otherFrame.same(book.defaults.get(other));
    }
    void validate()throws IOException{
        if(proposed.isEmpty())return;
        if(proposed.containsKey("beaver")&&!Boolean.getBoolean("frost.beaver"))throw new IOException("Не включён -Dfrost.beaver=true");
        if(proposed.containsKey("walrus")&&!Boolean.getBoolean("frost.walrus"))throw new IOException("Не включён -Dfrost.walrus=true");
        if(!Ledger.idle()||Ledger.data().contains("settling")||!Ledger.data().getCompound("disputed").isEmpty())
            throw new IOException("Сначала сверить незакрытое изменение инвентаря");
        if(Files.exists(book.root.resolve("frost-death/garage-pending.nbt")))throw new IOException("Гараж сейчас переносится");
        requireChunks();outside(book.root.resolve("frost-death/garage-bounds.txt"));outside(book.dir.resolve("exclusions.txt"));
        for(String id:book.defaults.keySet()){
            var old=book.get(id);
            if(old.mode().equals("off"))continue;
            if(old.road()){
                var path=book.road(id);
                existingRoads.put(id,path);
                for(var a:segments(path))exclude(id,a);
            }
            else exclude(id,book.box(old));
        }
        for(var c:proposed.values()){
            String id=c.id();
            var old=book.get(id);
            if(id.equals(Journey.currentSite())||book.roma31&&c.frame().road()){
                var f=Foma.live;
                if(Journey.leaving()||f!=null&&(Gelik.occupied(f)||f.trunk.busy()||f.guard.danger()||f.dispute.down))
                    throw new IOException("Сначала дождись безопасной стоянки без пассажиров");
            }
            if(!old.road()&&!old.mode().equals("off")){
                SiteActors.checkSource(book,id);
                var b=book.box(old);
                if(c.frame().mode().equals("build")&&b.area().intersects(c.box().area()))
                    throw new IOException(id+" · участки пересекаются. Сначала нужна отдельная площадка.");
            }
            if(c.frame().mode().equals("off"))continue;
            for(var zone:areas(c)){
                for(var entry:others.entrySet()){
                    if(id.equals(entry.getKey())||originalPair(c,entry.getKey()))continue;
                    var area=zone.area();
                    for(var a:entry.getValue()){
                        if(!a.intersects(area))continue;
                        var other=entry.getKey();
                        if(existingRoads.containsKey(other)&&RoadLine.junction(c.frame(),c.road(),book.get(other),
                                existingRoads.get(other),area,a))continue;
                        var next=proposed.get(other);
                        if(next!=null&&RoadLine.junction(c.frame(),c.road(),next.frame(),next.road(),area,a))continue;
                        throw new IOException(id+" · пересечение с "+other+" · "+zone.line());
                    }
                }
                if(!level.getEntities((Entity)null,zone.area(),e->!e.isSpectator()&&!SiteActors.belongs(id,e)).isEmpty())
                    throw new IOException(id+" · в границах есть игрок, существо, груз или транспорт · "+zone.line());
            }
            if(c.road()!=null)checkRoad(c);else checkBuilding(c);
            for(var area:areas(c))exclude(id,area);
        }
    }
    void reserve(BlockPos p)throws IOException{
        if(groundwork.Groundwork.protects(level,p)||bases.blocked(p))throw bad("Защита участка или база",p);
        String reason=Parking.blocked(p);if(reason!=null)throw bad(reason,p);
    }
    private void checkRoad(Candidate c)throws IOException{
        Course road=c.road();
        Set<BlockPos> seen=new HashSet<>();
        for(var stop:road.stops){
            String issue=Parking.check(level,stop,true);
            if(issue!=null&&!c.frame().mode().equals("legacy"))throw bad("Стоянка · "+issue,stop.pos());
        }
        if(road.profiled){
            var survey=Course.survey(level);
            for(double d=0;d<road.length;d+=.05){
                var p=road.at(d);
                var risk=survey.clearance(p);
                if(risk!=Course.Risk.CLEAR)throw bad("Коридор Гелика · "+c.id()+" · "+
                    (int)d+" м · "+risk,BlockPos.containing(p.pos()));
            }
        }
        for(double d=0;d<=road.length;d+=.3){
            var pt=road.at(d);
            if(!Course.loaded(level,pt))throw new IOException("Нет чанков трассы у "+(int)d+" м");
            if(!road.profiled&&Course.safety(level,pt,null,false)!=Course.Risk.CLEAR)throw new IOException("Препятствие или нет опоры на "+(int)d+" м · "+c.box().line());
            for(int x=-2;x<=2;x++)for(int z=-3;z<=3;z++){
                var foot=BlockPos.containing(pt.local(x,z));
                if(!seen.add(foot))continue;
                for(int y=-1;y<3;y++){
                    BlockPos p=foot.above(y);
                    reserve(p);if(level.getBlockEntity(p)!=null)throw bad("Механизм или контейнер на пути",p);
                }
            }
        }
        if(c.frame().design().equals(VERSION)){
            var side=book.paths.get(c.id()).bypass();
            if(side!=null){
                Course pass=side.place(c.frame());
                for(double d=Course.FORK;d<Math.min(pass.length,Course.MERGE+2);d+=.25){
                    var p=pass.at(d);
                    if(!Course.loaded(level,p)||Course.safety(level,p,null,false)!=Course.Risk.CLEAR)
                        throw new IOException("Нет свободного объезда на "+(int)d+" м");
                }
            }
        }
    }
    static IOException bad(String what,BlockPos p){return new IOException(what+" · "+p.toShortString());}
    static boolean clear(BlockState s){return s.isAir()||s.is(Blocks.SNOW)||s.is(Blocks.SHORT_GRASS)||s.is(Blocks.FERN);}
    // A natural shore need not contain a straight one-block causeway across
    // the whole harbour. Keep solid footing; bridge only water and thin ice.
    static boolean shore(SiteFrame f,BlockPos local,ServerLevel level,BlockPos pos,BlockState s){
        return f.id().equals("walrus")&&NorthHouses.VERSION.equals(f.design())
            &&local.getY()==-1&&(local.getZ()==-2||
                local.getX()>=6&&local.getZ()>=-3&&local.getZ()<=-1)
            &&s.getFluidState().isEmpty()&&!s.is(Blocks.ICE)&&s.isFaceSturdy(level,pos,Direction.UP);
    }
    static boolean water(BlockState s){return s.is(Blocks.WATER)&&s.getFluidState().isSource();}
    void checkBuilding(Candidate c)throws IOException{
        var f=c.frame();var h=book.design(f);var box=c.box();
        boolean pier=f.id().equals("walrus")&&!NorthHouses.DRY.equals(f.design()),bind=f.mode().equals("bind"),legacy=f.mode().equals("legacy");
        Grove grove=Grove.active(f)?new Grove(book,f):null;
        if(legacy)return; // A rollback checks the exact released cells and the old sockets separately.
        for(int x=box.low().getX();x<=box.high().getX();x++)for(int z=box.low().getZ();z<=box.high().getZ();z++){
            var under=new BlockPos(x,box.low().getY()-1,z);
            if(!pier&&!bind){
                var ground=level.getBlockState(under);
                if(!ground.isFaceSturdy(level,under,Direction.UP)||!ground.getFluidState().isEmpty()||level.getBlockEntity(under)!=null)
                    throw bad("Нужна ровная площадка на Y="+under.getY()+" · "+box.line(),under);
                reserve(under);
            }
            for(int y=box.low().getY();y<=box.high().getY();y++){
                var p=new BlockPos(x,y,z);
                reserve(p);
                var s=level.getBlockState(p);var local=f.source(p).subtract(f.origin());
                var target=h.cells.getOrDefault(local,Blocks.AIR.defaultBlockState());
                boolean mooring=pier&&local.getZ()==-2;
                if(level.getBlockEntity(p)!=null){
                    if(!bind||!SiteMove.harmless(level,p)||!s.is(target.getBlock()))
                        throw bad("Чужой контейнер или механизм",p);
                }
                if(pier&&local.getZ()>=2&&local.getZ()<=3&&local.getX()>=-2&&local.getX()<=0&&local.getY()>=-3&&local.getY()<=-1){
                    if(!water(s)&&!(local.getY()==-1&&s.is(Blocks.ICE))&&!(bind&&s.is(Blocks.CHEST)&&target.is(Blocks.CHEST)))
                        throw bad("Нужно три блока воды под лункой",p);
                }
                if(bind){
                    if((h.core.contains(local)||target.hasBlockEntity()||target.is(Blocks.BARRIER))&&
                      !SiteMove.similar(h.turn(target,f),s))throw bad("Не совпадает опора · "+target.getBlock(),p);
                    if(target.isAir()&&h.cells.containsKey(local)&&!clear(s))throw bad("Перекрыт проход",p);
                }else if(pier&&local.getY()<0){
                    if(shore(f,local,level,p,s))continue;
                    if(NorthHouses.VERSION.equals(f.design())&&!h.cells.containsKey(local))continue;
                    // A pier is not permission to excavate below the water.
                    if(h.cells.containsKey(local)&&!clear(s)&&!water(s)&&!s.is(Blocks.ICE)&&!s.equals(h.turn(target,f)))
                        throw bad("Занята опора причала",p);
                    if(mooring&&!NorthHouses.VERSION.equals(f.design())||local.getY()<=-4)continue;
                    if(local.getY()==-1&&!water(s)&&!s.is(Blocks.ICE))throw bad("Нет воды под причалом",p);
                }else if(grove!=null)grove.witness(p,s);
                else if(!clear(s))throw bad("Занята площадка или низкий потолок · "+box.line(),p);
            }
        }
        if(grove!=null)grove.verify();
        for(var access:h.access){
            BlockPos foot=f.anchor().offset(access.rotate(f.spin()));
            if(!level.getBlockState(foot.below()).isFaceSturdy(level,foot.below(),Direction.UP)||
                !level.getBlockState(foot.below()).getFluidState().isEmpty())throw bad("Нет сухого входа",foot);
            for(int k=0;k<4;k++)if((grove==null||!box.has(foot.above(k)))&&!clear(level.getBlockState(foot.above(k))))throw bad("Нужен просвет для подхода верхом",foot);
        }
        if(bind){
            for(var socket:h.actors){
                var foot=BlockPos.containing(f.local(socket.x(),socket.y(),socket.z()));
                if(!clear(level.getBlockState(foot.above())))throw bad("Высота над персонажем",foot);
                if(clear(level.getBlockState(foot))&&level.getBlockState(foot.below()).getCollisionShape(level,foot.below()).isEmpty())
                    throw bad("Нет пола под персонажем",foot);
            }
            if(f.id().equals("sable"))for(int x=-2;x<=2;x++)for(int y=0;y<2;y++)
                if(!clear(level.getBlockState(f.local(x,y,-1))))throw bad("Путь к полке перекрыт",f.local(x,y,-1));
        }
    }
}
