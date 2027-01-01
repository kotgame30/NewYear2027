package fw.market;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/** The driver parks on a straight, validated strip. No travel in unloaded chunks,
 * terrain clearing, pushing passengers, or tickets. The same strip is used to reverse. */
final class Manoeuvre {
    private final Foma f;
    private double span;
    private int progress,ticks;
    private boolean leaving,parked=true,ready;
    Manoeuvre(Foma f){this.f=f;}
    boolean busy(){return !parked||leaving;}
    private double space(){
        if(Gelik.occupied(f)||f.trunk.busy())return 0;
        var w=(ServerLevel)f.level();
        double room=1.64;
        for(int i=1;i<=4;i++){
            var ahead=new Parking.Site(f.site.at(0,i),f.site.turn());
            if(!w.hasChunksAt(ahead.pos().offset(-5,0,-5),ahead.pos().offset(5,0,5))||
                    Parking.check(w,ahead)!=null)break;
            room++;
        }
        return clear(0,room)?room:0;
    }
    private boolean clear(double from,double to){
        // Swept volume, including both bumpers and spare. Works for every quarter turn.
        var box=new AABB(f.local(-1.04,0,-2.41+from-f.roll()),f.local(1.04,2.2,2.78+to-f.roll()));
        if(f.level().getBlockCollisions(f,box).iterator().hasNext())return false;
        return f.level().getEntities(f,box,e->!e.isSpectator()&&(e instanceof LivingEntity||e.isVehicle()||
            e.canBeCollidedWith()&&!(e instanceof Gelik))).isEmpty();
    }
    void arrive(){
        span=space();
        if(span==0)return;
        f.shutTrunk();f.routine.place(false);
        f.routine.arriving();
        parked=leaving=ready=false;
        progress=0;ticks=22+(int)(span*6);
        f.roll((float)span);
    }
    boolean departed(){
        if(ready)return true;
        if(!leaving&&parked){
            span=space();
            if(span==0)return false;
            leaving=true;Gelik.closeDoors(f);
            f.voice.react(f,null,"leave");
        }
        return false;
    }
    void stay(){
        if(!leaving)return;
        if(!parked||ready){progress=ticks-progress;parked=false;}
        leaving=ready=false;
    }
    boolean tick(){
        if(ready)return true;
        if(parked){
            if(!leaving)return false;
            if(!f.routine.depart())return true;
            parked=false;progress=0;ticks=22+(int)(span*6);
        }
        if(!clear(leaving?f.roll():0,leaving?span:f.roll()))return true;
        if(progress==0)f.voice.cue(f,"drive");
        double k=Foma.ease(0,ticks,++progress);
        f.roll((float)(span*(leaving?k:1-k)));
        if(progress>=ticks){
            parked=true;ready=leaving;
            if(!leaving)f.routine.parked();
        }
        return true;
    }
}
