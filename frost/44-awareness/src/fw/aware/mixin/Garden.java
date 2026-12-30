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
@Pseudo @Mixin(targets="fw.ll.Actor",remap=false)
abstract class Garden implements DefenseTargets.Scripted,fw.aware.DefenseDamage.Splash {
    @Shadow abstract String clip();
    public boolean frosteye$area(){
        return switch(clip()){
            case "flash","slam","smash"->true;
            default->false;
        };
    }
    @Shadow @Final int kind;
    @Shadow ServerPlayer victim;
    @Shadow abstract boolean target(ServerPlayer p);
    public boolean frosteye$canHear(ServerPlayer p){return kind!=5&&target(p);}
    public ServerPlayer frosteye$target(){return victim;}
    public void frosteye$face(ServerPlayer p){victim=p;}
    @Unique private ServerPlayer frosteye$previous;
    @Inject(method="tick",at=@At("HEAD"))
    private void prior(CallbackInfo ci){frosteye$previous=victim;}
    @Redirect(method="tick",at=@At(value="FIELD",target="Lfw/ll/Actor;victim:Lnet/minecraft/server/level/ServerPlayer;",opcode=181))
    private void selectVictim(@Coerce Mob m,ServerPlayer p){
        ServerPlayer call=DefenseTargets.caller(m);
        if(call!=null&&frosteye$canHear(call)){victim=call;return;}
        if(p!=null&&kind!=5&&Awareness.lured(m,p)){victim=null;return;}
        if(p==null||p==frosteye$previous||kind==5||!Awareness.delay(m,p,false))victim=p;
    }
    @Redirect(method="tick",at=@At(value="INVOKE",target="Lfw/ll/Actor;hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z",ordinal=0))
    private boolean frosteye$check(@Coerce Mob m,net.minecraft.world.entity.Entity p){
        if(kind==5||p==frosteye$previous)return m.hasLineOfSight(p);
        double reach=kind==0?7:kind==2?12:kind==4?9:10.5;
        return Awareness.within(m,p,reach)&&m.hasLineOfSight(p);
    }
}
