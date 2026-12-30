package frostdeath;

import static frostdeath.BlackCar.*;
import static frostdeath.Metal.*;
import static frostdeath.ShopView.Paint;
import static java.lang.Math.*;

/** Late wide surround, recessed lamps, twin dark red rear panels. Mirrors and
 * the raised intake are bolt-ons, outside the body dimensions in the side elevation. */
final class Coachwork {
    private Coachwork(){}
    static final Metal NOSE=cast(b->{
        b.mat(PAINT).bevel(0x1e252e,0,.534,2.441,1.836,.428,.216,.073);
        b.mat(RUBBER).bevel(0x11151b,0,.688,2.530,1.864,.337,.091,.058);
        b.mat(MATTE).box(0x040608,0,.677,2.571,1.813,.268,.031);
        b.plate(256,64,152,30,0,.676,2.588,.981,.250);
        // Diagonal corners belong to the rim and do not protrude over the headlamps.
        b.mat(POLISH);
        for(int s:new int[]{-1,1}){
            b.save().at(.936*s,.682,2.58).z(-4*s);
            b.bevel(ALU,0,0,0,.045,.268,.082,.014);
            b.box(BRIGHT,0,.049,.043,.018,.130,.008);b.back();
            b.bar(0xa6b7c1,.864*s,.843,2.619,.939*s,.788,2.619,.032,.019);
            b.bar(CHROME,.885*s,.509,2.626,.933*s,.566,2.617,.034,.033);
            b.box(0x80919a,.44*s,.839,2.574,.889,.041,.108);
            b.bar(BRIGHT,0,.841,2.62,s*.879,.844,2.62,.023,.018);
            b.bar(0x4c5a68,0,.814,2.613,s*.863,.815,2.613,.012,.034);
            b.bar(0x596573,0,.537,2.603,s*.893,.537,2.603,.018,.028);
            for(double x:new double[]{.585,.798}){
                b.mat(RUBBER);b.circle(0x080c10,s*x,.679,2.586,.110,.057,16);
                b.mat(POLISH);b.circle(0x7d8d95,s*x,.679,2.606,.096,.03,16);
                b.circle(0xcfd9d8,s*x,.679,2.612,.090,.026,16);
                b.mat(SHINE);b.plate(256,32,32,32,s*x,.679,2.627,.166,.166);
                b.box(0xf9fdfa,s*x-.018,.746,2.629,.056,.005,.002);
            }
            b.mat(PAINT);b.box(0x13181f,.46*s,.387,2.532,.862,.147,.115);
            b.mat(POLISH);b.circle(0x3c3934,.644*s,.385,2.576,.068,.059,12);
            b.circle(0x9f4f1f,.644*s,.385,2.604,.054,.018,12);
            b.circle(0xea9735,.644*s,.393,2.616,.029,.006,10);
            b.box(0xc7d6d7,s*.25,.414,2.609,.024,.131,.026);
            b.box(0x161b22,s*.25,.414,2.628,.016,.100,.019);
            b.circle(0x384554,s*.818,.494,2.636,.010,.008,6);
        }
        b.mat(POLISH);b.bevel(0x74818d,0,.491,2.560,1.913,.091,.170,.054);
        b.bevel(CHROME,0,.517,2.587,1.890,.027,.12,.028);
        b.box(0x4f5c64,0,.459,2.644,1.817,.015,.006);
        b.box(BRIGHT,0,.512,2.643,1.709,.007,.006);
        b.mat(MATTE);b.box(GRILL,0,.354,2.578,.579,.097,.033);
        b.plate(416,64,80,29,0,.363,2.597,.387,.063);
        // A small enamel badge seated inside the grille.
        b.plate(457,0,55,17,-.318,.686,2.593,.158,.051);
    });
    static final Metal REAR_FACE=cast(b->{
        b.mat(PAINT);b.bevel(CAR,0,.631,-2.496,1.877,.371,.142,.037);
        b.mat(RUBBER);b.bevel(0x0b0f16,0,.683,-2.543,1.799,.241,.077,.034);
        b.mat(POLISH);
        b.bevel(0x96a6b0,0,.476,-2.512,1.916,.090,.209,.045);
        b.box(CHROME,0,.501,-2.617,1.825,.027,.02);
        b.bar(0x626e74,-.899,.449,-2.616,.899,.449,-2.616,.019,.012);
        for(int i:new int[]{-1,1}){
            b.mat(POLISH);
            b.circle(0x3e4951,.662*i,.479,-2.620,.009,.011,6);
            b.bar(BRIGHT,.213*i,.557,-2.601,.837*i,.558,-2.601,.012,.015);
            b.bar(ALU,.174*i,.681,-2.600,.203*i,.556,-2.600,.012,.013);
            b.box(0x59646c,i*.848,.639,-2.59,.013,.162,.017);
            b.mat(MATTE);b.bevel(0x541117,.516*i,.64,-2.584,.645,.143,.035,.017);
            b.save().y(180);b.plate(320,32,96,16,.516*i,.640,2.605,.617,.119);b.back();
            b.mat(POLISH);b.circle(0xaac0c9,.57*i,.256,-2.474,.075,.195,16);
            b.circle(0x0e1214,.57*i,.256,-2.575,.062,.017,16);
            b.circle(0x927c53,.321*i,.341,-2.496,.053,.141,12);
            b.circle(0xe4c985,.321*i,.341,-2.573,.043,.017,12);
        }
        b.mat(POLISH);b.circle(0x929996,0,.697,-2.586,.019,.012,10);
        b.mat(MATTE);b.box(DARK,0,.407,-2.591,.431,.184,.076);
        b.save().y(180);b.plate(384,0,72,26,0,.407,2.634,.373,.135);
        b.plate(456,19,56,11,0,.604,2.59,.177,.034);b.back();
    });
    static final Metal LIT=cast(b->{
        b.mat(LAMP);
        for(int i:new int[]{-1,1}){
            for(double f:new double[]{.585,.798})b.plate(288,32,32,32,f*i,.679,2.632,.166,.166);
            b.circle(0xffcc79,.644*i,.385,2.619,.045,.013,12);
            b.save().y(180);b.plate(320,48,96,16,.516*i,.640,2.608,.617,.119);b.back();
            b.box(0xf19c39,i*.974,.549,2.289,.007,.028,.131);
        }
    });
    static final Metal GLOW=cast(b->{
        b.mat(LAMP);
        for(int i:new int[]{-1,1}){
            double x=.686*i,r=.517*i;
            // Each patch lies within the level drive apron. Feathered falloff
            // avoids steps in the light and the two beams can overlap at the tips.
            b.patch(288,416,96,96,0xa9ffffff,x-.918,.017,4.936,x+.918,.017,4.936,
                x+.245,.017,2.597,x-.245,.017,2.597);
            b.patch(384,416,96,96,0x68ffffff,r-.592,.013,-3.42,r+.592,.013,-3.42,
                r+.346,.013,-2.631,r-.346,.013,-2.631);
        }
    });
    static final Metal MOLDING=cast(b->{
        for(int i:new int[]{-1,1}){
            b.mat(PAINT);
            // Upper crease and lower rocker strip, with a different value from the black paint.
            b.bar(0x586677,i*.953,.858,-1.98,i*.950,.830,-.643,.014,.025);
            b.bar(0x28313c,i*.968,.618,-1.981,i*.966,.616,-2.425,.024,.017);
            b.bar(0x28323c,i*.964,.686,1.039,i*.963,.613,.756,.018,.016);
            b.bar(0x1b232d,i*.963,.696,-1.027,i*.966,.688,-.637,.014,.029);
            b.mat(POLISH);b.bar(0x5e6f80,i*.941,.873,.745,i*.955,.841,2.329,.018,.014);
            b.bar(0x7d8995,i*.712,1.338,-.822,i*.723,1.334,.134,.023,.016);
            b.bar(0xa0adb4,i*.707,1.293,-.919,i*.877,.899,-1.737,.015,.017);
            b.mat(RUBBER);b.bar(0x0b1118,i*.877,.885,-1.779,i*.891,.879,-2.337,.011,.014);
            // Actual front and rear fender emblems.
            b.save().at(i*.968,.745,-2.127).y(90*i).mat(MATTE);
            b.plate(456,19,56,11,0,0,.002,.22,.043);b.back();
            b.mat(POLISH);
            b.bar(0x8d998f,.9*i,.882,.639,.679*i,1.314,.163,.017,.024);
            b.box(0x535f68,.882*i,.794,.70,.075,.029,.063);
            // Quarter window gasket, stainless roll-down guide.
            b.bar(0x7e8890,i*.899,.860,-.585,i*.709,1.305,-.513,.021,.022);
        }
        b.mat(POLISH);b.disk(0x38434c,-.739,.909,-1.887,.110,.029,16);
        b.disk(0x98a7ab,-.739,.929,-1.887,.092,.02,16);
        b.disk(0x434d52,-.739,.941,-1.887,.064,.012,16);
        b.box(CHROME,-.739,.953,-1.889,.025,.018,.118);
        b.mat(RUBBER);b.box(0x11131b,0,.906,-2.04,1.352,.011,.012);
        // Windshield wipers. Escutcheons and joints are visible through the hood opening.
        for(double x:new double[]{-.682,.12}){
            b.mat(POLISH);b.disk(ALU,x,.887,.651,.029,.021,10);
            b.bar(0x525e6b,x,.892,.643,x+.295,.922,.595,.014,.013);
            b.mat(RUBBER);b.bar(0x0c0f13,x+.083,.916,.604,x+.607,.939,.578,.014,.018);
        }
    });
    static final Metal CAPS=cast(b->{
        // Inner sidewall print around the five-spoke wheel.
        b.mat(RUBBER).save().x(-90);
        b.plate(256,96,128,128,0,0,0,.699,.699);b.back();
        b.mat(POLISH);
        for(int j=0;j<5;j++){
            b.save().y(72*j+27);
            b.disk(0x58646e,0,.062,.048,.012,.027,6);
            b.disk(0xd5dfe6,0,.076,.048,.009,.004,6);
            b.back();
        }
        b.box(0xbab8a6,.198,.013,0,.017,.025,.018);
    });
    static void powered(Paint p){
        p.add(LIT).add(GLOW);
    }
}
