package fw.aware;

import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.aware.Chapters.*;
import static fw.aware.ChapterFX.*;
import static fw.aware.SteelPaint.*;

/** The solid parts of the ice catch, the illuminated side of a cut and the centre
 * of a volley all use the same local coordinates as their server collision tests. */
final class RiteArt {
    final ChapterPaint s;
    final SteelPaint b;
    RiteArt(ChapterPaint s){this.s=s;b=s.b;}
    void paint(){
        if(s.id==CITADEL){crest();return;}
        if(s.id==SPLINTER||s.id==POWDER||s.id==FROST){rime();return;}
        if(s.id==SIGNAL||s.id==AURORA){volley();return;}
        if(s.id==LENS||s.id==LANCE){lance();return;}
        if(s.id==DAWN||s.id==ECLIPSE||s.id==RING){star();return;}
        if(s.k==GUARD){guard();return;}
        if(s.k==LIGHT){light();return;}
        if(s.id==CINDER){
            if(s.actor==null)return;
            var at=s.body.add(s.facing.scale(.41)).add(s.face().scale(.27));
            b.flash(at,.14,COPPER,s.a*.52);s.dust(at,.138,.42,6,17,s.a*.88);
        }else if(s.id==GRAVE){
            var p=s.at.add(0,.039,0);
            s.sigil(p,.58,5,s.t*.013,.83*s.a);
            s.dust(p,.47,.86,8,26,s.a*.84);
            b.facet(p.add(0,.31+.036*sin(s.t*.17),0),Y.scale(.33),.13,s.hi,s.lo,s.a);
        }else if(s.id==HORN||s.id==OSSUARY||s.id==RAIN){
            var origin=s.id==HORN?s.body:s.at;
            var v=(s.id==HORN?s.facing:s.to.subtract(s.at)).normalize();
            var l=side(v);var h=l.cross(v);
            for(int i=0;i<3;i++){
                double q=clamp(s.u*1.6-.28*i,0,1);
                var center=origin.add(v.scale(.17+.55*q));
                s.arc(center,l,h,.13+q*.45,.017,s.t*.139+i,5.6,16,s.hi,sin(PI*q)*.89);
            }
            b.star(origin.add(v.scale(.25)),.16,WHITE,s.a,s.u*3);
        }else if(s.k==WEAPON||s.k==BUILD||s.k==LIGHT)s.camp.bench();
    }
    // A continuous pressure ridge. One server panel corresponds to one buttress,
    // with three distinct skew cuts. Keep the high contour stable across BUILD,
    // PLACE, changes in viewing distance, and a later break of a neighbour.
    void crest(){
        if(s.k==BREAK){
            b.plume(s.to,Y,s.t,s.seed,24,1.42,WHITE,0x71ccff,true);
            b.plume(s.to,side(s.flat()),s.t-1,s.seed+37,8,.95,CYAN,0x2a5a9a,true);
            b.flash(s.to,.53*(1-s.u),CYAN,.65*(1-s.u));
            return;
        }
        if(s.k!=BUILD&&s.k!=PLACE)return;
        var n=s.flat();var side=side(n);
        boolean growing=s.k==BUILD;
        double fade=growing?1:ease((s.cue.until-s.now)/7);
        for(int i=0;i<3;i++){
            int sign=i-1;
            var base=s.at.add(side.scale(sign));
            if((s.cue.broken&(1<<i))!=0)continue;
            boolean hurt=(s.cue.cracked&(1<<i))!=0;
            double v=growing?ease((s.t-abs(sign)*2)/12):1;
            if(v<.002)continue;
            Vec3 l=base.subtract(side.scale(.499)),r=base.add(side.scale(.499));
            double high=(i==1?2.36:i==0?2.23:2.28)*v;
            // A blue foot below the reflective facets. No depth write, so a
            // split pane never masks arrows moving through the empty third.
            b.quad(l,r,r.add(0,high*.86,0),l.add(0,high*.91,0),
                tint(0x102e5c,.89*fade),tint(0x135e8d,.89*fade),tint(0x79ffff,.45*fade),tint(0xa6e9ff,.54*fade));
            for(int face:new int[]{1,-1}){
                var normal=n.scale(face);
                double skew=(i==0?.19:i==1?-.13:.095)*face;
                var keel=base.add(normal.scale(.27));
                var peak=base.add(side.scale(skew)).add(Y.scale(high)).add(normal.scale(.067));
                var lip=peak.add(normal.scale(.132)).add(side.scale(-.09)).add(0,-v*(i==1?.36:.52),0);
                var edge=l.add(0,high*(i==0?.78:.93),0);
                var other=r.add(0,high*(i==2?.81:.91),0);
                var joint=base.add(normal.scale(.233)).subtract(side.scale(skew)).add(0,high*(i==1?.46:.31),0);
                int deep=tint(0x144681,.81*fade),shadow=tint(0x0b3567,.77*fade);
                int blue=tint(0x289ce9,.67*fade),sea=tint(0x78edff,.79*fade);
                int pale=tint(0xc8f8ff,.84*fade),ice=tint(0x6ab5e8,.79*fade);
                b.quad(l,keel,joint,l,deep,blue,ice,deep);
                b.quad(l,joint,lip,edge,shadow,blue,sea,pale);
                b.quad(keel,r,other,joint,deep,shadow,ice,blue);
                b.quad(joint,other,lip,joint,ice,blue,ice,ice);
                b.quad(edge,lip,peak,edge,ice,sea,pale,ice);
                b.quad(lip,other,peak,lip,blue,pale,pale,blue);
                b.line(edge,peak,.008,.019,WHITE,.94*fade,.85*fade);
                b.line(peak,other,.017,.007,CYAN,.92*fade,.64*fade);
                b.line(keel,joint,.003,.022,0xd3ffff,.12*fade,.85*fade);
                b.line(joint,lip,.022,.004,0xfbffff,.85*fade,.88*fade);
                double glint=(s.now*.018+i*.42)%1;
                if(s.near&&v>.68){
                    var at=joint.lerp(lip,glint);
                    b.star(at,.059,0xecffff,fade*sin(PI*glint)*.82,0);
                    b.line(l.lerp(joint,.21),joint,.001,.012,CYAN,.14*fade,.93*fade);
                }
                for(int j=0;j<3;j++){
                    double h=(.38+noise(i*8+j+10)*1.13)*v;
                    double w=j==0?.15:j==1?.13:.115;
                    double offset=(j-1)*.31;
                    var root=base.add(side.scale(offset)).add(normal.scale(.13));
                    var shoulder=root.add(normal.scale(.155)).add(side.scale(skew*.51)).add(0,h*.61,0);
                    var point=root.add(normal.scale(.25)).add(side.scale(skew)).add(0,h,0);
                    var low=root.subtract(side.scale(w));var up=root.add(side.scale(w));
                    b.quad(low,up,shoulder,low,deep,shadow,blue,deep);
                    b.quad(low,shoulder,point,low,blue,ice,pale,blue);
                    b.quad(shoulder,up,point,shoulder,blue,shadow,sea,blue);
                    b.line(low,point,.005,.009,WHITE,.15*fade,.84*fade);
                }
                if(hurt){
                    var crack=base.add(normal.scale(.30)).add(0,1.24,0);
                    for(int j=0;j<6;j++){
                        double x=(j%2==0?1:-1)*.467;
                        var m=crack.add(side.scale(x*(.22+.43*noise(j+57)))).add(0,(j-2.6)*.18,0);
                        var end=crack.add(side.scale(x)).add(0,(j-2.5)*.381,0);
                        s.line(crack,m,.019,INK,.94*fade);s.line(m,end,.009,INK,.93*fade);
                        b.line(crack.add(0,.026,0),m.add(0,.017,0),.009,.005,WHITE,.96*fade,.71*fade);
                    }
                }
            }
            if(growing)b.plume(base.add(0,high*.86,0),Y,s.t-abs(sign)*3,s.seed+i*91,8,.49,WHITE,CYAN,true);
        }
    }
    void rime(){
        if(s.id==FROST&&s.target==null)return;
        var q=(s.id==FROST?s.target.getPosition(s.dt):s.at).add(0,.056,0);
        if(s.id==POWDER){
            var side=side(s.flat());
            for(int k=-1;k<=1;k++){
                var p=q.add(side.scale(k));
                for(int i=0;i<5;i++){
                    var v=X.yRot((float)(TAU*i/5.+k));
                    var h=p.add(v.scale(.39));
                    b.line(p,h,.036,.004,0xdeffff,.59*s.a,.07*s.a);
                    b.facet(h,v.scale(.091),.033,WHITE,BLUE,.54*s.a);
                }
                s.dust(p,.39,.39,3,33,s.a*.7);
            }
        }else if(s.id==SPLINTER){
            for(int j=0;j<10;j++){
                var d=X.yRot((float)(TAU*j/10+noise(j)*.22));
                double r=.62+noise(j)*1.25,growth=s.k==BUILD?out(s.u):1;
                var point=q.add(d.scale(r));
                if(s.k==BUILD){
                    b.line(q,point,.009,.021,CYAN,.31*s.a,.91*s.a);
                    b.facet(point.add(0,.23*growth,0),Y.scale(.59*growth),.109,WHITE,BLUE,.88*growth);
                }else b.plume(point,d,s.t-.75*noise(j+11),s.seed+j,4,.95,WHITE,CYAN,true);
            }
        }else{
            for(int i=0;i<5;i++){
                var v=X.yRot((float)(i*TAU/5));double h=(.21+.21*noise(i))*s.a;
                b.facet(q.add(v.scale(.36)).add(0,.09,0),Y.scale(h).add(v.scale(.13)),.088,WHITE,BLUE,s.a);
            }
            s.arc(q,X,ChapterPaint.Z,.432,.014,s.now*.06,5.8,20,CYAN,.66*s.a);
        }
    }
    void volley(){
        var a=s.at.add(0,.074,0);var end=s.to.add(0,.074,0);
        boolean series=a.distanceToSqr(end)>4;
        double power=s.id==SIGNAL?.87:s.a;
        if(!series){
            s.sigil(a,s.n,12,.06*sin(s.now*.075),power);
            for(int i=0;i<4;i++){
                var v=X.yRot((float)(i*PI/2));var p=a.add(v.scale(s.n));
                b.line(p,p.add(0,1,0),.026,.004,s.hi,.71*power,.04);
            }
        }else{
            var side=side(s.flat());
            double position=s.id==SIGNAL?(s.now%45)/45:clamp((s.t-ArrowRain.WARN)/(s.f.duration()-ArrowRain.WARN),0,1);
            for(int j=-1;j<=1;j+=2){
                for(int i=0;i<12;i++){
                    var q=a.lerp(end,i/12.).add(side.scale(j*2.));
                    var r=a.lerp(end,(i+.78)/12.).add(side.scale(j*2.));
                    s.line(q,r,.054,INK,.8*power);
                    s.line(q,r,.034,s.lo,.83*power);
                    s.line(q,r,.014,i%3==0?WHITE:s.hi,.97*power);
                    if(i%3==0){
                        var bank=q.add(0,.19,0);
                        b.line(q,bank,.029,.015,INK,power,.73*power);
                        b.facet(bank,Y.scale(.156),.066,s.hi,s.lo,power);
                    }
                }
                var head=a.lerp(end,position).add(side.scale(j*2));
                b.facet(head.add(0,.04,0),Y.scale(.34),.091,s.hi,INK,power);
                b.star(head.add(0,.15,0),.216,WHITE,power,.35);
                if(s.id==AURORA){
                    for(int i=0;i<9;i++){
                        double u=i/9.,w=(i+1)/9.;
                        var p=a.lerp(end,u).add(side.scale(j*2));
                        var q=a.lerp(end,w).add(side.scale(j*2));
                        var t=p.add(0,1.83+.41*sin(5*u+.17*s.now),0);
                        var v=q.add(0,1.83+.41*sin(5*w+.17*s.now),0);
                        b.quad(p,q,v,t,tint(JADE,power*.15),tint(CYAN,power*.2),tint(JADE,0),tint(BLUE,0));
                    }
                }
            }
            var h=a.lerp(end,position);
            for(int j:new int[]{1,-1}){
                var tip=h.add(side.scale(j*1.8)).subtract(s.flat().scale(.61));
                b.line(h,tip,.066,.027,s.lo,.93*power,.5*power);
                b.line(h,tip,.026,.008,WHITE,power,.33*power);
            }
        }
        b.facet(a.add(0,.29+.061*sin(s.now*.26),0),Y.scale(.52),.116,IVORY,s.lo,power);
    }
    void lance(){
        var from=s.at;var end=s.to;
        var f=end.subtract(from).normalize();var r=side(f);var h=r.cross(f).normalize();
        if(s.k==BUILD){
            var v=from.add(f.scale(.41));
            int loops=s.id==LENS?3:2;
            for(int i=0;i<loops;i++){
                double rad=(.47-.069*i)*(1-.68*out(s.u));
                s.arc(v.add(f.scale(.144*i)),r,h,rad,.017,(i%2==0?1:-1)*s.t*.144,5.12,12,s.hi,s.a);
            }
            b.flash(v,.27,s.lo,s.a);b.star(v,.23,s.hi,s.a,s.u);
            if(s.id==LANCE)b.line(v,end,.006,.003,s.hi,.43*s.a,.19*s.a);
            return;
        }
        double head=out(s.u*3),tail=ease((s.u-.17)/.83);
        var a=from.lerp(end,tail);var q=from.lerp(end,head);
        b.line(a,q,.033,.104,s.lo,.44*s.a,.74*s.a);
        b.line(a,q,.007,.034,WHITE,.73*s.a,.96*s.a);
        b.facet(q,f.scale(.73),.093,IVORY,s.hi,s.a);
        if(s.near)for(int j=0;j<2;j++){
            final double phi=s.u*4+j*PI;
            b.cut(u->from.lerp(end,u).add(r.scale(.098*cos(12*u+phi))).add(h.scale(.098*sin(12*u+phi))),tail,head,.023,s.hi,s.lo,s.a*.86,18);
        }
        b.plume(end,f,s.t-1,s.seed,11,.83,s.hi,s.lo,true);
    }
    void star(){
        double r=s.id==RING?4:s.id==DAWN?5:3.98;
        if(s.id==RING){
            s.sigil(s.at.add(0,.07,0),r*out(s.u*1.6),10,.03*s.t,s.a);
            s.dust(s.at,r,.83,19,21,.75*s.a);return;
        }
        boolean dark=s.id==ECLIPSE;
        var q=s.at.add(0,1.84+.81*(dark?1-ease(s.u):out(s.u)),0);
        var lift=q.subtract(s.at);
        if(dark){
            s.panel(q.subtract(b.up.scale(.25)),q.add(b.right.scale(.25)),q.add(b.up.scale(.25)),q.subtract(b.right.scale(.25)),INK,.93*s.a);
            s.arc(q,b.right,b.up,.268,.044,-.1*s.now,TAU,13,GOLD,.9*s.a);
        }else s.bloom(q,10,.89,s.a,.11+s.u*.5);
        for(int i=0;i<6;i++){
            double phi=i*TAU/6;
            double tail=clamp(s.u*1.56-.7,0,1),head=clamp(s.u*1.55,0,1);
            SteelPaint.Path path=v->{
                var d=X.yRot((float)(phi+v*1.26));double x=dark?1-v:v;
                return s.at.add(d.scale(x*r)).add(lift.scale(pow(1-x,1.63))).add(0,.03,0);
            };
            b.cut(path,tail,head,.083,s.hi,s.lo,.76*s.a,13);
            b.star(path.at(head),.103,WHITE,s.a,.17);
        }
    }
    void guard(){
        if(s.actor==null)return;
        if(s.id==WING){
            for(int sign:new int[]{-1,1})for(int i=0;i<5;i++){
                var origin=s.body.subtract(s.facing.scale(.27));
                var reach=s.face().scale(sign*(.65+.084*i)*out(s.t/5)).add(0,.77-i*.207+.11*sin(s.now*.22),0);
                var tip=origin.add(reach);
                b.cut(v->origin.lerp(tip,v).add(0,.19*sin(v*PI),0),0,1,.088,IVORY,JADE,.68*s.a,10);
                b.facet(tip,reach.normalize().scale(.228),.068,WHITE,JADE,s.a);
            }
        }else{
            int count=s.id==OSSUARY?6:3;
            for(int j=0;j<count;j++){
                var v=X.yRot((float)(j*TAU/count+s.now*.087));
                var at=s.body.add(v.scale(.57)).add(0,.157*sin(j+s.now*.114)-.18,0);
                b.facet(at,Y.scale(.48).add(s.facing.scale(.11)),.084,s.hi,s.lo,s.a);
                if(s.id==OSSUARY)s.line(at.add(0,.16,0),at.subtract(v.scale(.07)).add(0,.31,0),.035,IVORY,.67*s.a);
            }
        }
    }
    void light(){
        if(s.id==TEMPER||s.id==MASTERWORK||s.id==SETTING||s.id==HALLMARK){s.camp.bench();return;}
        var q=s.at.add(0,.25+.063*sin(s.now*.149),0);
        if(s.id==LANTERN){
            for(int j:new int[]{-1,1})s.arc(q.add(0,j*.118,0),X,ChapterPaint.Z,.119,.022,.78,TAU,4,s.lo,s.a);
            for(int j=0;j<4;j++){
                var u=q.add(X.yRot((float)(.78+j*PI/2)).scale(.119));
                s.line(u.add(0,.11,0),u.add(0,-.11,0),.009,CYAN,.83*s.a);
            }
        }
        if(s.id==VIGIL)s.sigil(s.at.add(0,.06,0),.49,4,s.now*.03,.73*s.a);
        b.flash(q,.49,s.hi,.38*s.a);b.facet(q,Y.scale(.26),.086,WHITE,s.hi,s.a);
        b.star(q,.17,WHITE,s.a,.22+.18*sin(s.t*.15));
    }
}
