package fw.market;

import java.util.ArrayDeque;

/**
 * Replay actual axle samples in order. Never project around an unseen bend.
 * A local passenger sees a little under 1/8 s of buffered motion, easing
 * playback speed to absorb packet batches. A bystander sees the latest body
 * so the visible bumper and the collision stay together. No server state.
 */
final class RideMotion {
    record Pose(double x,double y,double z,float heading,float speed,float wheel,float grade) {
        double distance(Pose b){
            return Math.sqrt((b.x-x)*(b.x-x)+(b.y-y)*(b.y-y)+(b.z-z)*(b.z-z));
        }
        Pose between(Pose b,double t){
            if(t<=0)return this;
            if(t>=1)return b;
            return new Pose(x+(b.x-x)*t,y+(b.y-y)*t,z+(b.z-z)*t,
                (float)(heading+Math.IEEEremainder(b.heading-heading,360)*t),
                (float)(speed+(b.speed-speed)*t),(float)(wheel+(b.wheel-wheel)*t),
                Float.isFinite(grade)&&Float.isFinite(b.grade)?(float)(grade+(b.grade-grade)*t):b.grade);
        }
    }
    private final ArrayDeque<Pose> road=new ArrayDeque<>();
    private Pose current;
    private double fraction,pace;
    void clear(){
        current=null;road.clear();fraction=pace=0;
    }
    void sample(Pose p){
        var last=road.isEmpty()?current:road.getLast();
        if(last==null||last.distance(p)>24||road.size()>=72){
            clear();current=p;return;
        }
        if(last.equals(p))return;
        // A metadata-only change at rest must not build up idle time.
        double distance=last.distance(p);
        if(distance<.00001&&last.speed==p.speed&&p.speed==0){
            if(road.isEmpty())current=p;
            else{road.removeLast();road.add(p);}
            return;
        }
        // Only needed if tracking skipped updates. Normally one packet per
        // server tick, including all samples delivered in the same frame.
        int pieces=Math.max(1,(int)Math.ceil(distance/.635));
        for(int i=1;i<pieces;i++)road.add(last.between(p,(double)i/pieces));
        road.add(p);
    }
    Pose step(boolean rider){
        if(!rider||road.isEmpty()){
            if(!road.isEmpty()){current=road.getLast();road.clear();}
            pace=fraction=0;return current;
        }
        double pending=road.size()-fraction;
        double target=road.getLast().speed<.001?1:3.2;
        double wish=Math.clamp(1+(pending-target)*.13,.56,1.235);
        // Keep the eye on this side of the last received point when packets
        // stall. After a delayed batch, take up the slack over several turns.
        pace=pace==0?wish:pace+Math.clamp(wish-pace,-.085,.068);
        double move=Math.min(pending,pace);
        if(target>1&&pending<1.6)move=Math.min(move,pending*.62);
        fraction+=move;
        while(fraction>=1&&!road.isEmpty()){current=road.removeFirst();fraction--;}
        if(road.isEmpty()){fraction=0;return current;}
        return current.between(road.getFirst(),fraction);
    }
}
