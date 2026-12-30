package fw.aware.mixin;

import fw.aware.Trials11;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;

@Mixin(SpellcasterIllager.class)
abstract class InterruptCast extends AbstractIllager implements Trials11.Voice {
    @Shadow protected int spellCastingTickCount;
    protected InterruptCast(EntityType<? extends AbstractIllager> type,Level level){super(type,level);}
    public int frosteye$windup(boolean interrupt){
        if(spellCastingTickCount<=0||level().isClientSide())return 0;
        for(var goal:goalSelector.getAvailableGoals()){
            if(!goal.isRunning()||!(goal.getGoal() instanceof Trials11.SpellDelay cast))continue;
            int left=cast.frosteye$countdown();
            if(left>0&&interrupt){
                goal.stop();spellCastingTickCount=0;
                Trials11.Chants.reset((SpellcasterIllager)(Object)this);
            }
            return left;
        }
        return 0;
    }
}
