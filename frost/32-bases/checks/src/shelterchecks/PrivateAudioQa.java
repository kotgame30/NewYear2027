package shelterchecks;

import frostbases.*;
import frostbases.EquipmentSeries.Signal;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Optional observer for the isolated test profile. No playsound, pack
 * changes, input, server actions or game exits. Logs no position or user. */
@EventBusSubscriber(modid="frostbases_checks",value=Dist.CLIENT)
public final class PrivateAudioQa {
    private static final String MODE=System.getProperty("frostbases.sceneCheck","");
    private static final boolean LOCAL="local".equals(MODE);
    private static final Set<String> MUSIC=Set.of("office","ridge","gallery");
    private static final Map<String,Integer> REACH=Map.of("office",8,"ridge",8,"gallery",8,
        "pair",6,"proof",6,"mishap",6,"watch",6,"drawer",7,"pennant",7);
    private static final String PREFIX="local_scene.";
    private static boolean attached,forced,failed,quieted;
    private static Random chance;
    private static SoundInstance playing;
    private static int tick,seedAt,start,interrupt;
    private static float gain;

    private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    private static void fail(Throwable problem){
        failed=true;
        System.out.println("FROSTBASES FAIL sceneCheck "+problem);
    }
    private static boolean lab(Minecraft mc){
        return Boolean.getBoolean("frostbases.clientCheck") && (LOCAL || "stock".equals(MODE)) &&
            mc.player!=null && mc.level!=null && (mc.hasSingleplayerServer() ||
            mc.getCurrentServer()!=null && mc.getCurrentServer().ip.startsWith("127.0.0.1:"));
    }
    private static void verify(Minecraft mc){
        var sounds=mc.getSoundManager();
        var rng=RandomSource.create(82);
        REACH.forEach((key,range)->{
            var resource=ResourceLocation.fromNamespaceAndPath(FrostBases.ID,PREFIX+key);
            var events=sounds.getSoundEvent(resource);
            check((events!=null)==LOCAL,"optional pack state "+key);
            if(!LOCAL)return;
            check(events.getWeight()==1 && events.getSubtitle()!=null,"one captioned sample "+key);
            var clip=events.getSound(rng);
            check(clip.getLocation().getPath().equals("local_scene/"+key),"event association "+key);
            check(clip.getPitch().sample(rng)==1 && clip.getAttenuationDistance()==range,"pitch and range "+key);
            check(clip.shouldStream()==MUSIC.contains(key),"stream "+key);
        });
        for(var series:EquipmentSeries.values()){
            for(var cue:List.of(Signal.ACCESS_GRANTED,Signal.PAPER_PRINT,Signal.DRILL_CALL,Signal.WATCH_ALARM,
                            Signal.FIRE,Signal.EVACUATION)){
                var event=sounds.getSoundEvent(ResourceLocation.fromNamespaceAndPath(FrostBases.ID,series.soundPath(cue)));
                check(event!=null && event.getWeight()>0 && event.getSubtitle()!=null,"missing mechanical cue "+cue);
                check(!event.getSound(rng).getLocation().getPath().startsWith("local_scene/"),"signal shadow "+cue);
            }
        }
        System.out.println("FROSTBASES OK sceneCheck "+MODE+" resolved, listener attached");
    }

    private static void seedPrint(Minecraft mc) throws ReflectiveOperationException{
        if(forced || !Boolean.getBoolean("frostbases.forcePrint") ||
           !(mc.player.containerMenu instanceof StationMenu desk) || desk.type!=PowerType.VIEWER ||
           desk.series!=EquipmentSeries.DESPICABLE || !desk.panel.getBoolean("owner") ||
           !desk.panel.getBoolean("paper") || !desk.panel.contains("rgb"))return;
        // Seed only this roll in the disposable client. The normal client
        // still needs the owner's server receipt, visible sheet and a pause.
        var field=Class.forName("frostbases.client.PrivatePrint").getDeclaredField("CHANCE");
        field.setAccessible(true);
        chance=(Random)field.get(null);
        int seed=0;
        while(new Random(seed).nextInt(100)!=0)seed++;
        chance.setSeed(seed);
        seedAt=tick;forced=true;
        System.out.println("FROSTBASES OK sceneCheck print roll seeded once");
    }

    private static final SoundEventListener LISTENER=(sound,events,distance)->{
        var mc=Minecraft.getInstance();
        if(failed || !lab(mc) || !sound.getLocation().getNamespace().equals(FrostBases.ID))return;
        try{
            String path=sound.getLocation().getPath();
            var cue=Signal.byPath(path);
            if(cue!=null){
                if(cue==Signal.PAPER_PRINT)seedPrint(mc);
                if(cue.danger() || cue==Signal.AIM){
                    if(playing!=null && interrupt==0)interrupt=tick;
                    System.out.println("FROSTBASES sceneCheck priority "+cue+" t="+tick+" overlap="+(playing!=null));
                }else if(cue==Signal.ACCESS_GRANTED || cue==Signal.PAPER_PRINT || cue==Signal.DRILL_CALL)
                    System.out.println("FROSTBASES sceneCheck trigger "+cue+" t="+tick);
                return;
            }
            if(!path.startsWith(PREFIX))return;
            String key=path.substring(PREFIX.length());
            check(LOCAL && LocalSound.enabled() && REACH.containsKey(key),"unexpected scene");
            check(sound.getPitch()==1 && !sound.isLooping(),"pitch or repeat "+key);
            boolean music=MUSIC.contains(key);
            check(sound.getSource()==(music?SoundSource.MUSIC:SoundSource.BLOCKS),"source "+key);
            check((sound.getAttenuation()==SoundInstance.Attenuation.NONE)==music,"attenuation "+key);
            check(playing==null || !mc.getSoundManager().isActive(playing),"overlap");
            if(music)PrivateTrial.themes++;
            if(key.equals("pair") || key.equals("proof"))PrivateTrial.prints++;
            if(key.equals("watch"))PrivateTrial.replies++;
            playing=sound;start=tick;interrupt=0;gain=sound.getVolume();
            System.out.println("FROSTBASES OK sceneCheck heard "+key+" t="+tick+" gain="+gain);
        }catch(Throwable problem){fail(problem);}
    };

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(failed || !lab(mc) || mc.isPaused())return;
        try{
            tick++;
            var sounds=mc.getSoundManager();
            if(!attached){
                verify(mc);sounds.addListener(LISTENER);attached=true;
            }
            if(LOCAL && PrivateTrial.beforeOpening && !quieted && mc.hasSingleplayerServer() &&
                "private13".equals(System.getProperty("frostbases.check"))){
                // In 1.21.1 this also adds 100 to nextSongDelay. Leave 34
                // ticks before the first action for the old channel to die.
                var manager=mc.getMusicManager();
                boolean wasPlaying=manager.isPlayingMusic(mc.getSituationalMusic());
                manager.stopPlaying();
                quieted=true;
                System.out.println("FROSTBASES OK sceneCheck isolated opening, previous music="+wasPlaying);
            }
            if(chance!=null && tick-seedAt>14){
                chance.setSeed(System.nanoTime());chance=null;
                System.out.println("FROSTBASES OK sceneCheck ordinary print randomness restored");
            }
            if(playing==null)return;
            int age=tick-start;
            if(playing instanceof net.minecraft.client.resources.sounds.TickableSoundInstance t && t.isStopped()
                || age>4 && !sounds.isActive(playing)){
                if(playing.getSource()==SoundSource.MUSIC && interrupt!=0){
                    check(tick-interrupt>=3 && tick-interrupt<=6,"theme must yield in 3 to 6 ticks");
                    PrivateTrial.interruptions++;
                }
                System.out.println("FROSTBASES OK sceneCheck end t="+tick+" duration="+age+
                    " afterPriority="+(interrupt==0?"none":Integer.toString(tick-interrupt)));
                playing=null;interrupt=0;
            }else if(interrupt!=0){
                check(playing.getVolume()<=gain+.001f,"clip grew during alarm");
                gain=playing.getVolume();
                check(tick-interrupt<=6,"late fade");
            }
        }catch(Throwable problem){fail(problem);}
    }
}
