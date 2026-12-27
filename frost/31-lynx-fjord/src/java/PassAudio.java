package trace;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PassAudio {
    static final DeferredRegister<SoundEvent> BANK=DeferredRegister.create(Registries.SOUND_EVENT,"bluetrace");
    private static final Map<String,java.util.function.Supplier<SoundEvent>> sounds=new HashMap<>();
    static {
        for(String key:List.of("hound","guard","claw","veil","sluice","rush","gong","release","gears","wind","cistern","timber","brace","shield","surge","detent"))
            sounds.put(key,BANK.register(key,()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("bluetrace",key))));
    }
    private PassAudio(){}
    public static void tell(Entity e,String key,float volume){
        if(e.level() instanceof ServerLevel l&&Trace.inside(e.blockPosition()))
            l.playSound(null,e.getX(),e.getY()+e.getBbHeight()*.6,e.getZ(),sounds.get(key).get(),SoundSource.HOSTILE,volume,.96f+.03f*Math.floorMod(e.getId(),4));
    }
    static void contact(ServerLevel l,BlockPos pos,int step){
        l.playSound(null,pos,sounds.get("detent").get(),SoundSource.BLOCKS,.64f,step==0?.62f:.96f+.115f*step);
    }
    static void turn(ServerLevel l,BlockPos pos){
        l.playSound(null,pos,sounds.get("gears").get(),SoundSource.BLOCKS,.58f,.95f);
    }
    static void air(ServerPlayer p,boolean storm){
        BlockPos at=p.blockPosition();
        if(!Trace.inside(at)||p.isSpectator()||p.getY()<66||p.getY()>163)return;
        long seed=p.level().getGameTime()+p.getId()*13L;
        if(!storm&&seed%257!=0)return;
        String key=storm?"wind":p.getY()<115&&p.getX()<4000?"cistern":
            p.level().canSeeSky(at.above())?"wind":"timber";
        p.playNotifySound(sounds.get(key).get(),SoundSource.AMBIENT,storm?.48f:.28f,.93f+.04f*(seed/257%4));
    }
}
