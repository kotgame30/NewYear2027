package fw.market.client;

import static java.lang.Math.*;

/** The fitter's articulated wood and canvas display stand. It is not a
 * placeholder player: no equipment, NBT or player renderer is needed. */
final class DressForm extends Carving {
    private static final int CEDAR=0x8e4629,ROOT=0x41251c,LINING=0x714029,TAN=0xb2763d,
        IVORY=0xeed3a3,POPPY=0xa83431,NEEDLE=0xe7dcb0;
    int cloth,inspect;
    boolean extra,show;
    double turn;
    DressForm(WorkRenderer renderer){super(renderer);}
    private static int shade(int col,double t){
        int value=0;
        for(int i=0;i<24;i+=8)value|=(int)min(255,((col>>i)&255)*t)<<i;
        return value;
    }
    @Override void draw(){
        finish(WOOD);
        // Detachable tripod and brass finial turn independently of the bust.
        for(int i=0;i<3;i++){
            pivot(0,0,0,0,i*120+15,0);
            bar(0,3.54,0,0,1.05,4.78,1.28,1.56,LINING);
            plate(0,.64,4.84,1.91,1.16,2.1,.35,CEDAR);
            b(0,1.08,4.79,1.99,.32,2.16,BRASS);end();
        }
        pivot(0,0,0,0,turn,0);
        b(0,6.32,0,1.72,10.15,1.76,CEDAR);
        for(double y:new double[]{2.85,4.32,8.34,9.87})plate(0,y,0,2.64,.72,2.74,.22,BRASS);
        plate(0,12,0,10.94,3.82,6.53,1.08,LINING);
        plate(0,11.87,0,11.07,1.31,6.64,.36,BRASS);
        finish(LINEN);
        plate(0,14.01,0,11.52,3.75,6.62,.91,IVORY);
        plate(0,18.64,0,10.21,6.8,6.08,.94,0xcca97d);
        plate(0,22.64,0,12.25,5.56,6.84,1.12,IVORY);
        plate(0,25.79,0,5.61,3.71,4.48,.63,0xe7cb9e);
        finish(WOOD);
        plate(0,27.56,0,5.94,1.18,4.63,.32,CEDAR);
        b(0,28.46,0,2.25,1.29,1.99,BRASS);plate(0,29.71,0,2.88,2.16,2.67,.67,LIGHT);
        for(int side:new int[]{-1,1}){
            pivot(side*5.45,23.5,0,0,0,-15*side);
            plate(side*1.04,-.5,0,3.46,3.64,4.87,.95,IVORY);
            pivot(side*2.85,-.54,-.14,0,90*side,0);pin(0,0,0,1.72,.59,LINING);pin(0,0,.4,.86,.54,BRASS);end();end();
        }
        if(show)pack();
        end();
    }
    private void pack(){
        int shell=cloth<0?TAN:cloth;
        finish(HIDE);
        for(int s:new int[]{-1,1}){
            bar(4*s,24.97,-3.72,3.44*s,26.24,-1.47,1.67,.94,ROOT);
            bar(3.44*s,26.24,-1.47,3.69*s,25.72,2.64,1.67,.94,LINING);
            bar(3.69*s,25.72,2.64,4.77*s,22.66,4.62,1.74,1.12,LINING);
            bar(4*s,24.97,-3.72,3.81*s,17.41,-4.04,1.59,1.24,LINING);
            bar(3.81*s,17.41,-4.04,5.62*s,14.45,3.98,1.28,1,ROOT);
            plate(3.83*s,19.74,-4.77,1.9,1.16,.5,.16,BRASS);
        }
        pivot(0,18.1,6.35,0,0,0);
        finish(TWILL);
        plate(0,0,0,11.77,12.77,5.91,1.14,shade(shell,.85));
        plate(0,2.9,.26,12.36,5.36,6.26,1.06,shade(shell,1.16));
        for(int s:new int[]{-1,1}){
            finish(LINEN);plate(s*6.28,-1.68,0,2.86,7.44,4.67,.63,shell);
            finish(HIDE);plate(s*6.28,1.45,.16,3.17,1.68,5.11,.41,ROOT);
            b(s*6.28,.85,2.75,.9,1.57,.48,TAN);stud(s*6.28,.6,3,.43);
            b(s*4.11,2.38,3.67,1.47,6.92,.49,LINING);
            plate(s*4.11,1.71,4.11,1.85,1.71,.47,.23,BRASS);
            b(s*4.11,1.69,4.38,.88,.68,.26,ROOT);
        }
        finish(HIDE);plate(0,-5.64,.04,12.07,1.85,6.34,.51,inspect==1?POPPY:ROOT);
        for(int i=-4;i<=4;i++)b(i*1.21,-5.37,3.27,.64,.19,.15,NEEDLE);
        finish(TWILL);
        plate(0,-2.14,3.46,7.9,4.95,2.2,.62,inspect==2?POPPY:shell);
        finish(LINEN);plate(0,-.99,4.42,8.22,2.16,.94,.46,shade(shell,1.25));
        finish(METAL);b(0,-1.42,5.04,1.82,2.18,.34,ROOT);stud(0,-1.66,5.33,.68);
        if(extra){
            finish(WOOL);pivot(0,6.44,-.62,0,90,0);
            pin(0,0,0,1.82,12.26,0x4e6970);
            for(int s:new int[]{-1,1}){
                pin(0,0,3.84*s,2.02,.92,LINING);
                pin(0,0,6.19*s,1.16,.28,0x688190);
            }end();
        }else{
            // The thread on the right mounting point is a few stitches short.
            finish(HIDE);b(0,6.81,0,5.56,.91,1.94,LINING);
            for(int s:new int[]{-1,1}){
                b(2.48*s,6.14,0,.97,2.24,1.98,LINING);
                plate(s*4.15,5.82,2.49,1.63,2.83,1.92,.28,s==1&&inspect==3?POPPY:ROOT);
                for(int i=-1;i<=(s==-1?1:0);i++)b(4.15*s+i*.47,5.7,3.53,.21,.73,.32,NEEDLE);
            }
            if(inspect==3)bar(4.52,6.29,3.71,5.42,5.47,4.31,.24,.21,NEEDLE);
        }
        end();
    }
}
