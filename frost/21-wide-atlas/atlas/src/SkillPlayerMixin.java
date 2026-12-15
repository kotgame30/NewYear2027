package northatlas.mixin;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.EnchantmentMenu;
import northatlas.SkillEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(Player.class)
abstract class SkillPlayerMixin {
    @ModifyArg(method="disableShield",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/ItemCooldowns;addCooldown(Lnet/minecraft/world/item/Item;I)V"),index=1)
    private int frostShieldTime(int ticks){return (Object)this instanceof ServerPlayer p?Math.max(1,ticks-SkillEffects.bonus(p,4)):ticks;}
    @Redirect(method="attack",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean frostPactSweep(LivingEntity target,DamageSource source,float dmg){
        if((Object)this instanceof ServerPlayer p&&target instanceof ServerPlayer ally
             &&SkillEffects.level(p,11)>0&&groundwork.SkillBridge.paired(p,ally))return false;
        return target.hurt(source,dmg);
    }
    @ModifyVariable(method="onEnchantmentPerformed",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private int frostEnchantCost(int levels){
        return (Object)this instanceof ServerPlayer p&&p.containerMenu instanceof EnchantmentMenu&&levels==3&&SkillEffects.level(p,14)==3?2:levels;
    }
    @Redirect(method="attack",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V",ordinal=1))
    private void frostSweepPush(LivingEntity target,double power,double x,double z){
        if((Object)this instanceof ServerPlayer p&&target instanceof ServerPlayer ally
             &&SkillEffects.level(p,11)>0&&groundwork.SkillBridge.paired(p,ally))return;
        target.knockback(power,x,z);
    }
}
