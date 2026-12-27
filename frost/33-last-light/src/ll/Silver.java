package fw.ll;

import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.ll.Combat.*;

/** Shared geometry for the locked ram and the small pieces thrown from the pane. */
final class Silver {
    static final double GRAVITY=.038, FLOOR=65.083;
    static Vec3 intersection(int index,Vec3 x,Vec3 y){
        Vec3 n=normal(index),base=plane(index);
        double start=x.subtract(base).dot(n),end=y.subtract(base).dot(n);
        if(start<=0||end>0)return null;
        Vec3 hit=x.lerp(y,start/(start-end));
        return inGlass(index,hit)?hit:null;
    }
    record Contact(Vec3 point,Vec3 tip) {}
    // One game tick can cross more than one authored key. Sweep every crossed
    // segment in key order both for the glint and for the authoritative hit.
    static Contact sweep(int index,Vec3 origin,Vec3 heading,int previous,int current){
        if(origin.distanceToSqr(plane(index))>8*8)return null;
        for(int frame=max(27,previous+1);frame<=min(40,current);frame++)for(int finger=0;finger<3;finger++){
            Vec3 end=tip("ram",frame,finger,origin,heading);
            Vec3 point=intersection(index,tip("ram",frame-1,finger,origin,heading),end);
            if(point!=null)return new Contact(point,end);
        }
        return null;
    }
    static Vec3 preview(int index,Vec3 origin,Vec3 heading){
        Contact contact=sweep(index,origin,heading,26,40);
        return contact==null?null:contact.point();
    }
    static double landing(double y,double vy){
        return (vy+sqrt(vy*vy+2*GRAVITY*max(0,y-FLOOR)))/GRAVITY;
    }
    static Vec3 fall(Vec3 p,Vec3 velocity,double time){
        double stop=landing(p.y,velocity.y),bounce=max(0,time-stop);
        double y=time<=stop?p.y+velocity.y*time-.5*GRAVITY*time*time:
            FLOOR+.19*(GRAVITY*stop-velocity.y)*bounce-.5*GRAVITY*bounce*bounce;
        double flight=min(time,stop)+.23*min(3,bounce);
        return new Vec3(p.x+velocity.x*flight,max(FLOOR,y),p.z+velocity.z*flight);
    }
}
