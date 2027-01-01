package fw.market.mixin;
import fw.market.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(targets="groundwork.FishingPier",remap=false)
abstract class PierSiteMixin {
    @Inject(method="<init>",at=@At("RETURN"))
    private void market$owner(CallbackInfo ci){SiteActors.owner("walrus",this);}
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void market$original(CallbackInfo ci){if(SiteActors.owns("walrus"))ci.cancel();}
    @Inject(method="pier",at=@At("HEAD"),cancellable=true)
    private static void market$pier(BlockPos p,CallbackInfoReturnable<Boolean> ci){
        if(SiteActors.owns("walrus"))ci.setReturnValue(SiteGuard.at("walrus",p));
    }
    @ModifyVariable(method="hole",at=@At("HEAD"),argsOnly=true)
    private static BlockPos market$hole(BlockPos p){
        var f=SiteBook.moved("walrus");return f==null?p:f.source(p);
    }
    @Inject(method="questHole",at=@At("HEAD"),cancellable=true)
    private static void market$quest(BlockPos p,CallbackInfoReturnable<Boolean> ci){
        var f=SiteBook.moved("walrus");if(f==null)return;
        var q=f.source(p).subtract(f.origin());
        ci.setReturnValue(Math.abs(q.getY()+1)<=1&&q.getX()>=-2&&q.getX()<=0&&q.getZ()>=2&&q.getZ()<=3);
    }
    @Inject(method="fished",at=@At(value="INVOKE",target="Lgroundwork/WalrusFisherman;reel()V",shift=At.Shift.AFTER))
    private void market$reel(net.neoforged.neoforge.event.entity.player.ItemFishedEvent event,CallbackInfo ci){
        if(event.getEntity() instanceof ServerPlayer player)Settlement.reel(player);
    }
    @ModifyConstant(method="fished",constant=@Constant(intValue=62))
    private int market$surface(int y){
        var f=SiteBook.moved("walrus");return f==null?y:f.anchor().getY()-1;
    }
    @ModifyConstant(method="fished",constant=@Constant(doubleValue=62.8))
    private double market$hook(double y){
        var f=SiteBook.moved("walrus");return f==null?y:f.anchor().getY()-.2;
    }
    @Redirect(method="click",at=@At(value="FIELD",target="Lgroundwork/FishingPier;CHEST:Lnet/minecraft/core/BlockPos;"))
    private BlockPos market$chest(){
        var f=SiteBook.moved("walrus");return f==null?RomaLayout.home("walrus").offset(-1,-3,3):f.local(-1,-3,3);
    }
}
