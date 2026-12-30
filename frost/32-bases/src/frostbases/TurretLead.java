package frostbases;

/** Horizontal motion from consecutive visible server positions. A teleport,
 * a missing sample or a new track never inherits the old lead. */
final class TurretLead {
    private double x,z;
    private long sampled=Long.MIN_VALUE;
    double vx,vz;

    void clear(){
        sampled=Long.MIN_VALUE;
        vx=vz=0;
    }
    void sample(long time,double px,double pz,double limit){
        if(time==sampled)return;
        double dx=px-x,dz=pz-z;
        double moved=Math.hypot(dx,dz);
        if(time!=sampled+1 || moved>.65 || moved<.001 || limit<=0){
            vx=vz=0;
        }else{
            // The samples below are a bounded measurement, not a velocity
            // supplied by the shooter. Follow a change of direction quickly.
            double blend=(vx*dx+vz*dz<=0)?1:.72;
            double scale=Math.min(1,limit/moved);
            vx+=blend*(dx*scale-vx);
            vz+=blend*(dz*scale-vz);
        }
        x=px;z=pz;sampled=time;
    }
    /** The projectile advances a full segment one tick after launch.
     * Aim at the tick when its front meets the near face of the body.
     * A direct discharge (speed zero) only needs the locked-aim delay. */
    double ticks(double dx,double dy,double dz,double halfWidth,int fixed,double muzzle,double speed){
        if(speed<=0 || vx==0 && vz==0)return fixed;
        double t=fixed,previous=-1;
        for(int i=0;i<5;i++){
            double a=dx+vx*t,b=dz+vz*t;
            double distance=Math.sqrt(a*a+dy*dy+b*b);
            double front=distance*(1-halfWidth/Math.max(.01,Math.max(Math.abs(a),Math.abs(b))));
            double next=fixed+Math.max(1,Math.ceil((front-muzzle)/speed));
            if(next==t)return t;
            if(next==previous)return (next+t)*.5;
            previous=t;
            t=next;
        }
        return t;
    }
}
