package fw.rimewild;

import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

enum Flake {
    POWDER(.135f,.26f,11), THREAD(.108f,.026f,13), BARK(.093f,.69f,17),
    BRASS(.10f,-.062f,12), ECHO(.143f,.09f,17), QUILL(.154f,.159f,22),
    ROOT(.168f,-.12f,15), PRISM(.104f,.26f,13), PETAL(.084f,.09f,21),
    SHARD(.16f,.376f,15), MARK(.122f,-.076f,10), GUARD(.14f,.22f,8);
    static final DeferredRegister<ParticleType<?>> REG=DeferredRegister.create(Registries.PARTICLE_TYPE,Rimewild.ID);
    Supplier<SimpleParticleType> type;final float size,pull;final int span;
    Flake(float s,float y,int d){size=s;pull=y;span=d;}
    static void init(IEventBus bus){
        for(var f:values())f.type=REG.register(f.name().toLowerCase(Locale.ROOT),()->new SimpleParticleType(false){});
        REG.register(bus);
    }
    void emit(ServerLevel s,Vec3 v,int n,double scatter,double speed){
        s.sendParticles(type.get(),v.x,v.y,v.z,n,scatter,scatter*.6,scatter,speed);
    }
    static Flake forKin(Kin k){
        return switch(k){
            case RUSTLE->POWDER;case SPINNER->THREAD;case WINDFALL->BARK;
            case HUSHBELL->BRASS;case INVERSE->ECHO;case SNOWOWL->QUILL;
            case WHITEHART->ROOT;case PUPIL->PRISM;case SNOWHARE->PETAL;
        };
    }
}
