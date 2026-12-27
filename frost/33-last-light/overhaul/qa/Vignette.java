package d03;

import java.util.*;
import net.minecraft.world.phys.Vec3;

import static java.lang.Math.*;
import static d03.GlassQA.*;

/** A short observer-camera pass in the same game client. Each sweep is a real
 * camera translation and rotation with geometry, depth and particles redrawn.
 * Distances are in blocks. Camera centres come from the matched still survey.
 */
final class Vignette {
    static final boolean active=mode.equals("tourvignetteanglesfilm");
    // Field of view, target distance, truck, lift, dolly, and aim travel.
    record Move(double fov,double focus,double x,double y,double z,double drift){}
    static final Map<String,Move> marks=Map.ofEntries(
        Map.entry("alignMain",  new Move(81.4,2.14,.36,.127,.20,.035)),
        Map.entry("portal",     new Move(65,13,-1.93,.74,2.17,.23)),
        Map.entry("pathway",    new Move(72,12,.64,.91,2.48,.26)),
        Map.entry("well",       new Move(71,5.61,-1.25,-.28,1.52,-.72)),
        Map.entry("lower",      new Move(65,9,-1.43,.77,1.30,-.45)),
        Map.entry("gables",     new Move(71,7,.98,.50,1.59,.18)),
        Map.entry("banks",      new Move(63,5.80,1.88,-.39,.10,.46)),
        Map.entry("roofLight",  new Move(70,6.12,-.76,.40,.68,-.19)),
        Map.entry("lampGallery",new Move(69,12,.38,.20,1.98,.12)),
        Map.entry("ignition",   new Move(64,8,.93,.58,1.37,.14)),
        Map.entry("gate",       new Move(70,13,-1.46,.75,2.43,-.14)),
        Map.entry("sunbeam",    new Move(62,12,1.75,1.68,1.69,.06)),
        Map.entry("arcade",     new Move(67,9.12,-.37,.32,2.69,-.20)),
        Map.entry("lampTeardrop",new Move(68,4.14,.75,.22,.33,.15)),
        Map.entry("warmRoot",   new Move(64,9.66,1.61,.80,.31,.14)),
        Map.entry("vault",      new Move(68,21,-1.05,1.87,2.05,.21)),
        Map.entry("apex",       new Move(70,20,-2.16,.62,-2.49,-.26)));
    static boolean include(String name){return marks.containsKey(name);}
    static boolean evening(String name){
        return name.equals("portal")||name.equals("gables")||name.equals("roofLight")||name.equals("arcade");
    }
    static Track.Lens view(GlassQA qa){
        if(qa.time<1||qa.step>=scenes.length)return null;
        final String id=scenes[qa.step];
        var move=marks.get(id);
        if(move==null)return null;
        var a=views[qa.step];
        var centre=new Vec3(a[0],a[1]+1.62,a[2]);
        var angle=toRadians(a[3]);
        var forward=Vec3.directionFromRotation((float)a[4],(float)a[3]);
        var along=new Vec3(-sin(angle),0,cos(angle));
        var right=new Vec3(-cos(angle),0,-sin(angle));
        int settle=qa.step==0?152:54;
        // Record one exact dolly position per client tick, independent of GPU cadence.
        double t=max(0,min(1,(qa.time-settle-1)/89.));
        // A little velocity at the ends for matching successive directions.
        double phase=(t-.5)*.49-.255*cos(t*PI);
        Vec3 at=centre.add(right.scale(move.x*phase)).add(0,move.y*phase,0).add(along.scale(move.z*phase));
        Vec3 focus=centre.add(forward.scale(move.focus)).add(right.scale(move.drift*phase));
        return new Track.Lens(id,at,focus,move.fov,false);
    }
}
