package fw.lynx;

/** Render-side stride distance and damped drag. Integrated once per simulation
 * tick, sampled without mutation so FPS and extra render passes cannot add energy. */
final class Footfall {
    static final double WALK=1.14,RUN=2.10;
    private double old,phase,oldCloth,cloth,momentum,lastSpeed;
    private double turn,lastTurn,angular,lastYaw;
    private double x,z;
    private boolean ready;
    private String previous="";
    static boolean cycle(String key){return key.equals("walk")||key.equals("run");}
    void advance(double px,double pz,double yaw,String key){
        double speed=ready?Math.min(.64,Math.hypot(px-x,pz-z)):0;
        double delta=ready?Math.IEEEremainder(yaw-lastYaw,360):0;
        old=phase;
        if(cycle(key)){
            if(!cycle(previous))old=phase=0;
            phase+=speed/(key.equals("run")?RUN:WALK);
        }
        oldCloth=cloth;lastTurn=turn;
        momentum=.63*momentum+.191*(.32*speed-cloth)+.14*(speed-lastSpeed);
        angular=.62*angular+.175*(Math.clamp(delta,-25,25)*.008-turn);
        cloth=Math.clamp(cloth+momentum,-.14,.20);
        turn=Math.clamp(turn+angular,-.22,.22);
        x=px;z=pz;lastYaw=yaw;ready=true;lastSpeed=speed;previous=key;
    }
    double tick(String clip,float partial){
        double u=old+(phase-old)*partial;
        return (u-Math.floor(u))*(clip.equals("walk")?20.8:13.6);
    }
    float hem(float p){return (float)(oldCloth+p*(cloth-oldCloth));}
    float sway(float p){return (float)(lastTurn+p*(turn-lastTurn));}
}
