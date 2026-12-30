package fw.legends.mixin;

import fw.legends.LegendBooks;
import fw.trials.Dungeon;
import fw.trials.Participation;
import fw.trials.Returns;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=Returns.class,remap=false)
abstract class RoundPrize {
    // All rejected and duplicate victories also return true. Only the successful
    // round close reaches this one call after the loop over individual awards.
    @Inject(method="victory",at=@At(value="INVOKE",target="Lfw/trials/RunLedger;setDirty()V"),require=1,allow=1)
    private static void legend$round(Dungeon dungeon,ServerPlayer finisher,Participation team,
            Predicate<ServerPlayer> admitted,CallbackInfoReturnable<Boolean> ci){
        switch(dungeon.name()){
            case "THEATRE" -> LegendBooks.victory(finisher,"frosttheatre:magpie");
            case "LYNX" -> LegendBooks.victory(finisher,"frostlynx:lamplighter");
            case "GLASS" -> LegendBooks.victory(finisher,"fwnocturne:glazier");
        }
    }
}
