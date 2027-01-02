package fw.market.client;

import fw.market.Foma;
import fw.market.Gelik;
import fw.market.VoicePlayer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** Three independently pitched loops. Audio follows the axle, never the player's camera. */
@EventBusSubscriber(modid="frostmarket",value=Dist.CLIENT)
public final class EngineSound extends AbstractTickableSoundInstance {
    private static final List<EngineSound> active=new ArrayList<>(3);
    private final Foma car;
    private final int band;
    private float rpm,fade,throughGlass=1;
    private boolean highGear;
    private EngineSound(Foma car,int band,String sound){
        super(SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("frostmarket","drive."+sound)),
            SoundSource.NEUTRAL,net.minecraft.client.resources.sounds.SoundInstance.createUnseededRandom());
        this.car=car;this.band=band;looping=true;delay=0;
        volume=.001f;tick();
    }
    private static void clear(){
        var manager=Minecraft.getInstance().getSoundManager();
        for(var loop:active){loop.stop();manager.stop(loop);}
        active.clear();
    }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event){clear();}
    @SubscribeEvent public static void update(ClientTickEvent.Post event){
        var m=Minecraft.getInstance();
        if(m.player==null||m.level==null){if(!active.isEmpty())clear();return;}
        if(m.options.getSoundSourceVolume(SoundSource.MASTER)<=0||m.options.getSoundSourceVolume(SoundSource.NEUTRAL)<=0){
            if(!active.isEmpty())clear();return;
        }
        if(m.isPaused()||m.player.tickCount%7!=0)return;
        var sounds=m.getSoundManager();
        active.removeIf(loop->loop.isStopped()||!sounds.isActive(loop));
        for(var f:m.level.getEntitiesOfClass(Foma.class,m.player.getBoundingBox().inflate(40))){
            if(!f.engine()||f.distanceToSqr(m.player)>39*39)continue;
            String[] names={"idle","load","track"};
            for(int i=0;i<names.length;i++){
                boolean running=false;
                for(var loop:active)if(loop.car==f&&loop.band==i){running=true;break;}
                if(running)continue;
                var loop=new EngineSound(f,i,names[i]);
                active.add(loop);sounds.play(loop);
            }
            break;
        }
    }
    @Override public void tick(){
        var m=Minecraft.getInstance();
        if(car.isRemoved()||m.player==null||m.level!=car.level()||car.distanceToSqr(m.player)>45*45){stop();return;}
        var p=car.rendered(1).add(new net.minecraft.world.phys.Vec3(0,.66,band==2?1.26:-1.6)
            .yRot(car.heading(1)*Mth.DEG_TO_RAD));
        x=p.x;y=p.y;z=p.z;
        if(!car.engine()&&fade<.02){stop();return;}
        fade=Mth.approach(fade,car.engine()?1f:0f,.064f);
        float speed=Mth.clamp(car.driveSpeed(1)/(car.onTrail()?.60f:.29f),0,1);
        // Hold the selected gear through a bend instead of hunting at cruising speed.
        if(speed>.69f)highGear=true;
        else if(speed<.48f)highGear=false;
        float target=highGear?.89f*speed:1.26f*speed;
        rpm+=(target-rpm)*(car.brakes()?.22f:.12f);
        var cabin=Gelik.cabin(car);
        float targetGain=VoicePlayer.inCabin(m,cabin)?1-.21f*VoicePlayer.cabinSeal(car,cabin):1;
        throughGlass=Mth.lerp(.34f,throughGlass,targetGain);
        // The baked loops measure -12.3, -10.1 and -11.3 LUFS. Keep a little
        // more headroom on the loaded engine so passengers hear the driver.
        switch(band){
            case 0->{pitch=.91f+.56f*rpm;volume=.218f-.125f*rpm;}
            case 1->{pitch=.66f+.78f*rpm;volume=.014f+.179f*rpm;}
            default->{pitch=.69f+.56f*speed;volume=.003f+.080f*speed;}
        }
        volume=Math.max(.001f,volume*fade*throughGlass*VoicePlayer.motorGain(car,band==2));
    }
}
