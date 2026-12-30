package frostdeath;

import static frostdeath.Metal.*;
import static frostdeath.ShopSet.*;
import static frostdeath.ShopView.Paint;
import static java.lang.Math.*;

/** Fixtures along the two walls of the authored workshop. The car aisle
 * and the right-hand door's full swept envelope are intentionally clear. */
final class ToolWall {
    private ToolWall(){}
    private static final int CARBON=0x263031,STEELBLUE=0x445861,BAKELITE=0x322c27,
        OX=0xb3432a,OXDARK=0x6a2a1f,FRAME=0x3c3934,ZINC=0xc7c8b7,GREEN=0x29625c;
    private static void span(Forge b,int c,double x,double y,double z,double r,double d,int n,int from,int end){
        for(int j=from;j<end;j++){
            double a=PI*j*2/n,g=PI*(j+1)*2/n;
            b.bar(c,x+r*cos(a),y+r*sin(a),z,x+r*cos(g),y+r*sin(g),z,d,d);
        }
    }
    private static void hook(Forge b,double x,double y,double z){
        b.mat(STEEL);b.circle(0x676056,x,y,z,.015,.118,8);
        b.circle(0xc9ae71,x,y,z+.065,.023,.013,8);
    }
    private static void spanner(Forge b,double x,double size,boolean dark){
        b.mat(STEEL).save().at(x,2.447,-4.144);
        int color=dark?0x929e9f:0xc9c7b5;
        double r=.034+.036*size;
        span(b,color,0,0,0,r,.020,8,0,8);
        b.bar(color,0,-r,0,0,-size+.042,0,.033+.028*size,.021);
        b.box(0x606a6f,0,-size*.49,.011,.014,size*.61,.006);
        b.save().at(0,-size,0).z(-12);
        for(int i:new int[]{-1,1}){
            b.bar(color,0,.058,0,.9*r*i,.027,0,.032,.024);
            b.bar(color,.9*r*i,.027,0,.88*r*i,-r*.68,0,.024,.024);
        }
        b.back().back();
        hook(b,x,2.452+r*.44,-4.164);
    }
    private static void tin(Forge b,double x,double y,double z,int style,double size){
        b.save().at(x,y,z).scale(size,size,size).mat(PAINT);
        int color=switch(style){case 0->OX;case 1->0x3b565f;case 2->GREEN;default->0x9f793e;};
        b.bevel(color,0,.166,0,.302,.328,.185,.021);
        b.mat(STEEL);b.bevel(CHAIN,0,.027,0,.308,.038,.193,.018);
        b.bevel(TIN,0,.317,0,.31,.033,.195,.024);
        b.disk(BAKELITE,-.079,.346,0,.035,.038,10);
        b.mat(PAINT);b.box(color,.061,.356,0,.135,.024,.056);
        for(int j:new int[]{-1,1})b.box(color,.062+j*.057,.344,0,.019,.023,.054);
        b.mat(MATTE);b.plate(416+(style%2)*48,256+(style/2)*40,48,40,0,.172,.094,.222,.185);
        b.back();
    }
    // Fixtures that read from the doorway. Nothing in the cabinet can be looted.
    static final Metal REAR=cast(b->{
        b.mat(WOOD);b.box(0x5e4937,6.049,2.054,-4.309,2.814,1.495,.129);
        b.mat(MATTE);b.plate(256,256,160,80,6.049,2.054,-4.24,2.711,1.356);
        b.mat(STEEL);
        for(int i:new int[]{-1,1}){
            b.box(FRAME,6.045+i*1.398,1.965,-4.279,.085,1.988,.197);
            b.box(0x696052,6.046,2.055+i*.711,-4.224,2.818,.068,.084);
        }
        // Task light with a formed reflector, brackets and opal tube.
        b.mat(PAINT);
        b.bevel(GREEN,5.984,2.922,-4.045,2.866,.163,.526,.072);
        b.bar(GREEN,4.76,2.885,-4.106,4.719,2.695,-4.311,.073,.072);
        b.bar(GREEN,7.193,2.885,-4.105,7.193,2.694,-4.322,.064,.071);
        b.mat(LAMP);b.box(0xffe6a3,5.948,2.846,-4.021,2.375,.057,.161);
        b.box(0xfff5dc,5.948,2.829,-3.884,2.387,.077,.054);
        b.mat(WOOD);b.box(0x996039,6.033,1.066,-3.912,2.914,.114,.937);
        b.bar(0xc6975b,4.597,1.080,-3.417,7.499,1.080,-3.417,.072,.062);
        // The extra leg is under the unsupported end, not a second cabinet.
        b.mat(STEEL);b.box(FRAME,4.704,.511,-3.575,.086,1.022,.113);
        b.bar(CHAIN,4.720,.231,-3.579,5.597,.977,-3.596,.058,.049);
        b.mat(PAINT);
        b.box(0x751f17,6.55,.523,-2.962,1.604,1.034,1.051);
        b.bevel(CARBON,6.548,1.056,-2.902,1.708,.090,1.128,.048);
        b.box(0x7f8882,6.553,1.104,-2.881,1.600,.039,.989);
        b.mat(RUBBER);b.box(0x302b25,6.616,1.128,-2.867,1.33,.017,.698);
        for(int i=0;i<5;i++){
            double y=.172+.186*i;
            b.mat(PAINT);b.bevel(i==3?0xaa3120:0xc13e28,6.55,y,-2.418,1.55,.165,.072,.021);
            b.box(0x742419,6.51,y+.02,-2.379,.971,.037,.018);
            b.mat(STEEL);b.box(ZINC,6.51,y+.034,-2.371,.983,.024,.025);
            b.plate(224+i%4*32,352+i/4*24,32,24,7.198,y,-2.379,.115,.084);
        }
        b.mat(STEEL);b.box(0x443329,6.56,.045,-2.387,1.584,.089,.083);
        // On the right wall, a shallow cabinet set above the swing of the door.
        b.save().at(7.385,1.938,-1.05).y(-90);
        b.mat(PAINT);b.bevel(OXDARK,0,0,0,1.421,.786,.222,.033);
        for(int i:new int[]{-1,1}){
            b.bevel(i>0?0xc14629:0xae3421,i*.344,0,.115,.677,.746,.058,.018);
            b.box(CHAIN,.093*i,-.063,.149,.052,.248,.021);
            b.mat(STEEL);b.box(ZINC,.091*i,-.059,.172,.019,.224,.029);
            b.mat(PAINT);
            for(int j=0;j<5;j++)b.box(OXDARK,.385*i,.209-.03*j,.147,.366,.016,.009);
        }
        b.mat(MATTE);b.plate(448,352,64,32,.39,-.14,.15,.348,.168);b.back();
        b.mat(PAINT);b.box(OXDARK,7.451,.418,-1.057,.122,.703,.156);
        b.mat(RUBBER);b.bar(CARBON,7.399,.595,-1.034,7.402,1.615,-1.034,.029,.03);
    });
    private static final Metal RACK=cast(b->{
        for(int j=0;j<7;j++)spanner(b,4.872+j*.145,.298+j*.053,j%3==1);
        for(int j=0;j<2;j++){
            double x=6.063+j*.216;
            hook(b,x,2.346,-4.193);
            b.mat(STEEL);
            for(int i:new int[]{-1,1}){
                b.bar(TIN,x+i*.064,2.516,-4.14,x-i*.072,2.092,-4.14,.024,.022);
                b.bar(j==0?OX:0xe9a437,x-i*.072,2.092,-4.14,x-i*.022,2.278,-4.14,.045,.045);
            }
            b.circle(0x524637,x,2.322,-4.137,.034,.064,8);
            b.circle(TIN,x,2.322,-4.101,.012,.014,8);
        }
        for(int j=0;j<5;j++){
            double x=6.584+j*.137;
            b.mat(STEEL);b.bar(ZINC,x,2.246,-4.149,x,1.972+.029*j,-4.149,.024,.022);
            b.mat(RUBBER);b.bevel(j%2==0?0x27635b:OX,x,2.411,-4.149,.079,.322,.082,.024);
            b.box(0x1d201f,x,2.456,-4.10,.026,.148,.012);
            b.mat(STEEL);b.disk(ZINC,x,2.298,-4.148,.051,.035,10);
        }
        b.mat(WOOD);b.box(0xbc8954,6.851,2.265,-4.13,.844,.062,.141);
        b.box(0x835032,5.711,1.534,-4.072,2.015,.08,.381);
        for(int i=0;i<6;i++)tin(b,4.919+i*.317,1.578,-4.04,i%4,.695+.062*(i%3));
        b.mat(PAINT);
        b.box(0x894435,6.623,1.709,-4.065,.205,.26,.235);
        b.mat(CLOTH);b.plate(464,296,48,40,6.623,1.722,-3.943,.173,.144);
        // Tray lip, socket sizes, partly disassembled ignition and oily rag.
        b.mat(STEEL);
        for(int j=0;j<2;j++){
            b.box(0x636459,6.546,1.164,-3.132+j*.309,1.284,.073,.025);
            b.box(0x636459,5.904+j*1.286,1.164,-2.975,.024,.073,.333);
        }
        for(int j=0;j<7;j++){
            double x=6.024+.139*j,r=.036+.005*j;
            b.mat(STEEL);b.disk(j==5?0x875a46:0xaeb6ad,x,1.195,-2.976,r,.114,8);
            b.disk(CARBON,x,1.254,-2.976,r*.7,.009,6);
            b.disk(ZINC,x,1.212,-2.976,r+.003,.013,8);
        }
        b.save().at(6.898,1.144,-2.591).y(-9);
        b.mat(CLOTH);b.bevel(0x923521,0,0,0,.486,.042,.239,.027);
        b.save().at(0,.023,0).x(-90);b.plate(352,384,160,32,0,0,0,.453,.218);b.back();
        b.save().at(.147,.017,0).z(-14);
        b.bevel(OX,0,.019,0,.146,.039,.184,.023);b.back();
        b.back();
        b.save().at(6.34,1.174,-2.58).y(14);b.mat(STEEL);b.bar(ZINC,-.168,0,0,.162,0,0,.022,.035);
        b.disk(TIN,-.169,0,0,.043,.024,10);b.disk(CARBON,-.169,.012,0,.026,.006,8);
        for(int i:new int[]{-1,1})b.bar(TIN,.147,0,0,.206,0,.042*i,.022,.028);b.back();
    });
    private static final Metal REEL=cast(b->{
        b.save().at(7.375,1.975,1.394).y(-90);
        b.mat(PAINT);b.box(FRAME,0,0,-.021,.18,.826,.197);
        b.bar(0x5d686b,0,.389,-.031,1.546,.382,-.031,.057,.074);
        b.bar(0x5d686b,0,-.397,-.031,1.549,-.389,-.031,.057,.074);
        b.circle(0x8e2918,0,0,.055,.344,.043,20);
        b.mat(RUBBER);b.circle(0x1d2121,0,0,.165,.266,.174,20);
        b.mat(PAINT);b.circle(0xb3341e,0,0,.256,.334,.042,20);
        b.circle(0x813622,0,0,.284,.227,.029,16);
        b.mat(STEEL);b.circle(0xc29d53,0,0,.311,.082,.046,10);
        b.circle(CHAIN,0,0,.328,.052,.061,8);
        for(int i=0;i<6;i++){
            b.save().z(i*60);b.box(0xd24928,0,.171,.312,.045,.211,.024);
            b.circle(TIN,0,.291,.302,.015,.035,6);b.back();
        }
        // A loop hung off its bracket, with a quick-release coupler and tyre gun.
        b.mat(STEEL);b.box(FRAME,-.689,.266,-.02,.198,.111,.169);
        b.bar(TIN,-.685,.245,.031,-.685,.236,.241,.045,.045);
        b.bar(TIN,-.685,.211,.242,-.685,.294,.242,.043,.045);
        b.mat(RUBBER);span(b,0x243636,-.685,.003,.138,.250,.038,20,-7,13);
        span(b,0x24292a,-.685,.026,.186,.267,.032,20,-7,13);
        b.bar(0x24292a,-.236,.051,.172,-.493,.158,.152,.036,.034);
        b.bar(0x29302d,-.831,-.187,.139,-.853,-.641,.156,.037,.034);
        b.mat(STEEL);b.disk(SAND,-.853,-.665,.156,.028,.096,8);
        b.bar(TIN,-.853,-.709,.156,-.831,-.824,.158,.029,.026);
        b.bar(0x923621,-.831,-.824,.158,-.759,-.963,.155,.07,.07);
        b.bar(TIN,-.855,-.831,.157,-1.035,-.813,.155,.037,.034);
        b.bar(CARBON,-1.011,-.812,.155,-1.124,-.855,.155,.023,.02);
        b.circle(ZINC,-.812,-.854,.148,.061,.123,16);
        b.mat(MATTE);b.plate(256+32*3,0,32,32,-.812,-.854,.212,.11,.11);
        b.bar(OX,-.813,-.852,.216,-.84,-.832,.216,.007,.006);
        b.back();
        // Shallow racks sit entirely on the wall-facing side of the open car door.
        b.save().at(7.427,0,3.951).y(-90);
        for(double y:new double[]{.242,.761,1.406,2.067,2.666}){
            b.mat(WOOD);b.box(0x92633c,0,y,.172,1.805,.091,.463);
            b.bar(0x57362a,-.902,y+.018,.406,.902,y+.018,.406,.046,.048);
            for(double x:new double[]{-.808,.808}){
                b.mat(STEEL);b.bar(CHAIN,x,y-.029,.34,x,y-.225,.057,.045,.037);
            }
        }
        for(int i:new int[]{-1,1})b.box(0x3f4544,.815*i,1.38,.05,.077,2.664,.089);
        for(int j=0;j<4;j++)tin(b,-.617+j*.419,.81,.213,j,j%2==0?1.31:1.04);
        for(int j=0;j<3;j++){
            b.mat(WOOD);b.bevel(j==0?0xaf8e60:0xa27d47,-.6+j*.563,1.634,.198,.536,.346,.379,.014);
            b.box(0x805739,-.6+j*.56,1.706,.394,.509,.105,.017);
            b.mat(MATTE);b.plate(464,296,48,40,-.621+j*.559,1.632,.408,.18,.146);
        }
        b.mat(RUBBER);
        for(int i:new int[]{-1,1}){
            b.box(0x282e2e,.412*i,.46,.195,.568,.348,.347);
            b.mat(PAINT);b.box(0x4a4b41,.412*i,.622,.195,.583,.052,.353);
            b.plate(384,202,64,22,.427*i,.465,.372,.348,.127);
            b.disk(OX,.412*i+.162,.665,.262,.034,.052,8);
            b.disk(TIN,.412*i-.162,.665,.262,.034,.052,8);
            b.bevel(i==1?0x374852:0x9e4424,.423*i,2.255,.18,.727,.275,.326,.032);
            b.bar(TIN,.414*i-.127,2.41,.18,.414*i+.127,2.41,.18,.063,.029);
            b.box(SAND,.414*i,2.283,.35,.09,.078,.031);
        }
        b.back();
    });
    private static final Metal FLOOR=cast(b->{
        // Stains are alpha-clipped, flush with the cold concrete. Avoid the approach lane.
        b.mat(DUST);
        for(int j=0;j<2;j++){
            b.save().at(4.46,.004+j*.0006,.28).y(-10.5).at((j==0?.811:-.811),0,0);
            for(int i=0;i<5;i++){
                double z=.628+.918*i;
                if(z+.45>5.04)break;
                b.save().at(0,0,z).x(-90);
                b.plate(128,352,32,64,0,0,0,.270,.875);b.back();
            }
            b.back();
        }
        for(int j=0;j<3;j++){
            b.save().at(j==0?3.899:j==1?6.335:5.79,.006+.0003*j,j==0?2.395:j==1?-1.893:2.398)
                .y(-24+79*j).x(-90);
            b.plate(0,352,128,64,0,0,0,j==0?1.434:.610,j==0?.707:.301);b.back();
        }
        for(int j=0;j<6;j++){
            b.save().at(5.054+j*.451,.007,-2.208).y(38);
            b.box(0xb69b54,0,0,0,.109,.002,.232);
            b.back();
        }
    });
    private static final Metal TABLE=cast(b->{
        // A used bench vice and the parts pad in the light under the drawing.
        b.mat(STEEL);b.box(CARBON,1.518,1.004,-3.913,2.102,.067,1.178);
        b.mat(WOOD);b.box(0xa87248,1.518,1.064,-3.913,2.065,.083,1.171);
        b.mat(CLOTH);b.save().at(1.38,1.11,-3.788).y(-13).x(-90);
        b.plate(160,352,64,64,0,0,0,.557,.557);
        b.back();
        b.mat(PAINT);b.disk(GREEN,2.158,1.146,-3.606,.166,.081,12);
        b.bevel(0x214846,2.148,1.235,-3.617,.219,.164,.398,.033);
        for(int i:new int[]{-1,1}){
            b.box(GREEN,2.148,1.328,-3.62+i*.102,.252,.173,.1);
            b.mat(STEEL);b.box(ZINC,2.153,1.387,-3.62+i*.045,.241,.077,.029);
            b.mat(PAINT);
        }
        b.mat(STEEL);b.circle(TIN,2.142,1.233,-3.392,.057,.156,12);
        b.circle(CARBON,2.142,1.233,-3.309,.031,.039,10);
        b.bar(ZINC,2.032,1.102,-3.303,2.246,1.364,-3.303,.02,.02);
        b.disk(ZINC,2.031,1.103,-3.303,.026,.042,8);
        b.disk(ZINC,2.251,1.365,-3.303,.025,.039,8);
        b.mat(STEEL);b.save().at(.892,1.122,-3.702).y(8);
        b.bevel(0x505c5b,0,0,0,.468,.025,.355,.046);
        for(int i:new int[]{-1,1}){
            b.box(TIN,0,.039,.159*i,.428,.059,.032);
            b.box(TIN,.213*i,.037,0,.018,.060,.297);
        }
        for(int j=0;j<4;j++){
            b.disk(ZINC,-.112+j*.052,.023,(j%2-.5)*.123,.041,.018,6);
            b.disk(CARBON,-.112+j*.052,.033,(j%2-.5)*.123,.02,.007,6);
        }
        b.bar(SAND,-.176,.062,-.069,.117,.045,-.091,.033,.031);
        b.back();
        for(int i=0;i<3;i++)tin(b,.759+i*.286,1.107,-4.308,i,.727);
        // Top light and four old thumbtacks.
        b.mat(STEEL);b.bar(FRAME,.636,2.598,-4.171,2.511,2.598,-4.171,.073,.198);
        b.mat(LAMP);b.box(0xffe6aa,1.572,2.554,-4.149,1.607,.034,.073);
        for(int i:new int[]{-1,1})for(int j:new int[]{-1,1}){
            b.mat(STEEL);b.circle(SAND,1.562+i*.821,2.031+j*.388,-4.288,.018,.024,8);
        }
    });
    static void draw(Paint p,double d){
        if(d>35)return;
        p.lamp(6.4,1.8,-3.38,9);p.add(REAR);
        if(p.near(6.12,1.67,-3.181,13))p.add(RACK);
        if(p.near(1.558,1.44,-3.49,14)){
            p.lamp(1.58,2.3,-3.55,9);p.add(TABLE);
        }
        p.lamp(6.97,1.83,1.24,7);
        if(d<22)p.add(REEL);
        if(d<27)p.add(FLOOR);
    }
}
