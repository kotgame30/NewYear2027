package fw.theatre;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class AttackFx {
 enum Kind {
  LUNGE_AIM("lunge_aim",RagRules.IMPACT-RagRules.LOCK), FAN_AIM("fan_aim",StageMobRules.SWEEP_HIT-StageMobRules.SWEEP_LOCK),
  ECHO_AIM("echo_aim",StageMobRules.HORN_START-StageMobRules.HORN_CUE),
  CLAW("rag_claw",7), POUNCE("rag_pounce",8), THREAD_CUE("thread_tension",ThreaderRules.CONTACT-ThreaderRules.LOCK),
  THREAD_FLASH("thread_flash",8), HORN_WAVE("horn_echo",13), CURTAIN("curtain_fold",9);
  final String id;
  final int ticks;
  Kind(String id,int ticks){this.id=id;this.ticks=ticks;}
 }
 private static final DeferredRegister<ParticleType<?>> TYPES=DeferredRegister.create(Registries.PARTICLE_TYPE,"frosttheatre");
 private static final java.util.EnumMap<Kind,DeferredHolder<ParticleType<?>,SimpleParticleType>> IDS=new java.util.EnumMap<>(Kind.class);
 static {
  for(Kind kind:Kind.values())IDS.put(kind,TYPES.register(kind.id,()->new ModParticle()));
 }
 private static final class ModParticle extends SimpleParticleType { private ModParticle(){super(false);} }
 static void register(IEventBus mod){TYPES.register(mod);}
 static SimpleParticleType type(Kind k){return IDS.get(k).get();}
 static boolean ready(){return java.util.Arrays.stream(Kind.values()).allMatch(k->type(k)!=null);}
 static void emit(ServerLevel level,Kind kind,Vec3 at,Vec3 direction,double extent){
  // Count zero carries an exact vector and length; one particle renders the whole effect.
  level.sendParticles(type(kind),at.x,at.y,at.z,0,direction.x,extent,direction.z,1);
 }
}
