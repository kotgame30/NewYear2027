package northatlas.mixin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import northatlas.SkillEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(ItemStack.class)
abstract class SkillToolMixin {
    @ModifyVariable(method="hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V",
          at=@At("HEAD"),argsOnly=true,ordinal=0)
    private int frostPreserve(int amount,int ignored,ServerLevel world,ServerPlayer p,java.util.function.Consumer<?> onBreak){
        return SkillEffects.toolDamage(amount,(ItemStack)(Object)this,p);
    }
}
