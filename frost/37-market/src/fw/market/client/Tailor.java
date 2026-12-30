package fw.market.client;

import static fw.market.client.Workshop.*;
import static java.lang.Math.*;

/** The fitter. Hinged forearms, a thin swallowtail waistcoat and a
 * brass eyeglass chain. The seated turn is split between spine and neck. */
final class Tailor extends Carving {
    static final int CREAM=0xf5ddb7,CUFF=0xc6a683,LACE=0xffefcf,OX=0x663428,RED=0xa4492c,
        HAIR=0x7d3523,SILK=0xce6638,HAZEL=0x502922,ROOT=0x40211c,TIP=0x241a20,
        NAVY=0x1b2c46,INDIGO=0x2d4463,DENIM=0x446281,ICE=0x8db0bc,ROSE=0xa83c38,
        FIG=0x522334,BRAID=0xdfa751,NEEDLE=0xebe6d3,TAPE=0xffc33f,UMBER=0x784831;
    private double measure,eye,line,reach,hold,load,needle,shape,swivel,u;
    Tailor(WorkRenderer renderer){super(renderer);}
    @Override void draw(){

        boolean present=p.phase==3||p.phase==4||p.phase==8||p.phase==9;
        boolean stitch=p.phase==5||p.phase==10;
        hold=present?pulse(p.age,-1,9,38,47):0;
        needle=stitch?pulse(p.age,-1,6,36,43):0;
        load=hold+needle;
        measure=p.sit*p.idle*pulse(p.beat,45,64,96,116);
        line=p.sit*p.idle*pulse(p.beat,61,72,93,103);
        shape=p.sit*p.idle*pulse(p.beat,52,61,108,119);
        reach=p.phase==2?pulse(p.age,0,15,37,51):0;
        u=p.stand;
        // The swivel stool faces the open side of the atelier between jobs.
        double guest=abs(p.gaze)>3?p.gaze*1.14:0;
        double visitor=p.sit*(1-.76*max(measure,load))*(1-p.idle);
        double rest=-(78+3*wave(p.now,0,201))*p.idle*p.sit*(1-measure);
        swivel=p.portrait?0:rest*.78-Math.clamp(guest*.44,-53,53)*visitor;
        eye=p.portrait?0:rest*.62-Math.clamp(guest*.67,-69,69)*visitor;
        if(!p.portrait){
            m.push();m.ry(p.actorYaw);m.move(p.deskX,p.deskY+19.2,p.deskZ);m.ry(-p.deskYaw);
            ironHat();end();
        }
        tail();
        legs();
        double tilt=measure*6+needle*8+9*reach+4*p.pace;
        pivot(0,9.43+u*4.12+p.travel*.69,0,tilt,swivel,-p.foot*1.72);
        m.move(0,-9.43+p.breath,0);
        livery();arms();head();
        end();
    }
    private void tail(){
        double b=p.sit;
        pivot(1.37,11.86+1.79*u,-1.16,-7-35*u,19+4*wave(p.now,0,101),4);
        finish(FUR);
        plate(0,0,-2.61,3.83,3.72,7.26,.69,HAIR);
        pivot(0,0,-5.64,-40+69*u,35,0);
        plate(0,0,-2.8,4.76,4.07,6.21,.66,RED);
        pivot(0,-.32,-5.02,42-16*u,24,0);
        plate(0,0,-3.15,5.25,4.38,6.9,.86,0x923922);
        if(mid)b(-1.39,1.9,-3.12,1,1.11,4.11,0xb64c2e);
        pivot(0,0,-5.49,51-20*u+3*p.air,11,0);
        plate(0,0,-2.35,4.6,4.25,5.32,.82,HAIR);
        pivot(0,0,-4.65,33+12*p.hello,-8,0);
        plate(0,0,-1.81,3.54,3.7,4.53,.61,HAZEL);
        plate(0,.01,-4.61,2.77,3.41,2.57,.79,TIP);
        b(.22,.15,-6.23,1.63,2.01,1.58,TIP);
        end();end();end();end();end();
    }
    private void legs(){
        for(int s=-1;s<=1;s+=2){
            double step=p.foot*s;
            double toeZ=6.86*p.sit+step*4.92,foot=2.49+max(0,p.walk*s*2.35)+p.sit*(s==1?.26:0);
            double knee=7.29+1.93*p.sit+max(0,p.walk*s*2.46),x=s*2.02,z=step*2.47+6.97*p.sit+1.06;
            finish(TWILL);
            double a=along(x,10.43+4.06*u+p.travel*.61,.5,x,knee,z);
            b(0,a*.48,0,3.62,a+1.54,3.62,NAVY);end();
            bar(x,knee,z,x,foot,toeZ,2.71,2.82,INDIGO);
            plate(x,knee,z,3.45,3.41,3.25,.42,INDIGO);
            finish(HIDE);
            pivot(x,foot-2.66,toeZ,step*u*8+s*1.15,7*s,0);
            b(0,2.76,.05,3.19,3.91,3.65,HAZEL);
            b(0,4,.02,3.36,.74,3.79,UMBER);
            b(0,3.61,.01,3.38,.22,3.81,BRAID);
            b(0,.56,1.12,3.47,.72,5.84,ROOT);
            plate(0,1.63,1.31,3.49,1.85,5.52,.42,0x633425);
            b(0,1.28,3.42,3.56,1.04,1.41,HAZEL);
            if(mid){
                for(int j=0;j<2;j++)bar(-1,2.21+j*.53,2.29,1,2.47+j*.53,2.28,.27,.25,UMBER);
                stud(s,2.54,2.01,.31);
            }
            end();
        }
    }
    private void livery(){
        finish(TWILL);
        plate(0,13.63,-.06,7.68,9.03,5.63,.88,NAVY);
        plate(0,18.42,-.33,9.48,6.58,5.85,.81,INDIGO);
        plate(0,11.44,-.06,8.52,4.12,6.03,.61,NAVY);
        finish(LINEN);
        plate(0,18.93,2.61,4.13,5.17,1.27,.79,CREAM);
        for(int s=-1;s<=1;s+=2){
            finish(TWILL);
            pivot(2.62*s,15.95,2.74,0,0,-s*13);
            plate(0,0,0,3.52,10.61,1.24,.64,INDIGO);
            seam(-s*1.37,-4.21,.64,0,.59,15,BRAID);
            b(-1.33*s,2.17,.77,1.36,5.79,.63,DENIM);
            b(-s*1.78,1.93,1.13,.174,4.71,.22,LIGHT);
            pivot(.06,3.81,.58,0,0,24*s);
            b(0,0,0,1.07,1.77,.57,ICE);end();
            b(.29, -1.87,.69,2.52,.55,.44,0x172636);
            b(.33, -1.64,.92,2.31,.16,.13,BRAID);end();
            pivot(s*2.78,11.31,-2.51,7,0,s*7);
            plate(0,-1.44,0,3.53,7.91,1.06,.92,INDIGO);
            seam(1.34*s,-4.12,-.57,0,.67,8,LIGHT);end();
        }
        finish(HIDE);
        b(0,11.51,0,8.67,1.56,6.69,HAZEL);
        b(0,11.43,3.57,2.47,1.02,.52,BRASS);
        b(0,11.44,3.87,1.76,.42,.19,HAZEL);
        finish(PLAIN);
        if(mid)for(int j=0;j<3;j++)stud(-.28,13.36+j*1.38,3.64,.44);
        // Fob chain and the familiar embroidered scissors on the back.
        if(close){
            for(int j=0;j<9;j++){
                double v=j*.125;
                b(.89+2.53*v,14.81-4.9*v*(1-v)+v*.29,4.02,.28,.32,.24,j%2==0?BRAID:LIGHT);
            }
            b(-2.87,16.47,3.48,2.04,.41,.13,ROSE);
            for(int i=0;i<3;i++){
                double x=-2.56-i*.37;
                bar(x,16.61,3.65,x-.28,17.35+i*.26,3.65,.09,.09,EDGE);
                pin(x-.28,17.47+i*.26,3.67,.173,.19,i==1?ICE:RED);
            }
        }
        finish(WOOL);
        plate(0,17.52,-3.41,6.82,5.79,.47,.69,FIG);
        if(mid){
            seam(-2.66,19.92,-3.71,.64,0,9,BRAID);seam(-2.66,15.1,-3.71,.64,0,9,BRAID);
            for(int s=-1;s<=1;s+=2){
                pin(.82*s,16.37,-3.72,.67,.15,LIGHT);pin(.82*s,16.37,-3.84,.37,.11,FIG);
                bar(.67*s,16.81,-3.77,-1.51*s,19.15,-3.77,.32,.21,BRAID);
            }
        }
        finish(LINEN);plate(0,21.04,0,6.62,2.13,6.01,.63,CREAM);
        for(int s=-1;s<=1;s+=2){
            pivot(1.77*s,20.45,3.47,0,0,-s*22);
            b(0,0,0,1.64,2.73,.69,LACE);end();
            finish(WOOL);pivot(1.32*s,19.44,4.01,0,0,6*s);
            plate(0,0,0,2.37,2.34,1.01,.48,FIG);
            b(.14*s,.18,.52,1.65,.47,.11,0xb23b3f);end();
        }
        plate(0,19.33,4.56,1.31,1.41,.84,.21,ROSE);
        stud(0,19.3,5.14,.42);
    }
    private void sleeve(int s,double x,double y,double z){
        // Offset the elbow before lowering the hand. A walking wrist swings
        // opposite its boot, leaving clearance for the belt and coat pockets.
        double free=freeArm(s);
        double xx=blend(s*(6.71+measure*.36)+x*.126,s*(6.54+.19*p.pace),free);
        double yy=blend(13.98+measure*2+needle*1.48+hold*.83+reach,14.31+.52*abs(p.foot),free);
        double zz=blend(1.61+z*.307, -1.02-2.23*p.foot*s,free);
        finish(LINEN);
        double a=along(4.16*s,19.37,-.3,xx,yy,zz);
        b(0,1.52,0,3.04,4.27,3.47,CREAM);
        b(0,a*.6,0,2.77,a*.57,2.92,0xd7b58d);
        b(0,a-1.94,0,3.17,1.52,3.29,LACE);
        b(0,a-1.8,0,3.21,.26,3.35,CUFF);end();
        finish(METAL);
        pivot(xx,yy,zz,0,90,0);
        pin(0,0,0,1.53,2.78,HAZEL);pin(0,0,s*1.41,1.12,.65,BRASS);
        pin(0,0,s*1.68,.64,.34,0x523920);end();
        finish(HIDE);
        double len=along(xx,yy,zz,x,y,z);
        b(0,len*.51,0,1.751,len,1.96,HAIR);
        b(0,len*.41,0,2.21,max(len*.48,.84),2.24,ROOT);
        b(0,len*.25,0,2.27,.41,2.29,UMBER);
        b(0,len*.59,0,2.29,.43,2.36,UMBER);
        b(0,len*.66,0,2.21,.19,2.26,BRAID);
        b(0,len-.98,0,2.53,1.24,2.61,CREAM);
        b(0,len-.9,0,2.6,.38,2.68,LACE);
        end();
    }
    private void digits(int s,double turn,double free){
        finish(FUR);
        plate(0,0,0,2.37,2.17,2.68,.44,HAZEL);
        finish(HIDE);
        b(0,-.24,.63,2.44,1.71,1.68,ROOT);
        for(int j=0;j<3;j++){
            pivot(s*(.48-j*.54),.23,1.21,-33+turn-j*12,(-26-j*3)*s,0);
            b(0,0,.54,.52,.57,1.72,j==2?HAIR:HAZEL);
            pivot(0,0,1.24,57-turn*.44,0,0);
            b(0,0,.31,.49,.53,1.12,TIP);
            if(close)b(0,0,.95,.32,.39,.42,j==0&&s==1?LIGHT:0xb26b42);
            end();end();
        }
        pivot(-s,.51,.51,21,(-40+15*free)*s,0);plate(0,0,.54,.78,1.04,1.8,.29,HAIR);end();
    }
    private double freeArm(int side){
        return u*(1-max(max(shape,load),side==1?reach:p.hello));
    }
    private void arms(){
        double wrist=wave(p.now,0,46);
        double hy=21.52+.15*p.breath,hz=14.1;
        if(p.portrait&&shape>.08){
            pivot(0,hy-1.6,hz,0,0,0);
            ironHat();end();
        }
        if(hold>.01)pack(hold);
        for(int s=-1;s<=1;s+=2){
            double clear=step((u-.04)/.49);
            double drop=step((u-.2)/.8);
            double sweep=-p.foot*s;
            double x=s*(4.21+clear*(2.89+.12*wrist+.22*p.pace));
            double y=blend(13.39+.08*s*wrist,9.58+1.92*sweep*sweep+.13*s*wrist,drop);
            double z=blend(6.21,.83+.17*s*wrist+sweep*4.09,drop);
            if(s==-1){
                x=blend(x,-7.42,p.hello);y=blend(y,19.35+.48*wrist,p.hello);z=blend(z,6.42,p.hello);
            }else{
                x=blend(x,5.63,reach)+u*1.03*sin(PI*reach);y=blend(y,22.64,reach);z=blend(z,8.48,reach);
            }
            x=blend(x,s*4.76,shape);y=blend(y,hy+(.6+s)*line,shape);
            z=blend(z,hz+line*1.77,shape);
            x=blend(x,s*3.85,hold);y=blend(y,18.05,hold);z=blend(z,7.88,hold);
            x=blend(x,s*2.91,needle);y=blend(y,18.95+(s==1?sin(p.age*1.11)*1.31:0),needle);z=blend(z,7.62,needle);
            // Lift the wrist around the hem before drawing the work inwards.
            // At either end the fingers still meet the original prop anchors.
            double arc=u*sin(PI*max(shape,load));
            x+=s*1.55*arc;z+=2.47*arc;
            sleeve(s,x,y,z);
            double free=freeArm(s);
            pivot(x,y,z,blend(-9+10*shape-18*reach-(s<0?35*p.hello:0),71-16*sweep,free),
                blend(-22,-7,free)*s,blend(6,11,free)*s);
            digits(s,31*shape+33*hold,free);
            end();
            if(s<0&&shape>.08){
                finish(LINEN);
                pivot(x-.86,y+.53,z+.17,-12,0,-13+6*wrist);
                b(0,-2.31,0,1.24,4.78,.14,TAPE);
                if(close)for(int j=0;j<7;j++)b(-.34,-.6-j*.53,.104,(j%3==0?.58:.34),.097,.06,ROOT);
                b(0,-4.66,0,1.33,.5,.21,BRASS);
                end();
            }
        }
        if(mid){
            finish(LINEN);
            // The spare end of the tailor's tape, folded behind the waistcoat.
            pivot(3.43,20.56,2.52,0,0,8);
            b(0,-1.73,0,1.34,4.55,.61,TAPE);
            b(0,-4.55,.21,1.23,2.21,.27,0xd89a2d);
            if(mid)for(int i=0;i<8;i++)b(.372,-.21-i*.571,.37,i%3==0?.51:.33,.13,.09,ROOT);
            end();
        }
    }
    private void ironHat(){
        finish(METAL);
        plate(0,2.6,0,8.48,4.19,7.99,.48,0x899aa1);
        b(0,4.57,0,7.57,1.27,7.63,0xc0cacf);
        b(0,5.22,.1,3.6,.17,4.51,0xdde8e7);
        b(0,2.34,4.07,8.12,2.29,.29,0xaabdc3);
        b(0,.84,3.89,8.61,.71,.87,0x404f5e);
        for(int s=-1;s<=1;s+=2){
            plate(3.46*s,-.62,0,1.63,3.2,7.65,.23,0x83969e);
            b(3.49*s,-1,3.89,1.61,1.44,.34,0x576878);
            pin(s*3,.91,4.28,.27,.12,STEEL);
        }
        b(0,-.24,-3.39,7.61,3,1.02,0x536670);
        b(-1.88,3.48,4.22,2.14,.52,.11,0xdce9e9);
        if(line>.005&&measure>.2){
            double h=line*1.15;
            b(0,1.67,4.39,8.84,h,.18,TAPE);
            b(0,1.67,4.528,1.54,h,.19,BRASS);
            for(int j=-7;j<=7;j++)b(j*.59,1.94,4.56,.091,h*(j%3==0?.46:.28),.061,ROOT);
            for(int s=-1;s<=1;s+=2)b(4.36*s,1.67,.31,.17,h,8.02,TAPE);
        }
    }
    private void pack(double f){
        pivot(0,18.41-(1-f)*5.19,8.02+(1-f)*1.13,1+27*(1-f),0,0);
        finish(HIDE);
        plate(0,0,0,7.42,7.58,4.46,.51,UMBER);
        plate(0,2.14,.24,7.85,3.57,5.29,.72,0x996039);
        plate(0,-1.56,2.44,6.42,3.18,1.61,.36,OX);
        for(int s=-1;s<=1;s+=2){
            b(s*2.21,.34,3,1,6.53,.61,ROOT);
            b(s*2.21,.54,3.41,1.46,1.54,.35,BRASS);
            b(s*2.21,.65,3.63,.93,.74,.19,HAZEL);
        }
        b(0,4.09,0,2.88,.59,.79,ROOT);
        end();
    }
    private void head(){
        double angle=1.5+3*p.air+11.7*measure+9*needle+9*p.nod-3.1*p.hello;
        pivot(0,24.3+p.breath,0,angle,eye+11*p.protest+5*p.hello,-1.7*p.air+7*p.inspect-4*line);
        finish(FUR);
        plate(0,.61,-1.16,9.23,9.03,7.36,1.22,HAIR);
        plate(0,.61,.41,9.75,8.29,6.42,1.12,RED);
        plate(0,-1.52,-.35,8.63,5.91,7.16,1.17,SILK);
        plate(0,-2.61,.91,6.7,4.59,6.35,.61,0xf2bc76);
        for(int s=-1;s<=1;s+=2){
            pivot(s*4.31,4.15,-1.81,-9+3*p.inspect,15*s,
                s*(-17+10*max(0,p.hello)+wave(p.now,s*6,87)*3));
            plate(0,.17,0,3.98,4.32,2.4,.84,HAZEL);
            plate(.06*s,.16,.53,3.39,3.82,1.84,.77,SILK);
            plate(.09*s,.21,1.46,2.4,2.76,.41,.61,0xd18c60);
            b(.19*s,-.41,1.73,1.66,1.17,.23,0xa5573b);
            if(s==1){
                pin(.78,-1.21,1.51,.49,.59,BRASS);
                b(.78,-1.22,1.91,.54,.49,.19,LIGHT);
            }
            end();
            // The sable mask is darker than the throat, with a cream edge swept up the cheek.
            pivot(3.43*s,-.39,2.72,0,s*21,s*22);
            plate(.15*s,-.63,.43,3.47,2.52,2.25,.48,0xb85831);
            plate(.21*s,-1.83,.24,2.77,1.29,2.61,.33,0xdf8f51);
            b(.73*s,-2.11,.61,1.42,.59,1.71,0xf8c178);end();
            pivot(2.51*s,1.4,3.43,0,5*s,s*2);
            plate(0,.16,.14,4.42,3.47,1.46,.57,HAZEL);
            double blink=1-p.blink;
            b(.14*s,-.05,.94,3.13,max(.105,1.62*blink),.38,0xffe6be);
            if(blink>.046){
                double h=-s*.337+.19*p.hello;
                b(h,-.05,1.17,1.67,1.67*blink,.27,0x68401f);
                b(h,-.05,1.34,.83,1.6*blink,.16,INK);
                b(h-.37,.21,1.45,.49,.44*blink,.13,LACE);
            }
            b(.22*s,.63-.72*p.blink,1.32,3.41,.45,.32,ROOT);
            b(.15*s,-.79,1.24,2.82,.31,.23,OX);
            pivot(0,1.59+(s<0?.46:0)+p.hello*.31+max(0,s*p.inspect*.36),1.02,0,0,s*(s>0?5:-14)-p.hello*5);
            plate(0,0,0,3.83,.69,.79,.19,ROOT);
            b(-.53*s,.34,.1,1.74,.34,.71,HAIR);end();end();
        }
        // Long, pale, movable muzzle. The nose remains ahead of the reading glasses.
        pivot(0,-2.43-p.talk*.54,4.04,3+p.talk*13,0,0);
        plate(0,0,1.83,4.52,1.45,3.87,.46,0xe39c59);
        b(0,.72,2.23,4.04,.41,3.28,TIP);
        b(0,.74,3.17,2.31,.49,.94,0x9a4a45);end();
        plate(0,-.84,4.48,5.26,2.61,4.76,.46,0xd67841);
        plate(0,-1.19,6.17,4.39,1.92,3.5,.51,0xefaf6a);
        for(int s=-1;s<=1;s+=2){
            b(1.02*s,-1.52,7.24,1.94,.76,1.89,0xffdb94);
            for(int j=0;j<2&&mid;j++)bar(1.53*s,-1.31-j*.37,7.7,s*(4.67+j*.51),-1.11-j*.66,7.11,.087,.089,0xf4ca89);
        }
        finish(PLAIN);
        plate(0,-.59,7.94,2.79,1.36,1.47,.35,TIP);
        b(-.64,-.21,8.71,.86,.28,.14,0x996c51);
        b(0,-1.14,8.56,.52,.39,.17,0x261d1e);
        eyewear();cap();
        end();
    }
    private void eyewear(){
        double inspect=p.inspect+measure;
        pivot(0,.04+min(1,inspect)*.57,5.41,-5,0,-1.5);
        finish(METAL);
        for(int s=-1;s<=1;s+=2){
            pivot(2.62*s,0,0,0,5*s,0);
            b(0,-.7,0,2.74,.19,.27,LIGHT);
            b(0,.69,0,3.51,.21,.33,BRASS);
            for(int i=-1;i<=1;i+=2){
                bar(i*1.65,.69,0,i*1.31,-.71,0,.19,.22,BRAID);
                if(close)pin(i*1.57,.58,.13,.166,.22,LIGHT);
            }
            bar(s*1.59,.48,0,s*2.15,1.15,-5.37,.19,.19,BRASS);
            if(close)bar(s*.5,.34,.02,s*.87,-.37,.02,.15,.15,ICE);
            end();
        }
        b(0,.67,0,2.12,.24,.31,LIGHT);
        if(close)for(int j=0;j<10;j++){
            double q=j/9.;
            b(4.44+.85*sin(PI*q),.43-2.37*sin(PI*q)+1.12*q,5.22*(-q),.21,.26,.23,j%2==0?BRASS:LIGHT);
        }
        end();
    }
    private void cap(){
        // Asymmetrical pieced felt cap with two pearl-headed pins.
        finish(WOOL);
        pivot(.18,5.18,-.21,-6,-3,-9);
        plate(0,-.22,0,9.67,2.13,7.25,.62,FIG);
        plate(.41,.89,-.34,9.46,1.28,7.16,.5,ROSE);
        plate(1,1.65,-.56,6.67,.88,6.14,.42,FIG);
        b(0,-.36,3.67,9.36,.41,.24,BRAID);
        b(-.85,-1.12,3.32,7.53,.61,2.51,0x743135);
        seam(-3.89,-1.06,4.63,.61,0,10,0xc38953);
        b(-.71,1.94,-.77,1.36,.71,1.29,HAZEL);
        if(mid)for(int i=0;i<2;i++){
            bar(2,.03,3.84,3.66+i*.97,2.13-i*.69,3.34,.169,.16,EDGE);
            pin(3.66+i*.97,2.13-i*.69,3.34,.42,.67,i==0?LIGHT:ICE);
        }
        end();
    }
}
