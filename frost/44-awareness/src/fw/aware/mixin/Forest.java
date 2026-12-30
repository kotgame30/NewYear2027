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
@Pseudo @Mixin(targets="fw.rimewild.Brain",remap=false)
abstract class Forest implements DefenseTargets.Scripted {
    @Unique private Mob frosteye$mob;
    @Shadow Player target;
    public boolean frosteye$canHear(ServerPlayer p){return visible(p);}
    public ServerPlayer frosteye$target(){return target instanceof ServerPlayer p?p:null;}
    public void frosteye$face(ServerPlayer p){target=p;frosteye$mob.setTarget(p);}
    @Inject(method="scan",at=@At("HEAD"))
    private void frosteye$call(CallbackInfo ci){
        ServerPlayer p=DefenseTargets.caller(frosteye$mob);
        if(p!=null&&visible(p))target=p;
    }
    @Inject(method="<init>",at=@At("RETURN"))
    private void owner(@Coerce Mob m,CallbackInfo ci){
        frosteye$mob=m;
        if(m instanceof DefenseTargets.ForestLink link)link.frosteye$brain(this);
    }
    @Inject(method="pick",at=@At("RETURN"),cancellable=true)
    private void intercept(CallbackInfoReturnable<Player> ci){
        ServerPlayer caller=DefenseTargets.caller(frosteye$mob);
        if(caller!=null&&visible(caller)){ci.setReturnValue(caller);return;}
        if(ci.getReturnValue()==null)return;
        String id=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(frosteye$mob.getType()).getPath();
        if(id.equals("snowhare")||id.equals("whitehart")||id.equals("pupil"))return;
        if(Awareness.lured(frosteye$mob,ci.getReturnValue())||Awareness.delay(frosteye$mob,ci.getReturnValue(),false))ci.setReturnValue(null);
    }
    @Inject(method="visible",at=@At("HEAD"),cancellable=true)
    private void frosteye$smoke(Player candidate,CallbackInfoReturnable<Boolean> ci){
        if(candidate instanceof ServerPlayer p&&frosteye$mob!=null&&Awareness.obscured(frosteye$mob,p))ci.setReturnValue(false);
    }
    @Shadow abstract boolean visible(Player p);
    @Redirect(method="pick",at=@At(value="INVOKE",target="Lfw/rimewild/Brain;visible(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean frosteye$check(@Coerce Object brain,Player p){
        var m=frosteye$mob;
        if(Awareness.factor(m,p)==1)return visible(p);
        String id=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getPath();
        double reach=id.equals("rustle")?Math.sqrt(8):m.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE);
        return (id.equals("snowhare")||id.equals("whitehart")||id.equals("pupil")||Awareness.within(m,p,reach))&&visible(p);
    }
}
