package frostbases.client;

import frostbases.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;

/** A single local performer. No server event or sound registration. Its
 * recorded gain is already set in the optional pack. Only fade here. */
final class PrivateClip extends AbstractTickableSoundInstance {
    // The first step can land in the same mixer quantum as the alert.
    // Five levels from 80% to zero leave four full 50 ms intervals.
    private static final int FADE_STEPS=5;
    final BlockEntity prop;
    final int reach;
    final boolean music;
    private final float gain;
    private final boolean mechanical;
    private final StationMenu window;
    private int fade=-1,age;

    PrivateClip(ResourceLocation event,BlockEntity prop,int reach,float gain,boolean music,
                StationMenu window){
        super(SoundEvent.createVariableRangeEvent(event),music?SoundSource.RECORDS:SoundSource.BLOCKS,RandomSource.create());
        this.prop=prop;
        this.reach=reach;
        this.music=music;
        mechanical=event.getPath().equals(EquipmentSeries.Cue.PANIC.path()) ||
            event.getPath().equals(EquipmentSeries.Cue.FREEZE.path());
        this.window=window;
        this.gain=gain;
        pitch=1;
        volume=gain;
        // A stereo sting stays centred. Mono parts and subtitles originate
        // at the actual block, also for the manual sound replacement slots.
        var at=prop.getBlockPos().getCenter();
        x=at.x;y=at.y;z=at.z;
        if(music){
            relative=true;x=y=z=0;
            attenuation=SoundInstance.Attenuation.NONE;
        }
    }
    void hush(){if(fade<0)fade=FADE_STEPS;}
    boolean ended(Minecraft mc){
        return isStopped() || ++age>4 && !mc.getSoundManager().isActive(this);
    }

    @Override public void tick(){
        var mc=Minecraft.getInstance();
        if(mc.level!=prop.getLevel() || mc.player==null || prop.isRemoved()){stop();return;}
        if(fade<0 && (!(mechanical?LocalSound.enabled():TheatreCues.allowed(prop)) || !(music?TheatreCues.nearby(prop,reach):TheatreCues.visible(prop,reach)) ||
            window!=null && (mc.player.containerMenu!=window || !(mc.screen instanceof StationScreen) ||
                !window.panel.getBoolean("owner") || !window.panel.getBoolean("live") || !window.panel.getBoolean("on") ||
                window.type==PowerType.VIEWER && !window.panel.contains("rgb")) ||
            music && (!(prop instanceof Node n) || n.display()!=Node.Display.NORMAL ||
                mc.screen!=null && !(mc.player.containerMenu instanceof Panel))))hush();
        if(fade>0){
            fade--;
            volume=gain*fade/FADE_STEPS;
            if(fade==0)stop();
        }
    }
}
