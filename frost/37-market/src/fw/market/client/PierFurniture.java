package fw.market.client;

import fw.market.ServicePoint;

import static java.lang.Math.*;
import static fw.market.client.Workshop.pulse;

/** A net loft, the weighing bench, and a hot kiln. Folded tackle, cork floats
 * and the fish on the gantry all share one set of carved parts at three scales. */
final class PierFurniture extends ShopStreet.Fittings {
    static final int CURD=0xf6e8c1,DEEP=0x143746,REEF=0x317065,TWINE=0xaf8663,
        SLATE=0x4b6972,LINE=0x885230,BLEACHED=0xf4cb81,BRICK=0x963c2b,FLOAT=0xd3582a,
        SILVER=0xa7bab3,SKY=0x9ec9be,MOSS=0x506447,OAK=0x87562d,LARD=0xe6bf77;
    double wind,bell,pull;
    PierFurniture(WorkRenderer renderer){super(renderer);}
    @Override void draw(){
        var actor=Workshop.byRole("walrus");
        pull=actor==null?0:pulse(now-actor.catchAt,1,6,18,40);
        bell=actor==null?0:pulse(now-actor.packAt,1,4,9,24)*wave(now-actor.packAt,0,9);
        wind=(1.34+.42*wave(now,0,477))*(wave(now,0,81)+.62*wave(now,0,231));
        boolean detail=mid;mid=within(48);
        lanterns();mast();outboard();mid=detail;
        if(!within(36))return;
        lineMarker();bench();washerBox();smokehouse();twineTable();
        if(within(19))pallets();
    }
    private void lineMarker(){
        // Genuine fittings, all on the same side of the water as the clickable
        // cleat. Neither the body nor the rope closes the central casting lane.
        at(-2.5,0,4.5,0);
        finish(METAL);
        b(0,8,0,16.33,9.23,16.33,DEEP);
        for(int i:new int[]{4,12})b(0,i,0,16.75,1.42,16.75,FLOAT);
        for(int y:new int[]{2,14})b(0,y,0,16.27,1.71,16.27,BRONZE);
        for(int i:new int[]{-1,1}){
            b(i*5,8,-8.51,1.31,9.4,.74,CURD);
            pin(i*5,8,-9,1.1,1.04,GOLD);
        }
        double windup=aim(ServicePoint.LINE);
        pivot(0,8,-9.27,0,0,12+pull*247-34*windup);
        pin(0,0,0,3.55,2.18,OAK);
        washer(0,0,-1.23,4.9,1.23,1.75,BRASS,10);
        b(0,0,-1.55,1.2,8.4,1.11,BRONZE);
        pin(0,4,-2.61,1.28,2.94,FLOAT);
        catchLight(0,4,-4.18,.92,windup);
        end();
        bar(0,9,-9.64,9,13,-12,1,1,BLEACHED);
        bar(9,13,-12,13,5,-15,1,1,BLEACHED);
        b(8.76,9,-8.13,1.21,9,8,EBONY);
        b(8.76,13,-11.89,2.24,2.01,2.37,BRASS);
        finish(LINEN);
        double bob=.84*sin(now*.084)-1.21+pull*2.7;
        floatAt(13,bob,-15,1.12,FLOAT);
        bar(13,bob-5,-15,13,-27,-15,.82,.82,CURD);
        bar(13,-27,-15,32,-32,-16,.78,.78,SILVER);
        if(close){
            for(int i=1;i<=5;i++)b(13,-i*4.56,-15,1.42,1.31,1.41,i%2==1?FLOAT:CURD);
            // Brass bail at the centre of the waterlogged lid.
            finish(METAL);
            washer(32,-31.11,-16,3.12,.97,1.14,BRASS,10);
            b(32,-33.71,-16,5.86,.8,4.53,BRONZE);
            for(int i:new int[]{-1,1}){
                b(32+i*4.91,-33.83,-16,1.32,.68,13.97,REEF);
                b(32+i*4.91,-40,-23.28,1.34,12.34,.83,BRASS);
            }
        }
        end();
    }
    private void cod(double x,double y,double z,double size,int heat){
        pivot(x,y,z,0,0,0);m.scale(size,size,size);
        int back=heat==0?REEF:heat==1?0xad6240:0xc88132;
        int hide=heat==0?0x79a69d:heat==1?0xc57942:0xe6a13f;
        int tint=heat==0?SILVER:heat==1?0xf9a653:0xe6bc62;
        int fin=heat==0?BRICK:heat==1?0x793425:0x87432c;
        plate(.65,.23,0,23.31,9.4,5.63,2.1,back);
        b(.35,-.62,0,20.33,6.21,6.14,hide);
        b(1.34,-2.14,0,16.92,4.32,6.29,tint);
        b(-.61,-4.27,0,13.23,1.58,4.53,CURD);
        plate(11.02,-.26,0,6.62,5.74,4.91,.96,back);
        plate(14.03,-.11,0,3.98,3.24,2.47,.53,hide);
        plate(-10.22,-.74,0,5.16,6.78,4.31,1.44,hide);
        b(-12.61,-.94,0,1.56,2.17,3.63,tint);
        b(-12.88,-1.58,0,2.94,.46,3.83,DEEP);
        for(int s:new int[]{-1,1}){
            pivot(16.72,2.37*s,0,0,0,38*s);
            b(0,0,0,7.77,3.67,1.91,fin);b(1.82,s*.89,0,3.32,1.45,2.01,FLOAT);end();
            pivot(-7.93,.74,2.79*s,0,s==1?0:180,0);
            b(0,0,.24,2.84,2.86,.51,CURD);
            b(-.27*s,.12,.58,1.71,1.86,.34,DARKINK);
            if(mid){
                b(-.57*s,.58,.84,.59,.65,.31,SNOW);
                bar(2.42*s,1.74,.64,2.84*s,-2.47,.53,.58,.52,back);
                pivot(5.43*s,-1.61,.71,0,0,-23*s);
                b(0,0,0,4.03,1.63,.69,fin);end();
                for(int i=0;i<5;i++)b((4.3+i*2.7)*s,.98-(i%2)*.79,.41,.76,.8,.25,back);
            }
            end();
        }
        b(2.33,5.41,0,9.43,1.88,1.72,fin);
        b(3.21,6.58,0,5.53,.81,1.23,FLOAT);end();
    }
    static final int DARKINK=0x172327;
    private void floatAt(double x,double y,double z,double size,int paint){
        pivot(x,y,z,0,0,0);m.scale(size,size,size);
        finish(WOOD);b(0,0,0,1.88,16.8,1.76,OAK);
        finish(HIDE);plate(0,0,0,6.22,10.36,5.86,1.58,paint);
        b(0,.39,0,6.38,3.57,6.11,CURD);
        if(mid){b(0,5.71,0,3.56,1.54,3.62,SLATE);b(0,-5.71,0,3.56,1.54,3.62,DEEP);}
        end();
    }
    private void mast(){
        // A red wind sock and the suspended salt cod advertise the landing.
        at(-4.5,12.28,1.5,0);
        finish(WOOD);b(0,7,0,4,20,4,OAK);
        pivot(0,8,0,0,-16+wind*3,0);
        finish(LINEN);
        for(int i=0;i<6;i++){
            int h=14-i;
            b(4+i*6,2.3*wave(now,-3*i,52),0,6.18,h,h,i%2==0?FLOAT:CREAM);
        }
        end();end();
        at(-1.5,7.33,1.53,0);
        finish(HIDE);
        double swing=1.33*wind+.51*wave(now,0,68);
        pivot(0,0,0,swing,.25*wind,0);
        for(int s:new int[]{-1,1}){
            b(13*s,-13,0,1.21,29,1.21,LINE);
            b(13*s,-21,0,2.22,5.92,2.13,BRASS);
        }
        pivot(-3,-34,0,0,0,2+1.6*wind+2*pull);
        finish(WOOD);cod(0,0,0,1.93,0);
        end();end();end();
        // Snug against the post. Lashing is attached at both corners.
        at(-4.49,6.98,1.96,0);
        net(1,-2,0,24,58,4);
        double lag=(now+168)%627;
        for(int i=0;i<3;i++){
            double dip=pulse(lag,0,8,32,55)*wave(lag,-2*i,14);
            floatAt(3+8*i+1.6*dip,-53+3*sin(i)+.51*wind+.9*dip,2+1.25*dip,.81,i==1?REEF:FLOAT);
        }
        end();
        at(-4.5,4.69,.99,0);
        bar(0,106,0,0,57,-106,1.04,1.08,LINE);
        bar(0,0,0,-9,35,0,1.73,1.8,TWINE);end();
    }
    // Diamond mesh, no cutout textures: a pair of lines shares each knot.
    private void net(double x,double y,double z,double w,double h,int knots){
        finish(LINEN);
        pivot(x,y,z,3+1.1*wind,0,0);
        double dx=w/knots,dy=dx*1.03;
        b(0,-h/2,0,.98,h,1.09,LINE);b(w,-h/2,0,.98,h,1.09,LINE);
        b(w*.5,0,0,w,1.51,1.61,TWINE);b(w*.5,-h,0,w,1.32,1.42,TWINE);
        if(mid||within(27))for(int j=0;j<h/dy;j++){
            double top=-j*dy,bot=max(-h,-(j+1)*dy);
            if(bot>=top)break;
            for(int i=0;i<knots;i++){
                double left=i*dx,right=left+dx;
                bar(left,top,0,right,bot,0,.56,.67,TWINE);
                bar(right,top,.26,left,bot,.26,.56,.66,0xd3aa72);
            }
        }
        end();
    }
    private void lanterns(){
        // The small beacon over the loading apron glows even at a distance.
        at(4.5,4.33,1.45,0);
        pin(0,0,0,5.9,12.7,DEEP);
        finish(HIDE);b(0,6,0,7.72,16.74,7.68,REEF);b(0,13.76,0,9.4,3.6,9.4,BRICK);
        b(0,16.83,0,6.52,3.1,6.52,GOLD);
        m.glow(true);b(0,6.98,0,7.87,8.48,7.87,0xffcb6e);m.glow(false);
        for(int i=0;i<4;i++){b(3.62,6.98,3.62,1.64,9.67,1.64,DEEP);m.ry(90);}
        end();
        at(-2.39,3.87,-3.04,0);
        b(0,0,1,39,2.42,2.28,EBONY);
        b(-14,-4,1,1.86,6.3,1.94,IRON);b(14,-4,1,1.86,6.3,1.94,IRON);
        finish(WOOD);plate(0,-13,1,39,16.27,1.67,2.57,BRONZE);
        plate(0,-13,2,36.98,14.31,.84,2.26,DEEP);
        cod(-2.1,-13,3.1,.85,2);end();
    }
    private void outboard(){
        boolean detail=mid;mid=within(42);
        // East-facing gable over the landing. The two paddles are on the
        // bracket, clear of the electric lamp, glazing, and entrance doors.
        at(5.23,3.98,-5.49,90);
        for(int s:new int[]{-1,1}){
            pivot(0,0,0,0,0,55*s);finish(WOOD);
            b(0,0,0,2.1,69.2,2,OAK);
            b(0,33.41,0,5.63,2.16,2.12,EBONY);
            plate(0,-29.77,0,6.41,16.31,2.19,1.81,BRONZE);
            b(0,-29,1.19,6.57,3.16,.41,CURD);
            end();
        }
        finish(LINEN);
        washer(0,0,2.76,21.5,2.27,3,LINE,16);
        for(int j=0;j<16;j++){
            boolean white=(j+1)%4<2;
            b(0,14.33,4.28,5.91,8.52,5.68,white?0xd4c59f:BRICK);
            b(0,14.51,7.23,5.77,6.47,1.63,white?CURD:FLOAT);
            if(j%4==2)b(0,18.16,6.82,1.67,6.23,2.38,TWINE);
            m.rz(22.5);
        }
        readingLight(0,30,6.7,4.34);
        end();
        at(0.0,1.34,4.99,0);
        // Coiled rope on the outside fascia, out of the bathing well.
        for(int i=0;i<2;i++){
            int u=i*80-40;
            pivot(u,-7,1.72,0,0,9-i*19);
            b(0,0,0,12,3,2,EBONY);
            b(-3,1,1,2.5,3.9,2,IRON);
            b(3,1,1,2.5,3.9,2,IRON);
            if(i==1){
                b(0,-4,1.28,1.34,8.32,1.68,TWINE);
                floatAt(0,-8,1.73,.68,FLOAT);
            }else{
                finish(LINEN);
                for(int r=4;r<=8;r+=2)washer(0,-4,1.47,r,1.68,1.8,r==6?LINE:BLEACHED,12);
                b(0,1.11,2.7,2.58,7.32,1.52,LINE);
            }
            end();
        }
        end();
        if(place.design().equals("north-dry")){
            // The dinghy hangs bow up in two cradles in front of the built-in
            // pool. Only the dry layout has this rack.
            at(-.5,-3.12,5.5,0);
            finish(WOOD);
            for(int i=-1;i<=1;i+=2){
                int x=22*i;
                b(x,-9.6,0,6.9,8.49,14,EBONY);
                b(x,-7.77,0,7.11,2.18,14.33,BRONZE);
            }
            for(int j=-7;j<=7;j++){
                double q=pow(abs(j)/7.,3),y=q*7-4.12;
                double z=13-9.15*q;
                b(5.1*j,y,0,5.28,3.93,z,EBONY);
                b(5.1*j,4.23+y,0,5.33,5.66,z+1.24,BRICK);
                for(int side:new int[]{-1,1}){
                    b(5.1*j,7.47+y,side*z*.5,5.17,4.2,1.36,DEEP);
                    b(5.1*j,9.52+y,side*z*.5,5.24,1.89,1.58,CURD);
                }
                if(j%3==0)b(5.1*j,8.18+y,0,5.48,1.41,z,TWINE);
            }
            finish(LINEN);
            for(int x:new int[]{-22,22}){
                b(x,4.72,7.82,1.78,24.83,1.62,TWINE);
                b(x,15.46,4.91,2.53,3.5,8,IRON);
            }
            for(int s:new int[]{-1,1}){
                bar(s*30,14,-4,s*22,28,-15,2.16,2.31,OAK);
                b(31*s,2.41,3,4.44,3.37,2.69,CURD);
            }
            end();
            at(5.59,-1.03,1.42,90);
            finish(WOOD);
            bar(-33,-39,0,-12,-1,-1,4.32,5.21,LINE);
            bar(39,-38,0,16,-1,-1,4.32,5.21,LINE);
            net(-30,-4,4,36,26,6);
            for(int i=0;i<4;i++)floatAt(-27+i*8.46,-30+.71*wind,5,.71,i==1?JADE:FLOAT);
            end();
        }
        mid=detail;
    }
    private void bench(){
        // Ship's counter. Fresh stock on the left, paper and a working
        // signal bell on the right, with a matching tally of rations below.
        at(3,1,.5,0);
        finish(WOOD);
        b(0,0,0,33.64,1.92,16.56,OAK);
        for(int i=-2;i<=2;i++)b(0,1.06,3.35*i,33.6,.41,3.2,i%2==0?0xa66940:0xb17444);
        plate(0,-6,8.48,31,9.24,1.27,1.12,DEEP);
        band(0,-1.13,8.48,32.72,BRONZE);band(0,-10.51,8.48,31.12,BRONZE);
        cod(-.82,-6,9.36,.63,2);
        for(int s:new int[]{-1,1}){
            b(14.5*s,-8,8.16,2.38,15.92,2.4,EBONY);
            b(14.53*s,-9,8.68,3.08,4.32,2.27,REEF);
            stud(14.54*s,-9,9.87,.52);
        }
        finish(WOOD);
        b(-7.3,1.88,.84,15.08,1.18,13.43,EBONY);
        for(int s:new int[]{-1,1}){
            b(-7.3,3.57,.84+6.15*s,15.26,2.81,1.27,LINE);
            b(-7.3+7.13*s,3.57,.84,1.24,2.81,11.3,TWINE);
        }
        for(int j=-1;j<=1;j++){
            pivot(-7.87,3.09+(j==0?.62:.22),.78+3.45*j,-79,7*j,0);
            cod(0,0,0,.382,j==1?1:0);end();
        }
        finish(METAL);
        pivot(9.4,1.42,-.8,-90,0,0);pin(0,0,1,5.6,1.82,DEEP);
        pin(0,0,2.28,5.09,.84,BRONZE);
        b(0,0,8.42,1.28,1.26,12.57,BRONZE);end();
        double reach=aim(ServicePoint.COUNTER);
        pivot(9.4,11,-.8,-90+9*reach,13*bell,0);
        pin(0,0,-1.6,5.43,1.16,GOLD);pin(0,0,.44,4.43,3.61,BRASS);
        pin(0,0,2.15,3.37,1.28,LIGHT);pin(0,0,3.35,1.22,1.4,BRONZE);
        catchLight(0,-1.2,4.16,.94,reach);
        end();
        b(6.76,3.2,5.67,9.37,3.49,3.55,CURD);b(5.41,3.26,5.67,1.58,3.74,3.64,BRICK);
        end();
    }
    private void washerBox(){
        // A little hauling winch catches the weight of the visitor's line.
        at(-3.52,1,.45,0);
        finish(WOOD);b(0,0,0,15.84,2,16.62,OAK);
        band(0,-2.61,8.17,15.84,BRONZE);band(0,-12.16,8.17,15.84,BRONZE);
        finish(METAL);
        double turn=pull*480;
        for(int s:new int[]{-1,1}){
            b(0,3.11,s*6.06,9.14,5.37,1.72,REEF);
            pin(0,6.65,s*6.03,4.45,1.83,REEF);
            pin(0,6.65,s*4.42,5.75,1.15,BRONZE);
        }
        pin(0,6.65,0,2.82,12.66,DEEP);
        finish(LINEN);
        for(int i=-3;i<=3;i++)pin(0,6.65,i*1.03,4.76,.89,TWINE);
        for(int i=1;i<=5;i++)b(-5.3+pull*.55,6.55+i*5.44,2,.75,5.48,.78,LINE);
        finish(METAL);
        cog(0,6.65,7,5.04,turn,BRASS,LIGHT,10);
        pivot(0,6.65,9.27,0,0,11+turn);
        b(0,2.08,0,1.7,6.14,1.11,IRON);pin(0,4.88,2.21,1.22,4.53,FLOAT);end();
        end();
    }
    private void smokehouse(){
        at(-2.51,1.45,-6.42,0);
        finish(METAL);
        plate(0,.35,0,47.41,47.72,13.93,2.38,DEEP);
        plate(0,.42,5.31,46.56,46.47,5.78,1.86,0x423536);
        b(0,4.96,8.46,42.28,32.67,1.33,0x251e22);
        finish(WOOD);b(0,4.63,9.16,37.83,29.24,.47,0x673a2b);
        for(int j=-2;j<=2;j++){
            b(j*7.58,4.72,9.43,6.97,28.86,.34,j%2==0?0x8e4829:0x9b5630);
        }
        finish(METAL);rim(0,5.07,9.65,40.93,31.41,1.58,BRONZE);
        for(int i=-1;i<=1;i++){
            int length=3+2*(i&1);
            b(i*11,18-length*.5,9.82,.81,length+1.6,.74,BRASS);
            pivot(11*i,3.9+.9*i*i+pull*.64,10.48,0,0,89+i*4+wind*.31);
            cod(0,0,0,.754,i==0?2:1);end();
        }
        for(int s:new int[]{-1,1})band(0,s*21.56+.4,9.16,46.11,BRONZE);
        for(int j=0;j<3;j++){
            int x=-13+j*13;
            plate(x,-15.71,8.24,11.56,6.56,1.32,1.43,DARKINK);
            m.glow(true);
            for(int i=-3;i<=3;i++){
                double wave=.6+wave(now,x*4+i*21,57);
                double h=2.2+1.48*wave;
                b(x+i*1.4,-17.85+.5*h,8.95,1.44,h,.57,0xdd4e18);
                b(x+i*1.4,-17.86+h*.19,9.31,1.44,.38*h,.42,0xffb546);
            }
            m.glow(false);
            for(int i=-1;i<=1;i++)b(x+2.55*i,-15.53,9.66,.84,6.18,1.21,IRON);
        }
        for(int i:new int[]{-19,19}){pin(i,-15.64,10,2.73,2.51,BRASS);pin(i,-15.63,11.6,1.65,1.83,INK);}
        if(mid)glass(-19,-9.6,13.18,38,28.6);
        end();
    }
    private void twineTable(){
        at(2,1,-6.55,0);
        finish(WOOD);b(0,.57,0,63.47,1.33,16.54,OAK);
        b(0,-2.37,9.13,63.48,2.25,1.17,EBONY);
        for(int j=-1;j<=1;j++){
            double x=j*19;
            plate(x,-7.77,9.11,18.42,8.33,1.14,1.17,LINE);
            b(x,-6.94,9.83,6.18,2.83,.77,BRASS);
            b(x,-6.8,10.34,4.15,1.5,.51,CURD);
        }
        net(-29.71,26,-4.55,25,24,5);
        for(int j=0;j<4;j++)floatAt(-26+5.73*j,8.54+.43*j,-.58,.85,j%2==0?REEF:CHERRY);
        plate(10.43,2.31,.04,20.01,2.93,13.47,2,BRONZE);
        pivot(10.44,4.97,1.32,-90,8,0);
        cod(0,0,0,.53,1);end();
        for(int i=0;i<3;i++){
            pivot(23.41+i*3.1,2.19,1.2,-90,0,0);
            pin(0,0,5,1.79,9.2,REEF);pin(0,0,4,1.88,4.2,i==0?CHERRY:CURD);pin(0,0,10,1.34,2,BRASS);end();
        }
        finish(METAL);
        b(14.1,20,-3.61,18.71,2.45,1.44,IRON);
        for(int i=-1;i<=1;i++){
            pivot(14+6.1*i,18,-2.86,0,0,i*6);
            b(0,-.8,0,1.62,5.42,1.74,EBONY);b(0,-6.1,0,2.69,5.48,.6,SILVER);
            b(1.33,-6,0,.34,4.71,.66,CURD);end();
        }
        end();
    }
    private void pallets(){
        at(-3.5,0,-4.51,0);
        pivot(0,0,0,-90,0,0);finish(WOOD);
        pin(0,0,6.27,7.23,12.5,OAK);
        for(int j=0;j<2;j++)pin(0,0,2.11+8.41*j,7.63,1.36,IRON);
        pin(0,0,12.31,6.34,1.26,DEEP);end();
        for(int j=-2;j<=2;j++){
            pivot(j*2.15,14.61,j%3,6*j,18*j,j*-6);
            floatAt(0,0,0,.74,j==0?JADE:FLOAT);end();
        }
        end();
    }
}
