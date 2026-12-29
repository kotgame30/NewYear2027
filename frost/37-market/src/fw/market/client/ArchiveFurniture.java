package fw.market.client;

import static java.lang.Math.*;

/** The dial is an actual village clock, offset to Minecraft's six AM dawn.
 * The nib on the minute hand and the seal on the receiving desk share a motif. */
final class ArchiveFurniture extends ShopStreet.Fittings {
    static final int PLUM=0x493151,VELVET=0x69416a,OXIDE=0x44978a,ENAMEL=0x142b37,
        GREEN=0x21544a,FIG=0x853040,CORK=0x996c39;
    ArchiveFurniture(WorkRenderer renderer){super(renderer);}
    @Override void draw(){
        mid=within(48);close=within(16);
        // Keep the outside silhouette legible without rendering the matrices of drawers at range.
        at(.5,6.48,7.56,0);
        // The dial clears both the porch and the lintel when seen from below.
        for(int i=-1;i<=1;i+=2){
            bar(20*i,4,0,20*i,4,-26,4.2,5.25,BLACK);
            bar(20*i,1,-2,20*i,-19,-25,2.4,2.51,BRONZE);
            b(31*i,0,-13,4,4,22,IRON);
        }
        dial();end();
        at(.5,13.56,7.73,0);
        b(0,-6,-6.2,5,6,16,BRONZE);b(0,-7,-7,7,1.56,17,BLACK);
        for(int i=-1;i<=1;i+=2)bar(0,-6,-.7,13*i,-13,-13,2.5,2.3,IRON);
        m.scale(1.34,1.34,1.25);vane();end();
        at(-1.63,2.36,8.24,0);
        b(0,7,-4,1.3,18,1.3,IRON);b(0,13,-1,1.44,2,8,BLACK);
        for(int i:new int[]{-1,1})b(i*5,9,0,1.01,8,1.07,BRONZE);
        m.cyl(0,0,0,8.35,1.7,12,ENAMEL);
        washer(0,0,1,8.57,.82,1,GOLD,12);
        nib(0,0,1.5,-39,1);end();
        at(1,2.5,6.04,0);
        fanlight();end();
        if(!within(28))return;
        at(.5,1.52,-3.95,0);
        // A pendulum visible from the street door, and two drop slots.
        pivot(0,0,0,0,0,0);m.scale(1.5,1.5,1.5);
        b(0,0,0,24,28,2,PINE);rim(0,0,1.25,23,27,.91,BRONZE);
        plate(0,0,1.5,14,24,1,1.8,ENAMEL);
        pivot(0,7,2.66,0,0,13.5*sin(now*PI*.05));
        b(0,-7,0,.91,14,.82,LIGHT);pin(0,-14,0,3.8,1.31,BRONZE);
        lamp(0,-14,.78,3);end();
        cog(0,7,3.64,4,now*.6,BRASS,CREAM,10);
        for(int d:new int[]{-1,1}){
            b(9.3*d,.6,1.2,3,22,1.21,CORK);
            for(int j=0;j<3;j++){
                b(9.3*d,-6+j*6,2.2,3,2,1.6,BRONZE);b(9.3*d,-6+j*6,3,1.88,.84,.13,EBONY);
            }
        }
        end();end();
        at(.5,8,-3.95,0);drawers(4,4,0);end();
        at(.5,4,-3.95,0);drawers(3,3,7);end();
        at(-2.87,0,0,90);drawers(4,4,2);end();
        at(3.43,9,-.17,-90);bench();end();
        at(-.52,1.73,4.94,180);
        b(0,0,0,14,9,1,EBONY);rim(0,0,.49,13.5,8.5,.74,GOLD);
        arrow(-.8,0,.78,160,CREAM);end();
        // An articulated lamp behind the steel press, clear of the counter.
        at(-.43,8.96,-1.69,23);
        b(0,0,0,8,1,6,GREEN);
        bar(0,0,0,-1.25,8,-1,1.2,1.86,BRONZE);
        bar(-1.25,8,-1,3.8,14,2,1,1,IRON);
        pin(-1.25,8,-1,1.53,1.35,GOLD);
        readingLight(3.8,13,2,3.1);end();
    }
    void fanlight(){
        finish(METAL);
        rim(0,0,0,31.8,15.95,1.9,EBONY);rim(0,0,.62,29.88,14,1.1,CORK);
        for(int d=-1;d<=1;d+=2){
            for(int j=1;j<=2;j++){
                b(j*4.8*d,0,.5,.75,14,1.08,IRON);
                bar((j-1)*4.8*d,1,.75,j*4.8*d,5,.75,.66,.55,BRONZE);
            }
        }
        washer(0,0,.6,5.9,.94,.8,EBONY,10);nib(0,0,1.1,-19,.72);
    }
    void nib(double x,double y,double z,double angle,double scale){
        pivot(x,y,z,0,0,angle);m.scale(scale,scale,scale);
        finish(METAL);
        bar(-.45,-6.28,0,.18,4,0,.88,.67,LIGHT);
        for(int d=-1;d<=1;d+=2){
            for(int i=0;i<4;i++){
                double start=i*1.65-2.85;
                bar(0,start,0,d*(3.28-.74*max(0,i-1)-.37*abs(i-1)),start+2.55,0,
                    1.15,.84,d>0?OXIDE:0x9fdcc5);
            }
        }
        pivot(0,4,.02,0,0,45);b(0,0,0,2.23,2.24,.96,SNOW);end();
        end();
    }
    void dial(){
        for(int i=-1;i<=1;i+=2){
            b(31*i,0,-4,9,17,5,BLACK);
            b(31*i,.02,-.64,6,14,2,BRONZE);
            b(31*i,0,1,5,12,2,JADE);
            for(int j=0;j<3;j++)b(30*i,-4+j*4,2.1,7,1.45,.49,LIGHT);
        }
        m.cyl(0,0,-1,30.2,7.94,24,IRON);
        m.cyl(0,0,3.19,29.3,1.7,24,BRONZE);
        m.cyl(0,0,4.2,27.7,1,24,GREEN);
        washer(0,0,4,29.6,1.26,2,GOLD,24);
        m.glow(true);m.cyl(0,0,4.8,24,.44,24,CREAM);m.glow(false);
        washer(0,0,5.14,24.3,1.15,.63,EBONY,24);
        washer(0,0,5.29,18.4,.51,.36,BRASS,24);
        for(int i=0;i<12;i++){
            boolean noon=i%3==0;
            b(0,20.23,5.51,noon?2.45:1.55,noon?6:4,.94,PLUM);
            if(noon)lamp(0,26,5.34,1.35);
            if(close)for(int j=0;j<4;j++){
                pivot(0,0,0,0,0,6+j*6);b(0,22.17,5.16,.47,1.32,.44,CORK);end();
            }
            m.rz(30);
        }
        double t=(floorMod(level.getDayTime(),24000L)+6000)/1000.;
        pivot(0,0,6.7,0,0,-30*t);
        b(0,4.65,0,3,18,1.41,EBONY);pin(0,11.44,.2,3.73,1.59,ENAMEL);
        pin(0,11.47,1.1,1.56,.52,GREEN);end();
        pivot(0,0,8,0,0,-360*t);
        b(0,4.8,0,1.49,26.8,1.46,ENAMEL);
        pivot(0,15.28,.6,0,0,45);b(0,0,0,4.19,4.18,.87,FIG);end();
        pin(0,-7.2,.7,1.75,1.14,FIG);
        end();lamp(0,0,9,2.81);
    }
    void vane(){
        b(0,4,0,3,33,3,BRONZE);b(0,0,0,5,2,5,GOLD);
        b(0,6,0,47,1.82,1.82,IRON);
        arrow(-24,6,0,180,GOLD);
        for(int i=0;i<3;i++)bar(16+i*3,6,0,19+i*3,10,0,2,2,OXIDE);
        // Hammered brass profile of the bird carries a letter in its bill.
        finish(METAL);
        for(int d=-1;d<=1;d+=2)bar(2*d,6,0,d*1.17,10,0,1.31,1.12,IRON);
        plate(0,15,0,16,11,3,2.3,ENAMEL);
        plate(-6.48,20,0,10.22,10,3.61,2.1,ENAMEL);lamp(-8.27,20.53,1.96,1.15);
        b(-13.73,18,0,8.32,2.27,2.26,BLACK);
        bar(-16,18,0,-18,16,0,1.46,1.46,BLACK);
        pivot(-18,13,0,0,0,-17);
        b(0,0,0,7,4.31,1.7,LIGHT);
        for(int d=-1;d<=1;d+=2)bar(3*d,1.89,1,0,-1,1,.62,.5,BRONZE);
        pin(0,-.7,1.39,1,.51,CHERRY);end();
        for(int i=0;i<3;i++){
            bar(1,13+i*2,0,17+i*1.49,9.3+2*i,0,2.78,2.45,ENAMEL);
            bar(-1,15+i,2,12+i*3,28-i,2,2.87,1.67,i==0?GOLD:OXIDE);
        }
        bar(-1,13.85,2.14,9,17.48,2.14,1.34,.66,GOLD);
    }
    void drawers(int cols,int rows,int offset){
        double width=cols*14.75,height=rows*10.54;
        finish(WOOD);
        b(0,height*.5,5,width+2.6,height+1.68,10,EBONY);
        b(0,height+1.61,5,width+4.4,1.86,12.7,PINE);
        b(0,1.37,5,width+4,2.34,12.45,PINE);
        for(int i=0;i<cols;i++)for(int j=0;j<rows;j++){
            int k=floorMod(11*i+5*j+offset,17);
            double x=(i-(cols-1)*.5)*14.75,y=1+(j+.5)*10.54;
            double open=k==3?3.5:0;
            int shade=k<4?0x753e27:k<10?0x814531:0x9a5732;
            if(open>0) b(x,y,11.44,13.41,8.35,4,0x462e26);
            double f=10.63+open;
            finish(WOOD);plate(x,y,f,14.16,9.78,1.16,.52,shade);
            b(x,y+3.99,f+.61,13.6,.63,.36,0xb57541);
            b(x,y-4.1,f+.7,13.59,.66,.29,EBONY);
            finish(METAL);b(x,y+1.43,f+.8,7.23,2.95,.27,BRASS);
            b(x,y+1.43,f+1.13,5.93,1.89,.51,k%7==0?OXIDE:PAPER);
            if(close){
                b(x-.31,y+1.54,f+1.46,2.3+k%3,.53,.17,0x79502c);
                b(x,y-1.6,f+.91,5,1.88,.64,EBONY);
                b(x,y-1.23,f+1.46,5.36,.74,.96,GOLD);
                for(int d=-1;d<=1;d+=2)b(x+d*2.39,y-1.83,f+1.62,.65,1.42,.8,BRASS);
            }
        }
        finish(WOOD);
        for(int d=-1;d<=1;d+=2){
            b(d*(width*.5+1),height*.5+1,9,1.89,height,7.5,PINE);
            for(double y:new double[]{2,height-.33})
                b(d*(width*.5+1),y,10,2.31,2,6,BRASS);
        }
    }
    void bench(){
        // Local X follows the table edge. The scale loupe swings over the
        // spread, but the lens rim is carried on both sides by the fork.
        finish(HIDE);
        b(0,.27,0,57,.48,12.24,PLUM);rim(0,-5,9.3,59,8,.78,BRONZE);
        b(-15,.78,0,12.61,.64,8.94,CHERRY);
        b(-15,1.14,0,11,.33,8,CREAM);
        for(int d=-1;d<=1;d+=2){
            pivot(-8*d,.7,.5,0,11*d,0);
            b(0,0,0,8.8,.24,7.21,CREAM);
            for(int j=0;j<4;j++)b(-.3,.16,2.11-1.31*j,5.32-j*.4,.11,.43,CORK);
            end();
        }
        // Counterweighted movable magnifier.
        finish(METAL);
        pivot(-22,0,-1,-90,0,0);
        pin(0,0,1.43,4.56,1.83,ENAMEL);pin(0,0,2.74,2.79,1.44,GOLD);end();
        bar(-22,2,-1,-24.3,13,-1,1.01,1.39,BRASS);
        bar(-24.3,13,-1,-15,17,0,1.5,1.4,BRONZE);
        pin(-24.3,13,-1,1.7,2.3,BRASS);pin(-15,17,0,1.7,2.3,GOLD);
        bar(-15,17,0,-11,11,0,1.35,1.17,BRASS);
        pivot(-5.4,10.36,.63,18+sin(now*.022),19,0);
        washer(0,0,0,6.69,1.13,1.56,BRONZE,14);
        washer(0,0,.7,6,.45,.52,GOLD,14);
        pivot(0,0,0,0,0,-29);b(0,-10,0,1.83,8,1.76,EBONY);
        b(0,-8,0,2.3,1.3,2.18,BRASS);end();
        paint.sheet(true);m.cyl(0,0,0,5.68,.22,14,0x3757bdc7);
        paint.sheet(false);
        bar(-4,-.54,.48,-.8,4.56,.48,.43,.28,0xb7e6ea);
        bar(-2.51,.21,.6,-1.15,2.24,.6,.21,.22,PEARL);end();
        // Ink block, stamp and a stack of coloured record folders.
        finish(WOOD);
        for(int n=0;n<4;n++){
            pivot(22,1.32+n*1.52,-.37,0,n%2==0?5:-6,0);
            b(0,0,0,11.33,1.31,8.68,CREAM);
            b(0,.65,0,11.81,.31,8.93,n==0?GREEN:n==1?VELVET:FIG);
            b(-5.71,0,0,.78,1.53,8.87,n==0?OXIDE:CHERRY);end();
        }
        plate(11,1.31,-.39,7.46,1.44,6,.54,EBONY);
        plate(11,2.17,-.39,6.31,.45,4.86,.42,FIG);
        pivot(11,2.39,-.21,-90,0,0);
        pin(0,0,.52,2.86,1.11,BRONZE);
        pin(0,0,1.39,2.36,1.11,GOLD);
        pin(0,0,4,.93,4.53,EBONY);
        pin(0,0,6.42,1.82,2.52,CHERRY);
        pin(0,0,7.8,1.37,.78,FIG);
        end();nib(25,11,-4,-27,1.23);
    }
}
