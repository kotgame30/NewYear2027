package fw.market.client;

import static fw.market.client.Workshop.pulse;
import static java.lang.Math.*;

/** A bath attendant with an engineer's opinion of the weather. First he takes
 * the ambient reading. He then palms the bulb, checks it again and nods. */
final class Stoker extends Carving {
    private static final int IVORY=0xf5eee0,SNOW=0xe6e5e1,SHADOW=0xb2c3d2,ICE=0x9caabf,
        BLUE=0x65819a,MUZZLE=0x869cb2,NOSE=0x374a62,PALM=0x7991ad,BEARD=0xd6dade,
        JERSEY=0x273b4d,DENIM=0x35586b,RIB=0x597c83,PIPING=0x89b0ad,
        FELL=0x975032,LEATHER=0x653625,SOLE=0x312831,OLIVE=0x65703c,LEAF=0x87964e,
        VALVE=0xc35126,GLASS=0x1e4957,SPARK=0x79c6be,HOT=0xd93220;
    private double lift,cover,heat,check,proud,turn,tx,ty,tz;
    Stoker(WorkRenderer renderer){super(renderer);}
    @Override void draw(){
        double t=p.beat;
        lift=p.idle*pulse(t,44,63,149,169);
        cover=p.idle*pulse(t,72,86,111,125);
        heat=p.idle*pulse(t,86,109,155,183);
        check=p.idle*pulse(t,112,130,148,162);
        proud=p.idle*pulse(t,132,138,140,148);
        turn=(1-lift)*wave(p.now,0,124);
        tx=5.65-1.42*lift;ty=15.15+3.33*lift+2.26*check+1.7*p.inspect+p.success+p.breath;
        tz=12.1+1.45*lift;
        boots();
        pivot(0,0,0,0,.81*turn,0);
        coat();brush();head();thermometer();gloves();
        end();
    }
    private void boots(){
        for(int s=-1;s<=1;s+=2){
            pivot(5.63*s,0,s<0?-.65:1.67,0,s<0?-13:3.64,0);
            finish(TWILL);
            plate(0,10.78,4.0,7.44,5.64,13,1.1,JERSEY);
            finish(HIDE);
            plate(0,5.3,8.0,6.25,8,6,.68,LEATHER);
            plate(0,2.38,9,7.1,3.8,8.73,.71,FELL);
            b(0,.54,9.3,7.6,1.06,9.3,SOLE);
            b(0,6.0,8.0,6.6,1.27,6.44,SOLE);
            if(mid){
                b(0,2.13,13.47,6.04,1.64,.35,SOLE);
                for(int i=0;i<4;i++)b(-2.51+1.67*i,.76,14.01,.71,.64,.26,BLACK);
                b(1.3*s,5.9,11.38,1.81,1.51,.39,BRASS);b(1.32*s,5.99,11.6,1.15,.85,.15,LEATHER);
                finish(WOOL);b(0,8.02,8.32,6.54,1.75,6.54,BEARD);
                b(0,8.95,8.32,6.81,.59,6.18,IVORY);
            }
            end();
        }
    }
    private void coat(){
        finish(TWILL);
        plate(0,16.3,-.03,18.55,16.64,13.26,1.95,JERSEY);
        plate(0,18.34+p.breath,.03,20.1,12.32,12.31,1.7,DENIM);
        plate(0,16.74,.44,16.32,12.96,14.36,1.33,DENIM);
        finish(HIDE);
        plate(.07,16.78,7.52,13.67,9.33,.81,.76,LEATHER);
        plate(.07,17.1,8.1,12.83,8.86,.45,1.3,FELL);
        b(.07,12.62,8.1,13.32,1.68,.78,LEATHER);
        if(mid){
            seam(-5.61,13.09,8.51,.79,0,15,0xc38953);
            for(int s=-1;s<=1;s+=2){
                bar(s*7.33,24,3,s*4.8,19.5,8.37,1.87,.64,LEATHER);
                stud(s*4.89,19.4,8.57,.61);
            }
            finish(METAL);
            plate(.12,15.46,8.53,4.15,3.51,.36,.33,IRON);
            b(.12,15.46,8.79,3.71,3.12,.19,BRASS);
            for(int i=-1;i<=1;i++)b(i*.91,15.45,8.92,.38,1.82-.29*abs(i),.17,LEATHER);
        }
        finish(WOOL);
        plate(0,23.2+p.breath,.04,19.5,5.46,14.78,1.07,JERSEY);
        plate(0,24.5+p.breath,.02,20.54,3.27,15,.95,RIB);
        if(mid)for(int j=0;j<20;j++)b(j-.95*10,23.63+p.breath,7.52,.46,2.06,.54,0x446876);
        pivot(-6.43,21+p.breath,7.7,1,-17,-10);
        b(0,-2.36,0,4.26,8.15,1.25,DENIM);
        b(0,-5.24,.02,4.36,.63,1.31,PIPING);
        if(mid)for(int i=-2;i<=2;i++)b(i*.91,-6.8,.07,.63,1.7+cos(i*6.57),.88,RIB);
        end();
        finish(FUR);
        for(int s=-1;s<=1;s+=2){
            pivot(s*9.53,23.28+p.breath,0,0,0,s*24);
            plate(0,0,0,7.55,8.48,10.52,1.55,SHADOW);
            plate(s*.1,1.05,.12,8.39,6.84,10.54,1.57,SNOW);
            for(int j=0;j<3;j++)tuft(s*(3.14+j*.26),1.96-j*.69,j*2.88-3.23,
                2.55,5.21+j*.53,s*(10+j*5),j==1?BEARD:SNOW);
            if(mid)for(int i=0;i<4;i++)tuft(s*(i-1.6)*1.69,.06-(i%3)*.65,5.02,1.93,4.2,s*(i*7-4),i==0?SHADOW:BEARD);
            end();
        }
    }
    private void tuft(double x,double y,double z,double w,double h,double ang,int c){
        pivot(x,y,z,-6,0,ang);
        m.move(0,0,.027*Math.abs(x));
        b(0,-h*.26,0,w,h*.57,1.31,c);
        b(0,-h*.721,.03,w*.64,h*.487,1.17,c);
        if(close)b(-w*.24,-h*.392,.69,.171,h*.55,.107,c==SNOW?IVORY:SHADOW);
        end();
    }
    private void brush(){
        // Birch whisk tucked under the leather loop on his left hip.
        pivot(-9.74,11.6,4.38,-6,-12,-44+2.55*p.air);
        finish(WOOD);
        b(0,0,0,1.14,8.01,1.1,COPPER);
        b(0,.76,0,2.03,2,2.06,SOLE);
        if(mid)b(0,1,1.04,2.29,.53,.45,BRASS);
        for(int j=-2;j<=2;j++){
            pivot(0,-1.7,0,-6+(j&1)*15,0,j*15);
            bar(0,0,0,0,-5.1,0,.44,.51,0x744622);
            finish(PLAIN);
            plate(0,-5.23,(j&1)*.86,2.01,4.02,2.23,.52,j%2==0?LEAF:OLIVE);
            if(close)b(.4,-5.45,1.18+(j&1)*.86,.48,2.06,.18,0xa0ae62);
            end();
        }
        end();
    }
    private void head(){
        double angle=1.5+3*p.nod+5.4*proud+12*lift-8.6*check+1.32*turn+3*p.inspect;
        pivot(0,30.42+p.breath*1.8-1.6*proud-.57*p.nod,.42+.45*lift,angle,
            -p.gaze+5*turn+9.6*lift+8*p.protest,-2*turn-3.42*p.inspect+4.5*check);
        finish(FUR);
        plate(0,.21,-.07,15.57,14.4,11.02,2.1,BEARD);
        plate(0,1.3,-1.45,16.33,10.06,9.3,1.45,SNOW);
        for(int s=-1;s<=1;s+=2){
            pivot(7.6*s,.26,.81,4,0,s*21);
            plate(.29*s,0,0,2.8,4.2,2.01,.79,SHADOW);
            plate(.43*s,.18,1.09,1.81,2.51,.3,.43,0x927c80);
            if(s==-1){
                pin(.73*s,-1.76,1.15,.85,.39,BRASS);
                pin(.73*s,-1.76,1.39,.51,.18,COPPER);
            }
            end();
            for(int j=0;j<3;j++)
                tuft(s*(5.68+j*.8),2.71-j*.46,4.14-j*1.68,3.8,7.23-(j&1),s*(22-j*7),j==0?IVORY:j==1?SHADOW:BEARD);
        }
        finish(HIDE);
        plate(0,.37,4.85,12.72,7.66,2.49,1.03,BLUE);
        plate(0,-1.48,5.94,10.92,4.97,1.94,.96,MUZZLE);
        plate(0,-2.62,6.85,7.91,1.48+p.talk,.83,.39,INK);
        double smile=max(pulse(p.beat,123,136,157,167)*p.idle,p.success);
        if(smile>.03)for(int s=-1;s<=1;s+=2){
            pivot(3.55*s,-2.27+.35*smile,7.46,0,0,s*33*smile);
            b(.41*s,0,0,1.17,.48*smile,.58,NOSE);
            end();
        }
        double jaw=-3.27-p.talk*1.63;
        plate(0,jaw+.12,6.93,6.78,1.22,1.43,.34,NOSE);
        if(p.talk>.25)b(0,jaw+.62,7.39,3.49,.62,.47,0x9d5351);
        for(int s=-1;s<=1;s+=2){
            pivot(s*2.85,jaw+1.23,7.88,0,0,s*-11);
            plate(0,0,0,1.14,1.8,.98,.28,PEARL);
            b(.08*s,1.02,0,.62,.69,.74,IVORY);
            end();
            b(s*1.46,-2.04,7.26,1.03,.59,.56,SNOW);
        }
        finish(FUR);
        plate(0,jaw-.91,6.19,9.04,2.67,2.36,.63,SHADOW);
        for(int i=-3;i<=3;i++)
            tuft(i*1.46,jaw-.24+abs(i)*.27,7.04-abs(i)*.14,2,2.4+.67*(3-abs(i)),i*-4,
                i%2==0?SNOW:BEARD);
        for(int s=-1;s<=1;s+=2){
            pivot(4.44*s,-.93,6.41,0,s*11,-17*s);
            plate(0,0,0,4.92,1.83,1.93,.48,SNOW);
            if(mid)for(int j=0;j<=2;j++)tuft(s*(j*.98-.29),-.36,.49,1.5,2.81+.68*j,s*43,j==1?SHADOW:IVORY);
            end();
        }
        finish(HIDE);
        plate(0,-.18,7.08,4.41,2.03,2.59,.48,NOSE);
        b(0,.4,8.4,2.11,.41,.13,BLUE);
        for(int s=-1;s<=1;s+=2){
            b(s*1.13,-.55,8.46,.92,.6,.18,INK);
            eye(s);
        }
        cap();
        end();
    }
    private void eye(int s){
        double x=s*2.52,y=1.48;
        // The translucent inner lid sweeps sideways, the outer one drops.
        double second=max(pulse((p.now+19)%177,0,2,3,7),
            min(1.,proud+.64*pulse(p.beat,116,117,118,123)*p.idle));
        double blink=max(p.blink,proud*.81);
        finish(HIDE);
        plate(x,y,6.26,3.84,2.31,.66,.42,NOSE);
        b(x,y,6.67,3.33,1.61,.39,PEARL);
        double iris=x-.26*s+.46*lift-.031*p.gaze+.18*turn,v=y-.31*lift+.19*check;
        b(iris,v,6.918,1.56,1.55,.29,GLASS);
        b(iris,v-.02,7.1,1.13,1.37,.19,BLACK);
        if(close)b(iris-.34,v+.39,7.239,.44,.41,.09,IVORY);
        if(second>.002)b(x-s*(1-second)*1.71,y,7.31,3.44*second,1.82,.15,0x8cb5be);
        b(x,y+.91-.85*blink,7.5,3.8,.44+1.71*blink,.25,BLUE);
        b(x,y-.96,7.16,3.35,.32,.44,NOSE);
        finish(FUR);
        pivot(s*3.03,2.82+p.hello*.55+p.inspect*(s==1?.72:-.2)+.18*p.success-.27*blink,
              6.46,0,0,s*(6.5+6*p.protest-7*p.success));
        plate(0,0,.48,5.38,1.15,1.65,.3,IVORY);
        b(s*1.48,.67,.67,1.16,.52,.84,SNOW);
        end();
    }
    private void cap(){
        // A pressed felt bell. Each tier leans farther out than the last,
        // with a split birch sprig pinned beneath the old goggles strap.
        pivot(0,5.9,-.64,4,0,-4.2);
        finish(WOOL);
        plate(0,-.32,-.21,19.02,1.05,14.01,.36,0x444732);
        plate(0,.15,-.17,20.79,1.32,14.33,.49,0x7d854a);
        plate(-.19,1.35,-.28,17.21,2.51,13.43,.67,OLIVE);
        plate(-.61,2.61,-.48,14.15,1.82,11.86,.52,0x7d854a);
        plate(-1.38,4,-.79,11.03,1.84,10.36,.71,OLIVE);
        plate(-1.91,5.53,-1.16,8.52,1.79,8.8,.59,0x7d854a);
        plate(-2.87,6.99,-1.81,5.77,1.56,6.11,.41,OLIVE);
        plate(-3.64,8.24,-2.16,3.54,1.31,4.19,.47,0x82854c);
        pivot(-4.81,8.75,-1.88,0,-4,24);
        b(-.76,1.11,0,2.14,2.77,1.13,LEATHER);
        b(-.76,2.17,0,2.59,.48,1.22,FELL);
        if(mid)b(-.76,1.03,.62,.91,1.18,.16,0x363322);
        end();
        if(mid){
            seam(-9.4,.29,7.05,.94,0,21,0xcac46a);
            bar(-3.75,8.12,.11,-.73,2.11,5.71,.32,.38,0x485431);
            for(int j=0;j<4;j++)b(-3.54+j*.78,7.13-j*1.41,1.29+j*1.51,.51,.28,1.16,0xb7af64);
        }
        pivot(6.72,.47,3.96,-13,11,-36+1.93*p.air);
        finish(WOOD);
        b(0,3.2,0,.47,7.84,.46,LEATHER);
        for(int i=0;i<5;i++){
            int side=(i&1)*2-1;
            pivot(0,1.33+i*.96,.14,3,-7,side*46);
            finish(WOOL);
            plate(.07,1.4,0,1.84,3.53,.61,.55,(i&1)==0?LEAF:OLIVE);
            if(mid)b(0,1.13,.37,.22,2.54,.21,0xb8bb61);
            end();
        }
        end();
        finish(HIDE);
        b(0,.64,-.09,17.47,1.04,13.74,LEATHER);
        finish(METAL);
        pivot(0,-.45,7.23,0,0,-4);
        b(0,0,.03,4.63,.65,.36,COPPER);
        for(int s=-1;s<=1;s+=2){
            double x=2.25*s;
            pin(x,0,0,1.91,1.25,BLACK);pin(x,0,.64,1.71,.43,BRASS);
            pin(x,0,.91,1.29,.21,GLASS);
            b(x-.33,.41,1.08,1.2,.26,.18,SPARK);
            b(x-.54,.08,1.1,.38,.48,.17,PEARL);
            b(x+1.83*s,0,.1,.76,1.25,.78,BRASS);
        }
        end();
        end();
    }
    private void thermometer(){
        pivot(tx,ty,tz,4,-9*lift,-10+6*lift-3.6*check);
        finish(METAL);
        plate(0,3.54,0,2.77,11.63,.93,.67,LEATHER);
        plate(0,3.54,.46,2.53,11.38,.49,.59,BRASS);
        plate(0,3.49,.78,2.17,10.3,.22,.33,PEARL);
        pin(0,8.42,.84,.42,.3,BLACK);
        b(-.09,3.06,1.02,.68,8.33,.26,0x82989b);
        if(close)for(int i=0;i<11;i++)b(.65,.02+i*.65,1.09,i%2==0?.62:.32,.17,.22,SOLE);
        double h=2.24+.16*p.air+5.23*heat;
        b(-.09,-1.15+h*.5,1.25,.36,h,.3,HOT);
        pin(-.09,-.94,1.29,.71,.43,HOT);
        b(-.41,2.24,1.38,.11,6.42,.12,SNOW);
        pin(-.28,-.73,1.56,.16,.12,PEARL);
        end();
    }
    private void gloves(){
        double bx=blend(-8.12,tx-1.7,cover),by=blend(14.36+.7*lift+p.hello+p.breath,ty-1.05,cover);
        double bz=blend(11.4,tz+1.09,cover);
        arm(-1,bx,by,bz,cover);
        arm(1,tx+2,ty+.48,tz-.57,lift);
        // Fingers on the stem stay to the right of the scale.
        pivot(tx+2.21,ty+.45,tz-.57,-6,0,-13+11*lift);
        glove(1,false);
        end();
        pivot(bx,by,bz,7-21*cover,-7*cover,13-21*cover);
        glove(-1,true);
        end();
    }
    private void arm(int s,double x,double y,double z,double lift){
        double r=cover*(s<0?1:0);
        double ex=s*(12.67-4.9*r-lift),ey=14.07+lift*.71+check*.77+p.breath,ez=3.82+3.1*lift+2.2*r;
        finish(FUR);
        double upper=along(s*9.21,22.64+p.breath,0,ex,ey,ez);
        plate(0,upper*.49,0,6.84,upper+1.01,6.69,1.42,SHADOW);
        plate(0,upper*.4,0,6.99,upper,6.79,1.55,SNOW);
        if(mid)for(int j=0;j<4;j++){
            b(.12,upper*.61,3.32,2.61,upper*.62,1.25,j%2==0?IVORY:BEARD);
            m.ry(90);
        }
        end();
        plate(ex,ey,ez,6.53,6.31,6.3,1.21,BEARD);
        double lower=along(ex,ey,ez,x,y,z);
        plate(0,lower*.39,0,5.63,lower*.81+.53,5.46,1.33,SNOW);
        finish(HIDE);
        b(0,lower-2.52,0,5.73,3.03,5.78,LEATHER);
        b(0,lower-3.68,0,5.83,.56,5.82,FELL);
        if(mid)b(0,lower-1.81,0,6.16,.46,6.03,BRASS);
        end();
    }
    private void glove(int s,boolean palm){
        finish(HIDE);
        plate(s*.68,0,0,4.12,4.53,3.28,.88,BLUE);
        for(int i=-1;i<2;i++){
            double len=palm?2.49+.64*cover-.33*abs(i):1.81;
            double x=s*(.76-len*.5),z=palm?1.38+.44*cover:1.75;
            plate(x,1.13*i,z,len,1.1,1.59,.23,i==1?MUZZLE:PALM);
            if(mid)b(x-s*(len*.5-.34),1.13*i,z+.81,.53,.73,.11,ICE);
        }
        pivot(-1.09*s,1.66,.25,0,0,-25*s);
        plate(0,0,0,2.43,1.44,1.57,.48,MUZZLE);
        end();
    }
}
