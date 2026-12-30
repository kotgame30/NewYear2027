package fw.market.client;

import static fw.market.client.Workshop.pulse;
import static java.lang.Math.*;

/** The ledger clerk has one very precise set of scales. The object in the
 * long pincers is always his blank tag, never the buyer's inventory. */
final class Dispatch extends Carving {
    private static final int MOSS=0x789040,LIME=0xabc046,DRAB=0x435633,CHIN=0xb3bf67,
        BEARD=0x637332,ASH=0xd5cf8b,LICHEN=0x92ac45,DUSK=0x364622,TEA=0xbca457,
        ROSE=0xa6382d,PORT=0x632431,OX=0x832635,PLUM=0x552d43,HONEY=0xe99134,
        SHOE=0x533733,MOCHA=0x7d432b,SADDLE=0x9a5d36,HEM=0xe6cc9a,UPPER=0x28645b,
        BAG=0xce9052,WRAP=0xb2763d,STRING=0xf5c777,SEAL=0xae2e20,JADE=0x18484a;
    Dispatch(WorkRenderer renderer){super(renderer);}
    private double read,question,check,take,over,high,release,pan,tagX,tagY,tagZ,tagPitch;
    private double packing,fold,tie,stamp,slide,boxH,smile,packetAge;
    @Override void draw(){
        var a=Workshop.byRole("grinch");
        double t=p.beat;
        packetAge=a==null?1e5:p.now-a.packAt;
        packing=pulse(packetAge,0,9,47,63);
        fold=pulse(packetAge,0,8,12,22);
        tie=pulse(packetAge,12,23,31,37);
        stamp=pulse(packetAge,24,33,37,43);
        slide=pulse(packetAge,29,39,48,67);
        boxH=.91*fold-.34*tie+.26*stamp;
        // The clerk finishes transferring a tag even if someone speaks.
        double free=1-packing;
        check=free*pulse(t,32,49,184,199);
        take=free*pulse(t,43,56,168,181);
        over=free*pulse(t,53,82,149,176);
        high=free*(pulse(t,43,60,67,86)+pulse(t,143,156,166,183));
        release=free*pulse(t,87,101,132,143);
        double impact=max(0,t-86);
        pan=free*pulse(t,82,88,142,148)*(.74+.24*cos(1.34*impact)*exp(-.19*impact));
        read=free*pulse(t,95,113,128,148);
        question=max(.83*read,p.inspect);
        smile=.41*p.hello+.72*p.approve+.92*p.success;
        tagX=blend(6.7,-9.6,over);
        tagY=26.10+over*.97-pan+high*6.37+boxH+.4*slide;
        tagZ=13.38+over*.15+high*2.7+slide*3.1;
        tagPitch=-82+37*high+9*over;
        if(!p.cropped)carriage();
        uniform();
        face();
        counter();
        scales();
        consignment();
        hands();
    }
    private void carriage(){
        // Retain his old wheeled stall and the two lanterns at its corners.
        finish(WOOD);
        b(0,8,0,36,2.1,26,SHOE);
        b(0,11,-11,35,7,2.3,SADDLE);
        b(0,9.3,1,39,1.3,24,SADDLE);
        for(int s=-1;s<=1;s+=2){
            for(int d=-1;d<=1;d+=2){
                pivot(s*18.75,7.23,7.44*d,0,s*90,0);
                finish(WOOD);
                if(mid){
                    for(int i=0;i<12;i++){
                        b(0,6.53,0,3.55,1.2,2.8,SADDLE);
                        b(0,7.13,0,3.94,.39,3,IRON);
                        if(i%2==0)b(0,3.1,0,.92,6.2,1.05,MOCHA);
                        m.rz(30);
                    }
                }else m.cyl(0,0,0,7.3,2,8,MOCHA);
                pin(0,0,.23,2,3.2,IRON);pin(0,0,1.99,1.2,.65,BRASS);
                end();
            }
            finish(WOOD);b(17.2*s,14,0,2.21,9,26.5,MOCHA);
            b(19.3*s,32.2,-11,2.34,48,2.83,MOCHA);
            b(19.4*s,51.4,2,2.7,3,32,SADDLE);
            bar(s*19.4,36,-10,s*19.4,51,5,1.8,2,MOCHA);
            if(mid){
                b(19.4*s,25,-10,2.72,2.31,3.14,IRON);
                b(19.4*s,26.3,-10,2.88,.5,3.3,BRASS);
            }
            finish(METAL);
            pivot(18.9*s,43.6,15,0,0,1.9*wave(p.now,s*8,93));
            b(0,4.32,0,.45,4.52,.46,BLACK);
            plate(0,2.7,0,4.73,1.6,4.72,.44,IRON);
            b(0,-2.61,0,4.34,1,4.34,IRON);
            m.glow(true);b(0,0,0,3.47,4.67,3.53,0xffcb65);
            b(0,.15,1.8,2.27,3.66,.08,0xffeda4);m.glow(false);
            if(mid)for(int j:new int[]{-1,1}){
                b(1.77*j,0,1.83,.38,4.44,.38,BRASS);
                b(1.77*j,0,-1.83,.38,4.44,.38,BRASS);
            }
            end();
        }
        finish(WOOD);
        b(0,52.7,1,44,2.09,33.6,SHOE);
        for(int i=0;i<4;i++){
            int y=54+i*2;
            for(int s=-1;s<=1;s+=2){
                b((19-i*5.4)*s,y,1,6.92,2.42,34.2,i%2==0?UPPER:JADE);
                b((19-i*5.4)*s,y-.7,18.42,6.96,2.64,.8,MOCHA);
                if(mid)b((19-i*5.4)*s,y+1.49,2.5,6.32,.82,32.1,0xd1dde1);
            }
        }
        b(0,61.1,1,6,2.34,35.67,UPPER);
        b(0,62.2,1.3,6.7,1.36,35.91,0xf3efe0);
        finish(METAL);
        for(int s=-1;s<=1;s+=2)bar(0,60.9,19,21*s,53.35,19,1,1,LIGHT);
        finish(TWILL);
        for(int i=-3;i<=3;i++){
            plate(i*6,51.82,18.5,6.03,3.37,.99,.66,i%2==0?OX:HEM);
            b(i*6,50.57,19.1,4,.46,.59,BRASS);
        }
    }
    private void uniform(){
        pivot(-.79*read,0,0,0,-3*read,1.14*p.protest);
        finish(HIDE);
        for(int s=-1;s<=1;s+=2){
            b(6*s,13,-1,8.4,9,9,SHOE);
            plate(6*s,11.5,4.1,8.25,4,8.54,.9,IRON);
            b(6*s,13.63,6.8,5.6,1,1.9,BRASS);
        }
        pivot(0,22.58+p.breath,-1.54,4*read+p.nod,0,0);
        finish(TWILL);
        plate(0,2,-1,26.22,19.44,15.04,3,PORT);
        plate(0,3.21,2.31,23.42,18.62,13.3,2.63,OX);
        plate(0,4.6,5.27,16.75,15.6,8.5,1.8,PLUM);
        for(int s=-1;s<=1;s+=2){
            pivot(9.23*s,4.1,7.04,0,0,-8*s);
            plate(0,0,0,5.92,16,5.88,1.17,ROSE);
            finish(WOOL);
            for(int i=-2;i<=2;i++)plate(-2.39*s,i*2.88,3.15,2.8,3.3,2.57,.61,i%2==0?HEM:PAPER);
            end();finish(TWILL);
        }
        finish(HIDE);
        for(int i=1;i<=3;i++){
            b(.26,2.81*i,9.66,1.79,1.77,.57,SHOE);stud(.26,2.81*i,10.03,.62);
        }
        b(0,-2.5,8,24.5,3.7,3.9,MOCHA);
        b(0,-2.5,10.1,6.53,4.75,.69,BRASS);
        b(0,-2.5,10.54,4.1,2.68,.22,SHOE);
        b(-1.6,-2.5,10.75,2.77,.59,.22,LIGHT);
        pivot(2.64,4.27,10.58,1,0,-37);
        b(0,0,0,2.89,20.36,1.16,SHOE);
        b(.24,0,.59,1.87,19,.15,MOCHA);
        seam(-1,6.6,.69,0,-1.2,14,HEM);
        addBuckle();end();
        finish(WOOL);
        plate(0,10.26,1.69,23.89,3.8,12,.87,0x522138);
        plate(0,11.17,1.35,22.94,3.86,12.18,.89,OX);
        if(close)for(int i=-5;i<=5;i++)b(i*1.72,11.27,7.77,.52,2.98,.32,ROSE);
        end();end();
    }
    private void addBuckle(){
        b(0,2,.75,4.23,3.2,.54,LIGHT);b(0,2,1.09,2.85,1.85,.29,SADDLE);
        b(.12,2,1.33,.46,2.64,.24,LIGHT);
    }
    private void face(){
        double examine=read*1.6+p.inspect*.55;
        double lean=1.6*read+.6*p.hello+.39*p.nod;
        pivot(-1.78*read,36.15+p.breath*1.68-.59*p.nod-.41*examine,2.44+lean,
            1.65+p.gaze*.027+13.5*read+5.33*check+2.01*p.nod+.39*p.air,
            -12.21*read-4*check-p.gaze*.67+8.4*p.protest+1.93*wave(p.now,0,126),
            4.67*question+.79*p.air-1.11*p.hello);
        finish(FUR);
        plate(0,4.14,-1.7,18.55,13.43,13.77,2.1,MOSS);
        plate(0,4.58,2,17.33,12.76,9.12,1.45,LICHEN);
        plate(0,.68,1.14,20.22,7.77,11.14,1.79,LICHEN);
        // Pale fan whiskers and a fringe of bristle pencils under each ear.
        for(int s=-1;s<=1;s+=2){
            pivot(8.13*s,4.71,.12,-4,s*(21-3*question),s*(-24-3.1*smile-7*question));
            plate(2*s,1.11,-.34,4.75,8.35,2.72,.88,MOSS);
            plate(2.07*s,1.69,1.06,2.98,5.63,.65,.71,TEA);
            b(3.21*s,5.53,-.17,1.93,2.61,1.88,LICHEN);
            end();
            for(int i=0;i<4;i++){
                pivot(s*(8.07+.38*(i%2)),2.76-i*1.55,3.53,
                    2.67*i,-26*s,s*(-29+13*i)-p.air);
                plate(1.33*s,0,0,5.03-i*.15,2.66,5.44,.52,i==0?LICHEN:i==3?BEARD:MOSS);
                b(3.91*s,0,.98,1.96-i*.15,1.05,2.43,i%2==0?CHIN:LICHEN);
                if(close)b(4.44*s,.08,1.37,2.14,.42,1.21,CHIN);
                end();
            }
            plate(6.54*s,1.57+smile*.4,5.71,6.41,4.88,4.21,.86,LICHEN);
            pivot(4.08*s,5.34,6.24,0,6*s,-4*s);
            plate(0,0,0,4.68,4.71,1.78,.53,DUSK);
            double open=max(.025,1-p.blink);
            double squint=min(.57,.23+.17*read-.16*p.hello+.14*smile+(s>0?-.21:.12)*question);
            double height=(4.03-3.67*squint)*open;
            plate(0,-1.92+height*.5,.92,3.89,height,.55,min(.48,.16*height),0xffebc3);
            double focus=clampGaze(-p.gaze*.03-.64*check-.2*s);
            double iris=min(2.84,height);
            if(iris>.1){
                b(focus,-1.79+iris*.5,1.31,2.1,iris,.35,0xcb7722);
                b(focus,-1.81+iris*.5,1.54,1.12,iris,.28,INK);
                if(mid&&height>1.3)b(focus-.45,-2+iris*.81,1.72,.5,.5,.22,PEARL);
            }
            double lid=4.2-height;
            if(lid>.07)b(0,2.29-lid*.5,1.18,4.01,lid,.82,BEARD);
            b(0,1.97-lid,1.66,4.14,.33,.23,DUSK);
            end();
            pivot(4.1*s,7.26+(s>0?1.12:-.62)*question+.62*p.hello,7.32,-5,9*s,
                s*(13+5.5*p.protest-7.5*smile));
            b(0,0,0,6.94,1.43,2.31,DUSK);b(-.44*s,.55,.31,5.97,1.46,2.28,ASH);
            if(mid){
                b(2.96*s,.69,.32,2.7,.83,1.65,HEM);
                b(1.25*s,1.4,.51,3.6,.59,1.5,CHIN);
            }
            end();
        }
        finish(FUR);
        double mouth=.76+1.73*p.talk+1.09*smile;
        plate(0,-.96-mouth*.52,6.64,11.96,4.64,4.11,.8,CHIN);
        plate(0,.54-mouth*.5,8.27,10.43,mouth+1.19,1.45,.47,0x391f23);
        if(mouth>1.4)plate(0,.94-mouth,9.16,5.66,.74,.46,.29,0xbb5340);
        for(int s=-1;s<=1;s+=2){
            pivot(5.56*s,.45,8.16,0,17*s,s*(23+17.81*smile+5.4*p.protest));
            b(0,0,0,2.62,.68,.82,DUSK);b(.91*s,.32,0,.39,.69,.44,BEARD);end();
            plate(2.08*s,1.38,7.22,4.88,2.25,4.16,.52,CHIN);
            if(mid){
                for(int i=0;i<3;i++){
                    b(s*(.765+i*1.43),.3+(i>1?.21:.07),9.116,1.29,1.03+.4*smile,.47,i==2&&s>0?HONEY:PEARL);
                    pivot(s*(3.46+i*1.41),-1.04-.51*mouth+abs(i-1)*.52,8.89,
                        -14,9*s,(-14-i*9)*s);
                    b(0,-.47,.12,.49,1.91-.17*i,.67,i%2==0?BEARD:MOSS);end();
                }
                for(int i=0;i<3;i++){
                    b(s*(5.42+i*.82),1.87-.42*(i%2),7.91,.54,.42,.27,BEARD);
                    if(close)bar(s*(6.38+.39*i),.76-.43*i,7.55,s*(9.28+i*.45),.75-.61*i,9.63,.19,.22,ASH);
                }
            }
        }
        plate(0,2.91,7.55,3.82,2.86,3.89,.51,LICHEN);
        finish(HIDE);
        plate(0,2.41,10.14,5.12,2.27,2.37,.68,0x344332);
        b(-.56,2.99,11.41,2.63,.36,.25,0x89946a);
        for(int i:new int[]{-1,1})b(i*1.31,2.07,11.41,1.15,.42,.23,INK);
        // Accountant's loupe with the second lens normally folded to the side.
        finish(METAL);
        pivot(-4.19,4.32,8.77,0,-6,0);
        ring(0,0,0,3.05,.44,BRASS);
        pin(-2.87,.32,.28,.66,1.39,COPPER);
        pivot(-2.91,.43,.45,0,0,171-163*question);
        if(mid)ring(2.86,-.22,.11,2.32,.29,LIGHT);
        end();
        b(-.01,2.82,.38,1.26,.19,.24,LIGHT);
        end();
        if(mid){
            bar(-7.3,4.65,8.49,-9.41,3.52,5.55,.47,.47,BRASS);
            pivot(9.54,6.42,1.21,-33,0,-17);
            b(0,0,0,1.09,10.33,1.12,HONEY);b(0,3.51,0,1.16,1.11,1.19,STEEL);
            b(0,4.51,0,1.25,1.3,1.25,ROSE);b(0,-5.62,0,.84,1.44,.84,HEM);
            b(0,-6.47,0,.47,.4,.48,INK);end();
        }
        // Folded left-leaning crest, lighter at the tips.
        finish(FUR);
        pivot(.24,9.67,-.23,-4+1.93*p.air,11,-4-3*p.protest);
        for(int i=0;i<5;i++){
            pivot(-5.46+2.15*i,0,-.59*(i%2),-7*i,0,18-8.74*i);
            double h=3.63-(i-2)*(i-2)*.34;
            plate(0,h*.36,.57,4.4,h,8.26,.56,i%2==0?MOSS:LICHEN);
            b(.42,h*.79,1,2.71,2.22,5.7,LICHEN);end();
        }
        bar(-.89,2,2,1.1,4.66,3.58,2.98,3.7,LIME);
        bar(1.17,4.65,3.56,4.53,4.81,4.73,2.04,2.49,LIME);
        bar(4.39,4.72,4.61,5.69,3.27,5.81,1.37,1.33,LICHEN);
        end();end();
    }
    private static double clampGaze(double t){return Math.clamp(t,-.84,.84);}
    private void ring(double x,double y,double z,double r,double width,int c){
        if(!mid)return;
        pivot(x,y,z,0,0,0);
        int n=close?12:8;
        for(int i=0;i<n;i++){
            b(0,r,0,r*tan(PI/n)*2.12,width,width,c);
            m.rz(360./n);
        }
        end();
    }
    private void counter(){
        finish(WOOD);
        double h=p.cropped?7.34:10.81;
        b(0,18.72-h*.5,12,37.41,h,9.33,MOCHA);
        for(int i=0;i<3;i++){
            b(0,18.35-(i+.5)*(h-.28)/3,16.76,37.82,(h-.8)/3,.49,i==1?MOCHA:SADDLE);
        }
        finish(METAL);
        for(int s=-1;s<=1;s+=2){
            b(17.37*s,13.43,17.13,1.8,h,.58,IRON);
            stud(17.37*s,16.79,17.51,.44);
            stud(17.37*s,10.03,17.51,.44);
        }
        finish(WOOD);
        b(0,18.86,14.31,40.5,1.72,10.91,SHOE);
        b(0,19.65,14.31,40.76,.66,11.27,SADDLE);
        b(0,18.39,19.95,39.89,.38,.32,BRASS);
        finish(TWILL);
        plate(0,14.13,17.46,12.65,8.64,.42,.49,OX);
        b(0,10.96,17.81,12.28,.61,.41,HONEY);
        plate(0,14.54,17.85,8.17,4.27,.52,.73,PAPER);
        if(mid){
            bar(-3.62,16,18.16,0,14,18.16,.41,.42,SADDLE);
            bar(3.62,16,18.16,0,14,18.16,.41,.42,SADDLE);pin(0,14.02,18.31,.91,.26,SEAL);
        }
    }
    private void scales(){
        pivot(-9.6,20,13.57,0,0,0);
        finish(METAL);
        plate(0,.59,0,12.54,1.18,7.36,.62,JADE);
        plate(0,2.1,0,10.13,3.8,5.75,.78,UPPER);
        b(0,3.97,0,8.44,.52,5.6,BRASS);
        pivot(0,1.47,.73,0,0,0);
        m.scale(.81,.8,1);
        pin(0,2.03,3.49,3.78,1.01,BRASS);
        pin(0,2.03,4.09,3.34,.66,SHOE);
        finish(PLAIN);pin(0,2.03,4.54,3.11,.48,PAPER);
        if(mid){
            pivot(0,2.03,4.82,0,0,-72);
            for(int j=0;j<=8;j++){
                b(0,2.45,0,.24,j%2==0?.79:.54,.11,j>6?ROSE:IRON);m.rz(18);
            }end();
            pivot(0,2.03,4.91,0,0,56-121*pan);
            b(0,.86,0,.29,2.76,.18,SEAL);end();
            pin(0,2.03,5.07,.44,.28,IRON);
            for(int s=-1;s<=1;s+=2)stud(s*4.44,1.94,3.02,.52);
        }
        end();finish(METAL);
        b(0,4.76-pan*.5,0,3.41,1.27-pan,3,STEEL);
        plate(0,5.58-pan,0,11.43,1,7.55,.97,BRASS);
        b(0,6.03-pan,0,10.78,.26,7.84,LIGHT);
        for(int s=-1;s<=1;s+=2)b(5.4*s,6.21-pan,0,.69,.63,7.58,COPPER);
        end();
    }
    private void consignment(){
        pivot(7.43,20+boxH+.4*slide,13.38+slide*3.1,0,0,0);
        finish(LINEN);
        plate(0,2.54,0,12.7,5.08,8.63,.65,JADE);
        plate(0,4.78,0,13.02,1.23,9.06,.43,UPPER);
        for(int s=-1;s<=1;s+=2){
            pivot(6.26*s,5.09,0,0,0,s*fold*36);
            b(-1.73*s,.24,0,3.52,.32,8.86,UPPER);end();
        }
        finish(TWILL);
        int ribbon=HONEY;
        b(2.07,2.8,0,1.31,5.64,9.19,ribbon);
        b(0,2.67,1.27,13.29,5.89,1.02,ribbon);
        b(2.07,2.83,4.7,.34,5.22,.19,STRING);
        if(mid){
            plate(-2.87,2.58,4.43,4.33,2.67,.31,.41,HEM);
            b(-2.87,2.63,4.7,2.67,.28,.26,SHOE);
            b(-3.37,1.93,4.7,1.66,.25,.26,SHOE);
        }
        if(mid){
            for(int sign:new int[]{-1,1}){
                bar(2.07,5.86,1.26,2.07+sign*2.52,6.99,1.26,.65,.79,HONEY);
                bar(2.07+sign*2.52,6.99,1.26,2.07+sign*2.63,6.16,1.26,.68,.83,STRING);
                bar(2.07,5.73,1.26,2.07+sign*2.63,6.16,1.26,.41,.82,HONEY);
            }
            b(2.07,6.24,1.26,1.56,1.17,1.4,STRING);
        }
        pin(2.12,2.32,4.96,1.46,.63,SEAL);
        if(mid)pin(2.13,2.33,5.32,.82,.19,HONEY);
        end();
        // Physical label travelling from the parcel to the tiny pan. Its
        // centre is also the endpoint for the long index finger and thumb.
        pivot(tagX,tagY,tagZ,tagPitch,0,-8+14*over);
        finish(LINEN);plate(0,0,0,6.89,4.83,.23,.55,0xffe6ae);
        finish(METAL);pin(-2.48,0,.17,.57,.23,BRASS);
        pin(-2.48,0,.296,.26,.12,SHOE);
        finish(PLAIN);
        b(.42,.93,.18,3.62,.32,.14,SHOE);b(.21,.17,.18,3.23,.31,.14,MOCHA);
        b(-.56,-.63,.18,1.72,.26,.14,MOCHA);pin(2.31,-.92,.17,.78,.26,SEAL);
        if(mid)pin(2.38,-.9,.38,.31,.15,STRING);
        end();
    }
    private void sleeve(int side,double X,double Y,double Z){
        double x=side*12.69,y=31.64+p.breath,z=.93;
        double a=side*(15.88+1.91*check-2.8*packing),h=25.3+.38*high+.68*stamp,k=8.24+2.32*high;
        finish(TWILL);
        double l=along(x,y,z,a,h,k);
        plate(0,.48*l,0,7.84,l+2,7.14,1.22,OX);
        b(0,.72*l,0,7.91,1.24,7.23,PORT);
        end();
        finish(HIDE);
        plate(a,h,k,7.03,6.26,6.13,1,PORT);
        l=along(a,h,k,X,Y,Z);
        finish(TWILL);
        plate(0,.42*l,0,6.96,.79*l+1.7,6.51,.8,ROSE);
        finish(WOOL);
        b(0,l*.72,0,7.27,2.8,7.13,HEM);
        if(mid)for(int j=0;j<4;j++){
            b(0,l*.72,3.5,5.19,2.88,.84,PAPER);m.ry(90);
        }
        finish(HIDE);
        b(0,l*.87,0,6.37,1.14,6.22,SHOE);
        end();
    }
    private void hands(){
        // Hand at the parcel end. Neither the wrist nor the pincers are
        // parented to the moving head or to the other hand.
        double x=13.93-11.54*over+5.73*release-1.6*packing;
        double y=29.25+3.89*high+2.82*release+.17*p.air+1.1*stamp;
        double z=13.22+2.21*high+1.59*slide;
        sleeve(1,x,y,z);
        finish(FUR);
        plate(x,y,z,5.37,4.44,5.87,1.08,MOSS);
        for(int j=0;j<3;j++){
            double targetX=tagX+2.64+(j==0?0:1.55*j)+9.43*release+1.34*stamp;
            double targetY=tagY+.19+.19*j+release*(4.7+j*.52)+1.2*stamp;
            double targetZ=tagZ+1.64*j-.68;
            double bend=x-(x-targetX)*.53;
            double level=y+1.24-j*.54,elbow=z+j*1.57-1.27;
            finger(x-1.71,y+.47-j*.16,elbow,bend,level,elbow,targetX,targetY,targetZ,j);
        }
        finger(x-.93,y-.66,z-1.71,x-3.63,y-1.59,z-2.86,tagX+2.96+8.66*release,tagY+.24+4.42*release,tagZ-1.84,3);
        x=-15.82+3.71*packing-1.13*read;y=27.78+p.air*.38+4.24*question+4.67*stamp;
        z=10.94+2*packing;
        sleeve(-1,x,y,z);
        finish(FUR);
        plate(x,y,z,4.81,4.65,5.28,.73,MOSS);
        for(int j=0;j<3;j++){
            double u=-17.22+.48*j+(.46-j*.44)*read;
            double v=20.51+.36*j+check*(.41+.36*j)+8*read;
            double w=17.19-j*1.2;
            if(j==0){
                u+=5.76*read+14.5*packing;v+=1.69*read+7*packing+.83*tie;w-=3.17*read;
            }
            double a=blend(x,u,.54)-1.17,h=y+.42-j*.33+.82*read,l=(w+z)*.5;
            finger(x+.81*j-1.1,y,z+1.7,a,h,l+3.4,u,v,w,j);
        }
        finger(x+.62,y,z+1.71,x+2.43,y-1.28,z+2.98,x+3.48,y-.44,z+2.96,3);
    }
    private void finger(double x,double y,double z,double X,double Y,double Z,double a,double h,double k,int finger){
        double vx=blend(X,a,.73),vy=blend(Y,h,.73),vz=blend(Z,k,.73);
        double width=finger==3?1.26:1.1;
        finish(FUR);
        bar(x,y,z,X,Y,Z,width*1.19,width*1.21,MOSS);
        b(X,Y,Z,width*1.14,width*1.17,width*1.04,LICHEN);
        bar(X,Y,Z,vx,vy,vz,width,width,LICHEN);
        bar(vx,vy,vz,a,h,k,width*.9,width*.86,CHIN);
        if(close){
            b(a,h,k,.81,.45,.75,ASH);
            if(finger==1){
                finish(METAL);
                double l=along(x,y,z,X,Y,Z);
                b(0,l*.54,0,1.54,.99,1.58,BRASS);
                b(0,l*.62,0,1.56,.31,1.61,LIGHT);end();
            }
        }
    }
}
