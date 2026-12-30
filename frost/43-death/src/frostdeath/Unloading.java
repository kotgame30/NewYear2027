package frostdeath;

import static frostdeath.Metal.*;
import static frostdeath.ShopView.Paint;
import static java.lang.Math.*;

/** The cabinet is mounted on the existing two wall posts. No new block entities, inventory,
 * or saved construction. Only one's own order animates the sample box and service tool. */
final class Unloading {
    private Unloading(){}
    private static final int SHADE=0x1b2529,BLUE=0x31535a,TEAL=0x2d8079,STEELBLUE=0x536469,
        TIN=0xb3b6a4,BONE=0xffecc0,YELLOW=0xf5a83b,WOOD=0xa46332,RED=0xa33f29;
    private static final int[] LABEL={0x267d79,0xbc4b2b,0x765490};
    private static final Metal CASE=cast(b->{
        b.mat(PAINT);
        b.bevel(SHADE,0,.044,.035,1.987,2.025,.081,.055);
        b.box(0x12191c,0,.021,.088,1.892,1.968,.042);
        for(int i=-1;i<=1;i++){
            b.bevel(BLUE,.944*i,.03,.146,.091,1.958,.173,.016);
            b.bevel(BLUE,0,.058+.942*i,.141,1.97,.086,.173,.014);
            b.mat(STEEL);
            for(int j:new int[]{-1,1})b.circle(TIN,.944*i,.042+.912*j,.234,.019,.016,8);
            b.mat(PAINT);
        }
        // Raised header, two gooseneck lamps and dashed hazard paint on the lip.
        b.box(0xa96524,0,1.127,.084,1.95,.148,.119);
        for(int i=-8;i<=8;i++){
            b.save().at(i*.108,1.128,.151).z(-22);
            b.box(SHADE,0,0,0,.051,.137,.018);b.back();
        }
        for(int i:new int[]{-1,1}){
            b.mat(STEEL);
            b.bar(0x4e5651,.48*i,1.215,.041,.48*i,1.384,.372,.062,.047);
            b.mat(PAINT);b.bevel(0x344946,.48*i,1.386,.384,.372,.088,.217,.022);
            b.mat(LAMP);b.box(0xffcd76,.48*i,1.324,.383,.298,.047,.162);
        }
        for(int i=0;i<3;i++){
            double x=i==0?-.47:.47,y=i<2?.53:-.422;
            b.save().at(x,y,0);
            b.mat(STEEL);b.box(STEELBLUE,0,0,.097,.832,.823,.019);
            for(int n:new int[]{-1,1}){
                b.box(0x879a93,.366*n,0,.167,.056,.812,.152);
                b.box(SHADE,.366*n,0,.248,.041,.79,.023);
                b.box(TIN,.257*n,.358,.191,.116,.041,.1);
            }
            b.box(0x875b2a,0,-.374,.199,.723,.062,.163);
            b.box(0x2b3938,0,-.342,.256,.324,.018,.036);
            b.back();
        }
        // Incoming feed at lower left. Side rails turn into gussets, rollers are separate tubes.
        b.save().at(-.47,-.42,0);
        b.mat(PAINT);b.box(0x323331,0,-.044,.116,.812,.716,.03);
        for(int n:new int[]{-1,1}){
            b.bar(BLUE,.36*n,-.564,.117,.36*n,-.35,.512,.082,.062);
            b.box(0x925432,.36*n,-.314,.331,.074,.134,.512);
            b.box(YELLOW,.36*n,-.25,.331,.076,.022,.527);
        }
        for(int i=0;i<5;i++){
            b.save().at(0,-.306,.154+.087*i).z(90).mat(STEEL);
            b.disk(i%2==0?0xa9aea5:0x848d8a,0,0,0,.039,.672,8);b.back();
        }
        b.back();
    });
    private static void symbol(Forge b,int tag){
        b.mat(PAINT);b.bevel(LABEL[tag],0,0,0,.375,.265,.022,.022);
        b.mat(LAMP);
        if(tag==0){
            b.circle(BONE,0,0,.018,.092,.012,16);
            b.circle(LABEL[tag],0,0,.027,.049,.008,12);
        }else if(tag==1){
            b.bar(BONE,-.105,-.077,.02,.0,.096,.02,.039,.015);
            b.bar(BONE,.105,-.077,.02,.0,.096,.02,.039,.015);
            b.box(BONE,0,-.077,.02,.212,.037,.016);
        }else{
            for(int i:new int[]{-1,1})b.box(BONE,i*.051,0,.02,.052,.171,.016);
        }
    }
    private static final Metal[] SHUTTER=new Metal[3],BOX=new Metal[3];
    static{
        for(int i=0;i<3;i++){
            final int q=i;
            SHUTTER[i]=cast(b->{
                b.mat(PAINT);b.box(0x3e565c,0,0,0,.65,.66,.041);
                for(int r=-3;r<=3;r++){
                    b.box(r%2==0?0x405e60:0x4c6769,0,r*.092,.025,.648,.083,.027);
                    b.box(0x718889,0,r*.092+.029,.042,.628,.011,.011);
                }
                b.mat(STEEL);b.box(SHADE,0,.026,.057,.418,.289,.039);
                b.save().at(0,.026,.086);symbol(b,q);b.back();
                b.mat(STEEL);
                for(int n:new int[]{-1,1})b.box(TIN,.111*n,-.219,.076,.023,.032,.066);
                b.box(0xd0c493,0,-.218,.111,.252,.035,.03);
            });
            BOX[i]=cast(b->{
                b.mat(MATTE);b.bevel(0x734728,0,0,0,.527,.418,.358,.018);
                for(int r=-1;r<=1;r++){
                    b.box(r==0?0xb07742:WOOD,0,r*.124,.18,.53,.115,.014);
                    b.box(0xbc8546,0,r*.124+.046,.19,.524,.014,.008);
                }
                for(int j:new int[]{-1,1}){
                    b.box(0xcd8c4b,.224*j,0,.195,.057,.413,.023);
                    b.box(0xce9553,0,.19*j,.192,.527,.039,.026);
                    b.mat(STEEL);b.box(0x434b47,.184*j,0,.002,.03,.435,.387);
                    for(int k:new int[]{-1,1})b.circle(TIN,.224*j,.151*k,.211,.011,.009,6);
                }
                b.save().at(0,0,.213).scale(.82,.83,1);symbol(b,q);b.back();
            });
        }
    }
    private static final Metal PICK=cast(b->{
        b.mat(LAMP);b.box(0xffbb39,0,0,0,.268,.046,.039);
        b.save().at(0,-.063,0).z(45);b.box(0xffe98a,0,0,0,.097,.097,.039);b.back();
    });
    private static final Metal SOCKET=cast(b->{
        b.mat(STEEL);b.circle(0x777e81,0,0,.065,.037,.17,8);
        b.circle(0xd6dedc,0,0,.139,.043,.037,8);
        b.bar(TIN,0,0,.161,0,.266,.161,.029,.026);
        b.mat(RUBBER);b.box(0xd77a27,0,.238,.16,.054,.143,.05);
    });
    static void draw(Paint p,Wire.Cycle order,double t,double progress,boolean running){
        int kind=order==null?-1:order.tool();
        int mark=order==null?0:Math.clamp(order.jig(),0,2);
        double wave=sin(t*.12);
        if(p.near(-7.49,1,3.5,17)){
            p.lamp(-7.15,1.93,3.48,10);
            p.push().at(-7.497,.983,3.5).y(90).add(CASE);
            boolean dock=kind>=3&&kind<7;
            for(int i=0;i<3;i++){
                double x=i==0?-.47:.47,y=i<2?.53:-.422;
                boolean target=kind==4+i;
                double open=target&&running?Blocking.hold(.01,.26,.7,.98,progress):0;
                p.push().at(x,y+.315*open,.154).scale(1,1-.94*open,1).add(SHUTTER[i]).pop();
                if(target&&running&&progress<.72){
                    double slide=Blocking.ease(.01,.34,progress);
                    double through=Blocking.ease(.35,.71,progress);
                    p.push().at(-.47+(x+.47)*slide,-.269+(y+.199)*slide,.613-.682*through)
                        .scale(.79,.81,.82).add(BOX[mark]).pop();
                }
            }
            if(kind<=3||!dock||!running){
                double lift=kind==3&&running?progress:dock&&kind!=3?1:0;
                p.push().at(-.47,-.47+lift*.201,.343+lift*.27).y(3+lift*9).add(BOX[mark]).pop();
            }
            if(kind==3&&!running)p.push().at(-.47,-.087+.021*wave,.397).add(PICK).pop();
            p.pop();
        }
        if(kind>=JobPlan.WHEEL){
            var v=new JobPlan(kind,mark,false);
            p.push().at(v.wheel()).y(Blocking.CAR_YAW+90*v.side());
            if(!running)p.push().at(0,.528+.04*wave,.093).add(PICK).pop();
            else p.push().at(.054,.058,.025).z(78*sin(6*PI*progress)).add(SOCKET).pop();
            p.pop();
        }
        p.lamp(-5,1.12,-.1,10);
    }
}
