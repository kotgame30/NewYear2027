package fw.theatre;

/** A mark stays where the spectator saw it. The live hit still needs its own
 * range, height and visibility checks. A push after lock can take space away,
 * but it cannot enlarge the marked area or turn the attack into a sidestep. */
record GroundCue(double x,double y,double z,double fx,double fz,double extent) {
    static final GroundCue EMPTY=new GroundCue(0,0,0,0,1,0);
    boolean fan(double px,double py,double pz){
        double u=px-x,v=pz-z;
        return extent>.35&&u*u+v*v<=extent*extent&&StageMobRules.sweep(u,py-y,v,fx,fz,true);
    }
    boolean echo(double px,double py,double pz){
        double u=px-x,v=pz-z,forward=u*fx+v*fz;
        return extent>.35&&forward>=.04&&forward<=extent&&Math.abs(py-y)<=1
            &&Math.abs(u*fz-v*fx)<=StageMobRules.width(forward);
    }
    boolean wire(double px,double py,double pz){
        return ThreaderRules.hit(px-x,py-y,pz-z,fx,fz,extent);
    }
}
