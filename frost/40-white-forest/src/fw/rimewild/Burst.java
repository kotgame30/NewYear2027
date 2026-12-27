package fw.rimewild;

import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Committed motion, in blocks since the start of the cast. Shared by the server
 * and the local interpolation of fast moves. There is still just one server
 * movement, one collision and one damage decision. No mob steers toward a
 * later player position once the tell has started.
 */
enum Burst {
    DIVE(7,14,.846,6.65), LUNGE(8,14,1.74,4.76), LEAP(4,13,1.05,1.45),
    CHARGE(18,33,0,0), RAM(16,29,0,0);
    final int first,last;
    final double shortOf,cap;
    Burst(int from,int to,double stop,double max){first=from;last=to;shortOf=stop;cap=max;}
    static Burst of(String name){
        return switch(name){
            case "dive"->DIVE;
            case "lunge"->LUNGE;
            case "leap"->LEAP;
            case "rush"->CHARGE;
            case "ram"->RAM;
            default->null;
        };
    }
    boolean live(int t){return t>=first&&t<=last;}
    static float gallop(float t,boolean angry){
        if(!angry||t<=17)return t;
        // The same two strides take 14 ticks instead of 16. The retained
        // recovery keeps a fair punish window after the furious pass.
        return t<=31?17+(t-17)*(16f/14f):33+(t-31)*(15f/17f);
    }
    double lengthAt(int tick,boolean angry){
        double time=gallop(tick,this==CHARGE&&angry);
        double total=0,top=this==CHARGE?.849:.576;
        for(int i=first;i<=last;i++)
            total+=top*Math.min(1,.49+.27*Math.min(i-first,last-i))*Math.clamp(time-i+1,0,1);
        return total;
    }
    double pace(int i,boolean angry){return lengthAt(i,angry)-lengthAt(i-1,angry);}
    Vec3 at(Denizen m,int tick,Vec3 span){
        if(tick<first)return Vec3.ZERO;
        if(cap==0)return m.forward().scale(lengthAt(tick,m.loss()==3));
        Vec3 travel=m.forward().scale(Math.clamp(span.horizontalDistance()-shortOf,0,cap));
        if(this==DIVE)travel=travel.add(0,Math.clamp(span.y+.46,-5,2),0);
        return travel.scale(Rig.ease((float)(tick-first+1)/(last-first+1)));
    }
    void advance(Denizen m,int tick){
        if(!live(tick))return;
        Vec3 span=m.aim.subtract(m.start);
        Vec3 delta=at(m,tick,span).subtract(at(m,tick-1,span));
        if(!m.isNoGravity()&&Combat.floor(m,m.position().add(delta),.72,1.38)==null)return;
        Combat.move(m,delta);
    }
    // Vanilla already receives a new authoritative packet every tick here.
    // Predict the next interpolation endpoint while the windup-locked path
    // remains safe. Never steer through a wall or fill a gap in the terrain.
    void interpolate(Denizen m){
        // Entity logic runs before ClientLevel advances its clock. Render uses
        // xOld -> x, so this endpoint belongs to the following interpolation tick.
        int t=m.age()+2;
        if(t<first||t>last+(this==DIVE?15:3))return;
        Vector3f data=m.getEntityData().get(Denizen.TRAVEL);
        Vec3 span=new Vec3(data.x,data.y,data.z);
        Vec3 pos=m.position();
        Vec3 aim=m.focus().subtract(span).add(at(m,t,span));
        if(this==DIVE&&t>=17){
            int beats=Math.min(11,t-16);
            aim=aim.add(m.forward().scale(.139*beats)).add(0,.154*beats,0);
        }
        Vec3 correction=aim.subtract(pos);
        if(this!=DIVE)correction=Combat.flat(correction);
        double dist=correction.lengthSqr();
        if(dist<1.0e-8||dist>9.2||correction.dot(m.forward())<-.09)return;
        if(this!=DIVE){
            for(int i=1,n=(int)Math.ceil(Math.sqrt(dist)/.57);i<=n;i++){
                Vec3 probe=pos.add(correction.scale((double)i/n));
                if(Combat.floor(m,probe,.61,1.13)==null)return;
            }
        }
        Vec3 actual=Entity.collideBoundingBox(m,correction,m.getBoundingBox(),m.level(),List.of());
        m.setPos(pos.add(actual));
    }
}
