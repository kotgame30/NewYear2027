package fw.theatre;

import org.joml.Matrix4f;

/** Back-mounted folding fans. Six rigid joints under the animated chest, no new
 * entities or packets. Input time is shared with the cord sockets and the body. */
final class FlightWings {
    static final int PANEL_COUNT=6;
    final Matrix4f[] panel = new Matrix4f[PANEL_COUNT];
    private final Matrix4f chest=new Matrix4f();
    double span,beat,bank;
    FlightWings(){for(int n=0;n<panel.length;n++)panel[n]=new Matrix4f();}

    // The flight envelopes are zero on either contact key. A leading elbow and
    // delayed primaries make the downstroke read differently from recovery.
    void prepare(String clip,double age,int impact,double rootY,double turn){
        double t;
        switch(clip) {
            case "rise" -> t=age/17;
            case "dive" -> t=(age-3)/22;
            case "drop" -> t=age/Math.max(1,impact);
            default -> t=0;
        }
        t=Math.clamp(t,0,1);
        span=Acting.ease(t,0,.19)*(1-Acting.ease(t,.76,1));
        beat=2*Math.PI*(t*2.08-.032);
        if(clip.equals("beam")){
            // Brief balancing stroke between the real supports.
            span=.45*Acting.ease(rootY,.01,.64);
            beat=age*.48;
        }
        bank=span*(Math.clamp(turn*.32,-7.,7.)+Math.sin(2*Math.PI*t)*4.8);
    }

    private static double radians(double value){return value*Math.PI/180;}
    void pose(float[] row,int k) {
        chest.set(row[k],row[k+4],row[k+8],0,
                  row[k+1],row[k+5],row[k+9],0,
                  row[k+2],row[k+6],row[k+10],0,
                  row[k+3],row[k+7],row[k+11],1);
        double proximal=-76+(88+27*Math.sin(beat))*span;
        double fore=86+(-80+29*Math.sin(beat-.52))*span;
        double fan=-76+(74+26*Math.sin(beat-.91))*span;
        for(int i=0;i<6;i+=3){
            float s=i==0?-1:1;
            panel[i].set(chest).translate(.205f*s,.527f,-.322f).scale(s,1,1)
                .rotateY(.195f).rotateZ((float)radians(proximal));
            panel[i+1].set(panel[i]).translate(.59f,0,-.116f)
                .rotateZ((float)radians(fore-proximal));
            panel[i+2].set(panel[i+1]).translate(.469f,0,-.112f)
                .rotateZ((float)radians(fan-fore));
        }
    }

    /** In local blocks, each box has min x/y/z, max x/y/z, fabric tile.
     * Bones 0..2 are mirrored at the spine for 3..5. */
    static final float[][] SHAPE={
        {-.055f,-.113f,-.115f,.607f,.115f,.071f,0,
          .075f,-.152f,-.174f,.555f,.037f,-.115f,2,
          .225f,-.127f,-.25f,.54f,-.005f,-.174f,1,
          .51f,-.116f,-.15f,.64f,.114f,.009f,5},
        {-.033f,-.112f,-.079f,.493f,.11f,.058f,1,
          .02f,-.157f,-.163f,.454f,.005f,-.079f,2,
          .08f,-.137f,-.26f,.454f,-.015f,-.163f,2,
          .135f,-.131f,-.35f,.456f,-.037f,-.26f,3,
          .398f,-.106f,-.181f,.489f,.085f,.073f,5},
        {-.015f,-.1f,-.309f,.35f,.033f,.06f,1,
          .013f,-.043f,-.055f,.99f,.087f,.087f,0,
          .18f,-.078f,-.176f,.929f,.072f,-.047f,4,
          .153f,-.135f,-.293f,.83f,.011f,-.17f,3,
          .082f,-.172f,-.401f,.677f,-.042f,-.286f,4,
          .037f,-.209f,-.50f,.526f,-.113f,-.396f,3,
          .24f,.033f,-.10f,.364f,.112f,.082f,2,
          .99f,-.038f,-.04f,1.077f,.073f,.073f,4}
    };
}
