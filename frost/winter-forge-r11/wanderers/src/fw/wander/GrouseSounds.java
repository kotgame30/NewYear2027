package fw.wander;

import net.minecraft.sounds.SoundEvent;

/** Vanilla supports inline SoundEvent holders. The server sends the location,
 * the client resolves it against this mod's sounds.json. No global overrides. */
final class GrouseSounds {
    private static SoundEvent clip(String name){
        return SoundEvent.createVariableRangeEvent(Wanderers.id("capercaillie."+name));
    }
    static final SoundEvent ALERT=clip("alert"), FAN=clip("fan"), PARRY=clip("parry"),
        SABRE=clip("sabre"), HURT=clip("hurt"), FALL=clip("fall");
    private GrouseSounds(){}
}
