package frostbases.client;

import frostbases.*;
import frostbases.EquipmentSeries.Signal;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/**
 * Two clocks. The post alone owns the duration of a real incident. Short
 * server strokes always exist for stock clients. A listener with the two
 * parts installed follows the audio channel to its end, never the redstone
 * edge or a guessed number of ticks for the length of a recording.
 */
final class AlarmAnswer {
    private static final ResourceLocation A=ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"local_scene.alarm_start");
    private static final ResourceLocation B=ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"local_scene.alarm_reply");
    private static final Map<BlockPos,Call> calls=new HashMap<>();
    private static PowerNode horn;
    private static long started;
    private static final int BREATHER=76;
    private static int evacuating;
    private enum Part { FIRST, REPLY, STOCK }
    private static boolean present(Minecraft mc,ResourceLocation id){
        var e=mc.getSoundManager().getSoundEvent(id);
        return e!=null && e.getWeight()>0;
    }
    private static final class Call {
        final PowerNode prop;
        final EquipmentSeries series;
        final boolean personal;
        Tone sound;
        int age,breakLeft;
        boolean ended;
        Call(PowerNode n,boolean voices){
            prop=n;series=n.series();personal=voices;
        }
        Tone start(ResourceLocation id,Part part){
            age=0;breakLeft=0;
            sound=new Tone(this,id,part);
            return sound;
        }
        void close(){
            if(sound!=null){
                sound.finish();
                Minecraft.getInstance().getSoundManager().stop(sound);
            }
            sound=null;breakLeft=0;
        }
        boolean audible(Minecraft mc){
            var p=prop.getBlockPos();
            return !prop.isRemoved() && mc.level==prop.getLevel() && mc.player!=null &&
                p.closerToCenterThan(mc.player.getEyePosition(),32) && DeviceMix.loaded(mc.level,p) &&
                mc.level.getBlockEntity(p)==prop && prop.series()==series &&
                (!personal || LocalSound.enabled()) && mc.options.getSoundSourceVolume(SoundSource.BLOCKS)>0 &&
                mc.options.getSoundSourceVolume(SoundSource.MASTER)>0;
        }
        boolean current(){
            int bits=prop.dial(),kind=bits>>>11&7;
            return (bits&15)==7 && (kind==1 || kind==2) && (bits>>>7&15)!=1 && (bits&1<<22)==0;
        }
        // Never start a delayed reply on a former power node. The server
        // packet may precede the visual lamp update by a tick or two.
        boolean advance(Minecraft mc){
            if(!audible(mc))return false;
            age++;
            if(!current()){
                if(age<4 && !ended && sound!=null && sound.part!=Part.REPLY)return true;
                int bits=prop.dial();
                if((bits&15)!=3 || (bits&PowerNode.HORN_DECAY)==0 || (bits&1<<22)!=0 ||
                   (bits>>>7&15)==1 || sound==null || sound.part!=Part.FIRST)return false;
                ended=true;
            }else if(ended)return false;
            if(sound!=null){
                if(age<=2 || mc.getSoundManager().isActive(sound))return true;
                var done=sound.part;
                sound=null;
                if(!personal || ended || !current())return false;
                if(done==Part.FIRST){
                    if(!present(mc,B))return false;
                    mc.getSoundManager().play(start(B,Part.REPLY));
                }else breakLeft=BREATHER;
            }else if(--breakLeft<=0){
                if(!current() || !present(mc,A))return false;
                mc.getSoundManager().play(start(A,Part.FIRST));
            }
            return true;
        }
    }
    /** Co-located horns sum at the listener. Scale only the horns in this
     * cluster; a distant, independent alarm keeps its full level. */
    private static final class Tone extends AbstractTickableSoundInstance {
        final Call call;
        final Part part;
        private int check;
        private boolean baffled;
        Tone(Call call,ResourceLocation id,Part part){
            super(SoundEvent.createVariableRangeEvent(id),SoundSource.BLOCKS,RandomSource.create());
            this.call=call;this.part=part;
            var at=call.prop.getBlockPos().getCenter();x=at.x;y=at.y;z=at.z;
            pitch=1;volume=level();
        }
        private float level(){
            if(check--<=0){
                var mc=Minecraft.getInstance();
                baffled=Baffles.between(mc.level,mc.gameRenderer.getMainCamera().getPosition(),call.prop.getBlockPos().getCenter());
                check=6;
            }
            int near=0;
            for(var c:calls.values()){
                if(c!=call && c.sound!=null && c.prop.getBlockPos().closerThan(call.prop.getBlockPos(),10))near++;
            }
            return (baffled?.38f:1f)*(evacuating>0?.48f:1f)*(near==0?1f:Math.max(.16f,1f/(1+.79f*near)));
        }
        @Override public void tick(){
            if(this!=call.sound){stop();return;}
            float target=level();
            volume+= (target-volume)*(target<volume?.93f:.22f);
        }
        void finish(){stop();}
    }
    static void cut(BlockPos at){
        var old=calls.remove(at);
        if(old!=null)old.close();
    }
    static void silence(){
        for(var c:calls.values())c.close();
        calls.clear();evacuating=0;
    }
    // A real evacuation owns the foreground. Other rooms keep their
    // technical alert, with no overlapping personal response.
    static void safety(){
        if(evacuating==0)calls.values().removeIf(c->{
            if(!c.personal)return false;
            c.close();return true;
        });
        evacuating=10;
    }
    static void reset(){horn=null;}
    static void interrupt(long now,int duration){horn=null;}
    static boolean activeCall(){
        for(var c:calls.values())if(c.sound!=null)return true;
        return false;
    }
    static boolean route(Minecraft mc,PlaySoundEvent event,BlockPos at,Signal signal){
        if(signal==Signal.EVACUATION || signal==Signal.FINAL_CALL || signal==Signal.CORE_BLAST){
            cut(at);safety();
            return false;
        }
        if(signal!=Signal.WATCH_ALARM && signal!=Signal.WATCH_ANSWER){
            if(signal==Signal.OFF || signal==Signal.BLACK_OUT || signal==Signal.DRILL_CALL)cut(at);
            return false;
        }
        if(event.getSound() instanceof Tone)return true;
        if(!DeviceMix.loaded(mc.level,at) || !(mc.level.getBlockEntity(at) instanceof PowerNode n) ||
           n.type()!=PowerType.HORN)return false;
        var old=calls.get(at);
        if(old!=null){
            if(old.personal && old.prop==n && old.audible(mc) && !old.ended &&
               (old.current() || old.age<4)){
                event.setSound(null);
                return true;
            }
            cut(at);
        }
        // Partial/disabled packs keep the complete mechanical rhythm,
        // including answers. Never take ownership of half an alarm.
        boolean personal=evacuating==0 && n.series()==EquipmentSeries.DESPICABLE && LocalSound.enabled() &&
            present(mc,A) && present(mc,B);
        var call=new Call(n,personal);
        if(!call.audible(mc))return false;
        calls.put(at.immutable(),call);
        event.setSound(call.start(personal?A:event.getSound().getLocation(),personal?Part.FIRST:Part.STOCK));
        return true;
    }
    static void update(Minecraft mc){
        if(evacuating>0)evacuating--;
        var it=calls.values().iterator();
        while(it.hasNext()){
            var call=it.next();
            if(!call.advance(mc)){call.close();it.remove();}
        }
    }
    static void alert(long now,Signal signal,BlockEntity source,SoundInstance sound,int duration){
        if((signal==Signal.WATCH_ALARM || signal==Signal.WATCH_ANSWER) && source instanceof PowerNode n &&
           n.type()==PowerType.HORN && n.series()==EquipmentSeries.DESPICABLE){
            horn=n;started=now;
        }else if(signal==Signal.EVACUATION || signal==Signal.CORE_BLAST)reset();
    }
    static boolean live(BlockEntity prop,long now){
        if(!(prop instanceof PowerNode n) || n.isRemoved())return false;
        var call=calls.get(n.getBlockPos());
        if(call!=null && call.prop==prop && call.personal)return call.sound!=null && call.current();
        int bits=n.dial();
        return prop==horn && now-started<=36 && (bits&7)==7 && (bits>>>7&15)!=1 && (bits&1<<22)==0;
    }
    static boolean active(BlockEntity prop,long now){
        return live(prop,now) && TheatreCues.visibleProp(prop);
    }
    static void tick(Minecraft mc,long now){
        if(horn!=null && (mc.player==null || now-started>4 && !live(horn,now)))reset();
    }
}
