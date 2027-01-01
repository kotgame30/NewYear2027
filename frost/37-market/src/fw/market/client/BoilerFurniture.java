package fw.market.client;

import fw.market.ServicePoint;

import static java.lang.Math.*;
import static fw.market.client.Workshop.pulse;

/** The brass instruments and the iron bath stove. The two sides of the
 * boiler follow the same hearth, even in a rotated or restored room. */
final class BoilerFurniture extends ShopStreet.Fittings {
    private static final int CINDER=0x32313a,COAL=0x1d2129,ASH=0x4c494d,SHINE=0xf69a48,
        FIRED=0xa23e1d,LOOP=0xab562b,HOT=0xff7222,SCALE=0xefe1b8,MINT=0x3c7872;
    private boolean lit;
    private int steam;
    BoilerFurniture(WorkRenderer renderer){super(renderer);}
    @Override void draw(){
        mid=within(40);close=within(16);
        var hearth=level.getBlockState(place.local(-2,0,-2));
        lit=hearth.is(net.minecraft.world.level.block.Blocks.CAMPFIRE)&&
            hearth.getValue(net.minecraft.world.level.block.CampfireBlock.LIT);
        steam=lit?Workshop.steam(level.getGameTime()):0;
        badge();south();crown();
        if(!mid)return;
        test();west();details();
        if(!within(24))return;
        bath();wood();door();warmth();
    }
    private void pipe(double x,double y,double z,double X,double Y,double Z,double r){
        double len=along(x,y,z,X,Y,Z);
        pivot(0,len*.5,0,-90,0,0);
        m.cyl(0,0,0,r,len+.04,8,LOOP);
        for(int s=-1;s<=1;s+=2){
            double v=s*(len*.5-.8);
            m.cyl(0,0,v,r*1.25,1.43,8,BRASS);
            m.cyl(0,0,v-s*.7,r*1.22,.42,8,SHINE);
        }
        end();end();
    }
    private void valve(double x,double y,double z,double r,double angle){
        pivot(x,y,z,0,0,angle);
        pin(0,0,-1,r*.37,3.8,IRON);
        washer(0,0,.03,r,r*.224,1.33,RED,12);
        for(int i=0;i<3;i++){b(0,r*.5,.1,r*.21,r*.79,.94,FIRED);m.rz(120);}
        pin(0,0,.11,r*.294,1.53,RED);
        stud(0,0,1.03,r*.17);
        end();
    }
    private void meter(double x,double y,double z,double r,double value){
        pivot(x,y,z,0,0,0);
        pin(0,0,0,r,2.1,COAL);pin(0,0,1.07,r*.9,.77,BRASS);
        pin(0,0,1.52,r*.81,.38,IRON);
        finish(PLAIN);m.glow(true);
        m.cyl(0,0,1.79,r*.76,.24,16,SCALE);
        for(int i=-3;i<=3;i++){
            pivot(0,0,1.96,0,0,-i*32);
            b(0,.596*r,0,r*(i==0?.23:.088),r*.19,.12,i==0?MINT:i>1?RED:IRON);
            end();
        }
        pivot(0,0,2.22,0,0,(3-value)*32);
        b(0,r*.225,.04,.47,.86*r,.35,RED);
        pin(0,0,.25,.71,.39,COAL);
        end();
        if(close)b(-r*.31,r*.29,2.6,.69,.27*r,.12,PEARL);
        m.glow(false);finish(METAL);
        end();
    }
    private void test(){
        var actor=Workshop.byRole("yeti");
        double needle=lit?(actor==null?2:actor.scale(now,true)):0;
        double handle=actor==null?3:actor.scale(now,false);
        at(6,1,-1.13,0);
        plate(0,7.01,-6,32,14,11,1.53,COAL);
        plate(0,7.4,-5.52,31,13.6,10.48,1.71,MINT);
        b(0,.87,-5.6,33,1.62,12.6,IRON);
        plate(0,7,-.29,30,11.31,1.64,.81,ASH);
        b(7.5,14,-4,12,1.09,7.75,CINDER);
        for(int s=-1;s<=1;s+=2){
            b(s*14.23,7.3,-4.73,1.92,12.3,11.2,BRONZE);
            stud(s*14.21,2.95,1.02,.52);stud(s*14.21,11.09,1.02,.52);
        }
        pipe(-8,12,-7,-8,26,-7,1.71);pipe(-8,26,-7,-8,26,-33,1.71);
        pipe(6,12,-7,6,20,-7,1.46);pipe(6,20,-7,6,20,-33,1.46);
        meter(-5.55,7.26,1.13,7.2,needle+.02*sin(now*.74));
        double touch=aim(ServicePoint.COUNTER);
        valve(7.03,8.52,3.26,4.84,handle*65+22*touch);
        catchLight(7.03,8.52,4.77,1.26,touch);
        for(int i=0;i<6;i++){
            boolean open=handle>i+.45;
            m.glow(open);
            b(2.94+1.53*i,2.44,.78,1.11,.88,.53,open?HOT:COAL);
        }
        m.glow(false);
        for(int i=0;i<3;i++)b(3+4*i,15.21,-4,2.43,1.32,4,0x563325);
        end();
    }
    private void crown(){
        // Banded brick stack. Leave its centre clear for real campfire smoke.
        at(-1.5,13.63,-1.5,0);
        finish(METAL);
        for(int i=0;i<4;i++){
            b(0,0,24.51,50,5.2,2,COAL);
            b(0,2.58,24.49,49,.46,2.27,BRASS);
            b(0,-2.62,24.47,49,.51,2.28,BRONZE);
            if(mid)for(int j=-2;j<=2;j++)pin(j*9,0,25.64,1,.71,STEEL);
            for(int j=-1;j<=1;j++){
                double len=6+3*((i+j+2)%3);
                b(j*10,12-len*.5,24.19,7,len,1.12,COAL);
            }
            m.ry(90);
        }
        end();
    }
    private void badge(){
        // A tall suspended glass thermometer, legible from the carriageway.
        at(10.24,3.51,.02,90);
        b(0,15,-9,4.52,3.1,26,DARK_METAL);
        bar(0,5,-12,0,15,2,2,2,BRONZE);
        for(int sign:new int[]{-1,1})bar(0,14,2,sign*4,7,2,1.1,1.1,BRASS);
        plate(0,-4,2,14,24,2.9,3,COAL);
        plate(0,-4,3.3,12,22,1.33,2,MINT);
        plate(0,-2,4.26,4.2,17,.91,1.1,LIGHT);
        b(0,-2,4.85,1.93,15,.71,COAL);
        m.glow(lit);
        pin(0,-11,4.68,4.31,1.26,lit?FIRED:ASH);
        pin(0,-11,5.42,3.04,.63,lit?HOT:STEEL);
        b(0,lit?-4.1:-8.21,5.28,1.62,lit?13.45:4.65,.78,lit?HOT:STEEL);
        m.glow(false);
        for(int i=0;i<=4;i++)b(3.2,3.9-2.37*i,4.14,2.13,.68,.61,PEARL);
        end();
    }
    private static final int DARK_METAL=0x3b4145;
    private void south(){
        at(-.5,0,5.63,0);
        finish(METAL);
        // Long return pipe to the heated window. It terminates at the stone piers.
        pipe(-20,19,0,-20,51,0,2.6);
        pipe(-20,51,0,37,51,0,2.6);
        pipe(37,51,0,37,24,0,2.6);
        pipe(37,24,0,24,24,0,2.6);
        b(-20,51,-.07,5.4,5.42,5.43,BRONZE);
        b(37,51,-.09,5.4,5.42,5.43,BRONZE);
        // Relief bonnet opens just as the vapour reaches the end of the pipe.
        b(37,54,0,2.94,5.11,2.94,BRONZE);
        double cap=steam==2?pulse((now+131)%129,0,4,35,42):0;
        plate(37,56.67+1.68*cap,0,6.6,1.54,6.6,.81,CHERRY);
        b(37,57.83+1.68*cap,0,1.62,1.36,1.62,GOLD);
        for(int x:new int[]{-33,-7,31})b(x,1.65,-2,6,3.4,13,COAL);
        // Horizontal riveted firebox in two courses.
        plate(-4,15.54,-1,64,26,13,3.2,CINDER);
        plate(-4,15.54,5.48,62,24.5,1.7,3,ASH);
        for(int j=0;j<2;j++){
            double x=j==0?-20.01:12;
            pin(x,15.59,6.42,11.74,2.18,COAL);
            pin(x,15.59,7.84,10.66,1.33,BRONZE);
            pin(x,15.59,8.66,9.52,1.12,CINDER);
            if(mid)for(int k=0;k<8;k++){
                double a=k*PI/4;
                pin(x+9.81*sin(a),15.59+9.81*cos(a),9,.56,.63,BRASS);
            }
            if(j==0){
                b(x,14.4,9.64,13.44,6.8,.85,COAL);
                m.glow(lit);
                for(int u=-2;u<=2;u++){
                    double gap=lit?wave(now,u*1.7,16+u):0;
                    b(x+u*2.52,14.48+.38*gap,10.14,1.61,4.9+gap,.28,lit?HOT:ASH);
                    b(x+u*2.52,13.46,10.32,1.5,2.8+gap,.19,lit?0xffce68:ASH);
                }
                m.glow(false);
                band(x,21,9.3,9,IRON);
            }else valve(x,15.6,12,6.8,84);
        }
        if(mid){
            meter(-19.68,35.27,5.2,7.1,lit?1+2*steam+.20*sin(now*.05):0);
            b(-20,34.1,2.5,4,5,5,BRONZE);
            for(int i=0;i<3;i++){
                double x=-2+i*4.65;
                b(x,51,-.12,1,7.53,7.3,i%2==0?BRASS:COAL);
            }
        }
        end();
    }
    private void wood(){
        // Split birch billets and their iron cradle.
        at(4.54,1.04,-1.47,0);
        b(0,0,0,14.52,1.13,13.2,COAL);
        for(int s:new int[]{-1,1})b(s*6.86,5,0,.81,10.05,13.21,IRON);
        finish(WOOD);
        for(int row=0;row<3;row++)for(int j=0;j<3-row;j++){
            double x=(j-1+row*.5)*4.19,y=1.87+row*3.69,z=.57*sin(row*4+j);
            m.cyl(x,y,z,2.38,11.06,6,0x765437);
            m.cyl(x,y,z+5.51,1.95,.4,6,0xe8c288);
            if(close)pin(x+.13,y,z+5.76,.76,.14,0xb5774a);
        }
        end();
    }
    private void west(){
        at(-4.46,1.45,.02,-90);
        for(int s:new int[]{-1,1}){
            pipe(-21,s*4,0,20,s*4,0,2.2);
        }
        for(int j=-1;j<=1;j++){
            pipe(j*15,-4,0,j*15,4,0,1.74);pin(j*15,0,1.87,4,2.33,CINDER);
        }
        valve(0,0,6,5.04,0);
        end();
    }
    private void bucket(){
        finish(WOOD);
        for(int i=0;i<12;i++){
            b(0,4.52,5.21,2.91,8.92,.93,i%2==0?0x9a5c2c:0xb6743a);
            m.ry(30);
        }
        finish(METAL);
        pivot(0,0,0,-90,0,0);
        washer(0,0,1.95,6.17,.82,1.03,IRON,12);washer(0,0,7.44,6.17,.82,1.06,IRON,12);
        pin(0,0,6.45,5.22,.21,0x407784);
        end();
        for(int s:new int[]{-1,1}){
            bar(6.11*s,7.38,0,5.51*s,14,0,.58,.59,IRON);
            stud(s*5,7.28,3,.63);
        }
        bar(-5.71,14,0,5.71,14,0,.68,.67,STEEL);
        b(0,14,0,5.08,1.45,1.62,EBONY);
        bar(1.63,6,1.31,5,17,2,1.17,1.23,PINE);
    }
    private void bath(){
        at(2.48,1.01,3.54,0);bucket();end();
        at(-2.51,.03,.45,90);
        b(0,7.09,0,30,1.88,12.41,PINE);
        for(int s:new int[]{-1,1})b(s*11,3.21,0,2,6.56,11.81,EBONY);
        pivot(-7,8,0,0,0,0);bucket();end();
        finish(LINEN);
        for(int i=0;i<3;i++){
            int c=i==1?JADE:0xe9d2a8;
            plate(7,9.3+i*2.52,0,11.59,2.48,9.03+i*.11,.53,c);
            b(7,9.5+i*2.52,4.79,11.63,.37,.31,i==1?0xf9dfaa:0xc56533);
        }
        end();
        at(0,1.42,3.948,180);
        // Keep the seat and exit rectangle clear of props.
        b(0,0,0,63,3.4,1.55,0x9a562b);
        for(int j=-1;j<=1;j++)stud(j*18,0,.87,.49);
        pipe(-28,3,-.03,28,3,-.03,.86);
        end();
    }
    private void warmth(){
        // A wide cast-iron hood above the actual hand-in surface. The two
        // faces towards the entrance and seats stay entirely open.
        at(-.26,2.24,-1.47,90);
        band(0,0,4.59,47,IRON);
        double pulse=.53+.44*sin(now*.26);
        for(int i=-2;i<=2;i++){
            b(i*8,3.54,4.45,7.47,4.35,1.3,COAL);
            if(lit&&Math.abs(i)<=steam){
                m.glow(true);
                b(i*8,3.51,5.23,5.77,.88,.57,pulse+i*.18>.42?HOT:0xcd4425);
                m.glow(false);
            }
        }
        pipe(-20,12,4,-20,32,4,1.71);
        pipe(-20,32,4,12,32,4,1.71);
        meter(-20,19,6,6.11,lit?1+2*steam+.18*pulse:0);
        end();
        at(-1.51,2.24,.05,0);
        band(0,0,0,47,BRONZE);
        for(int i=0;i<5;i++){
            b(-18+i*9,2.43,.04,5.86,1.43,.72,IRON);
            b(-18+i*9,2.44,.45,4.41,.63,.24,lit&&i<=steam*2?LOOP:COAL);
        }
        for(int j=0;j<3;j++){
            b(15+j*2.9,6.27,0,1.67,2+j*1.52,1.3,COAL);
        }
        end();
        // The real fire remains targetable through the waist-high grate.
        at(-1.5,.02,-1.5,0);
        for(int i=0;i<2;i++){
            band(0,1.17,8.77,17,DARK_METAL);
            for(int j:new int[]{-7,-3,3,7}){
                b(j,2.32,8.65,1.07,4.71,1.04,COAL);
                stud(j,3.62,9.23,.46);
            }
            b(0,4.69,8.84,16.9,.75,1,BRONZE);
            double pull=aim(ServicePoint.STOVE);
            pivot(0,4.69,9.52,32*pull,0,0);
            b(0,-.96,1.21,4,.84,.83,BRASS);
            for(int s:new int[]{-1,1})bar(1.71*s,0,0,1.71*s,-.93,1.09,.61,.62,COAL);
            catchLight(.84,-.96,1.7,.74,pull);end();
            m.ry(90);
        }
        end();
        // Keep both handle and cap above the player's head.
        at(1.34,2.56,-3.04,0);
        b(0,0,0,25.3,2.34,12,EBONY);
        b(0,1,6.06,25.37,1.13,1.17,PINE);
        for(int sign:new int[]{-1,1}){
            b(sign*8,-2.45,-4,1.2,5.11,2,COAL);
            bar(sign*8,-4.41,-4,sign*8,-.52,4,1.17,1.33,BRONZE);
        }
        finish(METAL);
        for(int j=0;j<3;j++){
            double x=j*7-7;
            int c=j==0?JADE:j==1?CREAM:CHERRY;
            b(x,3.1,.4,4.12,3.83,4.12,c);
            b(x,5,.43,4.49,.53,4.5,EBONY);
            b(x,5.22,.44,3.46,.17,3.46,0x96411c);
            rim(x+2.2,3.04,.45,2.6,2.43,.53,c);
            b(x,3.48,2.52,1.28,1.25,.25,0xf6a947);
        }
        end();
        // Two linen aprons on pegs by the entrance.
        at(2.94,1.92,-2.46,-90);
        b(0,0,0,18,1.62,1.46,PINE);
        for(int j=0;j<2;j++){
            pivot(-5+j*9,-1,1.36,0,0,j==0?2:-4);
            pin(0,0,0,.81,3.82,BRASS);
            finish(LINEN);
            int c=j==0?0xc39765:0xc9d2c2;
            bar(0,0,1.3,-2.2,-4.8,1.62,.63,.45,c);
            bar(0,0,1.3,2.2,-4.8,1.62,.63,.45,c);
            plate(0,-10.7,1.78,7.2,13,.81,1,c);
            b(-1.64,-11.4,2.27,1.74,11.3,.51,j==0?0xb7773d:0x9ca6a5);
            b(0,-15,2.54,7,.82,.22,JADE);
            end();
        }
        end();
    }
    private void details(){
        // Snow straps, copper hangers and angle-irons brace the outer eaves.
        for(int j=0;j<2;j++){
            int side=j==0?4:-4;
            at(9.54,3.21,side+.45,90);
            int d=j==0?1:-1;
            bar(4*d,-11,0,26*d,13,0,3.7,5.12,PINE);
            for(int q=0;q<2;q++){
                int x=d*(11+7*q);
                stud(x,-3+q*7,2.64,.94);
            }
            band(0,4,9,16.3,BRONZE);
            band(0,-24,9,16.4,IRON);
            end();
        }
        at(7,4.76,6.08,0);
        b(0,1,0,64,4,3.6,DARK_METAL);
        b(0,2.8,.66,64,1.4,4,BRONZE);
        for(int i=0;i<6;i++){
            double x=-28+i*11;
            int h=i%2==0?7:4;
            b(x,.86-h*.5,1.1,1.74,h,1.45,0xaec9d9);
            b(x-.31,-h,.97,.82,2.6,1.34,0xd1ebee);
            stud(x,1.21,2.07,.72);
        }
        end();
        // A slatted log crib in the corner of the entrance.
        at(9.54,.02,-2.04,90);
        b(0,1,0,27,1.91,13.43,EBONY);
        for(int s:new int[]{-1,1}){
            b(s*12.23,8,0,2.09,16.42,14,IRON);
            band(s*12.24,12,7.31,2.43,BRASS);
        }
        finish(WOOD);
        for(int j=0;j<3;j++)for(int k=0;k<4-j;k++){
            double x=-7.65+5.1*k+j*2.55,z=sin(k-j*.7)*.99;
            m.cyl(x,4.3+4.57*j,z,2.86,13,7,0x60351f);
            pin(x,4.3+4.57*j,z+6.6,2.14,.36,0xe29d4f);
            if(close)pin(x+.13,4.6+4.57*j,z+6.89,1.46,.36,0xbe8141);
        }
        end();
    }
    private void door(){
        at(4.13,2.46,.01,90);
        finish(WOOD);
        plate(0,0,0,34,10,2,2,EBONY);
        plate(0,0,.83,33,8,1,1.6,JADE);
        // Inlaid bath sign: a stave tub and three separate trails of steam.
        b(0,-1.37,1.72,13,3.38,.67,GOLD);
        b(0,-2.77,1.98,10.93,1.03,.78,BRONZE);
        for(int j=-1;j<=1;j++){
            bar(2.63*j,.34,1.74,2.63*j-.77,1.84,1.75,.71,.74,LIGHT);
            bar(2.63*j-.77,1.84,1.75,2.63*j+.08,3.32,1.73,.65,.64,LIGHT);
        }
        for(int s:new int[]{-1,1})stud(14*s,0,1.51,.66);
        end();
    }
}
