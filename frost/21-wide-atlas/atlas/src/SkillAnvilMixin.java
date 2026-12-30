package northatlas.mixin;
import net.minecraft.world.inventory.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import northatlas.SkillEffects;
import northatlas.SurvivalSkills;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(AnvilMenu.class)
abstract class SkillAnvilMixin extends ItemCombinerMenu{
    @Shadow @Final private DataSlot cost;
    @Shadow private String itemName;
    protected SkillAnvilMixin(MenuType<?> t,int id, Inventory i,ContainerLevelAccess a){super(t,id,i,a);}
    @Inject(method="createResult",at=@At("RETURN"))
    private void frostDiscount(CallbackInfo ci){
        if(player instanceof ServerPlayer p&&!getSlot(2).getItem().isEmpty()){
           int v=SkillEffects.bonus(p,14), c=cost.get();
           if(c<2||c>=40)return;
           var left=getSlot(0).getItem();var result=getSlot(2).getItem();
           int r=SurvivalSkills.level(p,SurvivalSkills.REPAIR);
           if(r>0&&result.is(left.getItem())&&result.getDamageValue()<left.getDamageValue()
                   &&SurvivalSkills.repairEligible(left,getSlot(1).getItem(),itemName)){
               v=Math.max(v,SurvivalSkills.discount(c,r));
           }
           if(v>0){cost.set(Math.max(1,c-v));broadcastChanges();}
        }
    }
}
