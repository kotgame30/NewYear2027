package fw.aware.mixin;

import fw.aware.SeasonBrewing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BrewingStandBlockEntity.class)
abstract class SeasonBrewingOutput {
    @Inject(method="doBrew",at=@At("HEAD"))
    private static void fw$before(Level level,BlockPos pos,NonNullList<ItemStack> stack,CallbackInfo ci){
        if(level instanceof ServerLevel world)SeasonBrewing.before(world,pos,stack);
    }
    @Inject(method="doBrew",at=@At("RETURN"))
    private static void fw$after(Level level,BlockPos pos,NonNullList<ItemStack> stack,CallbackInfo ci){
        if(level instanceof ServerLevel world)SeasonBrewing.after(world,pos,stack);
    }
}
