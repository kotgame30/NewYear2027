package fw.market.client;

import static fw.market.client.Workshop.*;
import static java.lang.Math.*;

/** The lift operator. A battered surveyor's level, one smoked monocle
 * and two working pairs of arms. He is still seated on the original mark. */
final class Mechanic extends Carving {
    private static final int FELT=0x203f41,COAT=0x29615c,LIGHTCOAT=0x478171,CLOTH=0x153439,
        SCARLET=0x97322a,TRIM=0xe05a33,BROWN=0x69391e,MALT=0x99512a,PAW=0x4a271c,
        MINK=0x783c23,TAN=0xce8544,BEARD=0xe4ae65,OLD=0x8e532b,BOOT=0x382628,
        OCHRE=0xd58722,YELLOW=0xffbf42,MASK=0x344452,GLASS=0x172b32,IRIS=0x66ccbd;
    private double up,reach,check,switchDown,duck,lift,spark,march,rock,turn;
    Mechanic(WorkRenderer renderer){super(renderer);}
    @Override void draw(){
        var a=p.phase;
        up=p.stand;
        boolean carries=a>=4&&a<=6;
        duck=a==9?step(p.age/4):0;
        lift=a==3?pulse(p.age,0,9,16,26):a==6?pulse(p.age,0,6,16,22):0;
        spark=a==7?pulse(p.age,0,6,11,17):0;
        march=a==8?1:0;
        check=p.idle*pulse(p.beat,54,74,95,111);
        double lever=p.idle*pulse(p.beat,96,109,134,147);
        double trigger=step((p.beat-113)/5)*step((134-p.beat)/7);
        switchDown=max(lever*trigger,p.approve+p.success*.8);
        reach=max(lever,min(1,p.approve+p.success));
        turn=p.portrait?0:-p.gaze*.62*(1-check);
        if(p.ratchet>=0){
            // Eyes lead the hand, the paw closes on the rod, then the axle bites.
            double t=p.ratchet;
            check=0;
            reach=pulse(t,5,16,31,43);
            switchDown=pulse(t,17,23,31,39);
            turn=35*pulse(t,0,6,21,34);
        }else if(p.showLever>0){
            check*=1-p.showLever;reach=max(reach,.97*p.showLever);
            switchDown*=1-p.showLever;
            turn=blend(turn,34,p.showLever);
        }
        turn=blend(turn,-51,p.followCart);
        rock=.25*p.foot+.28*p.travel;
        if(p.sit>.005)seat(p.sit);
        tail();
        legs();
        double lean=duck*36+lift*22+spark*16+march*13+p.inspect*5;
        if(p.ratchet>=0||p.showLever>0)lean+=2*reach;
        pivot(0,up*3.35-duck*3.9-lift*1.1+rock+p.breath,0,0,0,0);
        pivot(0,10,0,lean,turn*.27*(1-reach),-1.7*p.foot);m.move(0,-10,0);
        coat();
        if(carries||a==3&&p.age>12)charge();
        upperArms(carries);
        lowerArms(carries);
        face();
        end();end();
    }
    private void seat(double t){
        if(p.portrait){
            finish(WOOD);plate(0,6,-.6,19.5,6.52,10.45,.57,OLD);
            b(0,8.99,-.53,20.36,1.34,10.92,STEEL);b(0,3.54,-.58,20.08,.94,10.94,IRON);
            for(int s=-1;s<=1;s+=2){b(s*7.23,1.99,2.1,3.01,3.74,4.27,BLACK);stud(s*7.22,5.9,4.77,.57);}
        }
        // Use the actual cart placed by the mine. A small bracket on the
        // exposed corner keeps the lever clear of the passenger's knees.
        pivot(1.46,2.14,4.32,0,0,0);
        m.scale(1,max(.02,t),1);
        // Tool switch, hand endpoint follows the actual lever as it crosses the notch.
        finish(METAL);
        bar(8.76,6.33,.75,12.3,6.33,1.83,.95,.94,IRON);
        b(11.9,8.3,1.2,1.14,4.78,1.06,MASK);
        plate(11.93,10.51,2.54,4.3,6.19,2.1,.55,FELT);
        plate(11.91,10.56,3.61,3.6,5.38,.36,.4,OCHRE);
        b(11.89,10.3,3.86,2.41,4.17,.23,INK);
        pin(11.91,10.41,4.22,.865,1.16,IRON);
        if(p.showLever>.24||p.ratchet>=0&&p.ratchet<40){
            m.glow(true);
            b(11.9,10.43,4.14,3.54,5.25,.25,0xf09122);
            m.glow(false);
        }
        double angle=-45+92*switchDown;
        pivot(11.91,10.4,4.42,angle,0,0);
        b(0,0,1.57,.69,.66,3.5,EDGE);
        b(0,0,3.43,3.12,.91,1.03,0x8d2524);
        b(0,.27,3.43,3.07,.41,1.068,TRIM);
        end();
        m.glow(true);b(11.91,12.66,3.84,1.29,.48,.21,switchDown>.68?0x98f1c0:0xffba39);m.glow(false);
        end();
    }
    private void tail(){
        pivot(-1,11.91+up*.35,-3.38,-up*28,22+28*up+wave(p.now,0,113)*3,-2);
        finish(HIDE);
        b(0,0,-3.62,4.83,1.86,7.89,PAW);
        pivot(0,0,-6.94,-47+up*23,33-up*21,0);
        b(0,0,-2.19,6.01,2.21,5.28,0x563027);
        pivot(0,0,-3.89,18-up*9,13,0);
        plate(0,0,-5.04,7.5,1.96,9.42,.59,0x482c26);
        b(0,.02,-10.54,6.6,1.81,1.83,0x402a25);
        b(0,.02,-11.93,4.3,1.41,1.09,0x332427);
        if(mid)for(int j=0;j<5;j++)for(int s=-1;s<=1;s+=2){
            bar(0,1,-1.4-j*1.88,s*3.17,1,-2.37-j*1.88,.18,.21,0x775044);
            if(close)bar(s*3.05,.994,-1.28-j*1.88,0,.994,-2.45-j*1.88,.165,.19,0x332023);
        }
        end();end();end();
    }
    private void legs(){
        finish(TWILL);
        for(int s=-1;s<=1;s+=2){
            double step=p.foot*s,hand=p.walk*s;
            double endY=3.12+max(0,hand)*1.48+(.18*s+.38)*p.sit;
            double knee=7.1+3.78*p.sit-1.11*duck+max(0,hand)*1.74,heel=step*4.86+8.66*p.sit;
            double X=s*3.04,Z=step*2.06+8.91*p.sit+duck*2.35+up;
            double w=along(s*2.63,10+3.33*up-3.9*duck+rock,0,X,knee,Z);
            b(0,w*.5,0,4.29,w+1.35,4.45,0x6b4030);
            end();
            bar(X,knee,Z,X,endY,heel,3.77,3.94,0x532e23);
            pivot(X,knee,Z,3+up*6,s*4,0);
            finish(HIDE);
            plate(0,0,.87,4,3.32,3.06,.51,0x884527);
            b(0,-.24,2.44,3.65,1.19,.24,OLD);
            seam(-1.32,-1.04,2.4,.52,0,6,0xc17a43);end();
            pivot(X,endY-2.95,heel,up*step*10,s*7,0);
            finish(HIDE);
            b(0,2.98,0,4.21,3.54,4.01,BOOT);
            b(0,4.11,0,4.51,1.13,4.45,0x6a4432);
            plate(0,1.78,1.16,4.5,2.36,6.22,.57,0x543022);
            b(0,.53,1.2,4.66,.84,6.36,INK);
            b(0,1.53,3.57,4.63,1.44,1.53,0x374043);
            b(0,2.4,3.42,4.13,.37,1.28,STEEL);
            for(int j=0;j<2;j++)b(0,2.94+j*.48,2.09,2.91,.23,.3,OLD);
            stud(s*1.52,3.74,2.29,.28);
            end();
        }
    }
    private void coat(){
        finish(TWILL);
        plate(0,14.33,-.33,12.62,10.68,8.56,1.16,COAT);
        b(0,12.34,-.67,13.26,5.34,8.98,FELT);
        plate(0,16.2,-.69,13.59,6.13,8.4,.97,COAT);
        b(0,13.68,3.79,11.56,6.35,.76,0x1d5149);
        finish(HIDE);
        b(0,10.98,.17,13.63,2.13,8.31,0x4b2c20);
        for(int s=-1;s<=1;s+=2){
            pivot(s*4.33,15.46,3.72,5,0,-s*14);
            plate(0,0,0,1.55,8.66,.86,.27,0x854727);
            b(0,0,.44,.77,8.35,.12,0xa46034);
            seam(-.56,-3.8,.465,0,.61,13,0xc99253);
            b(0,-2.38,.47,1.93,1.37,.57,BRASS);
            b(0,-2.34,.81,1.44,.52,.11,BROWN);end();
        }
        plate(0,13.36,4.2,6.4,5.84,.72,.68,0x80462c);
        b(0,13.79,4.69,5.86,3.68,.37,0x9d5a30);
        seam(-2.51,12.28,4.93,.62,0,9,TAN);
        b(0,11.05,4.64,3.05,1.89,.78,BRASS);
        b(0,11.05,5.06,2.12,1,.13,BOOT);
        finish(METAL);
        cog(-.09,14.09,4.99,1.38,-9,BRASS,LIGHT,8);
        b(-1.2,15.96,4.49,.34,1.82,.3,0xe76732);
        b(-1.18,16.93,4.49,.34,.45,.3,PAPER);
        finish(WOOL);
        plate(0,19.05,-.05,12.86,2.58,9.31,.45,0x65282b);
        pivot(0,19.1,.1,3,0,-4);
        plate(0,.05,.22,13.16,1.97,9.79,.44,SCARLET);
        b(0,.38,5.14,12.69,.34,.17,TRIM);
        end();
        pivot(4.09,18.19,4.51,-18,0,21);
        b(0,-1.23,.32,2.69,4.36,1.31,SCARLET);
        b(0,-2.5,1.035,2.63,.43,.12,TRIM);
        if(close)for(int i=0;i<4;i++)b(-1+i*.65,-3.66,.78,.33,.79,.42,0x77262a);
        end();
    }
    private void sleeve(int side,boolean high,double x,double y,double z){
        double startX=(high?6.17:5.82)*side,startY=high?17.8:13;
        double X=(high?10.33:8.82)*side+(x-side*8.01)*.27;
        double Y=(high?14.36:10.98)+.44*(y-(high?17:11));
        double Z=high?.75:2.08;
        if(high)Z+=max(0,(y-16.5)*.49);
        if(side>0&&high)Z-=reach*.77;
        double size=high?3.91:3.18;
        finish(TWILL);
        double length=along(startX,startY,-.45,X,Y,Z);
        b(0,length*.45,0,size,length+1.71,size,high?COAT:FELT);
        b(0,length*.44,0,size+.22,.52,size+.22,high?LIGHTCOAT:CLOTH);
        b(0,length-.55,0,size+.2,.71,size+.23,high?FELT:CLOTH);
        end();
        plate(X,Y,Z,size*.951,size*.917,size*.93,.53,high?COAT:FELT);
        double next=along(X,Y,Z,x,y,z);
        b(0,next*.45,0,size*.811,next*.92,size*.855,high?COAT:FELT);
        b(0,next*.49,0,size*.888,.67,size*.923,high?LIGHTCOAT:COAT);
        finish(HIDE);
        b(0,next-.95,0,size*.96,1.58,size*.96,BOOT);
        b(0,next-1.11,0,size*.985,.55,size*.998,high?OLD:BRASS);
        end();
    }
    private void fist(int side,double size){
        finish(HIDE);m.push();m.scale(size,size,size);
        plate(0,0,0,2.95,2.99,2.64,.52,PAW);
        b(side*.12,0,1.27,2.26,2.32,.81,BROWN);
        if(mid)for(int i=0;i<3;i++){
            plate(.12*side,.811-i*.87,1.36,2.39-i*.12,.795,1,.21,i==0?0x9b5932:0x804523);
            b(-.76*side,.81-i*.87,1.81,.55,.47,.19,0xc3894b);
        }
        pivot(-1.06*side,.72,1.34,-27,0,side*27);
        b(0,0,0,1.04,1.64,.83,OLD);
        end();end();
    }
    private void upperArms(boolean busy){
        double t=p.now,x=-10.43-.24*p.air+3.52*check+1.71*busy(busy),
            y=16.48+p.air*.145+5.01*check+1.16*p.hello+.77*busy(busy),
            z=4.37+4.41*check+2.41*busy(busy);
        sleeve(-1,true,x,y,z);
        pivot(x,y,z,1,1-check,100-100*check+1.9*p.air*(1-check));
        if(!busy){
            finish(METAL);
            plate(6.41,.4,.15,13.71,1.43,1.23,.27,OCHRE);
            b(6.43,.97,.15,13.67,.27,1.25,YELLOW);
            for(int i=0;i<2;i++)b(i*13.39-.25,.37,.13,.61,1.51,1.34,BLACK);
            b(6.62,.42,.811,3.98,1.06,.22,INK);
            b(6.6,.41,.979,3.37,.64,.14,0xa8bf46);
            for(int s=-1;s<=1;s+=2)b(6.65+s*.66,.4,1.08,.12,.87,.1,BLACK);
            pin(6.61+(1-check)*.8,.47,1.11,.36,.19,0xfffdac);
            if(close)for(int i=0;i<7;i++)b(9+i*.52,.06,.82,.133,i%2==0?.45:.31,.13,COPPER);
        }
        fist(-1,1);end();
        double show=p.hello*.75;
        x=10.76+1.3*show; y=17.33+show*2.88+1.3*p.inspect-.55*lift;
        z=3.63+.5*p.air+show*1.28;
        sleeve(1,true,x,y,z);
        pivot(x,y,z,1,-17,-18+show*29-p.inspect*12);
        if(!busy){
            finish(METAL);b(0,1.06,.26,1.16,7.14,.91,STEEL);
            b(0,1.58,.81,.45,6.32,.21,EDGE);
            pin(0,-2.61,.12,1.13,1.12,STEEL);pin(0,-2.61,.721,.62,.23,BLACK);
            pivot(0,4.87,.11,0,0,-28);
            plate(0,0,0,3.56,2.22,1.26,.59,STEEL);
            for(int s=-1;s<=1;s+=2){
                b(1.47*s,.87,0,.91,2.41,1.21,EDGE);
                b(1.34*s,.74,.635,.37,1.92,.09,STEEL);
            }
            end();
        }
        fist(1,1);end();
    }
    private static double busy(boolean value){return value?1:0;}
    private void lowerArms(boolean busy){
        for(int s=-1;s<=1;s+=2){
            double handle=toRadians(-45+92*switchDown);
            double pull=s>0?reach:0;
            double x=blend((s==1?8.21:7.61)*s,13.37,pull);
            double y=blend(11.96+(s<0?.46:0)+p.air*.108,12.54-3.43*sin(handle),pull);
            double z=blend(8.66+up*p.foot*s*1.45,8.74+3.43*cos(handle),pull);
            if(busy){x=s*4.3;z=8.12;y=13.91;}
            sleeve(s,false,x,y,z);pivot(x,y,z,-17+17*pull,0,-s*12);
            if(!busy&&s<0){
                finish(METAL);
                cog(-.99,.61,.41,2.22,4*sin(p.now*.09),BRASS,LIGHT,9);
            }
            fist(s,.89);end();
        }
    }
    private void charge(){
        finish(WOOD);
        b(0,14.55,7.86,8.52,7.96,6.51,0xb9412e);
        for(int s=-1;s<=1;s+=2)b(0,14.55+s*2.81,7.86,8.61,.47,6.62,0x842519);
        b(0,14.55,7.86,8.66,3.14,6.68,PEARL);
        if(mid){
            for(int i=-1;i<=1;i+=2){
                b(2.62*i,15.48,11.26,2.01,.44,.17,INK);
                b(2.62*i,14.48,11.26,.43,2.36,.18,INK);
                b(.87*i,14.55,11.26,.44,2.47,.17,INK);
            }
            bar(-.68,15.42,11.29,.72,13.64,11.29,.42,.17,INK);
            bar(0,18.55,8,.53,20.24,8,.31,.31,BOOT);
        }
    }
    private void face(){
        double nod=-3+7.82*p.nod+6*p.inspect+2.2*check+2.8*p.talk*0.58-.18*p.air;
        pivot(0,23.14+.58*p.hello+p.breath,.12,nod,turn*.73+p.protest*12,
            1.17*p.air+4*p.inspect-2*check);
        finish(FUR);
        plate(0,.27,-.82,12.76,9.12,9.71,1.22,MINK);
        plate(0,-.17,.73,13.54,8.35,7.23,1.14,0x874624);
        for(int s=-1;s<=1;s+=2){
            pivot(6.23*s,2.52,-2.16,-7,15*s,-9*s);
            plate(0,0,0,3.54,3.73,2.48,.57,BROWN);
            plate(0,.15,1.16,2,2.1,.64,.31,0xb36848);
            end();
            plate(s*5.58,-.98,2.47,3.06,4.76,4.02,.64,MALT);
            b(s*5.61,-2.45,3.21,2.12,1.71,3.31,0xb1622c);
            if(mid){
                pivot(s*6.44,-1.8,1.96,15,0,s*21);
                b(0,0,0,1.4,2.85,3.15,0x71391d);end();
            }
        }
        finish(PLAIN);
        // One tired almond eye. The other socket holds a carriage with a slowly breathing iris.
        double eye=1-p.blink;
        pivot(-2.87,.94,4.46,0,0,-6);
        plate(0,0,0,4.18,2.09,.55,.42,PAW);
        b(.08,-.03,.32,3.61,max(.075,1.54*eye),.29,0xffdb9c);
        if(eye>.08){
            double focus=.34+turn*.012+p.inspect*.35;
            b(focus,0,.49,1.6,1.59*eye,.31,0x562e1c);
            b(focus+.05,-.015,.68,1.03,1.4*eye,.13,INK);
            b(focus-.23,.27*eye,.771,.47,.45*eye,.12,PEARL);
        }
        b(-.12,-.72,.47,3.64,.35,.32,MALT);
        pivot(.07,1.06+p.hello*.84+.4*p.inspect-.68*p.blink,.63,0,0,-9+9*p.hello);
        b(0,0,0,4.71,.86,.72,0x391f19);b(-.87,.4,.06,2.55,.33,.68,BROWN);end();
        end();
        finish(METAL);
        pivot(3.21,1.04,4.47,0,0,0);
        b(2.42,.22,-.48,2.75,1.15,.88,BOOT);
        b(.31,1.82,-.6,1.12,2.56,1.37,BOOT);
        pin(0,0,0,2.39,1.28,BOOT);
        m.cyl(0,0,.55,2.12,1.13,10,BRASS);
        pin(0,0,1.19,1.72,.23,LIGHT);
        double focal=.21*p.inspect+.21*check;
        pin(0,0,1.34+focal/2,1.43,.31+focal,BLACK);
        pin(0,0,1.55+focal,1.151,.21,0x165555);
        finish(PLAIN);
        m.glow(true);
        pin(.06,.03,1.68+focal,.84-.18*check+.064*p.air,.12,IRIS);
        m.glow(false);
        pin(-.04,-.04,1.76+focal,.465,.17,GLASS);
        b(-.41,.4,1.89+focal,.49,.43,.13,PEARL);
        if(close){
            for(int i=0;i<6;i++){
                double a=(i*60+17+focal*170)*PI/180;
                b(cos(a)*1.95,sin(a)*1.95,1.149,.171,.171,.099,PAW);
            }
            b(1.81,-1.69,.35,.65,.6,.84,STEEL);
        }
        end();
        // Hinged jaw, upper incisors locked to the skull.
        double open=p.talk*.95;
        finish(FUR);
        plate(0,-2.74-open*.44,4.61,8.48,2.71,2.07,.75,0x56301f);
        pivot(0,-3.08-open*.74,4.21,-4+open*10,0,0);
        plate(0,-.35,.27,6.41,1.46,3.26,.45,OLD);
        plate(0,.26,1.44,6.58,.96+open,1.18,.33,INK);
        if(open>.06)b(0,.31,2,3.49,.62*open,.27,0xd66c58);
        end();
        for(int s=-1;s<=1;s+=2){
            finish(FUR);
            pivot(2.31*s,-1.42,5.04,0,0,s*4);
            plate(0,0,0,4.71,2.63,2.51,.59,TAN);
            plate(.25*s,-.41,.74,4.64,1.89,1.74,.44,BEARD);
            if(close)for(int j=0;j<3;j++)
                b(s*(.29+j*.68),.07+(j%2)*.34,1.6,.311,.254,.13,0x65331d);
            end();
            finish(PLAIN);
            pivot(.966*s,-3.36,6.34,-6,0,s*2.9);
            plate(0,0,0,1.764,2.99,.91,.16,0xeaca87);
            b(-.055*s,.086,.47,1.39,2.69,.14,0xffe6af);
            b(-.35*s,-1.15,.56,.77,.13,.071,PEARL);end();
            if(mid)for(int j=0;j<3;j++){
                double y=-1.52+j*.38;
                bar(s*3.16,y,6.63,s*(7.88+j*.29),y+j*.45-.61+.226*check,6.21,.113,.121,j==0?BROWN:0xf7cb84);
            }
        }
        plate(0,-.26,5.96,4.31,1.75,2.34,.4,0x271619);
        b(-.48,.33,7.14,2.06,.29,.12,0x63413a);
        for(int s=-1;s<=1;s+=2)b(1.19*s,-.55,7.15,.69,.32,.11,0x140e11);
        helmet();
        end();
    }
    private void helmet(){
        finish(METAL);
        pivot(0,4.61,-.58,-5,0,-2);
        plate(0,.42,-.33,13.97,3.67,10.87,.74,OCHRE);
        plate(0,2.31,-.42,11.67,1.21,9.44,.52,YELLOW);
        b(0,1.44,-.37,2.73,3.84,10.57,OCHRE);
        b(0,-.81,-.29,14.31,.91,11.26,0x793d1c);
        b(0,-1.25,.84,14.72,.67,13.41,YELLOW);
        b(0,-1.52,6.73,13.17,.34,1.67,COPPER);
        b(0,-1.059,7.44,12.31,.32,.31,0xffdd85);
        for(int s=-1;s<=1;s+=2){
            b(s*5.19,.17,5.25,.99,1.45,.32,BRASS);
            pivot(7*s,-.21,.98,0,90,0);
            pin(0,0,0,1.46,1.36,BLACK);
            pin(0,0,s*.71,.81,.41,BRASS);end();
        }
        pivot(0,0,1,13-5*p.approve,0,0);
        plate(0,2.44,4.73,10.67,5.5,1.17,.89,BLACK);
        plate(0,2.44,5.22,10.16,4.88,.75,.81,MASK);
        plate(0,2.79,5.71,8.65,2.97,.41,.42,STEEL);
        b(0,2.88,5.94,8.13,2.41,.2,INK);
        b(0,2.89,6.088,7.37,1.82,.15,0x11383f);
        b(0,3.42,6.19,7.23,.38,.12,0x357079);
        pivot(-1.78,2.89,6.211,0,0,-32);
        b(0,0,0,.76,1.98,.11,0x79a09c);
        b(1.03,.62,0,.38,1.53,.1,0x457a80);end();
        for(int s=-1;s<=1;s+=2)stud(s*4.3,.99,5.74,.217);
        end();
        pivot(-5.41,.11,5.4,0,-8,0);
        pin(0,0,0,1.47,1.87,BLACK);pin(0,0,.976,1.21,.68,BRASS);
        m.glow(true);pin(0,0,1.34,.929,.29,0xffdf83);
        b(.13,.14,1.52,.98,.89,.14,0xffffbf);m.glow(false);
        end();end();
    }
}
