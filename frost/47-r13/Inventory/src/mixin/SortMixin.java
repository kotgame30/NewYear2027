package fw.inventory.mixin;

import dev.terminalmc.clientsort.client.config.Operation;
import dev.terminalmc.clientsort.client.inventory.operator.SingleUseOperator;
import fw.inventory.Keep;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;

/** Remove protected slots before Client Sort snapshots stacks or schedules any clicks. */
@Mixin(value = SingleUseOperator.class, remap = false)
abstract class SortMixin {
    @Shadow @Final protected Operation op;

    @Inject(method = "collectSlots", at = @At("RETURN"), cancellable = true)
    private void frostinventory$keepGear(CallbackInfoReturnable<Slot[]> result) {
        if (op == Operation.SORT) {
            result.setReturnValue(Arrays.stream(result.getReturnValue())
                .filter(slot -> !Keep.pinned(slot)).toArray(Slot[]::new));
        }
    }
}
