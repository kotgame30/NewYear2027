package fw.witchvisual;

import java.util.function.Supplier;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Short client flecks. One standard particle packet per actual contact; no extra entities. */
final class WitchContact {
    private static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> TYPES =
        DeferredRegister.create(Registries.PARTICLE_TYPE,WitchMod.ID);
    private static final boolean PROFILE=Boolean.getBoolean("fw.witch.fxqa");
    enum Mark {
        RIME("rime",4,.082,.08,.04),
        SNAP("snap",5,.01,.01,.065),
        GUARD("guard",4,.026,.018,.054),
        FRACTURE("fracture",14,.06,.09,.102),
        SHED("shed",15,.33,.62,.053);
        final Supplier<SimpleParticleType> particle;
        final int count;
        final double radius,vertical,speed;
        Mark(String name,int count,double radius,double vertical,double speed) {
            particle=TYPES.register(name,()->new SimpleParticleType(false){});
            this.count=count;this.radius=radius;this.vertical=vertical;this.speed=speed;
        }
        void at(ServerLevel l,Vec3 v){
            int sent=l.sendParticles(particle.get(),v.x,v.y,v.z,count,radius,vertical,radius,speed);
            if(PROFILE)System.out.println("WITCH_CONTACT kind="+name()+" tick="+l.getGameTime()+" sent="+sent);
        }
    }
    static void attach(IEventBus modBus){
        // Initialise the five registrations before the deferred registry is attached.
        Mark.values();
        TYPES.register(modBus);
    }
    private WitchContact(){}
}
