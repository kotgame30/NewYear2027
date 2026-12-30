package fw.aware.mixin;

import fw.aware.Trail;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import northatlas.SurvivalSkills;

@Mixin(value=Player.class,remap=false)
abstract class TrailFood {
    // Movement statistics and jump exhaustion are separate vanilla call sites.
    @ModifyArg(method="jumpFromGround",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/player/Player;causeFoodExhaustion(F)V"),index=0,require=2)
    private float frosteye$jump(float raw){
        return (Object)this instanceof ServerPlayer p ? raw*(100-5*SurvivalSkills.level(p,SurvivalSkills.RATION))/100f : raw;
    }
    @Inject(method="eat(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/food/FoodProperties;)Lnet/minecraft/world/item/ItemStack;",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/food/FoodData;eat(Lnet/minecraft/world/food/FoodProperties;)V",shift=At.Shift.AFTER))
    private void frosteye$saturate(Level world,ItemStack stack,FoodProperties food,CallbackInfoReturnable<ItemStack> cir){
        if(!((Object)this instanceof ServerPlayer p)||!Trail.meal(stack,food))return;
        int rank=SurvivalSkills.level(p,SurvivalSkills.REST);
        if(rank>0&&food.saturation()>0){
            var stats=p.getFoodData();
            stats.setSaturation(Math.min(stats.getFoodLevel(),stats.getSaturationLevel()+food.saturation()*.15f*rank));
        }
    }
}
