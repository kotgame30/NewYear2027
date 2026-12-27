package fw.ll.approach;

import fw.ll.GlassBoundary;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla 1.21.1 does not emit a player block-placement event for falling
 * blocks, dispenser buckets, downhill flow or fire spread. Veto those decisions
 * before they touch a protected approach cell. Keep vanilla handling of failed
 * placement, with no inventory edits, saved timers, scans or rollback writes.
 * All targets use NeoForge's production Mojang mappings and are version pinned.
 */
@Mixin(value=BlockBehaviour.BlockStateBase.class,remap=false)
abstract class StairFall {
    @Inject(method="canBeReplaced(Lnet/minecraft/world/item/context/BlockPlaceContext;)Z",at=@At("HEAD"),cancellable=true)
    private void d03$landing(BlockPlaceContext ctx,CallbackInfoReturnable<Boolean> answer) {
        if (ctx instanceof DirectionalPlaceContext && GlassBoundary.stair(ctx.getLevel(),ctx.getClickedPos()))
            answer.setReturnValue(false);
    }
}

@Mixin(value=FlowingFluid.class,remap=false)
abstract class StairFlow {
    @Inject(method="spreadTo",at=@At("HEAD"),cancellable=true)
    private void d03$flow(LevelAccessor w,BlockPos target,BlockState was,Direction direction,FluidState flow,CallbackInfo answer) {
        if (GlassBoundary.stair(w,target)) answer.cancel();
    }
}

@Mixin(value=BucketItem.class,remap=false)
abstract class StairPour {
    @Inject(method="emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z",at=@At("HEAD"),cancellable=true)
    private void d03$pour(Player player,Level w,BlockPos target,BlockHitResult hit,ItemStack bucket,CallbackInfoReturnable<Boolean> answer) {
        if (GlassBoundary.stair(w,target)) answer.setReturnValue(false);
    }
}

@Mixin(value=SolidBucketItem.class,remap=false)
abstract class StairPowder {
    @Inject(method="emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;)Z",at=@At("HEAD"),cancellable=true)
    private void d03$powder(Player player,Level w,BlockPos target,BlockHitResult hit,CallbackInfoReturnable<Boolean> answer) {
        if (GlassBoundary.stair(w,target)) answer.setReturnValue(false);
    }
}

@Mixin(value=FireBlock.class,remap=false)
abstract class StairEmber {
    @Inject(method="checkBurnOut",at=@At("HEAD"),cancellable=true)
    private void d03$preservePlanks(Level w,BlockPos fuel,int chance,RandomSource random,int age,Direction face,CallbackInfo answer) {
        if (GlassBoundary.stair(w,fuel)) answer.cancel();
    }

    @Inject(method="getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I",at=@At("HEAD"),cancellable=true)
    private void d03$noSpread(LevelReader w,BlockPos air,CallbackInfoReturnable<Integer> answer) {
        if (GlassBoundary.stair(w,air)) answer.setReturnValue(0);
    }
}

@Mixin(value=BaseFireBlock.class,remap=false)
abstract class StairSpark {
    @Inject(method="canBePlacedAt",at=@At("HEAD"),cancellable=true)
    private static void d03$noSpark(Level w,BlockPos target,Direction face,CallbackInfoReturnable<Boolean> answer) {
        if (GlassBoundary.stair(w,target)) answer.setReturnValue(false);
    }
}
