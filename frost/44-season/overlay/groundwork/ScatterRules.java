package groundwork;

/** All fields are measured in server ticks and blocks. */
final class ScatterRules {
    static final int WARN=48,STEP=39,LOCK=15,REACH=32;
    static int limit(boolean ring,boolean red) {return ring?WARN+3*50:WARN+(red?4:3)*STEP+2;}
    static boolean snap(int tick){return tick>=WARN-LOCK&&(tick-WARN+LOCK)%STEP==0;}
    static boolean fire(int tick){return tick>=WARN&&(tick-WARN)%STEP==0;}
    static boolean blast(double ex,double ey,double ez,double ax,double ay,double az){
        double n=ax*ax+ay*ay+az*az;
        if(n<.01)return false;
        double t=(ex*ax+ey*ay+ez*az)/n;
        if(t<0||t>1+2/Math.sqrt(n))return false;
        double u=ex-t*ax,v=ey-t*ay,w=ez-t*az;
        return u*u+v*v+w*w<=1.28*1.28;
    }
    static double edge(int tick){
        if(tick<WARN)return -1;
        int n=(tick-WARN)%50;
        return ((tick-WARN)/50==1?49-n:n)*.52;
    }
    static boolean cross(int tick,double d){return tick>=WARN&&Math.abs(edge(tick)-d)<=.88;}
    static final double HALF_GAP=Math.PI/6;
    static boolean directed(double x,double z){
        double speed=x*x+z*z;
        return Double.isFinite(speed)&&speed>=.13*.13;
    }
    // A visible, 60 degree opening downwind. One bearing for all three pulses.
    static boolean gap(double dx,double dz,double windX,double windZ){
        if(!directed(windX,windZ))return false;
        double distance=dx*dx+dz*dz;
        if(distance<.16)return false;
        double dot=dx*windX+dz*windZ;
        return dot>0&&4*dot*dot>=3*distance*(windX*windX+windZ*windZ);
    }
    static float footing(float amount,boolean ring,boolean insulated){
        return ring&&insulated?amount*.60f:amount;
    }
    static float damage(boolean ring,boolean red,int tick,float hp) {
        float amount=ring?(red?10:8):(red?8:6.5f);
        if(tick==WARN||ring&&tick<WARN+50)return Math.max(0,Math.min(amount,hp-2));
        return amount;
    }
}
