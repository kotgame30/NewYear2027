package fw.aware;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/** Binary bridge for interrupting vanilla spellcasters. The melee and weapon mixins share these interfaces. */
public final class Trials11 {
    private Trials11(){}
    // Protected enum, public setter. Keep the narrowed access in one uninstantiated bridge.
    public abstract static class Chants extends net.minecraft.world.entity.monster.SpellcasterIllager {
        private Chants(EntityType<? extends net.minecraft.world.entity.monster.SpellcasterIllager> type,net.minecraft.world.level.Level l){super(type,l);}
        public static void reset(net.minecraft.world.entity.monster.SpellcasterIllager caster){caster.setIsCastingSpell(IllagerSpell.NONE);}
    }
    public interface Voice {
        int frosteye$windup(boolean interrupt);
    }
    public interface SpellDelay { int frosteye$countdown(); }
    static boolean sever(ServerPlayer p,LivingEntity x){
        return x instanceof Voice v&&v.frosteye$windup(true)>0;
    }
}
