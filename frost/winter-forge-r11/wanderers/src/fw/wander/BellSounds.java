package fw.wander;

import net.minecraft.sounds.SoundEvent;

/** The three peals already carry the pitch and dynamics of each wave. */
final class BellSounds {
    private static SoundEvent clip(String name){
        return SoundEvent.createVariableRangeEvent(Wanderers.id("bell."+name));
    }
    static final SoundEvent STEP=clip("step"), LIFT=clip("lift"), CRUSH=clip("crush"),
        HURT=clip("hurt"), FALL=clip("fall");
    private static final SoundEvent[] PEALS={clip("toll1"),clip("toll2"),clip("toll3")};
    static SoundEvent peal(int index){return PEALS[index];}
    private BellSounds(){}
}
