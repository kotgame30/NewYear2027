package frostbases.client;

import frostbases.EquipmentSeries;
import frostbases.EquipmentSeries.Signal;
import frostbases.FrostBases;
import frostbases.PowerNode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;

/** Coordinate the tails already delivered by the server, per physical source.
 * Never stops another block, a whole category, or audio owned by another mod. */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class DeviceMix {
    private DeviceMix(){}
    private enum Part { GATE, MOTOR, VAULT, SCREEN, CHANNEL, SEAL, GRATE, WATER, RAIL, VALVE }
    private record Key(BlockPos at,Part part){}
    private record Take(Signal signal,SoundInstance instance,long tick){}
    private static final Map<Key,Take> PLAYING=new HashMap<>();
    private record Landing(SoundInstance stop,long received,long travel){}
    private static final Map<Key,Landing> LANDINGS=new HashMap<>();
    // Only the source-open notification can come from the audio thread.
    private static final Map<SoundInstance,Long> OPENED=new ConcurrentHashMap<>();
    private static final Map<Integer,Contact> BITS=new HashMap<>();
    private static ClientLevel scene;
    private static long now,quiet;

    static boolean loaded(ClientLevel level,BlockPos at){
        // ClientLevel.hasChunk is unconditionally true in 1.21.1. Ask
        // the client cache for a real full chunk without an empty fallback.
        return level.getChunkSource().hasChunk(at.getX()>>4,at.getZ()>>4);
    }
    private static void scene(ClientLevel level){
        if(level==scene)return;
        var sounds=Minecraft.getInstance().getSoundManager();
        for(var take:PLAYING.values())sounds.stop(take.instance);
        PLAYING.clear();LANDINGS.clear();OPENED.clear();
        for(var bit:BITS.values())bit.end();
        BITS.clear();
        now=quiet=0;
        AlarmAnswer.silence();
        ActionVoices.reset();
        scene=level;
    }

    // Each paid stroke refreshes the same source. If several packets
    // arrive on one slow frame the motor still starts only once.
    private static final class Contact extends net.minecraft.client.resources.sounds.AbstractTickableSoundInstance{
        final BlockPos at;
        final float strength,radius;
        long paid,check;
        Contact(BlockPos at,net.minecraft.sounds.SoundEvent sound,float gain){
            super(sound,SoundSource.BLOCKS,net.minecraft.util.RandomSource.create());
            this.at=at.immutable();paid=now;radius=sound.getRange(gain);strength=volume=gain;
            looping=true;pitch=1;
            var center=at.getCenter();
            x=center.x;y=center.y;z=center.z;
            refresh(Minecraft.getInstance());
        }
        void end(){
            stop();
            Minecraft.getInstance().getSoundManager().stop(this);
        }
        void refresh(Minecraft mc){
            var ear=mc.gameRenderer.getMainCamera().getPosition();
            volume=strength*(Baffles.between(mc.level,ear,at.getCenter())?.38f:1f);
            check=now+4;
        }
        @Override public void tick(){
            var mc=Minecraft.getInstance();
            if(mc.level!=scene || scene==null || mc.player==null || now-paid>14 ||
               !loaded(scene,at) || !at.closerToCenterThan(mc.player.position(),radius)){
                stop();return;
            }
            if(now>=check)refresh(mc);
        }
    }
    public static void drill(int lease,BlockPos at,int finish,float gain){
        var mc=Minecraft.getInstance();
        scene(mc.level);
        var last=BITS.remove(lease);
        if(finish<0 || finish>=EquipmentSeries.values().length || !(gain>0 && gain<=1.25f) ||
           scene==null || mc.player==null || !loaded(scene,at)){
            if(last!=null)last.end();
            return;
        }
        var id=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(FrostBases.ID,
            EquipmentSeries.values()[finish].soundPath(Signal.DRILL));
        var sound=net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.get(id);
        if(sound==null || !at.closerToCenterThan(mc.player.position(),sound.getRange(gain))){
            if(last!=null)last.end();
            return;
        }
        var sounds=mc.getSoundManager();
        if(last!=null && last.at.equals(at) && last.strength==gain && last.getLocation().equals(id)
                && !last.isStopped() && (now-last.paid<4 || sounds.isActive(last))){
            last.paid=now;
            BITS.put(lease,last);
            return;
        }
        if(last!=null)last.end();
        var bit=new Contact(at,sound,gain);
        BITS.put(lease,bit);sounds.play(bit);
    }

    private static void cut(BlockPos at,Part part){
        var key=new Key(at,part);
        LANDINGS.remove(key);
        var old=PLAYING.remove(key);
        if(old==null)return;
        OPENED.remove(old.instance);
        Minecraft.getInstance().getSoundManager().stop(old.instance);
    }

    /** If a frame stalls, the server's movement and confirmed impact can
     * arrive together. Keep the audible order even when the shorter OGG
     * decodes first. A reversal simply discards the outstanding impact. */
    @SubscribeEvent public static void opened(PlaySoundSourceEvent event){
        if(!OPENED.isEmpty() && event.getSound()!=null)OPENED.replace(event.getSound(),System.nanoTime());
    }
    private static int travel(Signal signal){
        return switch(signal){
            case OPEN, TRAP_GATE -> 235;
            case CLOSE -> 350;
            case SEAL, SHELF_SLIDE -> 495;
            default -> 0;
        };
    }
    private static boolean early(Key key,SoundInstance stop){
        var movement=PLAYING.get(key);
        if(movement==null)return false;
        Long start=OPENED.get(movement.instance);
        if(start==null)return false;
        long time=System.nanoTime();
        float pitch=movement.instance.getSound()==null?1f:Math.clamp(movement.instance.getPitch(),1f,2f);
        long span=(long)(travel(movement.signal)*1_000_000L/pitch);
        if(start!=0 && time-start>=span)return false;
        LANDINGS.put(key,new Landing(stop,time,span));
        return true;
    }

    // Run after acoustic panels have selected the actual SoundInstance.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void played(PlaySoundEvent event){
        var mc=Minecraft.getInstance();
        var sound=event.getSound();
        if(sound==null || !mc.isSameThread() || mc.level==null || sound.isRelative() ||
            sound.getSource()!=SoundSource.BLOCKS || sound.isLooping())return;
        var id=sound.getLocation();
        if(!FrostBases.ID.equals(id.getNamespace()))return;
        var signal=Signal.byPath(id.getPath());
        if(signal==null)return;
        scene(mc.level);
        if(signal.danger())quiet=Math.max(quiet,now+switch(signal){
            case CORE_BLAST -> 74;
            case EVACUATION, FINAL_CALL, ALARM, WATCH_ALARM, WATCH_ANSWER, SETTLE -> 37;
            default -> 18;
        });
        var at=BlockPos.containing(sound.getX(),sound.getY(),sound.getZ());
        ActionVoices.signal(at,signal,sound);
        if(signal==Signal.WATCH_ALARM || signal==Signal.WATCH_ANSWER)cut(at,Part.SEAL);
        if(AlarmAnswer.route(mc,event,at,signal))return;
        if(signal==Signal.IMPACT)TurretRenderer.impact(sound);
        // The sound packet can be a tick ahead of the block entity update.
        // Remove the old observation before it can start a loop on the stop.
        if(signal==Signal.ENGINE_STOP && loaded(mc.level,at) &&
            mc.level.getBlockEntity(at) instanceof PowerNode node && node.type().engine())
            EngineSound.cut(node);
        if(signal==Signal.CRT_OFF)cut(at,Part.CHANNEL);
        if(signal==Signal.RAIL_SHOT || signal==Signal.BLACK_OUT || signal==Signal.OFF ||
           signal==Signal.COOL || signal==Signal.POWER_LOST)cut(at,Part.RAIL);
        if(signal==Signal.BLACK_OUT || signal==Signal.OFF || signal==Signal.COOL)cut(at,Part.VALVE);
        if(signal==Signal.OFF || signal==Signal.BLACK_OUT || signal==Signal.CORE_BLAST)cut(at,Part.SEAL);
        // Keep the explosion free to decay even when the equipment is dismantled.
        Part group=switch(signal){
            case OPEN, CLOSE, SHELF_SLIDE, SEAL, DOOR_STOP, SEAL_STOP -> Part.GATE;
            case ENGINE_START, ENGINE_STOP -> Part.MOTOR;
            case SAFE_UNLOCK, SAFE_CLOSE, BREACHED -> Part.VAULT;
            case CRT_ON, CRT_OFF -> Part.SCREEN;
            case TUNER -> Part.CHANNEL;
            case EVACUATION, FINAL_CALL, WATCH_ALARM, WATCH_ANSWER, DRILL_CALL -> Part.SEAL;
            case TRAP_GATE, TRAP_GATE_STOP, TRAP_WINCH -> Part.GRATE;
            case FLOW_START, DRAIN_START -> Part.WATER;
            case RAIL_CHARGE -> Part.RAIL;
            case JET_VALVE -> Part.VALVE;
            default -> null;
        };
        if(group==null)return;
        var key=new Key(at,group);
        if(signal==Signal.EVACUATION){
            // Preserve the first pulse at full level. Several adjacent
            // repeaters may receive the same beat at the same instant.
            int peers=0;
            for(var entry:PLAYING.entrySet()){
                var source=entry.getKey().at;
                var take=entry.getValue();
                if(!at.equals(source) && at.closerThan(source,9) && now-take.tick<8 &&
                    (take.signal==Signal.EVACUATION || take.signal==Signal.FINAL_CALL))peers++;
            }
            if(peers>0){
                sound=Baffles.attenuate(sound,1f/((peers+1)*(peers+1)));
                event.setSound(sound);
            }
        }
        if((signal==Signal.DOOR_STOP || signal==Signal.SEAL_STOP || signal==Signal.TRAP_GATE_STOP) &&
            early(key,sound)){
            event.setSound(null);
            return;
        }
        cut(at,group);
        if(travel(signal)>0)OPENED.put(sound,0L);
        PLAYING.put(key,new Take(signal,sound,now));
    }

    /** Leave the starter's teeth audible. A listener entering mid-cycle gets
     * only the steady motor, without a second synthetic start. */
    static float head(PowerNode node,Signal loop){
        Part group=loop==Signal.ENGINE_WORK?Part.MOTOR:
            loop==Signal.SLUICE_FILL || loop==Signal.SLUICE_RETURN?Part.WATER:null;
        if(group==null)return 1;
        var head=PLAYING.get(new Key(node.getBlockPos(),group));
        if(head==null)return 1;
        if(head.signal==Signal.ENGINE_STOP && now-head.tick<6)return 0;
        int transition=switch(head.signal){
            case ENGINE_START -> node.series()==EquipmentSeries.STANDARD?20:14;
            case FLOW_START, DRAIN_START -> 6;
            default -> 0;
        };
        if(transition==0)return 1;
        return Math.clamp((now-head.tick-transition+1)/4f,0f,1f);
    }

    static boolean subdued(){return quiet>now || AlarmAnswer.activeCall();}
    static void update(Minecraft mc){
        scene(mc.level);
        if(scene==null || mc.isPaused())return;
        now++;
        AlarmAnswer.update(mc);
        ActionVoices.tick(mc,now);
        if(!BITS.isEmpty())BITS.values().removeIf(bit->{
            if(!bit.isStopped() && now-bit.paid<=14 && loaded(scene,bit.at))return false;
            bit.end();
            return true;
        });
        if(PLAYING.isEmpty())return;
        var sounds=mc.getSoundManager();
        ArrayList<SoundInstance> ready=null;
        var it=PLAYING.entrySet().iterator();
        while(it.hasNext()){
            var pair=it.next();
            var take=pair.getValue();
            long age=now-take.tick;
            boolean unloaded=!loaded(scene,pair.getKey().at);
            if(!unloaded && age>5 && (take.signal==Signal.WATCH_ALARM || take.signal==Signal.WATCH_ANSWER || take.signal==Signal.RAIL_CHARGE)){
                var e=scene.getBlockEntity(pair.getKey().at);
                unloaded=!(e instanceof PowerNode n) || (n.dial()&3)!=3 ||
                    (take.signal==Signal.WATCH_ALARM || take.signal==Signal.WATCH_ANSWER) &&
                    ((n.dial()&4)==0 || (n.dial()>>>7&15)==1 || (n.dial()&1<<22)!=0);
            }
            if(!unloaded && age>2 && (take.signal==Signal.EVACUATION || take.signal==Signal.FINAL_CALL) &&
                scene.getBlockEntity(pair.getKey().at) instanceof PowerNode n){
                int bits=n.dial(),kind=bits>>>11&7;
                if(n.type()==frostbases.PowerType.HORN)unloaded=(bits&7)!=7 || kind!=5;
                if(n.type()==frostbases.PowerType.LAST_SEAL)unloaded=(bits&4)==0 || kind!=2 || (bits&PowerNode.SEAL_PAUSED)!=0;
            }
            if(unloaded || age>220 || age>30 && age%10==0 && !sounds.isActive(take.instance)){
                if(unloaded)sounds.stop(take.instance);
                LANDINGS.remove(pair.getKey());
                OPENED.remove(take.instance);
                it.remove();
                continue;
            }
            var landing=LANDINGS.get(pair.getKey());
            if(landing==null)continue;
            long time=System.nanoTime(),start=OPENED.getOrDefault(take.instance,0L);
            // Bound the delay for a muted or missing third-party replacement.
            if((start==0 || time-start<landing.travel) && time-landing.received<610_000_000L)continue;
            LANDINGS.remove(pair.getKey());
            OPENED.remove(take.instance);
            if(ready==null)ready=new ArrayList<>();
            ready.add(landing.stop);
        }
        // SoundManager.play posts a new event. Never re-enter the iterator.
        if(ready!=null)ready.forEach(sounds::play);
    }

    static void reloaded(){
        scene(null);
        AlarmAnswer.silence();
        EngineSound.silence();
        TheatreCues.leaveSite();
    }

    /** Stop only our own effects on a private range transition. */
    public static void leaveSite(){
        var mc=Minecraft.getInstance();
        if(!mc.isSameThread() || !Boolean.getBoolean("frostbases.field15") ||
            !mc.hasSingleplayerServer() || mc.getSingleplayerServer().isPublished())return;
        scene(null);EngineSound.silence();TheatreCues.leaveSite();
    }
    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event){
        scene(null);
        ActionVoices.forgetTakes();
        EngineSound.clear();
    }
}
