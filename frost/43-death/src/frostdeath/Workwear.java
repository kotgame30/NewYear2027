package frostdeath;

import net.minecraft.world.phys.Vec3;
import static frostdeath.Metal.*;
import static frostdeath.LeadParts.*;
import static java.lang.Math.*;

/** The white cotton is the surface itself. Each half is sewn on shared vertices.
 * The former box of skin under the straps made gaps reappear when he leaned. */
final class Workwear {
    private Workwear(){}
    static Vec3 p(double x,double y,double z){return new Vec3(x,y,z);}
    private static Vec3 m(Vec3 a,int s){return p(s*a.x,a.y,a.z);}
    private static void piece(Forge b,int s,int col,Vec3 a,Vec3 u,Vec3 v,Vec3 d){
        if(s<0){var swap=u;u=d;d=swap;}
        b.panel(col,a.x*s,a.y,a.z,u.x*s,u.y,u.z,v.x*s,v.y,v.z,d.x*s,d.y,d.z);
    }
    private static void tape(Forge b,int s,int col,Vec3 a,Vec3 z,double width){
        b.bar(col,s*a.x,a.y,a.z,s*z.x,z.y,z.z,width,width*.84);
    }
    private static void seam(Forge b,int s,Vec3 a,Vec3 z){
        tape(b,s,0xe3e1d6,a,z,.012);
        if(a.z>.12&&z.z>.12)tape(b,s,0xfffcf2,a.add(0,0,.005),z.add(0,0,.005),.006);
        if(a.z<-.10&&z.z<-.10)tape(b,s,0xfbf9ed,a.add(0,0,-.005),z.add(0,0,-.005),.006);
    }
    private static final Vec3[][] CUT={
        // Half of the neck opening from centre front to centre back.
        {p(0,.420,.190),p(.064,.420,.190),p(.106,.420,.190),p(.201,.420,.190)},
        {p(0,.474,.187),p(.066,.482,.186),p(.111,.519,.176),p(.207,.506,.177)},
        {p(0,.552,.158),p(.074,.560,.158),p(.130,.577,.157),p(.218,.564,.153)},
        {p(0,.607,.123),p(.079,.610,.124),p(.135,.626,.127),p(.225,.602,.119)},
        {p(0,.629,.077),p(.088,.644,.078),p(.137,.661,.075),p(.222,.637,.069)},
        {p(0,.634,.001),p(.090,.642,.000),p(.136,.664,.000),p(.221,.645,-.002)},
        {p(0,.624,-.068),p(.086,.633,-.072),p(.133,.648,-.073),p(.222,.623,-.081)},
        {p(0,.605,-.132),p(.069,.610,-.134),p(.122,.623,-.121),p(.218,.584,-.136)},
        {p(0,.559,-.156),p(.070,.559,-.156),p(.118,.563,-.155),p(.213,.551,-.155)},
        {p(0,.495,-.167),p(.064,.495,-.167),p(.106,.496,-.167),p(.205,.492,-.163)},
        {p(0,.420,-.162),p(.064,.420,-.162),p(.106,.420,-.162),p(.201,.420,-.162)}
    };
    // Each line is a closed, continuous ring. Unequal tension at the seams
    // produces shallow folds, tapering away across the back. No floating strips.
    // y width depth z bevel | rise(left,right) | tuck(left,right) | tint
    private static void cotton(Forge b){
        double[][] cut={
            {-.078,.347,.235,.011,.035,0,0,0,0,0xfffcf4},
            {-.017,.412,.267,.002,.037,0,0,0,0,0xf5f2ea},
            { .008,.427,.294,.000,.037,0,0,0,0,0xfffcf4},
            { .044,.446,.306,.001,.039,0,0,0,0,0xfffcf4},
            { .060,.449,.308,.002,.041,0,0,0,0,0xefede4},
            { .066,.440,.303,.003,.039,0,0,0,0,0xfdfbf4},
            { .084,.434,.303,.003,.041,.002,-.004,0,.001,0xf1efe7},
            { .106,.428,.300,.004,.042,.016,-.009,.003,.001,0xfbf9f1},
            { .119,.423,.298,.004,.042,.017,-.011,.005,.002,0xfaf7ef},
            { .127,.421,.295,.004,.042,.016,-.012,-.001,.001,0xf2f0e9},
            { .151,.429,.302,.003,.046,.006,-.007,0,.003,0xfffcf4},
            { .175,.435,.307,.003,.046,-.006,.010,.001,.005,0xfbf9f2},
            { .184,.435,.302,.003,.046,-.007,.011,.002,-.001,0xf2efe8},
            { .202,.442,.306,.003,.046,-.008,.014,.002,0,0xfffcf4},
            { .227,.449,.309,.003,.045,-.012,.013,.004,.000,0xfffcf4},
            { .239,.453,.311,.003,.047,-.012,.013,0,.001,0xf5f2eb},
            { .270,.471,.325,.004,.054,-.008,.006,0,.003,0xfffcf4},
            { .337,.507,.348,.007,.065,.003,.004,0,.002,0xfffcf4},
            { .420,.530,.352,.014,.064,0,0,0,0,0xfffcf4}};
        Vec3[] prior=null;
        for(var c:cut){
            var band=b.edge(0,c[0],c[3],c[1],c[2],c[4]);
            for(int j=0;j<band.length;j++){
                var a=band[j];int side=a.x<0?0:1;
                double tuck=c[7+side];
                band[j]=a.add(a.x*tuck*1.6,c[5+side],a.z>0?tuck:-.72*tuck);
            }
            if(prior==null)b.cap((int)c[9],band,false);
            else b.bridge((int)c[9],prior,band);
            prior=band;
        }
        b.cap(0xfffcf4,prior,true);
    }
    static Metal make(){
        return cast(b->{
            b.mat(SKIN);
            b.rings(TAN,12,.84,.556,.142,.118,.007,.628,.142,.114,.002,.679,.129,.114,.004,.746,.120,.102,.017);
            b.mat(CLOTH);
            cotton(b);
            for(int s:new int[]{1,-1}){
                for(int r=1;r<CUT.length;r++){
                    var a=CUT[r-1];var v=CUT[r];
                    for(int j=0;j<3;j++){
                        boolean cloth=j==2||r==1||r>=8;
                        b.mat(cloth?CLOTH:SKIN);
                        piece(b,s,cloth?(r==10?0xf9f7f0:0xfffdf6):r==2?CHEEK:TAN,
                            a[j],a[j+1],v[j+1],v[j]);
                    }
                    b.mat(CLOTH);
                    if(r>1&&r<8)seam(b,s,a[2],v[2]);
                    seam(b,s,a[3],v[3]);
                    if(r==1||r==7){
                        for(int j=0;j<2;j++)seam(b,s,v[j],v[j+1]);
                    }
                }
                // Follow the armhole up from the vest side. Each outside facet is
                // joined to a deltoid socket, even with both elbows fully raised.
                var outer=new Vec3[]{p(.265,.420,.126),p(.264,.479,.106),p(.261,.541,.102),p(.247,.574,.088),
                    p(.230,.601,.055),p(.236,.603,.000),p(.234,.596,-.064),p(.251,.572,-.102),
                    p(.260,.542,-.109),p(.264,.475,-.106),p(.265,.420,-.098)};
                for(int r=1;r<outer.length;r++){
                    boolean vest=r==1||r==10;
                    b.mat(vest?CLOTH:SKIN);
                    piece(b,s,vest?0xf5f2ea:TAN,CUT[r-1][3],outer[r-1],outer[r],CUT[r][3]);
                    if(r==1||r==10){
                        int ix=r==1?1:9;
                        b.mat(CLOTH);seam(b,s,CUT[ix][3],outer[ix]);
                    }
                }
                b.mat(CLOTH);
                piece(b,s,0xeeece3,outer[0],outer[10],outer[9],outer[1]);
                b.mat(SKIN);piece(b,s,TAN,outer[1],outer[9],outer[8],outer[2]);
                piece(b,s,TAN,outer[2],outer[8],outer[7],outer[3]);
                piece(b,s,TAN,outer[3],outer[7],outer[6],outer[4]);
                // A tiny hollow under the clavicle. No shirt or skin panel laid over the other.
                tape(b,s,0xb87854,p(.028,.542,.166),p(.097,.559,.161),.006);
                chain(b,s);
            }
        });
    }
    private static void chain(Forge b,int s){
        b.mat(STEEL);
        Vec3[] points={p(0,.622,-.138),p(.079,.632,-.134),p(.122,.651,-.102),
            p(.139,.672,-.031),p(.138,.673,.068),p(.137,.636,.138),
            p(.119,.574,.17),p(.096,.525,.185),p(.060,.453,.207),
            p(.012,.386,.216),p(0,.378,.216)};
        for(int j=1;j<points.length;j++){
            var a=points[j-1];var z=points[j];
            tape(b,s,0x8c8172,a,z,.009);
            int steps=max(1,(int)round(a.distanceTo(z)/.018));
            for(int n=0;n<steps;n++){
                var d=m(a.lerp(z,(n+.51)/steps),s);
                var edge=m(a.lerp(z,(n+.065)/steps),s);
                var tip=m(a.lerp(z,(n+.91)/steps),s);
                double l=d.z>0?.004:-.004;
                b.bar(n%2==0?0xfff2d2:0xc2bdb2,edge.x,edge.y,edge.z+l,tip.x,tip.y,tip.z+l,.011,.008);
            }
        }
    }
}
