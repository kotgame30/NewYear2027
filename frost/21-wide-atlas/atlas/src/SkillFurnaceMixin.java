package northatlas.mixin;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import northatlas.SkillEffects;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(AbstractFurnaceBlockEntity.class)
abstract class SkillFurnaceMixin {
    @Shadow int litTime;
    @Shadow int cookingProgress;
    @Shadow int cookingTotalTime;
    @Unique private int frostwar$bonusProgress;
    @Inject(method="serverTick",at=@At("HEAD"))
    private static void frostCook(Level level,BlockPos pos,BlockState block,AbstractFurnaceBlockEntity be,CallbackInfo ci){
        if(!(level instanceof ServerLevel s)||!block.is(Blocks.FURNACE))return;
        SkillFurnaceMixin f=(SkillFurnaceMixin)(Object)be;
        if(f.litTime<=1||f.cookingProgress<=0||f.cookingProgress>=f.cookingTotalTime-1){f.frostwar$bonusProgress=0;return;}
        int best=0;
        for(var p:s.players())if(p.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)<64)best=Math.max(best,SkillEffects.bonus(p,12));
        if(best<=0){f.frostwar$bonusProgress=0;return;}
        f.frostwar$bonusProgress+=best;
        if(f.frostwar$bonusProgress>=100){
            f.frostwar$bonusProgress-=100;
            f.cookingProgress++;
            f.litTime--;
        }
    }
}
