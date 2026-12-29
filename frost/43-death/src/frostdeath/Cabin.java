package frostdeath;

import static frostdeath.BlackCar.*;
import static frostdeath.Metal.*;
import static frostdeath.Blocking.*;
import static frostdeath.ShopView.Paint;
import static java.lang.Math.*;

/** The column, key barrel, crown of the switch, choke cable and door hardware are
 * in vehicle space. No second mechanism hiding behind the animated parts. */
final class Cabin {
    private Cabin(){}
    private static final int CORD=0x9b7450, LEAD=0x232528, VINYL=0x342c28;
    private static final Metal TRIM=cast(b->{
        b.mat(STEEL);b.bevel(0x4e4641,0,1.249,-.341,.180,.016,.113,.016);
        for(int i:new int[]{-1,1}){
            b.save().at(.399*i,0,-.447);
            b.mat(LEATHER);
            for(int j=-3;j<=3;j++){
                b.bevel(0x453731,j*.052,.567,.016,.047,.012,.343,.005);
                b.bar(0x6c5140,j*.052,.572,-.129,j*.052,.572,.166,.003,.003);
            }
            for(int s:new int[]{-1,1}){
                b.bevel(0x4c3a31,.209*s,.558,.009,.085,.064,.39,.031);
                b.bar(0x946749,s*.166,.584,-.126,s*.166,.584,.197,.005,.006);
                b.save().at(0,.792,-.203).x(-9);
                b.bar(CORD,s*.168,-.211,.069,s*.168,.214,.069,.007,.006);
                b.bar(0x5a4136,s*.249,-.196,.038,s*.249,.191,.038,.007,.008);
                b.back();
            }
            b.mat(MATTE);b.box(LEAD,-.284*i,.552,-.081,.067,.111,.048);
            b.box(0xaf4230,-.284*i,.608,-.081,.052,.014,.031);
            // Retractor and upper belt guide on the B-post.
            b.bar(0x1d1b1b,.379*i,.534,-.290,.351*i,.831,-.423,.050,.016);
            b.mat(STEEL);b.bevel(ALU,.343*i,.838,-.438,.066,.059,.014,.007);
            b.back();
            b.mat(LEATHER);b.box(0x211c1b,.738*i,.765,-.938,.091,.174,.521);
            b.box(VINYL,.712*i,.801,-.915,.102,.056,.346);
            b.mat(STEEL);b.bar(0x826954,.735*i,.818,-1.198,.739*i,.821,-.699,.008,.009);
            b.mat(LEATHER).save().at(.366*i,1.262,.094).x(8);
            b.bevel(0x665342,0,0,0,.511,.028,.157,.028);b.back();
            b.mat(STEEL);b.bar(0x715741,.161*i,1.248,.030,.228*i,1.253,.030,.009,.01);
            b.mat(LEATHER);b.box(0x53453b,.359*i,.699,-1.035,.565,.016,.23);
            for(int j=-3;j<=3;j++)b.box(0x463a34,.354*i+j*.078,.712,-.998,.043,.012,.255);
            b.mat(STEEL);b.disk(0x1c1d1e,.387*i,.902,-1.34,.116,.018,16);
            b.disk(0x343a3d,.387*i,.915,-1.34,.104,.014,16);
            for(int k=-3;k<=3;k++)b.box(0x121519,.387*i,.926,-1.34+k*.019,.158,.005,.011);
        }
        b.save().at(0,0,CabVisit.DASH);
        // Column stalk, rim index and horn button.
        b.save().at(.417,.764,.041).x(23);
        b.mat(STEEL);b.circle(0x886141,0,0,-.022,.052,.02,16);
        b.circle(0x161b23,0,0,-.033,.036,.009,14);
        b.box(0xc13427,0,0,-.038,.036,.014,.004);
        b.bar(0x8e9ba3,-.03,.026,.092,-.179,.093,.055,.009,.009);
        b.mat(RUBBER);b.bevel(0x252327,-.179,.094,.055,.045,.019,.016,.004);
        for(int i=0;i<3;i++){
            b.save().z(120*i);b.box(0x515e67,0,.090,-.007,.014,.067,.006);
            for(int j=0;j<3;j++)b.circle(0x191918,0,.069+j*.019,-.012,.006,.003,8);
            b.back();
        }
        b.back();
        // Faces on the dash point toward the seat, i.e. -Z.
        b.mat(LEATHER);b.bevel(0x242729,.402,.862,.18,.569,.073,.117,.020);
        b.mat(STEEL);
        for(int i=0;i<4;i++){
            b.save().at(.58-i*.105,.795,.132).y(180);
            b.circle(0xb7b4a1,0,0,0,.049,.008,16);
            b.mat(MATTE);b.plate(256+i*32,0,32,32,0,0,.005,.092,.092);
            b.back();
        }
        b.save().at(.012,.791,.148).y(180);
        b.mat(STEEL);b.plate(384,160,80,20,0,0,0,.242,.062);
        for(int j:new int[]{-1,1}){
            b.circle(0xbcbebc,j*.131,.002,.008,.018,.024,10);
            b.circle(GRILL,j*.131,.002,.021,.013,.008,10);
        }
        for(int i=0;i<5;i++)b.bevel(ALU,.034*i-.068,-.052,.007,.028,.018,.025,.004);
        b.back();
        b.mat(STEEL);b.bar(ALU,-.214,.744,.142,-.716,.744,.142,.007,.007);
        b.mat(RUBBER);b.bevel(0x19191b,-.441,.791,.148,.456,.122,.016,.008);
        b.mat(CLOTH);b.box(0xd7c9a6,-.354,.796,.137,.158,.079,.006);
        b.box(0x9b4726,-.324,.796,.132,.011,.076,.005);
        b.mat(MATTE);b.save().at(-.544,.793,.129).y(180);
        b.plate(448,201,64,44,0,0,0,.148,.099);b.back();
        b.back();
        b.mat(MATTE);b.bevel(0x141619,0,.547,-.062,.172,.051,.353,.028);
        b.mat(STEEL);b.bevel(0x7e898c,0,.573,-.062,.137,.018,.317,.014);
        b.mat(RUBBER);b.bevel(0x181918,0,.585,.005,.093,.029,.145,.013);
        for(int j=0;j<4;j++)b.disk(0x1a2024,0,.605+j*.014,.011-j*.005,.055-.008*j,.011,10);
        b.mat(WOOD);b.disk(0x996134,0,.754,-.036,.027,.04,10);
        b.mat(STEEL);b.disk(0xe4c49b,0,.78,-.036,.019,.008,10);
        b.save().at(0,0,CabVisit.DASH);
        // Left auxiliary panel, accessible from outside the open door.
        b.mat(PAINT);b.bevel(0x282827,.716,.782,.138,.152,.181,.031,.013);
        b.mat(STEEL);b.box(0x9b947f,.716,.783,.119,.133,.167,.011);
        b.mat(RUBBER);b.box(0x181e23,.716,.783,.111,.126,.159,.009);
        for(int i:new int[]{-1,1})for(int j:new int[]{-1,1}){
            b.mat(STEEL);b.circle(ALU,.716+i*.054,.782+j*.070,.105,.004,.006,6);
        }
        b.mat(STEEL);b.circle(0x35404a,.710,.739,.100,.034,.029,12);
        b.circle(0xdac6a0,.710,.739,.087,.023,.018,10);
        b.mat(RUBBER);b.circle(GRILL,.736,.827,.104,.022,.021,10);
        b.box(0xe4c593,.710,.789,.103,.096,.003,.004);
        b.back();
        b.mat(LEATHER);b.bevel(0x4e3d31,0,1.28,-.38,1.30,.036,.996,.068);
        b.mat(CLOTH);b.bar(0x75604a,-.621,1.255,-.39,.621,1.255,-.39,.014,.011);
        b.mat(STEEL);b.box(ALU,0,1.167,.121,.016,.109,.019);
        b.mat(LEATHER);b.bevel(0x1b1715,0,1.133,.118,.218,.065,.037,.011);
        b.mat(SHINE);b.box(0x6f828d,0,1.129,.097,.192,.042,.006);
    });
    private static final Metal MAP_DOOR=cast(b->{
        b.mat(WOOD);b.bevel(0x4b3324,0,.061,-.023,.469,.129,.019,.009);
        b.mat(LEATHER);b.box(0x352e26,0,.057,-.012,.454,.102,.008);
        b.mat(STEEL);b.bar(ALU,-.222,.116,-.032,.223,.116,-.032,.006,.007);
        b.box(CHROME,-.122,.077,-.04,.069,.018,.022);
        b.circle(0x3e3a32,-.122,.077,-.054,.006,.008,8);
        b.save().at(.062,.060,-.034).y(180);
        b.mat(MATTE);b.plate(456,19,56,11,0,0,0,.153,.030);b.back();
        b.mat(STEEL);
        for(int i:new int[]{-1,1})b.box(0x8c9092,i*.168,.000,-.017,.043,.010,.05);
    });
    private static final Metal KEY=cast(b->{
        b.mat(STEEL);
        b.circle(0x8c8163,0,0,0,.014,.028,8);
        b.mat(RUBBER);b.bevel(0x24272b,0,0,-.023,.047,.021,.034,.005);
        b.mat(STEEL);b.circle(0x9d8d69,-.011,-.003,-.038,.008,.009,8);
    });
    // The shaft turns with the hand. The tag hangs from the ring under gravity.
    private static final Metal FOB=cast(b->{
        b.mat(STEEL);
        b.box(0xd3c49e,-.006,-.022,0,.007,.041,.009);
        b.mat(LEATHER);b.bevel(0x9d3420,-.007,-.055,0,.031,.047,.012,.008);
        b.box(0xdfb66f,-.006,-.054,-.006,.016,.005,.004);
    });
    static final Metal GAUGE=cast(b->{
        b.mat(SHINE);b.bar(0xf69355,0,0,0,0,.030,0,.004,.005);
        b.mat(STEEL);b.circle(0xcaac75,0,0,0,.005,.007,8);
    });
    private static final Metal LAMPS=cast(b->{
        b.mat(LAMP);
        for(int i=0;i<3;i++)b.box(i==1?0x4eae68:0xc96027,.286-.017*i,.734,.131,.010,.008,.005);
        b.box(0xa6c181,.021,.794,.143,.105,.006,.005);
    });
    static final Metal PULL=cast(b->{
        b.mat(STEEL);b.circle(0x867453,0,0,.023,.005,.063,8);
        b.mat(RUBBER);b.circle(0x272b2d,0,0,-.006,.019,.018,10);
        b.mat(MATTE);b.circle(0xede0c5,0,0,-.017,.010,.003,8);
    });
    // Real foot wells. The painted sills sit above the carpet, which stops at
    // the firewall and runs under the seat sliders, never through the cushions.
    private static final Metal FOOTWELLS=cast(b->{
        b.mat(RUBBER);
        b.bevel(0x201e1e,0,.313,-.101,1.688,.034,1.238,.092);
        b.bevel(0x211c1c,0,.461,.422,1.692,.319,.117,.032);
        b.bevel(0x212327,0,.637,.465,1.639,.093,.198,.017);
        b.bevel(0x2b201a,0,.375,-.088,.264,.14,1.051,.055);
        b.mat(MATTE);b.box(0x171a1f,0,.559,.254,.362,.223,.126);
        b.mat(STEEL);b.bevel(0x75654e,0,.611,.172,.315,.092,.049,.015);
        b.box(0x2c3032,0,.611,.143,.286,.067,.012);
        for(int j=0;j<3;j++){
            b.box(0x89857b,0,.592+j*.020,.131,.253,.005,.012);
            b.box(0xc9be98,j%2==0?.055:-.042,.592+j*.020,.120,.042,.011,.016);
        }
        for(int i:new int[]{-1,1}){
            b.save().at(.431*i,0,0);
            b.mat(RUBBER);
            b.bevel(0x151719,0,.339,.062,.524,.014,.483,.042);
            b.bevel(0x2b2b2c,0,.347,.062,.489,.008,.446,.036);
            for(int j=-4;j<=4;j++)b.box(0x1c1c1e,0,.353,.062+j*.045,.434,.007,.023);
            for(int s:new int[]{-1,1}){
                b.mat(STEEL);
                b.bevel(0x484740,.166*s,.351,-.431,.051,.041,.417,.010);
                b.box(0x282e2d,.166*s,.389,-.438,.030,.049,.328);
                b.disk(0x9b947f,.166*s,.374,-.239,.012,.008,6);
                b.mat(LEATHER);
                b.bar(0x6a4940,.236*s,.352,-.134,.236*s,.352,.237,.007,.008);
            }
            b.mat(LEATHER);
            b.bevel(0x302a27,.355*i,.397,.420,.057,.125,.136,.018);
            b.mat(MATTE);
            b.bevel(0x161a1c,.332*i,.399,.417,.063,.098,.124,.018);
            for(int j=-2;j<=2;j++)b.box(0x41413c,.296*i,.399+j*.017,.417,.013,.008,.114);
            b.mat(STEEL);
            b.bevel(0x76736b,.441*i,.378,-.066,.116,.017,.986,.021);
            for(int j=-1;j<=1;j++)b.box(0x343b3c,(.441+j*.021)*i,.389,-.066,.011,.007,.907);
            b.box(0x917456,.441*i,.393,-.064,.075,.009,.211);
            b.box(0x3e3d38,.441*i,.399,-.064,.059,.006,.178);
            for(int j:new int[]{-1,1})b.disk(0xaaa18f,.441*i,.393,-.074+j*.413,.009,.011,7);
            b.back();
        }
        // Three suspended pedals, ribbed boots, the column grommet and a parking
        // brake release. The wheel is on the left as seen from the driver's seat.
        b.mat(RUBBER);b.bevel(0x222020,.415,.492,.326,.143,.147,.079,.031);
        b.mat(STEEL);b.bar(0x484b4b,.417,.49,.332,.417,.734,.396,.066,.063);
        for(int j=0;j<3;j++){
            double x=.571-j*.143;
            b.mat(STEEL);b.bar(0x76736c,x,.627,.323,x,.442,.226,.025,.018);
            b.save().at(x,.444,.219).x(23);
            b.mat(RUBBER);b.bevel(0x151619,0,0,0,j==2?.055:.085,j==2?.125:.070,.022,.006);
            for(int k=-2;k<=2;k++)
                b.box(0x4b4945,0,k*(j==2?.022:.012),-.014,j==2?.046:.072,.006,.007);
            b.back();
        }
        b.mat(STEEL);b.bar(0x655f57,.679,.640,.299,.679,.620,.168,.013,.015);
        b.mat(LEATHER);b.bevel(0x4f3121,.679,.619,.150,.078,.028,.040,.005);
        b.mat(STEEL);b.bar(ALU,.671,.622,.126,.693,.622,.126,.004,.004);
    });
    private static final Metal COURTESY=cast(b->{
        b.mat(LAMP);
        b.bevel(0xffecc8,0,1.239,-.341,.152,.013,.083,.012);
        for(int i:new int[]{-1,1}){
            b.bevel(0xf4b768,i*.490,.585,.259,.086,.013,.031,.009);
            b.patch(288,416,96,96,0x39ffbf78,i*.439-.196,.359,.005,i*.439+.196,.359,.005,
                i*.439+.076,.359,.296,i*.439-.076,.359,.296);
        }
    });
    static void draw(Paint p,Lead a,double t){
        p.add(TRIM).add(FOOTWELLS);
        if(max(a.door,a.rightDoor)>.072)p.add(COURTESY);
        p.push().at(0,0,CabVisit.DASH);
        p.push().at(-.441,.734,.139).x(-72*a.drawer).add(MAP_DOOR).pop();
        double turn=a.switchTurn*47;
        double settle=max(0,a.age-CabVisit.KEY);
        double pendulum=a.switchTurn*13*sin(settle*.8)*exp(-settle*.145)+a.rev*3*sin(t*.71);
        p.push().at(.710,.739,.073).z(turn).add(KEY)
            .at(-.011,-.003,-.045).z(-turn+pendulum-12).add(FOB).pop();
        p.push().at(.736,.827,.095-.023*a.throttle).add(PULL).pop();
        if(a.switchTurn>.38)p.add(LAMPS);
        for(int j=0;j<4;j++){
            double move=switch(j){case 0->a.rev*118;case 1->0;case 2->a.rev*170;default->a.switchTurn*72;};
            p.push().at(.58-j*.105,.795,.121).z(-114+move+sin(t*.72)*a.rev*1.1).add(GAUGE).pop();
        }
        p.pop();
    }
    static void card(Forge b,int i){
        b.mat(LEATHER).save().at(i*.846,.624,.038).y(-90*i);
        b.plate(384,96,128,64,0,0,0,1.212,.412);
        b.mat(STEEL);
        b.box(CHROME,0,.18,.007,1.188,.013,.008);
        b.box(0x83705a,0,-.181,.011,1.196,.011,.021);
        b.box(ALU,i*.367,.102,.016,.113,.034,.038);
        b.bevel(0x232426,i*.353,.094,.034,.076,.031,.015,.006);
        b.mat(WOOD);b.bevel(0x764b34,-i*.056,-.014,.028,.521,.063,.071,.016);
        b.mat(STEEL);b.bar(CHROME,-i*.228,.044,.069,i*.116,.045,.064,.025,.025);
        b.bar(ALU,-i*.228,.044,.069,-i*.235,.037,.017,.024,.021);
        b.bar(ALU,i*.116,.045,.064,i*.142,.021,.01,.021,.022);
        b.circle(ALU,i*.425,.028,.023,.023,.038,12);
        b.bar(ALU,i*.425,.028,.04,i*.361,-.047,.041,.013,.012);
        b.mat(RUBBER);b.circle(0x20201f,i*.36,-.045,.056,.017,.041,10);
        b.mat(STEEL);b.box(0x655346,-.462*i,-.091,.009,.204,.069,.013);
        b.mat(LAMP);b.box(0xa76236,-.462*i,-.091,.016,.155,.029,.006);
        b.back();
        b.mat(STEEL);b.circle(CHROME,i*.918,.645,-.63,.023,.024,10);
        b.box(0x2a2a27,i*.918,.641,-.646,.016,.011,.009);
        for(double y:new double[]{.446,.723}){
            b.mat(PAINT);b.box(0x333e47,i*.89,y,.668,.058,.068,.046);
            b.mat(STEEL);b.disk(0x7c7163,.899*i,y,.644,.014,.087,8);
        }
    }
}
