package frostdeath;

import static frostdeath.Metal.*;
import static frostdeath.ShopView.Paint;

/** Dressing only. No block inventories, prices, drops or copies of players' goods. */
final class ShopSet {
    private ShopSet(){}
    static final int CREAM=0xf9ebce, NAVY=0x203b5a, BRICK=0xa63824, LEMON=0xffce3c, BLACK=0x182028,
        SAND=0xca9744, WOODEN=0x925434, WORN=0x995d37, TIN=0xb6b8ad, CHAIN=0x484b4f;
    static final Metal BOTTLE=bottle(true), UNCORKED=bottle(false);
    private static Metal bottle(boolean sealed){
        return cast(b->{
        b.mat(GLASS);
        b.rings(0x9582b8a5,10,1,0,.033,.033,0,.010,.038,.038,0,.146,.038,.038,0,.18,.018,.018,0,
            .224,.013,.013,0,.245,.016,.016,0);
        b.mat(SHINE);
        b.rings(0xf4ac29,10,1,.009,.033,.033,0,.144,.034,.034,0,.17,.020,.020,0,.187,.014,.014,0);
        b.disk(0xffdf8e,0,.187,0,.014,.006,10);
        b.disk(0xfff1cc,0,.202,0,.009,.025,8);
        b.disk(0xd7e9dc,0,.235,0,.016,.015,8);
        if(sealed)b.disk(0xe4c384,0,.245,0,.018,.008,10);
        else{
            b.disk(0xd4e7df,0,.244,0,.016,.006,12);
            b.disk(0x526755,0,.247,0,.009,.002,10);
        }
        b.disk(CREAM,0,.093,0,.039,.083,12);
        b.disk(NAVY,0,.075,0,.0398,.024,12);
        b.disk(0xeed084,0,.090,0,.040,.004,12);
        for(int i:new int[]{-1,1}){
            b.save().y(i==1?0:180);
            b.plate(128,80,48,32,0,.098,.041,.067,.067);
            b.back();
        }
        b.box(0xd6e8df,.025,.146,.026,.004,.018,.003);
        });
    }
    static final Metal CROWN=cast(b->{
        b.mat(STEEL);b.disk(0xd8ad56,0,.004,0,.018,.008,12);
        b.disk(0x346071,0,.009,0,.013,.003,10);
        for(int i=0;i<8;i++){
            b.save().y(45*i);b.box(0xd8bb76,0,.003,.018,.005,.008,.003);b.back();
        }
    });
    private static void key(Forge b,int degrees,int color){
        b.save().y(degrees).mat(STEEL);
        b.disk(color,0,.006,0,.025,.009,8);
        b.disk(0x484742,0,.011,0,.013,.004,8);
        b.box(color,0,.007,.054,.014,.01,.079);
        b.box(color,.009,.006,.079,.018,.01,.022);
        b.box(color,.010,.006,.063,.017,.008,.009);b.back();
    }
    static final Metal KEYRING=cast(b->{
        key(b,47,TIN);b.save().at(0,.011,0);key(b,-15,0xc7995b);b.back();
        b.mat(LEATHER);b.save().y(-79);
        b.bevel(0x85352a,0,.009,.043,.046,.017,.071,.009);
        b.box(SAND,0,.019,.063,.024,.004,.006);b.back();
        b.mat(STEEL);b.disk(0x9b8b68,0,.023,0,.017,.004,8);
    });
    // Hollow carrier. Six necks, six loose compartments and a finger slot.
    // The rear-left cell is the one which can be emptied during a break.
    private static final Metal BOX=cast(b->{
        b.mat(CLOTH);
        b.bevel(0xe4aa22,0,.006,0,.310,.012,.212,.008);
        for(int s:new int[]{1,-1}){
            b.box(LEMON,0,.060,s*.102,.309,.096,.008);
            b.box(LEMON,s*.150,.060,0,.009,.096,.196);
            b.box(0xd19b23,0,.105,s*.103,.314,.011,.013);
            b.box(0xe6bf47,s*.051,.048,0,.005,.071,.193);
            b.box(0xd89e24,s*.150,.1055,0,.012,.011,.195);
            b.save().at(0,0,s*.107).y(s==1?0:180);
            b.box(NAVY,0,.057,0,.204,.044,.003);
            b.plate(176,80,72,24,0,.057,.003,.225,.075);
            b.back();
        }
        b.box(LEMON,0,.085,0,.291,.146,.008);
        for(int s:new int[]{1,-1})b.box(LEMON,s*.100,.184,0,.073,.052,.009);
        b.box(0xffd340,0,.225,0,.265,.030,.013);
        b.box(0xd8a330,0,.210,0,.125,.006,.014);
        b.box(0xffec94,0,.229,.007,.21,.005,.002);
    });
    private static void lamp(Forge b,double x,double z,double y){
        b.save().at(x,y,z);b.mat(STEEL);
        b.bar(CHAIN,0,0,0,0,5.16-y,0,.018,.018);
        b.rings(0x304c45,10,.89,-.11,.36,.36,0,-.076,.373,.373,0,.044,.155,.155,0,.14,.123,.123,0);
        b.mat(LAMP);b.disk(0xffe6a3,0,-.129,0,.317,.029,10);
        b.disk(0xfff7ce,0,-.154,0,.119,.052,10);b.back();
    }
    static final Metal FRAME=cast(b->{
        b.mat(WOOD);
        for(double x:new double[]{-6.86,-2.16,2.13,6.86}){
            b.box(0x553321,x,3.722,0,.162,.235,7.23);
            for(int k:new int[]{1,-1}){
                b.bar(0x8c5636,x,3.774,k*3.59,x,5.746,0,.19,.205);
                b.bar(0x75412a,x,3.74,k*.98,x,4.59,k*1.95,.126,.131);
                b.box(0x333735,x,3.73,k*2.99,.209,.269,.213);
            }
            b.box(0x9c5e33,x,4.697,0,.161,1.86,.19);
        }
        for(int i:new int[]{-1,1}){
            for(int k=-1;k<=1;k++)b.box(0x694329,4.13+i*0.52,4.14,k,.086,.22,1.99);
        }
        lamp(b,-4.97,-.24,2.79);lamp(b,.18,-.21,3.21);lamp(b,5,.03,3.14);
        b.mat(PAINT);
        for(double x:new double[]{-8,-2,8}){
            b.box(0x74291e,x,1.437,5.522,.709,2.855,.032);
            for(double dx:new double[]{-.361,.361})b.box(0x3e3029,x+dx,1.45,5.528,.06,2.897,.061);
            for(int i=0;i<4;i++)b.box(0xba8662,x,1.021+i*.139,5.553,.57,.047,.034);
        }
        // Fixed chain fall, hook and exposed trolley.
        b.mat(STEEL);
        b.box(0x4f565e,3.065,3.513,.04,4.101,.21,.108);
        b.box(0x9e6534,3.065,3.419,.04,4.123,.041,.191);
        b.bevel(0xf3a333,3.407,3.209,.057,.31,.361,.202,.04);
        b.circle(0x3f454e,3.407,3.236,.161,.123,.028,12);
        b.circle(SAND,3.407,3.236,.184,.076,.021,10);
        for(int j=0;j<16;j++){
            b.save().at(3.43,3.03-.052*j,.091).y(j%2*90);
            b.box(CHAIN,0,0,0,.043,.073,.018);
            b.box(0x999381,-.016,0,.008,.009,.06,.007);b.back();
        }
        b.bar(SAND,3.43,2.224,.1,3.397,2.106,.1,.041,.043);
        b.bar(SAND,3.397,2.106,.1,3.515,2.086,.1,.041,.043);
        b.bar(SAND,3.515,2.086,.1,3.552,2.181,.1,.031,.034);
    });
    static final Metal COUNTER=cast(b->{
        b.mat(WOOD);
        b.box(0x77482d,0,1.008,0,3.104,.061,1.082);
        b.box(0xdba069,0,.968,.568,3.091,.056,.046);
        for(int i=-1;i<=1;i++){
            b.box(0x855438,i,.471,.513,.976,.791,.048);
            for(int j=0;j<4;j++)b.box(0xb67848,i,.139+j*.191,.544,.949,.117,.037);
        }
        b.mat(STEEL);b.box(CHAIN,0,.075,.546,3.021,.151,.093);
        b.box(0x343e45,0,.655,.577,.921,.387,.030);
        b.box(0xe6b563,0,.655,.6,.877,.33,.017);
        b.box(0x232e38,0,.655,.611,.836,.288,.013);
        b.mat(PAINT);
        b.bevel(0x774126,0,1.058,.064,.851,.037,.747,.031);
        b.bevel(0x26312c,0,1.08,.06,.805,.023,.71,.023);
        for(int i:new int[]{1,-1})b.box(TIN,.417*i,1.107,.04,.019,.082,.756);
        // A low rear lip with a thumb notch, so he can lift the seal.
        b.box(TIN,.126,1.091,-.326,.587,.049,.023);
        b.box(TIN,-.387,1.091,-.326,.070,.049,.023);
        b.box(0xa78a59,-.260,1.078,-.326,.183,.022,.021);
        b.box(SAND,0,1.085,.433,.867,.043,.023);
        b.mat(CLOTH);
        b.save().at(-.63,1.05,.156).y(12);b.box(0xf1d6a4,0,0,0,.285,.017,.406);
        for(int i=0;i<7;i++)b.box(0x7d6953,0,.010,-.121+.031*i,.191-.012*(i%3),.002,.007);
        b.box(0x953226,-.059,.011,.126,.08,.003,.055);b.back();
        b.mat(PAINT);b.box(BRICK,1.163,1.163,.057,.446,.223,.521);
        b.box(0x542a22,1.163,1.270,.057,.398,.019,.461);
        for(int j=0;j<3;j++){
            b.box(0x614329,1.24-.094*j,1.392,.083,.045,.273,.041);
            b.box(TIN,1.24-.094*j,1.57,.083,.039,.128,.018);
        }
        b.mat(STEEL);b.bar(CHAIN,-1.37,1.03,-.415,-1.37,2.091,-.415,.06,.05);
        b.bar(CHAIN,-1.37,2.091,-.415,-.82,2.246,-.26,.039,.04);
        b.mat(PAINT);b.bevel(BRICK,-.82,2.238,-.26,.31,.133,.23,.038);
        b.mat(LAMP);b.box(0xffe9ad,-.82,2.167,-.26,.257,.027,.207);
    });
    static final Metal BAYS=cast(b->{
        b.mat(RUBBER);
        for(int j=0;j<3;j++){
            b.disk(0x262b2c,6.842,.184+j*.31,2.247,.456,.307,16);
            b.disk(0x373c40,6.842,.191+j*.31,2.247,.461,.068,16);
        }
        b.disk(TIN,6.842,.95,2.247,.218,.048,16);
        b.disk(0x181e23,6.842,.979,2.247,.142,.019,16);
    });
    static void draw(Paint p,Lead a,double t){
        p.lamp(0,2.4,1.2,6);p.add(FRAME);
        p.lamp(.45,1.3,0,9);p.add(COUNTER);
        p.push().at(BenchBreak.CARRIER).add(BOX).pop();
        for(int i=0;i<6;i++)if(i!=0||a.bottleInCase())
            p.push().at(BenchBreak.cradle(i)).add(BOTTLE).pop();
        if(a.keysOnDesk())p.push().at(BenchBreak.KEYS).add(KEYRING).pop();
        if(a.bottleOnDesk())p.push().at(BenchBreak.GLASS).y(14).add(UNCORKED).pop();
        if(a.capOnDesk())p.push().at(BenchBreak.CAP).add(CROWN).pop();
        if(a.emptySeal())p.push().at(Blocking.SEAL).x(-90).add(LeadParts.SEAL).pop();
    }
}
