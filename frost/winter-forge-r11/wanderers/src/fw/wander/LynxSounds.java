package fw.wander;

import net.minecraft.sounds.SoundEvent;

final class LynxSounds {
    private static SoundEvent clip(String name){
        return SoundEvent.createVariableRangeEvent(Wanderers.id("lynx."+name));
    }
    static final SoundEvent ALERT=clip("alert"), PAW=clip("paw"), FOCUS=clip("focus"),
        BLADE=clip("blade"), POUNCE=clip("pounce"), LAND=clip("land"),
        HURT=clip("hurt"), FALL=clip("fall");
    private static final SoundEvent[] RUNES={clip("rune1"),clip("rune2"),clip("rune3")};
    static SoundEvent rune(int i){return RUNES[i];}
    private LynxSounds(){}
}
