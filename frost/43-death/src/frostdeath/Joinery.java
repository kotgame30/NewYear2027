package frostdeath;

import static frostdeath.Metal.*;
import static frostdeath.ShopSet.*;
import static frostdeath.ShopView.Paint;
import static java.lang.Math.*;

/** Trim is attached to existing structural blocks. Both leaves are fixed in the
 * folded position, against the outside wall. Neither occludes the passable opening. */
final class Joinery {
    private Joinery(){}
    private static final int COLD=0xd4e7ed,GRAY=0x465152,DARK=0x202c2e,GREEN=0x33594e,
        BARK=0x603e2a,EARTH=0x8d5c3a,GUARD=0x394040,RUST=0xa35033,ENAMEL=0x763426;
    // Frame the actual light-gray glass on each side, with a wood rebate outside
    // and a band of frost. Recess each divider into the rising floor trim.
    private static void sash(Forge b,int panes,boolean front){
        b.mat(WOOD);
        double h=panes*.5;
        int line=front?BARK:EARTH;
        for(int i=0;i<=panes;i++){
            boolean end=i==0||i==panes;
            b.box(end?BARK:line,i-h,2,.021,end?.11:.056,2.053,end?.121:.069);
        }
        b.box(line,0,2.121,.029,panes,.052,.082);
        b.box(line,0,2.587,.034,panes,.041,.092);
        b.box(BARK,0,2.987,.027,panes+.16,.118,.165);
        b.box(0x9d6f49,0,1.016,.031,panes+.19,.122,.157);
        b.box(0x623720,0,.933,.084,panes+.215,.083,.194);
        if(front){
            b.mat(MATTE);b.bevel(COLD,0,1.09,.139,panes+.14,.094,.186,.035);
            for(int j=0;j<panes;j++)
                b.bevel((j&1)==0?0xc0d7df:0xe6eeee,j-h+.45,1.123,.125,.656,j==0?.096:.147,.197,.038);
        }
        b.mat(GLASS);
        for(int j=0;j<panes;j++){
            double x=j-h+.5;
            b.patch(192,416,96,32,0xddfaffff,x-.475,1.073,.009,x+.475,1.073,.009,
                x+.475,1.073+(j%2==0?.286:.43),.009,x-.475,1.073+(j%2==0?.286:.43),.009);
        }
    }
    private static final Metal[] CASEMENT=new Metal[6];
    static {
        for(int i=0;i<6;i++){
            int q=i;CASEMENT[i]=cast(b->sash(b,1+q%3,q>=3));
        }
    }
    private static void row(Paint p,double x,double z,double angle,int panes,boolean outside){
        p.push().at(x,0,z).y(angle).add(CASEMENT[panes-1+(outside?3:0)]).pop();
    }
    private static void wall(Paint p,int side,boolean outside){
        double x=side*(outside?8.5:7.5),angle=side*(outside?90:-90);
        row(p,x,-3,angle,3,outside);
        if(side>0)row(p,x,1,angle,3,outside);
        else if(!outside)row(p,x,0,angle,1,false);
    }
    private static void back(Paint p,boolean outside){
        for(int center:new int[]{-2,2,6})
            row(p,center<0?-2.5:center,outside?-5.5:-4.5,outside?180:0,center<0?2:3,outside);
    }
    private static void leaf(Forge b,int side){
        b.mat(WOOD).save().at(side*1.516,.044,.078);
        b.box(0x291e1b,0,1.421,0,.91,2.822,.122);
        b.plate(side<0?128:160,416,32,96,0,1.427,.064,.884,2.791);
        for(int i:new int[]{-1,1}){
            b.box(0x224438,i*.417,1.427,.079,.089,2.847,.092);
            b.box(0x507158,i*.389,1.444,.13,.019,2.799,.013);
        }
        b.bar(GREEN,-.39*side,.311,.117,.38*side,1.198,.117,.11,.057);
        for(double h:new double[]{.189,1.223,2.72}){
            b.box(GREEN,0,h,.104,.844,.127,.067);
            b.mat(STEEL);b.disk(DARK,-side*.479,h,.109,.051,.192,8);
            b.box(0x252e29,-side*.291,h,.153,.477,.076,.027);
            for(double x:new double[]{-.388,-.241,-.122})
                b.circle(0x95774f,side*x,h,.172,.019,.017,6);
            b.mat(WOOD);
        }
        // Small wired panes with a rain shield and a half-moon brass pull.
        b.mat(STEEL);
        b.box(DARK,0,1.935,.078,.571,.787,.068);
        b.mat(GLASS);b.box(0x6a8786,0,1.935,.119,.496,.711,.024);
        b.panel(0x88afae,-.241,1.89,.133,.244,2.19,.133,.244,2.28,.133,-.241,1.98,.133);
        b.mat(STEEL);
        b.box(0x38483f,0,1.935,.144,.034,.728,.024);
        b.box(0x38483f,0,1.935,.143,.503,.046,.026);
        b.box(0x1e332d,0,2.377,.146,.656,.077,.196);
        b.bevel(COLD,0,2.425,.172,.554,.061,.163,.022);
        b.box(0x332a1f,side*.333,1.016,.136,.092,.331,.042);
        b.circle(0xa4864f,side*.333,.904,.164,.028,.023,8);
        b.circle(0x2d2521,side*.333,.904,.18,.012,.008,6);
        for(int j:new int[]{-1,1})b.bar(0xa97734,side*.333,1.060+j*.096,.162,side*.333,1.06+j*.076,.244,.034,.037);
        b.bar(0xc69b54,side*.333,.978,.244,side*.333,1.143,.244,.031,.034);
        b.box(0x786040,0,.102,.164,.896,.158,.024);
        b.box(0x544336,0,.056,.182,.836,.057,.014);
        b.back();
    }
    private static final Metal DOOR=cast(b->{
        b.save().at(-8.5,0,1.5).y(-90);
        // Cover the exposed end grain of the wall and the edge of the glass.
        for(int i:new int[]{-1,1}){
            b.mat(WOOD);b.box(0x543b28,i*1.001,1.492,-.494,.052,3.015,1.038);
            b.box(0x794c2b,i*.978,1.513,-.309,.025,3.024,.059);
            b.mat(WOOD);b.box(BARK,i*1.032,1.508,.046,.105,3.015,.169);
            leaf(b,i);
            b.mat(STEEL);
            b.box(0x343b37,i*1.036,.205,.117,.147,.419,.103);
            b.bar(0x592f21,i*1.526,3.006,.176,i*1.526,3.694,.741,.084,.085);
        }
        b.mat(WOOD);b.box(0x4f3121,0,3.011,.086,2.246,.138,.187);
        b.mat(STEEL);b.box(RUST,0,3.675,.354,3.584,.141,.825);
        b.mat(PAINT);b.box(ENAMEL,0,3.621,.769,3.633,.155,.052);
        b.mat(MATTE);b.bevel(COLD,0,3.786,.428,3.665,.134,.864,.043);
        for(int j=0;j<14;j++){
            double x=j*.251-1.621;
            b.bevel(j%3==0?0xc0d5df:0xf2f2ef,x,3.851,.659,.276,.055+(j*7%5)*.032,.432,.031);
        }
        b.mat(STEEL);b.box(GUARD,0,3.318,.166,1.802,.415,.098);
        b.mat(LAMP);b.plate(0,416,128,28,0,3.318,.22,1.756,.378);
        b.box(0xffe6a1,0,3.579,.564,1.105,.063,.151);
        b.mat(RUBBER);
        b.save().at(0,.009,-.188).x(-90);
        b.plate(0,464,128,48,0,0,0,1.658,.612);b.back();
        b.mat(STEEL);b.box(0x73593b,0,.015,.008,1.948,.033,.059);
        for(int i=0;i<8;i++)b.disk(TIN,-.84+.24*i,.035,.01,.012,.005,6);
        b.back();
        b.mat(PAINT);b.save().at(-7.474,3.298,1.5).y(90);
        b.box(0x442f20,0,0,0,.953,.302,.056);
        b.mat(LAMP);b.plate(0,444,62,18,0,0,.034,.914,.269);b.back();
        // Another piece of the inside wall is reserved for the extinguisher.
        b.save().at(-7.477,1.168,3.182).y(90);
        b.mat(STEEL);b.box(GUARD,0,-.182,.042,.343,.722,.096);
        b.mat(PAINT);b.rings(0xb53821,10,.91,-.613,.086,.086,.187,-.574,.124,.124,.187,
            -.026,.124,.124,.187,.055,.065,.065,.187,.081,.04,.04,.187);
        b.mat(STEEL);b.disk(DARK,0,.092,.187,.07,.093,10);
        b.bar(0x342d24,-.085,.102,.193,.164,.152,.162,.051,.045);
        b.circle(TIN,0,.095,.258,.049,.036,10);
        b.circle(0xf0cd88,0,.095,.283,.035,.013,10);
        b.bar(GRAY,0,.095,.293,.011,.123,.293,.004,.004);
        b.mat(RUBBER);b.bar(DARK,-.069,.107,.166,-.191,.046,.179,.045,.045);
        b.bar(0x212120,-.191,.046,.179,-.166,-.369,.194,.033,.034);
        b.bar(0x212120,-.165,-.336,.194,-.175,-.501,.201,.060,.064);
        b.mat(MATTE);b.box(0xf2d89e,0,-.233,.307,.146,.165,.016);
        for(int j=0;j<3;j++)b.box(DARK,0,-.192-j*.034,.318,.106,.012,.011);
        b.mat(PAINT);b.plate(64,444,64,18,0,.337,.017,.683,.192);b.back();
    });
    private static void track(Forge b,double axis,double width){
        b.mat(STEEL).save().at(axis,0,5.19);
        for(int i:new int[]{-1,1}){
            b.save().at(i*(width*.5-.109),0,0);
            b.box(GUARD,0,3.719,-1.695,.122,.123,2.865);
            b.box(0x877761,0,3.668,-1.694,.171,.026,2.87);
            // The roller turns up into the track inside the lintel.
            for(int j=0;j<5;j++){
                double a=(j+.5)*Math.PI/10;
                b.save().at(0,3.416+.306*sin(a),-.346+.306*cos(a)).x(-18*(j+.5));
                b.box(j%2==0?GRAY:GUARD,0,0,0,j%2==0?.151:.145,.117,.124);b.back();
            }
            b.save().at(0,3.44,-.204).z(90);
            b.disk(0x303c40,0,0,0,.146,.204,12);
            b.disk(0x9e7547,0,i*.104,0,.103,.038,12);
            b.disk(GUARD,0,i*.133,0,.042,.042,6);b.back();
            for(int j=0;j<2;j++){
                b.box(0x514132,0,4.066,-1.091-j*1.963,.067,.623,.082);
                b.bar(GRAY,0,3.744,-1.472-j*1.963,0,4.204,-1.091-j*1.963,.063,.071);
            }
            for(int j=0;j<3;j++){
                b.box(0x6c513d,0,.42+1.191*j,.121,.155,.091,.092);
                b.circle(TIN,0,.42+1.191*j,.179,.023,.023,6);
            }
            b.back();
        }
        // Slats disappear under the shop ceiling. Every lane remains clear to a rider.
        for(int j=0;j<10;j++){
            b.box(j%2==0?0x424745:0x343d3d,0,3.731,-.512-.257*j,width-.38,.029,.254);
            b.box(GRAY,0,3.694,-.544-.257*j,width-.393,.054,.03);
        }
        b.back();
    }
    private static final Metal RAIL=cast(b->{
        track(b,-5,4.99);track(b,3,8.99);
        b.mat(STEEL);
        b.box(0x232e2e,0,5.387,6.491,17.093,.167,.167);
        b.box(0x806344,0,5.472,6.571,17.187,.072,.062);
        for(int i=-8;i<=8;i+=2){
            b.box(0x3c3931,i,5.39,6.533,.134,.251,.203);
            b.circle(SAND,i,5.407,6.642,.028,.021,6);
        }
        for(int i:new int[]{-1,1}){
            // Behind the sign: the bracket is bolted into the roof.
            b.bar(0x703322,i*3.553,6.151,5.431,i*.521,6.223,5.431,.079,.077);
            b.bar(0x62341e,i*3.567,6.236,5.404,i*3.57,7.77,5.402,.135,.137);
            b.bar(GUARD,i*3.568,6.109,5.47,i*4.517,6.601,5.418,.085,.081);
            b.bar(0x89553a,i*3.574,6.456,5.389,i*3.574,7.086,3.013,.111,.111);
            b.box(0x4c3b30,i*3.574,7.05,3.029,.365,.095,.35);
            b.disk(TIN,i*3.681,7.118,3.136,.045,.066,6);
            b.box(0x2d3b39,i*3.56,6.115,5.464,.431,.091,.547);
            // Cold folded flashing follows the stepped edge of the roof.
            for(int z=-5;z<=5;z++){
                double y=abs(z)<=1?7:abs(z)<=3?6:5;
                if(z==5)y=6;
                b.box(GUARD,i*8.554,y-.051,z,.189,.226,1.005);
                b.box(0xa67246,i*8.648,y-.125,z,.048,.067,1.003);
            }
            b.box(0x3a2920,i*8.473,3.933,.002,.142,.246,9.24);
            b.box(GREEN,i*8.533,4.164,.007,.102,.069,8.871);
        }
        // Loop of garden cable is deliberately held away from the swing of the door.
        b.mat(RUBBER);
        for(double x:new double[]{-6.863,-2.16,2.13,6.86}){
            for(int j=0;j<4;j++){
                double z1=-2.44+j*1.218,z2=z1+1.218;
                double u=3.515+.202*z1*z1/5.93,v=3.515+.202*z2*z2/5.93;
                b.bar(DARK,x+.054,u,z1,x+.054,v,z2,.036,.034);
            }
        }
        // Two steel uprights and a foot strap supporting the framed blueprint.
        b.mat(STEEL);
        for(int i:new int[]{-1,1}){
            b.box(GRAY,1.56+i*.943,1.873,-4.365,.068,1.467,.134);
            b.box(0x7d6953,1.56+i*.943,1.179,-4.283,.09,.147,.38);
            b.bar(GUARD,1.56+i*.943,1.242,-4.14,1.56+i*.943,1.719,-4.37,.043,.041);
            b.box(GRAY,1.56+i*.914,2.512,-4.273,.043,.084,.257);
        }
    });
    private static final Metal RADIANCE=cast(b->{
        b.mat(LAMP);
        // Warm reflection below the pendant at each pier; no world light sources.
        for(int x:new int[]{-8,-2,8}){
            b.patch(192,480,96,32,0xadffdfb2,x-.431,1.212,5.574,x+.431,1.212,5.574,
                x+.152,3.334,5.574,x-.152,3.334,5.574);
        }
    });
    private static final Metal WHEELS=cast(b->{
        b.save().at(6.874,0,2.218);
        // Two unmounted snow tyres and a spare wheel with a steel centre.
        for(int j=0;j<3;j++){
            b.save().at(j==1?-.036:.004,.154+.308*j,j==2?-.032:0).y(13+57*j);
            b.mat(RUBBER);
            b.rings(0x171d1f,20,1,-.152,.31,.31,0,-.116,.400,.400,0,-.073,.407,.407,0,
                .091,.405,.405,0,.125,.373,.373,0,.154,.318,.318,0);
            b.disk(0x25292e,0,.153,0,.304,.013,20);
            b.disk(0x101011,0,.160,0,.225,.011,20);
            for(int i=0;i<20;i++)for(int s:new int[]{-1,1}){
                b.save().y(18*i+(s<0?4:0)).at(0,.067*s,.400).z(24*s);
                b.box(j==0?0x292c2e:0x242a2c,0,0,0,.072,.118,.027);
                b.back();
            }
            b.back();
        }
        b.save().at(.001,.935,-.032);
        b.mat(STEEL);b.disk(0x596062,0,0,0,.226,.029,20);
        b.disk(0x23252b,0,.016,0,.188,.009,20);
        b.disk(0x9ca6a2,0,.023,0,.159,.014,16);
        b.disk(0x654932,0,.041,0,.079,.053,12);
        b.disk(DARK,0,.069,0,.056,.005,12);
        for(int j=0;j<8;j++){
            b.save().y(45*j);b.disk(0x171f20,0,.031,.127,.022,.005,8);b.back();
        }
        b.bar(0x69787c,.156,.036,.105,.177,.105,.122,.016,.018);
        b.back().back();
    });
    private static final Metal POST=cast(b->{
        b.mat(STEEL);b.save().at(0,.215,9.525);
        for(int j=0;j<11;j++){
            double a=toRadians(-202+j*22),c=a+toRadians(22);
            b.bar(0x68635d,.172*cos(a),.173*sin(a),.041,.172*cos(c),.173*sin(c),.041,.043,.039);
        }
        b.bar(GRAY,.146,-.076,.042,.149,-.225,.042,.035,.038);
        b.bar(GRAY,-.148,-.076,.042,-.148,-.225,.042,.035,.038);
        b.circle(SAND,0,.034,.07,.042,.024,8);
        b.back();
    });
    static void draw(Paint p,double d){
        p.lamp(0,3.8,4.4,6);
        if(d>45)return;
        p.add(RAIL).add(RADIANCE);
        // The wall blocks are opaque below sill height. Draw only the side the
        // viewer can get to, including the sill when standing in an opening.
        for(int side:new int[]{-1,1}){
            double x=side*8;
            if(!p.near(x,1.9,0,30))continue;
            p.lamp(side*7,2,1,7);
            double view=p.eyeX()*side;
            if(view<8.48)wall(p,side,false);
            if(view>7.53)wall(p,side,true);
        }
        if(p.near(0,2,-5,29)){
            p.lamp(.42,2.1,-3.98,7);
            if(p.eyeZ()>-5.49)back(p,false);
            if(p.eyeZ()<-4.51)back(p,true);
        }
        if(p.near(-8.27,1.5,1.5,24)){
            p.lamp(-7,1.9,1,8);p.add(DOOR);
        }
        p.lamp(6.22,1.3,1.91,7);
        if(p.near(6.84,.77,2.22,15))p.add(WHEELS);
        else p.add(ShopSet.BAYS);
        if(d>27)return;
        for(int side:new int[]{-1,1}){
            p.lamp(7*side,.5,8,7);
            p.push().at(7*side,0,0).add(POST).pop();
        }
    }
}
