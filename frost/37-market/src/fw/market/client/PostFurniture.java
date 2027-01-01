package fw.market.client;

import fw.market.ServicePoint;

import static fw.market.client.Workshop.pulse;
import static java.lang.Math.*;

/** The postal hall. Model axes are in the same orientation as the service
 * hatch and its click guard. There are no item frames or breakable cargo. */
final class PostFurniture extends ShopStreet.Fittings {
    static final int PLUM=0x6a1d32,RUBY=0xaa3028,CARMINE=0xd14d37,VELVET=0x69232d,
        LAPIS=0x264964,FIR=0x174138,LEAF=0x448060,WRAP=0xb7783c,EDGE2=0xf5c679,
        CARD=0xdba669,HEMP=0xecd194,OAK=0x8e5732,JUTE=0xbe9150,TEA=0xb5c675,
        BRASS2=0xd29942,BRICK=0x573223,LINING=0x934135,AUBERGINE=0x483742;
    private static final int[] CLOTH={JADE,RUBY,LAPIS,WRAP,PLUM};
    private double gust,age;
    PostFurniture(WorkRenderer renderer){super(renderer);}
    @Override void draw(){
        var actor=Workshop.byRole("grinch");
        age=actor==null?1e6:now-actor.packAt;
        gust=wave(now,0,151)+.55*wave(now,0,99);
        boolean detail=mid;mid=within(48);
        frontage();mailbox();mid=detail;
        if(!within(42))return;
        hatch();stock();sorter();
        if(within(29)){trolley();line();office();}
    }
    private void letter(double x,double y,double z,double s,boolean gold){
        pivot(x,y,z,0,0,0);m.scale(s,s,s);
        finish(LINEN);
        plate(0,0,0,18,11,1.66,1.08,gold?GOLD:HEMP);
        b(0,0,.92,16.91,9.82,.38,gold?CREAM:PAPER);
        b(0,-3.9,1.21,16.68,1.35,.27,gold?LIGHT:HEMP);
        for(int d=-1;d<=1;d+=2){
            bar(7.91*d,4.52,1.33,0,-.8,1.33,.75,.53,OAK);
            bar(7.93*d,-4.41,1.28,3.41*d,1.16,1.28,.39,.39,JUTE);
        }
        finish(METAL);
        pin(0,-.63,1.91,2.38,1.12,PLUM);pin(0,-.51,2.54,1.94,.76,RUBY);
        if(mid){
            pin(0,-.4,2.97,1.2,.19,GOLD);
            b(0,-.39,3.12,.51,1.37,.22,BRONZE);
            b(0,-.41,3.13,1.37,.41,.19,BRONZE);
        }
        end();
    }
    private void frontage(){
        // Winged letter hangs on two iron dogs above the centre of the passage.
        at(.5,6.17,-7.41,180);
        for(int d=-1;d<=1;d+=2){
            bar(d*14,-16,-2,d*14,2,-23,2.75,2.8,IRON);
            b(d*14,-8,0,2.91,19,3.14,EBONY);
            finish(METAL);
            for(int i=0;i<4;i++){
                double v=i*3.18;
                pivot(d*(27-i*.96),5.72-v,-2+i*.27,0,0,d*(8+3*i));
                plate(0,0,0,24-i*3.65,4.27,2.79,1,BRONZE);
                plate(0,.66,1.43,23-i*3.65,3.14,.86,.75,GOLD);
                b(0,1.35,1.89,20-i*3.65,.46,.41,CREAM);
                end();
            }
            pin(18.89*d,-.73,.65,6,2.88,FIR);
            pin(18.89*d,-.73,2.24,4.86,.97,BRONZE);
            pin(18.89*d,-.73,2.96,2.95,.72,GOLD);
        }
        plate(0,0,0,34,24,3.25,4.26,FIR);
        letter(0,0,2.34,1.75,true);
        end();
        // Lines of enamel and brass on the downpipes, icicles at the ends.
        for(int s=-1;s<=1;s+=2){
            at(.5+s*2.99,2.24,-7.11,180);
            finish(METAL);
            b(0,0,0,15.92,4.6,2.11,FIR);b(0,1.7,1.36,15.76,.66,.68,BRASS2);
            for(int i=-1;i<=1;i++)stud(i*5,.07,1.41,.63);
            b(0,-9,0,13,12,1.68,VELVET);b(0,-9,1.02,10.64,9.71,.56,RUBY);
            arrow(0,-9,1.5,90,CREAM);end();
            at(.5+s*5.89,5.89,-6.14,180);
            finish(METAL);
            b(0,-6,0,7,10,5,FIR);
            b(0,-11,0,4.63,4,4.72,IRON);
            for(int i=0;i<4;i++)b(i*6.37-9.57,-1.47,1.07,1.4+(i%2),6.6+i%3*3,1.6,SNOW);
            end();
            at(.5+s*5,2.5,-5.06,180);
            finish(WOOD);rim(0,0,0,46.94,47.41,2.6,EBONY);
            for(int j=-1;j<2;j++)b(j*14.75,0,0,1.63,47,2.13,PINE);
            for(int i=-1;i<=1;i++)b(0,13*i-3,.12,46.77,1.89,2.24,PINE);
            band(0,-24,1,49,OAK);band(0,24,1,49,FIR);
            if(mid)glass(-23,-22.9,0,46,46.86);
            end();
        }
        at(.5,3.92,-8.12,180);
        band(0,1.77,0,112,EBONY);
        for(int i=-3;i<=3;i++){
            int c=i%2==0?RUBY:CREAM;
            finish(TWILL);plate(i*16,-1.2,0,15.94,5.78,1.6,2,c);
            b(i*16,-3.2,.89,11.38,.68,.34,BRASS2);
        }
        end();
        at(.5,12.23,-2.16,180);
        plate(0,0,0,22.64,27.34,3,7,FIR);
        finish(METAL);
        pin(0,0,1.77,10.87,2,GOLD);pin(0,0,2.86,9.77,1,PLUM);
        washer(-1,-1.64,4,4.37,1.5,1.37,GOLD,14);
        bar(-6,4.33,4,1,-1.75,4,1.79,1.17,GOLD);
        bar(1,-1.75,4,5.4,4.64,4,1.68,1.14,GOLD);
        bar(2.4,6.04,4,7.23,2.73,4,2.09,1.44,GOLD);
        end();
    }
    private void box(double x,double y,double z,double w,double h,double d,int c,int ribbon,boolean label){
        finish(LINEN);
        plate(x,y+h*.5,z,w,h,d,min(1,h*.15),c);
        b(x,y+h*.72,z+d*.5,w*.96,.34,.23,EBONY);
        b(x,y+h*.86,z,w+.69,h*.24,d+.54,c);
        finish(TWILL);
        b(x-w*.23,y+h*.5,z,1.46,h+.27,d+.84,ribbon);
        b(x,y+h*.5,z+d*.08,w+1,h+.25,1.5,ribbon);
        if(mid&&label){
            pivot(x+w*.14,y+h*.5,z+d*.5+.35,0,0,-5);
            plate(0,0,0,min(w*.48,5.99),h*.37,.36,.33,PAPER);
            b(-.52,0,.27,w*.26,.48,.21,PINE);b(0,-.77,.27,w*.2,.36,.18,JUTE);
            end();
        }
        if(close){
            for(int s=-1;s<=1;s+=2)bar(x-w*.23,y+h+.35,z+d*.08,x-w*.23+s*1.76,y+h+1.83,z+d*.04,1.3,1,ribbon);
        }
    }
    private void mailbox(){
        for(int d=-1;d<=1;d+=2){
            at(.5+5*d,0,-5.53,180);
            finish(WOOD);
            for(int j=-1;j<=1;j+=2){
                b(0,1.28,5.78*j,45.77,2.56,2,EBONY);
                bar(19.6,1.34,j*5.78,23.36,5.94,j*5.78,2,2,OAK);
                b(0,4.23,5.78*j,39.6,5.26,1.08,OAK);
            }
            b(0,3.82,0,43.93,2.23,12.21,OAK);
            box(-13,5,0,13,9,10,d==1?WRAP:JADE,HEMP,false);
            box(2,5,0,13,11.47,9,d==1?FIR:PLUM,GOLD,true);
            box(15,5,0,10,7,10.65,CARD,VELVET,true);
            end();
            at(.5+5*d,1.01,-3.56,180);
            box(-7,0,0,13.43,11,10,CARD,CHERRY,false);
            box(8,0,0,14.2,13,12.32,JADE,HEMP,true);
            box(8,13.96,.21,11,9,9,WRAP,CHERRY,false);
            end();
        }
    }
    private void hatch(){
        // Wire wicket, weighed sacks, a bell whose little clapper follows
        // the same terminal frame as the sealed parcel at the till.
        double parcel=aim(ServicePoint.WRAP),mail=aim(ServicePoint.LETTER);
        double handover=pulse(age,28,40,52,75)+.32*parcel;
        double arm=pulse(age,31,37,42,62);
        at(3,1,.43,180);
        finish(WOOD);plate(0,-6,0,33,13,16.3,1,OAK);
        b(0,0,0,33.44,2.1,18.96,PINE);
        b(0,1.31,0,34,.88,19.65,JUTE);
        b(0,-6.2,8.33,30.73,8.2,.53,FIR);
        letter(0,-6.18,8.85,.59,false);
        for(int s=-1;s<=1;s+=2){
            finish(METAL);b(15.27*s,16,0,1.43,32,1.46,BRASS);
            b(15.27*s,3.83,0,2.41,4.35,2.4,BRONZE);
            b(15.27*s,28,0,2.22,5.35,2.2,BRONZE);
        }
        finish(METAL);plate(0,26.82,0,30,9,1.23,.57,FIR);
        b(0,22.83,0,30,1,1.85,GOLD);
        b(0,31.43,0,30,1.4,1.26,GOLD);
        for(int i=-2;i<=2;i++){
            int s=i*6;
            plate(s,26.62,1.16,4.63,6.32,.56,.67,EBONY);
            b(s,26.63,1.66,4.26,5.83,.57,i==-1?RUBY:WRAP);
            b(s,26.53,2,2.74,2,.41,HEMP);
            b(s,26.43,2.21,1.63,.32,.23,JADE);
        }
        if(mid){
            for(int i=1;i<=5;i++){
                double dx=16.09-i*1.78;
                b(dx,18.44,0,.49,9.25,1.2,BRASS);
                b(-dx,18.44,0,.49,9.25,1.2,BRASS);
            }
            b(-11.38,14,0,7.86,.47,1.38,BRASS);
            b(11.38,14,0,7.86,.47,1.38,BRASS);
            pivot(0,25.9,3.1,-.54*gust,0,arm*23*wave(age,0,8));
            b(0,-2.61,0,.51,5.22,.42,GOLD);
            b(0,-6,0,4.47,3,4.61,BRASS);
            b(0,-7.42,0,6.68,1.15,6.82,GOLD);
            b(.69*arm,-8.56,.42,1.36,1.17,1.31,IRON);end();
        }
        // The quarter turn of the pan, the paper sleeve and brass pointer.
        pivot(4.63,1.77,2.35,0,0,0);
        plate(0,1.22,0,13.66,2.43,8.24,.65,JADE);
        b(0,3.58,0,6.82,3.25,3,BRONZE);
        pin(0,3.6,2.78,4,2.93,IRON);
        pin(0,3.6,4.32,3.62,.66,COPPER);
        finish(PLAIN);pin(0,3.6,4.8,3.08,.54,HEMP);
        if(mid){
            pivot(0,3.6,5.115,0,0,-72);
            for(int i=0;i<9;i++){
                b(0,2.4,0,.24,i%2==0?.79:.48,.125,i<2?RUBY:EBONY);
                m.rz(18);
            }
            end();
            pivot(0,3.6,5.32,0,0,55-114*handover);
            b(0,.92,0,.28,2.81,.22,RUBY);end();
            pin(0,3.6,5.51,.64,.31,EBONY);
        }
        finish(METAL);
        b(0,7.21-handover,0,4.22,3.41,3,BRONZE);
        plate(0,8.8-handover,0,14.55,.97,8.35,.42,BRASS2);
        // Anonymous stock only. No driver, address or contents are exposed here.
        box(0,9.31-handover,0,11.24,5.81,7,JADE,GOLD,true);
        // Same green paper, amber cross and red wax as the parcel in hand.
        if(mid){
            finish(TWILL);
            double sway=.14*gust+3.1*parcel;
            b(-2.51,15.77-handover,.44,1.72,1.29,1.59,EDGE2);
            pivot(-2.51,15.33-handover,3.8,0,0,4*sway);
            bar(0,0,0,-1.47,-2.62,.45,.69,.27,GOLD);
            bar(0,0,0,.98,-2.63,.45,.74,.27,EDGE2);end();
            pin(3.13,11.81-handover,4.13,.91,.39,RUBY);
            catchLight(3.12,11.82-handover,4.42,.97,parcel);
        }
        end();
        reel(-10,1.74,2.21,2.69,PLUM);
        reel(-5.09,1.74,4.08,1.72,JADE);
        b(-7,1.97,-3.75,11,.35,5.72,CREAM);
        pivot(-7,2.41,-5.95,-18*mail,0,0);
        b(0,0,2.27,8,.37,4.71,HEMP);
        for(int d:new int[]{-1,1})bar(3.93*d,.24,4.58,0,.24,1.47,.16,.17,0x985b31);
        pivot(0,.27,1.8,-90,0,0);pin(0,0,.12,.87,.27,RUBY);catchLight(0,.24,.31,.64,mail);end();end();
        end();
        at(3,3.37,-.15,180);
        band(0,0,0,34,JADE);end();
    }
    private void reel(double x,double y,double z,double r,int c){
        pivot(x,y,z,-90,0,0);
        finish(WOOD);pin(0,0,.43,r,.86,OAK);
        pin(0,0,r+.82,r*.84,2*r,c);
        if(close)for(int i=1;i<=3;i++)pin(0,0,.87+r*i*.5,r*.88,.23,c);
        pin(0,0,1+2*r,r,.51,CARD);pin(0,0,1.41+2*r,r*.46,.41,BRONZE);
        end();
    }
    private void stock(){
        for(int s=-1;s<=1;s+=2){
            at(.5+6*s,1,3.5,-90*s);
            finish(WOOD);
            b(0,31,-6,47,63.4,2,PINE);
            for(int j=0;j<=4;j++){
                double h=15.61*j;
                finish(WOOD);
                b(0,h,0,48.26,.94,16.74,OAK);
                b(0,h,8.61,48.62,1.23,.97,BRICK);
                if(j==4)break;
                for(int i=0;i<3;i++){
                    int k=3*j+i+(s>0?1:0);
                    double x=-15.82+i*15.82;
                    if(k==7){
                        reel(x-4,h+.54,1,2.74,JADE);
                        reel(x+2,h+.54,1,2.61,CARMINE);
                    }else if(k%4==0){
                        box(x,h+.56,0,12.78,11+(i%2),10.16,CLOTH[(k+3)%5],GOLD,true);
                    }else{
                        drawer(x,h+7.61,0,k);
                    }
                }
            }
            for(int j=-3;j<=3;j+=2){
                int c=abs(j)==3?PINE:BRICK;
                b(j*7.91,31.26,7.16,1.49,63.46,2.54,c);
            }
            end();
        }
        at(1.5,1,5.5,180);
        // A timber shelf spans exactly the upper row of parcels.
        finish(WOOD);
        b(-16.01,15.18,-.18,80,1.52,15.16,OAK);
        b(-16.01,15.11,7.53,80.21,1.63,.69,BRICK);
        for(int k=-3;k<=1;k++){
            finish(METAL);
            b(k*16,10.64,-7.33,1.43,10.5,1.13,BRONZE);
            b(k*16,14.03,-1.62,1.51,1.02,12.41,BRONZE);
            b(k*16,15.07,8.05,1.61,.71,.44,BRASS);
        }
        for(int j=-2;j<=2;j++){
            box(j*16,0,0,14.48,10+(j+3)%3,11.8,CARD,j%2==0?PLUM:LAPIS,true);
            if(j<2)box(j*16,15.98,0,11.82,9,10.38,j%2==0?JADE:PLUM,GOLD,false);
        }
        box(-48,15.98,0,12.63,10,10.27,LAPIS,GOLD,true);
        box(-48,0,0,13,11,11,CARD,RUBY,true);box(48,0,0,14.2,9,11,JADE,RUBY,false);
        end();
    }
    private void drawer(double x,double y,double z,int k){
        finish(WOOD);
        double ext=k==6||k==9?3.5:0;
        plate(x,y,z+1+ext,14,13.29,11.6,.81,EBONY);
        plate(x,y,z+7.16+ext,13.47,12.71,1,.61,k%2==0?JADE:VELVET);
        if(mid){
            finish(METAL);
            b(x,y+1,z+7.94+ext,9.04,4.73,.55,BRASS2);
            b(x,y+1,z+8.41+ext,7.69,3.86,.39,HEMP);
            b(x-.31,y+.67,z+8.71+ext,5.17-(k%3),.41,.2,BRICK);
            plate(x,y-2.61,z+8.67+ext,5.43,.95,2.41,.34,BRONZE);
            b(x,y-2.57,z+9.81+ext,4.3,.44,.51,GOLD);
        }
    }
    private void sorter(){
        // One travelling hook and a bundle running across the loft.
        at(.5,5.23,3.15,180);
        finish(METAL);
        b(0,6,0,176,3.4,3.7,IRON);b(0,4.2,0,176,.68,5.1,BRASS);
        for(int s=-1;s<=1;s+=2)b(80*s,8.22,0,1.67,9.55,2,IRON);
        double t=(now+115)%865;
        double shift=-55+95*pulse(t,27,114,315,441);
        double sway=wave(t,0,77)*(pulse(t,18,40,114,180)+pulse(t,300,330,450,506));
        pivot(shift,3.6,0,0,0,sway*2.35);
        pin(-2,.35,2.81,2.18,.88,BRONZE);pin(2,.35,2.81,2.18,.88,BRONZE);
        b(0,-1.43,0,7.51,2.69,5.73,JADE);
        b(0,-4.47,0,.68,6.28,.68,IRON);
        bar(0,-6,0,7,-11,0,.64,.68,HEMP);bar(0,-6,0,-7,-11,0,.64,.68,HEMP);
        box(0,-22.67,0,17.42,11.81,11.64,WRAP,PLUM,true);end();
        end();
    }
    private void trolley(){
        at(-7.93,0,1.5,-90);
        for(int d=-1;d<=1;d+=2){
            finish(METAL);
            b(d*21,6,0,2.1,2.4,22,IRON);
            for(int i=-1;i<=1;i+=2){
                pivot(d*21,5.25,i*11,0,0,0);
                finish(WOOD);washer(0,0,0,5.25,1.23,1.83,EBONY,12);
                for(int j=0;j<4;j++){b(0,0,0,.68,8.44,.76,OAK);m.rz(45);}
                pin(0,0,0,1.66,2.14,BRASS);end();
            }
            finish(WOOD);
            b(0,7.44,d*8.46,65,2.17,1.26,OAK);
            b(0,12.41,d*8.46,65,3.54,1.26,PINE);
            for(int j=-1;j<=1;j++)b(j*28,10.36,d*8.86,2.23,11,1.85,OAK);
        }
        finish(WOOD);
        b(0,7,0,64,2,17,PINE);
        for(int i=-2;i<=2;i++){
            int h=i%2==0?13:9;
            box(i*12.01,8,0,10.75,h,11.38,CLOTH[2+i],i%2==0?GOLD:FIR,true);
            if(i%2==0)plate(i*12.01,8+h+.57,-1,10.38,.86,8.43,.39,SNOW);
        }
        end();
    }
    private void line(){
        // Five order colours hanging from waxed cord. Traces in facing
        // direction from the entrance: one loop, one loose end and one label.
        at(4.4,3.41,-2.61,180);
        finish(METAL);
        for(int s=-1;s<=1;s+=2){
            b(s*23.6,8.31,0,1.07,18.64,1.07,IRON);
            pin(s*23.6,-.41,0,2.4,2.41,BRASS2);
        }
        double curve=-2.89+.31*gust;
        bar(-23.6,0,0,0,curve,.29,.49,.5,JUTE);
        bar(23.6,0,0,0,curve,.29,.49,.5,JUTE);
        for(int i=-2;i<=2;i++){
            int c=CLOTH[i+2];
            double d=(1.34+.42*wave(now,i*37,93))*(i%2==0?1:-1);
            pivot(i*9.5,curve*(1-.4*abs(i)),.31,d,3.34*d,2.13*d+gust);
            b(0,-2.57,0,.54,5.34,.62,c);
            plate(0,-7.33,0,5.13,7.67,.66,1.42,c);
            b(0,-7.62,0,4.36,5.85,.69,HEMP);
            pin(0,-5.22,0,.61,.89,OAK);
            b(0,-7.51,0,2.9,.45,.81,c);b(-.49,-8.66,0,1.89,.38,.8,PINE);
            end();
        }
        end();
        at(-4.77,1,-.28,90);
        finish(WOOD);
        b(0,0,0,47,1.25,31.54,OAK);
        for(int i=-2;i<=2;i++){
            int c=CLOTH[i+2];
            reel(8.54*i,.63,-8.56,3.54,c);
            bar(8.54*i,4.71,-5,8.54*i+1.93,1.31,3,.43,.45,c);
            bar(8.54*i+1.93,1.29,3,8.1*i-1.6,1.15,15.87,.42,.41,c);
            bar(8.1*i-1.6,1.15,15.87,8.12*i-2.1,-5.28,16.33,.42,.41,c);
        }
        pivot(5,1.66,9,90,0,-13);letter(0,0,0,.76,false);end();end();
    }
    private void office(){
        at(7.84,1,0,90);
        finish(WOOD);
        b(0,0,0,79.8,1.53,27,OAK);
        for(int i=0;i<5;i++){
            int c=i%2==0?JADE:PLUM;
            box(i*15-30,1.02,0,14.24,10.6+i%3*3,11.56,c,HEMP,true);
        }
        b(0,20,0,78,2.54,26,PINE);
        for(int i=-1;i<=1;i++){
            pivot(i*24,25,-1,0,19*i,-9*i);
            letter(0,0,0,.86,false);end();
        }
        end();
        at(6.96,2.5,-.35,-90);
        finish(WOOD);rim(0,0,0,77,47.51,2.48,EBONY);
        for(int i=-1;i<=1;i++)b(i*19.21,0,0,1.5,46.6,1.79,PINE);
        band(0,0,0,76,LINING);glass(-37,-22.62,0,74.55,45.21);end();
    }
}
