package luckyprobe;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

@Mod("frostroutes")
public final class RouteProbe {
    public RouteProbe() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::check);
    }

    private void check(ServerStartedEvent event) {
        var server=event.getServer();
        if (!Boolean.getBoolean("frost.routeFixture") || !server.isDedicatedServer()
            || !"127.0.0.1".equals(server.getLocalIp()) || !Files.isRegularFile(Path.of("routes-fixture"))) return;
        try {
            var world=server.overworld();
            var root=server.getWorldPath(LevelResource.ROOT);
            var rows=Files.readAllLines(root.resolve("lucky-sites.tsv"));
            var start=world.getSharedSpawnPos();
            if(world.getSeed()!=20270101L || world.getWorldBorder().getSize()!=1700 || rows.size()!=289
                || start.getX()!=1680 || start.getZ()!=-1571 || !root.normalize().endsWith("Frost1211"))
                throw new IllegalStateException("Expected a fresh FROST WAR map");
            long started=System.nanoTime();
            LuckyRoutes.check(world,start,rows);
            System.out.printf("FROST ROUTES PASS elapsedMs=%d%n",(System.nanoTime()-started)/1_000_000);
        } catch(Exception failure) {
            System.err.println("FROST ROUTES FAILED "+failure);
            failure.printStackTrace();
        } finally {
            server.halt(false);
        }
    }
}
