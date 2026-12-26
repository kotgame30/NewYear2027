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

/** One spatial sound per running motor or gate, even behind the listener. No continuous server packets.
 * The loop ends immediately on loss of the machine, load or dimension. */
@EventBusSubscriber(modid=FrostBases.ID, value=Dist.CLIENT)
public final class EngineSound extends AbstractTickableSoundInstance {
    private static final Map<PowerNode,EngineSound> ENGINES = new IdentityHashMap<>();
    private final PowerNode node;
    private final EquipmentSeries.Signal cue;
    private static EquipmentSeries.Signal current(PowerNode n){
        if(n.type().engine())return n.moving()?EquipmentSeries.Signal.ENGINE_WORK:null;
        if(n.type()==PowerType.SLUICE && (n.dial()&PowerNode.FLOWING)!=0)
            return (n.dial()>>11&7)==4?EquipmentSeries.Signal.SLUICE_RETURN:EquipmentSeries.Signal.SLUICE_FILL;
        return null;
    }
    private int age;

    static void watch(PowerNode n) {
        if (current(n)!=null) ENGINES.putIfAbsent(n,null);
    }
    private EngineSound(PowerNode n,EquipmentSeries.Signal event) {
        super(BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.fromNamespaceAndPath(FrostBases.ID,
            n.series().soundPath(event))),SoundSource.BLOCKS,RandomSource.create());
        node=n;cue=event;
        looping=true;
        volume=n.type()==PowerType.SLUICE?.42f:.22f;
        x=n.getBlockPos().getX()+.5;
        y=n.getBlockPos().getY()+.5;
        z=n.getBlockPos().getZ()+.5;
    }
    private static boolean running(Minecraft mc, PowerNode n) {
        return mc.level!=null && mc.player!=null && n.getLevel()==mc.level && !n.isRemoved() && current(n)!=null;
    }
    @Override public void tick() {
        if (!running(Minecraft.getInstance(),node) || current(node)!=cue) stop();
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
            var active=current(n);
            if(loop!=null && active!=loop.cue){sounds.stop(loop);loop=null;entry.setValue(null);}
            boolean hear=running && n.getBlockPos().closerToCenterThan(mc.player.position(),16) &&
                mc.options.getSoundSourceVolume(SoundSource.BLOCKS)>0 &&
                mc.options.getSoundSourceVolume(SoundSource.MASTER)>0;
            if (!hear) {
                if (loop!=null) sounds.stop(loop);
                if (!running) it.remove();
                else entry.setValue(null);
            } else if (loop==null || ++loop.age>10 && loop.age%10==1 && !sounds.isActive(loop)) {
                var sound=new EngineSound(n,active);
                entry.setValue(sound);
                sounds.play(sound);
            }
        }
    }
}
