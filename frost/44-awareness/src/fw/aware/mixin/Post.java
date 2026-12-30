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
@Pseudo @Mixin(targets="fw.lynxlab.Patrol",remap=false)
abstract class Post implements DefenseTargets.Scripted {
    @Shadow UUID focus;
    @Unique private boolean frosteye$volley;
    @Inject(method="projectiles",at=@At("HEAD"))
    private void frosteye$shoot(CallbackInfo ci){frosteye$volley=true;}
    @Inject(method="projectiles",at=@At("RETURN"))
    private void frosteye$reset(CallbackInfo ci){frosteye$volley=false;}
    @ModifyArg(method="strike",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),index=0)
    private net.minecraft.world.damagesource.DamageSource frosteye$projectile(net.minecraft.world.damagesource.DamageSource source){
        if(!frosteye$volley)return source;
        var id=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(((Mob)(Object)this).getType());
        return id.getPath().equals("moth")?fw.aware.DefenseDamage.spell(source):fw.aware.DefenseDamage.bolt(source);
    }
    @Unique private UUID frosteye$previous;
    public ServerPlayer frosteye$target(){
        return focus!=null&&((Mob)(Object)this).level().getPlayerByUUID(focus) instanceof ServerPlayer p?p:null;
    }
    public void frosteye$face(ServerPlayer p){focus=p==null?null:p.getUUID();}
    @Inject(method="choose",at=@At("HEAD"))
    private void beforePick(CallbackInfoReturnable<ServerPlayer> ci){frosteye$previous=focus;}
    @Inject(method="choose",at=@At("RETURN"),cancellable=true)
    private void afterPick(CallbackInfoReturnable<ServerPlayer> ci){
        ServerPlayer call=DefenseTargets.caller((Mob)(Object)this);
        if(call!=null&&frosteye$canHear(call)){focus=call.getUUID();ci.setReturnValue(call);return;}
        ServerPlayer p=ci.getReturnValue();
        if(p!=null&&Awareness.lured((Mob)(Object)this,p)){focus=null;ci.setReturnValue(null);return;}
        if(p!=null&&!p.getUUID().equals(frosteye$previous)&&Awareness.delay((Mob)(Object)this,p,false)){
            focus=null;ci.setReturnValue(null);
        }
    }
    @Redirect(method="choose",at=@At(value="INVOKE",target="Lfw/lynxlab/Patrol;hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z",ordinal=1))
    private boolean frosteye$check(@Coerce Mob m,net.minecraft.world.entity.Entity p){
        String id=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getPath();
        double reach=m.getPersistentData().getBoolean("perched")?12:id.equals("moth")?10:id.equals("watchman")?8.25:9;
        return Awareness.within(m,p,reach)&&m.hasLineOfSight(p);
    }
}
