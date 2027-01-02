package fw.market;

import java.util.ArrayList;

/** Java 21. Run with RideMotion.java alone. Includes a 1 s packet stall
 * on a bend, regular batches, a stop and the wrap at the compass seam. */
public final class RideMotionCheck {
    private static double distance(RideMotion.Pose a,RideMotion.Pose b){
        return a==null||b==null?0:a.distance(b);
    }
    private static void require(boolean good,String message){
        if(!good)throw new AssertionError(message);
    }
    private static RideMotion.Pose point(double s,float speed){
        double yaw=s/17;
        return new RideMotion.Pose(17*Math.cos(yaw),.4*Math.sin(s/16),-17*Math.sin(yaw),
            (float)Math.IEEEremainder(Math.toDegrees(yaw),360),speed,9.5f,.025f);
    }
    public static void main(String[] args){
        var cabin=new RideMotion();
        var street=new RideMotion();
        var pending=new ArrayList<RideMotion.Pose>();
        RideMotion.Pose prev=null,latest=null,actual=null;
        double maxStep=0,maxAngle=0,worst=0,s=0;
        for(int tick=0;tick<875;tick++){
            float v=(float)Math.clamp(Math.min(tick,811-tick)*.011,0,.606);
            s+=v;
            actual=point(s,v);
            pending.add(actual);
            if((tick<300||tick>=320)&&(tick%3==0||tick>=800)){
                var prevPacket=latest;
                for(var packet:pending){
                    cabin.sample(packet);street.sample(packet);
                    latest=packet;
                }
                worst=Math.max(worst,distance(latest,prevPacket));
                pending.clear();
            }
            require(street.step(false).equals(latest),"observer collision pose");
            var p=cabin.step(true);
            if(prev!=null){
                maxStep=Math.max(maxStep,p.distance(prev));
                maxAngle=Math.max(maxAngle,Math.abs(Math.IEEEremainder(p.heading()-prev.heading(),360)));
            }
            // All output must stay on the travelled arc within the chord error.
            require(Math.abs(Math.hypot(p.x(),p.z())-17)<.004,"cut across bend");
            if(tick>835)require(p.equals(actual),"unsettled at stop");
            prev=p;
        }
        require(worst>10&&maxStep<.77&&maxAngle<3,"camera discontinuity");
        cabin.clear();
        require(cabin.step(true)==null,"stale occupant");
        System.out.printf(java.util.Locale.ROOT,"packet %.3f m, camera %.3f m, rotation %.2f degrees%n",
            worst,maxStep,maxAngle);
    }
}
