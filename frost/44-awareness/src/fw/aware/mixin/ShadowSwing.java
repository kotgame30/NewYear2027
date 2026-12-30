package fw.aware.mixin;
import fw.aware.Shadow;
import fw.aware.Pierce;
import net.bettercombat.network.Packets;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets="net.bettercombat.network.ServerNetwork",remap=false)
abstract class ShadowSwing {
 @ModifyVariable(method="lambda$handleAttackRequest$4",at=@At("HEAD"),argsOnly=true,index=1)
 private static Packets.C2S_AttackRequest narrow(Packets.C2S_AttackRequest packet,ServerPlayer p,Packets.C2S_AttackRequest original,net.bettercombat.api.AttackHand hand){
  fw.aware.Rhythm.begin(p,hand);
  return fw.aware.Heavy.begin(p,fw.aware.Lunge.narrow(p,packet,hand),hand);
 }
 @Inject(method="lambda$handleAttackRequest$4",at=@At("RETURN"))
 private static void rhythm(ServerPlayer p,Packets.C2S_AttackRequest req,net.bettercombat.api.AttackHand h,net.bettercombat.api.WeaponAttributes attrs,net.bettercombat.api.WeaponAttributes.Attack attack,net.minecraft.server.level.ServerLevel level,boolean vanilla,net.minecraft.server.network.ServerGamePacketListenerImpl net,CallbackInfo ci){
  fw.aware.Rhythm.end(p);fw.aware.Heavy.end(p);
 }
 @Inject(method="handleAttackAnimation",at=@At("HEAD"))
 private static void shadow(Packets.AttackAnimation a,MinecraftServer server,ServerPlayer p,CallbackInfo ci){
  server.execute(()->{
   if(Packets.AttackAnimation.StopSymbol.equals(a.animationName())){fw.aware.Melee.cancelWind(p);Shadow.cancel(p);Pierce.cancel(p);}
   else {
    boolean off=a.animatedHand().isOffHand();
    fw.aware.Melee.motion(p,a.upswingTicks(),off,a.animationName());
    Shadow.swing(p,a.upswingTicks(),off);
    Pierce.start(p,a.upswingTicks(),!off);
   }
  });
 }
 @Inject(method="handleAttackRequest",at=@At("HEAD"))
 private static void miss(Packets.C2S_AttackRequest a,MinecraftServer server,ServerPlayer p,net.minecraft.server.network.ServerGamePacketListenerImpl net,CallbackInfo ci){
  if(a.entityIds().length==0)server.execute(()->{fw.aware.Melee.miss(p);Shadow.cancel(p);Pierce.cancel(p);});
 }
}
