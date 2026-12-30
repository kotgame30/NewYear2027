package frostbases.client;

import frostbases.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.client.sounds.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/** Attenuate only nearby one-shot world sounds through an actual panel face.
 * Never wrap tickable instances, voice chat, music or UI events. Multiple layers don't stack. */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class Baffles {
    @SubscribeEvent public static void played(PlaySoundEvent event) {
        var sound=event.getSound();
        if (sound==null || sound instanceof TickableSoundInstance || sound instanceof Quiet ||
                sound.isRelative() || sound.isLooping() || sound.getAttenuation()==SoundInstance.Attenuation.NONE ||
                sound.getSource()!=SoundSource.BLOCKS && sound.getSource()!=SoundSource.PLAYERS) return;
        var mc=Minecraft.getInstance();
        if (!mc.isSameThread() || mc.level==null || mc.player==null) return;
        var heard=atListener(mc,sound);
        if(heard!=sound)event.setSound(heard);
    }
    static SoundInstance atListener(Minecraft mc,SoundInstance sound){
        Vec3 ear=mc.gameRenderer.getMainCamera().getPosition();
        Vec3 source=new Vec3(sound.getX(),sound.getY(),sound.getZ());
        return between(mc.level,ear,source)?new Quiet(sound,.38f):sound;
    }

    public static boolean between(Level world,Vec3 ear,Vec3 source) {
        double d=ear.distanceToSqr(source);
        if (d<.5 || !(d<=32*32)) return false;
        return BlockGetter.traverseBlocks(ear,source,world,(w,p)->{
            if (w instanceof net.minecraft.client.multiplayer.ClientLevel view ?
                !DeviceMix.loaded(view,p):!w.hasChunkAt(p))return Boolean.FALSE;
            var state=w.getBlockState(p);
            if (Fort.acoustic(state) && state.getShape(w,p).clip(ear,source,p)!=null) return Boolean.TRUE;
            return null;
        },w->Boolean.FALSE);
    }

    static SoundInstance attenuate(SoundInstance source,float scale){
        return new Quiet(source,scale);
    }
    private record Quiet(SoundInstance delegate,float scale) implements SoundInstance {
        @Override public ResourceLocation getLocation() { return delegate.getLocation(); }
        @Override public WeighedSoundEvents resolve(SoundManager manager) { return delegate.resolve(manager); }
        @Override public Sound getSound() { return delegate.getSound(); }
        @Override public SoundSource getSource() { return delegate.getSource(); }
        @Override public boolean isLooping() { return delegate.isLooping(); }
        @Override public boolean isRelative() { return delegate.isRelative(); }
        @Override public int getDelay() { return delegate.getDelay(); }
        @Override public float getVolume() { return delegate.getVolume()*scale; }
        @Override public float getPitch() { return delegate.getPitch(); }
        @Override public double getX() { return delegate.getX(); }
        @Override public double getY() { return delegate.getY(); }
        @Override public double getZ() { return delegate.getZ(); }
        @Override public Attenuation getAttenuation() { return delegate.getAttenuation(); }
    }
}
