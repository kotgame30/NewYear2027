package fw.season;

/** Coordinates are feet positions. Check the entire horizontal footprint even above water or below ground. */
public record Limits(double west,double east,double north,double south,int bottom,int top){
    public boolean covers(double x,double z,double radius){
        return Double.isFinite(x)&&Double.isFinite(z)&&Double.isFinite(radius)&&radius>=0&&
            x-radius>=west-1e-6&&x+radius<=east+1e-6&&z-radius>=north-1e-6&&z+radius<=south+1e-6;
    }
    public boolean target(double x,double y,double z,double radius){
        return covers(x,z,radius)&&y>=bottom&&y<top;
    }
    public double keepX(double x,double radius){
        return Math.clamp(x,west+radius+1,east-radius-1);
    }
    public double keepZ(double z,double radius){
        return Math.clamp(z,north+radius+1,south-radius-1);
    }
}
