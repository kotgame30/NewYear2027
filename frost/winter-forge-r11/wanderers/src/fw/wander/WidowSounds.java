package fw.wander;

import net.minecraft.sounds.SoundEvent;

final class WidowSounds {
    private static SoundEvent clip(String name){
        return SoundEvent.createVariableRangeEvent(Wanderers.id("widow."+name));
    }
    static final SoundEvent WAKE=clip("wake"),
        CAST=clip("cast"),
        SPLIT=clip("split"),
        RETURN=clip("return"),
        SHATTER=clip("shatter"),
        LUNGE=clip("lunge"),
        STAB=clip("stab"),
        HURT=clip("hurt"),
        FALL=clip("fall");
    private WidowSounds(){}
}
