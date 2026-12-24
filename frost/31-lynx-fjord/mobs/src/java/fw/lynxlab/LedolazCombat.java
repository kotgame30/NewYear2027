package fw.lynxlab;

public final class LedolazCombat {
    public static final int CLOCK_FPS = 60, TPS = 20;
    public static final int CLAW_CONTACT_FRAME=49, CLAW_END_FRAME=114, CLAW_WINDUP=11, CLAW_TOTAL=23, CLAW_GAP=5;
    public static final int DROP_CUE_END_FRAME=38, DROP_CONTACT_FRAME=111, DROP_END_FRAME=168, DROP_CUE=12, DROP_TIMEOUT=35, LAND_RECOVERY=14, DROP_GAP=6;
    public static final float CLAW_HP=5f, DROP_HP=7.5f;
    public static final double CLAW_REACH=2.28, CLAW_START_REACH=2.08, CLAW_FAN=49, LAND_REACH=1.65;
    public enum Phase { FREE, CLAW, HANG_CUE, FALLING, LAND }
    public enum Motion { FOLLOW, CREEP, HOLD_BEAM, GRAVITY, RECOVER }
    public record Aim(double x, double z) {
        public Aim {
            double length=Math.hypot(x,z);
            if (!(length>1e-8) || !Double.isFinite(length)) throw new IllegalArgumentException("Invalid aim");
            x/=length; z/=length;
        }
    }
    public record Target(int id,double x,double y,double z,boolean clearLine,boolean alive) {
        boolean valid() {return clearLine && alive && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z);}
        double dist2(){return x*x+z*z;}
    }
    public record Input(Target target,Aim bodyAim,boolean grounded,boolean beamHeld,boolean dropPathClear,double fallFraction) {
        public Input {if(bodyAim==null)throw new IllegalArgumentException("Aim required");}
    }
    /** Once per server tick. Adapter resolves actual damage and supplies the real contact to IceFX only on success. */
    public record Impact(int entityId,float hp,long sequence) {
        public boolean contactFx(boolean damageAccepted){return damageAccepted;}
    }
    public record Output(Phase phase,Motion motion,double moveScale,Aim aim,boolean lockAim,
                         String clip,double frame,boolean release,boolean floorEffects,Impact impact) {
        public double playbackSeconds(){return frame/CLOCK_FPS;}
    }
    private Phase phase=Phase.FREE;
    private int age=0,gap=0,id=-1;
    private Aim aim;
    private long sequence=0;
    private boolean wasAir=false;
    // A passing player must come under the beam. A visible player camping just
    // outside the drop radius eventually alerts the climber to come down and hunt.
    private int watch, watched=-1;
    public static final int NOTICE=38;
    private double fallPose=DROP_CUE_END_FRAME;
    // A shot cancels the prepared impact. Preserve the fall and landing animation.
    public void knockedLoose(Aim facing){
        phase=Phase.FALLING; age=0; wasAir=false; fallPose=DROP_CUE_END_FRAME;
        id=-1; aim=facing;
    }
    public int targetId(){return id;}

    public Output tick(Input in) {
        Target t=in.target;
        if(phase==Phase.FREE){
            if (gap>0) --gap;
            boolean under=in.beamHeld && in.dropPathClear && t!=null && t.valid()
                && t.y<=-1.6 && t.y>=-5.8 && t.dist2()<=6.5*6.5;
            if(!under||t.id!=watched){watch=0;watched=under?t.id:-1;}
            if(under)watch++;
            if(gap==0 && under && (t.dist2()<=2.45*2.45||watch>=NOTICE)){
                watch=0;start(Phase.HANG_CUE,t,in.bodyAim);return output(Motion.HOLD_BEAM,0,true,"ambush",0,false,false,null);
            }
            if(gap==0 && in.grounded && !in.beamHeld && clawTarget(t,in.bodyAim,CLAW_START_REACH)){
                start(Phase.CLAW,t,in.bodyAim);return output(Motion.CREEP,.78,false,"claw",0,false,false,null);
            }
            return free(in);
        }
        ++age;
        switch(phase){
            case CLAW: {
                boolean lock=age>=CLAW_WINDUP-3;
                if(!lock) aim=in.bodyAim;
                double f=age<=CLAW_WINDUP?CLAW_CONTACT_FRAME*age/(double)CLAW_WINDUP
                       :lerp(CLAW_CONTACT_FRAME,CLAW_END_FRAME,(age-CLAW_WINDUP)/(double)(CLAW_TOTAL-CLAW_WINDUP));
                Impact strike=age==CLAW_WINDUP && same(t) && in.grounded && clawTarget(t,aim,CLAW_REACH)?new Impact(id,CLAW_HP,sequence):null;
                Output result=output(age>CLAW_WINDUP?Motion.RECOVER:Motion.CREEP,age>CLAW_WINDUP?.93:.78,lock,"claw",f,false,false,strike);
                if(age>=CLAW_TOTAL) finish(CLAW_GAP);
                return result;
            }
            case HANG_CUE:
                if(!in.beamHeld || !in.dropPathClear){finish(DROP_GAP);return free(in);}
                if(age>=DROP_CUE){
                    phase=Phase.FALLING;age=0;wasAir=false;fallPose=DROP_CUE_END_FRAME;
                    return output(Motion.GRAVITY,0,true,"ambush",fallPose,true,false,null);
                }
                return output(Motion.HOLD_BEAM,0,true,"ambush",DROP_CUE_END_FRAME*age/(double)DROP_CUE,false,false,null);
            case FALLING:
                if(!in.grounded) wasAir=true;
                if(wasAir && in.grounded){
                    phase=Phase.LAND;age=0;
                    Impact strike=same(t) && t.valid() && Math.abs(t.y)<=1.05 && t.dist2()<=LAND_REACH*LAND_REACH
                        ?new Impact(id,DROP_HP,sequence):null;
                    return output(Motion.RECOVER,.58,true,"ambush",DROP_CONTACT_FRAME,false,true,strike);
                }
                if(age>=DROP_TIMEOUT){finish(DROP_GAP);return free(in);}
                double u=Double.isFinite(in.fallFraction)?Math.max(0,Math.min(1,in.fallFraction)):0;
                fallPose=Math.max(fallPose,lerp(DROP_CUE_END_FRAME,DROP_CONTACT_FRAME-1,u));
                return output(Motion.GRAVITY,0,true,"ambush",fallPose,false,false,null);
            case LAND:
                double f=lerp(DROP_CONTACT_FRAME,DROP_END_FRAME,age/(double)LAND_RECOVERY);
                Output result=output(Motion.RECOVER,.58+.35*age/LAND_RECOVERY,true,"ambush",f,false,false,null);
                if(age>=LAND_RECOVERY) finish(DROP_GAP);
                return result;
            default: throw new IllegalStateException();
        }
    }
    private boolean same(Target t){return t!=null && t.id==id;}
    private void start(Phase p,Target t,Aim a){phase=p;id=t.id;aim=a;age=0;sequence++;}
    private void finish(int cooldown){phase=Phase.FREE;age=0;id=-1;gap=cooldown;}
    private Output free(Input in){return new Output(Phase.FREE,in.beamHeld?Motion.HOLD_BEAM:Motion.FOLLOW,in.beamHeld?0:1,in.bodyAim,false,null,0,false,false,null);}
    private Output output(Motion m,double move,boolean lock,String clip,double f,boolean release,boolean ground,Impact hit){
        return new Output(phase,m,move,aim,lock,clip,f,release,ground,hit);
    }
    private static double lerp(double a,double b,double t){return a+(b-a)*t;}
    private static boolean clawTarget(Target t,Aim a,double max){
        if(t==null || !t.valid() || Math.abs(t.y)>1.05 || t.dist2()>max*max)return false;
        return t.dist2()<1e-8 || (t.x*a.x+t.z*a.z)/Math.sqrt(t.dist2())>=Math.cos(Math.toRadians(CLAW_FAN));
    }
}
