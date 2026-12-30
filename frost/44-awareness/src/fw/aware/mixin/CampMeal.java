package fw.aware.mixin;

import fw.aware.Routes11;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(CampfireBlockEntity.class)
abstract class CampMeal {
    @Unique private int frosteye$put=-1;
    @Shadow @Final private int[] cookingProgress;
    @Shadow @Final private int[] cookingTime;

    @Inject(method="placeFood",at=@At("HEAD"))
    private void frosteye$slot(LivingEntity x,ItemStack s,int ticks,CallbackInfoReturnable<Boolean> ci){
        frosteye$put=-1;
        if(!(x instanceof ServerPlayer p)||!Routes11.cooking(p))return;
        var items=((CampfireBlockEntity)(Object)this).getItems();
        for(int i=0;i<items.size();i++)if(items.get(i).isEmpty()){frosteye$put=i;break;}
    }
    @Inject(method="placeFood",at=@At("RETURN"))
    private void frosteye$owner(LivingEntity x,ItemStack s,int ticks,CallbackInfoReturnable<Boolean> ci){
        if(frosteye$put>=0&&ci.getReturnValueZ()&&x instanceof ServerPlayer p)
            Routes11.start(p,(CampfireBlockEntity)(Object)this,frosteye$put);
        frosteye$put=-1;
    }
    @Inject(method="cookTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/Containers;dropItemStack(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;)V"))
    private static void frosteye$served(Level level,BlockPos pos,BlockState state,CampfireBlockEntity block,CallbackInfo ci){
        CampMeal self=(CampMeal)(Object)block;
        for(int i=0;i<self.cookingProgress.length;i++){
            if(!block.getItems().get(i).isEmpty()&&self.cookingProgress[i]>=self.cookingTime[i]){
                Routes11.served(block,i);break;
            }
        }
    }
}
