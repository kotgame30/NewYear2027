package fw.wander;

import net.minecraft.sounds.SoundEvent;

final class DancerSounds {
    private static SoundEvent clip(String name){
        return SoundEvent.createVariableRangeEvent(Wanderers.id("dancer."+name));
    }
    static final SoundEvent MASK=clip("mask"),
        STEP=clip("step"),
        READY=clip("ready"),
        MOON=clip("moon"),
        SPIN=clip("spin"),
        SUN=clip("sun"),
        BOW=clip("bow"),
        RIPOSTE=clip("riposte"),
        HURT=clip("hurt"),
        FALL=clip("fall");
    private DancerSounds(){}
}
