package fw.market.client;

import static fw.market.client.Workshop.pulse;
import static java.lang.Math.*;

/** The catalogue keeper. The third eye on a writing quill swivels
 * down to the desk while the other two watch the customer. A matched pair of hook-and-eye
 * catches guards the single unmarked leaf in his file. */
final class Archivist extends Carving {
    private static final int PLUME=0x202335,OBSIDIAN=0x10121f,PORT=0x363150,
        PETROL=0x21414f,SHEEN=0x447080,TIP=0x726288,CHIN=0xb3b4ba,
        BERRY=0x73223d,CARD=0x9a6131,TAN=0xb99460,SUN=0xffb345,CLAW=0x726047;
    private double read,unfold,grip,peck,first,second,turn;
    Archivist(WorkRenderer renderer){super(renderer);}
    @Override void draw(){
        double t=p.beat;
        first=p.idle*pulse(t,60,67,140,146);
        second=p.idle*pulse(t,70,78,132,142);
        read=p.idle*pulse(t,77,92,122,134);
        unfold=p.idle*pulse(t,89,102,114,124);
        grip=p.idle*pulse(t,50,62,139,155);
        peck=p.signal.startsWith("done")?pulse(p.wordAge,1,7,9,19):0;
        turn=wave(p.now,0,126)*(1-grip);
        tail();feet();
        pivot(0,6,0,1.6+p.air*.47+4*peck,turn*2.7,-.38*turn);
        jacket();wings(-1);wings(1);head();
        end();
        folio();
    }
    private void tail(){
        finish(TWILL);
        for(int i=-2;i<=2;i++){
            // Stacked, almost horizontal flight feathers fold under the coat.
            pivot(i*1.35,6.45,-2,72+i*i*2+i*.2+p.air*.72,9*i,0);
            plate(0,-4,0,2.4,9-.53*abs(i),1,.65,i%2==0?PORT:PLUME);
            b(.36,-4,.59,.22,6,.24,i==-2?TIP:PETROL);
            end();
        }
    }
    private void feet(){
        finish(HIDE);
        for(int i=-1;i<=1;i+=2){
            pivot(2.94*i,0,-.7,0,8*i,0);
            bar(-.42*i,5.7,-.7,0,1.35,.2,1.57,1.79,CLAW);
            for(int j=1;j<=3;j++)b(-i*.12,1.54+j*.86,0,1.81,.32,1.92,j==3&&i<0?BRASS:INK);
            for(int j=-1;j<=1;j++){
                double z=4.26-.6*abs(j);
                bar(.25*j,1.42,.23,j*1.25,.78,z,1.04,.98,CLAW);
                bar(j*1.25,.77,z,j*1.43,.31,z+.66,.63,.61,OBSIDIAN);
                if(close)bar(.92*j,1.32,z-.86,j*1.14,1.28,z-.24,.53,.27,TAN);
            }
            bar(0,1.54,-.22,.61*i,.69,-1.89,1.07,1.04,CLAW);end();
        }
    }
    private void jacket(){
        finish(TWILL);
        plate(0,3,-.56,12.58,11.02,9.52,2.21,PLUME);
        plate(0,1.26,-.46,12.56,6.27,9.78,.93,PORT);
        for(int side=-1;side<=1;side+=2){
            pivot(side*2.49,4.87,4,0,0,-side*21);
            b(0,0,0,3.54,8.71,1.12,0x443650);b(side*1.23,0,.62,.34,8,.21,0x89618b);
            if(close)seam(-side*1.29,-3.3,.62,0,.68,10,TAN);
            end();
            bar(0,5.1,4.67,4.66*side,8.45,3.86,2.21,1.19,CHIN);
            bar(0,4.85,4.48,4.48*side,8.03,4.16,.41,1.67,PEARL);
            b(4.39*side,1.69,4.34,2.66,1.13,.77,OBSIDIAN);
        }
        stole();
        finish(LINEN);
        plate(0,4.15,5,1.88,5.59,.62,.51,BERRY);
        plate(0,6.57,5.08,2.64,1.83,.87,.41,0xa64450);
        b(0,4.74,5.46,1.81,.44,.28,SUN);
        finish(METAL);
        for(int i=0;i<3;i++)stud(-1.64,.52+i*1.19,5.08,.38);
        // Fob: a tiny brass key attached to a chain, not a held reward.
        pin(-4.33,2.91,4.92,1.09,.52,BRASS);pin(-4.33,2.91,5.22,.68,.13,PLUME);
        b(-4.33,1.22,5.04,.49,2.13,.47,SUN);b(-3.94,.34,5.02,.92,.54,.42,SUN);
    }
    // The scarf and three trinkets belong to the atlas portrait. Keep them
    // above the clasps so the clasp and the two hand positions stay readable.
    private void stole(){
        finish(WOOL);
        plate(0,7.34,-.03,13.63,3.55,9.96,.97,0x621737);
        for(int d=-1;d<=1;d+=2){
            pivot(3.2*d,6.64,4.72,-6,9*d,d*16);
            plate(.02,.2,0,7.15,2.77,1.22,.55,BERRY);
            b(.09,.92,.6,6.76,.66,.31,0xb13551);
            if(close)for(int j=0;j<7;j++){
                bar(-2.87+.88*j,-.74,.65,-2.62+.88*j,.27,.68,.26,.23,j%3==0?0xab3750:0x8b2340);
            }
            end();
            bar(4.66*d,6.91,5.43,2.47*d,4.96,5.78,.38,.35,BRASS);
            bar(2.51*d,4.95,5.78,0,4.28,5.9,.35,.33,SUN);
        }
        pivot(-5.09,6.86,3.86,14,-4,-12-3*p.air);
        plate(0,-2.91,0,2.07,6.8,1.56,.4,0x9c223f);
        b(0,-4.73,.8,2.01,.57,.23,0xcb5065);
        for(int k=-1;k<=1;k++)b(k*.64,-6.18,0,.4,1.29-.39*k,.83,0x661532);
        end();
        for(int i=-1;i<=1;i++){
            int paint=i==0?0xa755d6:i==1?0xffb52c:0x30bcc7;
            pivot(2.8*i,i==0?4.41:5.25,5.87,0,0,2.8*p.air+turn*1.6+i*4*p.nod);
            finish(METAL);pin(0,0,0,.43,.58,BRASS);
            pin(0,-1.03,.22,1.02,.52,COPPER);
            finish(PLAIN);
            if(i==1){
                b(0,-1.03,.47,1.98,.59,.46,SUN);
                b(0,-1.03,.47,.59,1.98,.48,SUN);
                pin(0,-1.03,.75,.49,.21,LIGHT);
            }else{
                pin(0,-1.03,.64,.8,.42,paint);
                b(-.26,-.79,.88,.42,.45,.27,PEARL);
            }
            end();
        }
    }
    private void wings(int d){
        finish(FUR);
        double idle=p.air*.138;
        pivot(5.74*d,6,-.93,6.8+grip*8+peck*8,3.6*d,d*(11+turn+grip*10));
        plate(.65*d,-2.61,0,4.89,9.36,8.44,1.17,OBSIDIAN);
        // Iridescence comes from overlapping flights with two different tips.
        for(int k=0;k<5;k++){
            pivot((2.3-.08*k)*d,-.38*k,-3.2+k*1.62,19-k*3,0,-d*(4-k+idle));
            plate(0,-3.82,0,1.58,9.12-k*.43,2.22,.59,k%2==0?PLUME:PORT);
            b(.62*d,-3.81,.35,.47,6.54-k*.44,.65,k%2==0?SHEEN:TIP);
            b(.55*d,-1,.1,.79,1.54,2.07,k%2==0?PETROL:PLUME);end();
        }
        plate(d*1.43,-.14,.36,4.47,4.11,7.44,1.06,PETROL);
        b(d*3.21,-.44,0,1.11,1.44,5.63,SHEEN);
        for(int i=0;i<3;i++){
            pivot(d*(2.5+.35*i),-.17-i*.54,3.8-.14*i,-16,-d*23,6*d);
            plate(.16*d,-2,0,1.9,5.6-i*.47,1.23,.51,i==0?PLUME:PETROL);
            b(.42*d,-1.62,.65,.41,3.96-i*.46,.2,i==0?TIP:SHEEN);end();
        }
        end();
        // Both wings have a small opposing writing digit in addition to the fan.
        double pick=d<0?pulse(p.beat,52,61,65,75):pulse(p.beat,63,69,76,83);
        double lock=p.idle*pick;
        double x=d*(6.35-2.2*lock);
        double y=-.82+grip*1.73+read*1.9+unfold*1.18+lock*.62;
        double z=6.9+read*1.42+lock*.81;
        double len=along(d*8,2.48,1.53,x,y,z);
        plate(0,len*.48,0,2.72,len,2.58,.68,PLUME);
        b(0,len-1.42,0,3,1.37,2.93,0x4a3651);
        b(0,len-.95,0,3.12,.33,3,BRASS);end();
        pivot(x,y,z,-9,16*d,12*d);
        plate(0,0,0,2.53,2.51,2.63,.43,OBSIDIAN);
        for(int j=-1;j<=1;j++){
            bar(0,j*.63,1,-1.36*d,j*.66,1.48,.65,.59,CLAW);
            b(-1.39*d,j*.66,1.32,.37,.45,.87,TAN);
        }
        end();
    }
    private void head(){
        double focus=p.inspect+read*.84+.87*peck;
        pivot(0,8.77+p.breath-peck*.92,.17+peck*1.32,2.63*p.nod+12*focus,
            -p.gaze-9.6*turn-7.5+8.8*p.protest,3.8*p.hello-7*p.inspect+4*unfold);
        finish(FUR);
        plate(0,4.24,-.25,12.23,9.97,11.06,1.76,PLUME);
        plate(0,4.47,1.08,12.85,7.04,7.63,1.66,OBSIDIAN);
        for(int i=-1;i<=1;i+=2){
            for(int j=0;j<4;j++){
                pivot(i*(5.3-j*.14),4.09-j*1.1,-.53,39+j*4,i*6,i*(9+j*2));
                plate(.62*i,-1.98,-.25,2.52,8.52-j*.45,2.8,.78,j%2==0?PETROL:PLUME);
                b(1.86*i,-1.71,-.62,.46,6.11-j*.46,.64,j%2==0?SHEEN:TIP);end();
            }
            pivot(5.73*i,1.55,1.83,-7,i*11,i*20);
            plate(0,-.71,0,2.69,5.54,5.54,.68,PORT);
            if(close)for(int k=0;k<3;k++){
                pivot(i*1.22,.08-.72*k,.04,24+k*7,0,0);
                b(i*.18,0,0,.34,.63,4.4-.5*k,k==1?PETROL:0x58476b);end();
            }
            for(int k=0;k<3;k++){
                b(i*(.36*k-.37),-2.7+.51*k,2.61-k*.11,1.21,3.25,.82,k%2==0?PETROL:TIP);
            }
            end();
        }
        // Asymmetric three-point crown, scarf behind the cheek.
        for(int k=0;k<3;k++){
            pivot(-2.01+k*1.72,8.36,-2.41,-51+3*k,19,12-k*6+p.air*1.3);
            plate(0,2.54,0,2.23,7.78-1.42*k,1.6,.56,k%2==0?PORT:PLUME);
            b(.17,2.47,.86,.65,6.14-1.36*k,.33,k%2==0?SHEEN:TIP);
            end();
        }
        for(int d=-1;d<=1;d+=2)eye(d);
        bill();visor();
        end();
    }
    private void eye(int d){
        pivot(3.75*d,4.19,5.19,0,12*d,0);
        finish(PLAIN);
        double lid=p.blink;
        int iris=d<0?SUN:0xe79133;
        b(0,0,0,3.72,3.63,.62,OBSIDIAN);
        double open=(3.02-.29*p.inspect-.23*grip)*(1-lid);
        b(.15*d,-.16,.45,3.15,open,.38,iris);
        if(open>.54){
            b(-.07*d-turn*.24,-.12,.74,1.67,open*.94,.43,OBSIDIAN);
            b(-.36*d-turn*.24,.44,1.04,.73,min(.73,open/3),.24,PEARL);
        }
        pivot(0,1.76+abs(p.protest)*.32-.31*grip,.74,0,0,d*(14-8*p.hello));
        b(0,0,0,4.67,1.15,1.17,PORT);b(.21*d,.41,.53,4.22,.35,.24,SHEEN);end();
        finish(METAL);
        if(d>0){
            b(2.64,2,1,.62,5.3,.82,COPPER);
            pivot(0,0,1.75,6+p.air,-7-12*focus(),0);
            lens(2.78,BRASS,LIGHT);end();
            bar(2.5,-1.3,1.85,3.86,-3,2.6,.41,.44,BRASS);
            pivot(3.91,-3.48,2.65,-11,32,-16);
            lens(1.7,COPPER,EDGE);end();
        }else{
            pivot(0,.15,1.34,0,0,-19);
            b(0,1.91,0,4.91,.54,.72,BRASS);
            b(0,-2.08,0,4.91,.42,.55,LIGHT);
            for(int i=-1;i<=1;i+=2)b(i*2.24,0,0,.48,4,.72,COPPER);
            bar(-1.8,.21,.4,-.14,1.84,.4,.29,.12,0x9dd4d6);
            end();
        }
        end();
    }
    private double focus(){return max(p.inspect,read);}
    private void lens(double radius,int rim,int edge){
        for(int i=0;i<10;i++){
            b(0,radius,0,.68*radius,.5,.75,rim);
            if(i%4==0)b(0,radius,.41,radius*.53,.21,.13,edge);
            m.rz(36);
        }
        bar(-radius*.74,.1,.33,-.19,radius*.81,.33,.32,.11,0xa8dfe2);
    }
    private void visor(){
        finish(TWILL);
        b(0,8,-.4,13.48,1.59,10.25,PETROL);
        b(0,7.42,.13,13.66,.47,10.33,0x498689);
        pivot(0,7.41,4.57,7,0,0);
        plate(0,0,.92,12.49,.93,4.22,.32,0x2d675d);
        b(0,-.22,3.04,11.23,.42,.31,0x73a98c);end();
        // A little reading eye on a movable feather tracks the two clasps.
        pivot(-5.92,7.83,2.2,5,-11,17+12*focus()+p.air*3);
        bar(0,0,0,-1.2,3.9,.45,.89,1.14,PORT);
        pivot(-1.25,3.98,.59,17*read,19,0);
        pin(0,0,0,1.83,1.59,OBSIDIAN);
        b(.17*read,0,.86,2.1,1.91*(1-p.blink),.26,SUN);
        b(.21+.41*read,0,1.02,1.03,1.69*(1-p.blink),.27,INK);
        m.move(0,0,1.4);lens(1.76,BRASS,EDGE);end();end();
    }
    private void bill(){
        finish(HIDE);
        plate(0,2.59,5.21,4.83,3.69,3.78,.78,0x35384c);
        // Keep the hinge and the first section parallel at rest. The
        // stepped upper ridge overhangs the lower jaw by a hooked tip.
        pivot(0,2.11,5.22,8,0,0);
        plate(0,1.01,1.78,4.6,2.31,4.8,.45,0x29334a);
        b(0,1.36,3.94,3.81,1.48,3.21,0x283047);
        b(0,.69,4.3,3.79,1.22,3.21,PLUME);
        b(0,.87,5.73,2.96,1.48,2.18,0x1b2537);
        b(0,.22,6.82,2.24,1.81,1.32,0x202335);
        b(0,-.59,7.27,1.61,1.17,.69,OBSIDIAN);
        if(close){
            b(-.61,2.17,2.57,.86,.37,5.58,0x76909d);
            bar(-.61,2.14,5.17,-.55,1.54,6.67,.78,.27,0x748e9c);
            bar(-.54,1.61,6.67,-.44,.78,7.46,.51,.21,0x667995);
            for(int d=-1;d<=1;d+=2){
                b(2.27*d,1.13,.91,.26,.56,1.32,OBSIDIAN);
                b(2.24*d,.43,2.28,.19,.42,3.26,0x627889);
                bar(d*2.15,.42,3.78,d*.93,-.51,7.19,.25,.26,0x495371);
            }
        }
        b(0,-.11,3.03,4.11,.34,4.56,0x120f1b);
        pivot(0,0,0,23*p.talk+1.4*p.hello,0,0);
        plate(0,-.54,2.13,3.96,1.13,4.97,.41,0x171b2c);
        b(0,-.43,4.46,3.01,.92,2.36,PLUME);b(0,-.24,5.8,2.35,.61,1.28,OBSIDIAN);
        if(p.talk>.04)b(0,-.11,2.24,2.4,.33,3.68,0x813347);
        end();end();
    }
    private void folio(){
        pivot(0,4.76+.74*grip+.52*read,6.52+.58*grip,-9+9*grip,0,0);
        finish(HIDE);
        plate(0,0,0,12.76,6.65,2.1,.78,0x493227);
        b(0,2.88,-1,12.31,.45,.65,TAN);
        b(0,-2.61,1,11.88,.81,1.08,COPPER);
        for(int i=-1;i<=1;i+=2){
            double x=i*4;
            double open=i<0?first:second;
            finish(METAL);
            b(x,.11,1.14,1.93,6.29,.57,0x8e532b);
            for(int j=-1;j<=1;j+=2){
                b(x+j*.66,.9,1.79,.43,1.56,.52,LIGHT);
                if(close)stud(x,j*2.39,1.66,.31);
            }
            b(x,1.69,1.77,1.37,.46,.51,LIGHT);
            pivot(x+.61*i,.39-open*.37,1.89,0,0,i*58*open);
            plate(-.61*i,-.69,0,2.54,2.27,.83,.44,BRASS);
            b(-.61*i,-.27,.46,1.89,.33,.31,SUN);
            b(-.61*i,-.93,.48,.42,.67,.29,OBSIDIAN);
            end();
        }
        finish(LINEN);
        plate(0,.29,1.36,4,2.73,.41,.42,PAPER);
        b(0,.43,1.59,2.57,.51,.22,TAN);
        // Pulled up and forward. No text or player data on either leaf.
        pivot(0,2.45+read*4.68,-.07+read*2.26,-14*read,0,0);
        if(read>.02||p.portrait){
            double h=.43+read*5.27;
            plate(0,-.5*h,0,9.21,h,.23,.54,CARD);
            b(1.61,.14,0,4.17,.73,.28,BRASS);
            if(read>.26)plate(0,-.5*h,.14,8.52,h-.66,.16,.29,PEARL);
            pivot(0,-h,.25,unfold*108,0,0);
            b(0,h*.5,0,9.21,h,.27,0xa54e37);
            b(0,h*.5,-.17,8.48,h-.66,.18,PAPER);
            b(0,h-.51,.17,9.23,.37,.11,0xf1a555);end();
        }
        end();end();
    }
}
