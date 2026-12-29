package fw.market.mixin;
import fw.market.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import fw.market.client.SiteView;
import net.minecraft.world.phys.AABB;
@Mixin(targets="groundwork.ui.SableWorkshopClient",remap=false)
abstract class SablePropsMixin {
    @Redirect(method="render",at=@At(value="FIELD",target="Lgroundwork/ui/SableWorkshopClient;WORKSHOP:Lnet/minecraft/world/phys/AABB;"))
    private static AABB market$bounds(){return SiteView.bounds();}
    @ModifyArgs(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/world/phys/Vec3;distanceToSqr(DDD)D"))
    private static void market$distance(Args args){
        var f=SiteView.shop();if(f==null)return;
        var p=f.map((Double)args.get(0),(Double)args.get(1),(Double)args.get(2));
        args.set(0,p.x);args.set(1,p.y);args.set(2,p.z);
    }
    @Redirect(method="render",at=@At(value="INVOKE",target="Lgroundwork/ui/SableWorkshopClient;draw(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/Minecraft;Lnet/minecraft/world/phys/Vec3;Lgroundwork/ui/SableWorkshopClient$Placement;F)V"))
    private static void market$prop(com.mojang.blaze3d.vertex.PoseStack stack,net.minecraft.client.Minecraft client,
                                    Vec3 camera,@Coerce Object prop,float partial){
        SiteView.draw(stack,client,camera,prop,partial);
    }
}
