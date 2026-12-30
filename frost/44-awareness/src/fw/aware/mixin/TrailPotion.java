package fw.aware.mixin;

import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import northatlas.SurvivalSkills;

@Mixin(value=PotionItem.class,remap=false)
abstract class TrailPotion {
    // Keep the item, bottle, advancement and other effects on the original code path.
    // Replace only the one self-heal that would otherwise round up before applying the rank.
    @Redirect(method="finishUsingItem",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/item/alchemy/PotionContents;forEachEffect(Ljava/util/function/Consumer;)V"))
    private void frosteye$drink(PotionContents contents,Consumer<MobEffectInstance> apply,ItemStack item,Level world,LivingEntity entity){
        if(!item.is(Items.POTION)||!(entity instanceof ServerPlayer p)||p.isInvertedHealAndHarm()){
            contents.forEachEffect(apply);return;
        }
        int r=SurvivalSkills.level(p,SurvivalSkills.AID);
        if(r==0){contents.forEachEffect(apply);return;}
        contents.forEachEffect(effect->{
            if(effect.getEffect().is(MobEffects.HEAL)&&effect.getAmplifier()>=0&&effect.getAmplifier()<=20)
                p.heal((4<<effect.getAmplifier())*(1f+.2f*r));
            else apply.accept(effect);
        });
    }
}
