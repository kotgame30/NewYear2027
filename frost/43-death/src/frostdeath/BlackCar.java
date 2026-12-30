package frostdeath;

import static frostdeath.Blocking.*;
import static frostdeath.Metal.*;
import static frostdeath.ShopView.Paint;
import static java.lang.Math.*;

/** Display coupé, wheelbase 2.972 m, bumper to bumper 5.281 m, body 1.946 m wide.
 * A single rear treatment with two recessed horizontal lamps. */
final class BlackCar {
    private BlackCar(){}
    static final int CAR=0x22292f, EDGE=0x3c4651, DARK=0x10151b, PALE=0x657282, CHROME=0xc6d3db,
        BRIGHT=0xe7edea, GRILL=0x0e1014, ALU=0x9caab5, PAINTED=0x252c34, SEAT=0x352d2b;
    static final double FRONT=1.626,REAR=FRONT-2.972;
    private static final Metal UPHOLSTERY=cast(b->{
        b.mat(LEATHER);
        b.bevel(0x302927,0,.487,-1.013,1.431,.187,.435,.048);
        b.save().at(0,.676,-1.23).x(-17);
        b.bevel(0x372f2b,0,0,0,1.438,.491,.111,.038);b.back();
        for(int i:new int[]{-1,1}){
            b.save().at(.399*i,0,-.447);
            b.bevel(SEAT,0,.480,0,.538,.168,.521,.060);
            b.save().at(0,.792,-.203).x(-9);
            b.bevel(0x3b342f,0,0,0,.52,.56,.126,.055);
            b.bevel(SEAT,0,.305,-.013,.29,.135,.123,.039);
            for(int j=-3;j<=3;j++)b.box(0x625448,j*.051,.019,.064,.023,.381,.013);
            for(int k:new int[]{-1,1})b.bevel(0x2d2726,.205*k,0,.043,.109,.533,.132,.032);
            b.back().back();
        }
        b.mat(RUBBER);
        b.bevel(0x332f2c,0,.755,.355+CabVisit.DASH-.047,1.686,.206,.254,.061);
        b.mat(WOOD);b.box(0x87523b,0,.78,.171+CabVisit.DASH,1.496,.104,.026);
        b.mat(LEATHER);
        b.box(SEAT,0,.497,-.141,.186,.166,.73);
        b.mat(POLISH);b.bar(ALU,0,.550,.039,0,.738,-.033,.021,.022);
        b.bevel(0x2a211e,0,.746,-.036,.058,.051,.056,.015);
        b.save().at(.417,.764,.041+CabVisit.DASH).x(23);
        b.bar(DARK,0,0,.213,0,0,0,.046,.046);
        for(int i=0;i<3;i++){
            b.save().z(120*i);b.box(ALU,0,.075,0,.026,.153,.011);b.back();
        }
        for(int i=0;i<20;i++){
            b.save().z(18*i);b.box(0x6a4433,0,.159,0,.053,.023,.022);b.back();
        }
        b.circle(0x1e252b,0,0,0,.046,.033,12);b.back();
    });
    private static Metal tyre(boolean wide,boolean fine){
        return cast(b->{
            double t=wide?.175:.144;
            b.mat(RUBBER);
            b.rings(0x171b1f,fine?28:16,1,
                -t,.289,.289,0,-t*.86,.351,.351,0,-t*.61,.369,.369,0,
                t*.62,.369,.369,0,t*.84,.354,.354,0,t,.301,.301,0);
            b.disk(0x222629,0,t,0,.313,.018,24);
            b.disk(0x1c1e20,0,t+.011,0,.286,.008,24);
            if(fine){
                for(int j=-1;j<2;j++)b.disk(0x11151a,0,j*t*.51,0,.371,.008,28);
                for(int j=0;j<28;j++){
                    b.save().y(360.*j/28).at(0,.62*t,.361).z(-12);
                    b.box(0x2c3032,0,0,0,.021,t*.39,.013);b.back();
                }
            }
            b.mat(POLISH);
            b.disk(CHROME,0,t+.010,0,.245,.031,24);
            b.disk(0x626e74,0,t+.027,0,.215,.005,24);
            b.disk(GRILL,0,t+.029,0,.191,.005,20);
            for(int i=0;i<5;i++){
                b.save().y(72*i);
                b.bar(0x6c767b,-.014,t+.049,.033,.016,t+.034,.191,.069,.028);
                b.bar(BRIGHT,-.018,t+.057,.033,.012,t+.049,.176,.041,.018);
                if(fine)b.box(0x40464b,.027,t+.073,.049,.016,.018,.022);
                b.back();
            }
            b.disk(0x9faeb5,0,t+.053,0,.066,.035,12);
            b.disk(0xdce9ed,0,t+.077,0,.039,.020,12);
            b.disk(0x485561,0,t+.091,0,.023,.011,10);
        });
    }
    private static final Metal REAR_TYRE=tyre(true,true), FRONT_TYRE=tyre(false,true), FAR=tyre(false,false);
    private static final Metal HULL=cast(b->{
        b.mat(MATTE);
        b.box(0x171a20,0,.237,0,1.394,.094,4.52);
        b.box(0x262323,0,.263,-.25,1.818,.082,1.88);
        b.mat(ENAMEL);
        b.bevel(CAR,0,.552,-2.142,1.915,.457,.767,.092);
        b.bevel(CAR,0,.561,2.214,1.898,.446,.575,.082);
        b.bevel(CAR,0,.528,-1.132,1.87,.451,.676,.071);
        b.box(DARK,0,.309,-.247,1.838,.044,2.474);
        b.bevel(EDGE,0,.814,-1.681,1.895,.12,1.681,.055);
        b.bevel(CAR,0,.877,-2.049,1.786,.049,.893,.035);
        b.bevel(DARK,0,.795,-2.449,1.797,.085,.20,.023);
        b.box(CAR,0,.807,.566,1.770,.099,.206);
        b.mat(RUBBER);b.box(0x15191d,0,.498,1.547,1.313,.12,1.706);
        for(int i:new int[]{-1,1}){
            b.mat(ENAMEL);
            b.bevel(CAR,i*.828,.818,1.526,.271,.111,1.959,.047);
            b.bevel(EDGE,i*.918,.882,1.493,.061,.041,1.909,.029);
            b.box(DARK,i*.88,.354,-.025,.105,.047,1.271);
            b.box(PALE,i*.930,.905,1.491,.018,.006,1.814);
            b.box(0x161b22,i*.943,.813,-1.665,.042,.041,1.519);
            b.box(0x526071,i*.94,.889,-1.682,.024,.021,1.521);
            b.box(CAR,i*.922,.527,1.01,.082,.508,.448);
            b.box(CAR,i*.918,.540,2.24,.105,.515,.382);
            b.box(CAR,i*.927,.531,-.804,.073,.51,.288);
            b.box(EDGE,i*.964,.714,-2.073,.011,.032,.499);
            b.box(0xc16f35,i*.966,.547,2.289,.014,.047,.18);
            b.box(0xa02c28,i*.966,.521,-2.202,.017,.041,.138);
            b.mat(POLISH);
            b.bar(ALU,i*.938,.291,1.131,i*.935,.291,-.842,.042,.051);
            b.box(CHROME,i*.958,.297,.143,.019,.014,1.91);
            for(double z:new double[]{REAR,FRONT}){
                b.mat(RUBBER);
                b.save().at(.743*i,.374,z).z(-90*i);
                b.disk(0x0d1117,0,0,0,.425,.076,20);
                b.back();
                // Faceted arches fill in above the rubber without cutting through the wheel.
                for(int q=0;q<12;q++){
                    double a=q*PI/12,c=(q+1)*PI/12;
                    double f=z+.414*cos(a),k=z+.414*cos(c);
                    double low=.374+.414*sin(a),high=.374+.414*sin(c);
                    b.mat(ENAMEL);
                    b.panel(CAR,i*.966,low,f,i*.966,high,k,i*.961,.823,k,i*.961,.823,f);
                    b.mat(POLISH);
                    b.bar(0x76828b,i*.969,low,f,i*.969,high,k,.019,.017);
                }
            }
            b.mat(ENAMEL);
            b.bar(0x212933,i*.893,.85,-1.837,i*.726,1.325,-.903,.083,.061);
            b.panel(0x343e48,i*.925,.858,-1.881,i*.917,.853,-1.25,i*.713,1.331,-.645,i*.692,1.331,-.937);
            b.bar(EDGE,i*.905,.861,.645,i*.696,1.295,.156,.065,.065);
            b.bar(CHROME,i*.892,.871,.663,i*.702,1.303,.193,.026,.026);
            b.bar(0x9ca4a7,i*.91,.866,-1.594,i*.704,1.327,-.795,.022,.021);
            b.box(CAR,i*.924,.649,-.755,.072,.326,.298);
            b.mat(POLISH);
            b.box(ALU,i*.928,.867,-1.047,.027,.018,.835);
            b.mat(WINDSCREEN);
            b.panel(0xa23e555d,i*.903,.877,-1.532,i*.882,.875,-.573,i*.711,1.311,-.505,i*.710,1.306,-.758);
        }
        b.mat(WINDSCREEN);
        b.panel(0x91495e69,-.88,.858,.655,.88,.858,.655,.697,1.310,.161,-.697,1.310,.161);
        b.panel(0x992d464f,.846,.872,-1.789,-.846,.872,-1.789,-.687,1.30,-.911,.687,1.30,-.911);
        b.mat(ENAMEL);
        b.shape(CAR,1.279,1.447,1.10,-.36,.127,1.332,1.467,1.136,-.36,.126,1.379,1.295,1.014,-.36,.119);
        b.mat(POLISH);
        b.box(CHROME,0,1.302,.195,1.376,.019,.014);
        b.box(ALU,0,.862,.659,1.789,.022,.025);
        b.box(ALU,0,.878,-1.795,1.711,.027,.024);
    });
    private static Metal door(int i){
        return cast(b->{
            b.mat(ENAMEL);
            b.bevel(CAR,i*.929,.575,.053,.088,.528,1.355,.036);
            b.box(0x171d24,i*.968,.479,.054,.014,.194,1.304);
            b.box(EDGE,i*.967,.751,.049,.015,.037,1.281);
            b.bar(0x303b44,i*.973,.544,-.522,i*.973,.583,.588,.019,.012);
            b.mat(POLISH);
            b.box(CHROME,i*.938,.842,.015,.043,.018,1.289);
            b.box(0x4c575c,i*.982,.707,-.478,.028,.041,.199);
            b.box(BRIGHT,i*.999,.718,-.478,.026,.022,.149);
            b.bar(0x919ca2,i*.904,.846,-.588,i*.715,1.313,-.528,.015,.042);
            b.bar(0x626e74,i*.73,1.305,-.545,i*.716,1.301,.129,.025,.025);
            b.bar(CHROME,i*.931,.859,.5,i*1.026,.941,.47,.029,.03);
            b.bevel(CHROME,i*1.033,.952,.482,.149,.081,.078,.018);
            b.box(0x8398a4,i*1.033,.951,.441,.112,.059,.009);
            b.mat(LEATHER);
            b.box(SEAT,i*.875,.601,.053,.039,.434,1.269);
            Cabin.card(b,i);
            b.mat(WINDSCREEN);
            b.panel(0x7440535b,i*.892,.854,-.575,i*.89,.855,.591,i*.707,1.284,.107,i*.712,1.283,-.517);
        });
    }
    private static final Metal PASSENGER=door(-1),DRIVER=door(1);
    private static final Metal BONNET=cast(b->{
        b.mat(ENAMEL);
        // Cutout, not a closed plane drawn straight through the blower.
        for(int i:new int[]{-1,1}){
            b.box(CAR,i*.512,.871,1.562,.339,.056,1.804);
            // A rolled painted grip with a short steel return at the lift point.
            b.mat(POLISH);b.bar(ALU,i*.651,.894,1.240,i*.651,.922,1.240,.024,.016);
            b.bar(ALU,i*.651,.894,1.394,i*.651,.922,1.394,.024,.016);
            b.mat(RUBBER);b.bevel(0x282e2e,i*.66,.924,1.317,.064,.021,.185,.012);
            b.mat(ENAMEL);b.box(EDGE,i*.432,.903,1.54,.02,.01,1.71);
            b.mat(POLISH);b.box(0x66757e,i*.35,.890,1.419,.013,.027,1.295);
            b.mat(RUBBER);b.box(DARK,i*.51,.834,1.445,.081,.032,1.51);
            b.mat(ENAMEL);
        }
        b.box(CAR,0,.869,.721,.685,.059,.117);
        b.box(CAR,0,.872,2.263,.685,.058,.403);
        b.box(EDGE,0,.881,2.478,1.362,.045,.043);
        b.mat(MATTE);b.box(0x12191e,0,.84,2.227,.965,.017,.083);
    });
    private static final Metal SHADE=cast(b->{
        b.mat(DUST);
        b.bevel(0x59131c21,0,.005,-.083,2.025,.001,4.838,.342);
        b.bevel(0x8e11161a,0,.007,-.087,1.773,.001,4.614,.227);
        for(int i:new int[]{-1,1})for(double axis:new double[]{REAR,FRONT}){
            b.bevel(0x9b151a1c,i*.833,.009,axis,.518,.001,.744,.135);
            b.bevel(0xdd171d1d,i*.809,.011,axis,.325,.001,.421,.123);
        }
    });
    static void draw(Paint p,Lead a,double t,double dist){
        p.push().at(CAR_X,0,CAR_Z).y(CAR_YAW).add(SHADE).add(HULL).add(Coachwork.NOSE).add(Coachwork.REAR_FACE);
        if(dist<29)p.add(Coachwork.MOLDING);
        if(dist<13)Cabin.draw(p,a,t);
        if(a.switchTurn>.38)Coachwork.powered(p);
        if(dist<24)p.add(UPHOLSTERY);
        p.push().at(-.914,0,.676).y(CabVisit.SWING*a.door).at(.914,0,-.676).add(PASSENGER).pop();
        p.push().at(.914,0,.676).y(-CabVisit.SWING*a.rightDoor).at(-.914,0,-.676).add(DRIVER).pop();
        for(int s:new int[]{-1,1})for(int i=0;i<2;i++){
            boolean rear=i==0;
            p.push().at((rear?.769:.803)*s,.372,rear?REAR:FRONT).z(-s*90)
                .add(dist<23?rear?REAR_TYRE:FRONT_TYRE:FAR);
            if(dist<15)p.at(0,(rear?.175:.144)+.018,0).add(Coachwork.CAPS);
            p.pop();
        }
        p.push().at(0,.866,.675).x(-48*a.hood).at(0,-.866,-.675).add(BONNET);
        if(a.hood>.01&&dist<19)p.add(Blower.LINER);
        p.pop();
        Blower.draw(p,a,t,dist);
        p.pop();
    }
}
