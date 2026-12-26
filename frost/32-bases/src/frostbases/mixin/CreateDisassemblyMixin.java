package frostbases.mixin;

import frostbases.CreateBridge;
import frostbases.Protection;
import net.minecraft.core.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.simibubi.create.content.contraptions.AbstractContraptionEntity", remap=false)
abstract class CreateDisassemblyMixin implements CreateBridge.Carriage {
    @Shadow public abstract void setContraptionMotion(Vec3 movement);
    @Override public void frostbases$rest(){setContraptionMotion(Vec3.ZERO);}

    @Inject(method="handlePlayerInteraction",at=@At("HEAD"),cancellable=true)
    private void frostbases$inspect(Player player,BlockPos local,Direction face,InteractionHand hand,
                                    CallbackInfoReturnable<Boolean> ci){
        var self=(Entity)(Object)this;
        if(CreateBridge.anchored(self) && CreateBridge.protectedCargo(self))ci.setReturnValue(false);
    }
    @Inject(method="handlePlayerInteraction",at=@At(value="INVOKE",
        target="Lcom/simibubi/create/content/contraptions/MountedStorageManager;handlePlayerStorageInteraction(Lcom/simibubi/create/content/contraptions/Contraption;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;)Z"),cancellable=true)
    private void frostbases$storage(Player player,BlockPos local,Direction face,InteractionHand hand,
                                    CallbackInfoReturnable<Boolean> ci){
        var self=(Entity)(Object)this;
        if(!CreateBridge.anchored(self) && CreateBridge.protectedCargo(self))ci.setReturnValue(false);
    }
    @Inject(method="handlePlayerInteraction",at=@At("RETURN"))
    private void frostbases$remember(Player player,BlockPos local,Direction face,InteractionHand hand,
                                     CallbackInfoReturnable<Boolean> ci){
        if(ci.getReturnValueZ())Protection.boarding(player,(Entity)(Object)this);
    }
    @Inject(method="tickActors",at=@At("HEAD"),cancellable=true)
    private void frostbases$beforeWork(CallbackInfo ci){
        var self=(Entity)(Object)this;
        if(CreateBridge.anchored(self) && CreateBridge.protectedCargo(self))ci.cancel();
    }

    @Inject(method="disassemble", at=@At("HEAD"), cancellable=true)
    private void frostbases$beforeUnpack(CallbackInfo ci) {
        if (CreateBridge.obstructed((Entity)(Object)this)) ci.cancel();
    }
}
