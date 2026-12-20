package fw.stitch;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod("stitch")
public final class Stitch {
    static final org.slf4j.Logger LOG=LogUtils.getLogger();
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,"stitch");
    private static final DeferredHolder<Item,StitchWeapon> WEAPON=ITEMS.register("scissors",StitchWeapon::new);
    public static Item item(){return WEAPON.get();}
    private static ServerLevel scene;

    // Explicit organizer opt-in. The Lodge party never loads the encounter.
    public static boolean campaign(net.minecraft.server.MinecraftServer server) {
        return server.isDedicatedServer() && !Boolean.getBoolean("frost.lodge")
            && Boolean.getBoolean("frost.magpie");
    }
    static boolean active(ServerLevel level) {
        return scene!=null && scene.getServer()==level.getServer()
            && (level==scene || level.dimension()==Level.NETHER || level.dimension()==Level.END)
            && !groundwork.Integrated.freezes(level);
    }
    public Stitch(IEventBus mod){
        ITEMS.register(mod);
        mod.addListener(StitchSync::register);
        var bus=NeoForge.EVENT_BUS;
        bus.addListener((ServerStartedEvent e)->{ if(campaign(e.getServer())) scene=e.getServer().overworld(); });
        bus.addListener((ServerStoppedEvent e)->scene=null);
        new Combat(bus);
    }
}
