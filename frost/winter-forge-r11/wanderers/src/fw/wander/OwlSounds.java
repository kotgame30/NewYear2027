package fw.wander;

import net.minecraft.sounds.SoundEvent;

final class OwlSounds {
    private static SoundEvent clip(String name){
        return SoundEvent.createVariableRangeEvent(Wanderers.id("owl."+name));
    }
    static final SoundEvent ALERT=clip("alert"), STEP=clip("step"), RAISE=clip("raise"),
        LOCK=clip("lock"), SHOT=clip("shot"), OPEN=clip("open"), CLOSE=clip("close"),
        MARK=clip("mark"), SHATTER=clip("shatter"), BRACE=clip("brace"), BUTT=clip("butt"),
        HURT=clip("hurt"), FALL=clip("fall");
    private OwlSounds(){}
}
