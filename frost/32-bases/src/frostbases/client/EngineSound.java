package frostbases.client;

import frostbases.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** One spatial sound per running motor, even behind the listener. No continuous server packets.
 * The loop ends immediately on loss of the machine, load or dimension. */
@EventBusSubscriber(modid=FrostBases.ID, value=Dist.CLIENT)
public final class EngineSound extends AbstractTickableSoundInstance {
    private static final Map<PowerNode,EngineSound> ENGINES = new IdentityHashMap<>();
    private final PowerNode node;
    private int age;

    static void watch(PowerNode n) {
        if (n.moving()) ENGINES.putIfAbsent(n,null);
    }
    private EngineSound(PowerNode n) {
        super(BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.fromNamespaceAndPath(FrostBases.ID,
            n.series().soundPath(EquipmentSeries.Signal.ENGINE_WORK))),SoundSource.BLOCKS,RandomSource.create());
        node=n;
        looping=true;
        volume=.22f;
        x=n.getBlockPos().getX()+.5;
        y=n.getBlockPos().getY()+.5;
        z=n.getBlockPos().getZ()+.5;
    }
    private static boolean running(Minecraft mc, PowerNode n) {
        return mc.level!=null && mc.player!=null && n.getLevel()==mc.level && !n.isRemoved() && n.moving();
    }
    @Override public void tick() {
        if (!running(Minecraft.getInstance(),node)) stop();
    }
    @SubscribeEvent public static void update(ClientTickEvent.Post event) {
        if (ENGINES.isEmpty()) return;
        var mc=Minecraft.getInstance();
        var sounds=mc.getSoundManager();
        var it=ENGINES.entrySet().iterator();
        while (it.hasNext()) {
            var entry=it.next();
            var n=entry.getKey();
            var loop=entry.getValue();
            boolean running=running(mc,n);
            boolean hear=running && n.getBlockPos().closerToCenterThan(mc.player.position(),16) &&
                mc.options.getSoundSourceVolume(SoundSource.BLOCKS)>0 &&
                mc.options.getSoundSourceVolume(SoundSource.MASTER)>0;
            if (!hear) {
                if (loop!=null) sounds.stop(loop);
                if (!running) it.remove();
                else entry.setValue(null);
            } else if (loop==null || ++loop.age>10 && loop.age%10==1 && !sounds.isActive(loop)) {
                var sound=new EngineSound(n);
                entry.setValue(sound);
                sounds.play(sound);
            }
        }
    }
}
