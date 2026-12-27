package fw.lynxlab;

/** Server combat timing for SluiceToad.glb. Model and authored FX remain unmodified. */
public final class SluiceCombat {
    public static final int FPS=60,TPS=20, ICE_TICKS=42;
    public static final double ICE_WIDTH=.96, ICE_LENGTH=2.55, SHOT_SPEED=.44, SHOT_GRAVITY=.018;
    // Spout socket at frame 51, in the same scale used by PatrolVisual.
    public static final float HEIGHT_SCALE=.84f;
    public static final double MUZZLE_Y=1.1829262*HEIGHT_SCALE, MUZZLE_Z=1.3667932;
    public enum Attack {
        SWIPE("swipe",5f,11,23,29,37,76,2.1,2.35,47),
        SPIT("spit",7.5f,16,39,50,51,135,5.25,5.25,35);
        public final String clip;
        public final float hp;
        public final int eventTick,endTick,repeatTick,eventFrame,endFrame;
        final double startReach,reach,cosArc;
        Attack(String clip,float hp,int hit,int end,int repeat,int frame,int last,double start,double reach,double arc){
            this.clip=clip;this.hp=hp;eventTick=hit;endTick=end;repeatTick=repeat;eventFrame=frame;endFrame=last;
            startReach=start;this.reach=reach;cosArc=Math.cos(Math.toRadians(arc));
        }
        public double frame(double tick){
            double t=Math.min(endTick,Math.max(0,tick));
            return t<=eventTick?eventFrame*t/eventTick:eventFrame+(endFrame-eventFrame)*(t-eventTick)/(endTick-eventTick);
        }
    }
    public record Aim(double x,double z) {
        public Aim {
            double len=Math.hypot(x,z);
            if(!Double.isFinite(len)||len<1e-8)throw new IllegalArgumentException("Invalid aim");
            x/=len;z/=len;
        }
    }
    public record Target(int id,double x,double y,double z,boolean clearLine,boolean alive) {}
    public record Input(Target target,Aim bodyAim,boolean grounded,boolean interrupted) {
        public Input { if(bodyAim==null)throw new IllegalArgumentException("Missing aim"); }
    }
    public record Strike(int target,float rawHp,long sequence) {}
    /** Engine moves a physical projectile from the sampled Spout joint; never home it or use demo contact. */
    public record Shot(Aim aim,double verticalSpeed,long sequence) {}
    public enum Surface { FLOOR, WALL, ENTITY, EXPIRED }
    public record Resolve(Strike strike,boolean floorIce) {
        public boolean contactFx(boolean damageAccepted){return strike!=null&&damageAccepted;}
    }
    public record Pose(Attack attack,int tick,double frame,Aim aim,boolean lockAim,double movementScale,Strike swipe,Shot shot) {
        public boolean spitOpening(){return attack==Attack.SPIT&&frame>=69&&frame<100;}
        public double seconds(){return frame/FPS;}
    }
    private Attack attack;
    private Aim aim;
    private double pitchSpeed;
    private void track(Input in){
        Target t=in.target;
        if(t==null||t.id!=targetId||!t.alive||!t.clearLine||!Double.isFinite(t.y)||!Double.isFinite(dist(t)))return;
        aim=in.bodyAim;
        if(attack==Attack.SPIT){
            // Preserve a level throw on flat ground. Compensate for ledges before lock only.
            double time=Math.max(2,Math.min(10,(dist(t)-MUZZLE_Z)/SHOT_SPEED));
            // When looking down one step, aim at the exposed upper torso so
            // gravity doesn't bury the projectile in the lip of the ledge.
            double elevation=t.y<0 ? t.y*(.55/time-SHOT_GRAVITY*(time+1)*.5) : t.y/time;
            pitchSpeed=Math.clamp(elevation,-.32,.32);
        }
    }
    private int age,gap,targetId=-1,flight;
    private long sequence,activeShot;
    public Pose tick(Input in){return tick(in,t->true);}
    Pose tick(Input in,java.util.function.IntPredicate reserve){
        if(flight>0&&--flight==0)activeShot=0;
        Target t=in.target;
        if(in.interrupted){
            if(attack!=null){gap=Math.max(5,attack.repeatTick-age);attack=null;}
            else if(gap>0)--gap;
            return free(in);
        }
        if(attack==null){
            if(gap>0)--gap;
            if(gap>0||!in.grounded)return free(in);
            Attack next=eligible(Attack.SWIPE,t,in.bodyAim,Attack.SWIPE.startReach)?Attack.SWIPE:
                eligible(Attack.SPIT,t,in.bodyAim,Attack.SPIT.startReach)&&dist(t)>Attack.SWIPE.startReach?Attack.SPIT:null;
            if(next==null||!reserve.test(next.eventTick+(next==Attack.SPIT?6:0)))return free(in);
            attack=next;age=0;targetId=t.id;aim=in.bodyAim;sequence++;pitchSpeed=0;track(in);
            return pose(false,null,null);
        }
        ++age;
        boolean lock=age>=attack.eventTick-(attack==Attack.SWIPE?3:5);
        if(!lock)track(in);
        Strike swipe=null;
        Shot shot=null;
        if(in.grounded&&age==attack.eventTick){
            if(attack==Attack.SWIPE&&t!=null&&t.id==targetId&&eligible(attack,t,aim,attack.reach)){
                swipe=new Strike(targetId,attack.hp,sequence);
            } else if(attack==Attack.SPIT){
                // If the player sidesteps after the cue, still throw along the telegraphed lane.
                activeShot=sequence;flight=14;
                shot=new Shot(aim,pitchSpeed,sequence);
            }
        }
        Pose result=pose(lock,swipe,shot);
        if(age>=attack.endTick){gap=attack.repeatTick-attack.endTick;attack=null;}
        return result;
    }
    /** Only the first server-swept collision of a live projectile may resolve. */
    public Resolve resolve(long id,Surface type,Integer entityId,boolean validSurfaceOrEnemy){
        if(id==0||id!=activeShot||type==null)return new Resolve(null,false);
        activeShot=0;flight=0;
        Strike hit=type==Surface.ENTITY&&validSurfaceOrEnemy&&entityId!=null?new Strike(entityId,Attack.SPIT.hp,id):null;
        return new Resolve(hit,type==Surface.FLOOR&&validSurfaceOrEnemy);
    }
    public void reset(){attack=null;activeShot=0;age=gap=flight=0;targetId=-1;}
    private Pose pose(boolean lock,Strike swipe,Shot shot){
        return new Pose(attack,age,attack.frame(age),aim,lock,attack==Attack.SWIPE?.68:(age<=attack.eventTick?.40:.72),swipe,shot);
    }
    private static Pose free(Input in){return new Pose(null,0,0,in.bodyAim,false,1,null,null);}
    private static double dist(Target t){return Math.hypot(t.x,t.z);}
    private static boolean eligible(Attack a,Target t,Aim aim,double reach){
        if(t==null||!t.alive||!t.clearLine||!Double.isFinite(t.x)||!Double.isFinite(t.y)||!Double.isFinite(t.z)||Math.abs(t.y)>1.05)return false;
        double d=dist(t);
        return d<=reach&&(d<1e-8||(t.x*aim.x+t.z*aim.z)/d>=a.cosArc);
    }
}