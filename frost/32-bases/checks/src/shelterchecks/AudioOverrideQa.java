package shelterchecks;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Test-only, private profile: resolve three independent cues, dispatch them at
 * low test volume, remove a generated synthetic pack and verify real reload. */
@EventBusSubscriber(modid="frostbases_checks",value=Dist.CLIENT)
public final class AudioOverrideQa {
    private static final String PACK="file/FrostBases-QA-Audio.zip";
    private static final String[] CUES={"alarm","watch_alarm","drill_call"};
    private static final Set<String> heard=new HashSet<>();
    private static int stage,ticks;
    private static boolean done;
    private static CompletableFuture<Void> reload;
    private static SimpleSoundInstance first;
    private static final SoundEventListener LISTENER=(sound,events,distance)->{
        String id=sound.getLocation().getPath();
        if(id.startsWith("device.despicable."))heard.add(id.substring("device.despicable.".length()));
    };
    private static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
    private static ResourceLocation id(String cue){return ResourceLocation.fromNamespaceAndPath("frostbases","device.despicable."+cue);}
    private static void verify(Minecraft mc,boolean override){
        var manager=mc.getSoundManager();
        for(String cue:CUES){
            var event=manager.getSoundEvent(id(cue));check(event!=null,"registered "+cue);
            var sub=event.getSubtitle();check(sub!=null && sub.getContents() instanceof TranslatableContents t && t.getKey().equals("subtitles.frostbases."+cue),"subtitle "+cue);
            var sound=event.getSound(RandomSource.create(434));
            String expected=override&&cue.equals("alarm")?"local/despicable/alarm":"hardware/despicable/"+(cue.equals("drill_call")?"install":"alarm");
            check(sound.getLocation().getPath().equals(expected),"resolved cue "+cue+" -> "+sound.getLocation());
            var res=mc.getResourceManager().getResource(sound.getPath()).orElseThrow();
            check(res.sourcePackId().contains("FrostBases-QA-Audio")==(override&&cue.equals("alarm")),"resource source independent "+cue+" "+res.sourcePackId());
            float pitch=sound.getPitch().sample(RandomSource.create(32)),gain=sound.getVolume().sample(RandomSource.create(33));
            float p=cue.equals("watch_alarm")?1.14f:cue.equals("drill_call")?1.33f:1f;
            float g=cue.equals("watch_alarm")?1.26f:cue.equals("drill_call")?.93f:1f;
            int range=cue.equals("watch_alarm")?23:cue.equals("drill_call")?12:16;
            check(Math.abs(pitch-p)<.001f&&Math.abs(gain-g)<.001f&&sound.getAttenuationDistance()==range,"metadata "+cue);
        }
        System.out.println("FROSTBASES OK audio resolved "+(override?"local replacement + independent stock":"stock fallback")+" with exact subtitle, pitch, volume, range");
    }
    private static void play(Minecraft mc){
        var manager=mc.getSoundManager();heard.clear();manager.addListener(LISTENER);
        for(String cue:CUES){var instance=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(id(cue)),1f,.15f);if(cue.equals("alarm"))first=instance;manager.play(instance);}
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        if(done||!Boolean.getBoolean("frostbases.audioQa"))return;
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
        try{
            if(++ticks>1000)throw new AssertionError("audio QA timeout");
            if(stage==0 && ticks>=30){
                check(java.nio.file.Files.isRegularFile(mc.gameDirectory.toPath().resolve("ALLOW-FROSTBASES-AUDIO-QA")),"only prepared QA profile");
                check(mc.getResourcePackRepository().getSelectedIds().contains(PACK),"explicit synthetic pack loaded");verify(mc,true);play(mc);stage=1;ticks=0;
            }else if(stage==1&&ticks>=10){
                check(heard.containsAll(List.of(CUES)),"three events dispatched in sound engine: "+heard);
                System.out.println("FROSTBASES OK actual sound listener received three independent cues; first active="+mc.getSoundManager().isActive(first));
                mc.getSoundManager().removeListener(LISTENER);var selected=new ArrayList<>(mc.getResourcePackRepository().getSelectedIds());check(selected.remove(PACK),"selected pack removable");
                mc.getResourcePackRepository().setSelected(selected);reload=mc.reloadResourcePacks();stage=2;ticks=0;
            }else if(stage==2&&reload.isDone()&&ticks>=10){
                reload.join();verify(mc,false);play(mc);stage=3;ticks=0;
            }else if(stage==3&&ticks>=10){
                check(heard.containsAll(List.of(CUES)),"three stock events dispatched after reload: "+heard);
                mc.getSoundManager().removeListener(LISTENER);System.out.println("FROSTBASES PASS audioOverride");done=true;mc.stop();
            }
        }catch(Throwable failure){done=true;System.out.println("FROSTBASES FAIL audioOverride");failure.printStackTrace();mc.stop();}
    }
}