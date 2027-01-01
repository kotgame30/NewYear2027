package fw.market;

import com.google.gson.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;

/** This sends only visited resident pins or visible actors. No routes, players, ledger or
 * private markers. The original atlas remains the owner of the actual discovery bits. */
final class SiteSync {
    static final List<String> ORDER=List.of("grinch","yeti","crow","walrus","beaver","sable");
    static final Map<UUID,Set<String>> known=new HashMap<>();
    static void clear(){known.clear();}
    static void logout(ServerPlayer p){known.remove(p.getUUID());}
    static void track(ServerPlayer p,net.minecraft.world.entity.Entity e){
        var b=SiteBook.current;if(b==null||!b.ready||b.level!=p.level())return;
        if(!net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals("luckygroundwork"))return;
        var role=ShopRole.identify(e);
        if(role!=null&&role.resident()&&SiteBook.moved(role.face)!=null&&
           known.computeIfAbsent(p.getUUID(),k->new HashSet<>()).add(role.face))sync(p);
    }
    private static int bits(ServerPlayer p){
        try{
            var type=Class.forName("northatlas.AtlasData");
            var of=type.getDeclaredMethod("of",ServerLevel.class);of.setAccessible(true);
            var data=of.invoke(null,p.serverLevel());
            var page=((Map<?,?>)SiteActors.access(data,"pages")).get(p.getUUID());
            return page==null?0:(int)SiteActors.access(page,"seen");
        }catch(ReflectiveOperationException|LinkageError|RuntimeException absent){return 0;}
    }
    static void sync(ServerPlayer p){
        var root=new JsonObject();var arr=new JsonArray();root.add("places",arr);Settlement.wardrobe(root);
        var b=SiteBook.current;
        if(b!=null&&b.ready){
            int seen=bits(p);root.addProperty("roma31",b.roma31);
            if(b.get("beaver").mode().equals("legacy"))root.addProperty("legacyDrive",true);
            for(String id:ORDER){
                var frame=SiteBook.moved(id);
                if(frame==null){
                    if(b.get(id).mode().equals("off")){
                        var off=new JsonObject();off.addProperty("id",id);off.addProperty("off",true);arr.add(off);
                    }
                    continue;
                }
                var point=b.design(frame).actors.getFirst();
                if((seen&(1<<ORDER.indexOf(id)))==0&&!known.getOrDefault(p.getUUID(),Set.of()).contains(id)&&
                   (p.level()!=b.level||p.distanceToSqr(frame.local(point.x(),point.y(),point.z()))>64*64)){
                    // Hide stale question marks until this traveller finds the relocated resident.
                    var off=new JsonObject();off.addProperty("id",id);off.addProperty("off",true);arr.add(off);continue;
                }
                var o=new JsonObject();
                o.addProperty("id",id);o.addProperty("origin",frame.origin().asLong());
                o.addProperty("anchor",frame.anchor().asLong());o.addProperty("yaw",frame.degrees());
                var envelope=b.design(frame).box(frame);
                o.addProperty("low",envelope.low().asLong());o.addProperty("high",envelope.high().asLong());
                o.addProperty("mode",frame.mode());o.addProperty("rev",frame.revision());o.addProperty("design",frame.design());
                o.addProperty("pin",BlockPos.containing(frame.local(point.x(),point.y(),point.z())).asLong());
                arr.add(o);
            }
        }
        Wire.send(p,root.toString());
    }
    static void close(SiteBook b,String id){
        if(!ORDER.contains(id))return;
        var msg=new JsonObject();msg.addProperty("closeDesk",ORDER.indexOf(id));
        for(var p:b.level.players())Wire.send(p,msg.toString());
    }
}
