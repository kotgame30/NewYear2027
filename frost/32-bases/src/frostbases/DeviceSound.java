package frostbases;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import frostbases.EquipmentSeries.Signal;
import static frostbases.EquipmentSeries.Signal.*;

/** One authorised physical action, one server sound. No client prediction or separate location packet. */
final class DeviceSound {
    private DeviceSound() {}

    static SoundEvent event(EquipmentSeries series,Signal signal){
        return BuiltInRegistries.SOUND_EVENT.get(FrostBases.key(series.soundPath(signal)));
    }

    private static boolean testHorn(Station desk,ServerLevel level){
        if(desk.lit || desk.jam)return true;
        if(desk.group==null)return false;
        for(var horn:desk.group.posts){
            if(horn.type==PowerType.HORN && horn.live && horn.mode!=1 && !horn.previous &&
               horn.group==desk.group && horn.lastRing<=level.getGameTime() && desk.group.desk(horn)==desk &&
               horn.at.closerThan(desk.at,12))return true;
        }
        return false;
    }

    static void local(PowerNode node,net.minecraft.server.level.ServerPlayer listener,Signal signal,float volume){
        if(node.getLevel()!=listener.level() || !node.getBlockPos().closerToCenterThan(listener.getEyePosition(),8))return;
        var p=node.getBlockPos().getCenter();
        listener.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
            net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(event(node.series(),signal)),
            SoundSource.BLOCKS,p.x,p.y,p.z,volume,1f,listener.level().getRandom().nextLong()));
    }
    static void play(PowerNode node,Signal signal){
        if(!(node.getLevel() instanceof ServerLevel level))return;
        if(signal==DRILL_CALL && node.type()==PowerType.PATROL && testHorn(node.station,level))signal=CONTACT;
        float volume=switch(signal){
            case CONTACT_BELL, FIX, FIRE, FINAL_CALL, RAIL_SHOT -> 1f;
            case WATCH_ALARM, WATCH_ANSWER -> 1f;
            case JET_VALVE -> .96f;
            case RAIL_CHARGE -> .84f;
            case JET_BURST -> .66f;
            case AIR_REVERSE -> .68f;
            case AIR_STOP -> .52f;
            case FLOW_START, DRAIN_START -> .48f;
            case TRAP_GATE_WARN -> .97f;
            case NOOSE_DRAW -> .81f;
            case RAM_HIT, GRATE_FREE -> .72f;
            case WATCH_CLEAR -> .74f;
            case FILTER_REST -> .52f;
            case TRAP_CATCH, TRAP_COMPRESS, TRAP_GATE_STOP -> .84f;
            case TRAP_GATE, TRAP_RAM -> .76f;
            default -> .63f;
        };
        float pitch=signal==CLOSE && node.type()==PowerType.HATCH ? 1.32f : 1f;
        level.playSound(null,node.getBlockPos(),event(node.series(),signal),SoundSource.BLOCKS,volume,pitch);
    }

    /** At short range the nozzle and the wet impact share nearly the same position. */
    static void splat(Station f,Vec3 point){
        float volume=point.distanceToSqr(f.at.getCenter())<4 ? .28f : .54f;
        f.level().playSound(null,point.x,point.y,point.z,event(f.n.series(),TRAP_SPLAT),SoundSource.BLOCKS,volume,1f);
    }
}
