package frostbases.client;

import frostbases.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Short, depth-tested sparks in the world. The server sends no other players' measurements. */
final class ProbeRenderer {
    private static final DustParticleOptions COLD=new DustParticleOptions(new Vector3f(.83f,.85f,.96f),.65f);
    private static final DustParticleOptions LIVE=new DustParticleOptions(new Vector3f(.04f,.93f,1f),.88f);
    private static final DustParticleOptions BREAK=new DustParticleOptions(new Vector3f(1,.17f,.035f),1.18f);
    private record Cue(long start,int kind) {}
    private static final Map<PowerNode,Cue> cues=new WeakHashMap<>();
    static void register() {
        LineProbe.onDisplay((n,value)->cues.put(n,new Cue(n.getLevel().getGameTime()+2L*(value&15),value>>4)));
    }
    static void tick() {
        if (cues.isEmpty() || Minecraft.getInstance().isPaused()) return;
        var level=Minecraft.getInstance().level;
        if (level==null) { cues.clear(); return; }
        var it=cues.entrySet().iterator();
        while (it.hasNext()) {
            var e=it.next();
            var node=e.getKey();
            var cue=e.getValue();
            int t=(int)(level.getGameTime()-cue.start());
            boolean broken=cue.kind()>=2;
            if (node==null || node.isRemoved() || node.getLevel()!=level || t>=(broken?19:10)) { it.remove(); continue; }
            if (t<0 || t%2!=0) continue;
            var at=Vec3.atCenterOf(node.getBlockPos());
            var dust=broken?BREAK:cue.kind()==1?LIVE:COLD;
            if (broken) {
                boolean missing=cue.kind()>=8;
                var toward=Direction.from3DDataValue(cue.kind()-(missing?8:2));
                var axis=Vec3.atLowerCornerOf(toward.getNormal());
                var across=Vec3.atLowerCornerOf((toward.getAxis().isVertical()?Direction.EAST:toward.getClockWise()).getNormal());
                var up=axis.cross(across);
                var end=at.add(axis.scale(missing?1:.495));
                if(missing){
                    var mark=end.add(across.scale((t%8-3)*.1)).add(up.scale((t%8-3)*.1));
                    level.addParticle(dust,mark.x,mark.y,mark.z,0,0,0);
                }
                for (int sign=-1;sign<=1;sign+=2) {
                    var q=end.add(across.scale(sign*.29)).add(up.scale((t%6-2)*.083));
                    level.addParticle(dust,q.x,q.y,q.z,0,0,0);
                }
            } else {
                double radius=node.type()==PowerType.CABLE?.32:.64;
                for (int i=0;i<3;i++) {
                    double a=t*.41+i*Math.PI*2/3;
                    level.addParticle(dust,at.x+radius*Math.cos(a),at.y+(t-4)*.067,at.z+radius*Math.sin(a),0,0,0);
                }
            }
        }
    }
}
