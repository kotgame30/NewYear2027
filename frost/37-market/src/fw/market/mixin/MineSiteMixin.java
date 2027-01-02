package fw.market.mixin;
import fw.market.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(targets="groundwork.BeaverMine",remap=false)
abstract class MineSiteMixin {
    @Shadow private boolean ready;
    @Inject(method="<init>",at=@At("RETURN"))
    private void market$remember(CallbackInfo ci){SiteActors.owner("beaver",this);}
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void market$tick(CallbackInfo ci){
        if(!ready&&SiteActors.owns("beaver"))ci.cancel();
    }
    @ModifyVariable(method="protectedSite",at=@At("HEAD"),argsOnly=true)
    private static BlockPos market$bounds(BlockPos p){
        var f=SiteBook.moved("beaver");return f==null?p:f.source(p);
    }
    @Redirect(method="access",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;blockPosition()Lnet/minecraft/core/BlockPos;"))
    private BlockPos market$lane(ServerPlayer p){
        var f=SiteBook.moved("beaver");return f==null?p.blockPosition():f.source(p.blockPosition());
    }
    @ModifyArgs(method="access",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;teleportTo(DDD)V"))
    private void market$return(Args a){market$move(a,0,false);}
    @ModifyArgs(method="spawnSpider",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/monster/CaveSpider;moveTo(DDDFF)V"))
    private static void market$spider(Args a){market$move(a,0,true);}
    @ModifyArgs(method="prop",at=@At(value="INVOKE",target="Lgroundwork/BeaverProp;moveTo(DDDFF)V"))
    private void market$cart(Args a){market$move(a,0,true);}
    @ModifyArgs(method="hold",at=@At(value="INVOKE",target="Lgroundwork/BeaverMiner;stagePose(DDDF)V"))
    private void market$pose(Args a){market$move(a,0,true);}
    @Unique private static void market$move(Args a,int start,boolean rotate){
        var f=SiteBook.moved("beaver");if(f==null)return;
        var v=f.map((Double)a.get(start),(Double)a.get(start+1),(Double)a.get(start+2));
        a.set(start,v.x);a.set(start+1,v.y);a.set(start+2,v.z);
        if(rotate)a.set(start+3,f.yaw(a.get(start+3)));
    }
    @ModifyArgs(method="open",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"))
    private static void market$blast(Args a){
        market$move(a,1,false);
        var f=SiteBook.moved("beaver");if(f!=null&&f.degrees()%180!=0){
            Object x=a.get(5);a.set(5,a.get(7));a.set(7,x);
        }
    }
    @ModifyArgs(method="playScene",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"))
    private void market$smoke(Args a){market$move(a,1,false);}
    @Redirect(method="open",at=@At(value="INVOKE",target="Lgroundwork/BeaverMine;p(III)Lnet/minecraft/core/BlockPos;"))
    private static BlockPos market$open(int x,int y,int z){
        var f=SiteBook.moved("beaver");return f==null?RomaLayout.home("beaver").offset(x,y,z):f.local(x,y,z);
    }
    @ModifyArg(method="open",index=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private static net.minecraft.world.level.block.state.BlockState market$rail(net.minecraft.world.level.block.state.BlockState s){
        var f=SiteBook.moved("beaver");return f==null?s:s.rotate(f.spin());
    }
    @ModifyArg(method="playScene",index=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;playSound(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private BlockPos market$sound(BlockPos p){var f=SiteBook.moved("beaver");return f==null?p:f.map(p);}
    // The stock method has already checked the gate, owner and spiders.
    // Replace only the final inventory handoff by one reviewable receipt.
    @Inject(method="click",at=@At(value="INVOKE",ordinal=0,
        target="Lnet/minecraft/server/level/ServerPlayer;getInventory()Lnet/minecraft/world/entity/player/Inventory;"),cancellable=true)
    private void market$reveal(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e,CallbackInfo ci){
        if(e.getEntity() instanceof ServerPlayer p&&Seam.reveal(p,e.getPos(),this))ci.cancel();
    }
    @Redirect(method="click",at=@At(value="INVOKE",target="Lgroundwork/BeaverMine;chest(I)Lnet/minecraft/core/BlockPos;"))
    private BlockPos market$loot(int route){
        int x=7*(route-1);var f=SiteBook.moved("beaver");
        return f==null?RomaLayout.home("beaver").offset(x,0,-14):f.local(x,0,-14);
    }
    @Unique private static Vec3 market$local(ServerPlayer p){
        var f=SiteBook.moved("beaver");return f==null?p.position():f.source(p.position());
    }
    @Redirect(method="questEntrance",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;getX()D"))
    private static double market$x(ServerPlayer p){return market$local(p).x;}
    @Redirect(method="questEntrance",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;getY()D"))
    private static double market$y(ServerPlayer p){return market$local(p).y;}
    @Redirect(method="questEntrance",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;getZ()D"))
    private static double market$z(ServerPlayer p){return market$local(p).z;}
}
