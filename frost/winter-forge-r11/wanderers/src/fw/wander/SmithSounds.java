package fw.wander;

import net.minecraft.sounds.SoundEvent;

final class SmithSounds {
    private static SoundEvent clip(String name){
        return SoundEvent.createVariableRangeEvent(Wanderers.id("smith."+name));
    }
    static final SoundEvent ALERT=clip("alert"), STEP=clip("step"), STOKE=clip("stoke"),
        LIFT=clip("lift"), SWING=clip("swing"), CRUSH=clip("crush"),
        REMOVE=clip("remove"), SET=clip("set"), HURT=clip("hurt"), FALL=clip("fall");
    private static final SoundEvent[] FORGE={clip("forge1"),clip("forge2"),clip("forge3")};
    static SoundEvent impact(int gem){return FORGE[gem%3];}
    private SmithSounds(){}
}
