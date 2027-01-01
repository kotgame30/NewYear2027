package fw.market.mixin;
import fw.market.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Pseudo
@Mixin(targets="northatlas.QuestSystem",remap=false)
abstract class QuestSiteMixin {
    // At vanilla right-click the Atlas defers to the counter if gems are held.
    // The explicit letter button has already disambiguated payment and conversation.
    @ModifyArg(method="talk",require=0,index=0,at=@At(value="INVOKE",
        target="Lgroundwork/QuestBridge;acceptsCrowPayment(Lnet/minecraft/world/item/ItemStack;)Z"))
    private static net.minecraft.world.item.ItemStack market$letter(net.minecraft.world.item.ItemStack held){
        return Resident.letterInProgress(held)?net.minecraft.world.item.ItemStack.EMPTY:held;
    }
    /** Observe the one successful, durable hand-in only. Replayed receipts and
     * rejected hand-ins never call persistReward. No change to XP, stats or items. */
    @Inject(method="finish",require=0,at=@At(value="INVOKE",shift=At.Shift.AFTER,
        target="Lgroundwork/QuestBridge;persistReward(Lnet/minecraft/server/level/ServerPlayer;)V"))
    private static void market$delivered(ServerPlayer player,@Coerce Object page,int index,
                                         CallbackInfoReturnable<Boolean> ci){
        Settlement.quest(player,index);
    }
    // QuestBridge already verifies the six apertures. The additional height
    // tolerance must move with the floating hook rather than sea level.
    @ModifyConstant(method="fish",constant=@Constant(doubleValue=62.8))
    private static double market$surface(double seaLevel){
        var f=SiteBook.moved("walrus");return f==null?seaLevel:f.anchor().getY()-.2;
    }
    @Redirect(method="fuel",at=@At(value="FIELD",target="Lnorthatlas/QuestSystem;FIRE:Lnet/minecraft/core/BlockPos;"))
    private static BlockPos market$fire(){
        var f=SiteBook.moved("yeti");return f==null?RomaLayout.home("yeti").offset(-2,0,-2):f.local(-2,0,-2);
    }
    @Redirect(method="sableOuting",at=@At(value="FIELD",target="Lnorthatlas/Sites;x:I"))
    private static int market$x(@Coerce Object site){
        var f=SiteBook.moved("sable");return f==null?RomaLayout.home("sable").getX():f.anchor().getX();
    }
    @Redirect(method="sableOuting",at=@At(value="FIELD",target="Lnorthatlas/Sites;z:I"))
    private static int market$z(@Coerce Object site){
        var f=SiteBook.moved("sable");return f==null?RomaLayout.home("sable").getZ():f.anchor().getZ();
    }
}
