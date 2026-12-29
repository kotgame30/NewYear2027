package frostdeath;

import net.minecraft.world.phys.Vec3;
import static frostdeath.BlackCar.*;
import static frostdeath.Metal.*;
import static frostdeath.ShopView.Paint;
import static java.lang.Math.*;

/** The accessory drive moves with the crank. The butterflies, linkage and
 * cable respond to the gas, not the belt. The radiator, battery and hood
 * stay attached to the frame. All points below are in car space, metres. */
final class Blower {
    private Blower(){}
    private static final int CAST=0x65727a,IRON=0x384651,BLACK=0x171b1d,
        RUB=0x232729,BRASS=0xc79348,RUST=0xa63824,RED=0xc04328;
    private static void run(Forge b,int c,double d,double... v){
        for(int i=3;i<v.length;i+=3){
            b.bar(c,v[i-3],v[i-2],v[i-1],v[i],v[i+1],v[i+2],d,d);
            if(i+3<v.length)b.box(c,v[i],v[i+1],v[i+2],d,d,d);
        }
    }
    private static void lip(Forge b,int color,double z,double r,double f,double s){
        for(int j=0;j<18;j++){
            double a=PI*j/9,c=PI*(j+1)/9;
            b.panel(color,r*cos(a),r*sin(a),z,r*cos(c),r*sin(c),z,
                s*cos(c),s*sin(c),f,s*cos(a),s*sin(a),f);
        }
    }
    private static final Metal BLOCK=cast(b->{
        b.mat(PAINT);b.bevel(RUST,0,.718,1.368,.569,.305,.852,.046);
        b.mat(STEEL);b.bevel(IRON,0,.857,1.363,.545,.102,.755,.021);
        b.bevel(ALU,0,.930,1.370,.534,.069,.685,.027);
        b.bevel(0x88969e,0,1.033,1.378,.460,.189,.671,.069);
        b.bevel(DARK,0,1.123,1.364,.468,.025,.620,.018);
        b.box(ALU,0,1.143,1.363,.454,.022,.591);
        b.bevel(CAST,0,1.208,1.393,.326,.146,.390,.038);
        b.bevel(0x99a6a8,0,1.312,1.39,.569,.183,.496,.064);
        b.bevel(BRIGHT,0,1.411,1.406,.520,.027,.421,.013);
        for(int i:new int[]{-1,1}){
            b.save().at(.399*i,.702,1.35).z(-22*i);
            b.mat(PAINT);b.box(RUST,0,-.041,0,.252,.169,.765);
            b.mat(STEEL);b.bevel(ALU,0,.028,0,.229,.092,.744,.027);
            b.mat(PAINT);b.bevel(0xac3524,0,.069,0,.193,.075,.712,.032);
            b.back();
            b.mat(STEEL);
            b.bar(CHROME,i*.272,1.010,1.038,i*.272,1.010,1.737,.024,.044);
            b.bar(CHROME,i*.236,1.266,1.202,i*.236,1.266,1.576,.021,.015);
            b.mat(RUBBER);
            b.bar(BLACK,i*.121,1.046,1.822,i*.082,.741,1.822,.021,.088);
        }
        // Trumpets with rolled rims and a recessed black interior.
        for(int j=-1;j<=1;j++){
            b.save().at(.181*j,1.314,1.644).mat(STEEL);
            b.mat(MATTE);b.circle(0x090b0d,0,0,.017,.081,.013,18);
            b.mat(STEEL);
            lip(b,0x59666c,-.025,.089,.059,.089);
            lip(b,0xaab7be,.057,.089,.077,.094);
            lip(b,0xe5edeb,.077,.094,.084,.085);
            lip(b,0x8b969b,.084,.085,.081,.077);
            b.mat(MATTE);lip(b,0x262b30,.081,.077,.020,.077);
            b.back();
        }
        b.mat(STEEL);b.box(0x949491,0,1.314,1.744,.601,.009,.009);
        b.circle(0x4a565e,0,1.035,1.721,.121,.121,20);
        for(int i=0;i<2;i++){
            double y=i==0?1.035:.741,r=i==0?.131:.092;
            b.mat(RUBBER);b.circle(BLACK,0,y,1.82,r,.096,18);
            b.mat(STEEL);b.circle(CHROME,0,y,1.872,r*.88,.013,18);
            b.circle(IRON,0,y,1.88,r*.72,.012,18);
        }
    });
    private static final Metal FINISH=cast(b->{
        for(int j=0;j<9;j++){
            double z=1.078+j*.075;
            b.mat(STEEL);b.bevel(j==0||j==8?0x98a3a5:0xb8c3c6,0,1.027,z,.480,.204,.023,.011);
        }
        for(int x=-3;x<=3;x++)b.box(0x8c979b,.066*x,1.426,1.404,.008,.004,.344);
        for(int i:new int[]{-1,1}){
            b.mat(STEEL);
            b.circle(CHROME,.252*i,1.035,1.76,.022,.036,10);
            b.circle(0x65727a,.252*i,1.035,1.782,.011,.021,6);
            b.bar(0xa5abb2,.23*i,1.145,1.126,.196*i,1.145,1.62,.023,.042);
            b.bevel(0x333d43,.15*i,1.191,1.33,.115,.070,.331,.023);
            for(double z:new double[]{1.23,1.424}){
                b.disk(CHROME,.169*i,1.188,z,.033,.066,10);
                b.disk(BRASS,.172*i,1.224,z,.019,.016,6);
            }
            b.disk(CAST,.231*i,1.148,1.106,.013,.022,6);
            b.disk(CAST,.215*i,1.145,1.61,.013,.022,6);
            for(int j=0;j<7;j++){
                double z=1.115+j*.088;
                b.disk(CAST,.240*i,.974,z,.015,.037,6);
                b.disk(BRIGHT,.240*i,.994,z,.010,.009,6);
            }
            b.save().at(i*.243,1.062,1.388).y(90*i);
            b.box(IRON,0,0,0,.206,.081,.017);
            b.mat(MATTE);b.plate(384,180,48,20,0,0,.010,.184,.073);b.back();
            b.mat(RUBBER);
            run(b,0x3f4547,.018,.171*i,1.172,1.464,.255*i,1.184,1.453,.266*i,1.175,1.24,.183*i,1.184,1.22);
            run(b,0x343a3b,.024,.257*i,1.174,1.364,.296*i,1.119,1.26,.306*i,.904,1.136,.378*i,.725,.937);
            b.mat(STEEL);b.disk(BRASS,.296*i,1.091,1.243,.019,.022,8);
            b.bar(0x5c6978,i*.165,1.314,1.17,i*.165,1.323,1.091,.028,.023);
            b.save().at(.284*i,1.318,1.397).y(i*90);
            b.box(IRON,0,0,0,.321,.059,.011);
            for(int k=0;k<8;k++)b.box(BRIGHT,.038*k-.131,0,.007,.013,.057,.006);
            b.back();
            b.save().at(.294*i,1.314,1.738).y(i*90);
            b.circle(BRASS,0,0,0,.019,.026,10);
            b.circle(IRON,0,0,.015,.009,.011,6);b.back();
        }
        for(int j=0;j<9;j++){
            b.mat(STEEL);
            b.box(j%3==2?0x534f44:0x9ca5a3,-.294,1.233,1.345+.022*j,.029,.028,.007);
        }
        b.bar(CHROME,-.294,1.233,1.319,-.294,1.233,1.602,.014,.014);
        b.bar(BRASS,-.294,1.239,1.592,-.294,1.246,1.708,.011,.011);
    });
    private static final Metal AXLE=cast(b->{
        b.mat(STEEL);b.circle(0x8d9594,0,0,.009,.035,.035,12);
        b.circle(CHROME,0,0,.026,.023,.011,6);
        for(int j=0;j<3;j++){
            b.save().z(120*j);b.box(0xaeb9c4,0,.064,.007,.018,.048,.012);
            b.circle(0x545e64,0,.077,.014,.008,.009,6);b.back();
        }
    });
    private static final Metal BUTTERFLY=cast(b->{
        for(int j=-1;j<2;j++){
            b.mat(STEEL);b.circle(0x252321,.181*j,0,0,.066,.005,16);
            b.box(0x8c8370,.181*j,.018,.004,.098,.006,.003);
            b.box(0x56514c,.181*j,-.041,.004,.067,.006,.003);
        }
        b.mat(STEEL);b.bar(0xc08e45,-.293,0,0,-.293,-.073,-.019,.011,.011);
        b.box(0xbc562e,-.293,-.073,-.019,.019,.021,.016);
    });
    // Valve covers, plug wires, distributor, oil fill, hard lines and manifold.
    private static final Metal HEADS=cast(b->{
        b.mat(PAINT);b.disk(RED,0,.751,.915,.082,.141,16);
        b.mat(RUBBER);b.disk(0x282f32,0,.833,.915,.079,.034,14);
        for(int i:new int[]{-1,1}){
            b.save().at(.399*i,.702,1.35).z(-22*i);
            for(double x:new double[]{-.086,-.043,0,.043,.086}){
                b.mat(STEEL);b.bar(0xdc7350,x,.108,-.284,x,.108,.284,.008,.011);
            }
            for(int j=0;j<4;j++){
                double z=-.257+j*.171;
                b.disk(0xbcbdaf,.104*i,.084,z,.015,.022,6);
                b.disk(0x66615b,-.104*i,.084,z,.014,.028,6);
                b.mat(RUBBER);b.disk(BLACK,.03*i,.116,z,.026,.032,10);
                b.mat(STEEL);b.disk(0x9a8b7b,.03*i,.131,z,.016,.027,8);
            }
            b.back();
            b.mat(STEEL);b.disk(BRASS,.348*i,.819,1.643,.039,.037,10);
            b.mat(RUBBER);b.disk(BLACK,.348*i,.838,1.643,.034,.01,12);
            b.mat(STEEL);b.bar(0xd1ae76,i*.317,.845,1.644,i*.377,.845,1.644,.011,.008);
            for(int j=0;j<4;j++){
                double z=1.093+j*.171,k=.856-j*.005;
                double x=.024+j*.016;
                b.mat(RUBBER);b.disk(BLACK,i*x,.847,.896+j*.012,.012,.038,8);
                run(b,j==2?0x9a512b:0x333434,.014,
                    i*x,.861,.896+j*.012,i*(.255+.021*j),k,.881+j*.027,
                    i*(.331+.011*j),k,.992+.005*j,i*(.369+.009*j),k,z-.061,
                    i*.454,.836,z-.047,i*.474,.816,z);
                b.mat(STEEL);run(b,0x80695a,.038,i*.497,.686,z,i*.555,.644,z-.034,
                    i*.559,.615,z-.042,i*.548,.599,z-.109);
            }
            b.mat(STEEL);
            b.bar(0xd0c3a9,i*.293,.816,1.002,i*.297,.829,1.676,.024,.021);
            b.disk(CAST,.301*i,.821,1.046,.020,.023,6);
            b.disk(CAST,.301*i,.835,1.587,.016,.019,6);
            b.bar(0x6d6251,.378*i,.825,1.251,.483*i,.825,1.252,.012,.022);
            b.bar(0x6d6251,.377*i,.826,1.470,.483*i,.826,1.466,.012,.022);
        }
        // Alternator, upper braided coolant line, brackets and hose collars.
        b.mat(STEEL);b.circle(0x7d8482,.302,.719,1.771,.090,.145,14);
        for(int j=0;j<8;j++){
            b.save().at(.302,.719,1.841).z(j*45);
            b.box(IRON,0,.059,0,.024,.031,.011);b.back();
        }
        b.circle(0x323535,.302,.719,1.856,.046,.039,12);
        b.bar(0xacb8b2,.323,.804,1.735,.164,.893,1.679,.054,.022);
        b.mat(RUBBER);run(b,0x2a2a27,.057,-.201,.826,1.715,-.249,.86,1.773,-.307,.814,1.907,-.384,.769,1.961);
        b.mat(STEEL);
        for(int j=0;j<7;j++){
            b.save().at(-.261-j*.006,.848-j*.004,1.796+j*.013).y(-24).x(19);
            b.circle(j==0||j==6?ALU:CAST,0,0,0,.036,.006,10);b.back();
        }
    });
    private static final Metal BAY=cast(b->{
        // Inner wings cap the wheel wells, without filling in the engine bay.
        for(int i:new int[]{-1,1}){
            b.mat(PAINT);b.box(DARK,.659*i,.664,1.336,.065,.340,1.301);
            b.bevel(0x35404a,.574*i,.674,1.494,.164,.234,.656,.049);
            b.mat(STEEL);b.disk(CAST,.587*i,.800,1.590,.074,.036,10);
            b.disk(0x3e4749,.587*i,.824,1.590,.047,.015,10);
            b.disk(BRASS,.587*i,.838,1.59,.019,.012,6);
            for(int j=0;j<3;j++){
                b.save().at(.587*i,.822,1.59).y(120*j);b.disk(ALU,0,0,.057,.010,.015,6);b.back();
            }
            b.mat(RUBBER);
            run(b,0x292a2b,.021,i*.524,.779,1.748,i*.542,.803,1.503,
                i*.555,.795,1.104,i*.616,.765,.885,i*.403,.738,.761);
            b.mat(STEEL);
            b.box(0x878d87,.538*i,.788,1.307,.052,.034,.11);
            b.box(0x353c3d,.545*i,.809,1.304,.042,.016,.056);
            b.mat(PAINT);b.box(CAR,.674*i,.816,1.484,.044,.032,1.48);
            b.mat(STEEL);
            for(int j=0;j<7;j++)b.disk(0x797d80,.67*i,.833,.864+.198*j,.009,.009,6);
            b.bar(0x4f565e,.656*i,.794,.761,.611*i,.833,.899,.018,.032);
        }
        b.mat(LEATHER);b.box(BLACK,0,.688,.777,1.257,.287,.100);
        b.mat(STEEL);b.bar(CAST,-.592,.790,.847,.588,.796,.849,.023,.024);
        // Main battery, restrained between the inner wing and radiator.
        b.mat(RUBBER);b.bevel(BLACK,.525,.719,1.918,.275,.190,.226,.018);
        b.box(0x414340,.525,.799,1.918,.286,.031,.237);
        b.save().at(.52,.817,1.947).x(-90);
        b.mat(MATTE);b.plate(384,202,64,22,0,0,0,.173,.059);b.back();
        for(int j=0;j<5;j++)b.disk(0x171f20,.442+j*.042,.817,1.901,.014,.009,8);
        for(int i:new int[]{-1,1}){
            b.mat(STEEL);b.disk(ALU,.525+i*.105,.811,1.851,.019,.035,10);
            b.mat(RUBBER);
            int c=i==1?0xab3427:0x0d1214;
            b.disk(c,.525+i*.105,.828,1.851,.021,.015,10);
            run(b,c,.017,.525+i*.105,.827,1.851,.51+i*.124,.824,1.798,.50+i*.129,.734,1.74);
        }
        b.mat(STEEL);b.box(CAST,-.494,.798,.989,.132,.068,.181);
        b.mat(RUBBER);b.box(0x1d2121,-.494,.833,.989,.115,.013,.162);
        b.mat(STEEL);b.disk(0xb79257,-.549,.845,.94,.018,.01,10);
        b.box(0xe4ddbb,-.519,.758,1.849,.14,.118,.121);
        b.mat(PAINT);b.disk(0x455b67,-.519,.819,1.85,.039,.016,10);
        b.mat(STEEL);b.box(IRON,0,.704,1.964,.881,.259,.062);
        for(int j=-13;j<=13;j++)b.box(CAST,j*.028,.69,1.928,.014,.243,.017);
        b.box(ALU,0,.813,1.967,.920,.046,.075);
        b.disk(0x71664a,-.231,.840,1.963,.046,.016,12);
        b.bar(0xccc6a4,-.275,.851,1.963,-.187,.851,1.963,.023,.012);
        b.mat(PAINT);b.box(DARK,0,.798,2.092,1.296,.036,.042);
        b.mat(STEEL);b.box(ALU,0,.818,2.123,.086,.029,.064);
        b.box(0x55514b,0,.829,2.123,.056,.026,.036);
    });
    static final Metal LINER=cast(b->{
        for(int i:new int[]{-1,1}){
            b.mat(RUBBER);b.bevel(0x161b1f,.507*i,.830,1.512,.264,.021,1.457,.019);
            b.mat(PAINT);
            b.bar(EDGE,i*.648,.818,.769,i*.634,.818,2.284,.034,.028);
            b.bar(EDGE,i*.383,.818,.798,i*.377,.818,2.138,.026,.032);
            b.bar(CAR,i*.38,.808,1.043,i*.607,.808,1.344,.026,.052);
            b.bar(CAR,i*.606,.812,1.717,i*.38,.812,2.115,.026,.052);
            b.bar(0x3f454a,i*.636,.81,2.302,i*.248,.81,2.426,.034,.041);
            b.mat(STEEL);b.bar(0x5b6369,i*.616,.806,.792,i*.659,.852,.656,.025,.041);
            b.save().at(.464*i,.812,2.069).x(90);
            b.mat(MATTE);b.plate(384,202,64,22,0,0,0,.151,.052);b.back();
            b.mat(STEEL);b.box(CAST,i*.026,.817,2.128,.011,.037,.023);
        }
        b.mat(STEEL);b.bar(ALU,-.025,.8,2.128,.025,.8,2.128,.012,.014);
        b.mat(PAINT);b.box(EDGE,0,.818,2.362,1.111,.03,.044);
        b.mat(RUBBER);b.box(0x1b2225,0,.836,2.24,1.076,.016,.185);
    });
    private static final Metal JACK=cast(b->{
        b.mat(RUBBER);b.box(0x282e31,0,.285,0,.029,.57,.029);
        b.mat(STEEL);b.box(ALU,0,.789,0,.013,.422,.013);
        for(int i=0;i<6;i++)b.box(CAST,0,.115+i*.035,0,.035,.01,.035);
    });
    private static final Metal FAN=cast(b->{
        b.mat(STEEL);b.circle(0x373c3c,0,0,0,.035,.036,10);
        for(int j=0;j<6;j++){
            b.save().z(j*60).x(-4);
            b.bar(0x7d817c,.014,.026,0,-.021,.113,0,.033,.005);
            b.back();
        }
    });
    private static final Metal MIST=cast(b->{
        b.mat(DUST);b.bevel(0x288595a2,0,0,0,.12,.089,.133,.032);
        b.bevel(0x2099aab6,.034,.037,-.039,.08,.063,.071,.02);
    });
    private static final Metal FAINT=cast(b->{
        b.mat(DUST);
        b.bevel(0x0faac0c9,0,0,0,.14,.12,.181,.036);
    });
    static void draw(Paint p,Lead a,double t,double dist){
        double vibration=a.rev*.006*sin(t*1.75);
        if(dist<14){
            p.add(BAY);
            if(a.hood>.1)for(int i:new int[]{-1,1}){
                Vec3 from=new Vec3(.662*i,.774,1.115);
                Vec3 to=new Vec3(.632*i,-.058,.151).xRot((float)toRadians(48*a.hood)).add(0,.866,.675);
                p.push().at(from).aim(from,to).scale(1,from.distanceTo(to),1).add(JACK).pop();
            }
        }
        p.push().at(.002*a.rev*cos(t*1.345),vibration,0).add(BLOCK);
        if(dist<16)p.add(FINISH);
        if(dist<11&&a.hood>.015)p.add(HEADS);
        p.push().at(0,1.314,1.739).x(3+68*a.throttle+2*a.rev).add(BUTTERFLY).pop();
        p.push().at(0,1.035,1.887).z(a.spin).add(AXLE).pop();
        if(dist<13){
            p.push().at(0,.741,1.887).z(a.spin*1.4).scale(.7,.7,.7).add(AXLE).pop();
            p.push().at(.176,.699,1.906).z(-a.spin*.75).add(FAN).pop();
        }
        p.pop();
        if(dist>15||a.rev<.015||a.age<CabVisit.START+20)return;
        // The small cold puff lives only in this render. No particles or
        // engine state can survive a move, a despawn or a world change.
        for(int i:new int[]{-1,1})for(int j=0;j<4;j++){
            double cycle=((a.age-CabVisit.START-20)*.074+.15*(i==1?1:0)+.25*j)%1.;
            if(cycle>(a.age-CabVisit.START-20)*.074)continue;
            double size=(.82+cycle)*(1+a.throttle*.26);
            p.push().at(.57*i+.054*sin(cycle*6+.5*i),.256+.15*cycle*cycle,
                -2.594-cycle*(.72+a.throttle*.27)).scale(size,size,size).y(14+32*j+23*cycle)
                .add(cycle>.49?FAINT:MIST).pop();
        }
    }
}
