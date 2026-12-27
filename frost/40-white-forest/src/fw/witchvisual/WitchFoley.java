package fw.witchvisual;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Short one-shots only. Client sound settings and distance attenuation are respected. */
final class WitchFoley {
    private static final DeferredRegister<SoundEvent> REGISTRY=DeferredRegister.create(Registries.SOUND_EVENT,WitchMod.ID);
    private static final Map<String,Supplier<SoundEvent>> SOUNDS=new LinkedHashMap<>();
    private static final boolean LOG=Boolean.getBoolean("fw.witch.audioqa");
    private WitchFoley(){}

    static void attach(IEventBus bus){
        for(var c:WitchCues.EVENTS) SOUNDS.computeIfAbsent(c.sound(),key ->
            REGISTRY.register(key,()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(WitchMod.ID,key))));
        REGISTRY.register(bus);
    }
    private static void play(WitchMob mob,WitchCues.Cue cue,Vec3 at) {
        if(!(mob.level() instanceof ServerLevel l)||mob.isSilent()||mob.isRemoved())return;
        l.playSound(null,at.x,at.y,at.z,SOUNDS.get(cue.sound()).get(),SoundSource.HOSTILE,cue.volume(),cue.pitch());
        if(LOG)System.out.println("WITCH_CUE id="+mob.getId()+" clip="+cue.clip()+" t="+cue.tick()+
            " asset="+cue.sound()+" echo="+mob.isReflection()+" origin="+cue.origin());
    }
    static void tick(WitchMob mob){
        int frame=(int)mob.frame(0);
        if(mob.isNoAi()&&WitchStride.moving(mob.clip())&&frame>0)
            frame=1+(frame-1)%WitchStride.ticks(mob.clip());
        var c=WitchCues.cue(mob.clip(),frame);
        if(c==null)return;
        if(c.clip()<6){
            float dx=WitchStride.rootX(c.clip(),frame,WitchStride.ticks(c.clip()));
            float dz=WitchStride.rootZ(c.clip(),frame,WitchStride.ticks(c.clip()));
            play(mob,c,mob.position().add(new Vec3(dx,.055,dz).yRot((float)-Math.toRadians(mob.getYRot()))));
            return;
        }
        if(c.origin()==WitchCues.Source.PROJECTILE){
            if(!mob.isNoAi())return;
            if(c.clip()==17 && ((mob.destroyedMask() >> ((frame-WitchSpellGeometry.CRYSTALS)/16))&1)!=0)return;
        }
        Vec3 at=mob.position().add(0,1.54,0);
        if(c.origin()==WitchCues.Source.GROUND && mob.castLocked()){
            at=mob.lockedPoint().add(0,.15,0);
            if(!WitchTerrain.linked(mob.level(),mob.castOrigin(),mob.lockedPoint()))return;
        }
        play(mob,c,at);
    }
    static void contact(WitchMob mob,float before,float after){
        if(!mob.onGround()||mob.isInWater())return;
        var c=WitchCues.step(mob.clip(),before,after,mob.strideSign());
        if(c!=null)play(mob,c,mob.position().add(0,.055,0));
    }
    static void launched(WitchMob mob,int t,Vec3 origin) {
        var c=WitchCues.cue(mob.clip(),t);
        if(c!=null&&c.origin()==WitchCues.Source.PROJECTILE)play(mob,c,origin);
    }
}
