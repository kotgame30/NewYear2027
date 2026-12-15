package northatlas.mixin;
import net.minecraft.server.level.ServerPlayer;
import northatlas.SkillEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(ServerPlayer.class)
abstract class SkillSprintMixin{
    @ModifyArg(method="checkMovementStatistics",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;causeFoodExhaustion(F)V",ordinal=3),index=0)
    private float frostSprint(float amount){return SkillEffects.sprintExhaustion((ServerPlayer)(Object)this,amount);}
}
