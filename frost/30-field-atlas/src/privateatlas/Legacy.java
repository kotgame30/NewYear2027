package privateatlas;

import com.mojang.logging.LogUtils;
import hunternif.mc.impl.atlas.core.AtlasData;
import hunternif.mc.impl.atlas.item.AtlasItem;
import hunternif.mc.impl.atlas.marker.MarkersData;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;
import static privateatlas.Folio.*;

/** Only existing server-side stacks and an operator-staged 0.7.x profile can supply legacy facts. */
final class Legacy {
    private static int kind(String type){
        if(type.contains("danger")||type.contains("skull")||type.contains("red_x"))return 2;
        if(type.contains("house")||type.contains("camp"))return 1;
        if(type.contains("mine")||type.contains("cave"))return 4;
        if(type.contains("pick")||type.contains("ore"))return 3;
        return type.contains("chest")?5:0;
    }
    static Folio sheet(ServerPlayer p,ItemStack item){
        if(item.getCount()!=1)return null;
        var dim=p.level().dimension().location();var out=new Folio(true,"Лист");var page=out.page(dim);
        if(RegionSheet.isSheet(item)){
            var copy=RegionSheet.read(item);
            if(copy==null||!dim.equals(copy.dimension()))return null;
            var b=copy.bounds();page.bounds=new Bounds(b.x(),b.z(),b.w(),b.h());
            for(var c:copy.cells())page.land.put(ChunkPos.asLong(b.x()+c.index()%b.w(),b.z()+c.index()/b.w()),new Terrain(c.tile(),NO_HEIGHT));
        }else if(IntelSheet.isSheet(item)){
            var v=IntelSheet.read(item,dim);if(v==null)return null;
            var id=UUID.randomUUID();page.pins.put(id,new Pin(id,kind(v.type().toString()),v.title(),v.x(),v.z(),false,Ink.EMPTY,NONE));
        }else if(RouteSeals.isSheet(item)){
            var r=RouteSeals.legacy(p,item);if(r==null||!r.valid(false))return null;
            page.routes.put(r.id(),r);
        }else return null;
        out.name=Transfers.label(page);return out;
    }
    private static CompoundTag read(Path root,String file)throws IOException{
        Path path=root.resolve(file+".nbt");
        if(!Files.exists(path,LinkOption.NOFOLLOW_LINKS))return null;
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>33554432)throw new IOException("Unexpected legacy file");
        return NbtIo.readCompressed(path,NbtAccounter.create(67108864));
    }
    static Folio bind(ServerPlayer p,ItemStack old,FolioStore store){
        int n=AtlasItem.getAtlasID(old);
        String slot=p.getUUID()+"/"+n;
        var root=p.serverLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("frost-legacy").resolve(slot);
        var original=old.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        var out=new Folio(false,original!=null&&name(original.getString())?original.getString():"Полевой атлас");
        boolean imported=store.imported.contains(slot);
        if(!imported&&!Files.notExists(root,LinkOption.NOFOLLOW_LINKS)
            &&!Files.isRegularFile(root.resolve("APPROVED"),LinkOption.NOFOLLOW_LINKS)){
            p.displayClientMessage(Component.literal("Перенос ещё не подтверждён · старая книга сохранена"),true);
            return null;
        }
        if(imported||!Files.isRegularFile(root.resolve("APPROVED"),LinkOption.NOFOLLOW_LINKS)){
            if(p.isShiftKeyDown())return out;
            String hint=imported?"Эти страницы уже перенесены":"Нужна копия старых страниц";
            p.displayClientMessage(Component.literal(hint+" · Shift + ПКМ начнёт пустую книгу"),true);
            return null;
        }
        try{
            for(var world:p.serverLevel().getServer().getAllLevels()){
                var dim=world.dimension().location();
                var dir=root.resolve("dim-"+Base64.getUrlEncoder().withoutPadding().encodeToString(dim.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                if(!Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS))continue;
                var page=out.page(dim);
                var terrain=read(dir,"terrain-"+n);
                if(terrain!=null){
                    require(terrain.getInt("privateAtlasFormat")==1&&terrain.contains("terrain",Tag.TAG_COMPOUND));
                    var w=AtlasData.fromNbt(terrain.getCompound("terrain"),world.registryAccess()).getWorldData(world.dimension());
                    var h=terrain.getLongArray("reliefSamples");require(h.length%2==0);
                    var heights=new HashMap<Long,Long>();
                    for(int i=0;i<h.length;i+=2)heights.put(h[i],h[i+1]);
                    w.getSeenChunks().forEach((pos,tile)->page.land.put(pos.toLong(),new Terrain(tile,heights.getOrDefault(pos.toLong(),NO_HEIGHT))));
                }
                var marks=read(dir,"atlas-"+n);
                if(marks!=null){
                    require(marks.getInt("privateAtlasFormat")==1&&marks.contains("markers",Tag.TAG_COMPOUND));
                    var data=MarkersData.fromNbt(marks.getCompound("markers"),world.registryAccess());
                    for(var mark:data.getMarkersInWorld(world.dimension())){
                        if(mark.isGlobal())continue;
                        var name=mark.getLabel()==null?"":mark.getLabel().getString();
                        var id=UUID.randomUUID();
                        var pin=new Pin(id,kind(mark.getType().toString()),name.isBlank()?"Место":name,mark.getX(),mark.getZ(),false,Ink.EMPTY,NONE);
                        require(pin.valid());page.pins.put(id,pin);
                    }
                }
                var path=read(dir,"route-"+n);
                if(path!=null){
                    require(path.getInt("format")==1);
                    var stops=new ArrayList<Stop>();var list=path.getList("points",Tag.TAG_COMPOUND);
                    for(int i=0;i<list.size();i++)stops.add(Stop.read(list.getCompound(i)));
                    if(!stops.isEmpty()){
                        var r=new Route(UUID.randomUUID(),"Поход",stops,-1,stops.size());require(r.valid(false));page.routes.put(r.id(),r);
                    }
                }
                var dungeon=read(dir,"dungeon-"+n);
                if(dungeon!=null){var s=survey(dungeon);page.plans.put(s.id,s);}
                require(page.fits());
            }
            require(!out.empty());
            store.imported.add(slot);
            p.displayClientMessage(Component.literal("Старые страницы перенесены в книгу"),true);
            return out;
        }catch(IOException|RuntimeException ex){
            LogUtils.getLogger().warn("Refused 0.7.x migration. The old book and files were preserved.",ex);
            p.displayClientMessage(Component.literal("Не удалось перенести старые страницы. Сверь копию с администратором"),true);
            return null;
        }
    }
    private static BlockPos at(CompoundTag t,CompoundTag row){
        int x=t.getInt("x")+row.getInt("x"),z=t.getInt("z")+row.getInt("z");
        require(position(x,z));return new BlockPos(x,Survey.floor(t.getInt("y"))+row.getInt("f"),z);
    }
    private static Survey survey(CompoundTag t){
        require(t.getInt("v")==1||t.getInt("v")==2);
        var plan=new Survey(UUID.randomUUID(),"Старый чертёж");
        var cells=t.getList("cells",Tag.TAG_COMPOUND);var links=t.getList("links",Tag.TAG_COMPOUND);
        var notes=t.getList("notes",Tag.TAG_COMPOUND);
        for(int i=0;i<cells.size();i++){var c=cells.getCompound(i);plan.cells.put(at(t,c),c.getInt("ink"));}
        for(int i=0;i<notes.size();i++){var c=notes.getCompound(i);plan.notes.put(at(t,c),Ink.read(c));}
        for(int i=0;i<links.size();i++){
            var c=links.getCompound(i);var l=new Survey.Link(at(t,c.getCompound("a")),at(t,c.getCompound("b")));
            if(l.valid())plan.links.add(l);
        }
        require(plan.fits());return Survey.read(plan.tag());
    }
    private Legacy(){}
}
