package fw.wander;

import net.minecraft.sounds.SoundEvent;

final class StagSounds {
    private static SoundEvent clip(String name){
        return SoundEvent.createVariableRangeEvent(Wanderers.id("stag."+name));
    }
    static final SoundEvent ALERT=clip("alert"), STEP=clip("step"), DRAW=clip("draw"),
        LOCK=clip("lock"), LOOSE=clip("loose"), GATHER=clip("gather"), FAN=clip("fan"),
        VOLLEY=clip("volley"), BRACE=clip("brace"), BUTT=clip("butt"),
        HURT=clip("hurt"), FALL=clip("fall");
    private StagSounds(){}
}
