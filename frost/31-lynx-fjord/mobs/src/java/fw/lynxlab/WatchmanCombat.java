package fw.lynxlab;

/** Balance and synchronized server-side combat clock for approved Watchman assets. */
public final class WatchmanCombat {
    public static final int FPS=60, TPS=20;
    public enum Attack {
        BASH("bash",5f,11,22,34,37,28,44,54,60,94,1.65,1.85,35),
        SWEEP("sweep",7.5f,16,30,44,47,26,37,53,64,104,2.25,2.45,62);
        public final String clip;
        public final float hp;
        public final int impactTick,endTick,repeatHit,repeatMiss,igniteFrame,trailStart,impactFrame,trailEnd,endFrame;
        public final double startReach,reach,cosArc;
        Attack(String clip,float hp,int hit,int end,int repeatHit,int repeatMiss,int ignite,int trail,int frame,int trailEnd,int endFrame,double start,double reach,double halfArc) {
            this.clip=clip;this.hp=hp;impactTick=hit;endTick=end;this.repeatHit=repeatHit;this.repeatMiss=repeatMiss;
            igniteFrame=ignite;trailStart=trail;impactFrame=frame;this.trailEnd=trailEnd;this.endFrame=endFrame;
            startReach=start;this.reach=reach;cosArc=Math.cos(Math.toRadians(halfArc));
        }
        // One clock for animation and VFX. Hit lands on the original contact key at any playback rate.
        public double frame(double tick) {
            double t=Math.min(endTick, Math.max(0, tick));
            return t<=impactTick ? impactFrame*t/impactTick :
                impactFrame+(endFrame-impactFrame)*(t-impactTick)/(endTick-impactTick);
        }
    }
    public record Aim(double x,double z) {
        public Aim {
            double len=Math.hypot(x,z);
            if (!Double.isFinite(len)||len<1e-8) throw new IllegalArgumentException("Invalid aim");
            x/=len; z/=len;
        }
    }
    // Coordinates of closest point on target collision box relative to attacker's feet, with vertical
    // offset sampled at lantern height. clearLine must be checked from the actual attack lane.
    public record Target(int id,double x,double y,double z,boolean clearLine,boolean alive) {}
    public record Input(Target target,Aim bodyAim,boolean grounded,boolean interrupted) {
        public Input { if(bodyAim==null) throw new IllegalArgumentException("Missing aim"); }
    }
    public record Strike(int target,float rawHp,long sequence) {}
    public record Pose(Attack attack,int tick,double frame,Aim aim,boolean lockAim,double movementScale,Strike strike) {
        public double seconds(){return frame/FPS;}
        public boolean ignition(){return attack!=null&&frame>=attack.igniteFrame&&frame<=attack.trailEnd;}
        public boolean trail(){return attack!=null&&frame>=attack.trailStart&&frame<=attack.trailEnd;}
    }
    private Attack attack;
    private int age,gap,targetId=-1;
    private long sequence;
    private Aim aim;
    private boolean connected;
    /** Call only if the engine accepted damage. Pass a real hit position to VFX only on acceptance. */
    public boolean confirmDamage(Strike strike,boolean accepted) {
        if (accepted&&strike!=null&&attack!=null&&strike.sequence==sequence&&strike.target==targetId&&age==attack.impactTick&&!connected) {
            connected=true;return true;
        }
        return false;
    }
    public Pose tick(Input in) {return tick(in,t->true);}
    Pose tick(Input in,java.util.function.IntPredicate reserve) {
        if(in.interrupted) {
            if(attack!=null){attack=null;gap=5;}
            else if(gap>0)--gap;
            return free(in);
        }
        Target t=in.target;
        if(attack==null) {
            if(gap>0)--gap;
            if(gap>0||!in.grounded) return free(in);
            Attack next=eligible(Attack.BASH,t,in.bodyAim,Attack.BASH.startReach)?Attack.BASH:
                eligible(Attack.SWEEP,t,in.bodyAim,Attack.SWEEP.startReach)?Attack.SWEEP:null;
            if(next==null||!reserve.test(next.impactTick)) return free(in);
            attack=next;age=0;targetId=t.id;aim=in.bodyAim;sequence++;connected=false;
            return pose(false,null);
        }
        ++age;
        boolean lock=age>=attack.impactTick-6;
        if(!lock) aim=in.bodyAim;
        Strike hit=age==attack.impactTick&&in.grounded&&t!=null&&t.id==targetId&&eligible(attack,t,aim,attack.reach)
            ?new Strike(targetId,attack.hp,sequence):null;
        Pose result=pose(lock,hit);
        if(age>=attack.endTick) {
            gap=(connected?attack.repeatHit:attack.repeatMiss)-attack.endTick;
            attack=null;
        }
        return result;
    }
    private Pose pose(boolean lock,Strike hit) {
        return new Pose(attack,age,attack.frame(age),aim,lock,age<=attack.impactTick?.70:.86,hit);
    }
    private static Pose free(Input in){return new Pose(null,0,0,in.bodyAim,false,1,null);}
    private static boolean eligible(Attack a,Target t,Aim aim,double reach) {
        if(t==null||!t.alive||!t.clearLine||!Double.isFinite(t.x)||!Double.isFinite(t.y)||!Double.isFinite(t.z)||Math.abs(t.y)>1.05) return false;
        double d=Math.hypot(t.x,t.z);
        return d<=reach&&(d<1e-7||(t.x*aim.x+t.z*aim.z)/d>=a.cosArc);
    }
}