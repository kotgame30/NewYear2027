package groundwork;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The journey belongs to this reader for this session. No cursor is saved in the book. */
@EventBusSubscriber(modid="luckygroundwork")
public final class AtlasGuide {
    private static final WeakHashMap<ServerPlayer,Journey> active=new WeakHashMap<>();
    private record Point(int x,int z,String label) {
        static Point read(CompoundTag pin) {
            return new Point(pin.getInt("x"),pin.getInt("z"),pin.getString("label"));
        }
    }

    private static final class Journey {
        final UUID id;
        final int mode;
        final List<Point> route;
        int next;
        Journey(UUID id,int mode,List<Point> route) {
            this.id=id;
            this.mode=mode;
            this.route=route;
        }
    }

    static void start(ServerPlayer p,UUID id,int direction,int x,int z) {
        if (!id.equals(AtlasItem.id(p.getMainHandItem())) || !AtlasItem.allowed(p)) return;
        if (direction==0) {
            stop(p);
            return;
        }
        var page=AtlasLibrary.get(p.serverLevel()).packet(id,false);
        if (page==null || page.contains("stage")!=(direction==3)) return;
        List<Point> route;
        if (direction==2) {
            if (x<0 || z<0 || x>=AtlasLibrary.SIZE || z>=AtlasLibrary.SIZE) return;
            var target=new Point(x,z,"");
            var pins=page.getList("pins",Tag.TAG_COMPOUND);
            for (int i=0;i<pins.size();i++) {
                var point=Point.read(pins.getCompound(i));
                if (point.x==x && point.z==z) { target=point; break; }
            }
            route=List.of(target);
        } else if (direction==1 || direction==-1) {
            route=route(page,direction);
            if (route.isEmpty()) return;
        } else if (direction==3) route=List.of();
        else return;
        var journey=new Journey(id,direction,route);
        active.put(p,journey);
        update(p,journey,page);
    }

    private static List<Point> route(CompoundTag page,int direction) {
        var pins=page.getList("pins",Tag.TAG_COMPOUND);
        var path=new ArrayList<Point>();
        for (int i=0;i<pins.size();i++) {
            var pin=pins.getCompound(direction==1 ? i : pins.size()-1-i);
            if (pin.getInt("kind")==5) path.add(Point.read(pin));
        }
        return path;
    }

    @SubscribeEvent public static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p) tick(p);
    }

    @SubscribeEvent public static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) active.remove(p);
    }

    static void tick(ServerPlayer p) {
        var journey=active.get(p);
        if (journey==null) return;
        if (!journey.id.equals(AtlasItem.id(p.getMainHandItem())) || !AtlasItem.allowed(p)) {
            stop(p);
            return;
        }
        if (p.tickCount%10!=0) return;
        var page=AtlasLibrary.get(p.serverLevel()).packet(journey.id,false);
        if (page==null || (Math.abs(journey.mode)==1 && !journey.route.equals(route(page,journey.mode)))) {
            stop(p);
            return;
        }
        update(p,journey,page);
    }

    private static void update(ServerPlayer p,Journey journey,CompoundTag page) {
        int x=AtlasLibrary.cellX(p.getBlockX()), z=AtlasLibrary.cellZ(p.getBlockZ());
        if (journey.mode==3) {
            // Only AtlasItem can open the next seal. Never calculate a future leg here.
            if (!page.contains("stage")) { stop(p); return; }
            var pins=page.getList("pins",Tag.TAG_COMPOUND);
            int n=page.getInt("stage"), total=page.getInt("stages");
            if (pins.isEmpty() || n<1 || n>total) { stop(p); return; }
            var point=Point.read(pins.getCompound(pins.size()-1));
            AtlasNetwork.bearing(p,journey.id,point.x-x,point.z-z,n,total,
                point.label.isBlank() ? "Печать" : point.label);
            return;
        }
        if (page.contains("stage")) { stop(p); return; }
        while (journey.next<journey.route.size()) {
            var point=journey.route.get(journey.next);
            if (point.x!=x || point.z!=z) {
                AtlasNetwork.bearing(p,journey.id,point.x-x,point.z-z,journey.next+1,journey.route.size(),
                    point.label.isBlank() ? (journey.mode==2 ? "Цель" : "Путь") : point.label);
                return;
            }
            journey.next++;
        }
        finish(p);
    }

    private static void finish(ServerPlayer p) {
        stop(p);
        p.displayClientMessage(Component.literal("Атлас  ·  Путь пройден"),true);
    }

    private static void stop(ServerPlayer p) {
        var previous=active.remove(p);
        if (previous!=null) AtlasNetwork.bearing(p,previous.id,0,0,0,0,"");
    }
}
