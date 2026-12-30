package fw.aware;

/** Local +X is downrange, +Y the riser, +Z the arrow side.
 * Split the string at its serving. Both halves keep their rest length during the draw.
 * The limb tip is the upper intersection of the limb and bowstring circles (lower mirrored). */
final class ConstellationRig {
    static final float HALF=17.77f, BRACE=6.12f, TRAVEL=12.72f;
    static final float REST=2.13f, SHELF=3.18f, HINGE=3.34f, HANDLE=-.5f;
    private static final double R=Math.hypot(BRACE,HALF-HINGE),THETA=Math.atan2(HALF-HINGE,-BRACE);
    static final float PUBLIC_SCALE=.0308f;
    static float nock(float pull){return -BRACE-TRAVEL*pull;}
    static float angle(int sign,float pull){
        if(pull<=0)return 0;
        double x=nock(pull),y=sign*REST-HINGE;
        double d=Math.hypot(x,y),length=HALF-sign*REST;
        double a=Math.atan2(y,x)+2*Math.PI-Math.acos(Math.clamp((R*R+d*d-length*length)/(2*R*d),-1,1));
        return (float)(sign*(a-THETA));
    }
}
