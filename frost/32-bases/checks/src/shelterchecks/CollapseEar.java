package shelterchecks;

import frostbases.EquipmentSeries;
import frostbases.EquipmentSeries.Signal;
import frostbases.FrostBases;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import static frostbases.EquipmentSeries.Signal.*;

/** Passive witness at the second client's ears. Both labs use an ordinary
 * 45 s countdown, one console, and no secondary horns. In the covered lab
 * the visitor keeps the area ticking all the way to the final settlement.
 * In the exposed lab both players can die and leave the queue suspended. */
@EventBusSubscriber(modid="frostbases_checks",value=Dist.CLIENT)
public final class CollapseEar {
    private static final String MODE=System.getProperty("frostbases.capture","");
    private static final boolean COVER="collapseVeto".equals(MODE);
    private static final boolean RUN=Boolean.getBoolean("frostbases.clientCheck") &&
        (COVER || "collapsePair".equals(MODE));
    private static final BlockPos SWITCH=new BlockPos(92,10,99);
    private record Take(Signal cue,long instant,boolean requested,String sample,int radius,boolean valid){}
    private static volatile boolean listening;
    private static final ConcurrentLinkedQueue<Take> EVENTS=new ConcurrentLinkedQueue<>();
    private static final SoundEventListener SUBTITLES=(s,event,radius)->record(s,true);
    private static int sent,heard,quiet;
    private static long first,blast;
    private static boolean failed,passed;

    private static void record(SoundInstance s,boolean requested){
        if(!listening || s==null || s.isRelative())return;
        var id=s.getLocation();
        var pos=BlockPos.containing(s.getX(),s.getY(),s.getZ());
        if(!FrostBases.ID.equals(id.getNamespace())){
            if(id.toString().equals("minecraft:entity.generic.explode") && pos.closerThan(SWITCH,16))
                EVENTS.add(new Take(null,System.nanoTime(),requested,id.toString(),0,false));
            return;
        }
        var cue=Signal.byPath(id.getPath());
        if(cue!=EVACUATION && cue!=FINAL_CALL && cue!=CORE_BLAST && cue!=SETTLE)return;
        var clip=s.getSound();
        EVENTS.add(new Take(cue,System.nanoTime(),requested,clip.getLocation().toString(),
            clip.getAttenuationDistance(),s.getSource()==SoundSource.BLOCKS && !s.isLooping() &&
                s.getPitch()==1 && pos.equals(SWITCH) &&
                id.getPath().equals(EquipmentSeries.STANDARD.soundPath(cue))));
    }
    @SubscribeEvent public static void played(PlaySoundSourceEvent e){
        if(RUN && listening)record(e.getSound(),false);
    }
    private static void verify(Take take){
        // 45, 40, 35, 30, 25, 20 s then 15, 13, 11, 9, 7 s. A single
        // five-second relay, then every half-second from 4 s through 0.5 s.
        if(passed)throw new AssertionError("event after completion "+take);
        int n=take.requested?++sent:++heard;
        var expected=n==12?FINAL_CALL:n==21?CORE_BLAST:n==22?SETTLE:EVACUATION;
        int range=switch(expected){
            case EVACUATION->24;case FINAL_CALL->21;case CORE_BLAST->29;default->22;
        };
        if(!take.valid || take.cue!=expected || take.radius!=range || n>22 ||
            expected==CORE_BLAST && !take.sample.equals("frostbases:foley/core_blast"))
            throw new AssertionError("event "+n+" expected "+expected+" at seal, got "+take);
        if(take.requested)return;
        if(first==0)first=take.instant;
        if(take.cue==CORE_BLAST)blast=take.instant;
        if(take.cue==SETTLE && take.instant-blast<6_500_000_000L)
            throw new AssertionError("early settlement before the 8 s collapse "+take);
        quiet=0;
        System.out.println("FROSTBASES COLLAPSE SOUND #"+n+" "+take.cue+" +"+
            (take.instant-first)/1000000+" ms range="+take.radius+" "+take.sample);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        if(!RUN || failed)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || mc.getCurrentServer()==null ||
            !mc.getCurrentServer().ip.startsWith("127.0.0.1:") ||
            !mc.player.getGameProfile().getName().equals("LuckyLocal3"))return;
        if(!listening){
            mc.getSoundManager().addListener(SUBTITLES);
            listening=true;
            System.out.println("FROSTBASES COLLAPSE SOUND guest listening "+MODE);
        }
        try{
            for(Take t;(t=EVENTS.poll())!=null;)verify(t);
            if(passed || ++quiet<5)return;
            boolean dead=mc.player.isDeadOrDying();
            if(COVER && dead)throw new AssertionError("protected observer died");
            // Do not infer completion from a timeout. SETTLE is mandatory
            // with a living observer. The exposed observer must either hear
            // the completed collapse, or be dead and hear no synthetic end
            // even after the 160-tick scene would normally have completed.
            boolean complete=sent==22 && heard==22;
            boolean exposed=!COVER && dead && sent==21 && heard==21 &&
                blast!=0 && System.nanoTime()-blast>=8_200_000_000L;
            if(!complete && !exposed)return;
            passed=true;
            System.out.println("FROSTBASES OK collapseSound requests="+sent+" sources="+heard+
                " evacuation=19 final=1 blast=1 settle="+(complete?1:0)+" mode="+MODE+" guestDead="+dead);
        }catch(Throwable failure){
            failed=true;listening=false;
            mc.getSoundManager().removeListener(SUBTITLES);
            System.out.println("FROSTBASES FAIL collapseSound "+failure);
        }
    }
}
