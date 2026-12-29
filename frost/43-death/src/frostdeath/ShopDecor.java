package frostdeath;

import static frostdeath.Metal.*;
import static frostdeath.ShopSet.*;
import static frostdeath.ShopView.Paint;
import static java.lang.Math.*;

/** The inhabited half of the shop. Coordinates use the same local datum as the
 * stonecutter, stamped-work station, counter and car. No entity has an inventory. */
final class ShopDecor {
    private static final int COLD=0xd4e5e9,DRY=0x9a6846,RED=0xc3492e,SHADOW=0x69162124,
        GRAY=0x444c4c,COAL=0x222a2e,GREEN=0x31534a,GLINT=0xe6e1cc;
    private static void guard(Forge b,int x,int z){
        // Caged ceiling lanterns. Back and top meet the lintel, bottom lights the lane.
        b.mat(STEEL).save().at(x,3.5,z);
        b.box(COAL,0,.06,0,1.076,.923,1.08);
        b.box(0x65543f,0,-.389,0,1.133,.135,1.139);
        b.mat(LAMP);b.box(0xffdf98,0,-.502,0,1.025,.092,1.018);
        b.box(0xffedb5,0,-.551,0,.871,.03,.87);
        b.mat(MATTE);
        for(int i:new int[]{1,-1}){
            b.box(COAL,.51*i,-.508,0,.06,.154,1.085);
            b.box(COAL,0,-.508,.51*i,1.03,.154,.059);
            b.box(GRAY,.17*i,-.57,0,.031,.023,1.01);
        }
        b.back();
    }
    private static void gate(Forge b,double x,double width,int id){
        b.mat(PAINT).save().at(x,0,5.19);
        for(int d:new int[]{-1,1}){
            b.box(COAL,d*(width*.5-.071),1.977,0,.139,3.95,.258);
            b.box(0x91998c,d*(width*.5-.065),2.011,.133,.035,3.87,.04);
            b.bar(0x835338,d*width*.5,3.02,0,d*(width*.5-1.11),3.981,0,.185,.189);
        }
        for(int j=0;j<4;j++){
            b.box(j==3?0x753324:0x39464a,0,3.894-j*.194,0,width-.11,.194,.191);
            b.box(j==3?0xb36144:0x666d65,0,3.912-j*.194,.101,width-.17,.052,.028);
        }
        b.box(0x171f23,0,3.193,.018,width,.065,.253);
        for(int i=1;i<width;i+=2){
            double dx=i-width*.5;
            b.box(COAL,dx,3.651,.11,.73,.265,.022);
            b.box(0x9ab3ad,dx,3.651,.129,.639,.178,.018);
            b.box(0x4d6265,dx,3.675,.146,.614,.1,.018);
        }
        b.mat(STEEL);b.box(GRAY,0,4,.196,width,.057,.127);
        b.back();
    }
    static final Metal ARCH=cast(b->{
        for(int z:new int[]{-4,4})for(int x:new int[]{-5,0,5})guard(b,x,z);
        gate(b,-5,4.99,1);gate(b,3,8.99,2);
        // High enamel sign with a rim full of snow, old angled feet and a pair of swan-necks.
        b.save().at(0,.82,.39);
        b.mat(STEEL);
        for(int i:new int[]{1,-1}){
            b.box(0x412f29,3.57*i,5.683,5.037,.192,2.923,.245);
            b.bar(GRAY,i*3.59,6.41,4.96,i*3.59,5.818,3.829,.111,.12);
            b.bar(GRAY,i*2.813,6.919,5.247,i*2.813,7.237,5.708,.054,.052);
            b.bar(GRAY,i*2.813,7.237,5.708,i*2.813,7.108,5.98,.058,.052);
            b.mat(PAINT);b.disk(GREEN,i*2.813,7.072,5.996,.212,.142,10);
            b.mat(LAMP);b.disk(0xffe6ab,i*2.813,6.993,5.996,.158,.039,10);
        }
        b.mat(PAINT);b.bevel(0x6a2f21,0,6.283,5.23,9.24,1.754,.231,.086);
        b.box(0x341e19,0,6.282,5.353,9.124,1.736,.057);
        b.mat(LAMP);b.plate(0,128,256,48,0,6.28,5.39,9.062,1.691);
        b.mat(MATTE);
        for(int j=0;j<11;j++)b.bevel(COLD,-4.2+j*.84,7.172,5.249,.91,.097+.031*(j%3),.308,.034);
        b.back();
        for(int i=0;i<34;i++){
            double x=-8.28+.5*i;
            b.bevel(i%3==0?0xc1d5df:0xe9f0ef,x,5.506,6.204,.517,.142+.042*(i%3),.674,.031);
            if(i%4==0||i%5==1){
                b.save().at(x,5.466,6.46);
                b.shape(0xb9cfd9,-.142-.07*(i%5),.029,.026,0,.005,-.079,.096,.092,0,.021,.015,.118,.123,0,.033);
                b.back();
            }
        }
        // Perimeter gutter and a downward curved joint on the outside of each pillar.
        b.mat(STEEL);
        for(int i:new int[]{1,-1}){
            b.box(0x454947,i*8.554,2.53,5.183,.175,5.896,.19);
            for(int j=0;j<3;j++)b.box(0x282e2e,i*8.554,.412+j*1.829,5.183,.214,.102,.235);
            b.bar(0x444641,i*8.555,.177,5.183,i*8.543,-.122,5.86,.18,.183);
            // Slatted hitching rail above the real lead post.
            b.box(0x654130,i*7,.107,8.573,.209,.183,2.036);
            b.circle(SAND,i*7,.218,9.5,.12,.028,8);
            b.circle(0x463b32,i*7,.218,9.521,.072,.022,8);
        }
    });
    private static void satchel(Forge b,double x,double y,double z,int color){
        b.save().at(x,y,z);b.mat(CLOTH);
        b.shape(color,0,.604,.438,0,.047,.142,.656,.523,.015,.062,.409,.6,.414,0,.056,
            .461,.466,.337,.036,.034,.563,.192,.197,.046,.039);
        b.bevel(0x765030,0,.538,.036,.219,.039,.242,.029);
        for(int i:new int[]{-1,1})b.bar(0x734522,.147*i,.421,.214,.192*i,.056,.237,.049,.043);
        b.box(0xe4c584,0,.284,.254,.178,.116,.016);b.back();
    }
    static final Metal CAGE=cast(b->{
        // The stock is anonymous prop geometry. No contents from the ledger are read on this side.
        b.mat(STEEL);b.box(COAL,-6,1.762,-4.327,2.94,1.841,.115);
        for(int j=0;j<2;j++){
            double y=1.049+.794*j;
            b.box(0x806344,-6,y-.037,-3.48,2.996,.084,1.841);
            for(int i=0;i<3;i++)satchel(b,-6.84+i*.84,y,-3.17+.187*j,(i+j)%2==0?0x7d5039:0x65623e);
        }
        b.mat(STEEL);
        for(int x=0;x<3;x++)b.box(GRAY,-7.445+x*1.445,1.823,-2.613,.091,1.739,.102);
        for(int x=0;x<17;x++)b.box(0x434a46,-7.417+x*.179,1.807,-2.578,.026,1.636,.024);
        for(int i=0;i<8;i++)b.box(0x292f33,-6,1.096+i*.211,-2.56,2.948,i==0||i==7?.094:.026,.024);
        b.box(GRAY,-6,1.767,-2.546,.587,.165,.058);
        b.plate(128,112,64,16,-6,1.767,-2.508,.538,.132);
        b.box(SAND,-6.036,1.57,-2.529,.103,.119,.047);
        b.box(COAL,-6.036,1.584,-2.497,.027,.039,.024);
        // Blueprint, peg rail, blue work shirt and the labelled cabinet by the worktop.
        b.box(0x75452e,1.563,2.037,-4.367,1.851,1.001,.115);
        b.plate(0,256,256,96,1.563,2.038,-4.3,1.758,.818);
        b.box(0x802817,1.499,.532,-3.464,2.02,.939,.127);
        for(int j=0;j<4;j++){
            b.box(j==0?0xb44231:0x992d21,1.501,.201+j*.222,-3.383,1.928,.201,.043);
            b.box(TIN,j==2?1.073:1.485,.229+j*.222,-3.346,j==2?.728:.98,.037,.039);
        }
        b.box(COAL,1.941,.645,-3.347,.744,.197,.032);
        b.mat(PAINT);b.plate(192,26,64,18,1.941,.645,-3.328,.673,.182);
        b.save().at(-7.444,1.56,-1.496).y(90);
        b.mat(WOOD);b.box(DRY,0,1.02,0,1.442,.159,.079);
        b.mat(STEEL);b.circle(SAND,0,1.022,.08,.066,.213,8);
        b.mat(CLOTH);b.box(0x3e6686,0,.491,.126,.457,.904,.136);
        for(int i:new int[]{1,-1}){
            b.save().at(i*.285,.767,.125).z(i*17);
            b.box(0x33536c,0,0,0,.182,.394,.174);b.back();
            b.bar(0x7193a5,.15*i,.958,.212,.02*i,.795,.211,.075,.028);
            b.box(0x426e89,i*.119,.62,.204,.135,.111,.027);
        }
        b.box(0x234261,0,.418,.203,.044,.76,.019);
        for(int j=0;j<5;j++)b.box(TIN,0,.763-.125*j,.223,.022,.021,.017);
        b.back();
    });
    private static void mug(Forge b,double x,double y,double z,int color){
        b.mat(PAINT).save().at(x,y,z);
        b.disk(color,0,.068,0,.068,.134,10);
        b.disk(CREAM,0,.134,0,.072,.013,10);
        b.disk(0x443329,0,.139,0,.056,.009,10);
        b.box(color,.091,.072,0,.019,.078,.027);
        for(int i:new int[]{1,-1})b.box(color,.08,.063+.039*i,0,.042,.016,.026);
        b.back();
    }
    static final Metal CHAIRS=cast(b->{
        b.mat(WOOD);
        for(int i:new int[]{-1,1})for(int j:new int[]{-1,1})
            b.bar(0x54311f,.204*i,0,.204*j,.175*i,.46,.175*j,.059,.058);
        for(int i:new int[]{-1,1})b.bar(0x765034,.192*i,.453,.185,.193*i,.963,.223,.053,.054);
        b.bevel(0x996543,0,.479,0,.514,.074,.474,.025);
        b.box(0xa67247,0,.887,.217,.437,.14,.037);
        b.box(0x7d4925,0,.71,.199,.422,.075,.026);
        b.mat(DUST);b.bevel(SHADOW,0,.009,0,.564,.006,.532,.114);
    });
    static final Metal FAMILY=cast(b->{
        // A welded fridge with a separate icebox, old calendar and a mended handle.
        b.mat(PAINT);b.bevel(0x99a19a,-2,1,-3.97,1.083,2.035,1.099,.098);
        for(int j=0;j<2;j++){
            b.bevel(0xe4ddba,-2,j==1?1.711:.719,-3.409,1.063,j==1?.575:1.358,.179,.064);
            b.mat(STEEL);b.box(GRAY,-2.36,j==1?1.718:1.108,-3.303,.086,.315,.044);
            b.box(TIN,-2.375,j==1?1.718:1.108,-3.276,.028,.249,.031);b.mat(PAINT);
        }
        b.plate(192,112,64,16,-2,1.74,-3.314,.46,.119);
        b.save().at(-1.92,1.069,-3.308).z(-7);
        b.plate(64,176,60,48,0,0,.002,.451,.387);
        b.circle(RED,.113,.191,.011,.036,.023,8);b.back();
        b.mat(WOOD);
        b.box(0x4d3025,-3.575,.61,-3.923,1.876,.237,1.012);
        for(int i=0;i<5;i++)b.bevel(i%2==0?DRY:0x8a5839,-3.517,.738,-4.40+.222*i,1.991,.103,.219,.01);
        b.mat(CLOTH);b.box(0xb1513d,-3.846,.798,-3.973,.698,.018,1.028);
        for(int i=0;i<5;i++)b.box(0xb65233,-3.846,.802,-4.39+i*.221,.701,.016,.081);
        b.mat(STEEL);b.disk(CREAM,-3.748,.827,-3.924,.248,.041,12);
        b.disk(0xb9c2c3,-3.748,.847,-3.924,.192,.01,12);
        for(int i=0;i<3;i++){
            b.save().at(-3.74+.061*(i-1),.873+.03*i,-3.925).y(i*25);
            b.bevel(0xbe7938,0,0,0,.217,.048,.155,.037);b.box(0xdfb66f,0,.021,0,.179,.012,.109);b.back();
        }
        mug(b,-3.24,.806,-3.661,GREEN);mug(b,-4.225,.798,-3.602,RED);
        b.save().at(-3.229,1.042,-4.241).y(16).x(-11);
        b.mat(WOOD);b.box(0x3e241e,0,0,0,.585,.472,.059);
        b.box(SAND,0,0,.033,.541,.426,.016);
        b.mat(CLOTH);b.plate(0,176,64,48,0,0,.05,.513,.393);b.back();
        b.mat(PAINT);b.disk(GREEN,-4.23,1.177,-4.27,.124,.74,12);
        b.disk(COAL,-4.23,1.553,-4.27,.114,.064,10);
        b.disk(TIN,-4.23,1.346,-4.27,.132,.076,12);
    });
    static final Metal DETAILS=cast(b->{
        b.mat(PAINT);b.plate(128,0,96,26,0,.655,.622,.806,.227);
        b.plate(128,26,64,18,-.854,.658,.571,.493,.152);
        for(int sign:new int[]{-1,1}){
            b.save().at(sign*1.52,.679,0).y(sign*90);
            b.box(WOODEN,0,0,0,.969,.55,.062);
            b.plate(128,0,96,26,0,.032,.039,.717,.209);b.back();
        }
        // Gate wheel pull, papers held by two clips. Deliberately separate from the functional press.
        b.mat(STEEL);b.box(CHAIN,-.724,1.069,.004,.081,.013,.039);
        b.box(TIN,-.723,1.079,.015,.072,.007,.01);
        b.mat(WOOD);b.bevel(0x844729,-.751,1.074,-.241,.197,.052,.109,.02);
        b.disk(0x4d2e25,-.751,1.166,-.241,.043,.144,10);
        b.disk(0x794731,-.751,1.247,-.241,.064,.039,10);
        // Steel workbench feet, rivets, numbered tags. Vanilla contact faces remain accessible.
        b.save().at(-5,0,0).mat(STEEL);
        for(int i:new int[]{-1,1}){
            b.box(GRAY,1.46*i,.768,-.454,.088,1.697,.102);
            b.box(0x612720,1.961*i,.921,.535,.844,.104,.081);
        }
        b.box(GRAY,0,1.602,-.47,3.019,.126,.108);
        b.box(0xb3552e,0,1.336,-.502,2.818,.391,.089);
        for(int i=0;i<3;i++){
            double x=i-1;
            b.box(COAL,x,1.433,-.362,.936,.322,.1);
            b.mat(LAMP);b.plate(i==1?192:128,i==2?62:44,64,18,x,1.433,-.304,.891,.256);
            b.box(0xffdb9e,x,1.256,-.362,.652,.023,.1);
            b.mat(STEEL);
            for(int j=0;j<4;j++)b.box(j%2==0?GRAY:SAND,x-.367+.24*j,.015,.393,.21,.023,.109);
        }
        b.back();
    });
    static void draw(Paint p,Lead a,double t,double dist){
        p.lamp(0,3.1,5,7);p.add(ARCH);
        if(dist>32)return;
        p.lamp(-3,1.6,-3,8);p.add(FAMILY);
        p.push().at(BenchBreak.chair(a.chair)).y(BenchBreak.yaw(a.chair)).add(CHAIRS).pop();
        p.push().at(-4.193,0,-2.873).y(-19).add(CHAIRS).pop();
        p.lamp(-6,2.,-3,7);p.add(CAGE);
        p.lamp(-1,1.8,-1,10);p.add(DETAILS);
    }
    static final Metal STEP=cast(b->{
        b.mat(DUST);b.disk(0x51101013,0,.006,0,.352,.003,12);
        b.disk(0x510f1113,0,.01,0,.223,.002,12);
    });
}
