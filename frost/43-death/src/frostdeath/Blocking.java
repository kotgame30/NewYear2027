package frostdeath;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Metres above the shop floor, +Z towards the road. Same clock on both logical sides. */
final class Blocking {
    private Blocking(){}
    static final double CAR_X=4.46,CAR_Z=.28,CAR_YAW=-10.5;
    static Vec3 car(double x,double y,double z){
        return new Vec3(x,y,z).yRot((float)Math.toRadians(CAR_YAW)).add(CAR_X,0,CAR_Z);
    }
    static final Vec3 MECHANIC=car(-1.38,0,1.35);
    static final Vec3 COUNTER=new Vec3(.06,0,-.96);
    static final Vec3 PASS=new Vec3(2.16,0,-1.03);
    static final Vec3 SEAL=new Vec3(-.251,1.105,-.219);
    static final Vec3 BENCH=new Vec3(-3.14,0,-1.08);
    static final Vec3 TABLE=new Vec3(-2.18,0,-2.38);
    static final Vec3 DRIVER=car(1.491,0,-.909), RIDER=car(-1.491,0,-.909);
    static final Vec3 ENGINE=car(-.7,1.12,1.26);
    enum Scene {
        ADJUST(MECHANIC,79,158), WIPE(MECHANIC,46,87), TUNE(MECHANIC,79,232),
        OPEN(DRIVER,-57.5,192), GREET(COUNTER,2,70), INSPECT(COUNTER,-6,57),
        RECEIVE(COUNTER,-5,84), SHOW(COUNTER,23,66), HAND(COUNTER,-8,57),
        REFUSE(COUNTER,0,49), DIRECT(COUNTER,-46,80), TEACH(BENCH,-32,122),
        CLOSE(COUNTER,5,55), SEAT(TABLE,-105,109), DRINK(COUNTER,19,151), WAIT(COUNTER,0,86),
        PORCH(new Vec3(1.24,0,3.8),0,146),
        CRANK(DRIVER,-57.5,332), BLIP(DRIVER,-57.5,332), REV(DRIVER,-57.5,332),
        GLOVE(RIDER,36.5,216), OUT(DRIVER,-57.5,58), OUT_R(RIDER,36.5,58), STOW(MECHANIC,79,41),
        SHELVE(COUNTER,19,68), RETURN_GLASS(COUNTER,19,34), PUSH_IN(TABLE,-105,22),
        OUT_KEY(DRIVER,-57.5,58), OUT_PULL(DRIVER,-57.5,58),
        LOWER_SLOW(MECHANIC,79,49), LOWER_FAST(MECHANIC,79,31),
        PACK_SLOW(MECHANIC,79,62), PACK_FAST(MECHANIC,79,34), TUCK(TABLE,-105,34);
        final Vec3 at;
        final double yaw; // local garage space
        final int duration;
        Scene(Vec3 at,double yaw,int duration){this.at=at;this.yaw=yaw;this.duration=duration;}
        // Only the actor waits. The transaction never depends on a gesture.
        boolean finishGesture(long age){
            return CabVisit.escape(this)||PitStop.finishing(this)||BenchBreak.finishing(this)||this==PUSH_IN||this==TUCK
                ||this==CLOSE&&age>0&&age<52||this==RECEIVE&&age>=19&&age<=64;
        }
        boolean byEngine(){return PitStop.finishing(this)||this==ADJUST||this==TUNE||this==WIPE||CabVisit.door(this);}
        static Scene of(int id){return id<0||id>=LIST.length?ADJUST:LIST[id];}
        private static final Scene[] LIST=values();
    }
    static double unit(double value){return Math.clamp(value,0.,1.);}
    static double ease(double a,double b,double t){
        if(a==b)return t>=a?1:0;
        double f=unit((t-a)/(b-a));
        return f*f*(3-2*f);
    }
    static double hold(double a,double b,double c,double d,double t){return ease(a,b,t)*(1-ease(c,d,t));}
    static double turn(double a,double b,double f){return a+Mth.wrapDegrees(b-a)*unit(f);}
    static Vec3 rot(Vec3 point,double facing){return point.yRot((float)Math.toRadians(facing));}
    record Pose(Vec3 feet,double yaw,double stride,double speed,double age){}
    // The round trip to the far door uses the open aisle in front of the bumper.
    // Rebuild it on interruption from the current foot position, including midway across.
    private static final Vec3 WEST=car(-1.62,0,3.346), EAST=car(1.58,0,3.346);
    private static final class Arc {
        private final Vec3[] points=new Vec3[8];
        private final double[] offsets=new double[8];
        private int size;
        private double meters;
        void add(Vec3 v){
            if(size>0){
                double length=points[size-1].distanceTo(v);
                if(length<.01)return;
                meters+=length;
            }
            offsets[size]=meters;points[size++]=v;
        }
        static double along(Vec3 point){
            return rot(point.subtract(car(0,0,0)),-CAR_YAW).x;
        }
        Arc(Vec3 start,Vec3 end){
            add(start);
            if(start.distanceToSqr(end)<.00015)return;
            double a=along(start),b=along(end);
            boolean west=a<=-1.08, east=a>=1.08;
            boolean aimingWest=b<=-1.08,aimingEast=b>=1.08;
            boolean deskFrom=start.x<1.78&&start.z<-.72;
            boolean deskTo=end.x<1.78&&end.z<-.72;
            // Keep the walk in local vehicle space even after a call mid-turn.
            // A mechanic already on the apron must not go back to a corner he passed.
            double front=rot(start.subtract(car(0,0,0)),-CAR_YAW).z;
            if(aimingEast&&!east){
                if(deskFrom)add(PASS);
                if(west&&front<3.12)add(WEST);
                add(EAST);
            }else if(aimingWest&&!west){
                if(east&&front<3.12)add(EAST);
                add(WEST);
                if(deskTo)add(PASS);
            }else if(aimingWest&&(deskTo&&start.z>-.78||deskFrom&&end.z>-.78)){
                add(PASS);
            }
            add(end);
        }
        Vec3 place(double dist){
            if(size<2||dist<=0)return points[0];
            if(dist>=meters)return points[size-1];
            for(int j=1;j<size-1;j++){
                double a=offsets[j]-offsets[j-1],b=offsets[j+1]-offsets[j];
                double r=Math.min(.469,.4*Math.min(a,b)),d=dist-offsets[j];
                if(Math.abs(d)<r){
                    double f=(d/r+1)*.5;
                    return points[j-1].lerp(points[j],1-r/a).lerp(points[j],f)
                        .lerp(points[j].lerp(points[j+1],f*r/b),f);
                }
            }
            int j=1;while(j+1<size&&offsets[j]<dist)j++;
            return points[j-1].lerp(points[j],(dist-offsets[j-1])/(offsets[j]-offsets[j-1]));
        }
        double heading(double distance){
            var v=place(distance+.213).subtract(place(distance-.213));
            return Math.toDegrees(Math.atan2(v.x,v.z));
        }
    }

    /** Coordinates of a planted sole. One walker per rendering / server thread,
     * containing immutable geometry and times only, no world or entity references. */
    record Print(Vec3 pos,double yaw,double lift,double tilt){}
    private static final ThreadLocal<Walk> lastWalk=new ThreadLocal<>();
    private static final class Walk {
        final Path path;
        final Arc route;
        final int count,duration;
        final double[] meters,yaw,ticks;
        final double total;
        final Print[] prints;
        static int pivots(double angle){return (int)Math.ceil(Math.max(0,Math.abs(angle)-22)/51.);}
        Walk(Path p){
            path=p;
            route=new Arc(p.start,p.task.at);
            double distance=route.meters;
            if(distance<.012){
                count=duration=0;
                meters=yaw=ticks=null;prints=null;total=0;
                return;
            }
            double a=route.heading(0),b=route.heading(distance);
            int before=pivots(Mth.wrapDegrees(a-p.angle)),after=pivots(Mth.wrapDegrees(p.task.yaw-b));
            int straight=Math.max(1,(int)Math.ceil(distance/.602));
            count=before+straight+after;
            meters=new double[count+1];ticks=new double[count+1];yaw=new double[count+1];
            yaw[0]=p.angle;
            for(int i=1;i<=before;i++){
                yaw[i]=turn(p.angle,a,(double)i/before);
                ticks[i]=i*4.85;
            }
            for(int j=1;j<=straight;j++){
                int i=before+j;
                meters[i]=distance*j/straight;
                yaw[i]=turn(yaw[i-1],route.heading(meters[i]),1);
                ticks[i]=ticks[i-1]+Math.max(4.14,distance/straight/.083);
            }
            for(int j=1;j<=after;j++){
                int i=before+straight+j;
                meters[i]=distance;
                yaw[i]=turn(yaw[before+straight],p.task.yaw,(double)j/after);
                ticks[i]=ticks[i-1]+4.85;
            }
            yaw[count]=turn(yaw[count-1],p.task.yaw,1);
            total=ticks[count];
            duration=(int)Math.ceil(total)+5;
            prints=new Print[count+1];
            for(int i=0;i<=count;i++)prints[i]=print(i,side(i));
            // Pre-solve adjacent landings before the body moves. Correcting a
            // stance foot after contact would make it slide on tight pivots.
            if(count>1)for(int pass=0;pass<5;pass++){
                boolean changed=false;
                for(int i=1;i<=count;i++){
                    int k=i==count?i-1:i;
                    var safe=apart(prints[k],prints[i==k?k-1:i]);
                    if(safe!=prints[k]){prints[k]=safe;changed=true;}
                }
                if(!changed)break;
            }
        }
        // Oriented outsole envelopes. Separate the centres along the current
        // line between them until one of their four separating axes clears.
        private static Print apart(Print next,Print planted){
            Vec3 delta=next.pos.subtract(planted.pos);
            if(delta.horizontalDistanceSqr()>.281)return next;
            Vec3 offset=new Vec3(0,0,.053);
            var d=delta.add(rot(offset,next.yaw)).subtract(rot(offset,planted.yaw));
            double r=Math.toRadians(next.yaw-planted.yaw);
            double c=Math.abs(Math.cos(r)),s=Math.abs(Math.sin(r));
            double w=.097*(1+c)+.162*s+.003,h=.162*(1+c)+.097*s+.003;
            var a=rot(d,-next.yaw);var b=rot(d,-planted.yaw);
            double factor=Math.min(w/Math.max(.0001,Math.max(Math.abs(a.x),Math.abs(b.x))),
                h/Math.max(.0001,Math.max(Math.abs(a.z),Math.abs(b.z))));
            if(factor<=1)return next;
            return new Print(next.pos.add(d.x*(factor-1),0,d.z*(factor-1)),next.yaw,next.lift,next.tilt);
        }
        static int side(int i){return (i&1)==0?1:-1;}
        private Print print(int i,int s){
            if(i<0)i=0;
            if(i>count)i=count;
            boolean neutral=i==0||i==count;
            var at=route.place(meters[i]);
            boolean pivot=!neutral&&(meters[i]==meters[i-1]||meters[i]==meters[i+1]);
            var step=new Vec3((neutral?.147:pivot?.183:.129)*s,0,neutral?.049*s:pivot?-.048:0);
            return new Print(at.add(rot(step,yaw[i])),yaw[i]+8*s,0,0);
        }
        double beat(double t){
            if(t<=0||count==0)return 0;
            if(t>=duration)return count;
            double speed=total/(duration-5);
            double passage=t<5?t*t*speed/10:t>duration-5?total-(duration-t)*(duration-t)*speed/10:(t-2.5)*speed;
            int k=1;
            while(k<count&&passage>=ticks[k])k++;
            return k-1+unit((passage-ticks[k-1])/(ticks[k]-ticks[k-1]));
        }
        Pose sample(double t){
            var task=path.task;
            if(t>=duration){
                if(CabVisit.door(task))return CabVisit.body(task,t-duration);
                return new Pose(task.at,duration>0?task.yaw:turn(path.angle,task.yaw,ease(0,10,t)),0,0,t-duration);
            }
            double u=beat(t);
            int k=Math.min(count-1,(int)u);
            double f=u-k;
            double distance=meters[k]+(meters[k+1]-meters[k])*f;
            double facing=turn(yaw[k],yaw[k+1],f);
            double drive=hold(0,5,duration-5,duration,t);
            // The torso should not pump like a run during a small pivot.
            double force=Math.min(1,.24+(meters[k+1]-meters[k])*1.44);
            if(k>0)force=Mth.lerp(ease(0,.35,f),Math.min(1,.24+(meters[k]-meters[k-1])*1.44),force);
            return new Pose(route.place(distance),facing,u*Math.PI,drive*force,t-duration);
        }
        Print shoe(double beat,int s){
            int k=Math.clamp((int)Math.floor(beat+.5),0,count);
            if(side(k)==s)return prints[k];
            // One foot stays put while the other describes a short arc through the air.
            // The first and last steps close both feet on the authored resting pose.
            var from=k==0?print(0,s):prints[k-1];
            var to=k==count?print(count,s):prints[k+1];
            double a=k==0?0:k-.455,b=k==count?count:k+.455;
            if(beat<=a)return from;
            if(beat>=b)return to;
            double u=(beat-a)/(b-a),f=u*u*(3-2*u);
            double leg=Math.sin(Math.PI*u);
            double length=from.pos.distanceTo(to.pos);
            double lift=Math.min(1,.425+length*.59)*leg*leg;
            var v=from.pos.lerp(to.pos,f);
            // Swing around the stance ankle during a sharp turn instead of through it.
            var moving=route.place(meters[k]).add(rot(new Vec3(.228*s,0,-.045),yaw[k]));
            v=v.lerp(moving,Math.min(.89,.80*(1-Math.cos(Math.toRadians(to.yaw-from.yaw))))*leg*leg);
            return apart(new Print(v.add(0,lift*.117,0),turn(from.yaw,to.yaw,f),lift,14*Math.sin(Math.PI*2*u)*lift),prints[k]);
        }
        // Use the short scuff only on the last planting of the free foot or
        // a turn in place. Both clients hear the same source at the support point.
        boolean pivot(double t){
            if(count==0||t>=duration)return true;
            int k=Math.clamp((int)Math.floor(beat(t)+.545),1,count);
            return meters[k]-meters[k-1]<.28;
        }
        Print impact(double t){
            if(count==0||t<=0||t>duration)return null;
            if(t==duration)return print(count,-side(count));
            double a=beat(t-1),b=beat(t);
            int landing=(int)Math.floor(b+.545);
            if(landing<1||landing>count||a+.545>=landing)return null;
            return prints[landing];
        }
    }
    record Path(Scene task,long time,Vec3 start,float angle){
        private Walk walk(){
            var m=lastWalk.get();
            if(m==null||!equals(m.path)){m=new Walk(this);lastWalk.set(m);}
            return m;
        }
        int travel(){return walk().duration;}
        Pose sample(double now){return walk().sample(Math.max(0,now-time));}
        Print shoe(double stride,int side){return walk().shoe(stride/Math.PI,side);}
        Print landed(long tick){return walk().impact(tick-time);}
        boolean pivot(long tick){return walk().pivot(tick-time);}
        static Path initial(long at){return new Path(Scene.ADJUST,at,MECHANIC,79);}
    }
}
