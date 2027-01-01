package fw.market;

/**
 * Compass azimuth clockwise from north (-Z), in degrees. The server sends only
 * the bearing, never the offset. Minecraft yaw starts at south (+Z).
 */
public record BoardBearing(double degrees) {
    public BoardBearing {
        if(!Double.isFinite(degrees))throw new IllegalArgumentException("Invalid board bearing");
        degrees=wrap(degrees);
    }
    static BoardBearing to(int dx,int dz){
        return new BoardBearing(Math.toDegrees(Math.atan2(dx,-(double)dz)));
    }
    public static double wrap(double degrees){
        double d=degrees%360.0;
        return d>=180?d-360:d< -180?d+360:d;
    }
    public static double look(float yaw){return wrap((double)yaw+180.0);}
    public double error(float yaw){return wrap(degrees-look(yaw));}

    /** The label may be coarse. Neither the needle nor the sight uses it. */
    public int wind(){return Math.floorMod((int)Math.round(degrees/45.0),8);}

    /** Spring only during the change of destination, then the exact reading. */
    public double swing(double start,long elapsedMs){
        if(elapsedMs>=650)return degrees;
        double t=Math.max(0,elapsedMs)/650.0;
        double pull=1-Math.pow(1-t,3)*Math.cos(5.4*t);
        return wrap(start+wrap(degrees-start)*pull);
    }
}
