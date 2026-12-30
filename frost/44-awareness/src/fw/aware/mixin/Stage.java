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
@Pseudo @Mixin(targets="fw.theatre.RoomActor",remap=false)
abstract class Stage implements DefenseTargets.Scripted {
    @Shadow private UUID focus;
    @Unique private UUID frosteye$previous;
    @Shadow abstract boolean accepts(ServerPlayer p,UUID owner);
    @Shadow abstract boolean returning();
    @Unique private UUID frosteye$owner;
    public boolean frosteye$canHear(ServerPlayer p){return !returning()&&accepts(p,frosteye$owner);}
    public ServerPlayer frosteye$target(){
        return focus!=null&&((Mob)(Object)this).level().getPlayerByUUID(focus) instanceof ServerPlayer p?p:null;
    }
    public void frosteye$face(ServerPlayer p){focus=p==null?null:p.getUUID();}
    @Inject(method="pickTarget",at=@At("HEAD"))
    private void beforePick(CallbackInfoReturnable<ServerPlayer> ci){frosteye$previous=focus;}
    @Inject(method="pickTarget",at=@At("RETURN"),cancellable=true)
    private void afterPick(net.minecraft.server.level.ServerLevel level,UUID owner,CallbackInfoReturnable<ServerPlayer> ci){
        frosteye$owner=owner;
        ServerPlayer call=DefenseTargets.caller((Mob)(Object)this);
        if(call!=null&&frosteye$canHear(call)){focus=call.getUUID();ci.setReturnValue(call);return;}
        ServerPlayer p=ci.getReturnValue();
        if(p!=null&&Awareness.lured((Mob)(Object)this,p)){focus=null;ci.setReturnValue(null);return;}
        if(owner!=null&&p!=null&&Awareness.factor((Mob)(Object)this,p)<1&&!frosteye$check((Mob)(Object)this,p)){ci.setReturnValue(null);return;}
        if(p!=null&&!p.getUUID().equals(frosteye$previous)&&Awareness.delay((Mob)(Object)this,p,false)){
            focus=null;ci.setReturnValue(null);
        }
    }
    @Shadow abstract net.minecraft.world.phys.AABB bounds();
    @Redirect(method="pickTarget",at=@At(value="INVOKE",target="Lfw/theatre/RoomActor;hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z",ordinal=1))
    private boolean frosteye$check(@Coerce Mob m,net.minecraft.world.entity.Entity p){
        if(Awareness.factor(m,p)==1)return m.hasLineOfSight(p);
        var from=m.position();var v=p.position().subtract(from).normalize();
        double reach=bounds().clip(from,from.add(v.scale(128))).map(from::distanceTo).orElseGet(()->{
            var end=from.add(v.scale(128));
            return bounds().clip(end,from).map(from::distanceTo).orElse(48.0);
        });
        return Awareness.within(m,p,reach)&&m.hasLineOfSight(p);
    }
}
