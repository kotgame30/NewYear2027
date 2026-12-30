package fw.aware.mixin;

import fw.aware.Melee;
import fw.aware.Trail;
import northatlas.SurvivalSkills;
import net.minecraft.world.inventory.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Modify only the material loop. Vanilla still decides the result, cost, name,
 * prior-work penalty, enchantments and how many items to actually remove. */
@Mixin(AnvilMenu.class)
abstract class ForgeEdge extends ItemCombinerMenu {
 protected ForgeEdge(MenuType<?> type,int id,Inventory inv,ContainerLevelAccess access){super(type,id,inv,access);}
 @Shadow private String itemName;
 @Unique private int frosteye$repair;
 @Unique private int frosteye$nextUnit;
 @Unique private int frosteye$rank;
 @Inject(method="createResult",at=@At("HEAD"))
 private void frosteye$start(CallbackInfo ci){
  frosteye$nextUnit=1;
  frosteye$rank=Melee.forgeRank(player,inputSlots.getItem(0));
  int rank=Trail.active(player,SurvivalSkills.REPAIR);
  frosteye$repair=rank>0&&SurvivalSkills.repairEligible(inputSlots.getItem(0),inputSlots.getItem(1),itemName)?rank:0;
 }
 @Unique private int frosteye$material(int base){
  return base+(base*15*frosteye$repair+50)/100;
 }
 @ModifyArg(method="createResult",at=@At(value="INVOKE",target="Ljava/lang/Math;min(II)I",ordinal=0),index=1)
 private int frosteye$first(int base){
  return frosteye$material(base);
 }
 @ModifyArg(method="createResult",at=@At(value="INVOKE",target="Ljava/lang/Math;min(II)I",ordinal=1),index=1)
 private int frosteye$next(int base){
  int mastery=(++frosteye$nextUnit&1)==0 ? base+base*frosteye$rank/2 : base;
  return Math.max(mastery,frosteye$material(base));
 }
 @Inject(method="onTake",at=@At("HEAD"))
 private void frosteye$finish(Player user,ItemStack out,CallbackInfo ci){
  var left=inputSlots.getItem(0);
  int mastery=frosteye$nextUnit>=3&&left.getDamageValue()>left.getMaxDamage()/4?frosteye$rank:0;
  int level=Math.max(mastery,frosteye$repair);
  if(level==0||out.isEmpty()||!out.is(left.getItem())||out.getDamageValue()>=left.getDamageValue()
        ||!left.getItem().isValidRepairItem(left,inputSlots.getItem(1)))return;
  access.execute((world,pos)->Melee.forged(user,pos,level));
 }
}
