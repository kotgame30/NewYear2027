package magpieqa;

import java.nio.ByteOrder;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

/** Demo-only readback. The game mix stays muted. Record cues and their positions,
 * never system audio or unrelated sounds. Resolve and decode with the game engine. */
final class SoundCheck {
    private static final List<String> cues=List.of("iris","shutter","rag","reel","breath","velvet",
        "latch","flyrail","draft","chatter","flight","strand");
    private static volatile int frame=-1;
    private static volatile Vec3 eye=Vec3.ZERO;
    private static volatile float yaw;
    private static boolean done;
    static void arm(){
        if(!Journey.wanted())return;
        NeoForge.EVENT_BUS.addListener(SoundCheck::level);
        NeoForge.EVENT_BUS.addListener(SoundCheck::heard);
    }
    static void mark(Minecraft mc,int index){
        var c=mc.gameRenderer.getMainCamera();
        eye=c.getPosition();
        yaw=c.getYRot();
        frame=index;
    }
    private static void level(PlayLevelSoundEvent.AtPosition event){
        if(frame<0||event.getSound()==null||event.isCanceled())return;
        var id=event.getSound().value().getLocation();
        record(id,event.getLevel().isClientSide?"received":"emitted",event.getPosition(),
               event.getNewVolume(),event.getNewPitch());
    }
    private static void heard(PlaySoundEvent event){
        if(frame<0||event.getSound()==null)return;
        var s=event.getSound();
        // Initial sound instance has not yet been resolved. Avoid advancing its RNG.
        record(s.getLocation(),"engine",new Vec3(s.getX(),s.getY(),s.getZ()),-1,-1);
    }
    private static void record(ResourceLocation id,String channel,Vec3 source,float volume,float pitch){
        if(!"frosttheatre".equals(id.getNamespace())||!cues.contains(id.getPath()))return;
        Vec3 v=source.subtract(eye);
        double a=Math.toRadians(yaw);
        double pan=(-v.x*Math.cos(a)-v.z*Math.sin(a))/Math.max(.4,v.horizontalDistance());
        System.out.printf(Locale.ROOT,"CUE %s %s frame=%d vol=%.4f pitch=%.4f distance=%.4f pan=%.4f%n",
            channel,id.getPath(),frame,volume,pitch,v.length(),pan);
    }
    static void check(Minecraft mc)throws Exception{
        if(done||Gallery.run.startsWith("before")||Gallery.reading)return;
        done=true;
        var rng=RandomSource.create(20270101);
        for(String key:cues){
            var id=ResourceLocation.fromNamespaceAndPath("frosttheatre",key);
            var variants=mc.getSoundManager().getSoundEvent(id);
            if(variants==null||variants.getWeight()!=1)throw new IllegalStateException("Unknown sound "+id);
            var path=variants.getSound(rng).getPath();
            if(!path.toString().equals("frosttheatre:sounds/"+key+".ogg"))throw new IllegalStateException("Unknown sample "+path);
            try(var in=mc.getResourceManager().open(path);var stream=new JOrbisAudioStream(in)){
                var format=stream.getFormat();
                if(format.getSampleRate()!=32000||format.getChannels()!=1||format.getSampleSizeInBits()!=16)
                    throw new IllegalStateException("Format "+key+" "+format);
                var pcm=stream.readAll().order(ByteOrder.nativeOrder()).asShortBuffer();
                int count=pcm.remaining(),peak=0;
                while(pcm.hasRemaining())peak=Math.max(peak,Math.abs((int)pcm.get()));
                if(count<6000||peak<=4096||peak>=32767)throw new IllegalStateException("Samples "+key+" "+count+" "+peak);
                System.out.println("FOLEY "+key+" mono samples="+count+" peak="+peak);
            }
        }
        System.out.println("FOLEY verified "+cues.size());
    }
    private SoundCheck(){}
}
