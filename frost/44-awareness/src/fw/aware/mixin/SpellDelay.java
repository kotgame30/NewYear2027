package fw.aware.mixin;

import fw.aware.Trials11;
import org.spongepowered.asm.mixin.*;

@Mixin(targets="net.minecraft.world.entity.monster.SpellcasterIllager$SpellcasterUseSpellGoal")
abstract class SpellDelay implements Trials11.SpellDelay {
    @Shadow protected int attackWarmupDelay;
    public int frosteye$countdown(){return attackWarmupDelay;}
}
