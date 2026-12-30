package fw.aware;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import static fw.aware.Chapters.*;
import static fw.aware.ChapterFX.*;
import static java.lang.Math.*;
import static fw.aware.SteelPaint.*;

/** Low-poly field kit. Struts are erected first, then the canvas is drawn across the ridge.
 * Fold direction is reversed on removal. Nothing is placed in the block or loot registries. */
final class CampArt {
    static final int CEDAR=0x663e2a,WOOD=0xa0653a,TRIM=0xe6b761,COAL=0x192331,IRON=0x4b606c,
        CLOTH=0x245069,EDGE=0x172b43,BAND=0x65a39d,SEAM=0xb2d4c7;
    final ChapterPaint s;
    final SteelPaint b,tile;
    Vec3 origin,f,r;
    CampArt(ChapterPaint s){this.s=s;b=s.b;tile=s.solid;}
    Vec3 p(double x,double y,double z){return origin.add(r.scale(x)).add(0,y,0).add(f.scale(z));}
    static int shade(int c,double q){return 0xff000000|((int)min(255,((c>>16)&255)*q)<<16)|((int)min(255,((c>>8)&255)*q)<<8)|(int)min(255,(c&255)*q);}
    void cloth(Vec3 a,Vec3 h,Vec3 d,Vec3 e,int rgb){
        tile.quad(a,h,d,e,shade(rgb,.82),shade(rgb,.91),shade(rgb,1.05),shade(rgb,1));
    }
    void prism(Vec3 a,Vec3 u,Vec3 v,Vec3 w,int color){
        Vec3 back=a.subtract(w),front=a.add(w);
        Vec3 p=back.subtract(u).subtract(v),q=back.add(u).subtract(v),z=back.add(u).add(v),y=back.subtract(u).add(v);
        Vec3 i=front.subtract(u).subtract(v),j=front.add(u).subtract(v),k=front.add(u).add(v),l=front.subtract(u).add(v);
        cloth(p,q,z,y,shade(color,.74));cloth(i,j,k,l,color);
        cloth(p,i,l,y,shade(color,.69));cloth(q,j,k,z,shade(color,.81));
        cloth(p,i,j,q,shade(color,.58));cloth(y,z,k,l,shade(color,1.24));
    }
    void box(double x,double y,double z,double w,double h,double l,int rgb){
        if(h<=.002||w<=.002||l<=.002)return;
        prism(p(x,y,z),r.scale(w*.5),Y.scale(.5*h),f.scale(.5*l),rgb);
    }
    void stick(Vec3 x,Vec3 y,double w,int color){
        var h=y.subtract(x).scale(.5);var z=side(h).scale(w);
        if(h.lengthSqr()<.0001)return;
        prism(x.add(h),z,h.cross(z).normalize().scale(w),h,color);
    }
    void paint(){
        f=Vec3.atLowerCornerOf(Direction.from2DDataValue(s.n&3).getNormal());r=side(f);
        origin=s.at;
        if(s.id==CANVAS)tent(s.k==CAMP?1:s.k==END?1-s.u:s.u);
        else if(s.k==CAMP)soup();
        else if(s.k==LIGHT){s.chips(s.at.add(0,.52,0),8,.78,false);s.dust(s.at.add(0,.42,0),.33,.75,12,16,s.a);}
        else s.dust(s.foot,.49,1.53,12,21,s.a);
    }
    // Sewn into the upper half of the pitched face, including while it rolls up.
    void compass(Vec3 a,Vec3 h,int sign,double show){
        if(!s.near||show<=.015)return;
        Vec3 across=f.scale(.215*show),up=a.subtract(h).normalize().scale(.31*show);
        Vec3 mid=a.lerp(h,.68).add(f.scale(.494)).add(r.scale(.008*sign));
        for(int i=0;i<4;i++){
            int xs=(i&1)==0?-1:1,ys=i<2?1:-1;
            var arm=across.scale(xs);var needle=up.scale(ys);
            var border=mid.add(arm.scale(.23)).add(needle.scale(.23));
            cloth(mid,mid.add(arm),border,mid.add(needle),i==0||i==3?SEAM:TRIM);
        }
        var jewel=mid.add(r.scale(.006*sign));
        cloth(jewel.add(up.scale(.235)),jewel.add(across.scale(.28)),jewel.add(up.scale(-.235)),jewel.add(across.scale(-.28)),EDGE);
    }
    void tent(double v){
        double pins=out(v/.16),post=ease((v-.09)/.34),high=2.57*post,roll=ease((v-.35)/.48),dress=out((v-.82)/.18);
        for(int i:new int[]{-1,1}){
            for(int j:new int[]{-1,1}){
                box(i*1.35,.13*pins,j*1.18,.09,.26*pins,.09,WOOD);
                box(i*1.35,.21*pins,j*1.18,.126,.055*pins,.126,TRIM);
            }
            if(post>.015){
                var tip=p(0,high,i*1.03);
                for(int sign:new int[]{-1,1}){
                    var base=p(1.12*sign,.034,i*1.03);
                    stick(base,tip,.049,CEDAR);
                    if(s.near)stick(base.lerp(tip,.78),base.lerp(tip,.825),.059,TRIM);
                    stick(p(1.35*sign,.24,i*1.18),base.lerp(tip,.43),.014,0xceb581);
                }
            }
        }
        if(post>.05)box(0,high-.12,0,.135,.12,2.61,WOOD);
        if(roll>.01){
            for(int sign:new int[]{-1,1}){
                int panels=s.near?8:4;
                for(int i=0;i<panels;i++){
                    double a=-1.173+2.346*i/panels,c=a+2.346/panels;

                    var rim=p(.045*sign,high-.064,a);
                    var tip=p(.045*sign,high-.064,c);
                    var q=p(sign*1.19,.106,a);var n=p(sign*1.19,.106,c);
                    var m=rim.lerp(q,.54*roll).add(-.028*sign*r.x,-.039*roll,-.028*sign*r.z);
                    var l=tip.lerp(n,.54*roll).add(-.028*sign*r.x,-.039*roll,-.028*sign*r.z);
                    var u=rim.lerp(q,roll);var h=tip.lerp(n,roll);
                    int base=sign<0?CLOTH:0x326980;
                    int c1=i==0||i==panels-1?EDGE:i%2==0?base:shade(base,1.06);
                    cloth(m,l,tip,rim,c1);cloth(u,h,l,m,shade(c1,.86));
                    cloth(u.add(r.scale(sign*.006)),h.add(r.scale(sign*.006)),h.lerp(l,.122).add(r.scale(sign*.006)),u.lerp(m,.122).add(r.scale(sign*.006)),BAND);
                    double hem=ease((roll-.88)/.12);
                    if(hem>.001){
                        var tuck=r.scale(sign*.046*hem).add(0,-.116*hem,0);
                        cloth(u.add(tuck),h.add(tuck),h,u,EDGE);
                    }
                    if(i==panels/2)compass(rim,m,sign,ease((roll-.44)/.5));
                    if(i==0||i==panels-1||i==panels/2){
                        boolean end=i==panels-1;
                        var sa=end?tip:rim;var sb=end?l:m;var sc=end?h:u;
                        stick(sa,sb,.014,TRIM);stick(sb,sc,.014,TRIM);
                    }
                }
            }
            double ends=ease((roll-.5)/.5);
            if(ends>.002){
                var top=p(0,high-.09,-1.14);
                cloth(top.lerp(p(-1.22,-.015,-1.14),ends),top.lerp(p(1.22,-.015,-1.14),ends),top.add(r.scale(.037)),top.add(r.scale(-.037)),EDGE);
                for(int sign:new int[]{-1,1}){
                    var knot=p(.08*sign,2.28,1.15);
                    stick(knot.lerp(p(1.09*sign,.054,1.15),ends),knot,.066*ends,BAND);
                    double belt=ease((ends-.71)/.29);
                    if(belt>0)stick(p(.78*sign,.69,1.15),p(.72*sign,.81,1.15),.079*belt,TRIM);
                }
            }
        }
        if(dress>.003){
            box(0,.046,0,2.05,.081,2.19*dress,0x56443a);
            box(-.31,.119,-.15,.84,.09,1.68*dress,0x8c4c49);
            box(-.31,.182,-.78,.74,.12,.34*dress,0xe2c192);
            for(double z:new double[]{.24,.39})box(-.31,.169,z,.85,.025,.065*dress,TRIM);
            box(.59,.23,-.59,.42,.29*dress,.52,WOOD);
            box(.59,.38,-.59,.45,.08*dress,.55,CEDAR);
            for(int sign:new int[]{-1,1})box(.59+sign*.144,.26,-.59,.056,.34*dress,.58,IRON);
            box(0,high-.09,0,.138,.093,2.44,EDGE);
            box(0,high+.006,0,.069,.096,2.46,SEAM);
            var knot=p(0,high-.115,1.22);
            var chain=knot.add(.037*sin(s.now*.06),-.301*dress,.034*cos(s.now*.037));
            stick(knot,chain,.012,IRON);
            var glow=chain.add(0,-.139,0);
            prism(glow,r.scale(.075),Y.scale(.107*dress),f.scale(.069),0xffcf5a);
            for(int sign:new int[]{-1,1}){
                prism(glow.add(0,sign*.109,0),r.scale(.094),Y.scale(.023),f.scale(.094),0x6a462a);
                prism(glow.add(r.scale(.079*sign)),r.scale(.012),Y.scale(.091),f.scale(.079),IRON);
            }
            b.flash(glow.add(f.scale(.088)),.309,0xffac42,.43+.053*sin(s.now*.274));
            b.star(glow.add(f.scale(.084)),.069,IVORY,.67,.14);
        }
        if(v<1)s.dust(origin,1.28,1.12,12,23,.51*sin(PI*v));
    }
    void banner(){
        f=s.flat();r=side(f);origin=s.at;
        double rise=out(s.t/9)*ease((s.cue.until-s.now)/5);
        var peak=p(0,2.19*rise,0);
        stick(p(0,0,0),peak,.035,CEDAR);
        b.facet(peak,Y.scale(.38),.082,IVORY,GOLD,s.a);b.star(peak,.121,IVORY,s.a,.098);
        if(rise<.035)return;
        stick(peak.add(-.45*r.x,-.15,-.45*r.z),peak.add(.45*r.x,-.15,.45*r.z),.029,TRIM);
        Vec3 tip=peak.add(0,-.139,0);
        for(int i=0;i<6;i++){
            double v0=i/6.,v1=(i+1)/6.;
            Vec3 q=tip.add(f.scale(.127*v0*sin(.18*s.now-4*v0))).add(0,-v0*rise,0);
            Vec3 n=tip.add(f.scale(.127*v1*sin(.18*s.now-4*v1))).add(0,-v1*rise,0);
            double w=i==5?.04:.354;
            cloth(q.subtract(r.scale(.354)),q.add(r.scale(.354)),n.add(r.scale(w)),n.subtract(r.scale(w)),i==0||i==5?TRIM:0x2d687e);
            if(i==2||i==3)b.facet(q.add(0,-.08,0).add(f.scale(.028)),r.scale((i==2?.4:.145)),.068,IVORY,GOLD,s.a);
        }
    }
    void soup(){
        var v=out(s.t/13)*ease((s.cue.until-s.now)/12);
        var peak=p(0,1.36*v,0);
        for(int i=0;i<3;i++){
            double a=TAU*i/3.;
            stick(p(.55*cos(a),-.4,.55*sin(a)),peak,.029,IRON);
        }
        var c=p(0,.43*v+.034,0);
        stick(peak,c.add(0,.205,0),.014,COAL);
        for(int j:new int[]{-1,1})stick(c.add(0,.206,0),c.add(r.scale(j*.31)),.016,IRON);
        for(int i=0;i<10;i++){
            var a=X.yRot((float)(i*TAU/10));var h=X.yRot((float)((i+1)*TAU/10));
            var right=c.add(a.scale(.334));var left=c.add(h.scale(.334));
            cloth(c.add(a.scale(.218)).add(0,-.26,0),c.add(h.scale(.218)).add(0,-.26,0),left,right,i%2==0?IRON:0x485667);
            stick(left,right,.022,0xd18c49);
            var soup=c.add(0,-.027,0);
            cloth(soup,soup.add(a.scale(.304)),soup.add(h.scale(.304)),soup,0xce7530);
            double age=(s.t/33+noise(s.seed+i))%1;
            var at=c.add(a.scale(.19)).add(.068*sin(age*4),age*.52,0);
            b.flash(at,.063+.10*age,IVORY,.32*sin(PI*age)*v);
            b.star(at.add(0,.021,0),.031,GOLD,v*sin(PI*age),.38);
        }
    }
    void infuse(){
        // The two drops meet over the neck, change places and settle into the
        // bottle. The apparatus itself stays exactly on the stand.
        int col=s.id==STONE?0xe1b4ff:s.id==SATCHEL?0xff8278:0xbcf458;
        double spin=s.now*.193,charge=ease(s.u/.28)*ease((1-s.u)/.16);
        var neck=s.at.add(0,-.224,0);
        for(int i=0;i<2;i++){
            int c=i==0?col:0x96edff;
            double offset=spin+i*PI;
            SteelPaint.Path path=u->{
                double a=offset+u*3.5;
                double radius=(.083+.187*sin(PI*u))*charge;
                return neck.add(cos(a)*radius,.062+.43*u*charge,sin(a)*radius);
            };
            b.cut(path,.04,.96,.027,c,0x337f88,.83*s.a,13);
            var ball=path.at(.91);
            b.flash(ball,.133,c,.34*s.a);
            b.facet(ball,Y.scale(.133),.047,IVORY,c,s.a);
            b.star(ball,.067,WHITE,s.a,.11);
        }
        for(int i=0;i<10;i++){
            double a=TAU*noise(i+9)+spin*.19,v=(s.t/19+noise(i+42))%1;
            var at=neck.add(.18*cos(a),.068+.47*v,.18*sin(a));double power=s.a*sin(v*PI);
            s.arc(at,b.right,b.up,.008+.021*v,.006,s.now*.13,TAU,6,col,.87*power);
        }
        var body=neck.add(0,.15*charge,0);
        b.flash(body,.32,col,.61*s.a);
    }
    void grind(){
        // A short abrasive stroke rather than an anvil strike on a grindstone.
        double v=(s.t%16)/16;
        var point=origin.add(0,-.304,0);
        // The sword is still the held item, pivoted by Handwork.
        var centre=point.add(0,.026,0);
        s.arc(centre,r,f,.241,.012,s.now*.06,TAU*s.u,22,0xff9834,.83*s.a);
        double power=s.a*(.22+.78*abs(cos(TAU*v)));
        var struck=point.add(r.scale(.018));
        b.flash(struck,.22,GOLD,power*.53);b.star(struck,.112,IVORY,power,.19);
        for(int i=0;i<12;i++){
            double u=(s.t/6+noise(i*3))%1;
            var jet=f.scale(.36+noise(i)*.27).add(r.scale((noise(i+3)-.5)*.49)).add(0,.27+noise(i+45)*.38,0);
            var e=struck.add(jet.scale(u)).add(0,-u*u*.44,0);
            b.line(e.subtract(jet.scale(.135)),e,.011,.002,i%2==0?GOLD:COPPER,power*(1-u),.15*power);
        }
    }
    void bench(){
        f=s.flat();if(f.lengthSqr()<.01)f=s.facing;
        r=side(f);origin=s.at;
        if(s.k==LIGHT){s.chips(s.at.add(0,.15,0),14,.89,s.id==STONE||s.id==RESIDUE);return;}
        if(s.k!=BUILD)return;
        if(s.id==STONE||s.id==SATCHEL||s.id==BUFFER){infuse();return;}
        if(s.id==HONE){grind();return;}
        boolean rune=s.id==SETTING||s.id==HALLMARK||s.id==TEMPER||s.id==MASTERWORK||s.id==MIRROR;
        double v=(s.t/12)%1;
        s.arc(s.at,X,ChapterPaint.Z,.31,.013,s.now*.043,TAU*s.u,24,s.hi,s.a);
        var point=s.at.add(0,.058+.079*sin(s.t*.21),0);
        if(rune){
            if(s.id==HALLMARK){
                double contact=Handwork.beat(s.t);
                point=point.add(0,.29*(1-contact)+.096,0);
                double strike=s.t%24-8.2;
                if(strike>0&&strike<11){
                    Vec3 edge=origin.add(0,.033,0);
                    b.flash(edge,.29,IVORY,.67*(1-strike/11)*s.a);
                    b.plume(edge,Y,strike,s.seed,10,.53,IVORY,COPPER,false);
                    s.arc(edge,X,ChapterPaint.Z,.095+.327*out(strike/11),.014,.66,TAU,8,GOLD,(1-strike/11)*s.a);
                }
            }
            b.facet(point,Y.scale(.37),.089,s.hi,s.lo,s.a);
            for(int k=0;k<4;k++){
                var a=X.yRot((float)(s.now*.101+PI*k*.5));
                b.star(point.add(a.scale(.214)),.062,IVORY,s.a,s.now*.13);
            }
        }else{
            double power=ease(v/.62)*(1-ease((v-.62)/.29));
            var handle=p(0,.07+.169*power,-.38);
            var head=p(0,.53*power,.04-.161*power);
            stick(head,handle,.023,CEDAR);
            prism(head,r.scale(.14),Y.scale(.061),f.scale(.051),IRON);
            b.plume(s.at,Y,(v+.1)%1*12,s.seed,7,.38,s.hi,s.lo,false);
        }
    }
}
