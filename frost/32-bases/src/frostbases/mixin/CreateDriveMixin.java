package frostbases.mixin;

import frostbases.CreateBridge;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Before Create advances a piston or pulley, keep the moving storage attached
 * if this stroke would enter a frozen shelter. Do not write a permanent Create
 * movement mode. The normal speed, controller, cargo and stress remain Create's. */
@Pseudo
@Mixin(targets="com.simibubi.create.content.contraptions.piston.LinearActuatorBlockEntity",remap=false)
abstract class CreateDriveMixin implements CreateBridge.Drive {
    @Shadow public boolean running;
    @Shadow public abstract Vec3 getMotionVector();
    @Shadow protected boolean forceMove;
    @Unique private boolean frostbases$held;

    @Override public boolean frostbases$engaged(){return running;}

    // Stopping or reversing a crank normally rounds the fractional offset
    // and moves the structure *outside* tick(). Preserve the precise location
    // after Create processed the kinetic change and scheduled its next step.
    @Inject(method="onSpeedChanged",at=@At(value="INVOKE",
        target="Lcom/simibubi/create/content/contraptions/AbstractContraptionEntity;isStalled()Z"),
        cancellable=true)
    private void frostbases$noSnap(float previous,CallbackInfo ci){
        if(CreateBridge.locked((BlockEntity)(Object)this))ci.cancel();
    }
    @Inject(method="tick",at=@At(value="INVOKE",
        target="Lcom/simibubi/create/content/kinetics/base/KineticBlockEntity;tick()V",
        shift=At.Shift.AFTER),cancellable=true)
    private void frostbases$pauseStroke(CallbackInfo ci){
        BlockEntity actuator=(BlockEntity)(Object)this;
        if(!(actuator.getLevel() instanceof ServerLevel level))return;
        if(!running && !frostbases$held)return;
        boolean held=running && CreateBridge.hold(actuator,getMotionVector());
        if(held!=frostbases$held){
            frostbases$held=held;
            forceMove=true;
            var state=actuator.getBlockState();
            level.sendBlockUpdated(actuator.getBlockPos(),state,state,Block.UPDATE_CLIENTS);
        }
        if(held)ci.cancel();
    }
    @Inject(method="write",at=@At("RETURN"))
    private void frostbases$showStop(CompoundTag t,HolderLookup.Provider lookup,boolean clientPacket,CallbackInfo ci){
        if(clientPacket && frostbases$held){
            t.putBoolean("Waiting",true);
            t.putBoolean("ForceMovement",true);
        }
    }
}
