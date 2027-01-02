package fw.market.client;

import static fw.market.client.Workshop.pulse;
import static java.lang.Math.*;

/** The harbourmaster keeps a fluted brass glass fitted to one port. The
 * object, both cuffs and cap follow one coordinate frame for the whole take. */
final class Diver extends Carving {
    private static final int MARINE=0x203649,TEAL=0x34565b,BRINE=0x47787a,SEAL=0x282932,
        BOOT=0x3a3536,OXIDE=0x316560,DIVE=0x95713e,HELM=0xc28237,NICKEL=0xdbc689,
        SALT=0xefdfbc,NAVY=0x242a44,ALGAE=0x505b36,KHAKI=0x717542,HOSE=0x8e552b,
        RUSSET=0x925332,SNUFF=0xbd7545,JAW=0x7d4634,BROW=0x91482d,SAND=0xddaa71,
        MIST=0x749e9f,SILK=0xffefc6,BALEEN=0xf5dfaa,GILL=0x763729,CORAL=0xb65a41;
    private double raise,peek,off,tilt,eye,grin,brag,fishing,reach;
    private double tx,ty,tz,pan,up,drawn;
    Diver(WorkRenderer renderer){super(renderer);}
    @Override void draw(){
        double t=p.beat;
        var a=Workshop.byRole("walrus");
        fishing=a==null?0:pulse(p.now-a.catchAt,1,6,16,30);
        double free=p.idle*(1-fishing);
        raise=free*pulse(t,42,66,163,185);
        peek=free*pulse(t,71,81,91,97);
        off=free*pulse(t,91,101,141,153);
        tilt=free*pulse(t,78,87,98,107);
        eye=free*pulse(t,102,111,135,150);
        grin=p.success+p.approve;
        brag=grin+.63*p.hello;
        reach=free*pulse(t,26,42,185,203);
        double scan=wave(t,-105,83)*eye;
        tx=-8.28+4.92*raise+.39*scan;
        ty=14.97+16.18*raise+p.breath+.41*peek-.64*tilt+p.success+1.4*fishing;
        tz=12.72+4.18*pulse(t,35,48,175,190)*free-6.89*raise;
        pan=76*(1-raise)+scan*5;
        up=4+3.75*(1-raise)-3.4*peek+7.86*tilt-6*eye;
        drawn=3.31*raise;
        feet();canvas();tank();intake();helmet();hands();spyglass();
    }
    private void feet(){
        for(int s=-1;s<=1;s+=2){
            pivot(4.3*s,0,1.42,0,s*4.5,0);
            finish(TWILL);
            plate(0,10.22,3.55,7.36,4.52,12,1,ALGAE);
            plate(0,8.05,8.25,7.14,5.63,6.77,1.18,KHAKI);
            finish(HIDE);
            plate(0,5.06,8.35,6.18,6.4,6.08,1.11,BOOT);
            b(0,6.31,8.34,6.97,1.04,6.84,SEAL);
            plate(0,2.52,10,7.02,3.94,8.96,.97,SEAL);
            finish(METAL);
            plate(0,2.46,12.41,7.13,3.34,4.52,.62,0x76513a);
            b(0,1.22,10.05,7.47,.72,9.9,HOSE);
            b(0,.49,10.04,7.49,.94,9.95,BLACK);
            if(mid){
                for(int i=-2;i<=2;i++)b(i*1.45,.49,15.14,1.04,.71,.3,IRON);
                band(0,6.19,11.98,6.81,BRONZE_TRIM);
                for(int i=-1;i<=1;i++)stud(i*2.15,2.61,14.74,.51);
                b(0,3.88,14.21,5.57,.23,.55,BRASS);
            }
            end();
        }
    }
    private static final int BRONZE_TRIM=0x906031;
    private void band(double x,double y,double z,double w,int color){
        b(x,y,z,w,1.23,.56,color);
        if(mid){b(x,y+.49,z+.32,w-.11,.25,.23,NICKEL);
            for(int i=1;i<=w/3;i++)stud(x-w*.5+3*i-1.42,y,z+.38,.36);}
    }
    private void canvas(){
        finish(TWILL);
        plate(0,15.18,.06,17.42,14.22,13.43,2.13,ALGAE);
        plate(0,15.73,.46,15.62,14.72,14.09,2.22,KHAKI);
        b(0,11.35,7.19,10.97,5.24,2.3,ALGAE);
        for(int s=-1;s<=1;s+=2){
            pivot(8.53*s,19.77+p.breath*.3,-.03,0,0,s*21);
            plate(0,0,0,6.37,7.21,9.84,1.21,KHAKI);
            b(0,2,0,6.74,1.43,9.31,TEAL);
            end();
            bar(7.43*s,21.78,4.7,4.1*s,10.72,8.11,2.01,.92,0x5a321f);
            band(5.2*s,14.93,7.84,3.2,BRASS);
        }
        finish(HIDE);
        b(0,11.48,1.39,17.68,2.46,13.91,0x56352a);
        b(0,11.47,8.51,13.36,2.43,.78,HOSE);
        finish(METAL);
        plate(0,11.42,9.16,4.31,3.28,.84,.48,HELM);
        b(0,11.46,9.62,3.03,2.18,.37,0x52291f);
        b(.61,11.4,9.9,2.36,.41,.42,NICKEL);
        plate(0,16.67,7.69,7.96,7.23,1.27,1.15,SEAL);
        plate(0,16.68,8.47,7.33,6.47,1.11,.96,OXIDE);
        if(mid){
            pin(0,16.84,9.14,2.69,.75,BRASS);
            pin(0,16.84,9.56,2.22,.46,BLACK);
            for(int j=-1;j<=1;j++)b(0,16.86+.92*j,9.93,3.65-abs(j)*.68,.37,.44,BRASS);
            for(int s=-1;s<=1;s+=2)for(int j:new int[]{14,19})stud(3.04*s,j,9.03,.42);
        }
        pivot(0,21.41+p.breath,0,90,0,0);
        pin(0,0,0,10.62,1.42,SEAL);
        pin(0,0,-.96,10.76,.97,HELM);
        pin(0,0,-1.62,9.87,.78,NICKEL);
        end();
    }
    private void tank(){
        finish(METAL);
        for(int s=-1;s<=1;s+=2){
            pivot(4.83*s,15.83,-7.12,-90,0,0);
            pin(0,0,0,3.29,11.88,OXIDE);
            pin(0,0,6.04,2.53,1.94,MIST);
            pin(0,0,7.6,1.33,1.98,BRASS);
            for(int j=-1;j<=1;j+=2)pin(0,0,3.85*j,3.44,1.17,BLACK);
            end();
        }
        if(!mid)return;
        // A copper-wound air hose running from the tank to the collar.
        for(int j=0;j<=9;j++){
            double a=PI*j/9;
            pivot(5.25+7.81*sin(a),23.67+2.35*sin(a),-7.15*cos(a),0,90-20*j,0);
            pin(0,0,0,1.42,2.87,SEAL);pin(0,0,1.17,1.55,.47,BRASS);end();
        }
    }

    // The intake rises above the tank, with a red float that must stay
    // above the waterline. It heaves with the same breath as the shutters.
    private void intake(){
        double breath=.83*p.air+p.talk*.71+.79*fishing;
        finish(METAL);
        bar(-4.83,23.14,-7.12,-9.88,23.21,-7.89,2.38,2.48,HELM);
        bar(-9.45,23.21,-7.9,-13.68,27.34,-7.87,2.33,2.55,HELM);
        b(-9.51,23.28,-7.96,2.94,3.04,3.15,DIVE);
        pivot(-13.27,26.67,-7.92,-3,0,6.12);
        pivot(0,0,0,-90,0,0);
        pin(0,0,5.92,1.34,13.43,SEAL);
        pin(0,0,1.18,1.73,2.91,HELM);
        pin(0,0,4.87,1.54,1.11,HELM);
        pin(0,0,9.45,1.51,1.13,HELM);
        pin(0,0,11.67,1.87,1.72,OXIDE);
        pin(0,0,12.41,2.53,.61,HELM);
        if(mid){
            for(int j=0;j<7;j++)pin(0,0,5.83+.47*j,1.45,.24,BRONZE_TRIM);
            for(int j=0;j<4;j++){b(1.37,1.37,14.61,.39,.39,4.63,BRASS);m.rz(90);}
        }
        pin(0,0,14.42,1.53,3.76,0x572f2c);
        m.glow(true);
        pin(0,0,14.47+breath*.64,1.71,1.69,0xeb582b);
        pin(0,0,14.96+breath*.64,1.76,.42,0xffcf84);
        m.glow(false);
        pin(0,0,16.58,2.63,.65,NICKEL);
        pin(0,0,17.38,2.21,1.01,OXIDE);
        pin(0,0,18.16,1.17,.72,BRASS);
        end();
        if(mid){
            pin(0,1.33,1.44,.81,.54,SEAL);
            stud(0,1.33,1.81,.44);
            bar(1.08,3.62,.08,4.45,2.86,-.76,1.13,1.07,OXIDE);
            bar(4.36,2.86,-.76,7.44,-.91,-.76,.86,.81,NICKEL);
        }
        end();
    }

    private void helmet(){
        double a=p.air,chuckle=brag*.72;
        double scan=wave(p.beat,-105,83)*eye;
        double gaze=-p.gaze*.29+p.protest*7.1+scan*3.47+fishing*7;
        pivot(0,29.3+p.breath*1.12+.31*p.approve+.41*p.success,-.09,
            p.nod*6.38-p.hello*3.2+p.inspect*5.33+tilt*7.44+fishing*9.15-eye*2,
            gaze,p.inspect*5.96+tilt*6.3+.44*a-1.6*p.hello);
        // Port flanges open like gills through the brass casing.
        finish(METAL);
        plate(0,.37,-.44,18.55,15.77,14.01,2.1,HELM);
        plate(0,.55,-1.62,19.5,13.3,12.79,1.8,DIVE);
        plate(0,.62,3.83,18.71,13.78,5.62,1.71,NICKEL);
        plate(0,.61,4.14,17.82,13.32,5.47,1.59,SEAL);
        for(int s=-1;s<=1;s+=2){
            pivot(9.46*s,.6,-1.44,0,90*s,0);
            pin(0,0,0,5.49,2.91,BRONZE_TRIM);
            pin(0,0,1.25,4.74,1.59,HELM);
            pin(0,0,2.07,3.85,.57,SEAL);
            if(mid){
                for(int i=-1;i<=1;i++){
                    double open=18+a*9+p.talk*26+fishing*21+abs(p.protest)*15;
                    pivot(0,1.85*i,2.57,-open,0,0);
                    b(0,0,0,6.6-abs(i)*1.53,1.82,.64,GILL);
                    b(0,-.52,.48,6.36-abs(i)*1.3,.52,.62,CORAL);
                    end();
                }
                for(int i=0;i<6;i++){stud(0,4.29,2.12,.34);m.rz(60);}
            }
            end();
            b(8.42*s,1.8,6.97,.63,6.45,.42,HELM);
            stud(8.31*s,4.41,7.23,.34);stud(8.3*s,-.62,7.23,.34);
        }
        finish(FUR);
        plate(0,.88,6.42,15.68,12.31,1.84,1.86,RUSSET);
        plate(0,-.43,6.9,14.23,9.23,1.67,1.22,SNUFF);
        plate(0,-3.47-1.33*p.talk,8.35,7.4,4.37,3.74,1.08,JAW);
        plate(0,-2.67-.72*p.talk,9.67,5.63,.43+1.92*p.talk,.97,.22,INK);
        if(mid)b(0,-3.21-1.61*p.talk,9.98,3.27,.45,.47,0xae5a4c);
        for(int s=-1;s<=1;s+=2){
            double x=3.46*s,y=1.98+.23*chuckle;
            double lid=max(p.blink,s==1?.92*raise:.62*peek);
            finish(PLAIN);
            plate(x,y,7.81,3.54,3.08,.66,.55,BROW);
            plate(x,y-.07,8.11,2.94,2.48,.46,.39,SILK);
            b(x-.34*s-.038*p.gaze+.27*scan,y-.12-.45*fishing,8.39,1.48,1.85,.34,0x263640);
            if(mid)b(x-.71*s-.038*p.gaze+.27*scan,y+.24-.45*fishing,8.61,.52,.51,.15,PEARL);
            finish(FUR);
            b(x,y+1.08-1.21*lid,8.74,3.23,.68+2.42*lid,.28,BROW);
            b(x,y-1.26+.2*chuckle,8.7,3.1,.56+.42*chuckle,.35,SNUFF);
            pivot(x,3.36+.44*peek*s+.83*p.inspect*s+.33*p.hello-.23*tilt*s+.19*a,8.63,0,0,
                s*(-5+16*abs(p.protest)-8*brag-17*peek)+p.inspect*13);
            plate(0,0,0,4.47,1.54,1.38,.36,JAW);
            b(-.53*s,.59,.56,2.91,.54,.56,SAND);end();
            // Tusks curve away from the whiskers, anchored in the upper jaw.
            finish(PLAIN);
            pivot(s*4.44,-1.74+.12*a,9.55,-6,0,7*s);
            plate(0,-1.31,0,2.46,3.36,2.4,.34,BALEEN);
            plate(0,-4.13,.37,1.99,2.92,1.93,.36,SALT);
            b(-.22*s,-6.23,.46,1.46,1.79,1.37,SILK);
            b(-.53*s,-7.42,.51,.82,.87,.82,PEARL);
            b(0,-2.98,1.08,.97,4.25,.25,SILK);
            end();
            finish(FUR);
            pivot(2.84*s,-.91+.18*a+.53*p.talk+.2*chuckle,9.69,
                -6+8*grin,7*s,-s*(8+3*a+9*p.talk-9*grin));
            plate(0,0,0,6.33,3.92,3.41,.7,SAND);
            plate(.64*s,-.8,1.26,6.42,2.92,1.65,.63,0xc3894e);
            if(mid)for(int i=0;i<7;i++){
                double dx=(i-2.55)*.85;
                pivot(dx*s,-.28-.13*(i%3),2.13+(i%2)*.14,-4,0,s*(6.55*i-6));
                double length=1.44+(i%3)*.51+.17*i;
                b(0,-length*.49,0,.68,length,.62,i%2==0?BALEEN:0xedbf72);
                b(0,-length,.06,.47,.74,.47,SALT);
                end();
            }
            end();
        }
        finish(HIDE);
        plate(0,.21,10.87,4.49,2.58,2.64,.63,0x513231);
        for(int s=-1;s<=1;s+=2)b(.99*s,.07,12.22,.84,.89,.28,INK);
        b(-.64,.94,12.15,1.24,.34,.34,0x986853);
        finish(WOOL);
        plate(0,7.61,-.17,17.18,5.19,14.16,1.38,NAVY);
        plate(0,6.52,.31,19.89,2.97,15.87,.78,MARINE);
        plate(-.87,10.03,-.83,13.67,2.17,10.03,.86,MARINE);
        b(0,5.72,8.36,18.39,.4,.43,MIST);
        if(mid)for(int j=-7;j<=7;j++)b(j*1.14,6.88,8.32,.42,1.86,.52,0x345268);
        if(mid){
            finish(METAL);
            pin(3.47,7.33,8.78,2,.56,HELM);pin(3.47,7.33,9.11,1.53,.39,SEAL);
            b(3.47,7.34,9.46,.36,2.47,.31,LIGHT);b(3.47,7.9,9.44,1.48,.41,.42,LIGHT);
            b(3.47,6.57,9.48,1.64,.37,.45,LIGHT);
            for(int s=-1;s<=1;s+=2)b(3.47+.93*s,6.79,9.53,.36,.78,.38,LIGHT);
        }
        end();
    }
    private void hands(){
        // Elbows have leeway. The gloves stay on the glass even while the old
        // sailor tries to look through the opaque leather lens cover.
        double pitch=toRadians(up),yaw=toRadians(pan);
        double cs=cos(pitch),sn=sin(pitch),cy=cos(yaw),sy=sin(yaw);
        for(int s=-1;s<=1;s+=2){
            double x=s<0?-.47:1.55+off*7.31;
            double y=s<0?-1.53:-1.97-off*5.73;
            double z=s<0?2.16+1.6*raise:8.02+drawn+1.27*off;
            double hx=tx+cy*x+sy*(cs*z+sn*y);
            double hy=ty+cs*y-sn*z;
            double hz=tz-sy*x+cy*(cs*z+sn*y);
            double ex=s*(12.67+.94*reach+.28*p.air+1.51*fishing);
            double ey=14.16+6.84*raise+.67*off+fishing*1.61;
            double ez=5.28+3.46*raise+1.5*reach+1.2*fishing;
            finish(TWILL);
            double len=along(8.67*s,19.74+p.breath,1.42,ex,ey,ez);
            b(0,len*.42,0,6.1,len+1.94,6.23,KHAKI);
            b(0,len*.92,0,6.48,2.4,6.43,ALGAE);
            end();
            plate(ex,ey,ez,6.3,6.05,6.17,1.15,TEAL);
            len=along(ex,ey,ez,hx,hy,hz);
            b(0,len*.43,0,5.25,len*.89,5.6,KHAKI);
            pivot(0,0,0,-90,0,0);
            finish(METAL);
            pin(0,0,len-.89,2.67,1.48,BRASS);
            pin(0,0,len-2.27,3.38,1.81,OXIDE);
            pin(0,0,len-3.13,3.41,.63,HELM);
            end();end();
            pivot(hx,hy,hz,up,pan,0);
            finish(HIDE);
            plate(0,-.58,0,4.36,3.88,4.6,.81,BOOT);
            b(s*1.42,1.39,0,1.64,2.63,3.12,SEAL);
            plate(-s*1.59,1.28,-.48,1.72,2.41,1.84,.49,0x76513a);
            if(mid)for(int j=-1;j<=1;j++){
                b(1.43*s,2.25,j*1.23,1.75,1.04,1.07,0x624434);
                b(1.47*s,.71,j*1.23,1.98,.51,1.04,0x876846);
            }
            end();
        }
    }
    private void spyglass(){
        pivot(tx,ty,tz,up,pan,0);
        finish(METAL);
        double tip=8.77+drawn;
        pin(0,0,.24,1.68,1.23,SEAL);pin(0,0,.93,1.49,.72,BRASS);
        pin(0,0,2.56,1.28,3.45,DIVE);
        pin(0,0,4.64+drawn*.38,1.45,3.87+drawn*.89,HELM);
        pin(0,0,4.02,1.63,.69,NICKEL);
        pin(0,0,tip-1.6,1.76,3.27,OXIDE);
        pin(0,0,tip-2.92,1.86,.63,BRASS);
        pin(0,0,tip-.47,2.07,1.11,HELM);
        pin(0,0,tip+.11,1.72,.44,NICKEL);
        pin(0,0,tip+.36,1.34,.4,MARINE);
        if(mid){
            pin(0,0,tip+.51,1.08,.27,BRINE);
            b(-.53,.39,tip+.73,.61,.41,.19,SILK);
        }
        pivot(7.31*off,-5.73*off,tip+1.32+off*1.27,off*13,off*9,off*16);
        finish(HIDE);
        pin(0,0,0,2.44,1.52,0x4a2d24);
        pin(0,0,.74,2.2,.26,BRASS);pin(0,0,.92,1.84,.29,HOSE);
        m.move(0,0,.51);
        if(mid){
            b(0,-.03,.72,.44,2.47,.24,LIGHT);
            b(0,.71,.74,1.72,.43,.22,LIGHT);
            b(0,-.84,.76,1.97,.45,.19,LIGHT);
            for(int s=-1;s<=1;s+=2)b(1.1*s,-.55,.76,.44,.73,.23,NICKEL);
        }
        end();end();
    }
}
