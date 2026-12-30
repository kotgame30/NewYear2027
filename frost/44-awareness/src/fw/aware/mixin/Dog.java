package fw.aware.mixin;
import fw.aware.Awareness;
import fw.aware.DefenseTargets;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Pseudo @Mixin(targets="fw.lynxlab.SnowHound",remap=false)
abstract class Dog implements DefenseTargets.Scripted {
    @Shadow UUID focus;
    @Unique private UUID frosteye$previous;
    public ServerPlayer frosteye$target(){
        return focus!=null&&((Mob)(Object)this).level().getPlayerByUUID(focus) instanceof ServerPlayer p?p:null;
    }
    public void frosteye$face(ServerPlayer p){focus=p==null?null:p.getUUID();}
    @Inject(method="select",at=@At("HEAD"))
    private void beforePick(CallbackInfoReturnable<ServerPlayer> ci){frosteye$previous=focus;}
    @Inject(method="select",at=@At("RETURN"),cancellable=true)
    private void afterPick(CallbackInfoReturnable<ServerPlayer> ci){
        ServerPlayer call=DefenseTargets.caller((Mob)(Object)this);
        if(call!=null&&frosteye$canHear(call)){focus=call.getUUID();ci.setReturnValue(call);return;}
        ServerPlayer p=ci.getReturnValue();
        if(p!=null&&Awareness.lured((Mob)(Object)this,p)){focus=null;ci.setReturnValue(null);return;}
        if(p!=null&&!p.getUUID().equals(frosteye$previous)&&Awareness.delay((Mob)(Object)this,p,false)){
            focus=null;ci.setReturnValue(null);
        }
    }
    @Redirect(method="select",at=@At(value="INVOKE",target="Lfw/lynxlab/SnowHound;hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z",ordinal=1))
    private boolean frosteye$check(@Coerce Mob m,net.minecraft.world.entity.Entity p){
        double reach=9.5;
        return Awareness.within(m,p,reach)&&m.hasLineOfSight(p);
    }
}
