package frostbases.client;

import frostbases.*;
import frostbases.EquipmentSeries.Signal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** One spatial, load-driven loop per physical source. No polling packets or
 * per-pipe/cell loops. An idle display, removed node or unloaded world is silent. */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class EngineSound extends AbstractTickableSoundInstance {
    private static final Map<PowerNode,Track> TRACKS=new IdentityHashMap<>();
    private static final ArrayList<Track> NEAR=new ArrayList<>();
    private static final Comparator<Track> CLOSEST=Comparator
        .comparingDouble(Track::rank).thenComparingLong(t->t.node.getBlockPos().asLong());
    private final PowerNode node;
    private final Signal cue;
    private final EquipmentSeries series;

    private float target;

    // Initial block-entity data is read before a new LevelChunk is put
    // in the client cache. Resolve its already-running machines once
    // after insertion. No start, alert or client-to-server query here.
    @SubscribeEvent public static void loaded(ChunkEvent.Load event){
        if(!(event.getLevel() instanceof ClientLevel world) || world!=Minecraft.getInstance().level ||
            !(event.getChunk() instanceof LevelChunk chunk))return;
        for(var block:chunk.getBlockEntities().values())
            if(block instanceof PowerNode n && current(n)!=null)watch(n);
    }
    static void watch(PowerNode n){
        // A stand-alone turntable can animate the public gauges on a detached
        // copy. Never store it, even while the world is paused.
        if(current(n)!=null && n.getLevel() instanceof ClientLevel world && DeviceMix.loaded(world,n.getBlockPos()) &&
            world.getBlockEntity(n.getBlockPos())==n)
            TRACKS.computeIfAbsent(n,Track::new);
        else cut(n);
    }
    static void cut(PowerNode n){
        var old=TRACKS.remove(n);
        if(old!=null)old.silence();
    }
    static void clear(){silence();TRACKS.clear();}
    static void silence(){
        // F3+T changes sound buffers, not the physical state. Keep the
        // live observers. update() validates them before they can resume.
        for(var t:TRACKS.values()){
            t.silence();t.retry=t.check=0;
        }
        NEAR.clear();
    }
    private static Signal current(PowerNode n){
        if(n.type().engine())return n.moving()?Signal.ENGINE_WORK:null;
        return switch(n.type()){
            case SLUICE -> (n.dial()&PowerNode.FLOWING)==0?null:
                (n.dial()>>11&7)==4?Signal.SLUICE_RETURN:Signal.SLUICE_FILL;
            // Flow is calculated by the connected, unobstructed blower.
            // Ducts carry the same flag for their ribbons but never own audio.
            case BLOWER -> (n.dial()&6)==6?Signal.AIR_WORK:null;
            case CHARGER,FABRICATOR -> n.moving()?Signal.TRANSFORMER:null;
            default -> null;
        };
    }
    private static boolean present(Minecraft mc,PowerNode n){
        return mc.level!=null && mc.player!=null && !n.isRemoved() && n.getLevel()==mc.level
            && DeviceMix.loaded(mc.level,n.getBlockPos()) && mc.level.getBlockEntity(n.getBlockPos())==n;
    }
    private static int reach(Signal cue){
        return switch(cue){
            case SLUICE_FILL -> 13;
            case AIR_WORK,SLUICE_RETURN -> 12;
            case TRANSFORMER -> 7;
            default -> 16;
        };
    }
    // Gains include the different levels of the masters, before natural
    // distance attenuation. They do not change the radius of a warning.
    private static float gain(Signal cue,EquipmentSeries series){
        boolean nii=series==EquipmentSeries.STANDARD;
        return switch(cue){
            case ENGINE_WORK -> nii?.36f:.33f;
            case AIR_WORK -> .54f;
            case SLUICE_FILL -> .26f;
            case SLUICE_RETURN -> .18f;
            case TRANSFORMER -> nii?.43f:.47f;
            default -> throw new IllegalStateException("Expected a loop");
        };
    }

    // The short gas hiss is the alternate work take in the two
    // workshops. Clean extraction shares a real fan motor in all three.
    private static boolean jet(PowerNode n,Signal signal){
        return signal==Signal.AIR_WORK && n.series()!=EquipmentSeries.STANDARD && (n.dial()&(1<<17))!=0;
    }
    private static EquipmentSeries source(PowerNode n,Signal signal){
        return signal==Signal.AIR_WORK && !jet(n,signal)?EquipmentSeries.STANDARD:n.series();
    }
    private EngineSound(PowerNode n,Signal signal,float level){
        super(BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.fromNamespaceAndPath(FrostBases.ID,
            source(n,signal).soundPath(signal))),SoundSource.BLOCKS,RandomSource.create());
        node=n;cue=signal;series=n.series();looping=!jet(n,signal);
        if(cue==Signal.AIR_WORK && looping){
            pitch=series==EquipmentSeries.PHINEAS?.91f:series==EquipmentSeries.DESPICABLE?1.09f:1f;
        }
        target=level;volume=level*.31f;
        x=n.getBlockPos().getX()+.5;
        y=n.getBlockPos().getY()+.5;
        z=n.getBlockPos().getZ()+.5;
    }
    private void halt(){
        stop();
        Minecraft.getInstance().getSoundManager().stop(this);
    }

    @Override public void tick(){
        if(!present(Minecraft.getInstance(),node) || current(node)!=cue || node.series()!=series){
            stop();
            return;
        }
        volume+=(target-volume)*(target<volume?.57f:.37f);
    }

    private static final class Track {
        private final PowerNode node;
        private final Vec3 at;
        private EngineSound loop;
        private Signal signal;
        private double distance;
        private float head;
        private boolean baffled;
        private int check,retry,stroke;
        private Track(PowerNode n){node=n;at=n.getBlockPos().getCenter();}
        private void silence(){
            if(loop!=null)loop.halt();
            loop=null;
        }
        private double rank(){
            // Hysteresis keeps two machines on opposite sides of an aisle
            // from trading voices each step as the player walks between them.
            return distance*(loop==null?1:.87);
        }
        private void mix(Minecraft mc,Vec3 ear,float weight){
            var manager=mc.getSoundManager();
            if(check--<=0 || loop==null){
                baffled=Baffles.between(mc.level,ear,at);
                check=7;
            }
            float level=gain(signal,node.series())*weight*head*(baffled?.38f:1f)*(DeviceMix.subdued()?.48f:1f);
            if(loop==null || loop.isStopped() || --retry<=0 && !manager.isActive(loop)){
                silence();
                loop=new EngineSound(node,signal,level);
                manager.play(loop);
            }else loop.target=level;
            if(retry<=0)retry=12;
        }
    }

    @SubscribeEvent public static void update(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        DeviceMix.update(mc);
        if(TRACKS.isEmpty())return;
        if(mc.level==null || mc.player==null){clear();return;}
        if(mc.isPaused())return;
        Vec3 ear=mc.gameRenderer.getMainCamera().getPosition();
        boolean audible=mc.options.getSoundSourceVolume(SoundSource.BLOCKS)>0 &&
            mc.options.getSoundSourceVolume(SoundSource.MASTER)>0;
        var it=TRACKS.values().iterator();
        while(it.hasNext()){
            var t=it.next();
            var n=t.node;
            if(n.isRemoved() || n.getLevel()!=mc.level || (t.signal=current(n))==null){
                t.silence();it.remove();continue;
            }
            t.distance=t.at.distanceToSqr(ear);
            int radius=reach(t.signal);
            boolean hissing=jet(n,t.signal);
            // A short puff ages even out of range. Stepping up to the
            // grille later must not play it again.
            t.stroke=hissing?Math.min(t.stroke+1,12):0;
            if(!audible || t.distance>=radius*radius || t.stroke==12){
                t.silence();
                // Unloaded entities normally mark themselves removed.
                // Stagger a fallback identity check for replaced chunks.
                if(((mc.level.getGameTime()+n.getBlockPos().hashCode())&15)==0 && !present(mc,n))it.remove();
                continue;
            }
            if(!present(mc,n)){t.silence();it.remove();continue;}
            if(t.loop!=null && (t.loop.cue!=t.signal || t.loop.series!=n.series() || t.loop.looping==hissing))t.silence();
            t.head=DeviceMix.head(n,t.signal);
            if(hissing){
                t.head*=.35f*Math.min(1f,(12-t.stroke)*.16f);
            }else if(t.signal==Signal.AIR_WORK){
                // The motor stays directional at the grille without covering
                // quiet work two walls away. A simple duct never joins it.
                t.head*=Math.min(1f,16f/(float)Math.max(1,t.distance));
            }
            if(t.head==0)t.silence();
            else NEAR.add(t);
        }
        NEAR.sort(CLOSEST);
        int motors=0,fans=0,streams=0,count=0;
        for(var t:NEAR){
            if(t.signal==Signal.TRANSFORMER)continue;
            int slot=switch(t.signal){
                case ENGINE_WORK -> motors++;
                case AIR_WORK -> fans++;
                default -> streams++;
            };
            if(slot>=2 || count>=4)t.silence();
            else{
                count++;
                t.mix(mc,ear,(slot==0?1f:.59f)*(count<=2?1f:.73f));
            }
        }
        // A small charger hum is only useful in a quiet corner.
        boolean room=count<2;
        for(var t:NEAR)if(t.signal==Signal.TRANSFORMER){
            if(room){t.mix(mc,ear,count==0?1f:.78f);room=false;}
            else t.silence();
        }
        NEAR.clear();
    }
}
